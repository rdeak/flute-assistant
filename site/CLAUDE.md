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
vouch for: only melodies free to publish, set by us, never a method book's piece or arrangement.
