// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

import type { Strings } from './types';
// With its extension, so a script or a test run by node alone can import this file.
import { guideEn } from './guide/en.ts';

// British English, like the app. The features describe the app as the screenshots show it (they come
// from the current app, tools/play-screenshots.sh): when a tab changes, both change together.
export const en: Strings = {
  meta: {
    title: 'Flute Assistant: flute tuner, metronome and notes for kids',
    description:
      'Free Android flute app for kids. No ads, works offline: a digital flute, an animal metronome, a flute tuner, note games and a fingering chart.',
    ogImageAlt:
      'Flute Assistant: the Android robot playing the flute, with the words Flute, metronome, tuner, notes and fingers.',
  },
  skipLink: 'Skip to content',
  languageMenu: 'Language',
  getApp: 'Get the app',
  nav: { main: 'Main', footer: 'Footer' },
  hero: {
    eyebrow: 'Free for Android',
    title: 'A cheerful flute assistant for kids who are just starting',
    lead: 'Play a tune and hear it come back in the sound of a real flute. Keep the beat, tune your flute, learn to read notes and find the fingers for every note. Five big, friendly screens for primary-school children who are just starting, with almost nothing to read.',
    chips: ['Free', 'No ads', 'Works offline', 'English and Croatian'],
    platform: 'For Android phones and tablets',
    shotAlt: 'Flute Assistant on a tablet and a phone: a tune on a staff beside colourful note keys, and the metronome’s ring of animals.',
  },
  badgeAlt: 'Get it on Google Play',
  features: {
    title: 'Five screens, one flute friend',
    lead: 'Everything a young flute player reaches for, at the lesson or at home, in one pocket.',
    more: 'How it helps your child practise',
    items: [
      {
        id: 'flute',
        name: 'Flute',
        title: 'Play it, see it written, hear it back',
        text: 'Hold one of the seven colourful letter keys and out comes its note: the longer you hold, the longer the note. Four pills choose the octave, ♯♭ makes a sharp or a flat, and ⌒ joins two notes in a slur. Everything you play lands on a real staff, with the note names underneath.',
        points: [
          'Press Play to hear your tune in the sound of a real flute',
          'Press “Listen to me” and play it on your own flute with the beat: a star for every right note, and for the others a sign that says what to change',
          'Six little books, each with a sweet on its cover, keep six tunes. More come from the tune library or from a teacher’s MusicXML file',
        ],
        shotAlt:
          'The Flute screen: a short tune on a staff with the note names under it, four octave pills, seven colourful note keys and the ♯♭ and ⌒ keys.',
      },
      {
        id: 'metronome',
        name: 'Metronome',
        title: 'From snail to cheetah',
        text: 'Five animals sit round the tempo ring, slowest to fastest. Drag the animal round, or tap one to jump straight to its speed. Choose two to six beats in a bar and press play.',
        points: [
          'The animal hops on every beat you hear',
          'Keeps ticking while your sheet music is open in another app',
          'Stop it straight from the notification',
        ],
        shotAlt:
          'The Metronome screen: a tempo ring with a snail, a turtle, a duck, a rabbit and a cheetah, and the beats of a bar as bubbles.',
      },
      {
        id: 'tuner',
        name: 'Tuner',
        title: 'Bring the note home',
        text: 'Play a note and watch it float like a bubble above or below its home ring. One line tells you what to change, like rolling the flute in a little, using gentler air or pushing the head joint in. Get the bubble home and the tuner says “Perfect!”.',
        points: [
          'Or pick a note, tap it to hear it and see its fingering',
          'Tap a tip about the flute and four picture cards show how to tune it',
          'No numbers to read',
        ],
        shotAlt:
          'The Tuner screen: the note to tune to in its home ring between two arrows, and under it the note’s fingering.',
      },
      {
        id: 'notes',
        name: 'Notes',
        title: 'Find it, hear it, hold it',
        text: 'Three games. In Find, a note’s name shows up: slide your finger to its place on the staff and let go. In Hear, the phone plays a short tune and you write it down by ear, one note at a time. In Hold, you play one long note on your flute and a balloon grows and grows until it pops.',
        points: [
          'Find and Hear: ten notes a round, flames for hits in a row and a trophy at the end',
          'You choose which notes to practise',
          'Fifteen notes across the flute’s first two octaves',
        ],
        shotAlt: 'The Notes screen: the Find, Hear and Hold games, a note found on the staff, and stars for the round so far.',
      },
      {
        id: 'fingers',
        name: 'Fingers',
        title: 'Which fingers for this note?',
        text: 'Pick a note with the letter keys (♯♭ gives you its sharp or flat) and see it in every octave the flute plays: on the staff, by name, and as the flute’s keys drawn the way a teacher draws them, with the ones to press filled in. Tap a chart and the tuner opens on that note.',
        points: [
          'Every key of a concert flute, the trill keys too',
          'Every note from middle C up three octaves',
          'Left hand and right hand marked on every flute',
        ],
        shotAlt:
          'The Fingers screen: G in three octaves, each on a small staff beside the flute’s keys with the ones to press filled in, and the letter keys below.',
      },
    ],
  },
  parents: {
    title: 'For parents: the grown-up bits',
    lead: 'Flute Assistant is made for children, so we left out the things parents worry about.',
    items: [
      { icon: '🎁', title: 'Free', text: 'Nothing to buy inside the app, and no subscription.' },
      { icon: '🚫', title: 'No ads', text: 'Nothing to tap by mistake, and no door out of the app on a child’s screens.' },
      { icon: '🙂', title: 'No account', text: 'No sign-up and no password. Open it and play.' },
      {
        icon: '🔒',
        title: 'Nothing leaves the phone',
        text: 'The microphone listens in just three places: the tuner, “Listen to me” and the Hold game. Nothing is recorded, and nothing is sent.',
      },
      { icon: '📴', title: 'Works offline', text: 'No internet needed: at home, at music school or on the way there.' },
      { icon: '🧒', title: 'Made for young children', text: 'Rated PEGI 3, with big buttons for small fingers and hardly any text.' },
    ],
    privacyLink: 'Read the privacy policy',
  },
  teachers: {
    title: 'Do you teach the flute?',
    text: 'Pass Flute Assistant on to your pupils for the days between lessons. The metronome keeps ticking while their sheet music is open in another app, the tuner shows a beginner which way to go without a single number, and the fingering chart shows every note on the whole concert flute.',
    guide: 'See how each screen helps a pupil practise',
    share: 'Share this page',
    shareText: 'Flute Assistant: a free flute app for kids who are just starting',
    copied: 'Link copied',
  },
  faq: {
    title: 'Questions parents ask',
    items: [
      {
        q: 'Is Flute Assistant free?',
        a: 'Yes, completely. It’s free to download and free to use, with no ads, no in-app purchases and no subscription.',
      },
      {
        q: 'What age is it for?',
        a: 'It’s made for primary-school children, roughly 6 to 12, who are starting the flute. Older beginners use it too, and so do parents who play along.',
      },
      {
        q: 'Is it friendly for colour-blind children?',
        a: 'Yes. Every note shows its name: on the keys, under the staff, in the tuner and in the note games, so a child who sees colours differently never has to tell notes apart by colour. The colours are clear by day and at night, and the notes on the flute’s staff are black and white, as in a music book.',
      },
      {
        q: 'Which flute does it work with?',
        a: 'The concert (transverse) flute. The digital flute, the tuner and the fingering chart cover every note from middle C up three octaves. The metronome and the note reading games help any young musician.',
      },
      {
        q: 'Does it show flute fingerings?',
        a: 'Yes. The Fingers screen shows every note from middle C up three octaves as a chart of the concert flute’s keys, with the ones to press filled in, and the tuner shows the fingering of the note being tuned.',
      },
      {
        q: 'How do I tune a flute with it?',
        a: 'Open the Tuner, choose A in Tune and play one long, steady A. If it floats above its ring, the tuner tells you to pull the head joint out a little; tap that tip for four pictures on tuning the flute. On other notes it says what to change, like rolling the flute in a little or using gentler air. When the note comes home, it says “Perfect!”.',
      },
      {
        q: 'Can I add my own tunes?',
        a: 'Yes, as MusicXML files (.musicxml or .mxl). The easiest way is the tune library on this website: tap a tune on the phone, open the download with Flute Assistant and choose a book for it. For a file from a teacher or a notation program, press and hold the robot at the top of the app, tap “Open a tune file” and pick the file. The app takes simple one-line tunes, and it says so when a file holds something it can’t write yet. A new tune takes the place of what that book held, so pick an empty one.',
      },
      {
        q: 'Does it need the internet?',
        a: 'No. Everything in the app works offline, and the app itself never connects to the internet. Only the tune library, a page of this website, needs it.',
      },
      {
        q: 'Why does it ask for the microphone?',
        a: 'The tuner, “Listen to me” and the Hold game need to hear your flute. The sound is analysed in the phone’s memory while you play, and it’s never recorded, saved or sent anywhere.',
      },
      {
        q: 'Is there a corner for grown-ups?',
        a: 'Yes, hidden on purpose so that nothing on a child’s screens leads out of the app: press and hold the robot at the top of the app. That opens the credits, with the app’s version, a link to this website, a button to the tune library and one to open a tune file.',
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
      'A free Android app for primary-school children learning the flute, with a digital flute, a metronome, a flute tuner, a note reading game and a flute fingering chart.',
    features: [
      'Digital flute with seven letter keys and four octave pills, from middle C up three octaves, with sharps and flats and slurs, that writes the tune on a staff and plays it back in a real flute’s sound',
      'Listen to me: follows the tune played on a real flute on the beat, gives a star for every right note and says what to change',
      'Metronome with five animal speeds and two to six beats in a bar',
      'Flute tuner with tips, fingerings and a guide to tuning, without numbers',
      'Three note games: Find (place the named note on the treble staff), Hear (write a short tune by ear) and Hold (hold one long note on the flute until a balloon pops)',
      'Tune library: free tunes on the website that open in the app; MusicXML files on the phone open too',
      'Flute fingering chart: every note from middle C up three octaves, with every key of the concert flute',
      'No ads, no account, no data collected, works offline',
    ],
  },
};
