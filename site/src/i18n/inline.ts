// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// A link inside a plain string of words (since 2026-12-02, the FAQ's ways to the tune library and the practice guide):
// [[the words]] link to the tune library, [[the words|guide]] to the practice guide. Where the text is not a page (the
// FAQ's structured data, llms.txt) the words stay plain.

/** The pages a marked link can go to. */
export type InlineTarget = 'tunes' | 'guide';

export interface InlinePart {
  text: string;
  /** Set on a link: the page it goes to. */
  link?: InlineTarget;
}

const marked = /\[\[([^\]|]+)(?:\|(tunes|guide))?\]\]/g;

/** The words before, of and after each marked link, in order; a string with no marker is one plain part. */
export function inlineParts(text: string): InlinePart[] {
  const parts: InlinePart[] = [];
  let at = 0;
  for (const match of text.matchAll(marked)) {
    if (match.index > at) parts.push({ text: text.slice(at, match.index) });
    parts.push({ text: match[1], link: (match[2] as InlineTarget | undefined) ?? 'tunes' });
    at = match.index + match[0].length;
  }
  if (at < text.length) parts.push({ text: text.slice(at) });
  return parts;
}

/** The words without the markers. */
export function plainText(text: string): string {
  return inlineParts(text)
    .map((part) => part.text)
    .join('');
}
