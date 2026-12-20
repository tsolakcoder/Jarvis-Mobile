export type CoreState =
  | 'IDLE'
  | 'LISTENING'
  | 'THINKING'
  | 'EXECUTING'
  | 'SPEAKING'
  | 'SUCCESS'
  | 'ERROR';

export type NavSection =
  | 'jarvis'
  | 'agents'
  | 'integrations'
  | 'activity'
  | 'settings';

export type LanguageCode = 'en' | 'el';

export type RiskLevel = 'LOW' | 'MEDIUM' | 'HIGH';

export type IntegrationCategory =
  | 'Google Ecosystem'
  | 'Music and Media'
  | 'Communication'
  | 'Productivity'
  | 'Education'
  | 'Creativity'
  | 'Developer Tools'
  | 'Cloud Storage'
  | 'Automation'
  | 'Research and Utilities'
  | 'Android System Tools';

export type ConnectionType =
  | 'Android Intent'
  | 'Deep Link'
  | 'Official REST API'
  | 'OAuth 2.0'
  | 'Webhook'
  | 'Automation Service'
  | 'Local System API';

export type AuthType = 'none' | 'oauth2' | 'api_key' | 'webhook_secret' | 'runtime_permission';

export type ConnectionStatus =
  | 'Connected'
  | 'Available'
  | 'Requires setup'
  | 'Requires authorization'
  | 'App not installed'
  | 'Unsupported'
  | 'Disabled';

export interface IntegrationAction {
  actionId: string;
  name: string;
  description: string;
  inputSchema: Record<string, { type: string; description: string; required?: boolean }>;
  outputSchema: string;
  permissionRequirements: string[];
  riskLevel: RiskLevel;
  executionHandler: string;
  confirmationRequired: boolean;
  runtimeSupport: 'web_live' | 'deep_link' | 'server_api' | 'requires_oauth' | 'android_only';
}

export interface Integration {
  id: string;
  name: string;
  description: string;
  category: IntegrationCategory;
  icon: string;
  packageName?: string;
  website: string;
  deepLinkScheme?: string;
  connectionType: ConnectionType;
  authenticationType: AuthType;
  connectionStatus: ConnectionStatus;
  supportedActions: IntegrationAction[];
  requiredPermissions: string[];
  limitations: string;
  configuration: Record<string, string>;
  enabled: boolean;
  favorite: boolean;
  lastUsed: string | null;
  setupInstructions: string;
  isCustomPlugin?: boolean;
}

export type ActionLifecycleStatus =
  | 'PENDING'
  | 'VALIDATING'
  | 'CHECKING_PERMISSIONS'
  | 'WAITING_FOR_CONFIRMATION'
  | 'EXECUTING'
  | 'COMPLETED'
  | 'FAILED'
  | 'CANCELLED';

export interface ActionRequest {
  id: string;
  actionId: string;
  integrationId: string;
  toolName: string;
  input: Record<string, unknown>;
  riskLevel: RiskLevel;
  confirmationRequired: boolean;
  requiredPermissions: string[];
  source: 'local_engine' | 'gemini_ai' | 'agent' | 'workflow' | 'quick_action';
  summary: string;
  retries?: number;
  timeoutMs?: number;
}

export interface ActionExecutionResult {
  requestId: string;
  actionId: string;
  status: ActionLifecycleStatus;
  data?: unknown;
  message: string;
  error?: string;
  durationMs: number;
  verified: boolean;
  lifecycleTrail: ActionLifecycleStatus[];
  completedAt: string;
}

export interface TaskPlanStep {
  stepNumber: number;
  description: string;
  status: 'pending' | 'waiting_approval' | 'running' | 'completed' | 'failed' | 'cancelled';
  toolUsed: string;
  result?: string;
  error?: string;
}

export interface ChatSource {
  url: string;
  title?: string;
}

export interface ChatMessage {
  id: string;
  role: 'user' | 'assistant' | 'system';
  content: string;
  timestamp: string;
  engine?: 'local' | 'gemini' | 'search';
  status?: 'ok' | 'error' | 'awaiting_confirmation';
  toolCalls?: Array<{ name: string; status: string; summary: string }>;
  sources?: ChatSource[];
  planSteps?: TaskPlanStep[];
}

export type MemoryCategory =
  | 'preferences'
  | 'settings'
  | 'facts'
  | 'commands'
  | 'favorites'
  | 'conversations'
  | 'agents'
  | 'workflows'
  | 'tasks';

export interface MemoryEntry {
  id: string;
  category: MemoryCategory;
  key: string;
  value: string;
  createdAt: string;
  updatedAt: string;
  source: 'user' | 'system';
}

export interface ReminderItem {
  id: string;
  title: string;
  dueAt: string;
  completed: boolean;
  createdAt: string;
}

export interface LocalTaskItem {
  id: string;
  title: string;
  completed: boolean;
  priority: 'low' | 'medium' | 'high';
  dueDate?: string;
  createdAt: string;
}

export interface TimerItem {
  id: string;
  label: string;
  totalSeconds: number;
  remainingSeconds: number;
  running: boolean;
  createdAt: string;
  endsAt?: number;
}

export type AgentStatus = 'idle' | 'running' | 'paused' | 'stopped' | 'error';

export interface AgentConfig {
  id: string;
  name: string;
  icon: string;
  description: string;
  templateType:
    | 'research'
    | 'study'
    | 'email'
    | 'calendar'
    | 'productivity'
    | 'music'
    | 'tech_scout'
    | 'daily_briefing'
    | 'custom';
  systemInstructions: string;
  allowedTools: string[];
  connectedIntegrations: string[];
  schedule: string;
  memoryScope: 'none' | 'preferences' | 'facts_and_tasks';
  notificationsEnabled: boolean;
  maxSteps: number;
  approvalRequiredForHighRisk: boolean;
  enabled: boolean;
  status: AgentStatus;
  currentTask: string | null;
  lastRun: string | null;
  nextScheduledRun: string | null;
  executionHistory: AgentRunRecord[];
}

export interface AgentRunRecord {
  id: string;
  startedAt: string;
  durationMs: number;
  status: 'completed' | 'failed' | 'cancelled';
  prompt: string;
  output: string;
  toolsUsed: string[];
  error?: string;
}

export type WorkflowTriggerType =
  | 'manual'
  | 'scheduled_time'
  | 'daily'
  | 'weekly'
  | 'device_event'
  | 'webhook';

export interface WorkflowStep {
  id: string;
  kind: 'trigger' | 'condition' | 'action' | 'result';
  type: string;
  label: string;
  config: Record<string, string>;
  requiresApproval?: boolean;
}

export interface WorkflowRunRecord {
  id: string;
  startedAt: string;
  durationMs: number;
  status: 'completed' | 'failed' | 'cancelled' | 'awaiting_approval';
  timeline: Array<{ stepLabel: string; status: string; detail: string; timestamp: string }>;
}

export interface WorkflowConfig {
  id: string;
  name: string;
  description: string;
  triggerType: WorkflowTriggerType;
  scheduleText: string;
  enabled: boolean;
  steps: WorkflowStep[];
  lastRun: string | null;
  executionHistory: WorkflowRunRecord[];
}

export interface ResearchReport {
  id: string;
  query: string;
  summary: string;
  sources: ChatSource[];
  provider: string;
  createdAt: string;
}

export type NotificationType =
  | 'agent_completed'
  | 'task_completed'
  | 'reminder'
  | 'integration_error'
  | 'permission_required'
  | 'scheduled_workflow'
  | 'research_result';

export interface NotificationItem {
  id: string;
  type: NotificationType;
  title: string;
  message: string;
  timestamp: string;
  read: boolean;
}

export type ActivityFilter =
  | 'all'
  | 'successful'
  | 'failed'
  | 'agents'
  | 'integrations'
  | 'system';

export interface ActivityEntry {
  id: string;
  timestamp: string;
  userCommand: string;
  toolExecuted: string;
  integrationUsed: string;
  category: 'agents' | 'integrations' | 'system' | 'ai';
  status: 'success' | 'failed' | 'cancelled' | 'awaiting_confirmation';
  result: string;
  durationMs: number;
  errorDetails?: string;
}

export type AccentOption = 'cyan' | 'cobalt' | 'emerald' | 'amber';

export interface JarvisSettings {
  language: LanguageCode;
  spokenLanguage: 'en-US' | 'el-GR';
  theme: 'dark' | 'light';
  accentColor: AccentOption;
  reducedMotion: boolean;
  startupSection: NavSection;
  geminiModel: 'gemini-helium' | 'gemini-3.5-flash-lite';
  responseLength: 'concise' | 'balanced' | 'detailed';
  localCommandMode: boolean;
  voiceURI: string;
  voiceRate: number;
  voicePitch: number;
  autoSpeakResponses: boolean;
  pushToTalk: boolean;
  wakeWordOptIn: boolean;
  memoryEnabled: boolean;
  notificationsEnabled: boolean;
  backgroundAgentsEnabled: boolean;
  requireApprovalMediumRisk: boolean;
  requireApprovalHighRisk: boolean;
  appLockEnabled: boolean;
  debugMode: boolean;
  onboardingCompleted: boolean;
  defaultCity: string;
  defaultLat: number;
  defaultLon: number;
}

export interface ServerHealth {
  online: boolean;
  geminiConfigured: boolean;
  availableModels: string[];
  publicIntegrations: string[];
  runtime: string;
  timestamp: string;
  optionalEnvConfigured: {
    nasa: boolean;
    openWeather: boolean;
    braveSearch: boolean;
    googleOAuth: boolean;
    spotify: boolean;
  };
}

export interface PendingConfirmation {
  id: string;
  request: ActionRequest;
  resolve: (approved: boolean) => void;
}
