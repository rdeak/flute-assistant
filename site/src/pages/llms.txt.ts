// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// /llms.txt (llmstxt.org): the site in plain Markdown for AI assistants, built from the same words
// as the pages so the two never disagree. Its Play link is tagged `llms`, so the Play Console shows
// visits that came through an assistant.
import type { APIRoute } from 'astro';
import { languages, language, pagePath, playUrl, defaultLang, APP_NAME, PUBLISHER, CONTACT_EMAIL } from '../i18n';
import { describeLibrary } from '../data/library';
// One entry a published tune: the build refuses a file without its entry and an entry without its file.
import { entries } from '../data/tunes';
import { plainText } from '../i18n/inline';

export const GET: APIRoute = ({ site }) => {
  const t = language(defaultLang).strings;
  const abs = (path: string) => new URL(path, site).href;
  const lines = [
    `# ${APP_NAME}`,
    '',
    `> ${t.app.description}`,
    '',
    `${t.hero.chips.join('. ')}. ${t.hero.platform} (Android 7.0 or later). Made in Croatia by ${PUBLISHER}`,
    '',
    '## Features',
    '',
    ...t.app.features.map((f) => `- ${f}`),
    '',
    `## ${t.listen.title}`,
    '',
    ...t.listen.steps.map((s) => `- **${s.title}**: ${s.text}`),
    '',
    t.listen.why,
    '',
    `## ${t.access.title}`,
    '',
    ...t.access.items.map((a) => `- **${a.title}**: ${a.text}`),
    '',
    '## For parents',
    '',
    ...t.who.parents.points.map((p) => `- ${p}`),
    `- ${t.promises.items.map((p) => p.text).join('. ')}.`,
    '',
    '## For flute teachers',
    '',
    ...t.who.teachers.points.map((p) => `- ${p}`),
    '',
    '## Questions and answers',
    '',
    ...t.faq.items.flatMap((item) => [`### ${item.q}`, '', plainText(item.a), '']),
    '## Links',
    '',
    `- [${APP_NAME} on Google Play](${playUrl(defaultLang, 'llms')})`,
    ...languages.map((l) => `- [${APP_NAME} (${l.name})](${abs(pagePath(l.code, 'home'))})`),
    `- [${t.guide.title}](${abs(pagePath(defaultLang, 'guide'))}): ${t.guide.meta.description}`,
    `- [${t.tunes.title}](${abs(pagePath(defaultLang, 'tunes'))}): ${describeLibrary(t.tunes, defaultLang, entries.length)}`,
    `- [Privacy policy](${abs(pagePath(defaultLang, 'privacy'))})`,
    `- Contact: ${CONTACT_EMAIL}`,
    '',
  ];
  return new Response(lines.join('\n'), { headers: { 'Content-Type': 'text/markdown; charset=utf-8' } });
};
