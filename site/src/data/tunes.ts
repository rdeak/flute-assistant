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
  // Croatian Catholic Advent and Christmas hymns (the user, 2026-11-27), as the Archdiocese of Zagreb's songbook
  // sings them: "Pjevajte Gospodu pjesmu novu. Hrvatska liturgijska pjesmarica" (Zagreb), the number in each line:
  // its Advent and Christmas popijevke and its Christmas appendix (803-835a). Only the sung melody's upper voice was
  // set, read from the book's page: never its harmonisations or words. Dashed slurs (for some verses only) are left
  // out. A tune is transposed where the app cannot write the book's key or a note lies under D4. Where the app has
  // not the book's beat or value, the tune is written to sound the same: 4/2 barred in halves (2/2), 4/8 signed 2/4,
  // 406's 5/8 and Tiha noć's 6/8 (it has thirty-seconds) in values twice as long (5/4, 3/4). In 817 the long note
  // before the second refrain is a half and a rest, the notes after it being the organ's.
  // Left out: the newer composers' songs (Lešćan, Taclik, Žigrić, Vidaković, Dujić), Zajc's duet (835a), hymns that
  // are chant with no beat or a newer composer's, those whose beat changes or is not marked (369, 371, 395, 409,
  // 416-418, 806, 814, 815, 824), Visom leteć (366, origin not known), and two that repeat a tune already here (411
  // is 410's melody, 835 is sung to 424's).
  { file: "Padaj s neba.musicxml", source: 'Croatian Advent hymn, melody by Josip Vallinger (1846-1911). Public domain. Pjevajte Gospodu pjesmu novu, no. 362.' },
  { file: "Sine Božji.musicxml", source: 'Croatian Advent hymn from Cithara octochorda (editions 1701-1757). Public domain. Pjevajte Gospodu pjesmu novu, no. 363.' },
  { file: "Klikujte sada zanosno.musicxml", source: 'Croatian Advent hymn from Cithara octochorda (editions 1701-1757). Public domain. Pjevajte Gospodu pjesmu novu, no. 364.' },
  { file: "Evo, ide čas.musicxml", source: 'Croatian Advent hymn from Cithara octochorda (editions 1701-1757). Public domain. Pjevajte Gospodu pjesmu novu, no. 365.' },
  { file: "Poslan bi anđel Gabrijel.musicxml", source: 'Croatian Advent hymn from Cithara octochorda (editions 1701-1757). Public domain. Pjevajte Gospodu pjesmu novu, no. 368.' },
  { file: "Zlatnih krila.musicxml", source: 'Croatian Advent hymn from Cithara octochorda (editions 1701-1757). Public domain. Pjevajte Gospodu pjesmu novu, no. 370.' },
  { file: "O Marijo, ti sjajna zornice.musicxml", source: 'Croatian Advent hymn from Cithara octochorda (editions 1701-1757). Public domain. Pjevajte Gospodu pjesmu novu, no. 372.' },
  { file: "O rumena zoro jasna.musicxml", source: 'Croatian Advent hymn from Cithara octochorda (editions 1701-1757). Public domain. Pjevajte Gospodu pjesmu novu, no. 373.' },
  { file: "Kirie eleison.musicxml", source: 'Traditional Croatian Christmas hymn from Međimurje, written down 1820-1835, printed in 1850; sung as in the Hrvatski crkveni kantual, 1934 (Franjo Dugan, 1874-1948). Public domain. Pjevajte Gospodu pjesmu novu, no. 400.' },
  { file: "Svim na zemlji.musicxml", source: 'Traditional Croatian Christmas hymn, printed in Napivi bogoljubnih cerkvenih pisamah, 1850. Public domain. Pjevajte Gospodu pjesmu novu, no. 401.' },
  { file: "Radujte se, narodi.musicxml", source: 'Traditional Croatian Christmas hymn, printed in Napivi bogoljubnih cerkvenih pisamah, 1850. Public domain. Pjevajte Gospodu pjesmu novu, no. 402.' },
  { file: "Veselje ti navješćujem.musicxml", source: 'Traditional Croatian Christmas hymn, as in the Hrvatski crkveni kantual (1934); from Đ. Vejković\'s collection (19th century). Public domain. Pjevajte Gospodu pjesmu novu, no. 403.' },
  { file: "Rodio se Bog i čovjek.musicxml", source: 'Traditional Croatian Christmas hymn, as in the Hrvatski crkveni kantual (1934); from Đ. Vejković\'s collection (19th century). Public domain. Pjevajte Gospodu pjesmu novu, no. 404.' },
  { file: "O pastiri, vjerni čuvari.musicxml", source: 'Traditional Croatian Christmas hymn from Đ. Vejković\'s collection (19th century). Public domain. Pjevajte Gospodu pjesmu novu, no. 405.' },
  { file: "Dvorani neba.musicxml", source: 'Traditional Croatian Christmas hymn, printed in Napivi bogoljubnih cerkvenih pisamah, 1850. Public domain. Pjevajte Gospodu pjesmu novu, no. 407.' },
  { file: "O Betleme.musicxml", source: 'Traditional Croatian Christmas hymn, printed in Napivi bogoljubnih cerkvenih pisamah, 1850. Public domain. Pjevajte Gospodu pjesmu novu, no. 408.' },
  { file: "U to vrijeme godišta.musicxml", source: 'Traditional Croatian Christmas folk melody from Dalmatia. Public domain. Pjevajte Gospodu pjesmu novu, no. 410.' },
  { file: "Va se vrime godišća (Omišalj).musicxml", source: 'Traditional Croatian Christmas folk melody from Omišalj on the island of Krk. Public domain. Pjevajte Gospodu pjesmu novu, no. 412.' },
  { file: "Va se vrime godišća (Bakar).musicxml", source: 'Traditional Croatian Christmas folk melody from Bakar. Public domain. Pjevajte Gospodu pjesmu novu, no. 413.' },
  { file: "U se vrime godišća (Murter).musicxml", source: 'Traditional Croatian Christmas folk melody from the island of Murter. Public domain. Pjevajte Gospodu pjesmu novu, no. 414.' },
  { file: "U se vrijeme godišta (Trogir).musicxml", source: 'Traditional Croatian Christmas folk melody from Trogir. Public domain. Pjevajte Gospodu pjesmu novu, no. 415.' },
  { file: "Narodi nam se.musicxml", source: 'Old Croatian Christmas hymn, cited in Cithara octochorda (1701); sung as in the Hrvatski crkveni kantual (1934). Public domain. Pjevajte Gospodu pjesmu novu, no. 420.' },
  { file: "Kada zvijezda divna.musicxml", source: 'Traditional Croatian hymn for the Three Kings from Đ. Vejković\'s collection (19th century). Public domain. Pjevajte Gospodu pjesmu novu, no. 423.' },
  { file: "Tri kralja jahahu.musicxml", source: 'Traditional Croatian folk melody for the Three Kings from Kastav. Public domain. Pjevajte Gospodu pjesmu novu, no. 424.' },
  { file: "U se vrijeme godišta (Istra).musicxml", source: 'Traditional Croatian Christmas folk melody from Istria. Public domain. Pjevajte Gospodu pjesmu novu, no. 424a.' },
  { file: "Zdravo budi, mladi Kralju.musicxml", source: 'Traditional Croatian Christmas folk melody from Međimurje. Public domain. Pjevajte Gospodu pjesmu novu, no. 406.' },
  { file: "Zdravo budi, dijete drago.musicxml", source: 'Old Croatian Christmas hymn from the Pauline songbook (Pavlinska pjesmarica; the Pauline order was dissolved in Croatia in 1786). Public domain. Pjevajte Gospodu pjesmu novu, no. 803.' },
  { file: "Ljubljeni Jezušek.musicxml", source: 'Croatian Christmas hymn from Cithara octochorda (editions 1701-1757). Public domain. Pjevajte Gospodu pjesmu novu, no. 804.' },
  { file: "Kad Djeva milost dobila.musicxml", source: 'Croatian Christmas hymn from Cithara octochorda (editions 1701-1757). Public domain. Pjevajte Gospodu pjesmu novu, no. 805.' },
  { file: "Spavaj, sinko.musicxml", source: 'Croatian Christmas hymn from Cithara octochorda (editions 1701-1757). Public domain. Pjevajte Gospodu pjesmu novu, no. 807.' },
  { file: "Spavaj, spavaj, Djetiću.musicxml", source: 'Croatian Christmas hymn from Cithara octochorda (editions 1701-1757). Public domain. Pjevajte Gospodu pjesmu novu, no. 808.' },
  { file: "Danas se čuje.musicxml", source: 'Traditional Croatian Christmas folk melody from Podunavlje, the Croatian Danube country. Public domain. Pjevajte Gospodu pjesmu novu, no. 810.' },
  { file: "O pastiri, čudo novo.musicxml", source: 'Traditional Croatian Christmas folk melody from Slavonia. Public domain. Pjevajte Gospodu pjesmu novu, no. 811.' },
  { file: "Veseli se, Majko Božja.musicxml", source: 'Traditional Croatian Christmas folk melody from Dalmatia. Public domain. Pjevajte Gospodu pjesmu novu, no. 812.' },
  { file: "Svanu nam.musicxml", source: 'Traditional Croatian Christmas folk melody from the country around Zadar. Public domain. Pjevajte Gospodu pjesmu novu, no. 813.' },
  { file: "Bog se rodi.musicxml", source: 'Traditional Croatian Christmas folk melody from Istria. Public domain. Pjevajte Gospodu pjesmu novu, no. 816.' },
  { file: "Hote o ljudi sim.musicxml", source: 'Traditional Croatian Christmas folk melody from Jastrebarsko. Public domain. Pjevajte Gospodu pjesmu novu, no. 817.' },
  { file: "Potecite, pastiri.musicxml", source: 'Traditional Croatian Christmas folk melody from Samobor. Public domain. Pjevajte Gospodu pjesmu novu, no. 818.' },
  { file: "Prva je vura te noči.musicxml", source: 'Traditional Croatian Christmas folk melody from Turopolje. Public domain. Pjevajte Gospodu pjesmu novu, no. 819.' },
  { file: "Sklopi blage očice.musicxml", source: 'Traditional Croatian Christmas folk melody from Lupoglav. Public domain. Pjevajte Gospodu pjesmu novu, no. 820.' },
  { file: "Dete milo.musicxml", source: 'Traditional Croatian Christmas folk melody from Međimurje. Public domain. Pjevajte Gospodu pjesmu novu, no. 821.' },
  { file: "O kakva to svetlost.musicxml", source: 'Traditional Croatian Christmas folk melody from Međimurje. Public domain. Pjevajte Gospodu pjesmu novu, no. 822.' },
  { file: "Dođite sad mladenci.musicxml", source: 'Traditional Croatian Christmas folk melody from Podravina. Public domain. Pjevajte Gospodu pjesmu novu, no. 823.' },
  { file: "Diva Mati.musicxml", source: 'Traditional Croatian Christmas folk melody from Bačka. Public domain. Pjevajte Gospodu pjesmu novu, no. 825.' },
  { file: "Spavaj mali Božiću.musicxml", source: 'Traditional Croatian Christmas folk melody from Bačka. Public domain. Pjevajte Gospodu pjesmu novu, no. 826.' },
  { file: "Oj, pastiri.musicxml", source: 'Traditional Croatian Christmas folk melody from Bačka. Public domain. Pjevajte Gospodu pjesmu novu, no. 827.' },
  { file: "Čestit svijetu.musicxml", source: 'Traditional Croatian Christmas folk melody. Public domain. Pjevajte Gospodu pjesmu novu, no. 828.' },
  { file: "Djetešce nam se rodilo.musicxml", source: 'Melody by Fortunat Pintarić (1798-1867). Public domain. Pjevajte Gospodu pjesmu novu, no. 829.' },
  { file: "Radosna je nam vura.musicxml", source: 'Melody by Fortunat Pintarić (1798-1867). Public domain. Pjevajte Gospodu pjesmu novu, no. 830.' },
  { file: "Nebo, daj oku.musicxml", source: 'Melody by Fortunat Pintarić (1798-1867). Public domain. Pjevajte Gospodu pjesmu novu, no. 831.' },
  { file: "Pristupite vjerni.musicxml", source: 'Adeste fideles, an 18th-century carol (the songbook names J. Reading with a question mark; it is also credited to John Francis Wade, who died in 1786). Public domain. Pjevajte Gospodu pjesmu novu, no. 832.' },
  { file: "Mehki snežek.musicxml", source: 'Traditional French Christmas carol with the refrain Gloria in excelsis Deo. Public domain. Pjevajte Gospodu pjesmu novu, no. 833.' },
  { file: "Tiha noć.musicxml", source: 'Franz Xaver Gruber (1787-1863), Stille Nacht, 1818. Public domain. Pjevajte Gospodu pjesmu novu, no. 834.' },
];
