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
  /** Sounding notes of the first part: not rests, not a chord's other notes, not grace or cue notes. */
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
      return Number.isFinite(code) ? String.fromCodePoint(code) : whole;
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
  for (const [, body] of part.matchAll(/<note(?:\s[^>]*)?>([\s\S]*?)<\/note>/g)) {
    if (/<(?:rest|chord|grace|cue)[\s/>]/.test(body)) continue;
    facts.notes++;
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
  if (high >= low) facts.span = high - low;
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
