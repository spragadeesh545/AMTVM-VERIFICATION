#!/usr/bin/env node
/**
 * Exports the generated SVG figures to high-resolution PNG and vector PDF
 * using headless Chrome/Edge. Figures are rendered from the deterministic SVG
 * markup produced by build_research_artifacts.mjs.
 *
 * Usage: node docs/research/scripts/export_figures.mjs [--render-dir=DIR]
 */
import { execFileSync } from "node:child_process";
import fs from "node:fs";
import os from "node:os";
import path from "node:path";
import { fileURLToPath, pathToFileURL } from "node:url";

const HERE = path.dirname(fileURLToPath(import.meta.url));
const ROOT = path.resolve(HERE, "..");
const FIGURES = path.join(ROOT, "figures");
const renderArg = process.argv.find((arg) => arg.startsWith("--render-dir="));
const RENDER_DIR = renderArg
  ? renderArg.slice("--render-dir=".length)
  : path.join(os.tmpdir(), "amtvm-research-render");

const WIDTH = 1600;
const HEIGHT = 900;
const SCALE = 3;

const chromeCandidates = [
  process.env.CHROME_PATH,
  "C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe",
  "C:\\Program Files (x86)\\Google\\Chrome\\Application\\chrome.exe",
  "C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe",
  "C:\\Program Files\\Microsoft\\Edge\\Application\\msedge.exe",
  "/usr/bin/google-chrome",
  "/usr/bin/chromium",
  "/usr/bin/chromium-browser",
  "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
].filter(Boolean);

const chrome = chromeCandidates.find((candidate) => fs.existsSync(candidate));
if (!chrome) {
  throw new Error("No Chrome/Edge executable found. Set CHROME_PATH to a Chromium browser.");
}

const names = fs
  .readdirSync(FIGURES)
  .filter((name) => name.endsWith(".svg"))
  .map((name) => name.replace(/\.svg$/, ""))
  .sort();

if (names.length === 0) {
  throw new Error(`No SVG files found in ${FIGURES}. Run build_research_artifacts.mjs first.`);
}

const userDataDir = fs.mkdtempSync(path.join(os.tmpdir(), "amtvm-chrome-"));
const profileArgs = [
  `--user-data-dir=${userDataDir}`,
  "--no-first-run",
  "--no-default-browser-check",
  "--disable-gpu",
  "--hide-scrollbars",
];

function run(args) {
  execFileSync(chrome, args, { stdio: ["ignore", "pipe", "pipe"], timeout: 120000 });
}

for (const name of names) {
  const html = path.join(RENDER_DIR, `${name}.html`);
  if (!fs.existsSync(html)) {
    throw new Error(`Missing HTML wrapper ${html}`);
  }
  const url = pathToFileURL(html).href;
  const png = path.join(FIGURES, `${name}.png`);
  const pdf = path.join(FIGURES, `${name}.pdf`);
  run([
    "--headless=new",
    ...profileArgs,
    `--window-size=${WIDTH},${HEIGHT}`,
    `--force-device-scale-factor=${SCALE}`,
    `--screenshot=${png}`,
    url,
  ]);
  run([
    "--headless=new",
    ...profileArgs,
    `--print-to-pdf=${pdf}`,
    "--no-pdf-header-footer",
    url,
  ]);
  console.log(`${name}: png=${fs.statSync(png).size} bytes, pdf=${fs.statSync(pdf).size} bytes`);
}

fs.rmSync(userDataDir, { recursive: true, force: true });
