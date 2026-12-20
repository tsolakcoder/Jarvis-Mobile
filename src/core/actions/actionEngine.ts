import type {
  ActionExecutionResult,
  ActionLifecycleStatus,
  ActionRequest,
} from '../types.ts';

export type ActionHandlerFn = (
  input: Record<string, unknown>,
  signal: AbortSignal
) => Promise<{ data?: unknown; message: string; verified?: boolean }>;

export interface ActionEngineOptions {
  checkPermissions: (permissions: string[]) => Promise<{ granted: boolean; missing: string[] }>;
  requestConfirmation: (request: ActionRequest) => Promise<boolean>;
  onLifecycleChange?: (requestId: string, status: ActionLifecycleStatus, request: ActionRequest) => void;
  requireConfirmationForMedium?: boolean;
  requireConfirmationForHigh?: boolean;
}

const DEFAULT_TIMEOUT_MS = 20000;

export class ActionEngine {
  private handlers = new Map<string, ActionHandlerFn>();
  private activeControllers = new Map<string, AbortController>();
  private options: ActionEngineOptions;

  constructor(options: ActionEngineOptions) {
    this.options = options;
  }

  updateOptions(partial: Partial<ActionEngineOptions>): void {
    this.options = { ...this.options, ...partial };
  }

  registerHandler(toolName: string, handler: ActionHandlerFn): void {
    this.handlers.set(toolName, handler);
  }

  unregisterHandler(toolName: string): void {
    this.handlers.delete(toolName);
  }

  hasHandler(toolName: string): boolean {
    return this.handlers.has(toolName);
  }

  listRegisteredHandlers(): string[] {
    return Array.from(this.handlers.keys()).sort();
  }

  cancel(requestId: string): boolean {
    const controller = this.activeControllers.get(requestId);
    if (!controller) return false;
    controller.abort();
    this.activeControllers.delete(requestId);
    return true;
  }

  cancelAll(): number {
    let count = 0;
    for (const [, controller] of this.activeControllers) {
      controller.abort();
      count++;
    }
    this.activeControllers.clear();
    return count;
  }

  async execute(request: ActionRequest): Promise<ActionExecutionResult> {
    const startTime = Date.now();
    const trail: ActionLifecycleStatus[] = [];

    const transition = (status: ActionLifecycleStatus) => {
      trail.push(status);
      this.options.onLifecycleChange?.(request.id, status, request);
    };

    const finish = (
      status: ActionLifecycleStatus,
      payload: { data?: unknown; message: string; error?: string; verified?: boolean }
    ): ActionExecutionResult => {
      this.activeControllers.delete(request.id);
      return {
        requestId: request.id,
        actionId: request.actionId,
        status,
        data: payload.data,
        message: payload.message,
        error: payload.error,
        durationMs: Math.max(1, Date.now() - startTime),
        verified: Boolean(payload.verified),
        lifecycleTrail: trail,
        completedAt: new Date().toISOString(),
      };
    };

    // 1. PENDING
    transition('PENDING');

    // 2. VALIDATING
    transition('VALIDATING');
    if (!request.toolName || typeof request.toolName !== 'string') {
      transition('FAILED');
      return finish('FAILED', {
        message: 'Action request failed validation: missing tool name.',
        error: 'INVALID_TOOL_NAME',
      });
    }

    const handler = this.handlers.get(request.toolName);
    if (!handler) {
      transition('FAILED');
      return finish('FAILED', {
        message: `Tool "${request.toolName}" is not registered in the Action Engine.`,
        error: 'TOOL_NOT_REGISTERED',
      });
    }

    if (request.input === null || typeof request.input !== 'object' || Array.isArray(request.input)) {
      transition('FAILED');
      return finish('FAILED', {
        message: 'Action input failed validation: expected a JSON object.',
        error: 'INVALID_INPUT_SCHEMA',
      });
    }

    // 3. CHECKING PERMISSIONS
    transition('CHECKING_PERMISSIONS');
    if (request.requiredPermissions.length > 0) {
      const permCheck = await this.options.checkPermissions(request.requiredPermissions);
      if (!permCheck.granted) {
        transition('FAILED');
        return finish('FAILED', {
          message: `Missing required permissions: ${permCheck.missing.join(', ')}.`,
          error: `PERMISSION_DENIED:${permCheck.missing.join(',')}`,
        });
      }
    }

    // 4. WAITING FOR CONFIRMATION
    const requireHigh = this.options.requireConfirmationForHigh ?? true;
    const requireMedium = this.options.requireConfirmationForMedium ?? false;
    const needsConfirm =
      request.confirmationRequired ||
      (request.riskLevel === 'HIGH' && requireHigh) ||
      (request.riskLevel === 'MEDIUM' && requireMedium);

    if (needsConfirm) {
      transition('WAITING_FOR_CONFIRMATION');
      const approved = await this.options.requestConfirmation(request);
      if (!approved) {
        transition('CANCELLED');
        return finish('CANCELLED', {
          message: 'Action cancelled by user before execution.',
          error: 'USER_CANCELLED',
        });
      }
    }

    // 5. EXECUTING (with timeout, cancellation, and safe retries for LOW risk)
    const maxAttempts = request.riskLevel === 'LOW' ? Math.max(1, (request.retries ?? 1) + 1) : 1;
    const timeoutMs = request.timeoutMs ?? DEFAULT_TIMEOUT_MS;
    const outerController = new AbortController();
    this.activeControllers.set(request.id, outerController);

    let lastError = '';

    for (let attempt = 1; attempt <= maxAttempts; attempt++) {
      if (outerController.signal.aborted) {
        transition('CANCELLED');
        return finish('CANCELLED', {
          message: 'Action execution was cancelled.',
          error: 'ABORTED',
        });
      }

      transition('EXECUTING');

      const attemptController = new AbortController();
      const onOuterAbort = () => attemptController.abort();
      outerController.signal.addEventListener('abort', onOuterAbort, { once: true });

      let timerId: ReturnType<typeof setTimeout> | undefined;
      try {
        const result = await Promise.race([
          handler(request.input, attemptController.signal),
          new Promise<never>((_, reject) => {
            timerId = setTimeout(() => {
              attemptController.abort();
              reject(new Error(`Action timed out after ${timeoutMs}ms`));
            }, timeoutMs);
          }),
        ]);

        if (timerId) clearTimeout(timerId);
        outerController.signal.removeEventListener('abort', onOuterAbort);

        // 6. COMPLETED (Result verification)
        const verified = result.verified !== false;
        transition('COMPLETED');
        return finish('COMPLETED', {
          data: result.data,
          message: result.message,
          verified,
        });
      } catch (err) {
        if (timerId) clearTimeout(timerId);
        outerController.signal.removeEventListener('abort', onOuterAbort);

        if (outerController.signal.aborted) {
          transition('CANCELLED');
          return finish('CANCELLED', {
            message: 'Action execution was cancelled.',
            error: 'ABORTED',
          });
        }

        lastError = err instanceof Error ? err.message : String(err);
        if (attempt < maxAttempts) {
          continue;
        }
      }
    }

    transition('FAILED');
    return finish('FAILED', {
      message: `Action "${request.toolName}" failed: ${lastError}`,
      error: lastError,
    });
  }
}

export function isSafeLaunchUrl(rawUrl: string): boolean {
  try {
    const trimmed = rawUrl.trim();
    if (/^(javascript|data|vbscript|file):/i.test(trimmed)) return false;
    const allowedSchemes = [
      'https:',
      'http:',
      'mailto:',
      'tel:',
      'sms:',
      'spotify:',
      'whatsapp:',
      'tg:',
      'discord:',
      'geo:',
      'obsidian:',
      'todoist:',
      'slack:',
      'zoommtg:',
      'vnd.youtube:',
    ];
    const parsed = new URL(trimmed);
    return allowedSchemes.includes(parsed.protocol.toLowerCase());
  } catch {
    return false;
  }
}
