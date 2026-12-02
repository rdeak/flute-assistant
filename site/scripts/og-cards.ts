// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// Draws the link-preview cards (src/data/og.ts says what each one shows) into src/assets/og/<lang>/<page>.jpg, and
// records the words and the fingerprints of the pictures it drew from in src/assets/og/cards.json. Run it after a
// card's headline, the hero's chips or one of its pictures changes (test/og.test.ts says when either has):
//
//   npm run og-cards                  # Chrome at its macOS place
//   CHROME=/usr/bin/chromium npm run og-cards
//
// Each card is a page of its own, the site's font and the pictures inlined, photographed by headless Chrome at
// exactly 1200 × 630. Nothing is fetched from the network.
import { execFileSync } from 'node:child_process';
import { mkdirSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { OG_HEIGHT, OG_WIDTH, ogCards, ogPages, ogText, type OgPage } from '../src/data/og.ts';
import { en } from '../src/i18n/en.ts';
import { hr } from '../src/i18n/hr.ts';
import type { Strings } from '../src/i18n/types.ts';
import { icon as iconFile, inputPrints, picture, site } from './og-inputs.ts';

// The languages in src/i18n/index.ts, which node cannot import (it imports the badges' pictures).
const strings: Record<string, Strings> = { en, hr };

const out = join(site, 'src', 'assets', 'og');
const chrome = process.env.CHROME ?? '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome';

const dataUrl = (file: string, type: string) => `data:${type};base64,${readFileSync(file).toString('base64')}`;

const fonts = join(site, 'node_modules', '@fontsource-variable', 'nunito', 'files');
// The two files and ranges of astro.config.mjs, shortened: latin, and latin-ext for č ć đ š ž.
const fontFaces = [
  ['nunito-latin-wght-normal.woff2', 'U+0000-00FF, U+0131, U+0152-0153, U+2000-206F, U+2212'],
  ['nunito-latin-ext-wght-normal.woff2', 'U+0100-02BA, U+02BD-02C5, U+02C7-02CC, U+1E00-1E9F'],
]
  .map(
    ([file, range]) =>
      `@font-face { font-family: Nunito; font-weight: 200 1000; font-display: block; ` +
      `src: url(${dataUrl(join(fonts, file), 'font/woff2')}) format('woff2'); unicode-range: ${range}; }`,
  )
  .join('\n');
const icon = dataUrl(iconFile, 'image/png');

const escape = (text: string) => text.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');

function cardHtml(lang: string, page: OgPage): string {
  const { headline, chips } = ogText(strings[lang], page);
  const [front, back] = ogCards[page].shots.map((id) => dataUrl(picture(lang, id), 'image/jpeg'));
  return `<!doctype html>
<html lang="${lang}"><head><meta charset="utf-8"><style>
${fontFaces}
html, body { margin: 0; width: ${OG_WIDTH}px; height: ${OG_HEIGHT}px; overflow: hidden; }
body { position: relative; background: #eaf4ff; color: #1f2440; font-family: Nunito, sans-serif; }
.sun { position: absolute; right: 70px; top: 40px; width: 560px; height: 560px; border-radius: 50%; background: #ffc857; opacity: 0.32; }
.glyph { position: absolute; color: #c3d2e8; font-size: 64px; font-weight: 900; }
.text { position: absolute; left: 64px; top: 54px; bottom: 54px; width: 560px; display: flex; flex-direction: column; }
.brand { display: flex; align-items: center; gap: 16px; font-size: 34px; font-weight: 900; }
.brand img { width: 68px; height: 68px; border-radius: 18px; }
h1 { margin: auto 0; font-size: 62px; line-height: 1.06; font-weight: 900; letter-spacing: -0.5px; }
/* Wider than the column, up to the front phone's corner, so Croatian's three fit in a row; a longer language wraps. */
.chips { display: flex; flex-wrap: wrap; gap: 10px; width: 596px; margin: 0 0 28px; padding: 0; list-style: none; }
.chips li { padding: 7px 14px 7px 12px; border: 3px solid #c3d2e8; border-radius: 999px; background: #fff; font-size: 21px; font-weight: 800; white-space: nowrap; }
.chips li::before { content: '\\2713'; margin-right: 8px; color: #22a35a; font-weight: 900; }
.dots { display: flex; gap: 12px; }
.dots span { width: 18px; height: 18px; border-radius: 50%; }
.phone { position: absolute; margin: 0; padding: 8px; border-radius: 36px; background: #1f2440;
  box-shadow: 0 0 0 3px #3e4670, 0 26px 50px -18px rgba(31, 36, 64, 0.55); }
.phone img { display: block; width: 100%; border-radius: 28px; }
.phone--back { width: 240px; right: 64px; top: 92px; transform: rotate(6deg); }
.phone--front { width: 264px; right: 262px; top: 46px; transform: rotate(-4deg); }
</style></head>
<body>
<div class="sun"></div>
<span class="glyph" style="left: 610px; top: 470px">♪</span>
<span class="glyph" style="right: 30px; top: 18px">♫</span>
<div class="text">
  <div class="brand"><img src="${icon}" alt="">Flute Assistant</div>
  <h1>${escape(headline)}</h1>
  <ul class="chips">${chips.map((c) => `<li>${escape(c)}</li>`).join('')}</ul>
  <div class="dots">${['#ff4c4c', '#e06e00', '#b08800', '#00a52c', '#009e9b', '#ab6eff', '#ff39a8'] // the app's Rainbow
    .map((c) => `<span style="background: ${c}"></span>`)
    .join('')}</div>
</div>
<figure class="phone phone--back"><img src="${back}" alt=""></figure>
<figure class="phone phone--front"><img src="${front}" alt=""></figure>
<script>
  // A long headline steps down until it fits the column's middle.
  const h1 = document.querySelector('h1');
  for (let size = 62; h1.offsetHeight > 300 && size > 40; size -= 2) h1.style.fontSize = size + 'px';
</script>
</body></html>`;
}

const work = mkdtempSync(join(tmpdir(), 'og-cards-'));
const drawn: Record<string, Record<string, ReturnType<typeof ogText> & { inputs: Record<string, string> }>> = {};
try {
  for (const lang of Object.keys(strings)) {
    mkdirSync(join(out, lang), { recursive: true });
    drawn[lang] = {};
    for (const page of ogPages) {
      const html = join(work, `${lang}-${page}.html`);
      const target = join(out, lang, `${page}.jpg`);
      writeFileSync(html, cardHtml(lang, page));
      execFileSync(
        chrome,
        [
          '--headless',
          '--hide-scrollbars',
          '--force-device-scale-factor=1',
          `--window-size=${OG_WIDTH},${OG_HEIGHT}`,
          '--virtual-time-budget=3000',
          `--screenshot=${target}`,
          `file://${html}`,
        ],
        { stdio: 'ignore' },
      );
      drawn[lang][page] = { ...ogText(strings[lang], page), inputs: inputPrints(lang, page) };
      console.log(`${lang}/${page}.jpg`);
    }
  }
  writeFileSync(join(out, 'cards.json'), `${JSON.stringify(drawn, null, 2)}\n`);
} finally {
  rmSync(work, { recursive: true, force: true });
}
