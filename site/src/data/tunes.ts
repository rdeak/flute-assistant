// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// One entry for every tune in public/musicxml. The tune library page lists the files; an entry says
// what the file cannot: where the melody comes from and why we may publish it.
//
// `source` is that line, for example "Traditional English nursery rhyme, 18th century. Public
// domain." Only melodies free to publish: never a method book's own piece, nor a song still in
// copyright. (The user, 2026-11-26: the public-domain melodies of The Fife Book's files are kept in
// the book's setting; its own pieces and the songs in copyright were dropped.) A file with no entry, an entry with no file, or an empty source stops `npm run build`,
// so the site is not published (`npm run dev` and TUNES_DRAFT=1 only warn). Write a source only for
// a tune you can vouch for.
//
// `title` replaces the file's own <work-title> in a language (a Croatian name, say); `level`
// replaces the level worked out from the notes (src/data/tune-facts.ts) where it rates a tune wrong.

import type { Lang } from '../i18n';
import type { Level } from './tune-facts';

export interface TuneEntry {
  /** The file's name in public/musicxml. */
  file: string;
  /** Where the melody comes from and why it may be published. */
  source: string;
  title?: Partial<Record<Lang, string>>;
  level?: Level;
}

export const entries: TuneEntry[] = [
  { file: "Aunt Nancy.musicxml", source: 'American folk song ("Go Tell Aunt Rhody"); its melody is from Jean-Jacques Rousseau\'s opera Le Devin du village, 1752. Public domain.' },
  { file: "Bolero.musicxml", source: 'Maurice Ravel, Boléro, 1928. Public domain (Ravel died in 1937).' },
  { file: "Cockles and Mussels.musicxml", source: 'Irish song "Molly Malone", first published in 1883. Public domain.' },
  { file: "Frère Jacques.musicxml", source: 'Traditional French round, 18th century. Public domain.' },
  { file: "Grand Old Duke of York.musicxml", source: 'Traditional English nursery rhyme. Public domain.' },
  { file: "Hickory Dickory Dock.musicxml", source: 'Traditional English nursery rhyme, 18th century. Public domain.' },
  { file: "Hot Cross Buns.musicxml", source: 'Traditional English nursery rhyme, 18th century. Public domain.' },
  { file: "Humming Song.musicxml", source: 'Robert Schumann, Album for the Young, Op. 68 No. 3, 1848. Public domain.' },
  { file: "Huron Indian Carol.musicxml", source: 'The Huron Carol, about 1642, on a French folk melody. Public domain.' },
  { file: "Irish Washerwoman.musicxml", source: 'Traditional Irish jig. Public domain.' },
  { file: "Jingle Bells.musicxml", source: 'James Lord Pierpont, 1857. Public domain.' },
  { file: "La Mourisque.musicxml", source: 'Tielman Susato, 1551. Public domain.' },
  { file: "Land of the Silver Birch.musicxml", source: 'Traditional Canadian folk song. Public domain.' },
  { file: "Largo from New World Symphony.musicxml", source: 'Antonín Dvořák, Symphony No. 9 "From the New World", 1893. Public domain.' },
  { file: "Lavender's Blue.musicxml", source: 'Traditional English folk song, 17th century. Public domain.' },
  { file: "Loch Lomond.musicxml", source: 'Traditional Scottish song, first published in 1841. Public domain.' },
  { file: "London's Burning.musicxml", source: 'Traditional English round. Public domain.' },
  { file: "Merrily We Roll Along.musicxml", source: 'Traditional American melody (the tune of "Mary Had a Little Lamb"), 19th century. Public domain.' },
  { file: "Minuet from Figaro.musicxml", source: 'Wolfgang Amadeus Mozart, The Marriage of Figaro, 1786. Public domain.' },
  { file: "Mocking Bird Song.musicxml", source: 'American folk melody, 19th century. Public domain.' },
  { file: "Morning from Peer Gynt.musicxml", source: 'Edvard Grieg, Peer Gynt, 1875. Public domain.' },
  { file: "O How Lovely Is the Evening.musicxml", source: 'Traditional German round. Public domain.' },
  { file: "O Little Town.musicxml", source: '"O Little Town of Bethlehem", Christmas carol, 1868. Public domain.' },
  { file: "Ode to Joy.musicxml", source: 'Ludwig van Beethoven, Symphony No. 9, 1824. Public domain.' },
  { file: "Old MacDonald Had a Farm.musicxml", source: 'Traditional song. Public domain.' },
  { file: "Row Row Row Your Boat.musicxml", source: 'Traditional nursery rhyme, first published in 1852. Public domain.' },
  { file: "Skye Boat Song.musicxml", source: 'Traditional Scottish melody; words 1884. Public domain.' },
  { file: "Spring from the Four Seasons.musicxml", source: 'Antonio Vivaldi, The Four Seasons, 1725. Public domain.' },
  { file: "The First Nowell.musicxml", source: 'Traditional English carol. Public domain.' },
  { file: "The Holly and the Ivy.musicxml", source: 'Traditional English carol. Public domain.' },
  { file: "Turn the Glasses Over.musicxml", source: 'Traditional American play-party song. Public domain.' },
  { file: "Twinkle, Twinkle.musicxml", source: 'French melody "Ah! vous dirai-je, maman", 1761. Public domain.' },
  { file: "We Three Kings.musicxml", source: 'John Henry Hopkins Jr., 1857. Public domain.' },
  { file: "When the Saints.musicxml", source: '"When the Saints Go Marching In", traditional spiritual. Public domain.' },
];
