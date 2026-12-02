// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// A link inside a plain string of words: [[the words]] or [[the words|page]] become a link on the page, and plain words everywhere the text
// is not a page (the FAQ's structured data, llms.txt).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { inlineParts, plainText } from '../src/i18n/inline.ts';

test('inlineParts splits the words around a marked link', () => {
  assert.deepEqual(inlineParts('The easiest way is the [[tune library]] on this website.'), [
    { text: 'The easiest way is the ' },
    { text: 'tune library', link: 'tunes' },
    { text: ' on this website.' },
  ]);
});

test('inlineParts leaves a string without a link whole', () => {
  assert.deepEqual(inlineParts('No link here.'), [{ text: 'No link here.' }]);
});

test('a link names its page after a bar: the guide, or the tune library by default', () => {
  assert.deepEqual(inlineParts('Read the [[practice guide|guide]] and the [[tune library|tunes]].'), [
    { text: 'Read the ' },
    { text: 'practice guide', link: 'guide' },
    { text: ' and the ' },
    { text: 'tune library', link: 'tunes' },
    { text: '.' },
  ]);
});

test('plainText drops the markers and keeps the words', () => {
  assert.equal(plainText('Open the [[tune library]] now.'), 'Open the tune library now.');
  assert.equal(plainText('No link here.'), 'No link here.');
  assert.equal(plainText('The [[practice guide|guide]] helps.'), 'The practice guide helps.');
});
