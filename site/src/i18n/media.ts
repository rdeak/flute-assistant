// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// The Play listing's pictures (docs/release/play-listing), which the site shows as they are:
// a release that renews the screenshots renews the site.
import type { ImageMetadata } from 'astro';
import type { FeatureId, Lang } from './index';
import { defaultLang } from './index';
import { storeShotFile } from '../data/shots';
import { cardShot, cornerShot, type GuideCardId } from '../data/guide';
import type { OgPage } from '../data/og';
import icon from '../../../docs/release/play-listing/icon-512.png';
import featureGraphic from '../../../docs/release/play-listing/feature-graphic-1024x500.png';

export { icon, featureGraphic };

const shots = import.meta.glob<ImageMetadata>(
  '../../../docs/release/play-listing/screenshots/*/*.jpg',
  { eager: true, import: 'default' },
);

const tabletShots = import.meta.glob<ImageMetadata>(
  '../../../docs/release/play-listing/screenshots-tablet/10-inch/*/*.jpg',
  { eager: true, import: 'default' },
);

/** The phone screenshot of a tab in a language, or in English when that language has none. */
export function screenshot(lang: Lang, id: FeatureId): ImageMetadata {
  const key = (l: string) => `../../../docs/release/play-listing/screenshots/${l}/${storeShotFile[id]}.jpg`;
  const shot = shots[key(lang)] ?? shots[key(defaultLang)];
  if (!shot) throw new Error(`No screenshot for ${id} in ${lang} or ${defaultLang}`);
  return shot;
}

/** The 10-inch tablet screenshot (sideways) of a tab, or the English one. */
export function tabletScreenshot(lang: Lang, id: FeatureId): ImageMetadata {
  const key = (l: string) =>
    `../../../docs/release/play-listing/screenshots-tablet/10-inch/${l}/${storeShotFile[id]}.jpg`;
  const shot = tabletShots[key(lang)] ?? tabletShots[key(defaultLang)];
  if (!shot) throw new Error(`No tablet screenshot for ${id} in ${lang} or ${defaultLang}`);
  return shot;
}

// The guide's own pictures (tools/play-screenshots.sh guide, and four drawn ones: site/README.md).
const guideShots = import.meta.glob<ImageMetadata>('../assets/guide/*/*.jpg', { eager: true, import: 'default' });

/** One of the guide's own pictures by its name, in a language or else in English. */
function ownShot(lang: Lang, name: string): ImageMetadata {
  const key = (l: string) => `../assets/guide/${l}/${name}.jpg`;
  const picture = guideShots[key(lang)] ?? guideShots[key(defaultLang)];
  if (!picture) throw new Error(`No guide picture ${name} in ${lang} or ${defaultLang}`);
  return picture;
}

/** The picture of a card of the practice guide in a language, or the English one: a tab's store screenshot or one of the guide's own. */
export function guideShot(lang: Lang, id: GuideCardId): ImageMetadata {
  const shot = cardShot[id];
  return 'store' in shot ? screenshot(lang, shot.store) : ownShot(lang, shot.guide);
}

// The link-preview cards (scripts/og-cards.ts, src/data/og.ts).
const ogCardFiles = import.meta.glob<ImageMetadata>('../assets/og/*/*.jpg', { eager: true, import: 'default' });

/** The link-preview card of a page in a language; none when the language has no cards yet (a new language's first build). */
export function ogCard(lang: Lang, page: OgPage): ImageMetadata | undefined {
  return ogCardFiles[`../assets/og/${lang}/${page}.jpg`];
}

/** The picture of the guide's grown-ups' corner (the credits) in a language, or the English one. */
export function guideCornerShot(lang: Lang): ImageMetadata {
  return ownShot(lang, cornerShot);
}
