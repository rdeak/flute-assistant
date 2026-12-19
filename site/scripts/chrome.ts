// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// Headless Chrome for the pictures the site draws from its own pages: the link-preview cards (og-cards.ts) and the
// Play listing's pictures (store-shots.ts). A page is written to a file of its own, with the site's font and every
// picture inlined, and photographed; nothing is fetched from the network.
//
//   CHROME=/usr/bin/chromium npm run og-cards     # elsewhere than macOS
import { execFileSync } from 'node:child_process';
import { existsSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

export const chromePath = process.env.CHROME ?? '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome';

export const dataUrl = (file: string, type: string) => `data:${type};base64,${readFileSync(file).toString('base64')}`;

export const escapeHtml = (text: string) => text.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');

/** Nunito as @font-face rules, the two files and ranges of astro.config.mjs shortened: latin, and latin-ext for č ć đ š ž. */
export function fontFaces(): string {
  const fonts = join(import.meta.dirname, '..', 'node_modules', '@fontsource-variable', 'nunito', 'files');
  return [
    ['nunito-latin-wght-normal.woff2', 'U+0000-00FF, U+0131, U+0152-0153, U+2000-206F, U+2212'],
    ['nunito-latin-ext-wght-normal.woff2', 'U+0100-02BA, U+02BD-02C5, U+02C7-02CC, U+1E00-1E9F'],
  ]
    .map(
      ([file, range]) =>
        `@font-face { font-family: Nunito; font-weight: 200 1000; font-display: block; ` +
        `src: url(${dataUrl(join(fonts, file), 'font/woff2')}) format('woff2'); unicode-range: ${range}; }`,
    )
    .join('\n');
}

/** Runs Chrome headless over a page of its own, at a window of width × height CSS pixels and the given device scale. */
function run(html: string, width: number, height: number, scale: number, action: string[]): string {
  const work = mkdtempSync(join(tmpdir(), 'site-chrome-'));
  try {
    const page = join(work, 'page.html');
    writeFileSync(page, html);
    if (!existsSync(chromePath)) {
      throw new Error(`No Chrome at ${chromePath}: set CHROME to a Chrome or Chromium (CHROME=/usr/bin/chromium npm run ...)`);
    }
    return execFileSync(
      chromePath,
      [
        '--headless',
        '--hide-scrollbars',
        `--force-device-scale-factor=${scale}`,
        `--window-size=${width},${height}`,
        '--virtual-time-budget=3000',
        ...action,
        `file://${page}`,
      ],
      { encoding: 'utf8', stdio: ['ignore', 'pipe', 'ignore'], maxBuffer: 64 * 1024 * 1024 },
    );
  } finally {
    rmSync(work, { recursive: true, force: true });
  }
}

/** Photographs a page into target (the extension picks the format: .jpg for JPEG), width × scale by height × scale pixels. */
export function shoot(html: string, target: string, width: number, height: number, scale = 1): void {
  run(html, width, height, scale, [`--screenshot=${target}`]);
}

/** The page's <title> once its scripts have run: how a page tells this script something went wrong. */
/** The sizes a page's fit script wrote in its title ("OK 76 29"), when it wrote all `count` of them; else null. */
export function fitSizes(title: string, count: number): number[] | null {
  const match = new RegExp(`^OK${' (\\d+)'.repeat(count)}$`).exec(title);
  return match ? match.slice(1).map(Number) : null;
}

export function renderedTitle(html: string, width: number, height: number, scale = 1): string {
  const dom = run(html, width, height, scale, ['--dump-dom']);
  return dom.match(/<title>([^<]*)<\/title>/)?.[1] ?? '';
}
