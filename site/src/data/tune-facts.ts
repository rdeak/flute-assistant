// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// What the tune library page says about a tune, read from its MusicXML file when the site builds:
// its title, and enough about its first part to rate how hard and how long it is. The files are our
// own (site/public/musicxml), written by music21 or MuseScore, so a few regular expressions read
// them; no XML library. This module has no runtime import, so Node's test runner runs it as it is.

export type Level = 1 | 2 | 3;
export type Length = 1 | 2 | 3;

export interface TuneFacts {
  /** <work-title>, else <movement-title>, else null; entities decoded. */
  title: string | null;
  /**
   * The notes of the first part as a child plays them, which is what the app writes into a book: its repeats, endings
   * and D.C. al Fine written out, a tied note counted once. Not rests, a chord's other notes, grace or cue notes.
   */
  notes: number;
  eighths: boolean;
  /** A sixteenth or anything shorter. */
  sixteenths: boolean;
  dotted: boolean;
  /** A tie that starts (a stop alone is the end of one that started elsewhere). */
  ties: boolean;
  /** Any key other than C major / A minor. */
  keySignature: boolean;
  /** The first bar is a pickup (implicit="yes"). */
  pickup: boolean;
  /** A repeat sign or a first/second ending. */
  repeats: boolean;
  /** Highest minus lowest pitch in semitones, 0 with no pitched note. */
  span: number;
  /** 6/8, 9/8, 12/8, 2/2 or cut time. */
  compoundOrCut: boolean;
}

const STEPS: Record<string, number> = { C: 0, D: 2, E: 4, F: 5, G: 7, A: 9, B: 11 };
const SHORT_TYPES = new Set(['16th', '32nd', '64th', '128th', '256th', '512th', '1024th']);
const ENTITIES: Record<string, string> = { amp: '&', lt: '<', gt: '>', quot: '"', apos: "'" };

function decode(text: string): string {
  return text.replace(/&(#x[0-9a-f]+|#\d+|[a-z]+);/gi, (whole, name: string) => {
    if (name[0] === '#') {
      const code = name[1] === 'x' || name[1] === 'X' ? parseInt(name.slice(2), 16) : parseInt(name.slice(1), 10);
      // Past the last code point there is no character, and String.fromCodePoint throws: the text stays as written.
      return code <= 0x10ffff ? String.fromCodePoint(code) : whole;
    }
    return ENTITIES[name.toLowerCase()] ?? whole;
  });
}

function textOf(xml: string, element: string): string | null {
  const match = new RegExp(`<${element}(?:\\s[^>]*)?>([\\s\\S]*?)</${element}>`).exec(xml);
  if (!match) return null;
  const text = decode(match[1]).trim();
  return text === '' ? null : text;
}

function firstPart(xml: string): string {
  // `<part` followed by a space or `>`: not <part-list>, <part-name> or <score-part>.
  const match = /<part(?:\s[^>]*)?>([\s\S]*?)<\/part>/.exec(xml);
  return match ? match[1] : '';
}

function isCompoundOrCut(part: string): boolean {
  for (const [, attrs, body] of part.matchAll(/<time(\s[^>]*)?>([\s\S]*?)<\/time>/g)) {
    if (/symbol=["']cut["']/.test(attrs ?? '')) return true;
    const beats = Number(textOf(body, 'beats'));
    const beatType = Number(textOf(body, 'beat-type'));
    if (beatType === 8 && [6, 9, 12].includes(beats)) return true;
    if (beats === 2 && beatType === 2) return true;
  }
  return false;
}

function attr(tag: string, name: string): string | undefined {
  return new RegExp(`\\s${name}\\s*=\\s*["']([^"']*)["']`).exec(tag)?.[1];
}

/**
 * A bar's signs that send the player elsewhere, read as the app reads them (app: `data/musicxml/MusicXmlParser.kt`,
 * `domain/score/Repeats.kt`): keep the three in step, or the Length filter and a book disagree about a tune.
 */
interface BarSigns {
  repeatStart: boolean;
  /** How often the passage before the sign is played: 2 for a plain sign, 0 for none. */
  repeatEnd: number;
  /** The endings the bar belongs to: 1 for a first ending. */
  endings: Set<number>;
  fine: boolean;
  daCapo: boolean;
  /** D.S., a segno or a coda: a jump the app does not take. */
  jump: boolean;
}

function signsOf(bars: string[]): BarSigns[] {
  let open = new Set<number>(); // the ending a bar is in until its stop
  return bars.map((body) => {
    const bar: BarSigns = { repeatStart: false, repeatEnd: 0, endings: new Set(open), fine: false, daCapo: false, jump: false };
    for (const [tag] of body.matchAll(/<repeat\s[^>]*>/g)) {
      const times = (attr(tag, 'times') ?? '').trim();
      if (attr(tag, 'direction') === 'forward') bar.repeatStart = true;
      if (attr(tag, 'direction') === 'backward') bar.repeatEnd = Math.max(1, /^[+-]?\d+$/.test(times) ? Number(times) : 2);
    }
    for (const [tag] of body.matchAll(/<ending\s[^>]*>/g)) {
      const numbers = (attr(tag, 'number') ?? '').split(/[, ]/).filter((n) => /^\d+$/.test(n)).map(Number).filter((n) => n >= 1 && n <= 99);
      for (const n of numbers) bar.endings.add(n);
      open = new Set(attr(tag, 'type') === 'start' ? numbers : []);
    }
    for (const [tag] of body.matchAll(/<sound\s[^>]*>/g)) {
      if (attr(tag, 'dacapo') === 'yes') bar.daCapo = true;
      if (attr(tag, 'fine') !== undefined) bar.fine = true;
      if (['dalsegno', 'segno', 'coda', 'tocoda'].some((name) => attr(tag, name) !== undefined)) bar.jump = true;
    }
    if (/<(?:segno|coda)[\s/>]/.test(body)) bar.jump = true;
    for (const [, text] of body.matchAll(/<words(?:\s[^>]*)?>([\s\S]*?)<\/words>/g)) {
      const said = decode(text).trim().toLowerCase();
      if (said.startsWith('d.s') || said.startsWith('dal segno') || said.includes('coda')) bar.jump = true;
      else if (said.startsWith('d.c') || said.startsWith('da capo')) bar.daCapo = true;
      else if (said === 'fine') bar.fine = true;
    }
    return bar;
  });
}

/** The most bars a tune is played through, as in the app. */
const MAX_BARS = 1000;

/**
 * The bars' indexes in the order they are played, the repeats written out; null when a bar has a jump. The app's
 * `Repeats.order`, line for line: a repeat sign goes back to the last start sign, else to the bar after the last
 * passage repeated, else to the first bar; a bar of an ending is played on the passes its numbers name; a D.C. goes
 * back to the first bar once and plays to the Fine, taking no repeat again and of each group of endings the last.
 */
function playOrder(bars: BarSigns[]): number[] | null {
  if (bars.some((bar) => bar.jump)) return null;
  // For each bar in a run of bars in endings, the highest ending number of its run; 0 for a bar in no ending.
  const highest = bars.map(() => 0);
  for (let at = 0; at < bars.length; ) {
    if (bars[at].endings.size === 0) {
      at++;
      continue;
    }
    let end = at;
    while (end < bars.length && bars[end].endings.size > 0) end++;
    const most = Math.max(...bars.slice(at, end).flatMap((bar) => [...bar.endings]));
    highest.fill(most, at, end);
    at = end;
  }
  const order: number[] = [];
  let at = 0;
  let back = 0; // where a repeat sign goes back to
  let pass = 1; // which time through the passage this is
  let settled = false; // the passage behind is done: the next bar in no ending starts a new one
  let daCapo = false; // the D.C. was taken
  while (at < bars.length && order.length <= MAX_BARS) {
    const bar = bars[at];
    if (bar.endings.size === 0 && settled) {
      back = at;
      pass = 1;
      settled = false;
    }
    if (bar.repeatStart && back !== at) {
      back = at;
      pass = 1;
    }
    if (bar.endings.size > 0 && !(daCapo ? bar.endings.has(highest[at]) : bar.endings.has(pass))) {
      settled = true; // an ending not played this time: the walk goes on past it
      at++;
      continue;
    }
    order.push(at);
    if (daCapo && bar.fine) break;
    if (!daCapo && bar.repeatEnd > 0) {
      if (pass < Math.max(bar.repeatEnd, highest[at])) {
        pass++;
        at = back;
        settled = false; // back into the passage: an ending's first bar behind does not end it
        continue;
      }
      settled = true;
    }
    if (bar.endings.size > 0) settled = true;
    if (bar.daCapo && !daCapo) {
      daCapo = true;
      at = 0;
      continue;
    }
    at++;
  }
  return order;
}

export function readTuneFacts(xml: string): TuneFacts {
  const part = firstPart(xml);
  const facts: TuneFacts = {
    title: textOf(xml, 'work-title') ?? textOf(xml, 'movement-title'),
    notes: 0,
    eighths: false,
    sixteenths: false,
    dotted: false,
    ties: false,
    keySignature: [...part.matchAll(/<fifths>\s*(-?\d+)\s*<\/fifths>/g)].some(([, f]) => Number(f) !== 0),
    pickup: /^<measure\s[^>]*implicit=["']yes["']/.test(/<measure(?:\s[^>]*)?>/.exec(part)?.[0] ?? ''),
    repeats: /<(?:repeat|ending)\s/.test(part),
    span: 0,
    compoundOrCut: isCompoundOrCut(part),
  };
  let low = Infinity;
  let high = -Infinity;
  // A bar with nothing in it may be written `<measure/>`: it has no body.
  const bars = [...part.matchAll(/<measure(?:\s[^>]*?)?(?:\/>|>([\s\S]*?)<\/measure>)/g)].map(([, body]) => body ?? '');
  const played = bars.map(() => 0); // each bar's notes, a tied-on one being the note before it going on
  for (const [at, bar] of bars.entries()) {
    for (const [, body] of bar.matchAll(/<note(?:\s[^>]*)?>([\s\S]*?)<\/note>/g)) {
      if (/<(?:rest|chord|grace|cue)[\s/>]/.test(body)) continue;
      if (!/<tie\s[^>]*type=["']stop["']/.test(body)) played[at]++;
      const type = textOf(body, 'type');
      if (type === 'eighth') facts.eighths = true;
      if (type !== null && SHORT_TYPES.has(type)) facts.sixteenths = true;
      if (/<dot[\s/>]/.test(body)) facts.dotted = true;
      if (/<tie\s[^>]*type=["']start["']/.test(body)) facts.ties = true;
      const pitch = textOf(body, 'pitch');
      if (pitch !== null) {
        const step = STEPS[textOf(pitch, 'step') ?? ''];
        const octave = Number(textOf(pitch, 'octave'));
        const alter = Math.round(Number(textOf(pitch, 'alter') ?? 0));
        if (step !== undefined && Number.isFinite(octave)) {
          const midi = (octave + 1) * 12 + step + alter;
          low = Math.min(low, midi);
          high = Math.max(high, midi);
        }
      }
    }
  }
  if (high >= low) facts.span = high - low;
  // A jump (D.S., a coda) the app reads straight through, and then refuses: counted as written.
  const order = playOrder(signsOf(bars)) ?? bars.map((_, at) => at);
  facts.notes = order.reduce((sum, at) => sum + played[at], 0);
  return facts;
}

/** One point for each mark a beginner meets later, two for sixteenths: 0–1 is level 1, 2–4 level 2, 5 and more level 3. */
export function levelOf(facts: TuneFacts): Level {
  const points =
    Number(facts.eighths) +
    2 * Number(facts.sixteenths) +
    Number(facts.dotted) +
    Number(facts.ties) +
    Number(facts.keySignature) +
    Number(facts.pickup) +
    Number(facts.repeats) +
    Number(facts.span > 7) +
    Number(facts.span > 12) +
    Number(facts.compoundOrCut);
  return points <= 1 ? 1 : points <= 4 ? 2 : 3;
}

/** Up to 30 notes is short, up to 55 medium, more is long. */
export function lengthOf(facts: TuneFacts): Length {
  return facts.notes <= 30 ? 1 : facts.notes <= 55 ? 2 : 3;
}
