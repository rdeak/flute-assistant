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
      'A guide for parents and flute teachers: what each screen of Flute Assistant is for, why it is built that way, how to use it at home and which flute skill it practises.',
  },
  nav: 'Practice guide',
  title: 'How Flute Assistant helps your child practise',
  lead: 'A tour of every screen: what it’s for, why it works the way it does and how to get the most out of it at home. Written for parents and flute teachers.',
  routine: {
    title: 'A short practice, start to finish',
    lead: 'Here’s one way to use it, in the order a lesson often goes. Tap a step to read more.',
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
  },
  chapters: {
    flute: {
      title: 'The piece: on the page, in the ear, on the flute',
      lead: 'The Flute screen is where a piece lives. Your child writes it down, listens to it, then plays it on the real flute while the phone listens.',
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
      title: 'Reading, listening and long notes, as games',
      lead: 'The Notes screen has three short games. Two are played with a finger on the staff, the third with the flute.',
    },
    fingers: {
      title: 'Every fingering, drawn as a teacher draws it',
      lead: 'The Fingers screen is the fingering chart a teacher writes out by hand, for every note the flute plays.',
    },
  },
  cards: {
    write: {
      title: 'Writing a tune',
      does: 'Your child presses the coloured letter keys, and the tune appears on a real staff, bar lines, note names and all. The four pills above the keys choose the octave, ♯♭ turns the next note into a sharp or a flat, and ⌒ joins it to the one before. There are keys for a rest and for a breath, too. Each note lasts as long as its key is held, anything from a quick sixteenth to a whole note. A tap on a note that’s already written chooses it, ready to change or rub out.',
      why: 'The staff writes the tune the way a printed book does, so what your child sees here is what they’ll meet in their method book. Length comes only from holding the key. There are no buttons for note values, which keeps the screen simple. Each key shows exactly the note it writes, octave and all, and the app never works the octave out for your child.',
      how: 'Copy a few bars of this week’s piece into a book together, saying each note’s name out loud as it goes down. Then hand over the phone and let your child write a tune of their own. Making one up is a quick way to hear what a long note, a rest or a slur does.',
      shotAlt:
        'The Flute screen: a tune of seven notes on a staff with their names underneath, the last one growing while its key is held, four octave pills, seven letter keys and the keys for sharps, slurs, rests and breaths.',
    },
    play: {
      title: 'Play: hear how it goes',
      does: 'Play counts in one bar, then plays the tune in the sound of a real, recorded flute. An animal hops from note to note, and the staff slides along underneath it, so the note that’s sounding always sits in the same spot on the screen.',
      why: 'The sound is a recorded flute, so what your child hears is the sound their own flute should make. The count-in is the same one Listen to me uses. The music slides while the animal stays put, because a child found an animal that jumped about hard to follow.',
      how: 'Listen once and point at each note as it sounds. Listen again with the flute in hand, fingering along without blowing. If the tune whizzes by too fast to follow, turn the speed down first.',
      shotAlt:
        'Play in the middle of a tune: a rabbit above the sounding note, which is ringed in yellow on the staff and in the row of names, and a Stop button.',
    },
    listen: {
      title: 'Listen to me: play it on the real flute',
      does: 'Your child plays the tune on their own flute while the phone listens. First comes a bar’s count-in, one stepping stone for each click. Then the tune sets off at the chosen speed with a tick, and it doesn’t wait for anyone. As each note’s moment passes, it gets a sign. A star means it was right. An arrow left or right means it came early or late, and an arrow down or up means it was too high or too low. An hourglass or a hand means it was let go too soon or held too long, and scissors mean two joined notes were tongued. One line under the staff says what to change.',
      why: 'The beat leads because a flute teacher asked for it: keeping a steady pulse, and carrying on after a mistake, are what a beginner most lacks. The count-in is a row of stepping stones because a child couldn’t tell when to start. The signs point the way and give no score, and they aren’t saved. The app doesn’t guess, either: when it can’t tell exactly when the tick was heard, it leaves out the early and late signs altogether. Rests are never judged. The sound is worked out on the phone as it’s played, and it’s never recorded or sent.',
      how: 'Start slower than seems necessary, with the snail or the turtle. Do what the line under the staff says, then go again. When a run comes back mostly stars, nudge the speed up a little. If a run ends with “Try a slower speed”, take the hint. Stand the phone on the music stand, close to the flute. Once the beat is steady, try switching the tick off with the bell in the speed panel.',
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
      does: 'Six little books keep six tunes. Each has a sweet on its cover and the first notes of its tune underneath. More tunes wait in the tune library on this website: tap one on the phone, open it with Flute Assistant and choose which book it goes into. A grown-up can also open a MusicXML file that’s already on the phone: press and hold the robot at the top of the app, then tap “Open a tune file”.',
      why: 'A child who can’t read file names can still find the lollipop book. The library and the file picker hide behind a long press on the robot, so nothing on a child’s screens leads out of the app.',
      how: 'Keep the lesson’s pieces in the books. A teacher can write a piece in a notation program, save it as MusicXML and send it to the family. The app takes simple one-line tunes, and it says so when a file holds something it can’t write yet. A new tune replaces whatever the chosen book held, so pick an empty one (or one you’re happy to wave goodbye to).',
      shotAlt:
        'The shelf of six books under the words “Tap a book for the new tune”; the first book shows the notes of the tune it holds, the others are empty.',
    },
    ring: {
      title: 'The ring of animals',
      does: 'Your child drags the yellow knob round the ring, or taps an animal to jump to its speed: snail, turtle, duck, rabbit or cheetah. The − and + choose two to six beats in a bar, and the first beat of every bar sounds higher. While it plays, the animal hops on each beat just as it’s heard. The metronome keeps ticking while another app is open, and it stops from its notification.',
      why: 'Italian tempo words and beats per minute are jargon a primary-school child does not know, so the speeds are five animals, with the speed’s number in the middle of the ring. Tap tempo, subdivisions and other click sounds were left out to keep the screen simple.',
      how: 'Use it for everything that isn’t in the app: scales, long notes, the method book. Clap or say the rhythm along with the tick before playing it, and stay with a slow animal until the piece sounds even.',
      shotAlt:
        'The Metronome screen while it plays: the beats of a bar as bubbles with the animal on the one that sounds, and the tempo ring with a snail, a turtle, a duck, a rabbit and a cheetah.',
    },
    which: {
      title: 'Which? Name the note being played',
      does: 'Your child plays any note at all. The tuner names it, shows the note’s home ring and floats a bubble above or below it, with the note’s fingering underneath. When the note is off, one line says which way to roll the flute, in or out a little. When the bubble settles into its ring, the line says “Perfect!”.',
      why: 'A needle and a number tell a beginner that something is wrong, but not what to do about it. So there are no numbers here, only which way and how. The tuner is also a little more generous than a professional one about what counts as in tune, because a child’s sound wobbles.',
      how: 'Reach for it when a note sounds odd: is it even the note your child meant to play? If the tuner names a different one, look the fingers up on the Fingers screen. Ask for one long, steady note, close to the phone.',
      shotAlt:
        'The tuner’s Which? view hearing an A that is a little low: the bubble under its ring, an arrow pointing up, the line “Roll the flute out a little” and A’s fingering.',
    },
    tune: {
      title: 'Tune: one note, held until it’s home',
      does: 'Your child picks a note with the two arrows, taps the ring to hear it, then plays it and steers the bubble into the ring. Every note of the flute is there, from the lowest C up three octaves, each with its fingering. The line says what to change: on A it talks about the head joint, on other notes about rolling the flute. If the octave above or below pops out instead, it asks for gentler or faster air, and for any other wrong note it says “Check your fingers”.',
      why: 'Tuning to a chosen note keeps the target still. If your child plays another note by mistake, the tuner doesn’t move the target: the note that was played shows up in its own colour at the top or the bottom of the window, so a wrong note and an out-of-tune note look different. The octave above or below gets its own message because a beginner overblows or underblows, and that’s fixed with the air, not the fingers.',
      how: 'Start each practice here, with a long A. Then pick the two or three notes in the piece that sound sour and hold each one until it comes home. It’s long-note practice with something to aim at.',
      shotAlt:
        'The tuner’s Tune view: A4 in its home ring between the two arrows that choose the note, the line “Play A4” and A’s fingering below.',
    },
    howtotune: {
      title: 'How to tune the flute',
      does: 'Four picture cards: warm the flute up first; tune on A by moving the head joint in or out by the thickness of a coin; check each note; and what to do when one note is still off. A tap on the tuner’s line opens them whenever it talks about the head joint or about rolling the flute.',
      why: 'Knowing a note is low doesn’t tell a beginner what to change on the flute. The cards show it. Each one is a picture with a sentence or two, because the child holding the flute is the one who has to read it.',
      how: 'Go through all four cards together once, flute in hand. After that, the first two are the routine before every practice: a few long notes to warm the flute, then A.',
      shotAlt:
        'The second card of How to tune: two drawings of a flute, one with the head joint pushed in and one with it pulled out, over the words “Tune on A4”.',
    },
    find: {
      title: 'Find: from the name to the place',
      does: 'A note’s name appears, and your child slides a finger up and down the staff to its line or space, then lets go. Ten notes make a round. Hits in a row light up flames, and the round ends with a trophy.',
      why: 'There are no numbers on the screen: a round ends with a trophy and the keys of the notes it asked, with no score. A touch that gets cancelled doesn’t count as an answer, and a note found first time often enough earns a star on its key.',
      how: 'One round a day is plenty. Use Pick to keep the round to the notes of the current piece, and add a new note whenever the teacher does.',
      shotAlt:
        'The Find game: C4 asked and found on the staff, four flames for four hits in a row and four stars for the round so far.',
    },
    hear: {
      title: 'Hear: from the sound to the page',
      does: 'The phone plays a short phrase and shows its first note on the staff. Your child writes the rest by ear, one note at a time, with the same slide and let go. The loudspeaker button plays the phrase again, as many times as it takes.',
      why: 'It’s the same staff, played by ear. Phrases start at two notes, grow to four as they come out right, and shrink again after a miss. They move by steps and thirds, because a beginner hears steps long before leaps.',
      how: 'Ask your child to sing the phrase back before writing it down. Playing it again is always allowed. Keep to a few notes in Pick at first.',
      shotAlt:
        'The Hear game: the first note of a phrase on the staff, a slot with a question mark for the next one, and the loudspeaker button that plays the phrase again.',
    },
    hold: {
      title: 'Hold: long notes with a balloon',
      does: 'Your child plays the note written on the balloon and holds it. The balloon grows for as long as that note sounds, and pops when it’s full, after a bar of four slow beats. If the note breaks off, the balloon sinks back down, ready for another go. A different note grows nothing: it shows up beside the balloon, and the line says what to change. The note’s fingering sits above the balloon.',
      why: 'The pop at the end was a child’s own idea, the first time the game was tried. Loudness, tuning and holding on past full are never judged; when the sound gets pushed, the line only says “Soft and steady”. Every balloon asks for the same full bar.',
      how: 'Play a round at the start of practice, right after tuning. Breathe in when the line says “Breathe in”, then play softly and evenly. Use Pick to choose the notes, and slip the new ones in.',
      shotAlt:
        'The Hold game: a balloon marked G most of the way to its full size, the line “Soft and steady” and G’s fingering above it.',
    },
    pick: {
      title: 'Pick: choose the notes',
      does: 'Pick opens all fifteen notes the games can ask, from C4 up two octaves. A tap switches a note on or off, and one switch decides whether a note sounds when it’s found.',
      why: 'Which notes get practised is up to the child and the teacher, so the app never adds a note on its own.',
      how: 'Switch on the notes your child has met in lessons, and nothing else. The same choice covers all three games, so Hear and Hold practise those notes too.',
      shotAlt: 'The note picker: fifteen note keys with C4 to G4 switched on, a switch for the sound and an OK button.',
    },
    chart: {
      title: 'The fingering chart',
      does: 'Your child taps a letter, adding ♯♭ for a sharp or a flat, and sees that note in every octave the flute plays: on a staff, by name, and as the flute’s keys with the ones to press filled in. Left hand and right hand are marked. A tap on a chart opens that note in the tuner.',
      why: 'A flute teacher asked for it, and it’s drawn the way that teacher writes fingerings out by hand for pupils: every key of a concert flute where the handwritten sheet has it, the trill keys included.',
      how: 'Open it whenever your child isn’t sure of a note in the piece. A quick look beats a guess. Then tap the chart and check the note in the tuner.',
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
    has: 'Press and hold the robot at the top of the app and the credits open: the app’s version, two buttons, the address of this website and where the robot and the flute’s sound come from. “Tune library” opens this website’s tunes in the phone’s browser. “Open a tune file” opens the phone’s own file picker, for a MusicXML file. A tune opened either way lands on the Flute screen’s shelf, and a tap on a book keeps it there.',
    why: 'A long press is a grown-up’s way in, so nothing on a child’s screens leads out of the app. The two buttons and the website’s address are the app’s only ways to the web, and they all sit here.',
    how: 'Use “Tune library” to find new pieces: tap a tune on the page, open it with Flute Assistant and choose a book. For a file from a teacher, save it on the phone first, then pick it with “Open a tune file”: tapping the file in a file manager may not offer Flute Assistant at all.',
    shotAlt:
      'The credits over the Flute screen: the app’s name and version, the Tune library and Open a tune file buttons, the website’s address, the copyright, the lines about the robot and the flute’s sound, and an OK button.',
  },
  toChapters: 'All chapters',
  cta: {
    title: 'Try it at the next practice',
    text: 'Flute Assistant is free, with no ads and no account to make.',
  },
};
