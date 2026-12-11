import fs from "node:fs";
import path from "node:path";

const MAX_PLAY_NOTES_LENGTH = 500;

type LocalizedNote = {
  language: string;
  text: string;
};

function parseArgs(argv: string[]): Record<string, string | boolean> {
  const flags: Record<string, string | boolean> = {};
  for (let i = 0; i < argv.length; i++) {
    const token = argv[i];
    if (token.startsWith("--")) {
      const key = token.slice(2);
      const next = argv[i + 1];
      if (!next || next.startsWith("--")) {
        flags[key] = true;
      } else {
        flags[key] = next;
        i++;
      }
    }
  }
  return flags;
}

function getStringFlag(
  flags: Record<string, string | boolean>,
  key: string,
  required = false
): string | undefined {
  const val = flags[key];
  if (typeof val === "string" && val.length > 0) return val;
  if (required) throw new Error(`Falta el parámetro obligatorio: --${key}`);
  return undefined;
}

function readCustomNotes(notesDir: string, lang: string): string | null {
  const filePath = path.join(notesDir, `${lang}.txt`);
  if (!fs.existsSync(filePath)) return null;
  const content = fs
    .readFileSync(filePath, "utf8")
    .split(/\r?\n/)
    .filter((line) => !line.trim().startsWith("#"))
    .join("\n")
    .trim();
  return content.length > 0 ? content : null;
}

function cleanBulletText(raw: string): string {
  return raw
    // Remove markdown links like ([a1b2c3d](https://...)) or ([#12](https://...))
    .replace(/\s*\(\[[^\]]+\]\([^)]+\)\)/g, "")
    // Replace remaining markdown links [text](url) -> text
    .replace(/\[([^\]]+)\]\([^)]+\)/g, "$1")
    // Remove bold/italic/code markers
    .replace(/\*\*([^*]+)\*\*/g, "$1")
    .replace(/`([^`]+)`/g, "$1")
    // Remove trailing commit hash in parens
    .replace(/\s*\([0-9a-f]{7,40}\)\s*$/i, "")
    .replace(/\s+/g, " ")
    .trim();
}

function extractBulletsFromMarkdown(markdown: string): string[] {
  const bullets: string[] = [];
  for (const rawLine of markdown.split(/\r?\n/)) {
    const match = rawLine.match(/^\s*[-*•]\s+(.+)$/);
    if (!match) continue;
    const cleaned = cleanBulletText(match[1]);
    if (cleaned.length > 0) {
      bullets.push(cleaned);
    }
  }
  return bullets;
}

function truncateToLimit(text: string, limit = MAX_PLAY_NOTES_LENGTH): string {
  if (text.length <= limit) return text;
  return `${text.slice(0, limit - 3).trimEnd()}...`;
}

function formatAutoNotes(
  lang: string,
  version: string,
  bullets: string[]
): string {
  const isSpanish = lang.toLowerCase().startsWith("es");
  const header = isSpanish
    ? `Novedades en Kinety ${version}:`
    : `What's new in Kinety ${version}:`;
  const fallback = isSpanish
    ? "• Mejoras de estabilidad, rendimiento y corrección de errores."
    : "• Stability, performance improvements, and bug fixes.";

  if (bullets.length === 0) {
    return truncateToLimit(`${header}\n${fallback}`);
  }

  const lines: string[] = [header];
  let currentLength = header.length;

  for (const bullet of bullets) {
    const formatted = `• ${bullet}`;
    const candidateLength = currentLength + 1 + formatted.length;
    if (candidateLength <= MAX_PLAY_NOTES_LENGTH) {
      lines.push(formatted);
      currentLength = candidateLength;
    } else {
      if (lines.length === 1) {
        // Even the first bullet didn't fit; truncate it cleanly.
        const available = MAX_PLAY_NOTES_LENGTH - header.length - 1;
        lines.push(truncateToLimit(formatted, available));
      }
      break;
    }
  }

  return truncateToLimit(lines.join("\n"));
}

function main() {
  const flags = parseArgs(process.argv.slice(2));
  const version = getStringFlag(flags, "version", true)!;
  const outPath = getStringFlag(flags, "out", true)!;
  const bodyFile = getStringFlag(flags, "body-file");
  const bodyInline = getStringFlag(flags, "body") ?? "";
  const notesDir =
    getStringFlag(flags, "notes-dir") ??
    path.resolve(import.meta.dir, "../../../release-notes");
  const langsRaw = getStringFlag(flags, "langs") ?? "es-419,en-US";
  const langs = langsRaw
    .split(",")
    .map((s) => s.trim())
    .filter(Boolean);

  const markdown =
    bodyFile && fs.existsSync(bodyFile)
      ? fs.readFileSync(bodyFile, "utf8")
      : bodyInline;

  const bullets = extractBulletsFromMarkdown(markdown);

  const result: LocalizedNote[] = langs.map((language) => {
    const custom = readCustomNotes(notesDir, language);
    const text = custom
      ? truncateToLimit(custom)
      : formatAutoNotes(language, version, bullets);
    return { language, text };
  });

  fs.mkdirSync(path.dirname(path.resolve(outPath)), { recursive: true });
  fs.writeFileSync(outPath, JSON.stringify(result, null, 2), "utf8");
  console.log(`Notas generadas en ${outPath}:`);
  for (const item of result) {
    console.log(`  - ${item.language}: ${item.text.length}/${MAX_PLAY_NOTES_LENGTH} chars`);
  }
}

main();
