# The songbook

Since 2026-11-10 the metronome's tempo and beat have one owner, `MetronomeSettings`
(`domain/settings`), so the hand-over this file describes is done in one place: `openBook` reads the
owner for the book being left and then updates the owner with the opened book's speed and beat, and
`MetronomeViewModel` follows the owner (a running metronome jumps to the new tempo as before).
`FluteScreen` no longer holds the metronome's ViewModel, `openBook` returns nothing, and there is no
order for the screen to keep. Read "`FluteScreen` ... calls `MetronomeViewModel.setBpm`" below that way.

Since 2026-11-26 a book is a score (spec `docs/superpowers/specs/2026-11-26-musicxml-score-model-design.md`): `Book`
holds a `Score`, which carries the tune with its own tempo and time signature, the `Shelf` type is gone (the view model
keeps the books and the open index), and the books are MusicXML files ("Storage" below, as it is now). Read
`List<TuneItem>` as the score's line and `MAX_NOTES` as `ScoreWriter.MAX_ITEMS`. A cover's notes are the line's first
five notes, so a tied note shows once (the user at the gate of 2026-11-26: "Once").

Moved out of this folder's CLAUDE.md on 2026-11-05 to keep that file short; read it before changing
books, the tune's tab, the slot drawer (the shelf until 2026-12-10) or their storage.

The songbook (since 2026-11-04, spec `docs/superpowers/specs/2026-11-04-flute-songbook-design.md`;
the user: "child needs to practice more than two tunes and dont want to type notes over again when
tune changes"): the flute keeps six tunes at once, so a child types each school tune in once and
afterwards only switches between them. A `Book` (`domain/flute/Songbook.kt`) is a tune (the same
`List<TuneItem>`, the same `MAX_NOTES` cap, sanitized on load) with its own bpm and time signature,
a `Shelf` is the six books and the index of the open one, and the books sit in six fixed places,
each with a fixed mark that never changes, so a child learns "my school tune is 3": since 2026-12-12 its
number, 1 to 6 (`slotNumber`, drawn by `SlotNumber` in `Shelf.kt`; the next paragraph). Until then each had a
sweet, `Sweet` (`Shelf.kt`), 🍭 🍪 🧁 🍩 🍦 🍬 in that order, six that share no shape or color (the user asked for
"dedicated number of slots, eg 6 with pictures", then "sweets and cookies"; the six were chosen in the 2026-11-04
brainstorm and approved by the user), so a child who cannot read yet would learn "my school tune is the cookie". There are no names, no typing, no choice of
mark, no built-in songs but the first one ("The first tune" below, since 2026-12-22), no delete button, no more than six places and no save step: every change
to the tune goes through `save()`, which writes the open book (`FluteUiState.openBook`; `books` is
the shelf as last stored, `shelf` the same with the open book's tune as the child sees it), exactly
as the single tune was kept before. A screen reader hears the slots as "Book 1" to "Book 6" and in Croatian "Pjesmica 1"
to "Pjesmica 6" (`flute_slot_name`, as the Croatian tab and drawer call a slot a pjesmica since 2026-12-10); until
2026-12-12 it heard the sweets, Lollipop, Cookie, Cupcake, Donut, Ice cream and Candy, in Croatian Lizalica, Keks, Muffin,
Krafna, Sladoled and Bombon (`book_*`).

**The first tune** (since 2026-12-22, spec `docs/superpowers/specs/2026-12-22-onboarding-tour-design.md`, "Stage 1"; the
user: "I would like to have twinkle star at slot 1 as default when app is installed"). A new install finds Twinkle, Twinkle
in slot 1 (`domain/flute/FirstTune`, a `Score` in code: 42 notes in G major, 4/4, 100 a minute), so its first tap on Play makes
music. It is an ordinary tune from then on. `FirstTune.due` asks for all of: never asked before (`first_tune` in the
settings), never updated on this phone (`InstallAge`), settings with nothing stored in them, read before anything else in
`FluteViewModel.load`, and six empty slots; so an update and a backup brought onto a new phone get none, and an erased one
does not come back. `DUE` is stored first and `SETTLED` only once `BookStore.saveNow` says the disk holds it: after a failed
save the tune shows all the same and the next start asks again. When a file starts the app the slot waits for it
(`TuneInbox.reading`): its tune takes the slot in Twinkle's stead, and a refusal, or a file let go, places Twinkle after all.
`flute.first_tune` logs it.
Since 2026-12-23 it has a piano (the user: "as default add piano part that accompany flute"), the app's own and thin: a root held low
each half bar, two notes over it on the second beat, all under the flute (`FirstTune.piano`). The site's Twinkle file has none.

**The slots' numbers** (since 2026-12-12; the user: "I don't like sweets as marks of save slots, convert them to numbers
#1, #2... #6, in one of itteration you draw it", the drawing being the redesign's `flute-a-again.html`, "Numbers", of
2026-12-10, which the user had not picked then). Drawn on the app as #1 to #6 and as 1 to 6, the user picked B, a bare
figure: the tab's # stood over the key signature's ♯, and a child learning sharps reads it as one. The number stands where
the sweet stood, at the size the sweet had in each place (the tab's 28 dp, the Load line's 24, a cover's `coverMarkSize`),
its text `SLOT_NUMBER_FONT` (1.1) times that, bold, in the app's font and the text's color, and on the open tile in
`InkOnFill`, as the chosen color at night is as light as the text (`by_night_the_open_tiles_number_is_in_the_ink`). It is
silent: what it marks says the slot's name. The slots' number is the third number a main screen shows at the user's word
(root CLAUDE.md, "Kid-friendly UI constraint"); the books' files, their order and the open book are as they were, so the
cookie's tune is book 2's.

While a book is open its speed and beat are the metronome's: the speed knob, its panel and the
metronome tab change them as before, and `save()` writes the metronome's current bpm and time
signature with the tune, so a change made on the metronome tab while the cookie is open is the
cookie tune's new speed (intended, "yes, each tune keeps its own speed and beat"). Opening another
book is `FluteViewModel.openBook(index)`, and its order matters because `FluteViewModel` and
`MetronomeViewModel` never reference each other: `openBook` first reads the metronome's config from
`SettingsStore` and saves it with the tune of the book being left (also when that book is empty,
where the speed is never used), then switches `tune`, `openBook`, `timeSignature` (the staff is
written in the new book's beat; an empty book keeps the current one), clears the marks of the last
Your turn and forgets the key let go of, and only then returns the `Pulse` the metronome must take;
`FluteScreen`, which holds both view models as it does for the speed panel, calls
`MetronomeViewModel.setBpm` and `setTimeSignature` with it afterwards (never `SettingsStore`
directly: those calls update the metronome state the knob and the metronome tab draw, save the
config and pass it to a running metronome, so a drum clicking in the background jumps to the new
tempo, which is acceptable). Were the setters to run first, the book left would record the new
book's speed. The returned bpm is the book's brought onto the ring's 40 to 200 (`TempoBand.MIN_BPM`
and `MAX_BPM`). It is null, and the metronome stays as it is, for an empty book (the child writes the
new tune at whatever speed and beat the metronome has, and the book records them when it is left),
for the open book picked again (logged as `flute.shelf_close`, nothing else changes) and for an index
off the shelf. Wiping a tune with the sponge until nothing is left empties its book, which stays
open, the staff blank and the tab showing its number; there is no other way to empty one, so with
all six full the child wipes one to reuse it. After a restart the stored open book is opened and its
speed and beat are already the metronome's, so nothing needs applying.

Storage since 2026-11-26 (spec, "Storage and the one-time conversion"; `data/books/CLAUDE.md`): `BookStore`, made
by `FileBookStore`, keeps each book as `files/books/book_<index>.musicxml` (`data/musicxml`'s text), an empty book as
no file, and `SettingsStore.saveOpenBook` keeps `open_book`. A save starts at once, outlives the screen and lands whole
or not at all; a file that cannot be read is an empty book left in place. The first start of a build with files
converts what the settings held (`LegacyBooks`, the decoders below, frozen): each book that is not empty and has no
file is written, and each book's key (`book_0` to `book_5`; `tune` with book 0) goes once its file is there, book by
book; a book whose write failed keeps its key and shows its tune all the same; a file already there is never written
over. The migration from the single tune keeps its rule: decided by `open_book` alone.

Until 2026-11-26 storage was `SettingsStore.loadShelf`, `saveBook(index, book)` and `saveOpenBook(index)`
(`SharedPreferencesSettingsStore`): each book is one string `"<bpm>;<time signature name>;<tune>"`
(`Songbook.encode` / `decode`, the tune in `Tune.encode`'s format, which has no `;`) under `book_0` to
`book_5`, and `open_book` is the open index. Reading is lenient, so a damaged book never loses the
other five: what cannot be read becomes the metronome's bpm and time signature, or an empty book, and
the tune is decoded with the book's own bpm as `legacyBpm`, so a tune from before lengths were
snapped keeps its rhythm. The migration from the single tune is decided by `open_book` alone: when
the key is missing the shelf was never stored (an update from before the songbook, or a fresh
install), the old `tune` key becomes book 0 (🍭) at the metronome's stored bpm and time signature,
book 0 is opened, and `book_0` and `open_book` are written and `tune` removed in one edit, so it
runs once. It is never decided by whether the books are empty: a child who wipes all six must not
get the old tune back on the next start, and once `open_book` exists a `tune` key is ignored
(`Songbook.restore`, `SongbookTest`; `SharedPreferencesSettingsStoreTest` in `androidTest` runs the
store over a throwaway preferences file, the first test of the store, and its "fresh store" gets the
process's cached preferences, so it checks the key layout and encoding, not the disk write).

The book button (`BookButton`, `Shelf.kt`) went with stage 5 of the redesign (2026-12-11): the first screen on its side
took the tune's tab, which opens the drawer as upright (the next paragraph but one), and writing on its side took
upright's row, the instrument tabs and ✓ OK, which leads back to it. From 2026-12-10 it had stood only where the old screens still stood (while a tune ran and on its side; upright
running went to the first screen at stage 3). What follows is how it was. It was the open book itself, drawn as a little book like the
shelf's (the user, later on 2026-11-04: "sweet icon that shows what slot is currently active should
have same book layout with sweet same as load screen has", and from three true-size mockups,
`book-button-shape.html`, "A is fine"): the shelf's `LittleBook` at the `CornerBook` sizes (a 7 dp
spine, page edges 6 dp out and 4 / 2 dp in from the cover's top and bottom, corners 4 dp at the
spine and 12 at the edge), `StaffGeometry.CORNER_BUTTON` (54 dp) wide with its page edges (the
cover 48) and `BOOK_BUTTON_HEIGHT` (64 dp) tall, with the knob's 5 dp shadow, the open book's sweet
at 26 dp (in dp, as on the shelf, so a large font scale cannot push it off the cover) and no label
(the tune is on the staff beside it; five note bubbles would be 5 dp dots at this size). The cover is
the chosen color (`FluteColors.chosen`, sky by day and light at night), as the open book's is on the shelf, so the
child sees on the staff the very book they picked; it sits under the speed knob one corner up: the
knob says how fast, the book under it says which tune. Until 2026-12-01 it was `Sun`, the knob's yellow twin. It replaced a round white button the same
day (white then because it was "not chosen"; the user's "same book" overrode that). It stands at
the staff's bottom left, under the clef, beside the names row, at
`StaffGeometry.bookButtonTop`: centered on the names' pills (`NAMES_TOP + PILL_HEIGHT / 2`), in the
column left of `NOTES_CLIP` (57 dp) that is empty from under the clef (`CLEF_BOTTOM`, 166.9 dp since 2026-11-24, the
music font's clef's foot; 167 for the drawn clef's hook before) down to the bottom of the marks row
(`TOTAL_HEIGHT`, 257 dp), so nothing moves and nothing is covered (`StaffGeometryTest` checks it at
both scales). At `RunningStaffScale` the cell grows and the button does not; only its position
follows the scaled geometry. It shows on an empty tune too, and while the tune runs it stays, faded
and not pressable, still showing its sweet (the knob is inert then too; the sweet stays because,
unlike the animal, it does not walk the staff). Since stage 3 of 2026-12-10 it stands on a phone on its side alone: upright
the first screen has the tune's tab in its place, at rest and while the tune runs (below; from 2026-12-08 until then, upright
in Play of a tune with a piano neither the book nor the knob was shown, the flute's picture key standing there). The book fades as one layer: `LittleBook` fades
its page edges and cover together and passes `fade = false` to its `ChunkyButton`, since a cover
faded on its own would show the page edges behind it through its open edge. Only the cover is
pressable and carries the description; `FluteScreenTest` checks the cover's 48 x 64 and that the
page edges, 6 dp further right, end before the notes. It was first sketched at the staff's top right
(approved from the sketch, "A is fine"), and turned down on the real staff for two reasons: the tune
is shown scrolled to its end with `NOTES_END_PADDING` at 4 dp, and every note from c² up has its stem
top inside the button's 0 to 59 dp, so it covered the newest notes' stems; keeping the staff's end
clear instead (about 60 dp of end padding) made every long tune show about two beats less. True-size
mockups of the three places (`button-fit.html`) went back to the user, who chose bottom left, under
the clef, beside the names, on 2026-11-04 ("C is fine"). A screen reader heard "Book: Cookie, tap to
choose another" (`flute_slot_button`, the tune's tab's own words since 2026-12-10, the user's yes: "Tune: Cookie, tap to change"
before), never a number (the slots' numbers came on 2026-12-12, after the button went). A tap calls `FluteViewModel.openSlots()` (`openShelf()` until
2026-12-10), which ends a playback (`flute.stop`, reason `book`), a Your turn (`flute.listen_stop`, reason `book`) and a held
key as `openSpeed()` does and leaves the tone player open, and opens the slot drawer (`FluteUiState.drawer`).

The tune's tab (`TuneTab`, `TuneTab.kt`; since 2026-12-10, spec `docs/superpowers/specs/2026-12-10-flute-tab-redesign-design.md`,
"The first screen (upright)", the user's pick of the tab on the page): on the first screen, at the right of the knob's row,
a tab standing on the page's top edge, white with the card's own pale outline and no dark ring or shadow, its foot drawn
over the card's outline so tab and card are one shape (the row is drawn after the page, `zIndex`), `StageCorner` (32 dp)
in from the card's end, clear of its round corner. It is 80 by 52 dp over the card (`TuneTabWidth`, `TuneTabHeight`), the
open slot's number (`SlotNumber` at 28 dp, the sweet's size until 2026-12-12) and a ▾ in muted text, both in dp; a screen
reader hears "Book 3, tap to choose another" (`flute_slot_button`; "Book: Cupcake, ..." until 2026-12-12), and the number and
the ▾ say nothing. A tap is `openSlots()`, as the book button's was. While a tune
runs it stays where it stands, faded and doing nothing, as the knob beside it (since stage 3, when Play and Listen to me came
onto the first screen; the running screen kept the book button until then); it has no shadow to keep, as part of the page.
Since stage 6 (2026-12-11) it has a second half, 📂, split from the number's by a thin line in the border color, the two
the mockup's 160 dp, each half a button to the touch and to a screen reader: 📂 opens the Load drawer (`DESIGN.md`, "Load").

The slot drawer (`SlotDrawer`, `SlotDrawer.kt`, since 2026-12-10; the shelf screen, `TuneShelf`, before, which took the
place of the stage, the keys and the Play row): a `BottomDrawer` (`ui/common`) that rises over whatever screen is shown,
the view model's (`FluteUiState.drawer`), so a turn keeps it open, and leaving the tab closes it with no closing line
(`leftTab`). As it opens a screen reader hears "Saved tunes" / "Spremljene pjesmice" (`flute_slots_title`, its pane title,
never drawn; "Books" / "Pjesmice" until 2026-12-17, when the tab took the words "Tunes" / "Pjesmice" and the user gave the
drawer these; the user's yes of 2026-12-10, after the final review of stage 2 found it said nothing: the tab that opened it leaves the tree),
and it closes on a screen reader's dismiss action too. While it is open the screen under it says nothing to a screen reader
and the scrim takes its taps. Six
`BookCover`s stand in three columns and two rows (sideways in one row, see below), always in their numbers' order (1 2 3 /
4 5 6; the sweets' 🍭 🍪 🧁 / 🍩 🍦 🍬 until 2026-12-12), each a little book (`LittleBook` at the `ShelfBook` sizes,
the drawing the book button shared): a cover square at the spine and round
at the edge that opens (`BookLook.shape`), a dark spine down its left edge, page edges (thin lines on
paper) showing past its right edge, the number large in the middle and under it a white label with
the tune's first notes (`Book.coverNotes`, up to five, rests and breaths skipped) as `NoteBubble`s in their letters'
colors, at their full 22 dp and as many as the tile has room for (`coverNotesThatFit`), so every label is the same size:
three on a 412 dp phone, two at 360 (since 2026-12-10, the final review of stage 2: the shelf's wide books held five, and
five squeezed onto a drawer tile were 9 to 13 dp across, their letters too small to read). A name that cannot stand
inside its 22 dp circle even at the bubble's 8 dp floor (fixed do's "Sol³", "Do♯⁴") widens its bubble into a pill at the
label's full 11 dp, and the label shows the first notes that fit (two of three in Spanish on a 412 dp phone); where not
even the first fits (a one-bubble label, 640 and 595 on its side), that bubble shows its color alone (`coverMarks`,
since 2026-12-17, the user's yes). English, Croatian and German names, sharps too ("C♯⁵", "cis²"), stand inside their
circles on every tested phone, as before. The open book's cover is `FluteColors.chosen` (`Sun` until 2026-12-01),
the others `colors.raised`, and dark mode follows `FluteColors` as every other card. An empty book
has its number whole, as every book, and a blank label in a dashed, pale outline (`dashedBorder` in `colors.border`,
the app's sign for an empty place: the staff's hint, an unchosen note; since 2026-11-10, from the review of that day:
its sweet was faded before, and faded is how a button that cannot be pressed looks everywhere else, Play on an empty
tune, the sponge, while an empty book is the very one to tap for a second tune; `an_empty_tile_shows_its_number_whole`
and `an_empty_tiles_label_is_dashed` pin it on the emulator). A book with only a piano (`Book.pianoOnly`: piano notes and
no flute note, which a child gets by writing a piano and sponging the flute, whose 🧽 never wipes the piano) has a solid
label with the toggle's own piano picture where the bubbles go, a bubble tall and smaller on a label of one bubble, and a
screen reader hears "Book 2, piano" / "Pjesmica 2, klavir" (`flute_book_piano`; since 2026-12-10, the user's pick A of two drawn
on the emulator, the other the piano's first notes as bubbles, which looked like a flute tune; before, "0 notes"
over a solid, empty label; `a_book_with_only_a_piano_shows_the_piano_on_its_label` pins it on the emulator). A book
whose flute holds only rests and whose piano sounds nothing keeps the solid blank label and "Book 2, 0 notes": it is
true, and a book of only a rest is not empty (`Book.isEmpty`); the user, 2026-12-10: "leave it". There is
no word anywhere in the drawer, and no number but the slots' own. One tap
on a tile is `onSlot(index)`, `FluteViewModel.chooseSlot`, which closes the drawer and calls `openBook`
(which gives the metronome the book's speed and beat itself); the open tile's tap only closes it; the phone's Back, a
swipe down and a tap on the scrim close it with nothing changed (`dismissDrawer`, `flute.shelf_close`; `ui/DESIGN.md`,
"The phone's Back"); there is no OK, and a stray tap loses nothing, since every tune is kept as it is. A tile is as wide
as its share of the drawer (12 dp apart, 20 dp in from its sides) and 146 / 116 of that tall (the mockup's), less where
the room would not hold the rows under 48 dp of the screen; about 116 x 146 dp on a 412 dp phone, 99 x 124 on a 360 dp
one, so the drawer fits a 360 x 640 dp phone at any text size and never scrolls. The number is sized from its cover, not
set, as the sweet was: `coverMarkSize` is 0.32 of the cover's height (the mockup's 36 px sweet on a 112 px cover, a third of its height), at
least 40 dp (`MarkMinSize`, on a short cover) and at most 0.625 of the room between the spine and the cover's other edge
(the tile less 35 dp), in dp rather than sp so a large font scale cannot push it out or onto the label: about 45 dp on a
412 dp phone and 40 at 360, the mockup's (the shelf's half of the room, `sweetSize`, gave 32 there and went with the
final review of stage 2); a third leaves the label and the gap under the number their room at every height from 116 dp up.
A screen reader hears each cover as one node, "Book 2, 3 notes" (`flute_book_notes`, the
note-count plural), "Book 3, empty" or "Book 1, open now" ("Pjesmica 1, otvorena", "Pjesmica 3, prazna"), and the number
and the bubbles on it stay silent (the wording was chosen in the same brainstorm and approved by the user; the slots' names
are numbers since 2026-12-12).

A tune from a file (since stage 2, 2026-11-26, spec `docs/superpowers/specs/2026-11-26-musicxml-tunes-in-design.md`;
since 2026-12-10 it goes into the open slot at once, spec `docs/superpowers/specs/2026-12-10-flute-tab-redesign-design.md`,
the user: "when file is loaded it should automatically populate current slot"): a MusicXML file opened with the app
(`data/musicxml/CLAUDE.md`), or, since 2026-12-11, picked through the tune's tab's 📂 (the Load drawer's "A file on the
phone", Android's own picker; `DESIGN.md`, "Load"), or downloaded through its 🌍 and opened with the app, is checked and put
in the `TuneInbox`; the flute's view model takes it as it comes
(`onIncoming`, once the books are read: a file can be what starts the app, and then it lands in the book that opens with
it). What runs stops, a held key ends with the length it made, a waiting ♯♭ or ⌒ and the sticker face close (reason
`file`), and a tune is written over the open book with no question (`placeInOpenSlot`; the user's call of stage 2: a
child can type it again, and asking is another screen): the metronome takes its speed (on the knob's ring) and beat, and
the naps end. A refusal leaves the open book as it was, and its line ("🙈 The app can't read this file", "🙈 The app
can't write this tune yet", "🙈 This tune has notes the flute doesn't have", "🙈 This tune is too long";
`Refusal.labelRes` in `ui/common/Labels.kt`) stands until the next tap (`FluteUiState.refused`). Either way writing, the
speed panel, a drawer and the microphone card close, the first screen shows, and `FluteUiState.fileCame` has the frame
show the flute tab (`ui/CLAUDE.md`). The refusal's words stand where the run's words do, upright in the row over the page in
place of the knob and the tab (`FirstScreen`'s `WordsRow`, since 2026-12-11, the user's "keep that line position across
every screen"; that morning under the flute's part or on the band between the parts, and at the page's top under the
tune's tab, over the staff, before), and on a phone on its side in the same row over the card since stage 5 of the
redesign (writing's column held it over Play until then, `RefusalLine`, its keys giving it their room); a watcher at `FluteContent`'s root sees
the next finger go down, takes nothing from it, and the line goes (`onRefusedSeen`, `dismissRefused`) while the tap does
what it does. Nothing waits any more: the shelf's line, `placeIncoming`, `dropIncoming` and
`flute.file_dropped` went on 2026-12-10. Nothing from the file is shown as words: no title, no name. Logged:
`flute.file_placed` (book: the open one, replaced, notes, key, pickup).

A book with a piano (since 2026-12-08, spec `docs/superpowers/specs/2026-12-08-flute-piano-design.md`, "In a book";
`DESIGN.md`, "The piano in Play"): a book's tune may carry a piano part, which in stage 1 only a file brings. Its file
holds the piano as a second part (`data/books/CLAUDE.md`); a book with no piano is written byte for byte as before.
A file's tune placed in the open book replaces both parts: the book's piano goes with its tune, and a file with no piano leaves
the book with none. Nothing else takes a piano out of a book until stage 2 (the child writing a piano), which is
released with stage 1: the flute's 🧽 never wipes it, not even with the flute's last note, as the child cannot see it while
writing. A book with only a piano is not empty (`Book.isEmpty`): its cover's label is white with no notes, not the dashed
empty one, and a screen reader hears "Cookie, 0 notes", as covers show and count the flute's notes only. Opening a book
or placing a file wakes both of Play's pictures, and a book with a piano has its sound read ahead (`preparePiano`).

Sideways (2026-11-05, spec `docs/superpowers/specs/2026-11-05-landscape-design.md`, "The shelf of tunes"; in the slot
drawer since 2026-12-10): the six tiles stand side by side in one row, like a real shelf, `SidewaysGeometry.MARGIN` (8 dp)
apart, each `weight(1f)` and 146 / 116 of its width tall: about 124 x 156 dp on the 915 x 411 phone, 79 wide at 640 (the
shelf's were 300 dp tall). `SlotDrawerTest` checks them in the room on the phones with their bounds. The little strip
under the number shows as many of the tune's first notes as fit (`coverNotesThatFit`, bubbles 22 dp with `CoverNoteGap`
between and a 10 dp `LabelInset`): three at 915, two at 800, one at 640, as upright shows three or two.

The mark's size (the sweet's until 2026-12-12, the number's since) was the sideways shelf's (`sidewaysSweetSize`, every
tile's `coverSweetSize` from 2026-12-10, `coverMarkSize` since 2026-12-12): the
third of the cover's height with the 40 dp floor, capped at 0.625 of the room between the spine and the cover's other
edge where the upright shelf took a half, and where that falls under 40 dp (the 640 phone: a room of about 48 dp) the mark
keeps 40 dp, or 0.85 of the room on a window narrower than that. On the shelf's 300 dp books that was 58 dp at 915 (the
mockup's), about 47 at 800 and 40 at 640; on the drawer's lower tiles the third of the height is the less, about 50 dp at
915 and 38 at 640. Upright's half-of-the-room cap gave 46, 38 and 24 dp, and 24 was under the book button's 26;
the mark is a child's only cue for "my school tune", so it is not left small. A
sweet's glyph was about 1.05 times its size wide, which the 6 dp `LabelMargin` on each side of a 40 dp sweet in
the 640 phone's room still cleared; a number, its text 1.1 times the size, is narrower. `SlotNumberTest` (`SweetTest`
until 2026-12-12) pins the sizes (and pinned that the sweet was never under the book
button's, `CornerSweetSize`, from 31 dp of room up, until the button went at stage 5).
