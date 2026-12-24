# Play Console answers for Flute Assistant

Facts the answers rest on: the app is made for primary-school children learning the flute and
runs entirely on the device. It has five tabs: a digital flute, a metronome, a tuner, four note
games and a fingering chart. The microphone is used only while the Tuner tab is open, while the
flute tab listens after its "Listen to me" button is pressed, and while the balloon of Hold or the
staff of Scales, the third and fourth note games, is on screen; audio is analysed in memory for
pitch and never stored, logged or transmitted. The metronome and the note games Find and Hear only play sound, and the fingering
chart neither plays nor listens.
There is no account, no network access, no analytics, no ads, no SDK that collects data.
Settings and the child's tunes are stored locally on the device.

## Store listing

| Field | Value |
|---|---|
| App name | Flute Assistant |
| Short description | `play-listing/text/<lang>/short-description.txt` |
| Full description | `play-listing/text/<lang>/full-description.txt` |
| App icon | `play-listing/icon-512.png` (512x512) |
| Feature graphic | `play-listing/feature-graphic/<lang>.jpg`, 1024x500, one per language: the icon, a headline ("Flute practice that listens" in English) and the seven note keys in the language's own note names, on Listen to me's blue (since 2026-12-02; drawn by `cd site && npm run store-shots`, the headline and the keys are `graphic` and `keys` in `text/<lang>/pictures.json`) |
| Screenshots | `play-listing/screenshots/<lang>/`: eight store pictures, 1080x1920 JPEG (9:16, Play's most), Listen to me first and the Load drawer (more tunes) last, each a caption, the app's screen and a magnifier, on its own note colour (since 2026-12-02; drawn by `cd site && npm run store-shots` from the emulator's captures in `captures/<lang>/` and the guide's drawn pictures; the captions are `captions` in `text/<lang>/pictures.json`). No "free", "best", "new" or call to action in a picture (Play's preview-asset rules) |
| Tablet screenshots | `play-listing/screenshots-tablet/7-inch/<lang>/` (1296x2304) for the 7-inch tablet slot and `10-inch/<lang>/` (2880x1620) for the 10-inch slot: one per tab, made by `tools/play-screenshots.sh tablet`; the 7-inch slot is led by Listen to me and Hold (`0a-`, `0b-`, from `tools/guide-shots/draw.sh tablet`). Plain, with no added words (Play's large-screen rule). Uploaded by hand |
| Video | `https://www.youtube.com/watch?v=UMKDWfYakpU`, "Play your flute and the app listens" on the Flute Assistant channel (since 2026-12-24). Set on the English listing; the other languages show the same one unless they get their own. One video only: Play takes no playlist or channel address, and the video must stay public or unlisted, with ads off |
| Category | App, **Education** (Store settings; this table said Music & Audio until 2026-11-11, the console never did). Tags: Education, Music & audio, Music instrument, Primary education ("Audio recorder" removed on 2026-11-11: a release build records nothing) |
| Languages | Six listings in nine Play languages, English the default ("Six listings", below); the app follows the system language and Android 13+ per-app language settings. |
| Contact email | Required; shown publicly |
| Website | `https://flute-assistant.bertlab.hr` (Store settings > Store listing contact details; set 2026-11-11, published at once, no review) |
| Privacy policy URL | Required. `https://flute-assistant.bertlab.hr/privacy/`: sent for review with 2.0.0 on 2026-11-11 (a change sent while a review runs restarts that review). The old `https://rdeak.github.io/flute-assistant/release/privacy-policy.html` redirects to the same policy on the new domain and must keep working for older app versions |

The listing's words live in `play-listing/text/<lang>/` (`en`, `hr`, `de`, `es`, `it`, `fr`), one file per Play field:
`short-description.txt` (80 characters at most), `full-description.txt` (4000) and
`whats-new-<version>.txt`, the release notes (500), and beside them `pictures.json`, the words drawn in the store
pictures and the feature graphic, which `npm run store-shots` reads (no Play field). Paste them from there; the files are the record of
what the store shows; `site/test/listing.test.ts` checks Play's limits. Since 2.0.0 (2026-11-11) the copy is written for parents and children choosing
an app: playful, short sentences, one emoji per section, the app's own words ("Listen to me", "Hear",
the animals and the numbered books). Keep it true to the build (every feature named must be in it), keep the
Android robot attribution near the end, close with the line inviting parents to write or leave a review (the user,
2026-12-23; it offers nothing in return), and avoid emoji newer than 2021
(🪈 shows as an empty box on older phones, and the app itself draws a concert flute instead since 2026-12-24).

### Six listings

Since 2.2.0 (prepared 2026-12-18; spec `docs/superpowers/specs/2026-12-18-play-listing-four-languages-design.md`) the
listing speaks the app's six languages. Play treats a regional variant as a language of its own and shows a variant with
no translation the English listing with an offer of a machine translation, so the Spanish goes in three times (Spain,
Latin America and the United States) and the French twice (France and Canada), each written to read right in all of
them (Play Console help, answer 9844778, its list of the languages a listing takes, read 2026-12-18):

| Play language | Its files (`text/`, `screenshots/`, `feature-graphic/`, `screenshots-tablet/7-inch/` and `10-inch/`) |
|---|---|
| English (United States) `en-US`, the default | `en` |
| Croatian `hr` | `hr` |
| German `de-DE` | `de` |
| Spanish (Spain) `es-ES`, Spanish (Latin America) `es-419` and Spanish (United States) `es-US` | `es`, all three |
| Italian `it-IT` | `it` |
| French (France) `fr-FR` and French (Canada) `fr-CA` | `fr`, both |

Each listing takes, from its folders: `short-description.txt` and `full-description.txt` into the two descriptions, the
feature graphic, the eight phone pictures in their numbered order, the 7-inch tablet shots (`0a-` and `0b-` first) and
the 10-inch ones. The app icon is the default listing's, and the others inherit it.

When: with the release that carries the four new languages, when it is promoted to production, and not before the
website speaks them too: every description links the guide in its own language (`/de/guide/`, `/es/guide/`,
`/it/guide/`, `/fr/guide/`). The website speaks them since 2026-12-18 on the branch; they are live once it reaches `main`,
which `site.yml` deploys from: check that `/de/guide/` opens before the upload.

AI labels: none. In the listing's Review step the choice stays "Don't label assets", which marks no picture as
generated with AI (the user's choice since 2.1.0, 2026-12-02).

The release notes box takes every language in one text: each tag on a line of its own, its notes on the lines after
it, closed by its end tag. The Spanish notes go in three times and the French twice, as the listings do:

```text
<en-US>
(text/en/whats-new-<version>.txt)
</en-US>
<hr>
(text/hr/…)
</hr>
<de-DE>
(text/de/…)
</de-DE>
<es-ES>
(text/es/…)
</es-ES>
<es-419>
(text/es/… again)
</es-419>
<es-US>
(text/es/… again)
</es-US>
<it-IT>
(text/it/…)
</it-IT>
<fr-FR>
(text/fr/…)
</fr-FR>
<fr-CA>
(text/fr/… again)
</fr-CA>
```

## App content

### Privacy policy
Required. Link to the hosted copy of `privacy-policy.md`: the website's `/privacy/` page.

### Ads
Does the app contain ads? **No.**

### App access
No login or restricted parts. **All functionality is available without special access.**

### Content rating (IARC questionnaire)
Category: **Utility, Productivity, Communication, or Other**. Answer No to every content
question (violence, sexuality, language, controlled substances, gambling, user interaction,
location sharing, purchases). Expected rating: Everyone / PEGI 3. The answers stand since stage 2 (2026-11-26):
the credits' address link and the flute tab's "Tunes on the website" open the app's own website, a tune opened from a file
is only notes the flute plays, and nothing passes from one user to another, so there is still no user interaction to declare.

### Target audience and content
Target age groups: **6-8 and 9-12** (add 13-15 and 16-17 if you also want to reach older
students; adding 18+ makes it a "mixed audience" app). The app is designed for children, so
the Families policy applies. It already has no ads, no data collection and no social features. The policy also checks
the ways out of the app, and there are two, both to the app's own website: the website's address as a link in the
credits, behind the long press on the logo (since 2026-11-28), and "Tunes on the website" in the flute tab's Load
drawer, to its tunes page (since 2.2.0). The second is on a child's screen, two taps in: the folder on the tune's tab,
then the tile. The drawer's "A file on the phone" opens Android's own file picker and stays on the device. Complete the Families self-certification in the Target audience section and keep the privacy
policy linked.

The Kids tab on Google Play shows only Teacher Approved apps. There is no form and no category
for it: teachers and children's media specialists rate apps that follow the Families policy and
target children (design, appeal, enrichment, age-appropriateness, ads and purchases), and Google
picks which apps they rate and when. The status is under Policy and programs > Programs > Teacher
Approved (`.../app/<id>/teacher-approved`): on 2026-11-11 it read "Awaiting review", with 6-8 and
9-12 declared. A listing that shows the app well (playful text, current screenshots) is what helps
with "appeal"; the category does not decide it. Store listing graphics with young characters on an
app not declared for under-13s are a rejection reason, so keep the audience and the art matched.

Since 2.2.0 "Tunes on the website" in the Load drawer leads out of the app from a child's screen. It was the user's
decision of 2026-12-11 ("review is less important than this feature"), made while the Teacher Approved review was open,
and it reverses the stage 2 rule that no child's screen leads out of the app. It opens only the app's own website, in
the phone's browser; the app has no internet permission.

### News app
**No.**

### Data safety

- Does your app collect or share any of the required user data types? **No.**
  Play defines collection as transmitting data off the device. Microphone audio is processed
  on the device in memory and discarded; nothing is stored or sent, so no data type is
  collected or shared. Settings, the chosen practice notes and the child's tunes stay in the
  app's private storage on the device.
- Encryption in transit and deletion requests are not asked when nothing is collected.
  Uninstalling removes everything.

Resulting public label: "No data collected" and "No data shared with third parties".

These answers stand since stage 2 (2026-11-26): a MusicXML file opened with the app is read on the device and only its
tune is kept in a book, nothing is sent, and the app still has no internet permission; the credits' link and
the Load drawer's website tile hand the website's address to the browser. The reasons, with Google's own words on Teacher Approved: the stage 2 spec
(`docs/superpowers/specs/2026-11-26-musicxml-tunes-in-design.md`, "Teacher Approved and the policies"). If a review
objects to the website tile, it is one tile of the Load drawer to take out (`LoadDrawer.kt`, `LoadWays.kt`); the file
tile stays.

### Government apps
**No.**

### Financial features
**None** (no financial features).

### Health
**No health features.**

### Advertising ID
Does your app use advertising ID? **No.** The manifest does not declare
`com.google.android.gms.permission.AD_ID` and no ads SDK is included.

### Foreground service permissions (declaration for Android 14+)

The app declares `FOREGROUND_SERVICE_MEDIA_PLAYBACK`.

- Foreground service type: **Media playback**.
- Description to enter: "The metronome keeps clicking while the screen is off or another app
  (for example sheet music) is in front. A notification shows the current tempo and offers a
  Stop action. The service runs only while the metronome is playing and stops itself when
  playback ends."
- A link to a short video demonstrating the feature is required: record starting the
  metronome, pressing Home, showing the notification, and stopping from it.

### Photo and video permissions
Not requested. **No.**

## Permissions declared in the manifest

| Permission | Why |
|---|---|
| `RECORD_AUDIO` | Chromatic tuner, the flute's "Listen to me" and the note games Hold and Scales (runtime permission, requested when the Tuner tab opens, when "Listen to me" is first pressed, or from the microphone card when Hold or Scales is chosen) |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Metronome keeps playing in the background |
| `POST_NOTIFICATIONS` | Playback notification with Stop (runtime permission on Android 13+) |

None of these needs a separate sensitive-permission declaration form, apart from the
foreground service type above. In the Notes tab, Find and Hear need no permission (they only play
tones through the speaker), and Hold and Scales need `RECORD_AUDIO`. The Flute tab plays tones too and needs
`RECORD_AUDIO` only for "Listen to me".

## Testing requirement for newer personal developer accounts

Personal accounts created after November 2023 must run a closed test with at least 12 testers
for 14 days before applying for production access. Plan the closed track first.
