// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

// One entry for every tune in public/musicxml. The tune library page lists the files; an entry says
// what the file cannot: where the melody comes from and why we may publish it.
//
// `source` is that line, for example "Traditional English nursery rhyme, set by Bertlab. Public
// domain." Only melodies free to publish, set by us: never a method book's own piece or its setting
// of a tune. A file with no entry, an entry with no file, or an empty source stops `npm run build`,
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
  { file: "A Duet.musicxml", source: '' },
  { file: "A Little Tune.musicxml", source: '' },
  { file: "A Sunny Day.musicxml", source: '' },
  { file: "Amazing Grace.musicxml", source: '' },
  { file: "Andrew's Song.musicxml", source: '' },
  { file: "Aunt Nancy.musicxml", source: '' },
  { file: "Bicycle Ride.musicxml", source: '' },
  { file: "Birdie Song.musicxml", source: '' },
  { file: "Bolero.musicxml", source: '' },
  { file: "Brian Boru's March.musicxml", source: '' },
  { file: "Calm Crossing.musicxml", source: '' },
  { file: "Clown Dance.musicxml", source: '' },
  { file: "Cockles and Mussels.musicxml", source: '' },
  { file: "Dance of the Cuckoos.musicxml", source: '' },
  { file: "Doppy's Leg.musicxml", source: '' },
  { file: "Edelweiss.musicxml", source: '' },
  { file: "Emma's Etude.musicxml", source: '' },
  { file: "Farmyard Serenade.musicxml", source: '' },
  { file: "Float Away.musicxml", source: '' },
  { file: "Folk Song.musicxml", source: '' },
  { file: "Four Four.musicxml", source: '' },
  { file: "Frère Jacques.musicxml", source: '' },
  { file: "Gaubie's Lament.musicxml", source: '' },
  { file: "German Dance.musicxml", source: '' },
  { file: "Grand Old Duke of York.musicxml", source: '' },
  { file: "Hey, Little Bull.musicxml", source: '' },
  { file: "Hickory Dickory Dock.musicxml", source: '' },
  { file: "Hot Cross Buns.musicxml", source: '' },
  { file: "Humming Song.musicxml", source: '' },
  { file: "Huron Indian Carol.musicxml", source: '' },
  { file: "I Like Ice Cream and.musicxml", source: '' },
  { file: "I'm Going Home.musicxml", source: '' },
  { file: "I've Got Rhythm.musicxml", source: '' },
  { file: "Irish Tune.musicxml", source: '' },
  { file: "Irish Washerwoman.musicxml", source: '' },
  { file: "Jingle Bells.musicxml", source: '' },
  { file: "Joan Glover.musicxml", source: '' },
  { file: "La Mourisque.musicxml", source: '' },
  { file: "Land of the Silver Birch.musicxml", source: '' },
  { file: "Largo from New World Symphony.musicxml", source: '' },
  { file: "Lavender's Blue.musicxml", source: '' },
  { file: "Li'l Liza Jane.musicxml", source: '' },
  { file: "Little Bird.musicxml", source: '' },
  { file: "Loch Lomond.musicxml", source: '' },
  { file: "London's Burning.musicxml", source: '' },
  { file: "Merrily We Roll Along.musicxml", source: '' },
  { file: "Minuet from Figaro.musicxml", source: '' },
  { file: "Minuetto.musicxml", source: '' },
  { file: "Mocking Bird Song.musicxml", source: '' },
  { file: "Morning from Peer Gynt.musicxml", source: '' },
  { file: "O How Lovely Is the Evening.musicxml", source: '' },
  { file: "O Little Town.musicxml", source: '' },
  { file: "Ode to Joy.musicxml", source: '' },
  { file: "Old MacDonald Had a Farm.musicxml", source: '' },
  { file: "Popeye the Sailor Man.musicxml", source: '' },
  { file: "Rabbits on the Roundabout.musicxml", source: '' },
  { file: "Rebecca's Tune.musicxml", source: '' },
  { file: "Rigadoon.musicxml", source: '' },
  { file: "Round'n'round'n.musicxml", source: '' },
  { file: "Row Row Row Your Boat.musicxml", source: '' },
  { file: "Silver Moonlight.musicxml", source: '' },
  { file: "Skye Boat Song.musicxml", source: '' },
  { file: "Sophie's Song.musicxml", source: '' },
  { file: "Spring from the Four Seasons.musicxml", source: '' },
  { file: "Stamp a Foot.musicxml", source: '' },
  { file: "Taffie's Waltz.musicxml", source: '' },
  { file: "The Cuckoo.musicxml", source: '' },
  { file: "The First Nowell.musicxml", source: '' },
  { file: "The Holly and the Ivy.musicxml", source: '' },
  { file: "Tony's Scared!.musicxml", source: '' },
  { file: "Turn the Glasses Over.musicxml", source: '' },
  { file: "Twinkle, Twinkle.musicxml", source: '' },
  { file: "We Three Kings.musicxml", source: '' },
  { file: "When the Saints.musicxml", source: '' },
];
