# Flute Assistant website

The app's website, https://flute-assistant.bertlab.hr: a landing page, the practice guide, the tune library and the
privacy policy, in the app's six languages: English (`/`, `/guide/`, `/tunes/`, `/privacy/`), and Croatian, Spanish,
Italian, German and French under their codes (`/hr/`, `/hr/guide/`, `/hr/tunes/`, `/hr/privacy/`; `/es/`, `/it/`, `/de/`,
`/fr/` the same, since 2026-12-18). Its one job is to get a family who
searched for a metronome, a tuner or the flute for beginners to install the app from Google Play; the guide tells the
parent or the teacher who wants to know more what the child will practise with it.

Static [Astro](https://astro.build) site, built by `.github/workflows/site.yml` and served by GitHub
Pages. No analytics, no cookies, nothing loaded from another company (the Nunito font is served from
the site).

## Commands

```sh
cd site
npm ci              # once
npm run dev         # http://localhost:4321, reloads on save
npm test            # the tune library's rules (Node's own test runner, test/*.test.ts)
npm run build       # astro check (types) + the site in dist/; refuses a tune with no source line
TUNES_DRAFT=1 npm run build   # the same, letting unsourced tunes through to look at locally
npm run preview     # serve dist/ as Pages will
npm run og-cards    # redraw the link-preview cards with headless Chrome (CHROME=… elsewhere than macOS)
npm run store-shots # redraw the Play listing's eight pictures and feature graphic, which the home page shows too
```

Node 22.18 or newer, which runs the `.ts` tests as they are (the workflow uses 24). The dev server shows the old privacy address as
`/release/privacy-policy/`; the build writes it as `release/privacy-policy.html`, as Pages serves it.

## Where things are

| What | Where |
|---|---|
| Every word on the site, per language | `src/i18n/<lang>.ts` (shape: `src/i18n/types.ts`; the list of languages: `src/i18n/words.ts`) |
| The languages, page paths, Play links | `src/i18n/index.ts` |
| The address (canonical, sitemap, robots, llms.txt) | `site` in `astro.config.mjs`, nowhere else |
| The privacy policy | `../docs/release/privacy-policy.md` (English, the text the Play Console links to) and `privacy-policy.<lang>.md` |
| Screenshots, icon, feature graphic | `../docs/release/play-listing/`, read as they are: the raw captures in `captures/` (the guide's phone frames), the store pictures in `screenshots/`; a release that renews them renews the site |
| Google Play badges | `src/assets/badges/` (Google's official artwork, unchanged) |
| The font's licence, published beside it | `public/Nunito-OFL.txt` (a copy of `../docs/licenses/Nunito-OFL.txt`) |
| Pages | `src/pages/[...lang]/index.astro`, `src/pages/[...lang]/guide/index.astro`, `src/pages/[...lang]/tunes/index.astro`, `src/pages/[...lang]/privacy/index.astro` |
| The practice guide's words, structure and own pictures | `src/i18n/guide/<lang>.ts`, `src/data/guide.ts`, `src/assets/guide/<lang>/` (see "The practice guide") |
| The tunes and their entries | `public/musicxml/*.musicxml`, `src/data/tunes.ts` (see "The tune library") |
| Every page's header (logo, the links to the guide and the tune library, Play button, language menu) | `src/components/Header.astro`: the links sit in the sticky row from 960 px and in a row of their own after it, which scrolls away (and wraps on a phone), below that; the Play button shows from 501 px, on one line; the sticky row stays 70 px on every page, which the tune library's letters (`--abc-top`) and the guide's jump targets count on |
| The look | `src/styles/global.css` (the app's colours from `ui/theme/Color.kt`, day and night) |
| The home page's sections and cards | `src/pages/[...lang]/index.astro`, `src/data/home.ts` (see "The home page") |
| The Play listing's pictures and feature graphic | `src/data/store.ts` (order, colours, magnifiers), the words drawn in them in `../docs/release/play-listing/text/<lang>/pictures.json`, what a screen reader says of them in `store` of `src/i18n/<lang>.ts`, drawn by `scripts/store-shots.ts` (see "The home page") |
| Link previews (what a shared address shows) | `src/assets/og/<lang>/<page>.jpg`, drawn by `scripts/og-cards.ts` from `src/data/og.ts` (see "Search results and link previews") |

## The home page

Since 2026-12-02 the page is a calm sky with white cards, and its colour comes from the Play listing's own pictures, so
the site and the store look like one thing (the user's pick of two drawn layouts, "layout 1"; spec
`../docs/superpowers/specs/2026-12-02-store-and-site-refresh-design.md`). In order: the hero (Listen
to me's picture; the h1 keeps the assistant as its subject), how Listen to me works in three steps, a card per other
screen (`src/data/home.ts`: its store picture, one line, the skills it practises in the guide's names, a link to its
guide card), for parents and flute teachers, accessibility (colour-blind children, TalkBack in part, day, night and
sideways), the promises as one row of chips, the FAQ and the last button. Low cognitive load is the rule: no section
grows past a heading, a line and its cards.

- The pictures are the Play listing's. `npm run store-shots` draws them from the app's captures
  (`../docs/release/play-listing/captures/`) and the guide's drawn pictures, with headless Chrome (`scripts/chrome.ts`,
  shared with the link-preview cards); `test/store.test.ts` fails when a caption or an input changed since. A caption
  that would need a third line stops the script. Every picture's alt starts with its caption's words
  (`test/home.test.ts`), since the words are part of the picture.
- Accessibility is described, not certified. Colour-blind: every note shows its name, colour is never the only
  clue. TalkBack: only what `../docs/superpowers/specs/2026-12-02-talkback-walkthrough.md` backs (names, the speaking
  lines), and what still needs sight. Never "made for blind children", "fully accessible", "high contrast", "WCAG".
- The tune library on the home page (since 2026-12-02): the tunes card (the eighth store picture) counts the library
  with `{count}` from the list, never typed, and links to it beside its guide link; an FAQ answer marks `[[words]]` as a
  link to the library and `[[words|guide]]` as one to the practice guide (`src/i18n/inline.ts`), which the structured data
  and `llms.txt` show as plain words. The parents' card links the guide too, and the FAQ asks "How can I help my child
  practise?" with the guide's routine in one sentence.
- Ink, never white, on a note colour: white on the Rainbow is 3.3 to 1. The guide's chapter colours are their store
  pictures' (Flute takes Write's red, since ink on Listen's blue is 2.5 to 1).

## Search results and link previews

What a search result shows is a page's `<title>` and description: `meta` in `src/i18n/<lang>.ts`, the guide's in
`src/i18n/guide/<lang>.ts`, the tune library's `tunes.metaTitle` and `tunes.description`. They say what a family
types, not what the page is called: the tune library is "Tune library" on the page, its name since 2026-11-30 (the
app's Load drawer says "Tunes on the website"), and
"Free flute sheet music for beginners" / "Besplatne note za flautu za početnike" in a result (Google's suggestions on
2026-11-30: "free flute sheet music for beginners", "easy flute songs for beginners", "note za flautu za početnike").
The tune library's description takes the count from the list (`{count}`, declined by `describeLibrary`), never
typed. Keep a description under about 155 characters, where Google cuts it, with "free", "no ads" and "works
offline" before the cut.

A shared address shows its page's card: 1200 × 630, in the page's language, the app's name, the page's headline,
the hero's first three chips (free, no ads, works offline) and two of the guide's pictures on phones. The home page,
the guide and the tune library have one each; the privacy policy and 404 show their language's home card.
`src/data/og.ts` says which headline and pictures; `npm run og-cards` draws them into `src/assets/og/` and records
their words and the fingerprints of the files they were drawn from in `src/assets/og/cards.json`. `npm test`
(`test/og.test.ts`) fails when a headline, the chips or one of those pictures has changed since: run `npm run og-cards`
and commit the cards with the change (the workflow cannot draw them: it has no Chrome). Apps keep a preview they have
fetched: after a deploy that changes one, Facebook's Sharing Debugger fetches it again.

## The practice guide

`/guide/` (since 2026-11-30) tells a parent or a flute teacher how each view of the app helps a child practise: a
chapter per tab, a card per view, fifteen cards. A card is its picture and four parts, always in this order: what
your child does, why it works this way, how to use it, what it practises (one to three of ten skills). The
structure is language-free (`src/data/guide.ts`: the chapters, each card's skills and picture, the routine at the top
of the page); the words are per language (`src/i18n/guide/<lang>.ts`, written to adults in the polite address; every
language uses the app's own words for everything the app names). `test/guide.test.ts` holds that every card has its
words in every language and its picture in that language's own, and the grown-ups' corner too.

After the chapters comes the grown-ups' corner (`#grown-ups`, since 2026-11-30, the user's ask after not finding how
to open the credits or load a MusicXML file): the credits, behind a long press on the robot, with the app's version and
the website's address as a link. It is a section of its own, with a pill after the chapters' pills,
and not a fifteenth card: a grown-up uses it and it practises nothing, so its one card has its own three parts (what's
in it, why it's hidden, how to use it) and no skills (`corner` in `src/i18n/guide/<lang>.ts`, `cornerShot` in
`src/data/guide.ts`). Its facts come from `app/.../ui/CLAUDE.md` (the credits) and `data/musicxml/CLAUDE.md` ("Which
senders work": a file manager may not offer the app, the Load drawer's 📂 is the way in).
Under the card, since 2026-12-23 (the user's yes), a box asks parents and flute teachers how it goes, with a link that
opens an email to `CONTACT_EMAIL` (`corner.feedback`). It is on the site and not in the app: the app's user is a child.
The policy's Contact section says what an email to us is used for, in every language.

- A view that changes takes its card and its picture with it. The guide describes the app as its pictures show
  it, the same rule as the home page's cards. After a change to a tab, read its chapter beside the app.
- Reasons come from the app's own design record (its `CLAUDE.md` and `DESIGN.md` files: what a teacher asked for,
  what the tests with a child showed, what was left out on purpose). Nobody is named, and a skill is what a view
  practises, never a result promised. A reason is told as what it gives the child, not as the app's history ("two
  earlier versions were tried", "was considered and turned down", "at first the tuner said": rewritten on 2026-11-30).
- The home page's cards each link to their card of the guide (`screens.more`), and so do Listen to me's steps, the teachers' card, the
  header and the footer. Each chapter ends with a link back to the chapter pills at the top (`#chapters`).
- Short parts: a card's part is at most 300 characters in English and 340 in the other five (`test/guide.test.ts`, since
  2026-12-02: low cognitive load). Cut a detail a parent meets in the app before cutting a reason.
- Spacing: every block has the sections' own space above and below; the intro starts as high as the other pages'
  first block, and the closing card gets its space back when it follows a chapter's band. The intro and the cards
  share one column (`.guide-col`), so they start at one left edge.

### The guide's pictures

Five cards show the app's raw captures of a tab (`docs/release/play-listing/captures/`; `cardShot` in `src/data/guide.ts` says which). The other ten, and the
grown-ups' corner, have their own, in `src/assets/guide/<lang>/`, sized and padded as the phone shots are:

- `tools/play-screenshots.sh guide` takes the six a tap or a long press reaches (the credits, Play, the speed panel,
  the slot drawer with a library tune in the open book, Hear, the note picker), with the emulator up and a debug APK
  built, in every language of `LANGS` (all six unless it is set); `tools/play-screenshots.sh guide credits` takes the
  credits alone. It reads each language's words from that language's `strings.xml` (`guide_language_args`, checked by
  `tools/guide-shots/test-guide-args.sh`), so a renamed button needs no change there; a word not found stops that
  language's run, the run names it at the end and fails.
- `tools/guide-shots/draw.sh` draws the five that need a flute's sound, which the emulator has none of (Listen to
  me's signs, the tuner hearing a note, the guide to tuning, Hold's balloon, a Scales round): `GuideShots.kt` beside it hosts the
  app's own frame and tab in a state a child's playing gives, and the script takes the phone's screenshot. It copies
  the class into the app's androidTest for its run and removes it again. They are the app's own drawing of a real
  state, never a mock-up: change a state there only to one the app can be in. All five in every language of `LANGS`.
- Look at every picture before keeping it, in every language: a run that ends well can still have caught a moment too
  early (a drawer still sliding, a phrase still playing). Then `npm run og-cards`, as the cards draw from them.

## The tune library

`/tunes/` lists every `.musicxml` file in `public/musicxml/`, A to Z under its letter (each language's
alphabet in its own order: Croatian's on `/hr/tunes/`, Spanish Ñ on `/es/tunes/`), with a level (♪ to ♪♪♪) and a length worked out from the
file when the site builds. A tap downloads the file, which a phone opens with Flute Assistant. The
filters and letters need no script: radio inputs read by CSS `:has()`.

To add a tune:

1. Put the file in `public/musicxml/`. Its `<work-title>` is the name shown (else `<movement-title>`,
   else the file name).
2. Add an entry to `src/data/tunes.ts` with its `source`: where the melody comes from and why it may
   be published. Only melodies free to publish: never a method book's own piece, nor a song still
   in copyright. Give `title: { hr: '…' }` for a Croatian name, `level` where the worked-out one
   is wrong.
3. `npm test` and `npm run build`. The build fails while a file has no entry, an entry has no file,
   a `source` is empty, or no note can be read from a file (timewise MusicXML, another encoding than
   UTF-8), so nothing unsourced is published, the rest of the site included.
4. A tune with a `source` must open in the app: the workflow's first job (`tunes`) runs the app's own
   reader and check over it, `./gradlew :app:testDebugUnitTest --tests '*LibraryTunesTest*'` from the
   repository's root (Java 25), and the site is not built while one is refused (the test names it and
   why: not written yet, off the flute, too long). A tune with no source is not checked: it is not
   published. The job builds the app's unit tests, so while they do not compile nothing of the site
   publishes, the privacy policy included; the other way round, `release.yml` runs the same test with
   the app's, so an app change that refuses a sourced tune stops the app's release.

The level (`src/data/tune-facts.ts`): one point each for eighth notes, dotted notes, ties, a key
signature, a pickup, a repeat or an ending, a range wider than a fifth, wider than an octave, and 6/8,
9/8, 12/8 or 2/2 time; two for sixteenths. 0–1 points is ♪, 2–4 ♪♪, 5 or more ♪♪♪. The length counts
the notes of the first part as a child plays them, which is what the app writes into a book: repeats, endings and
D.C. al Fine written out, and a tied note counted once. Up to 30 notes is short, up to 55 medium, more is long. It has
counted this way since 2026-11-27; before, it counted the notes as written, which listed London's Burning (28 notes,
all repeated) as short. `tune-facts.ts` walks the repeats as
the app's `Repeats.order` does; a change to one is a change to the other.

### Scales and arpeggios

After the A to Z list, outside its filters and count, the page lists scales and arpeggios by grade (since
2026-12-02, spec `docs/superpowers/specs/2026-12-02-library-scales-design.md`): a card a scale, its key and range, and
two downloads each for the scale and its arpeggio, tongued and slurred (⌒). Grades 1 to 5 since 2026-12-03 (spec
`docs/superpowers/specs/2026-12-02-library-scales-grades-3-5-design.md`): every minor in its three forms, natural,
harmonic and melodic (the natural one for the school's year III), and rows of their own for the chromatic scales and the
dominant and diminished sevenths (no arpeggio, no word over their downloads). No exam board is named anywhere.

They are written by the app, never by hand: `public/scales/` and its list, `src/data/scales.json`, come from
`LibraryScales` (`app/src/test/.../data/musicxml/`), which writes each scale with the app's own engraver and writer at
the guide speed of its grade. To change them, change `LibraryScales` (or the scale rule, the app's `domain/scales`) and
run, from the repository's root:

```sh
WRITE_SCALES=1 ./gradlew :app:testDebugUnitTest --tests '*LibraryTunesTest.write the scales'
```

(only the writer: with the whole class, a check JUnit runs before it would fail on the old files). `LibraryTunesTest`
then fails while a published scale is not what the tool writes or the app refuses one, so the
workflow's `tunes` job guards them as it guards the tunes, and `npm test` and the build fail while the list and the
folder disagree (`src/data/scales.ts`).

## Adding a language

German, Spanish, Italian and French were added this way on 2026-12-18 (spec
`../docs/superpowers/specs/2026-12-18-website-four-languages-design.md`).

1. Its words: `src/i18n/<code>.ts` (a copy of `en.ts`, translated) and its guide's, `src/i18n/guide/<code>.ts`. Add the
   language to `langCodes` and `words` in `src/i18n/words.ts`, in the app's menu order (the first is the default, whose
   pages have no prefix), and to `extendedLatin` there: `test/languages.test.ts` says whether a letter of its words or its
   policy needs Nunito's latin-ext file, which its pages then preload. TypeScript names every table keyed by language that
   still lacks it: its name, Open Graph locale and badge in `src/i18n/index.ts`, the tune library's letters
   (`src/data/alphabet.ts`) and how its scales name a note (`noteStyle` in `src/data/scales.ts`: letters, the Germanic
   letters with H and B, or fixed do).
2. Write as the app speaks. Everything the app names (a tab, a button, a game, an animal, a line it shows) takes the app's
   own word from `../app/src/main/res/values-<code>/strings.xml`, and a line quoted from a screen is copied from there exactly,
   the octave's figure plain as the line writes it ("Spiel a1"; outside a quote the site raises it, a¹, as the app draws it
   on a note). The site speaks to grown-ups, so it takes the polite address (Sie, usted, Lei, vous) where the app tells the
   child du, tú, tu. A part of a guide card stays at most 340 characters (`test/guide.test.ts`), the guide's, the home
   page's and the tune library's search lines at most 155, the library's with its count filled in. `test/quotes.test.ts`
   asks that every quoted screen line is one of the app's strings.
3. Google's badge in it as `src/assets/badges/google-play-<code>.png`
   (`https://play.google.com/intl/en_us/badges/static/images/badges/<code>_badge_web_generic.png`). The sitemap takes its
   languages from `langCodes`.
4. Translate the policy to `../docs/release/privacy-policy.<code>.md`, every fact of the English kept, with one line after
   the opening paragraph saying the English text, linked as `/privacy/`, is the binding one. `test/privacy.test.ts` asks
   for that line and for the policy's facts in its words (`languages` there). Until the file exists the page shows the
   English one.
5. The guide's pictures, in its own language: `LANGS="<code>" tools/play-screenshots.sh guide` and
   `LANGS="<code>" tools/guide-shots/draw.sh` on the emulator (the guide run reads the words it taps from the app's strings,
   `guide_language_args`, which `tools/guide-shots/test-guide-args.sh` checks; `GuideShots.kt` needs its tests). The
   listing's captures in `play-listing/captures/<code>/` give the other five cards theirs. `test/guide.test.ts` asks for
   every picture in the language's own folder, so the English fallback in `src/i18n/media.ts` is never what ships.
6. `npm run og-cards` draws its three link-preview cards (every language in `langCodes`); `test/og.test.ts` checks them.
7. The tests ask for its words: the claims turned down in `test/claims.test.ts`, the features in `test/coverage.test.ts`
   and its store pictures' alts in `test/home.test.ts`. A visitor whose browser reads it is offered its pages by the
   language suggestion (`suggestedLanguage`, `src/i18n/suggest.ts`), in its `suggest` words.
8. Its Play listing can come before its pages (German, Spanish, Italian and French did, on 2026-12-18): its folder
   `../docs/release/play-listing/text/<code>/` (the two descriptions, What's new, and `pictures.json`, the words drawn in
   the store pictures: the captions, the feature graphic's headline and its seven note keys), its code in `LISTING_LANGS`
   (`scripts/listing-words.ts`), and its captures in its own language (`tools/play-screenshots.sh` and
   `tools/guide-shots/draw.sh` drive the app by its words: its words in `language_args`, its words in the patterns of
   `open_writing`, `close_writing`, `open_load` and `answer_note`, its tests in `tools/guide-shots/GuideShots.kt` and its
   code in both scripts' `LANGS`; a word left out stops its run); where its words are wider than a shot's
   magnifier, a lens of its own in that shot's `lenses` (`src/data/store.ts`). Then `npm run store-shots`. A store picture
   never falls back to English: a Croatian listing shows the Croatian app. The tests ask for its words in `words` of
   `test/listing.test.ts`, its features in `test/coverage.test.ts` and the claims turned down in its words in
   `test/claims.test.ts`. Which of Play's languages each folder fills: `../docs/release/play-console.md`, "Six listings".
   Its listing links its own guide, `/<code>/guide/`: it is uploaded only once the site speaks the language.
9. Once its pages are live, the app's two links to the site open them: `credits_website_link` (`/<code>/`) and
   `credits_library_url` (`/<code>/tunes/`) in `values-<code>/strings.xml`; `LoadWaysTest` and `CreditsTest` check each
   language's.

The pages need no change.

## What not to break

- `/release/privacy-policy.html` must keep working. The app's credits up to 1.0.x and the Play
  Console link to `rdeak.github.io/flute-assistant/release/privacy-policy.html`, which GitHub
  redirects to the custom domain (later versions show only `flute-assistant.bertlab.hr`). `src/pages/release/privacy-policy.astro` renders the whole
  English policy there (not a redirect), with its canonical on `/privacy/`. Remove it only after the
  Play Console points at `/privacy/` and the old app versions are gone.
- Only true facts in the structured data and FAQ. No rating, review or download count until
  there are real ones. The words describe the app as the screenshots show it: after
  `tools/play-screenshots.sh` (and its `tablet` and `guide` runs) renews them, run `npm run store-shots`, and read the
  home page's words in `src/i18n/*.ts` and the guide's cards (`src/i18n/guide/*.ts`) against the new shots.
- The Play links carry their tags. `playUrl()` adds `utm_source=website` and
  `utm_campaign=<lang>-<placement>` (header, hero, cta, qr, guide for the badge under the practice guide, tunes for the tune library's on phones, and llms for `/llms.txt`), both as
  parameters and inside `referrer`. The Play Console shows them under Grow users > Store performance
  (filter by UTM source and campaign). Google does not document which of the two forms its reports
  read, so both are sent.
- No tracking on the site itself. The privacy policy's "This website" section says so.

## Going live (once)

Every step was done on 2026-11-11. Pages now builds from GitHub Actions (`build_type: workflow`), the Site run
deployed, every check below passed, and the website is in the Play listing's contact details.

- Step 9, Google: the domain property `bertlab.hr` was already verified (its TXT record is at the apex; a TXT record
  cannot sit beside the subdomain's CNAME), so the sitemap went in there and both home pages were sent to Request
  indexing.
- Step 9, Bing: the user's account already had the site `bertlab.hr`, which takes subdomains, so the sitemap was
  submitted there (Sitemaps > Submit sitemap) and the four pages through URL Submission. Neither an import from Google
  nor a DNS record was needed.
- Step 10: the privacy URL was sent for review with 2.0.0 on 2026-11-11 (sending it restarted the review that had
  begun that afternoon).

The steps stay here as the record, and for a move to another host. Before the switch, GitHub Pages published the
repository's `docs/` folder from `main` (the old Jekyll build), and the privacy address lived there. Done in this
order, the address never goes dark:

1. DNS: at the DNS host of `bertlab.hr`, add a CNAME record, `flute-assistant` pointing to
   `rdeak.github.io`.
2. Verify the domain in the GitHub account (profile Settings > Pages > Add a domain:
   `bertlab.hr`, then the TXT record it shows), so no other GitHub account can claim the name.
3. Set the custom domain while Pages still uses the old source: Repository Settings > Pages > Custom domain:
   `flute-assistant.bertlab.hr`, Save, and wait for the DNS check. The old pages now answer on the
   new domain, and `rdeak.github.io/flute-assistant/...` redirects there.
4. Merge to `main` (this pushes the site and the workflow). Mind `release.yml`: every push to
   `main` also runs it, and while `fluteAssistant.versionName` has no tag yet that push uploads the
   app to the Play internal track, tags it and publishes a GitHub Release. To launch the site
   first, put only `site/`, `.github/workflows/site.yml`, `.gitignore` and the `docs/` and
   README changes on `main`. The Site run this push starts will likely fail at its deploy step,
   since Pages is still on the old source. That is expected: step 6 runs it again.
5. Switch the source: Settings > Pages > Build and deployment > Source: GitHub Actions.
6. Run the workflow: Actions > Site > Run workflow (on `main`), and wait for the deploy job. From
   now on only the site is served: the other pages GitHub used to build from `docs/` (the release
   notes as HTML) are gone, and the files stay readable in the repository.
7. Enforce HTTPS in Settings > Pages once the certificate is issued.
8. Check:
   ```sh
   curl -sI https://rdeak.github.io/flute-assistant/release/privacy-policy.html | grep -i location
   curl -s https://flute-assistant.bertlab.hr/release/privacy-policy.html | grep -c "Privacy Policy"
   curl -s https://flute-assistant.bertlab.hr/hr/ | grep -o '<title>[^<]*'
   ```
9. Search engines: add the domain to Google Search Console (a DNS TXT record) and submit
   `https://flute-assistant.bertlab.hr/sitemap-index.xml`; do the same in Bing Webmaster Tools,
   which also feeds Copilot and ChatGPT search.
10. Later, with a release, set the Play Console's privacy policy URL to
    `https://flute-assistant.bertlab.hr/privacy/`, and add the website to the Play listing's
    contact details. Since 2026-11-11 the app's credits show `flute-assistant.bertlab.hr`, so the
    site must be live before a release with them ships.
