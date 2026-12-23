# Website

`site/` is the app's website, flute-assistant.bertlab.hr (Astro, in the app's six languages since 2026-12-18: English,
Croatian, Spanish, Italian, German and French; a landing page, the practice guide, the tune library and the privacy policy), built and published to GitHub Pages by `.github/workflows/site.yml`. It
reads the privacy policy (`docs/release/privacy-policy*.md`) and the Play listing's pictures
(`docs/release/play-listing/`) where they are. `site/README.md` holds the commands, how to add a
language, what must not break (the old `/release/privacy-policy.html` address that older app
versions and the Play Console link to) and how it went live. Check a change with `cd site && npm test && npm run build`;
while any tune lacks its source line that build refuses by design, so check an unrelated change with
`TUNES_DRAFT=1 npm run build` (never in the workflow, where it would publish unsourced tunes).

The home page and the Play listing's pictures follow the user's picks from drawings of 2026-12-02 ("A + B" for the
store pictures, feature graphic 1, home "layout 1"; spec `docs/superpowers/specs/2026-12-02-store-and-site-refresh-design.md`,
`site/README.md`, "The home page"). There are eight store pictures, Listen to me first and the Load drawer (more tunes)
last, each a two-line caption, the app's screen and a round magnifier on its own note colour, drawn by
`npm run store-shots` from the app's captures and shown on the home page as they are on Play. Listen to me leads the page (hero and three steps); every other screen is a card with
its picture, one line and the skills it practises. Keep it as simple as it is: low cognitive load is mandatory (the
user, 2026-12-02). No "free", "best", "new", call to action or emoji in a picture (Play's rules, `test/store.test.ts`);
the tablet shots stay plain. Accessibility is described, never certified: colour is never the only clue; TalkBack only
as `docs/superpowers/specs/2026-12-02-talkback-walkthrough.md` backs it, with what still needs sight. Text on a note
colour is ink, never white. The listing's text, in the same voice, is `docs/release/play-listing/text/<lang>/`, six
languages since 2026-12-18, as the site's (`test/listing.test.ts`: Play's limits, Listen to me and what works
without a flute in the opening); its `pictures.json` holds the words drawn in the store pictures and the feature graphic.

The tune library (`/tunes/`) lists `public/musicxml/`; a tune is published only with a `source` line in
`src/data/tunes.ts` saying why it may be (the build refuses otherwise). Never write a source you cannot
vouch for: only melodies free to publish, never a method book's own piece or a song still in copyright. The user's
ruling of 2026-11-26: the public-domain melodies among The Fife Book's files stay, in the book's setting, and 40 of its
74 files were dropped (its own pieces, the songs in copyright, those whose origin could not be vouched for, and three
the app cannot open yet). A sourced tune must also open in the app: the workflow's `tunes` job runs `LibraryTunesTest`
(`app/src/test/.../data/musicxml/`, which reads `src/data/tunes.ts`) beside the build, and nothing is deployed unless
both pass; the app's own release workflow runs it too, with the app's unit tests, so a change to the app's reader is
checked against the library there. Keep `tunes.ts`'s entries as plain object literals: the test reads them.
The scales and arpeggios after the tunes (since 2026-12-02; `site/README.md`, "Scales and arpeggios") are written by
the app's own tool into `public/scales/` and `src/data/scales.json`: never edit those files by hand, regenerate them.
No exam board is named on the site (the user's "do not violate licence rules"), and the scales stay out of the tunes'
filters and count.

The practice guide (`/guide/`, since 2026-11-30; the user: "write copy to tell how the app helps child to practice the
flute what is reasoning behind each feature and view, how to leverege it, what each section improve what flute relevant
skill") is a chapter per tab and a card per view, each card its picture and four parts in one order: what your child
does, why it works this way, how to use it, what it practises; a part at most 300 characters (the other five 340). Its structure is `src/data/guide.ts`, its words
`src/i18n/guide/<lang>.ts`. What must hold: a view of the app that changes takes its card and its picture with it;
every reason comes from the app's own `CLAUDE.md` and `DESIGN.md` files, with nobody named and no result promised,
told as what it gives the child and never as the app's history;
every language uses the app's own words (`values-<lang>/strings.xml`) for what the app names, a quoted screen line
copied exactly. The site speaks to grown-ups in the polite address (Croatian vi, German Sie, Spanish usted, Italian Lei, French vous), where the app
tells the child ti, du, tú, tu. Every policy but the English is a translation with one line naming the English text,
`/privacy/`, as binding. After the chapters, the
grown-ups' corner (since 2026-11-30): the credits behind the long press on the robot, a section of its own with one
card of three parts and no skills, since a grown-up uses it and it practises nothing, and under it (since 2026-12-23)
the box asking how it goes, a mail link that stays out of the app; keep the corner out of `cardIds`
(`site/README.md`, "The practice guide"). Its pictures and how to renew them: `site/README.md`, "The guide's
pictures".

Search lines and link previews (since 2026-11-30, the user's okay of an SEO review's items 1 to 3; `site/README.md`,
"Search results and link previews"): a `<title>` and description say what a family searches for, while the page keeps
its own name (the tune library's H1 stays "Tune library", the app's word); the tune library's count comes from the
list, never typed. Each page shares its own 1200 × 630 card in its language, drawn by `npm run og-cards` from
the site's own strings and the guide's pictures; redraw after changing a headline, the chips or those pictures. Keep
the framing a child practising at home: never a classroom tool (Teacher Approved's rules), and no rating or count of
downloads until real ones exist.

The header (since 2026-11-30, the user's pick A of three drawn options): the links to the guide and the tune library sit
in the sticky row from 960 px (900 until 2026-12-18, when French's links did not fit beside the app name) and, narrower,
in a row of their own after it that scrolls away, which wraps to a second line where French's two are wider than a phone.
The Play button keeps one line and goes below 501 px, where the longest language has no room for it beside the whole
app name (since 2026-12-18; it wrapped and cut the name between 401 and 500 px before); there, and only there, the tune
library shows the Play badge under its lead (the user's yes, the same day), as the button was its one link to the app.
Keep the sticky row 70 px on every page: the tune library's sticky letters (`--abc-top`) and the guide's jump targets are placed under it.
Turned down there: a ☰ menu (links hidden behind a tap) and short names in one row (the app name gave way on phones).
