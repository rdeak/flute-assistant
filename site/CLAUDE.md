# Website

`site/` is the app's website, flute-assistant.bertlab.hr (Astro, English and Croatian, a landing page,
the tune library and the privacy policy), built and published to GitHub Pages by `.github/workflows/site.yml`. It
reads the privacy policy (`docs/release/privacy-policy*.md`) and the Play screenshots
(`docs/release/play-listing/`) where they are. `site/README.md` holds the commands, how to add a
language, what must not break (the old `/release/privacy-policy.html` address that older app
versions and the Play Console link to) and how it went live. Check a change with `cd site && npm test && npm run build`;
while any tune lacks its source line that build refuses by design, so check an unrelated change with
`TUNES_DRAFT=1 npm run build` (never in the workflow, where it would publish unsourced tunes).

The tune library (`/tunes/`) lists `public/musicxml/`; a tune is published only with a `source` line in
`src/data/tunes.ts` saying why it may be (the build refuses otherwise). Never write a source you cannot
vouch for: only melodies free to publish, never a method book's own piece or a song still in copyright (the user,
2026-11-26: the public-domain melodies of The Fife Book's files stay in the book's setting; 40 of its 74 files were
dropped: its own pieces, the songs in copyright, those whose origin could not be vouched for, and three the app cannot
open yet). A sourced
tune must also open in the app: the workflow's `tunes` job runs `LibraryTunesTest`
(`app/src/test/.../data/musicxml/`, which reads `src/data/tunes.ts`) beside the build, and nothing is deployed unless
both pass; the app's own release workflow runs it too, with the app's unit tests, so a change to the app's reader is
checked against the library there. Keep `tunes.ts`'s entries as plain object literals: the test reads them.
