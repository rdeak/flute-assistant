# Flute Assistant website

The app's website, **https://flute-assistant.bertlab.hr**: a landing page, the practice guide, the tune library and the
privacy policy, in English (`/`, `/guide/`, `/tunes/`, `/privacy/`) and Croatian (`/hr/`, `/hr/guide/`, `/hr/tunes/`, `/hr/privacy/`). Its one job is to get a family who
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
```

Node 22.18 or newer, which runs the `.ts` tests as they are (the workflow uses 24). The dev server shows the old privacy address as
`/release/privacy-policy/`; the build writes it as `release/privacy-policy.html`, as Pages serves it.

## Where things are

| What | Where |
|---|---|
| Every word on the site, per language | `src/i18n/en.ts`, `src/i18n/hr.ts` (shape: `src/i18n/types.ts`) |
| The languages, page paths, Play links | `src/i18n/index.ts` |
| The address (canonical, sitemap, robots, llms.txt) | `site` in `astro.config.mjs`, nowhere else |
| The privacy policy | `../docs/release/privacy-policy.md` (English, the text the Play Console links to) and `privacy-policy.<lang>.md` |
| Screenshots, icon, feature graphic | `../docs/release/play-listing/`, read as they are: a release that renews the store screenshots renews the site |
| Google Play badges | `src/assets/badges/` (Google's official artwork, unchanged) |
| The font's licence, published beside it | `public/Nunito-OFL.txt` (a copy of `../docs/licenses/Nunito-OFL.txt`) |
| Pages | `src/pages/[...lang]/index.astro`, `src/pages/[...lang]/guide/index.astro`, `src/pages/[...lang]/tunes/index.astro`, `src/pages/[...lang]/privacy/index.astro` |
| The practice guide's words, structure and own pictures | `src/i18n/guide/<lang>.ts`, `src/data/guide.ts`, `src/assets/guide/<lang>/` (see "The practice guide") |
| The tunes and their entries | `public/musicxml/*.musicxml`, `src/data/tunes.ts` (see "The tune library") |
| Every page's header (logo, the links to the guide and the tune library, Play button, language menu) | `src/components/Header.astro`: the links sit in the sticky row from 900 px and in a row of their own after it, which scrolls away, below that; the sticky row stays 70 px on every page, which the tune library's letters (`--abc-top`) and the guide's jump targets count on |
| The look | `src/styles/global.css` (the app's colours from `ui/theme/Color.kt`, day and night) |
| Link previews (what a shared address shows) | `src/assets/og/<lang>/<page>.jpg`, drawn by `scripts/og-cards.ts` from `src/data/og.ts` (see "Search results and link previews") |

## Search results and link previews

What a search result shows is a page's `<title>` and description: `meta` in `src/i18n/<lang>.ts`, the guide's in
`src/i18n/guide/<lang>.ts`, the tune library's `tunes.metaTitle` and `tunes.description`. They say what a family
types, not what the page is called: the tune library is "Tune library" on the page, as the app's credits name it, and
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
chapter per tab, a card per view, fourteen cards. A card is its picture and four parts, always in this order: what
your child does, why it works this way, how to use it, what it practises (one to three of nine skills). The
structure is language-free (`src/data/guide.ts`: the chapters, each card's skills and picture, the routine at the top
of the page); the words are per language (`src/i18n/guide/<lang>.ts`, written to adults; Croatian uses the app's own
words for everything the app names). `test/guide.test.ts` holds that every card has its words in both languages and
its picture in both, and the grown-ups' corner too.

After the chapters comes **the grown-ups' corner** (`#grown-ups`, since 2026-11-30, the user's ask after not finding how
to open the credits or load a MusicXML file): the credits, behind a long press on the robot, with the app's two ways to
the web, 🌍 Tune library and 📂 Open a tune file. It is a section of its own, with a pill after the chapters' pills,
and not a fifteenth card: a grown-up uses it and it practises nothing, so its one card has its own three parts (what's
in it, why it's hidden, how to use it) and no skills (`corner` in `src/i18n/guide/<lang>.ts`, `cornerShot` in
`src/data/guide.ts`). Its facts come from `app/.../ui/CLAUDE.md` (the credits) and `data/musicxml/CLAUDE.md` ("Which
senders work": a file manager may not offer the app, the credits' 📂 is the way in).

- **A view that changes takes its card and its picture with it.** The guide describes the app as its pictures show
  it, the same rule as the landing page's five features. After a change to a tab, read its chapter beside the app.
- **Reasons come from the app's own design record** (its `CLAUDE.md` and `DESIGN.md` files: what a teacher asked for,
  what the tests with a child showed, what was left out on purpose). Nobody is named, and a skill is what a view
  practises, never a result promised. A reason is told as what it gives the child, not as the app's history ("two
  earlier versions were tried", "was considered and turned down", "at first the tuner said": rewritten on 2026-11-30).
- The landing page's five features each link to their chapter (`features.more`), and so do the teachers' band, the
  header and the footer. Each chapter ends with a link back to the chapter pills at the top (`#chapters`).
- Spacing: every block has the sections' own space above and below; the intro starts as high as the other pages'
  first block, and the closing card gets its space back when it follows a chapter's band. The intro and the cards
  share one column (`.guide-col`), so they start at one left edge.

### The guide's pictures

Five cards show the Play listing's screenshots (`cardShot` in `src/data/guide.ts` says which). The other nine, and the
grown-ups' corner, have their own, in `src/assets/guide/<lang>/`, sized and padded as the phone shots are:

- `tools/play-screenshots.sh guide` takes the six a tap or a long press reaches (the credits, Play, the speed panel,
  the shelf with a library tune waiting, Hear, the note picker), with the emulator up and a debug APK built;
  `tools/play-screenshots.sh guide credits` takes the credits alone.
- `tools/guide-shots/draw.sh` draws the four that need a flute's sound, which the emulator has none of (Listen to
  me's signs, the tuner hearing a note, the guide to tuning, Hold's balloon): `GuideShots.kt` beside it hosts the
  app's own frame and tab in a state a child's playing gives, and the script takes the phone's screenshot. It copies
  the class into the app's androidTest for its run and removes it again. They are the app's own drawing of a real
  state, never a mock-up: change a state there only to one the app can be in.

## The tune library

`/tunes/` lists every `.musicxml` file in `public/musicxml/`, A to Z under its letter (Croatian
letters in Croatian order on `/hr/tunes/`), with a level (♪ to ♪♪♪) and a length worked out from the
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
D.C. al Fine written out and a tied note once (since 2026-11-27; as written before, which listed London's Burning,
28 notes all repeated, as short): up to 30 short, up to 55 medium, more long. `tune-facts.ts` walks the repeats as
the app's `Repeats.order` does; a change to one is a change to the other.

## Adding a language

1. Copy `src/i18n/en.ts` to `src/i18n/<code>.ts` and translate it. TypeScript names anything missing.
2. Add the language to `languages` in `src/i18n/index.ts`, with Google's badge for it in
   `src/assets/badges/google-play-<code>.png`
   (`https://play.google.com/intl/en_us/badges/static/images/badges/<code>_badge_web_generic.png`).
3. Add it to the sitemap's `locales` in `astro.config.mjs`.
4. Translate the policy to `../docs/release/privacy-policy.<code>.md` (until then the page shows the
   English one). If the Play listing has screenshots in that language, they are picked up from
   `play-listing/screenshots/<code>/`; otherwise the English ones show.
5. Add it to `strings` in `scripts/og-cards.ts` and `test/og.test.ts` (node cannot import `index.ts`) and run
   `npm run og-cards`. Until then its pages share the Play feature graphic.

The pages need no change.

## What not to break

- **`/release/privacy-policy.html` must keep working.** The app's credits up to 1.0.x and the Play
  Console link to `rdeak.github.io/flute-assistant/release/privacy-policy.html`, which GitHub
  redirects to the custom domain (later versions show only `flute-assistant.bertlab.hr`). `src/pages/release/privacy-policy.astro` renders the whole
  English policy there (not a redirect), with its canonical on `/privacy/`. Remove it only after the
  Play Console points at `/privacy/` and the old app versions are gone.
- **Only true facts in the structured data and FAQ.** No rating, review or download count until
  there are real ones. The words describe the app as the screenshots show it: after
  `tools/play-screenshots.sh` (and its `tablet` and `guide` runs) renews them, read the five features in
  `src/i18n/*.ts` and the guide's cards (`src/i18n/guide/*.ts`) against the new shots.
- **The Play links carry their tags.** `playUrl()` adds `utm_source=website` and
  `utm_campaign=<lang>-<placement>` (header, hero, cta, qr, guide for the badge under the practice guide, and llms for `/llms.txt`), both as
  parameters and inside `referrer`. The Play Console shows them under Grow users > Store performance
  (filter by UTM source and campaign). Google does not document which of the two forms its reports
  read, so both are sent.
- **No tracking on the site itself.** The privacy policy's "This website" section says so.

## Going live (once)

Done on 2026-11-11, every step: Pages now builds from GitHub Actions (`build_type: workflow`), the Site
run deployed, and every check below passed; the website is in the Play listing's contact details.
Step 9, Google: the domain property `bertlab.hr` was already verified (its TXT record is at the
apex; a TXT record cannot sit beside the subdomain's CNAME), so the sitemap went in there and both
home pages were sent to Request indexing. Bing: the user's account already had the site `bertlab.hr`,
which takes subdomains, so the sitemap was submitted there (Sitemaps > Submit sitemap) and the four pages
through URL Submission; no import from Google and no DNS record was needed. Step 10: the privacy URL was sent
for review with 2.0.0 on 2026-11-11 (sending it restarted the review that had begun that afternoon). The list stays as the record, and for
a move to another host. Before the switch, GitHub Pages published the repository's `docs/` folder
from `main` (the old Jekyll build), and the privacy address lived there. In this order, the address
never goes dark:

1. **DNS.** At the DNS host of `bertlab.hr`, add a CNAME record: `flute-assistant` pointing to
   `rdeak.github.io`.
2. **Verify the domain** in the GitHub account (profile Settings > Pages > Add a domain:
   `bertlab.hr`, then the TXT record it shows), so no other GitHub account can claim the name.
3. **Custom domain, still on the old source.** Repository Settings > Pages > Custom domain:
   `flute-assistant.bertlab.hr`, Save, and wait for the DNS check. The old pages now answer on the
   new domain, and `rdeak.github.io/flute-assistant/...` redirects there.
4. **Merge to `main`** (this pushes the site and the workflow). Mind `release.yml`: every push to
   `main` also runs it, and while `fluteAssistant.versionName` has no tag yet that push uploads the
   app to the Play internal track, tags it and publishes a GitHub Release. To launch the site
   first, put only `site/`, `.github/workflows/site.yml`, `.gitignore` and the `docs/` and
   README changes on `main`. The Site run this push starts will likely fail at its deploy step,
   since Pages is still on the old source: expected, step 6 runs it again.
5. **Switch the source.** Settings > Pages > Build and deployment > Source: **GitHub Actions**.
6. **Run the workflow.** Actions > Site > Run workflow (on `main`). Wait for the deploy job. From
   now on only the site is served: the other pages GitHub used to build from `docs/` (the release
   notes as HTML) are gone, and the files stay readable in the repository.
7. **Enforce HTTPS** in Settings > Pages once the certificate is issued.
8. **Check:**
   ```sh
   curl -sI https://rdeak.github.io/flute-assistant/release/privacy-policy.html | grep -i location
   curl -s https://flute-assistant.bertlab.hr/release/privacy-policy.html | grep -c "Privacy Policy"
   curl -s https://flute-assistant.bertlab.hr/hr/ | grep -o '<title>[^<]*'
   ```
9. **Search engines.** Add the domain to Google Search Console (a DNS TXT record) and submit
   `https://flute-assistant.bertlab.hr/sitemap-index.xml`; do the same in Bing Webmaster Tools,
   which also feeds Copilot and ChatGPT search.
10. **Later, with a release:** set the Play Console's privacy policy URL to
    `https://flute-assistant.bertlab.hr/privacy/`, and add the website to the Play listing's
    contact details. Since 2026-11-11 the app's credits show `flute-assistant.bertlab.hr`, so the
    site must be live before a release with them ships.
