// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// Draws the Play listing's eight phone pictures and its feature graphic in every language, from the app's own captures
// (src/data/store.ts says which, in what colour and where the magnifier looks), into
// docs/release/play-listing/screenshots/<lang>/<n>-<id>.jpg and feature-graphic/<lang>.jpg, and records the words and
// the fingerprints of the captures in docs/release/play-listing/store.json (test/store.test.ts compares them). Run it
// after a capture is renewed or a caption changes:
//
//   npm run store-shots
//
// The look is the user's pick of 2026-12-02 (spec docs/superpowers/specs/2026-12-02-store-and-site-refresh-design.md):
// a phone picture is drawn at 360 × 640 CSS pixels and photographed at device scale 3. A caption that does not fit two
// lines at 28 px or more, measured in Nunito once it has loaded, stops the script: a picture is never shipped with its
// words cut off.
import { mkdirSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { FG_H, FG_W, STORE_H, STORE_SCALE, STORE_W, lensOf, storeFile, storeShots, type StoreShot } from '../src/data/store.ts';
import { dataUrl, escapeHtml, fitSizes, fontFaces, renderedTitle, shoot } from './chrome.ts';
import { icon } from './og-inputs.ts';
import { LISTING_LANGS, pictureWords } from './listing-words.ts';
import { listing, storeInput, storeInputPrints, storeOutputPrints, storeScriptPrints } from './store-inputs.ts';

// The app's Rainbow (ui/theme/Color.kt, NoteLetterColors), C to B.
const rainbow = ['#FF4C4C', '#E06E00', '#B08800', '#00A52C', '#009E9B', '#AB6EFF', '#FF39A8'];
const ink = '#1F2440';

const W = STORE_W / STORE_SCALE; // 360
const H = STORE_H / STORE_SCALE; // 640
const CAPTURE_W = 1080; // a capture's width; the app's screen is the middle 864 of it
const SCREEN_LEFT = 108;
const SCREEN_W = 864;
const CAPTURE_H = 1920;

const faces = fontFaces();
const iconUrl = dataUrl(icon, 'image/png');

/** The phone: the app's screen from the top, 250 wide, in a plain ink outline (no device drawn), running off the bottom. */
function phone(capture: string): string {
  const w = 250;
  const k = w / SCREEN_W;
  return `<div class="phone" style="width:${w}px;height:${Math.round(CAPTURE_H * k)}px">
<img src="${capture}" alt="" style="width:${CAPTURE_W * k}px;left:${-SCREEN_LEFT * k}px;top:0"></div>`;
}

/** The magnifier: a 150 px circle showing the capture's circle of radius r around (x, y). */
function magnifier(capture: string, { x, y, r }: StoreShot['lens']): string {
  const d = 150;
  const k = d / (2 * r);
  return `<div class="lens"><img src="${capture}" alt="" style="width:${CAPTURE_W * k}px;left:${d / 2 - x * k}px;top:${d / 2 - y * k}px"></div>`;
}

/**
 * Steps a box's font down from max to min px until its widest line fits the box and it is at most maxHeight tall; past
 * min, the page's title says OVERFLOW. It measures only once Nunito has loaded (the fallback font is narrower, so a line
 * that fits in it can overflow in Nunito), and by the text's own fractional width, not the box's rounded scrollWidth.
 */
const fitScript = (selector: string, max: number, min: number, maxHeight: number) => `<script>
  const box = document.querySelector('${selector}');
  const text = document.createRange();
  text.selectNodeContents(box);
  const fits = () => text.getBoundingClientRect().width <= box.clientWidth && box.offsetHeight <= ${maxHeight};
  document.fonts.load('900 ${max}px Nunito', box.textContent).then(() => document.fonts.ready).then(() => {
    let size = ${max};
    box.style.fontSize = size + 'px';
    while (!fits() && size > ${min}) { size -= 1; box.style.fontSize = size + 'px'; }
    document.title = fits() && document.fonts.check('900 ' + size + 'px Nunito') ? 'OK ' + size : 'OVERFLOW';
  });
</script>`;

function pictureHtml(lang: string, shot: StoreShot): string {
  const capture = dataUrl(storeInput(lang, shot.id), 'image/jpeg');
  const lines = pictureWords(lang).captions[shot.id].map(escapeHtml).join('<br>');
  return `<!doctype html>
<html lang="${lang}"><head><meta charset="utf-8"><title></title><style>
${faces}
html, body { margin: 0; width: ${W}px; height: ${H}px; overflow: hidden; }
body { position: relative; background: ${shot.colour}; font-family: Nunito, sans-serif; }
.cap { position: absolute; top: 34px; left: 10px; right: 10px; margin: 0; text-align: center; color: #fff;
  font-size: 36px; font-weight: 900; line-height: 1.08; white-space: nowrap; text-shadow: 0 3px 0 rgba(31, 36, 64, 0.45); }
.phone { position: absolute; left: 50%; top: 150px; transform: translateX(-50%); overflow: hidden;
  border: 9px solid ${ink}; border-radius: 38px; background: #eaf4ff; }
.lens { position: absolute; right: 14px; bottom: 70px; width: 150px; height: 150px; overflow: hidden; border-radius: 50%;
  border: 7px solid ${ink}; background: #fff; box-shadow: 0 8px 0 rgba(31, 36, 64, 0.25); }
img { position: absolute; max-width: none; }
</style></head><body>
<p class="cap">${lines}</p>
${phone(capture)}
${magnifier(capture, lensOf(shot, lang))}
${fitScript('.cap', 36, 28, 128)}
</body></html>`;
}

function graphicHtml(lang: string): string {
  const words = pictureWords(lang);
  const head = words.graphic.map(escapeHtml).join('<br>');
  const keys = words.keys.map((name, i) => `<span style="background:${rainbow[i]}">${escapeHtml(name)}</span>`).join('');
  return `<!doctype html>
<html lang="${lang}"><head><meta charset="utf-8"><title></title><style>
${faces}
html, body { margin: 0; width: ${FG_W}px; height: ${FG_H}px; overflow: hidden; }
body { position: relative; background: #1F5FBF; font-family: Nunito, sans-serif; color: #fff; }
.icon { position: absolute; left: 56px; top: 100px; width: 300px; height: 300px; border-radius: 64px; }
.text { position: absolute; left: 400px; top: 112px; width: 580px; }
h1 { margin: 0; font-size: 76px; font-weight: 900; line-height: 1.02; white-space: nowrap; text-shadow: 0 5px 0 rgba(9, 11, 24, 0.4); }
.keys { display: flex; gap: 10px; margin-top: 34px; }
.keys span { display: grid; place-items: center; width: 60px; height: 60px; border: 5px solid ${ink}; border-radius: 20px;
  color: ${ink}; font-size: 32px; font-weight: 900; box-shadow: 0 6px 0 ${ink}; }
</style></head><body>
<img class="icon" src="${iconUrl}" alt="">
<div class="text"><h1>${head}</h1><div class="keys">${keys}</div></div>
${fitScript('h1', 76, 56, 160)}
${keysFitScript(32, 20, 6)}
</body></html>`;
}

/**
 * Steps the seven keys' font down together from max to min px until the widest name ("Sol" in fixed do) stands inside its
 * key with air px on either side, so every key's name is one size (since 2026-12-18; single letters keep max). At 6 px
 * "Sol" is drawn at 29 px: at 32 it filled its key to within 5 px of the outline, cramped beside "Do". It runs after
 * fitScript has put the headline's size in the title and adds the keys' size to it, or makes it OVERFLOW.
 */
const keysFitScript = (max: number, min: number, air: number) => `<script>
  const keys = [...document.querySelectorAll('.keys span')];
  const width = (key) => { const r = document.createRange(); r.selectNodeContents(key); return r.getBoundingClientRect().width; };
  const keysFit = () => keys.every((key) => width(key) <= key.clientWidth - 2 * ${air});
  document.fonts.load('900 ${max}px Nunito', keys.map((k) => k.textContent).join('')).then(() => document.fonts.ready).then(() => {
    let size = ${max};
    const set = () => keys.forEach((key) => { key.style.fontSize = size + 'px'; });
    set();
    while (!keysFit() && size > ${min}) { size -= 1; set(); }
    const done = () => {
      if (!document.title) { setTimeout(done, 10); return; }
      document.title = document.title.startsWith('OK') && keysFit() ? document.title + ' ' + size : 'OVERFLOW';
    };
    done();
  });
</script>`;

/** Checks a page fits before photographing it: `sizes` is how many sizes its fit scripts measure (the graphic's two:
 * the headline and the keys), and a title with fewer is a page that never finished measuring. */
function draw(html: string, target: string, width: number, height: number, scale: number, name: string, lang: string, sizes = 1): void {
  const title = renderedTitle(html, width, height, scale);
  const measured = fitSizes(title, sizes);
  if (!measured) {
    console.error(`${name}: the words do not fit (${title || 'no answer from the page'}); shorten them in docs/release/play-listing/text/${lang}/pictures.json`);
    process.exit(1);
  }
  shoot(html, target, width, height, scale);
  console.log(`${name} (${measured.join(' ')} px)`);
}

const drawn: Record<string, unknown> = {};
for (const lang of LISTING_LANGS) {
  const t = pictureWords(lang);
  for (const shot of storeShots) {
    if (t.captions[shot.id].length > 2) {
      console.error(`${lang} ${shot.id}: a caption is one or two lines (docs/release/play-listing/text/${lang}/pictures.json)`);
      process.exit(1);
    }
  }
  mkdirSync(join(listing, 'screenshots', lang), { recursive: true });
  mkdirSync(join(listing, 'feature-graphic'), { recursive: true });
  for (const shot of storeShots) {
    const name = `screenshots/${lang}/${storeFile(shot.id)}.jpg`;
    draw(pictureHtml(lang, shot), join(listing, name), W, H, STORE_SCALE, name, lang);
  }
  draw(graphicHtml(lang), join(listing, 'feature-graphic', `${lang}.jpg`), FG_W, FG_H, 1, `feature-graphic/${lang}.jpg`, lang, 2);
  drawn[lang] = {
    captions: t.captions,
    graphic: t.graphic,
    keys: t.keys,
    shots: storeShots,
    inputs: storeInputPrints(lang),
    script: storeScriptPrints(),
    outputs: storeOutputPrints(lang),
  };
}
writeFileSync(join(listing, 'store.json'), `${JSON.stringify(drawn, null, 2)}\n`);
