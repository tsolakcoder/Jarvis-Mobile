import { useMemo, useState } from 'react';
import JSZip from 'jszip';
import {
  Check,
  Copy,
  Download,
  FileCode2,
  FolderOpen,
  Search,
  Smartphone,
  ShieldCheck,
  Cpu,
  Layers,
  Mic,
  Database,
} from 'lucide-react';
import { ANDROID_FILES, getTotalStats, type AndroidSourceFile } from './data/androidFiles';

type ViewTab = 'files' | 'architecture' | 'setup';

const ARCHITECTURE_MODULES = [
  {
    icon: Cpu,
    title: 'Hybrid AI Brain',
    detail: 'core/ai — LocalCommandEngine (offline English + Greek), ToolRegistry allowlist, GeminiClient (backend proxy), and JarvisOrchestrator.',
  },
  {
    icon: ShieldCheck,
    title: 'Action Engine & Security',
    detail: 'core/actions & core/security — Lifecycle state machine, risk-based confirmation gates, URL allowlist, Android Keystore EncryptedSharedPreferences, and secret redaction.',
  },
  {
    icon: Database,
    title: 'Room Persistence',
    detail: 'core/database — Reactive Flow DAOs storing memories, chat messages, reminders, local tasks, and redacted activity logs on-device.',
  },
  {
    icon: Mic,
    title: 'Native Voice Engine',
    detail: 'core/voice — Push-to-talk SpeechRecognizer (en-US / el-GR) and TextToSpeech with American English male voice preference and RMS waveform level.',
  },
  {
    icon: Layers,
    title: '110+ Integration Catalog',
    detail: 'integrations/ — All 11 categories with real Android Intent package checks, deep links, and zero-key public APIs (Open-Meteo, Wikipedia, arXiv, GitHub).',
  },
  {
    icon: Smartphone,
    title: 'Jetpack Compose UI',
    detail: 'ui/ — Material 3 dark/light theme, animated Canvas Arc Reactor core (7 states), adaptive bottom bar / tablet rail, 5 screens, and 7-step onboarding.',
  },
];

const STATUS_ROWS = [
  { feature: 'Jetpack Compose UI, 5 sections & 7-step onboarding', status: 'Implemented', note: 'Build in Android Studio' },
  { feature: 'Local Command Engine (English & Greek, offline)', status: 'Implemented', note: 'JUnit tests included' },
  { feature: 'Action Engine lifecycle, confirmation & URL allowlist', status: 'Implemented', note: 'JUnit tests included' },
  { feature: 'Room Database (memory, chat, tasks, reminders, logs)', status: 'Implemented', note: 'Local-first storage' },
  { feature: 'Voice Engine (SpeechRecognizer + TextToSpeech)', status: 'Implemented', note: 'Push-to-talk only' },
  { feature: '110+ Integration Catalog & public research APIs', status: 'Implemented', note: 'No API key required' },
  { feature: 'WorkManager scheduled agents & workflows', status: 'Implemented', note: 'Follows Android Doze' },
  { feature: 'Gemini Cloud AI via backend proxy', status: 'Requires setup', note: 'Set JARVIS_BACKEND_URL' },
  { feature: 'Google Workspace OAuth (Gmail / Calendar / Drive)', status: 'Requires credentials', note: 'Backend OAuth flow' },
];

export default function App() {
  const [activeTab, setActiveTab] = useState<ViewTab>('files');
  const [search, setSearch] = useState('');
  const [langFilter, setLangFilter] = useState<'All' | 'Kotlin' | 'XML' | 'Config'>('All');
  const [selectedPath, setSelectedPath] = useState<string>(
    ANDROID_FILES.find((f) => f.name === 'MainActivity.kt')?.path ?? ANDROID_FILES[0]?.path ?? ''
  );
  const [copied, setCopied] = useState(false);
  const [downloading, setDownloading] = useState(false);

  const stats = useMemo(() => getTotalStats(), []);

  const filteredFiles = useMemo(() => {
    const q = search.trim().toLowerCase();
    return ANDROID_FILES.filter((file) => {
      const matchesLang =
        langFilter === 'All' ||
        (langFilter === 'Config'
          ? file.language === 'TOML' || file.language === 'Config' || file.language === 'ProGuard' || file.language === 'Markdown' || file.language === 'YAML'
          : file.language === langFilter);
      const matchesQuery = !q || file.path.toLowerCase().includes(q) || file.name.toLowerCase().includes(q);
      return matchesLang && matchesQuery;
    });
  }, [search, langFilter]);

  const activeFile: AndroidSourceFile | undefined = useMemo(
    () => ANDROID_FILES.find((f) => f.path === selectedPath) ?? filteredFiles[0] ?? ANDROID_FILES[0],
    [selectedPath, filteredFiles]
  );

  const handleCopy = async () => {
    if (!activeFile) return;
    try {
      await navigator.clipboard.writeText(activeFile.content);
      setCopied(true);
      setTimeout(() => setCopied(false), 1800);
    } catch {
      setCopied(false);
    }
  };

  const handleDownloadZip = async () => {
    setDownloading(true);
    try {
      const zip = new JSZip();
      for (const file of ANDROID_FILES) {
        zip.file(`jarvis-mobile-android/${file.path}`, file.content);
      }
      const blob = await zip.generateAsync({ type: 'blob', compression: 'DEFLATE' });
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = 'jarvis-mobile-android.zip';
      document.body.appendChild(link);
      link.click();
      link.remove();
      URL.revokeObjectURL(url);
    } finally {
      setDownloading(false);
    }
  };

  return (
    <div className="min-h-screen bg-[#05080F] text-[#F1F7FF] flex flex-col">
      {/* Three-zone top navigation bar */}
      <header className="flex items-center justify-between gap-8 px-6 py-4 border-b border-slate-800/80 bg-[#05080F]/95 sticky top-0 z-20 backdrop-blur">
        <button
          type="button"
          onClick={() => setActiveTab('files')}
          className="text-lg font-display font-semibold tracking-tight text-[#F1F7FF] whitespace-nowrap shrink-0 cursor-pointer"
        >
          JARVIS Android
        </button>

        <nav className="flex items-center gap-6 text-sm font-medium text-[#8492A6]">
          {(
            [
              ['files', 'Project Files'],
              ['architecture', 'Architecture'],
              ['setup', 'Setup & Report'],
            ] as const
          ).map(([id, label]) => (
            <button
              key={id}
              type="button"
              onClick={() => setActiveTab(id)}
              className={`whitespace-nowrap shrink-0 py-1 transition-colors cursor-pointer border-b ${
                activeTab === id
                  ? 'text-[#00D9FF] border-[#00D9FF]'
                  : 'border-transparent hover:text-[#F1F7FF]'
              }`}
            >
              {label}
            </button>
          ))}
        </nav>

        <div className="flex items-center shrink-0">
          <button
            type="button"
            onClick={handleDownloadZip}
            disabled={downloading || ANDROID_FILES.length === 0}
            className="inline-flex items-center gap-2 px-4 py-2 text-xs font-semibold rounded-lg bg-[#00D9FF] text-[#04121B] hover:bg-[#38E2FF] disabled:opacity-50 transition-colors whitespace-nowrap shrink-0 cursor-pointer"
          >
            <Download className="w-3.5 h-3.5" />
            {downloading ? 'Packaging…' : 'Download ZIP'}
          </button>
        </div>
      </header>

      {/* Main workspace */}
      <main className="flex-1 w-full max-w-[1440px] mx-auto px-6 py-6 flex flex-col gap-6">
        {/* Compact summary strip */}
        <section className="flex flex-col md:flex-row md:items-end justify-between gap-4 pb-5 border-b border-slate-800/70">
          <div className="max-w-2xl">
            <h1 className="text-2xl sm:text-3xl font-display font-semibold tracking-tight text-balance">
              Native Kotlin &amp; Jetpack Compose Android Project
            </h1>
            <p className="mt-1.5 text-sm text-[#8492A6]">
              Generated under <span className="font-mono text-[#F1F7FF]">/android</span> for Android Studio Ladybug+ (minSdk 26, compileSdk 35). This web sandbox cannot run Gradle or compile APKs directly — download the zip to sync and run on Android.
            </p>
          </div>
          <div className="flex items-center gap-6 text-xs text-[#8492A6] font-mono tabular-nums shrink-0">
            <div>
              <span className="text-base font-semibold text-[#F1F7FF] block">{stats.fileCount}</span>
              files
            </div>
            <div>
              <span className="text-base font-semibold text-[#F1F7FF] block">{stats.kotlinCount}</span>
              Kotlin
            </div>
            <div>
              <span className="text-base font-semibold text-[#F1F7FF] block">{stats.totalLines.toLocaleString()}</span>
              lines
            </div>
            <div>
              <span className="text-base font-semibold text-[#F1F7FF] block">{stats.totalKb} KB</span>
              source
            </div>
          </div>
        </section>

        {activeTab === 'files' && (
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 min-h-[600px] items-stretch">
            {/* Sidebar file tree */}
            <aside className="lg:col-span-4 xl:col-span-3 surface-card rounded-xl flex flex-col overflow-hidden">
              <div className="p-3 border-b border-slate-800/80 space-y-2.5">
                <div className="relative">
                  <Search className="w-4 h-4 text-[#8492A6] absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
                  <input
                    type="text"
                    value={search}
                    onChange={(e) => setSearch(e.target.value)}
                    placeholder="Filter files…"
                    className="w-full pl-9 pr-3 py-2 text-xs rounded-lg bg-[#05080F] border border-slate-800 text-[#F1F7FF] placeholder:text-[#8492A6] focus:outline-none focus:border-[#00D9FF]/60"
                  />
                </div>
                <div className="flex items-center gap-1 p-1 rounded-lg bg-[#05080F]">
                  {(['All', 'Kotlin', 'XML', 'Config'] as const).map((tab) => (
                    <button
                      key={tab}
                      type="button"
                      onClick={() => setLangFilter(tab)}
                      className={`flex-1 py-1 text-xs font-medium rounded-md transition-colors cursor-pointer whitespace-nowrap ${
                        langFilter === tab
                          ? 'bg-[#151F2E] text-[#00D9FF]'
                          : 'text-[#8492A6] hover:text-[#F1F7FF]'
                      }`}
                    >
                      {tab}
                    </button>
                  ))}
                </div>
              </div>

              <div className="flex-1 overflow-y-auto p-2 max-h-[640px]">
                {filteredFiles.length === 0 ? (
                  <p className="p-4 text-xs text-[#8492A6]">No files match your filter.</p>
                ) : (
                  <ul className="space-y-0.5">
                    {filteredFiles.map((file) => {
                      const selected = activeFile?.path === file.path;
                      return (
                        <li key={file.path}>
                          <button
                            type="button"
                            onClick={() => setSelectedPath(file.path)}
                            className={`w-full text-left px-2.5 py-2 rounded-lg transition-colors cursor-pointer flex items-start gap-2 ${
                              selected
                                ? 'bg-[#00D9FF]/12 text-[#00D9FF]'
                                : 'text-[#F1F7FF]/90 hover:bg-slate-800/60'
                            }`}
                          >
                            <FileCode2 className="w-3.5 h-3.5 mt-0.5 shrink-0 opacity-75" />
                            <div className="min-w-0">
                              <div className="text-xs font-medium truncate">{file.name}</div>
                              <div className="text-[11px] text-[#8492A6] truncate font-mono">
                                {file.folder}
                              </div>
                            </div>
                          </button>
                        </li>
                      );
                    })}
                  </ul>
                )}
              </div>
            </aside>

            {/* Code viewer */}
            <section className="lg:col-span-8 xl:col-span-9 surface-card rounded-xl flex flex-col overflow-hidden">
              {activeFile ? (
                <>
                  <div className="flex items-center justify-between gap-4 px-4 py-3 border-b border-slate-800/80">
                    <div className="min-w-0 flex items-center gap-2">
                      <FolderOpen className="w-4 h-4 text-[#00D9FF] shrink-0" />
                      <span className="text-xs font-mono text-[#F1F7FF] truncate">
                        android/{activeFile.path}
                      </span>
                      <span className="text-xs text-[#8492A6] shrink-0 hidden sm:inline">
                        · {activeFile.language} · {activeFile.lines} lines
                      </span>
                    </div>
                    <button
                      type="button"
                      onClick={handleCopy}
                      className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-medium rounded-lg border border-slate-700 hover:border-[#00D9FF]/50 text-[#F1F7FF] transition-colors shrink-0 cursor-pointer whitespace-nowrap"
                    >
                      {copied ? <Check className="w-3.5 h-3.5 text-[#22C55E]" /> : <Copy className="w-3.5 h-3.5" />}
                      {copied ? 'Copied' : 'Copy'}
                    </button>
                  </div>
                  <div className="flex-1 overflow-auto bg-[#070B13] max-h-[680px]">
                    <pre className="p-4 text-[12.5px] leading-6 font-mono text-[#DCE8F8] whitespace-pre">
                      {activeFile.content}
                    </pre>
                  </div>
                </>
              ) : (
                <div className="p-8 text-sm text-[#8492A6]">Select a file from the left tree to inspect its Kotlin source.</div>
              )}
            </section>
          </div>
        )}

        {activeTab === 'architecture' && (
          <section className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-5">
            {ARCHITECTURE_MODULES.map((mod) => {
              const Icon = mod.icon;
              return (
                <article key={mod.title} className="surface-card rounded-xl p-5 flex flex-col gap-2.5">
                  <div className="flex items-center gap-2.5">
                    <Icon className="w-4 h-4 text-[#00D9FF] shrink-0" />
                    <h2 className="text-base font-display font-semibold text-[#F1F7FF]">{mod.title}</h2>
                  </div>
                  <p className="text-sm text-[#8492A6] leading-relaxed">{mod.detail}</p>
                </article>
              );
            })}
          </section>
        )}

        {activeTab === 'setup' && (
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-6">
            <section className="lg:col-span-5 surface-card rounded-xl p-6 space-y-4">
              <h2 className="text-lg font-display font-semibold">Build APK in GitHub (No Install)</h2>
              <ol className="space-y-2.5 text-sm text-[#DCE8F8] list-decimal list-inside">
                <li>Push this project to GitHub (or download the ZIP and upload the extracted <span className="font-mono">jarvis-mobile-android/</span> folder to a new repo).</li>
                <li>Open your repo on GitHub and click the <strong>Actions</strong> tab.</li>
                <li>Wait for <strong>Build JARVIS Android APK</strong> / <strong>Build Android APK</strong> to finish (or click <strong>Run workflow</strong>).</li>
                <li>Scroll to <strong>Artifacts</strong> and download <span className="font-mono text-[#00D9FF]">jarvis-mobile-debug-apk</span>, unzip, and install <span className="font-mono">app-debug.apk</span> on your Android phone.</li>
              </ol>
              <div className="pt-3 border-t border-slate-800/80 space-y-2">
                <h3 className="text-sm font-display font-semibold text-[#F1F7FF]">Or Build Locally in Android Studio</h3>
                <p className="text-xs text-[#8492A6] leading-relaxed">
                  Open <span className="font-mono text-[#F1F7FF]">jarvis-mobile-android/</span> in Android Studio Ladybug+, copy <span className="font-mono">local.properties.example</span> to <span className="font-mono">local.properties</span>, sync Gradle, and press Run. Never embed <span className="font-mono text-[#F1F7FF]">GEMINI_API_KEY</span> in an APK — point <span className="font-mono">JARVIS_BACKEND_URL</span> at your proxy server.
                </p>
              </div>
            </section>

            <section className="lg:col-span-7 surface-card rounded-xl overflow-hidden">
              <div className="px-5 py-4 border-b border-slate-800/80">
                <h2 className="text-lg font-display font-semibold">Feature Implementation Report</h2>
              </div>
              <div className="overflow-x-auto">
                <table className="w-full text-left text-sm">
                  <thead className="text-xs text-[#8492A6] border-b border-slate-800/70">
                    <tr>
                      <th className="py-2.5 px-5 font-medium">Module / Capability</th>
                      <th className="py-2.5 px-4 font-medium">Status</th>
                      <th className="py-2.5 px-5 font-medium">Notes</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-800/60">
                    {STATUS_ROWS.map((row) => (
                      <tr key={row.feature} className="hover:bg-slate-800/30">
                        <td className="py-3 px-5 text-[#F1F7FF]">{row.feature}</td>
                        <td
                          className={`py-3 px-4 text-xs font-medium whitespace-nowrap ${
                            row.status === 'Implemented' ? 'text-[#22C55E]' : 'text-[#F59E0B]'
                          }`}
                        >
                          {row.status}
                        </td>
                        <td className="py-3 px-5 text-xs text-[#8492A6] whitespace-nowrap">{row.note}</td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </section>
          </div>
        )}
      </main>
    </div>
  );
}
