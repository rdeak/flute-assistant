// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Bertlab d.o.o. Additional terms: see NOTICE.

import type { Guide } from '../types';

// The practice guide in British English, written to a parent or a flute teacher. Each card tells one view of the app
// as its picture shows it (src/data/guide.ts): when a view changes, its card and its picture change with it. Every
// reason given comes from the app's own design record; nobody is named, and nothing is promised as a result.
export const guideEn: Guide = {
  meta: {
    title: 'How Flute Assistant helps your child practise the flute',
    description:
      'For parents and flute teachers: what each screen of Flute Assistant does, why it works that way, how to use it at home and which flute skill it practises.',
  },
  nav: 'Practice guide',
  title: 'How Flute Assistant helps your child practise',
  lead: 'A tour of every screen: what it’s for, why it works the way it does and how to get the most out of it at home. Written for parents and flute teachers. Not sure what to do in the app? Tap the robot at the top, and it shows your child round the screen that’s open.',
  routine: {
    title: 'A short practice, start to finish',
    lead: 'Here’s one way to use it, from warming up to a last game. The screen stays awake while your child plays. Tap a step to read more.',
    steps: {
      tune: 'Warm the flute up and tune it on A.',
      hold: 'A few long notes, one balloon each.',
      play: 'Listen to today’s piece and follow the notes along.',
      listen: 'Play the piece with the beat and fix what the signs say.',
      find: 'Finish with a round of note reading.',
      chart: 'Check the fingering whenever your child isn’t sure of a note.',
    },
  },
  parts: {
    does: 'What your child does',
    why: 'Why it works this way',
    how: 'How to use it',
    practises: 'What it practises',
  },
  skills: {
    beat: 'A steady beat',
    lengths: 'Note lengths',
    reading: 'Reading notes',
    ear: 'The ear',
    intune: 'Playing in tune',
    tone: 'Tone and breath',
    fingerings: 'Fingerings',
    slurs: 'Slurring and tonguing',
    piece: 'Playing a piece through',
    memory: 'Playing from memory',
  },
  chapters: {
    flute: {
      title: 'The piece: on the page, in the ear, on the flute',
      lead: 'The Tunes screen is where a piece lives. Your child writes it down, listens to it, then plays it on the real flute while the phone listens. A new install starts with Twinkle, Twinkle and a piano that plays along, and a tap on the robot brings help for whichever view is open.',
    },
    metronome: {
      title: 'A beat a child can name',
      lead: 'The Metronome screen keeps time for everything played away from the app: scales, the method book, a piece on paper.',
    },
    tuner: {
      title: 'Which way, and what to do about it',
      lead: 'The Tuner screen answers two questions a beginner cannot answer alone: which note am I playing, and is it in tune?',
    },
    notes: {
      title: 'Reading, listening, long notes and scales, as games',
      lead: 'The Notes screen has four short games. Two are played with a finger on the staff, and two with the flute.',
    },
    fingers: {
      title: 'Every fingering, drawn as a teacher draws it',
      lead: 'The Fingers screen is the fingering chart a teacher writes out by hand, for every note the flute plays.',
    },
  },
  cards: {
    write: {
      title: 'Writing a tune',
      does: 'Your child presses the letter keys and the tune appears on a real staff, with its note names. A key held longer writes a longer note, from a sixteenth to a full bar, then starts over. A blue line shows where the next note goes: a tap on a note writes after it, a second tap changes it.',
      why: 'The staff is written the way a printed book is, so it matches the method book. Length comes only from holding the key, with no buttons for note values to clutter the screen. Each key shows exactly the note it writes, octave and all: the app never works the octave out for your child.',
      how: 'Your child can copy a few bars of this week’s piece into a book, saying each note’s name as it goes down, then write a tune of their own. Making one up is a quick way to hear what a long note, a rest or a slur does.',
      shotAlt:
        'The Tunes screen: a tune of seven notes on a staff with their names underneath, the last one growing while its key is held, four octave pills, seven letter keys and the keys for sharps, slurs, rests and breaths.',
    },
    play: {
      title: 'Play: hear how it goes',
      does: 'Play counts in one bar, then plays the tune in the sound of a real, recorded flute. An animal hops from note to note, and the staff slides along underneath it, so the note that’s sounding mostly stays in one spot on the screen.',
      why: 'The count-in is the same one Listen to me uses. The music slides while the animal stays put, so the note that’s sounding is easy to keep track of.',
      how: 'Listen once and point at each note as it sounds. Listen again with the flute in hand, fingering along without blowing. If the tune whizzes by too fast to follow, turn the speed down first.',
      shotAlt:
        'Play in the middle of a tune: a rabbit above the sounding note, a yellow rectangle behind that note and its name in the row of names, and a Stop button.',
    },
    listen: {
      title: 'Listen to me: play it on the real flute',
      does: 'Your child plays the tune on their own flute while the phone listens. Stepping stones count in one bar, then the tune sets off and doesn’t wait. Each note gets a sign: a star if right, an arrow for early, late, too high or too low, an hourglass or a hand for let go too soon or held too long.',
      why: 'A steady pulse, and carrying on after a mistake, are what a beginner most lacks, so the beat leads. The signs point the way, give no points and aren’t saved. When the app can’t tell exactly when the tick was heard, it leaves out early and late. Rests are never judged, and nothing is recorded.',
      how: 'Start slower than seems necessary, with the snail or the turtle, and do what the words over the music say. When a run comes back mostly stars, nudge the speed up; after “Try a slower speed”, slow down. Stand the phone near the flute. Once the beat is steady, try the bell that turns the tick off.',
      shotAlt:
        'Listen to me near the end of a tune: two stars, an arrow right under a note that came late, an arrow down under one that was too high, and the line “A little lower”.',
    },
    speed: {
      title: 'The speed and the beat',
      does: 'A tap on the drum at the top of the staff opens the metronome’s own ring right there: five animals from snail to cheetah for the speed, − and + for two to six beats in a bar, and a bell that switches the tick on or off, in Listen to me and in Play’s count-in.',
      why: 'The app has one speed: change it here or on the Metronome screen and both follow, and each book remembers its own. The bell is there because turning the phone’s volume down would silence Play as well.',
      how: 'Pick the slowest animal at which your child can play the whole tune without stopping. The cheetah can wait. Set the beats to match the piece, and watch the bar lines on the staff move with them.',
      shotAlt:
        'The flute’s speed panel: four beat bubbles between − and +, the tempo ring with its five animals and the rabbit on the knob, a bell and an OK button.',
    },
    books: {
      title: 'Six books and the tune library',
      does: 'Six little books keep six tunes, each with its number on the cover, 1 to 6, and its first notes underneath. 📂 on the tune’s tab brings in more, from this website’s tune library or a file on the phone, into the book that is open.',
      why: 'A child finds a tune by its book’s number, never by a file name, and the drawer shows which book the new tune goes into before anything is chosen.',
      how: 'Keep the lesson’s pieces in the books. A teacher can save a piece as MusicXML from a notation program and send it home. The app takes one-line tunes and says when a file holds something it can’t write yet. A new tune replaces what the open book held; 🗑️ under the clef empties a book first.',
      shotAlt:
        'The six books in the drawer under the tune’s tab, each with its number; the first, open and blue, shows its first notes, the others are empty.',
    },
    ring: {
      title: 'The ring of animals',
      does: 'Your child drags the yellow knob round the ring or taps an animal: snail, turtle, duck, rabbit or cheetah. The − and + set two to six beats in a bar, and the first beat sounds higher. The animal hops on each beat as it’s heard. It ticks on while another app is open and stops from its notification.',
      why: 'Italian tempo words and beats per minute are jargon a primary-school child does not know, so the speeds are five animals, with the speed’s number in the middle of the ring. There are no subdivisions, and nothing to set beyond the speed and the beats.',
      how: 'Use it for everything that isn’t in the app: scales, long notes, the method book. Clap or say the rhythm along with the tick before playing it, and stay with a slow animal until the piece sounds even.',
      shotAlt:
        'The Metronome screen while it plays: the beats of a bar as bubbles with the animal on the one that sounds, and the tempo ring with a snail, a turtle, a duck, a rabbit and a cheetah.',
    },
    which: {
      title: 'Which? Name the note being played',
      does: 'Your child plays any note. The tuner names it and floats a bubble above or below the note’s home ring, with its fingering underneath. When the note is off, one line says which way to roll the flute, in or out a little. When the bubble settles into its ring, the line says “Perfect!”.',
      why: 'A needle and a number tell a beginner that something is wrong, but not what to do about it. So the tuner shows no numbers: it says which way the note is off and what to change. It is also a little more generous than a professional tuner about what counts as in tune, because a child’s sound wobbles.',
      how: 'Reach for it when a note sounds odd: is it even the note your child meant to play? If the tuner names a different one, look the fingers up on the Fingers screen. Ask for one long, steady note, close to the phone.',
      shotAlt:
        'The tuner’s Which? view hearing an A that is a little low: the bubble under its ring, an arrow pointing up, the line “Roll the flute out a little” and A’s fingering.',
    },
    tune: {
      title: 'Tune: one note, held until it’s home',
      does: 'Your child picks a note with the arrows, taps the ring to hear it, then plays it and steers the bubble home. Every note from low C up three octaves is there, with its fingering. On A the line talks about the head joint, on other notes about rolling the flute; a wrong note gets “Check your fingers”.',
      why: 'A chosen note keeps the target still. A wrong note doesn’t move it: the note played shows in its own colour at the top or bottom of the window, so it looks different from an out-of-tune one. The octave above or below asks for gentler or faster air, since overblowing is fixed with the air.',
      how: 'Start each practice here, with a long A. Then pick the two or three notes in the piece that sound sour and hold each one until it comes home: long-note practice with something to aim at.',
      shotAlt:
        'The tuner’s Tune view: A4 in its home ring between the two arrows that choose the note, the line “Play A4” and A’s fingering below.',
    },
    howtotune: {
      title: 'How to tune the flute',
      does: 'Four picture cards: warm the flute up first; tune on A by moving the head joint in or out by the thickness of a coin; check each note; and what to do when one note is still off. A tap on the tuner’s line opens them whenever it talks about the head joint or about rolling the flute.',
      why: 'Knowing a note is low doesn’t tell a beginner what to change on the flute, so the cards show it. Each one is a picture with a sentence or two, because the child holding the flute is the one who has to read it.',
      how: 'Go through all four cards once, flute in hand. After that, the first two are the routine before every practice: a few long notes to warm the flute, then A.',
      shotAlt:
        'The second card of How to tune: two drawings of a flute, one with the head joint pushed in and one with it pulled out, over the words “Tune on A4”.',
    },
    find: {
      title: 'Find: from the name to the place',
      does: 'A note’s name appears, and your child slides a finger up and down the staff to its line or space, then lets go. Ten notes make a round. Hits in a row light up flames, and the round ends with a trophy.',
      why: 'There are no numbers on the screen: a round ends with a trophy and the keys of the notes it asked, with no score. A touch that gets cancelled doesn’t count as an answer, and a note found first time often enough earns a star on its key.',
      how: 'One round a day is plenty. Use Pick to keep the round to the notes of the current piece, and add a new note whenever the teacher does.',
      shotAlt:
        'The Find game: the note asked, found on the staff, with “That’s it!”, four flames for four hits in a row and four stars for the round so far.',
    },
    hear: {
      title: 'Hear: from the sound to the page',
      does: 'The phone plays a short phrase and shows its first note on the staff. Your child writes the rest by ear, one note at a time, with the same slide and let go. The loudspeaker button plays the phrase again, as many times as it takes.',
      why: 'The staff and the slide are Find’s; the notes come by ear. Phrases start at two notes, grow to four as they come out right, and shrink again after a miss. They move by steps and thirds, because a beginner hears steps long before leaps.',
      how: 'Ask your child to sing the phrase back before writing it down. Playing it again is always allowed. Keep to a few notes in Pick at first.',
      shotAlt:
        'The Hear game: the first note of a phrase on the staff, a slot with a question mark for the next one, and the loudspeaker button that plays the phrase again.',
    },
    hold: {
      title: 'Hold: long notes with a balloon',
      does: 'Your child plays the note on the balloon and holds it. The balloon grows while that note sounds and pops when it’s full, after a bar of four slow beats. If the note breaks off, it sinks back for another go. A different note grows nothing, and the line says what to change. The fingering sits above.',
      why: 'Loudness, tuning and holding on past full are never judged, and every balloon asks for the same full bar. When the sound gets pushed, the balloon trembles and the line says “Gentler air”.',
      how: 'Play a round at the start of practice, right after tuning. Breathe in when the line says “Breathe in”, then play softly and evenly. Use Pick to choose the notes, and slip the new ones in.',
      shotAlt:
        'The Hold game: a balloon marked G most of the way to its full size, the line “Soft and steady” and G’s fingering above it.',
    },
    scales: {
      title: 'Scales: from memory, note by note',
      does: 'Your child plays a scale or an arpeggio on the flute with only the first note given. Each right note appears on the staff, and the game waits for the next one. A wrong note gets “Try again”. After a second miss the game shows the note and its fingering, and the scale goes on from there.',
      why: 'It trains one thing, the memory: which notes come, in what order, up and back down. So nothing ticks, and timing, loudness and tone aren’t judged. To play a scale on the beat with every note in view, open one from the tune library and press “Listen to me”.',
      how: 'Begin with the scale the teacher set, over one octave. Scales opens on four pictures: scales, arpeggios, chromatic scales and sevenths. Tap one, then tap a sticker to play it. Tap the scale’s name to make it longer. A round with no note shown fills part of that scale’s sticker.',
      shotAlt:
        'The Scales game: G major over one octave, the first notes on the staff, a place with a question mark for the next one, and the line “Play the next note”.',
    },
    pick: {
      title: 'Pick: choose the notes',
      does: 'Pick opens all fifteen notes the games can ask, from C4 up two octaves. A tap switches a note on or off, and one switch decides whether a note sounds when it’s found.',
      why: 'Which notes get practised is up to the child and the teacher, so the app never adds a note on its own.',
      how: 'Switch on the notes your child has met in lessons, and nothing else. The same choice covers Find, Hear and Hold, so all three practise those notes.',
      shotAlt: 'The note picker: fifteen note keys with C4 to G4 switched on, a switch for the sound and an OK button.',
    },
    chart: {
      title: 'The fingering chart',
      does: 'Your child taps a letter, adding ♯♭ for a sharp or a flat, and sees that note in every octave the flute plays: on a staff, by name, and as the flute’s keys with the ones to press filled in. Left hand and right hand are marked. A tap on a chart opens that note in the tuner.',
      why: 'It’s drawn the way flute teachers write fingerings out by hand for pupils: every key of a concert flute where the handwritten sheet has it, the trill keys included.',
      how: 'Open it whenever your child isn’t sure of a note in the piece, then tap the chart and check the note in the tuner.',
      shotAlt:
        'The Fingers screen: G in three octaves, each on a small staff beside the flute’s keys with the ones to press filled in, and the letter keys below.',
    },
  },
  corner: {
    nav: 'For grown-ups',
    title: 'A corner for grown-ups',
    lead: 'One place in the app is meant for you rather than your child. It hides behind the robot at the top of the screen.',
    card: 'The credits: press and hold the robot',
    parts: {
      has: 'What’s in it',
      why: 'Why it’s hidden',
      how: 'How to use it',
    },
    has: 'Press and hold the robot at the top of the app and the credits open, with the app’s version, this website’s address as a link, and the names behind the app and its sounds.',
    why: 'A long press is a grown-up’s way in. A short tap on the robot is for your child: it starts the tour of the screen that’s open. The credits are for you, and nothing in them is a control for your child.',
    how: 'Check the version here when you report a problem, and tap the address to open this website. New pieces come in through 📂 on the Tunes screen.',
    shotAlt:
      'The credits over the Tunes screen: the app’s name and version, the website’s address, the copyright, the lines about the robot and the flute’s and the piano’s sounds, and an OK button.',
    feedback: {
      title: 'Tell us how it goes',
      text: 'Where did your child get stuck, and what did they enjoy? Parents and flute teachers, a line or two is plenty.',
      link: 'Write to us',
    },
  },
  toChapters: 'All chapters',
  cta: {
    title: 'Try it at the next practice',
    text: 'Flute Assistant is free, with no ads and no account to make.',
  },
};
