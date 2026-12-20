export interface RegisteredToolSpec {
  name: string;
  description: string;
  integrationId: string;
  riskLevel: 'LOW' | 'MEDIUM' | 'HIGH';
  confirmationRequired: boolean;
  runtime: 'client' | 'server';
  parameters: {
    type: 'object';
    properties: Record<string, { type: string; description: string; enum?: string[] }>;
    required?: string[];
  };
}

/**
 * Central tool registry shared between Gemini function calling and the Action Engine.
 * Only tools listed here may be invoked by the AI brain.
 */
export const CORE_REGISTERED_TOOLS: RegisteredToolSpec[] = [
  {
    name: 'open_app_or_url',
    description:
      'Open an installed app via safe deep link or open its official web app URL in a new tab. Does not control internal app functions.',
    integrationId: 'sys-app-launcher',
    riskLevel: 'LOW',
    confirmationRequired: false,
    runtime: 'client',
    parameters: {
      type: 'object',
      properties: {
        appName: {
          type: 'string',
          description: 'Name of the application or service (e.g., Spotify, YouTube, Canva, Gmail, WhatsApp, Calculator, Camera).',
        },
        query: {
          type: 'string',
          description: 'Optional search query or target path if supported by the app.',
        },
      },
      required: ['appName'],
    },
  },
  {
    name: 'set_timer',
    description: 'Start a real live countdown timer in JARVIS.',
    integrationId: 'sys-timer',
    riskLevel: 'LOW',
    confirmationRequired: false,
    runtime: 'client',
    parameters: {
      type: 'object',
      properties: {
        minutes: {
          type: 'number',
          description: 'Timer duration in minutes (can be fractional for seconds).',
        },
        label: {
          type: 'string',
          description: 'Optional label for the timer.',
        },
      },
      required: ['minutes'],
    },
  },
  {
    name: 'create_reminder',
    description: 'Save a local reminder in the user Memory Manager / Reminders list.',
    integrationId: 'sys-alarm',
    riskLevel: 'MEDIUM',
    confirmationRequired: false,
    runtime: 'client',
    parameters: {
      type: 'object',
      properties: {
        title: { type: 'string', description: 'What to remind the user about.' },
        dueAt: { type: 'string', description: 'Human-readable due time or ISO timestamp (e.g., Tomorrow 09:00).' },
      },
      required: ['title'],
    },
  },
  {
    name: 'create_task',
    description: 'Add a local task to the user task list.',
    integrationId: 'google-tasks',
    riskLevel: 'LOW',
    confirmationRequired: false,
    runtime: 'client',
    parameters: {
      type: 'object',
      properties: {
        title: { type: 'string', description: 'Task description.' },
        priority: {
          type: 'string',
          description: 'Priority level.',
          enum: ['low', 'medium', 'high'],
        },
      },
      required: ['title'],
    },
  },
  {
    name: 'get_battery_status',
    description: 'Read device battery percentage and charging state when supported by the browser or Android.',
    integrationId: 'sys-battery',
    riskLevel: 'LOW',
    confirmationRequired: false,
    runtime: 'client',
    parameters: {
      type: 'object',
      properties: {},
    },
  },
  {
    name: 'open_calculator',
    description: 'Open the built-in interactive calculator tool.',
    integrationId: 'sys-calculator',
    riskLevel: 'LOW',
    confirmationRequired: false,
    runtime: 'client',
    parameters: {
      type: 'object',
      properties: {},
    },
  },
  {
    name: 'open_camera',
    description: 'Open the live device camera preview dialog (requires user camera permission).',
    integrationId: 'sys-camera',
    riskLevel: 'LOW',
    confirmationRequired: false,
    runtime: 'client',
    parameters: {
      type: 'object',
      properties: {},
    },
  },
  {
    name: 'start_focus_mode',
    description: 'Start a focus session timer (Pomodoro) and activate reduced-distraction focus state.',
    integrationId: 'sys-focus-mode',
    riskLevel: 'LOW',
    confirmationRequired: false,
    runtime: 'client',
    parameters: {
      type: 'object',
      properties: {
        minutes: { type: 'number', description: 'Duration of focus session in minutes (default 25).' },
      },
    },
  },
  {
    name: 'save_memory',
    description: 'Explicitly save a non-sensitive fact or user preference to local memory. Never save passwords or API keys.',
    integrationId: 'sys-memory',
    riskLevel: 'MEDIUM',
    confirmationRequired: false,
    runtime: 'client',
    parameters: {
      type: 'object',
      properties: {
        key: { type: 'string', description: 'Short label for the memory.' },
        value: { type: 'string', description: 'Fact or preference to remember.' },
        category: {
          type: 'string',
          description: 'Memory category.',
          enum: ['preferences', 'facts', 'commands', 'favorites'],
        },
      },
      required: ['key', 'value'],
    },
  },
  {
    name: 'get_weather',
    description: 'Fetch live current weather and 3-day forecast using the free Open-Meteo public API.',
    integrationId: 'open-meteo',
    riskLevel: 'LOW',
    confirmationRequired: false,
    runtime: 'server',
    parameters: {
      type: 'object',
      properties: {
        city: { type: 'string', description: 'City name (e.g., Athens, London, San Francisco).' },
      },
      required: ['city'],
    },
  },
  {
    name: 'search_wikipedia',
    description: 'Search Wikipedia articles in English or Greek and return concise real summaries with URLs.',
    integrationId: 'wikipedia',
    riskLevel: 'LOW',
    confirmationRequired: false,
    runtime: 'server',
    parameters: {
      type: 'object',
      properties: {
        query: { type: 'string', description: 'Topic to search on Wikipedia.' },
        lang: { type: 'string', description: 'Language code (en or el).', enum: ['en', 'el'] },
      },
      required: ['query'],
    },
  },
  {
    name: 'search_arxiv',
    description: 'Search real scientific papers on arXiv.',
    integrationId: 'arxiv',
    riskLevel: 'LOW',
    confirmationRequired: false,
    runtime: 'server',
    parameters: {
      type: 'object',
      properties: {
        query: { type: 'string', description: 'Scientific query.' },
      },
      required: ['query'],
    },
  },
  {
    name: 'search_github',
    description: 'Search public repositories on GitHub.',
    integrationId: 'github-search',
    riskLevel: 'LOW',
    confirmationRequired: false,
    runtime: 'server',
    parameters: {
      type: 'object',
      properties: {
        query: { type: 'string', description: 'GitHub repository search query.' },
      },
      required: ['query'],
    },
  },
  {
    name: 'prepare_message_draft',
    description:
      'Prepare an email or messaging draft for review and explicit user approval before opening the app/composer. Never sends silently.',
    integrationId: 'gmail',
    riskLevel: 'HIGH',
    confirmationRequired: true,
    runtime: 'client',
    parameters: {
      type: 'object',
      properties: {
        channel: {
          type: 'string',
          description: 'Communication app.',
          enum: ['email', 'whatsapp', 'telegram', 'sms'],
        },
        recipient: { type: 'string', description: 'Email address, phone number, or contact name.' },
        subject: { type: 'string', description: 'Email subject line if channel is email.' },
        body: { type: 'string', description: 'Draft message content.' },
      },
      required: ['channel', 'body'],
    },
  },
  {
    name: 'create_agent_template',
    description: 'Create a new AI agent inside Agent Studio.',
    integrationId: 'sys-agents',
    riskLevel: 'MEDIUM',
    confirmationRequired: false,
    runtime: 'client',
    parameters: {
      type: 'object',
      properties: {
        name: { type: 'string', description: 'Name of the new agent.' },
        description: { type: 'string', description: 'What the agent does.' },
        instructions: { type: 'string', description: 'System instructions for the agent.' },
      },
      required: ['name', 'instructions'],
    },
  },
  {
    name: 'stop_all_agents',
    description: 'Immediately stop all currently active AI agents.',
    integrationId: 'sys-agents',
    riskLevel: 'LOW',
    confirmationRequired: false,
    runtime: 'client',
    parameters: {
      type: 'object',
      properties: {},
    },
  },
];

export function getToolSpecByName(name: string): RegisteredToolSpec | undefined {
  return CORE_REGISTERED_TOOLS.find((t) => t.name === name);
}
