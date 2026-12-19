// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// The scales and arpeggios on the tune library page (specs docs/superpowers/specs/2026-12-02-library-scales-design.md and
// 2026-12-02-library-scales-grades-3-5-design.md: Grades 1 to 5, the chromatic scales and the sevenths as rows of their own):
// public/scales and its list, src/data/scales.json, are written by the app's own engraver and writer
// (LibraryScales, app/src/test/.../data/musicxml/, run with WRITE_SCALES=1), never by hand. Here: reading the list,
// the gate that keeps the list and the folder in step and the keys' names in each language (a file's address is
// library.ts's `hrefFor`, in the `scales` folder).
//
// Runtime imports carry `.ts` so Node's test runner can load this file as it is.

import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import type { Lang, Strings } from '../i18n';
import { isTuneFile, same } from './library.ts';

export type ScaleMode = 'major' | 'natural' | 'harmonic' | 'melodic';
/** A scale (with its arpeggio), a chromatic scale, or a seventh (since 2026-12-03, Grades 3 to 5). */
export type ScaleKind = 'scale' | 'chromatic' | 'dominantSeventh' | 'diminishedSeventh';
export type ScaleSpan = 'octave' | 'twelfth' | 'twoOctaves';

/** A scale's or an arpeggio's two files in public/scales. */
export interface ScaleFiles {
  tongued: string;
  slurred: string;
}

/** A row of a grade's table: a scale, and its arpeggio on the first row of its key and span (null on the others). */
export interface ScaleRow {
  kind: ScaleKind;
  /** The first note; a dominant seventh's key, whose dominant it starts on. */
  tonic: { letter: string; alter: number };
  /** Null for a chromatic scale and a diminished seventh, which have no key. */
  mode: ScaleMode | null;
  span: ScaleSpan;
  scale: ScaleFiles;
  arpeggio: ScaleFiles | null;
}

export interface ScaleGrade {
  grade: number;
  rows: ScaleRow[];
}

export type ScaleWords = Strings['tunes']['scales'];

const FOLDER = 'public/scales';
const LIST = 'src/data/scales.json';

/** The list as the tool wrote it, read from the site's folder (the build and the tests both run in site/). */
export function loadScales(): ScaleGrade[] {
  return (JSON.parse(readFileSync(join(process.cwd(), LIST), 'utf8')) as { grades: ScaleGrade[] }).grades;
}

/** What keeps the scales from being published, one sentence each: an empty list means they may be. */
export function checkScales(files: string[], grades: ScaleGrade[]): string[] {
  const problems: string[] = [];
  const present = new Set<string>();
  for (const file of files) {
    if (file.startsWith('.')) continue;
    if (!isTuneFile(file)) problems.push(`${file}: not a .musicxml file (${FOLDER} holds only scales)`);
    else present.add(same(file));
  }
  const listed = new Set<string>();
  for (const { rows } of grades) {
    for (const row of rows) {
      for (const files of [row.scale, row.arpeggio]) {
        if (files === null) continue;
        for (const file of [files.tongued, files.slurred]) {
          listed.add(same(file));
          if (!present.has(same(file))) problems.push(`${file}: in ${LIST} with no file in ${FOLDER}`);
        }
      }
    }
  }
  for (const file of present) if (!listed.has(file)) problems.push(`${file}: in ${FOLDER} but not in ${LIST}`);
  return problems;
}

/**
 * How a language names a key's note, as the app's `note_names_*` arrays do: English letters (C♯, B♭); Croatian and
 * German the letters with H for B and B for B♭ (cis, es, as, des), a major's name capitalised and a minor's in lower
 * case, joined to its word by a hyphen; Spanish, Italian and French fixed do (Do Re Mi Fa Sol La Si, French Ré, then ♯
 * or ♭), always capitalised, joined by a space.
 */
export const noteStyle: Record<Lang, 'letters' | 'germanic' | 'fixedDo'> = {
  en: 'letters',
  hr: 'germanic',
  de: 'germanic',
  es: 'fixedDo',
  it: 'fixedDo',
  fr: 'fixedDo',
};

/**
 * "G major", "A minor, natural"; "Chromatic scale on C♯", "Dominant seventh in G", "Diminished seventh on E♭". In
 * Croatian "G-dur", "a-mol, prirodna", "Kromatska ljestvica od cis", "Dominantni septakord u G-duru", "Smanjeni septakord
 * od es" (H for B, B for B♭, fis, es, as), in German "G-Dur", "h-Moll, natürlich"; in fixed do "Sol mayor", "Fa♯
 * mineur, mélodique". Every minor names its form: all three are on the page.
 */
export function scaleName(row: Pick<ScaleRow, 'tonic' | 'mode' | 'kind'>, lang: Lang, words: ScaleWords): string {
  const style = noteStyle[lang];
  const { letter, alter } = row.tonic;
  const lower =
    style === 'germanic' ? germanicNote(letter, alter) : style === 'fixedDo' ? fixedDoNote(letter, alter, lang) : englishNote(letter, alter);
  const upper = lower.charAt(0).toUpperCase() + lower.slice(1);
  switch (row.kind) {
    case 'chromatic':
      return words.chromatic.replace('{note}', lower);
    case 'diminishedSeventh':
      return words.diminishedSeventh.replace('{note}', lower);
    case 'dominantSeventh':
      return words.dominantSeventh.replace('{Note}', upper);
    default: {
      const major = row.mode === 'major';
      const form = row.mode === null || major ? '' : `, ${words[row.mode]}`;
      if (style === 'germanic') return `${major ? upper : lower}-${major ? words.major : words.minor}${form}`;
      return `${upper} ${major ? words.major : words.minor}${form}`;
    }
  }
}

const accidental = (alter: number) => (alter === 1 ? '♯' : alter === -1 ? '♭' : '');

/** A note's English name: the letter, ♯ or ♭. */
function englishNote(letter: string, alter: number): string {
  return `${letter}${accidental(alter)}`;
}

/** A note's fixed-do name: Do Re Mi Fa Sol La Si (French Ré), ♯ or ♭. */
function fixedDoNote(letter: string, alter: number, lang: Lang): string {
  const names: Record<string, string> = { C: 'Do', D: lang === 'fr' ? 'Ré' : 'Re', E: 'Mi', F: 'Fa', G: 'Sol', A: 'La', B: 'Si' };
  return `${names[letter]}${accidental(alter)}`;
}

/**
 * A download's name for a screen reader, which reads links out of their card: "Grade 1, F major, one octave, Scale,
 * tongued". It holds the visible word (tongued, slurred), and the grade and range keep two keys' links apart.
 */
export function scaleLinkLabel(
  link: { grade: number; name: string; span: ScaleSpan; kind: string; slurred: boolean },
  words: ScaleWords,
): string {
  const grade = words.grade.replace('{n}', String(link.grade));
  const kind = link.kind === '' ? '' : `${link.kind}, `; // a chromatic scale or a seventh: its name says what it is
  return `${grade}, ${link.name}, ${words[link.span]}, ${kind}${link.slurred ? words.slurred : words.tongued}`;
}

/** A note's Croatian or German name in lower case: c d e f g a h, cis fis, b (B♭), es as (E♭ A♭), des ges. */
function germanicNote(letter: string, alter: number): string {
  const base = letter === 'B' ? 'h' : letter.toLowerCase();
  if (alter === 1) return `${base}is`;
  if (alter === -1) {
    if (letter === 'B') return 'b';
    if (letter === 'E' || letter === 'A') return `${base}s`;
    return `${base}es`;
  }
  return base;
}
