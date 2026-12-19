# What the next release must change outside the app

The release that carries the flute tab's redesign (plan `docs/superpowers/plans/2026-12-10-flute-tab-redesign.md`, stages 1
to 6) changes how a tune comes in: a file goes straight into the open book (since stage 2), and since 2026-12-11 the tune's
tab has 📂, whose drawer holds "Tunes on the website" and "A file on the phone", while the credits keep only the address.
The website deploys on push, so these changes go in with the release, not before it. Line numbers are those of
2026-12-11, as a hint: search for the words given. Proposed new text is given in both languages where it is a sentence;
a guide card's part stays under 300 characters (Croatian 340), and its reasons come from the app's own docs, never told as
the app's history (`site/CLAUDE.md`). Check with `cd site && npm test && npm run build`.

Work through it before a release (`README.md`), then empty it.

## 1. The site's texts from stage 2: a file goes into the open book

- [x] **The store picture's alt**, `site/src/i18n/en.ts:53` and `hr.ts:53` ("The shelf of six books under the words “Tap a
  book for the new tune”" / "Polica sa šest knjiga ispod riječi „Dodirni knjigu za novu pjesmu“"). The shelf is gone: retake
  the picture (section 4) and describe what it shows. If it shows the Load drawer:
  - en: "More tunes to play. The drawer under the tune’s folder: a tune from the tune library or a file on the phone goes
    into the book that is open."
  - hr: "Još pjesama za sviranje. Ladica ispod mape na kartici pjesmice: pjesma iz knjižnice pjesama ili datoteka s mobitela
    ide u knjigu koja je otvorena."

  Done in the Play listing's Task 8 (2026-12-18): the tunes picture is its own capture of the Load drawer (`captures/<lang>/6-load.jpg`), and
  its alt says what it shows ("The drawer the folder key opens on the Tunes screen: the line “The new tune goes into 1” over
  two buttons …" / "Ladica koju otvara tipka s mapom na ekranu Pjesmice …").
- [x] **The FAQ's "Can I add my own tunes?"** (Done in the website's Stage 1 (2026-12-18); the Croatian names a slot "pjesmica", as the app does.), `en.ts:205` and `hr.ts:205` ("choose a book for it", "press and hold the
  robot … “Open a tune file”", "so pick an empty one"). Keep the sentence about one-line tunes; the rest becomes:
  - en: "Yes, as MusicXML files (.musicxml or .mxl). The easiest way is the [[tune library]] on this website: in the app,
    tap 📂 on the tune’s tab, then “Tunes on the website”, tap a tune and open the download with Flute Assistant. For a file
    from a teacher, tap “A file on the phone” instead. The new tune goes into the book that is open and replaces what it
    held, so open an empty one first."
  - hr: "Da, kao MusicXML datoteke (.musicxml ili .mxl). Najlakše je preko [[knjižnice pjesama]] na ovoj stranici: u
    aplikaciji dodirnite 📂 na kartici pjesmice, pa „Pjesmice na webu“, dodirnite pjesmu i otvorite preuzetu datoteku
    aplikacijom Flute Assistant. Za datoteku od nastavnika dodirnite „Datoteka s mobitela“. Nova pjesma ide u knjigu koja
    je otvorena i zamjenjuje ono što je čuvala, zato najprije otvorite praznu."
- [x] **The tunes page's lead** (Done in the website's Stage 1 (2026-12-18).), `en.ts:255` and `hr.ts:255` ("pick a book for it to live in" / "odaberite knjigu u kojoj
  će živjeti"):
  - en: "… as MusicXML files. Tap one and open it with the app: it goes into the book that is open."
  - hr: "… kao MusicXML datoteke. Dodirnite pjesmu i otvorite je u aplikaciji: ide u knjigu koja je otvorena."
- [x] **The tunes page's how** (Done in the website's Stage 1 (2026-12-18).), `en.ts:256` and `hr.ts:256` ("press and hold the robot in the app, tap “Open a tune file”",
  "“Tune library” in the same place"):
  - en: "If the phone doesn’t offer Flute Assistant for a tune, tap 📂 on the tune’s tab in the app, then “A file on the
    phone”, and pick the tune from Downloads. “Tunes on the website” in the same drawer brings you back here."
  - hr: "Ako mobitel za pjesmu ne ponudi Flute Assistant, u aplikaciji dodirnite 📂 na kartici pjesmice, pa „Datoteka s
    mobitela“, i odaberite pjesmu u mapi Preuzimanja. „Pjesmice na webu“ u istoj ladici vraća vas ovamo."
- [x] **The guide's books card** (Done in the website's Stage 1 (2026-12-18); its `shotAlt` describes the slot drawer, the user's pick for `books.jpg`, and is checked against the picture when Stage 2 retakes it. The `how` says that 🗑️ under the clef empties a book, 3d.), `site/src/i18n/guide/en.ts:103-108` and `hr.ts:104-109`:
  - `does` ("pick a book", "opens from the robot’s long press, with “Open a tune file”"):
    - en: "Six little books keep six tunes, each with its number on the cover, 1 to 6, and its first notes underneath. 📂 on
      the tune’s tab brings in more, from this website’s tune library or a file on the phone, into the book that is open."
    - hr: "Šest knjiga čuva šest pjesmica, svaka sa svojim brojem na koricama, od 1 do 6, i prvim notama ispod. 📂 na kartici
      pjesmice donosi nove, iz knjižnice pjesama na ovoj stranici ili datoteku s mobitela, u knjigu koja je otvorena."
      (The slots are numbered since 2026-12-12, where a sweet each stood: `ui/flute/SONGBOOK.md`, "The slots' numbers".)
  - `why` ("hide behind a long press on the robot, so nothing on a child’s screens leads out of the app"):
    - en: "A child finds a tune by its book’s number, never by a file name, and the drawer shows which book the new tune goes
      into before anything is chosen."
    - hr: "Dijete pjesmu pronalazi po broju knjige, nikad po imenu datoteke, a ladica prije izbora pokazuje u koju knjigu ide
      nova pjesma."
  - `how`: its last sentence, "so pick an empty one" / "zato odaberite praznu", becomes "so open an empty one first" /
    "zato najprije otvorite praznu".
  - `shotAlt` (the shelf): describe the retaken `books.jpg` (section 4), e.g. "The six books in the drawer under the tune’s
    tab, each its number over its first notes; the open one is blue." / "Šest knjiga u ladici ispod kartice pjesmice, svaka
    sa svojim brojem iznad prvih nota; otvorena je plava."
- [x] **The comments** (Done in the website's Stage 2 (2026-12-18): `og.ts`'s says the slot drawer) `site/src/data/store.ts:43` ("The shelf with a library tune waiting for its book") and
  `site/src/data/og.ts:31` ("The shelf where a downloaded tune waits for its book"): say what the retaken pictures show.
  `store.ts`'s done in the Play listing's Task 8 (2026-12-18); `og.ts`'s waits for the guide's `books.jpg` (section 4), which its card still shows.
- [x] **The Croatian word for a book.** (The user, 2026-12-18: the site follows the app's "pjesmica". Done in the website's Stage 1 (2026-12-18): every Croatian paragraph that named a slot "knjiga", the policy's too.) The site calls a slot "knjiga"; the app's Croatian has said "Pjesmica" since
  2026-12-10 (the tab: "Pjesmica 3, dodirni za drugu"; the drawer: "Pjesmice", "Spremljene pjesmice" since 2026-12-17), and `site/CLAUDE.md` asks the site to
  use the app's words. Recommendation: leave "knjiga" in this release's other sentences as written above, and ask the user
  whether the site follows the app's "pjesmica" before rewriting every Croatian paragraph that names a book.

## 2. The words row

- [x] **The guide's Listen to me card** (Done in the website's Stage 1 (2026-12-18).), `guide/en.ts:90` and `guide/hr.ts:91`: "do what the line under the staff says" /
  "učinite ono što kaže redak ispod crtovlja" becomes "do what the words over the music say" / "učinite ono što kažu riječi
  iznad nota" (the run's words stand over the page since 2026-12-11).

## 3. Stage 6, Load

- [x] **The privacy policy** (Done in the website's Stage 1 (2026-12-18), "the Flute screen" written "the Tunes screen" (3e); also "in the book you choose" became "in the book that is open" / "umjesto pjesmice koja je otvorena", as a file goes into the open slot.), `docs/release/privacy-policy.md:12-15` and `privacy-policy.hr.md:14-18` (the credits' "Tune
  library" and "Open a tune file"), and the date line at the top of each (`Last updated: 2 December 2026` /
  `Posljednja izmjena: 2. prosinca 2026.`):
  - en: "Its credits, which open with a long press on the app's logo, hold the website's address as a link. On the Flute
    screen, the folder on the tune's tab opens a drawer with two ways to bring in a tune: "Tunes on the website" opens the
    app's website in your browser (the browser loads the page, not the app), and "A file on the phone" opens Android's own
    file picker; the file stays on the device."
  - hr: "U zaslugama, koje se otvaraju dugim pritiskom na logotip aplikacije, adresa je web stranice kao poveznica. Na
    ekranu Flauta mapa na kartici pjesmice otvara ladicu s dva načina za novu pjesmu: „Pjesmice na webu“ otvara web
    stranicu aplikacije u vašem pregledniku (stranicu učitava preglednik, a ne aplikacija), a „Datoteka s mobitela“ otvara
    Androidov birač datoteka; datoteka ostaje na uređaju."
  - The site shows the policy from these files, so it changes with the push; the Play Console's link stays.
- [x] **`docs/release/play-console.md`** (Done 2026-12-19, and Scales, missing from its microphone facts and its permission table, added):
  - `:54` (content rating): "the credits' address link and Tune library button open the app's own website" becomes "the
    credits' address link and the flute tab's "Tunes on the website" open the app's own website".
  - `:60-64` (Families, the ways out): there are still two, both to the app's own website, but one is now on a child's
    screen: the website's address as a link in the credits, behind the long press on the logo (since 2026-11-28), and
    "Tunes on the website" in the flute tab's Load drawer (since this release: two taps, 📂 on the tune's tab and then the
    tile), to its tunes page. The drawer's "A file on the phone" opens Android's own file picker and stays on the device.
  - `:91-95` (Data safety): "the credits' link and button hand the website's address to the browser" becomes "the credits'
    link and the Load drawer's website tile hand the website's address to the browser"; "If a review objects to the Tune
    library button, it is one string and one line of the credits to take out" becomes "If a review objects to the website
    tile, it is one tile of the Load drawer to take out (`LoadDrawer.kt`, `LoadWays.kt`); the file tile stays".
- [x] **Teacher Approved.** (Done 2026-12-19.) Add to `play-console.md`'s notes: the Load drawer's "Tunes on the website" leads out of the app
  from a child's screen, the user's decision of 2026-12-11 ("review is less important than this feature"), made while the
  Teacher Approved review was open. It reverses the stage 2 rule that no child's screen leads out of the app. It opens
  only the app's own website, in the phone's browser; the app has no internet permission.
- [x] **The site's FAQ, "Is there a corner for grown-ups?"** (Done in the website's Stage 1 (2026-12-18), on the Tunes screen.), `en.ts:217` and `hr.ts:217` ("so that nothing on a child’s
  screens leads out of the app", "a button to the tune library and one to open a tune file"):
  - en: "Yes: press and hold the robot at the top of the app. The credits open, with the app’s version and a link to this
    website. New tunes come in on the Flute screen, through 📂 on the tune’s tab."
  - hr: "Da: držite prst na robotu na vrhu aplikacije. Otvorit će se zasluge, s verzijom aplikacije i poveznicom na ovu
    stranicu. Nove pjesme dolaze na ekranu Flauta, preko 📂 na kartici pjesmice."
- [x] **The guide's grown-ups' corner** (Done in the website's Stage 1 (2026-12-18), on the Tunes screen.), `guide/en.ts:192-196` and `guide/hr.ts:193-197`:
  - `has` ("two buttons", "the tune waits on the Flute shelf for a book"):
    - en: "Press and hold the robot at the top of the app and the credits open, with the app’s version, this website’s
      address as a link, and the names behind the app and its sounds."
    - hr: "Držite prst na robotu na vrhu aplikacije i otvorit će se zasluge, s verzijom aplikacije, adresom ove stranice kao
      poveznicom te imenima onih koji stoje iza aplikacije i njezinih zvukova."
  - `why` ("nothing on a child’s screens leads out of the app", "the app’s only ways to the web"):
    - en: "A long press is a grown-up’s way in: the credits are for you, and nothing in them is a control for your child."
    - hr: "Dugi pritisak način je ulaska za roditelje: zasluge su za vas i u njima nema ničega čime bi se dijete igralo."
  - `how` ("Use “Tune library” … “Open a tune file”"):
    - en: "Check the version here when you report a problem, and tap the address to open this website. New pieces come in
      through 📂 on the Flute screen."
    - hr: "Ovdje provjerite verziju kad javljate problem, a dodirom na adresu otvorite ovu stranicu. Nove skladbe dolaze
      preko 📂 na ekranu Flauta."
  - `shotAlt`: take out "the Tune library and Open a tune file buttons" / "tipke Knjižnica pjesama i Otvori datoteku s
    pjesmom".

- [x] **The Play listing's full description**, `docs/release/play-listing/text/en/full-description.txt:12` and
  `text/hr/full-description.txt:12` ("To open a file or the tune library, a grown-up can press and hold the robot at the top
  of the app" / "Datoteku ili knjižnicu pjesama odrasla osoba otvara dugim pritiskom na robota na vrhu aplikacije"). A
  Teacher Approved reviewer reads it. Its last sentence becomes:
  - en: "To bring one in, tap the folder on the tune’s tab on the Flute screen: the tune library or a file on the phone."
  - hr: "Novu pjesmu donosi mapa na kartici pjesmice na ekranu Flauta: iz knjižnice pjesama ili s mobitela."
  - Paste it into the Play Console's store listing too (`play-console.md`): the file is the record, the console is what
    shows.
  - Done in the files on 2026-12-18 (the listing brought to today's app, `docs/superpowers/specs/2026-12-18-play-listing-four-languages-design.md`),
    in other words than these: "The folder on the Tunes screen brings one in" / "Donosi ih mapa na ekranu Pjesmice", and the
    Croatian books "Spremljene pjesmice čekaju na šest mjesta s brojevima", the app's own words. The paste is the upload's.
- [x] **The sweets in the Play listing** (the slots are numbered since 2026-12-12, `ui/flute/SONGBOOK.md`, "The slots'
  numbers"): `play-listing/text/en/full-description.txt:9` ("Six little books, each with a sweet on its cover, keep your
  tunes.") and `text/hr/full-description.txt:9` ("Šest knjiga, svaka sa slatkišem na koricama, čuva tvoje pjesmice."):
  - en: "Six numbered little books keep your tunes."
  - hr: "Šest knjiga s brojevima čuva tvoje pjesmice."
  - and `play-console.md:35`, the listing's own words "the animals and the sweets", becomes "the animals and the numbered
    books". Paste the description into the console with the item above.
- [x] **The site's policy test** (Done in the website's Stage 1 (2026-12-18): `credits` holds both of the Load drawer's ways, each asserted; `claims.test.ts` also turns down the old phrases in the site's words, guide and policy.), `site/test/privacy.test.ts:22`, `:31` and `:44-45`: it asserts the policy names the
  credits' "Open a tune file" / "Otvori datoteku s pjesmom", which the new policy text above takes out, so `npm test` and the
  site's deploy fail until it changes with the policy. `credits: /Open a tune file/` becomes `load: /A file on the phone/`
  (hr `/Datoteka s mobitela/`), and the test's name and message "the credits' file picker" / "the credits' Open a tune file"
  become "the Load drawer's file picker" / "the Load drawer's A file on the phone".
- [x] **The site's README** (Done in the website's Stage 1 (2026-12-18).), `site/README.md:80` ("the tune library is "Tune library" on the page, as the app's credits name
  it"): the app's word is now the Load drawer's "Tunes on the website", so "as the app's credits name it" becomes "the name
  it has had since 2026-11-30 (the app's Load drawer says "Tunes on the website")". And `:106-112` (the grown-ups' corner:
  "with the app's two ways to the web, 🌍 Tune library and 📂 Open a tune file", "the credits' 📂 is the way in"): the
  corner holds the credits with the version and the website's address, and a file manager that does not offer the app is
  met by the Load drawer's 📂.

## 3a. The length goes round (2026-12-12)

A held key's note grows to a full bar of the tune's time and then comes round to a sixteenth (spec
`docs/superpowers/specs/2026-12-12-flute-writing-caret-and-length-round-design.md`; `ui/flute/DESIGN.md`, "The length goes
round"), so "to a whole note" is no longer true in 2/4, 3/4, 3/8, 6/8 and 7/8, and a long hold no longer stops at the
longest note.

- [x] **The guide's writing card**, `site/src/i18n/guide/en.ts:72` and `guide/hr.ts:73`, `does` (by 3b's text, Done in the website's Stage 1 (2026-12-18)) ("A key held longer writes a
  longer note, from a quick sixteenth to a whole note." / "Što dulje drži tipku, nota je dulja, od brze šesnaestinke do
  cijele note."):
  - en: "A key held longer writes a longer note, from a sixteenth to a full bar, then starts over." (the part: 299
    characters; "quick" did not fit)
  - hr: "Što dulje drži tipku, nota je dulja, od brze šesnaestinke do punog takta, a zatim ispočetka." (312 characters,
    "brze" kept: it fits)
  - The home page's "Hold a letter key for a long note, tap it for a short one" (`site/src/i18n/en.ts:79`, `hr.ts:79`)
    and the Play listing's "Hold a colourful key for a long note, tap it for a short one" stay true.
- [x] **The store pictures' hold** (Done: 2000 ms in the script, and the shots retaken on 2026-12-18.) (`tools/play-screenshots.sh`, the flute shot): its last key was held 2500 ms, 39 ms from
  the wrap, and is 2000 ms since 2026-12-12; nothing to retake for this alone.

## 3b. The caret (2026-12-12)

The writing staff shows a blue caret where the next note goes, a note can be added anywhere, and a written note is chosen
by a second tap (the first puts the caret after it) (spec
`docs/superpowers/specs/2026-12-12-flute-writing-caret-and-length-round-design.md`; `ui/flute/DESIGN.md`, "The caret
(2026-12-12)"). "A tap on a written note chooses it" is no longer true.

- [x] **The guide's writing card**, `site/src/i18n/guide/en.ts:72` and `guide/hr.ts:73`, `does` (Done in the website's Stage 1 (2026-12-18)). This replaces 3a's text
  for the same part (it keeps 3a's round): the octave, ♯♭ and ⌒ clause gives way to the caret, as the part's 300
  characters (Croatian 340) hold no more, and the card's picture shows the pills, ♯♭ and ⌒ (the user okayed dropping that
  clause on 2026-12-15: "ok").
  - en (285 characters): "Your child presses the letter keys and the tune appears on a real staff, with its note names. A
    key held longer writes a longer note, from a sixteenth to a full bar, then starts over. A blue line shows where the
    next note goes: a tap on a note writes after it, a second tap changes it."
  - hr (302 characters): "Dijete pritišće tipke sa slovima i pjesmica se pojavljuje na pravom crtovlju, s imenima nota
    ispod. Što dulje drži tipku, nota je dulja, od brze šesnaestinke do punog takta, a zatim ispočetka. Plava crta pokazuje
    kamo ide sljedeća nota: dodirom na notu dijete piše iza nje, a drugim dodirom je mijenja."
- [x] **The Play listing's full description**, line 9 of `docs/release/play-listing/text/en/full-description.txt` and
  `hr/full-description.txt` (a Play Console change, which goes through a review):
  - en: "…, as a music book writes it, and you can tap a written note to change or erase it." becomes "…, as a music book
    writes it, and a blue line shows where the next note goes, so a forgotten note can be added anywhere and a written one
    changed or erased."
  - hr: "…, kao u knjizi s notama, a zapisanu notu dodirni da je promijeniš ili obrišeš." becomes "…, kao u knjizi s
    notama, a plava crta pokazuje kamo ide sljedeća nota, pa zaboravljenu notu možeš dodati bilo gdje, a zapisanu
    promijeniti ili obrisati."
- [x] **The guide's writing picture** is the store's flute capture (`site/src/data/guide.ts`, `write: { store: 'flute' }`):
  retaken with section 4's store shots, it shows the caret at the end, blinking (a shot can catch it off: look at it).
  Retaken in the Play listing's Task 8 (2026-12-18): the caret is on, at the tune's end, in all six languages.

## 3c. The piano's caret (2026-12-15)

The piano's writing stage has the flute's caret, taps and key rules (spec
`docs/superpowers/specs/2026-12-15-piano-caret-design.md`; `ui/flute/DESIGN.md`, "Writing the piano"): the blue line shows where
the next piano note goes, a tap on a piano note writes after it, a second tap changes it, and a note or 🧽 in the middle moves
the piano's later notes. Checked on 2026-12-15: nothing outside the app says how the piano is written, so nothing needs a new
text for this.

- The guide (`site/src/i18n/guide/en.ts`, `hr.ts`) names the piano only in the credits line (`en.ts:196`, `hr.ts:197`: "the
  flute's and the piano's sounds"); no card tells how the piano is written, and 3b's sentence about the blue line, written
  for the flute, is as true of the piano's stage. The guide stays as it is.
- The Play listing (`docs/release/play-listing/text/en` and `hr`, the full and the short description, the "What's new"
  files) and the home page's texts (`site/src/i18n/en.ts`, `hr.ts`) do not mention the piano, and no store or guide picture
  shows its stage (`tools/play-screenshots.sh` names no piano), so there is no text to propose and no picture to retake.
- Play's piano now lights its step on the flute's yellow rectangle, with no ring round the heads (spec
  `2026-12-15-piano-caret-design.md`, "Play's piano step"). No text or picture of the guide, the store or the site shows a lit piano
  step (`tools/play-screenshots.sh` names no piano), so nothing to retake or reword.
- [x] If the release's own texts begin to tell that the piano can be written (a "What's new", a guide card, the store
  description), write it as the flute's sentence of 3b: the piano's caret is the same blue line, and a tap on a written
  piano note writes after it.

## 3d. The flute the focus (2026-12-17)

The first screen draws the flute alone with a tune's piano folded into a strip at the page's foot, and the words "👆 Tap to
change, hold to pick a part" at the page's top (spec `docs/superpowers/specs/2026-12-17-flute-first-screen-focus-design.md`;
`ui/flute/DESIGN.md`, "The flute the focus (2026-12-17)"). Checked on 2026-12-17: no text of the site, the guide or the Play
listing says where the words stand or that the first screen shows the piano's lines, so no text changes for it.

- [x] (Done in the website's Stage 2 (2026-12-18): the guide's books and credits pictures stand over today's first screen) Any guide or store picture of the first screen at rest (section 4) now shows the words at the page's top, and a tune
  with a piano folded: retake it with the rest, and check its alt still says what it shows. The store's is retaken (the Play listing's Task 8 (2026-12-18):
  the first screen at rest under the Load drawer, its alt the drawer's); the guide's wait for section 4.

Stage 2 the same day: two 🗑️ keys on the first screen, the flute's under the clef (the whole tune) and the open piano's
before ▴ (the piano), each asking first in a drawer (`ui/flute/CLAUDE.md`, "Clearing").

- [x] The guide's books paragraph (Done in the website's Stage 1 (2026-12-18): "🗑️ under the clef empties a book first" / "ispraznite s 🗑️ ispod ključa") (`site/src/i18n/guide/en.ts`, the `how` with "A new tune replaces what its book held, so
  pick an empty one", and its Croatian in `hr.ts`): a book can now be emptied with the 🗑️ under the clef, so it may say
  that too (checked 2026-12-17: no other guide or Play text says how to empty a slot). A picture of the first screen at
  rest shows the 🗑️ (retaken with the rest, section 4).

## 3e. The tab's word: Tunes / Pjesmice (2026-12-17)

The flute's tab says "Tunes" / "Pjesmice" ("Flute" / "Flauta" before), and the slot drawer's spoken name in Croatian is
"Spremljene pjesmice" (no text outside the app says it). Every text that names the tab or its screen changes with the
release; the digital flute as a thing ("a digital flute", "digitalna flauta") stays. Line numbers are those of 2026-12-17.

- [x] The tab names (Done in the website's Stage 1 (2026-12-18)), `site/src/i18n/en.ts:58` and `hr.ts:58` (`tabs: { flute: 'Flute' … }` / `'Flauta'`): "Tunes" /
  "Pjesmice". The guide's chapter list and headings read them (`guide/index.astro`, `tabName`).
- [x] (Done in the website's Stage 1 (2026-12-18)) "The Flute screen" / "Ekran Flauta" and "the Flute, Tuner and Notes screens" / "ekranima Flauta, Štimer i Note":
  `en.ts` and `hr.ts` lines 43, 143, 197, 309, 314; the guide's `en.ts` 50, 76, 196 and `hr.ts` 51, 77, 101, 197. Say "the
  Tunes screen" / "ekran Pjesmice" ("na ekranu Pjesmice", "na ekranima Pjesmice, Štimer i Note"). Done for the retaken
  pictures in the Play listing's Task 8 (2026-12-18): the write picture's alt (`store.alts.write`) and the guide's write card's `shotAlt`.
- [x] (Done in the website's Stage 1 (2026-12-18): written with the new words) This file's own proposed texts in section 3 ("on the Flute screen", "na ekranu Flauta"): the same words.
- [x] The Play listing, `docs/release/play-listing/text/en/full-description.txt` and `hr/`: line 8's heading ("🎼 FLUTE:
  WRITE YOUR OWN TUNES" / "🎼 FLAUTA: SMISLI SVOJU PJESMICU") and line 33's screens. For the heading: "🎼 TUNES: WRITE
  YOUR OWN" / "🎼 PJESMICE: SMISLI SVOJU".
- [x] (Done in the website's Stage 2 (2026-12-18): the guide's six others, in English and Croatian) Every picture with the tab bar or the rail shows the word: they are retaken in section 4 anyway. The store's phone and
  tablet pictures and the guide's listen, which, howtotune and hold are retaken (the Play listing's Task 8 (2026-12-18)); the guide's others wait.
- [ ] `docs/release/play-console.md` (lines 6 and 135) says "flute tab" / "The Flute tab" in the permission notes given
  to Play: change them only when that form is sent again, as a change there goes to review.

## 3f. Four more languages (2026-12-17)

- [x] (Done in the website's Stage 4 (2026-12-18): the site speaks the four, and their credits and Load drawer open their own
  pages, `/<lang>/` and `/<lang>/tunes/`, `LoadWaysTest` and `CreditsTest` checking each) The app speaks German, Spanish,
  Italian and French (spec `docs/superpowers/specs/2026-12-17-four-more-languages-design.md`); the Play listing in the four
  and the website in the four follow, each its own piece of work. Until the site speaks them, the four's credits and Load
  drawer open the English pages (`credits_website_link`, `credits_library_url`): change those when it does.
- [ ] The four's pages are live before this release reaches anyone: `site.yml` deploys from `main` only, so the site's
  pages go up when this branch is merged, and the app's links and the four listings (`play-console.md`, "Six listings")
  point at them.

## 4. Pictures

- [x] (Done in the website's Stage 2 (2026-12-18), the run in six languages since; the slot drawer, the user's pick; the other four were drawn today in the
  listing's Task 8) The guide's pictures (`tools/play-screenshots.sh guide …`, `site/README.md`, "The guide's pictures"), both
  languages: `books.jpg` (the slot drawer, or the Load drawer: pick one, and write its alt to match; numbers on the covers
  since 2026-12-12), `play.jpg` and
  `listen.jpg` (the first screen in motion: the words over the page, no fingering, no marks in Play), and `credits.jpg`
  (no buttons). `listen.jpg` is retaken (`tools/guide-shots/draw.sh`, the Play listing's Task 8 (2026-12-18)), with `which`, `howtotune` and `hold`.
- [x] The store's flute screenshots and the tunes picture (`npm run store-shots` from new captures; the `release` skill),
  then the link-preview cards (`npm run og-cards`), which draw from the guide's pictures. Done in the Play listing's Task 8 (2026-12-18), in all six
  languages; the tunes card draws again once `books.jpg` is retaken (Done in the website's Stage 2 (2026-12-18): redrawn).

## 5. When this list is done

- [x] `cd site && npm test && npm run build` passes. (2026-12-19, with 2.2.0 in `gradle.properties`.)
- [ ] Empty this file to its first heading and the line that says to work through it, for the next release.
