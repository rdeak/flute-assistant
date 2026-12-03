// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

import type { Strings } from './types';
// With its extension, so a script or a test run by node alone can import this file.
import { guideEn } from './guide/en.ts';

// British English, like the app. The home page and the store pictures' words describe the app as its captures show it
// (tools/play-screenshots.sh, then npm run store-shots): when a tab changes, both change together.
export const en: Strings = {
  meta: {
    title: 'Flute Assistant: flute tuner, metronome and notes for kids',
    description:
      'Free Android flute app for kids that listens as they play. No ads, works offline: a tuner, an animal metronome, note games and fingerings.',
  },
  skipLink: 'Skip to content',
  languageMenu: 'Language',
  getApp: 'Get the app',
  nav: { main: 'Main', footer: 'Footer' },
  hero: {
    eyebrow: 'For children learning the flute',
    title: 'The flute assistant that listens to your child play',
    lead: 'Your child plays a tune on their own flute. Flute Assistant listens on the beat, puts a star under every right note and shows what to change on the others.',
    chips: ['Free', 'No ads', 'Works offline'],
    platform: 'For Android phones and tablets',
  },
  badgeAlt: 'Get it on Google Play',
  store: {
    captions: {
      listen: ['Play your flute.', 'It listens!'],
      write: ['Write a tune.', 'Hear it back.'],
      tuner: ['Bring the note', 'home'],
      hold: ['Hold it long.', 'Pop the balloon!'],
      metronome: ['From snail', 'to cheetah'],
      find: ['Find the note', 'on the staff'],
      fingers: ['Every note’s', 'fingering'],
      tunes: ['More tunes', 'to play'],
    },
    alts: {
      listen:
        'Play your flute. It listens! Listen to me near the end of a tune: stars under the right notes, an arrow under a note that came late and one under a note that was too high, and the line “A little lower”.',
      write:
        'Write a tune. Hear it back. The Flute screen: a short tune on a staff with its note names, the seven colourful letter keys, and the Play and Listen to me buttons.',
      tuner:
        'Bring the note home. The tuner hearing an A that is a little low: the note under its ring, an arrow pointing up and the line “Roll the flute out a little”.',
      hold: 'Hold it long. Pop the balloon! The Hold game: a balloon marked G growing towards its full size, with G’s fingering above it.',
      metronome:
        'From snail to cheetah. The Metronome while it plays: the beats of a bar as bubbles and the ring of five animals, set to the rabbit’s speed.',
      find: 'Find the note on the staff. The Find game: “That’s it!” over the note asked, found on the staff, with flames for hits in a row and stars for the round so far.',
      fingers:
        'Every note’s fingering. The Fingers screen: G in three octaves, each on a small staff beside the flute’s keys, with the keys to press filled in.',
      tunes:
        'More tunes to play. The shelf of six books under the words “Tap a book for the new tune”: a tune from the tune library waits for its book, and the first book shows the notes of the tune it holds.',
    },
    graphic: ['Flute practice', 'that listens'],
    graphicAlt: 'Flute Assistant: the robot playing the flute, the words Flute practice that listens, and the seven note keys C to B.',
  },
  tabs: { flute: 'Flute', metronome: 'Metronome', tuner: 'Tuner', notes: 'Notes', fingers: 'Fingers' },
  listen: {
    title: 'How “Listen to me” works',
    steps: [
      { title: 'Count in', text: 'The animal steps along a row of stones, one for each tick, and then the tune sets off.' },
      { title: 'Play with the beat', text: 'The tune moves on at the chosen speed and doesn’t stop for mistakes.' },
      {
        title: 'See what to change',
        text: 'A star means the note was right. An arrow says it came early or late, or was too high or too low, and one line says what to fix.',
      },
    ],
    why: 'Keeping a steady beat, and carrying on after a slip, are what beginners find hardest, so the beat leads. The signs show the way without points, and nothing is saved or recorded.',
  },
  screens: {
    title: 'Every screen, one flute friend',
    lead: 'Each screen practises something a young flute player needs. Tap through to the practice guide for the details.',
    more: 'How it helps',
    library: 'Browse the tune library',
    cards: {
      write: {
        title: 'Write a tune, hear it back',
        text: 'Hold a letter key for a long note, tap it for a short one. The tune lands on a real staff, and Play plays it back in a flute’s sound.',
      },
      tuner: {
        title: 'Bring the note home',
        text: 'It names any note you play. Pick one and steer the bubble into its ring: one line says what to change, with no numbers to read.',
      },
      hold: {
        title: 'Hold it, pop the balloon',
        text: 'Play one note and keep it going. The balloon grows while the note lasts and pops after a full bar.',
      },
      metronome: {
        title: 'From snail to cheetah',
        text: 'Five animals, from snail to cheetah, set the speed. The tick keeps going while sheet music is open in another app.',
      },
      find: {
        title: 'Find the note',
        text: 'Slide to the note’s line or space on the staff. In Hear, write a short tune down by ear.',
      },
      tunes: {
        title: 'More tunes to play',
        text: 'Our tune library has {count}, free, from nursery rhymes to Christmas carols, by level and length. They open in the app, and so does a teacher’s MusicXML file.',
      },
      fingers: {
        title: 'Every note’s fingering',
        text: 'Every note from middle C up three octaves, on a chart of the concert flute’s keys with the ones to press filled in.',
      },
    },
  },
  who: {
    title: 'For parents and flute teachers',
    parents: {
      title: 'Parents',
      points: [
        'Big buttons and almost nothing to read, so your child finds the way round alone.',
        'A round of a game or a run of a tune takes a few minutes.',
        'After a run, the signs show how it went. No score is kept.',
        'The practice guide on this site shows what each screen practises, and a short routine to follow at home.',
      ],
      guide: 'Read the practice guide',
    },
    teachers: {
      title: 'Flute teachers',
      points: [
        'Pick this week’s piece from the free tune library by level and length, or send your own as a MusicXML file.',
        'The metronome keeps ticking while the method book is open in another app.',
        'The fingering chart is drawn the way a teacher draws fingerings by hand.',
      ],
      guide: 'See how each screen helps a pupil practise',
      share: 'Share this page',
      shareText: 'Flute Assistant: a free flute app for kids who are just starting',
      copied: 'Link copied',
    },
  },
  access: {
    title: 'Accessibility',
    items: [
      {
        icon: '🎨',
        title: 'Friendly for colour-blind children',
        text: 'Every note shows its name: on the keys, under the staff, on the balloons and in the tuner. Colour is never the only clue.',
      },
      {
        icon: '🔊',
        title: 'Partly ready for TalkBack',
        text: 'Every button has a name, and the lines on the Flute, Tuner and Notes screens are set to be read out when they change. Reading the staff and the fingering pictures still needs sight.',
      },
      {
        icon: '🌙',
        title: 'Day, night and sideways',
        text: 'A night look for evening practice, a sideways layout for a phone on the music stand, and a screen that stays awake while your child plays.',
      },
    ],
  },
  promises: {
    title: 'The grown-up bits',
    items: [
      { icon: '🎁', text: 'Free' },
      { icon: '🚫', text: 'No ads' },
      { icon: '🙂', text: 'No account' },
      { icon: '🔒', text: 'Nothing recorded or sent' },
      { icon: '📴', text: 'Works offline' },
      { icon: '🧒', text: 'PEGI 3' },
    ],
    privacyLink: 'Read the privacy policy',
  },
  faq: {
    title: 'Questions parents ask',
    items: [
      {
        q: 'Is Flute Assistant free?',
        a: 'Yes. It’s free to download and to use, with no ads, no in-app purchases and no subscription.',
      },
      {
        q: 'What age is it for?',
        a: 'Primary-school children, roughly 6 to 12, who are starting the flute. Older beginners use it too.',
      },
      {
        q: 'How can I help my child practise?',
        a: 'A short practice can follow one order: tune on A, a few long notes with Hold, listen to the piece with Play, play it with “Listen to me”, then a round of Find. The [[practice guide|guide]] goes through each step and what it practises.',
      },
      {
        q: 'Does it need a real flute?',
        a: 'For some screens. Writing a tune and playing it back, the Find and Hear games, the metronome and the fingering chart work without one. The tuner, “Listen to me” and the Hold game listen to a real flute.',
      },
      {
        q: 'Which flute does it work with?',
        a: 'The concert (transverse) flute, from middle C up three octaves: the digital flute, the tuner and the fingering chart all cover that range. The metronome works for any instrument.',
      },
      {
        q: 'Does it show flute fingerings?',
        a: 'Yes. The Fingers screen shows every note from middle C up three octaves on a chart of the concert flute’s keys, with the ones to press filled in. The tuner shows the fingering of the note being tuned.',
      },
      {
        q: 'Is it friendly for colour-blind children?',
        a: 'Yes. Every note shows its name, on the keys, under the flute’s staff, in the tuner, in Find and on Hold’s balloons, so a child who sees colours differently never has to tell notes apart by colour.',
      },
      {
        q: 'Can a blind child use it?',
        a: 'Partly. With TalkBack, Android’s screen reader, every button has a name, the metronome works by ear, and the lines on the Flute, Tuner and Notes screens are set to be read out when they change. Reading the staff and the fingering pictures needs sight, so the note games and the fingering chart are hard to use without it.',
      },
      {
        q: 'How do I tune a flute with it?',
        a: 'Open the Tuner, choose A in Tune and play one long, steady A. If it floats above its ring, the tuner says to pull the head joint out a little; tap that tip for four pictures on tuning the flute. On other notes it says what to change, such as rolling the flute in a little. When the note comes home, it says “Perfect!”.',
      },
      {
        q: 'Can I add my own tunes?',
        a: 'Yes, as MusicXML files (.musicxml or .mxl). The easiest way is the [[tune library]] on this website: tap a tune on the phone, open the download with Flute Assistant and choose a book for it. For a file from a teacher, press and hold the robot at the top of the app, tap “Open a tune file” and pick the file. The app takes one-line tunes, with their key signature, pickup bar and repeats, and says so when a file holds something it can’t write yet. A new tune replaces what its book held, so pick an empty one.',
      },
      {
        q: 'Does it need the internet?',
        a: 'No. The app works offline and never connects to the internet itself. Only the tune library, a page of this website, needs a connection.',
      },
      {
        q: 'Why does it ask for the microphone?',
        a: 'The tuner, “Listen to me” and the Hold game need to hear the flute. The sound is analysed in the phone’s memory while your child plays, and it’s never recorded, saved or sent anywhere.',
      },
      {
        q: 'Is there a corner for grown-ups?',
        a: 'Yes, hidden on purpose so that nothing on a child’s screens leads out of the app: press and hold the robot at the top of the app. The credits open, with the app’s version, a link to this website, a button to the tune library and one to open a tune file.',
      },
      {
        q: 'Is there an iPhone or iPad version?',
        a: 'Not yet. Flute Assistant is for Android phones and tablets (Android 7.0 or newer), from Google Play.',
      },
      {
        q: 'Which languages does it speak?',
        a: 'English and Croatian. It follows the phone’s language, and the flag at the top of the screen switches it.',
      },
    ],
  },
  cta: {
    title: 'Ready to play?',
    text: 'Get Flute Assistant for free and play your first tune today, at snail speed if you like.',
    qr: 'On a computer? Scan this code with your Android phone to open Google Play.',
    qrAlt: 'QR code that opens Flute Assistant on Google Play',
  },
  footer: {
    madeBy: 'Made in Croatia by Bertlab d.o.o.',
    contact: 'Contact',
    privacy: 'Privacy policy',
    home: 'Home',
    playTrademark: 'Google Play and the Google Play logo are trademarks of Google LLC.',
    robot:
      'The Android robot is reproduced or modified from work created and shared by Google and used according to terms described in the Creative Commons 3.0 Attribution License.',
  },
  privacy: {
    title: 'Flute Assistant privacy policy',
    description:
      'How Flute Assistant and this website handle data: the app collects nothing, and nothing leaves your device.',
    back: 'Back to Flute Assistant',
  },
  tunes: {
    title: 'Tune library',
    metaTitle: 'Free flute sheet music for beginners',
    description:
      'Easy flute songs for beginners, {count} in all: nursery rhymes, Ode to Joy and other famous themes, Christmas carols and hymns, by level and length.',
    lead: 'Free flute sheet music for beginners: nursery rhymes, folk songs, famous classical themes and Christmas carols, as MusicXML files. Tap one, open it with the app and pick a book for it to live in.',
    how: 'If the phone doesn’t offer Flute Assistant for a tune, press and hold the robot in the app, tap “Open a tune file” and pick the tune from Downloads. “Tune library” in the same place brings you back here.',
    levelLabel: 'Level',
    lengthLabel: 'Length',
    all: 'All',
    lengths: ['Short', 'Medium', 'Long'],
    levelSpoken: 'Level {n} of 3',
    lengthSpoken: ['short', 'medium length', 'long'],
    noun: { one: 'tune', other: 'tunes' },
    nounOf: { one: 'tune', other: 'tunes' },
    countAll: '{total} {noun}',
    countSome: '{n} of {total} {noun}',
    jump: 'Jump to a letter',
    empty: 'No tune fits this choice. Try “All”.',
    scales: {
      jump: 'Scales and arpeggios ↓',
      title: 'Scales and arpeggios',
      lead: 'Open one in the app and press “Listen to me”. Each is set to the speed graded exams suggest for its grade.',
      grade: 'Grade {n}',
      scale: 'Scale',
      arpeggio: 'Arpeggio',
      tongued: 'tongued',
      slurred: 'slurred',
      octave: 'one octave',
      twelfth: 'a twelfth',
      twoOctaves: 'two octaves',
      major: 'major',
      minor: 'minor',
      natural: 'natural',
      harmonic: 'harmonic',
      melodic: 'melodic',
      chromatic: 'Chromatic scale on {note}',
      dominantSeventh: 'Dominant seventh in {Note}',
      diminishedSeventh: 'Diminished seventh on {note}',
    },
  },
  guide: guideEn,
  suggest: { text: 'This page is also in English.', open: 'Read it in English', dismiss: 'No, thanks' },
  notFound: {
    title: 'Page not found',
    text: 'This page flew off like a note blown too hard. Let’s get you home.',
    home: 'Go to the home page',
  },
  app: {
    description:
      'A free Android app for primary-school children learning the flute, with a digital flute, a metronome, a flute tuner, note reading games and a flute fingering chart.',
    features: [
      'Digital flute with seven letter keys and four octave pills, from middle C up three octaves, with sharps and flats and slurs, that writes the tune on a staff and plays it back in a real flute’s sound',
      'Listen to me: listens on the beat to a tune played on a real flute, gives a star for every right note and says what to change',
      'Metronome with five animal speeds and two to six beats in a bar',
      'Flute tuner with tips, fingerings and a guide to tuning, without numbers',
      'Three note games: Find (place the named note on the treble staff), Hear (write a short tune by ear) and Hold (hold one long note on the flute until a balloon pops)',
      'Tune library: free tunes on the website that open in the app; MusicXML files on the phone open too',
      'Flute fingering chart: every note from middle C up three octaves, with every key of the concert flute',
      'Colour is never the only clue: every note shows its name, for colour-blind children; partly ready for TalkBack (every button named, the lines on the Flute, Tuner and Notes screens set to be read out)',
      'The screen stays awake while the child plays',
      'No ads, no account, no data collected, works offline',
    ],
    accessibility:
      'Every note shows its name, so colour is never the only clue for colour-blind children. With TalkBack every button has a name and the lines on the Flute, Tuner and Notes screens are set to be read out; reading the staff and the fingering pictures needs sight.',
  },
};
