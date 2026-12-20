export interface AndroidSourceFile {
  path: string;
  name: string;
  folder: string;
  language: string;
  content: string;
  lines: number;
  bytes: number;
}

const rawModules = import.meta.glob<string>(
  [
    '/android/**/*.kt',
    '/android/**/*.kts',
    '/android/**/*.xml',
    '/android/**/*.toml',
    '/android/**/*.pro',
    '/android/**/*.md',
    '/android/**/*.properties',
    '/android/**/*.example',
    '/android/**/*.yml',
    '/android/**/*.yaml',
    '/android/.github/**/*.yml',
    '/android/.github/**/*.yaml',
  ],
  { query: '?raw', import: 'default', eager: true }
);

function detectLanguage(filePath: string): string {
  if (filePath.endsWith('.kt') || filePath.endsWith('.kts')) return 'Kotlin';
  if (filePath.endsWith('.xml')) return 'XML';
  if (filePath.endsWith('.toml')) return 'TOML';
  if (filePath.endsWith('.yml') || filePath.endsWith('.yaml')) return 'YAML';
  if (filePath.endsWith('.md')) return 'Markdown';
  if (filePath.endsWith('.pro')) return 'ProGuard';
  return 'Config';
}

export const ANDROID_FILES: AndroidSourceFile[] = Object.entries(rawModules)
  .map(([fullPath, content]) => {
    const relPath = fullPath.replace(/^\/android\//, '');
    const parts = relPath.split('/');
    const name = parts[parts.length - 1] ?? relPath;
    const folder = parts.length > 1 ? parts.slice(0, -1).join('/') : 'root';
    return {
      path: relPath,
      name,
      folder,
      language: detectLanguage(relPath),
      content,
      lines: content.split('\n').length,
      bytes: new TextEncoder().encode(content).length,
    };
  })
  .sort((a, b) => a.path.localeCompare(b.path));

export function getTotalStats() {
  const totalLines = ANDROID_FILES.reduce((sum, f) => sum + f.lines, 0);
  const totalBytes = ANDROID_FILES.reduce((sum, f) => sum + f.bytes, 0);
  const kotlinCount = ANDROID_FILES.filter((f) => f.language === 'Kotlin').length;
  return {
    fileCount: ANDROID_FILES.length,
    kotlinCount,
    totalLines,
    totalKb: Math.round(totalBytes / 1024),
  };
}
