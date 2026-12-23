# The books on the phone

`FileBookStore` keeps the six books as `files/books/book_0.musicxml` to `book_5.musicxml`, and `LegacyBooks`
reads, once, what the builds before kept in the settings (spec `2026-11-26-musicxml-score-model-design.md`, "Storage
and the one-time conversion"; the books on screen, the tune's tab and the slot drawer, are `../../ui/flute/SONGBOOK.md`).

What must not be broken:

- **The conversion never writes over a file**: a book that already has one keeps it. Each book's old key (`book_0` to
  `book_5`; `tune` with book 0 when no shelf was stored) goes once its file is there, book by book (since the final
  review of 2026-11-26), so a conversion cut short runs again for the rest and a book wiped after its conversion stays
  wiped. A book whose write failed keeps its key and shows its converted tune all the same, so what the child writes
  into it starts from that tune: a tune never stored the new way is never lost. Its key goes with the first save of that
  book the disk takes, a file written or, for a wipe, the file gone (`settled`, the review of 2026-11-27): a wipe used to
  leave the key, and the next start converted the wiped tune back. The oldest builds' single `tune` is book 0's until
  the disk takes book 0, whatever book was opened since (the review of 2026-11-28): while that key is stored with no
  book's string beside it the phone is one from before the shelf, though an open book is stored (leaving book 0 stores
  one, and the tune then went unconverted at the next start), and the open book the child chose stays.
- A write lands whole or not at all (`AtomicFile`), and counts only when the file on disk is the bytes written, read
  back and compared (since the review of 2026-11-28; their count alone passed an old file whose note had only changed
  its letter, as `AtomicFile` only logs a rename that failed); a failure
  is logged (`flute.book_save_failed`) and the old file stays. An empty book has no file. A save of the tune the store
  last wrote to that book writes nothing (a quick tap saves at the press and at the release); a wipe, a failed write
  and a file found unreadable make it forget, so the next save is written.
- A file that cannot be read is an empty book (`flute.book_unreadable`), left in place until that book is written to:
  an empty save (a new beat, the book left) is no write. The other five are not affected. Whatever the reader trips on
  is a `MusicXmlException` (`../musicxml/CLAUDE.md`), so no book's content can stop the books loading.
- All disk work runs on one thread in the order asked, so a load follows every save asked before it; a save outlives
  the screen (`@ApplicationScope`).
- `LegacyBooks` is a frozen copy of the old decoders (8dcec48): change it only to read old strings better, never to
  follow the app. Off-flute notes in an old string are dropped there, and only there.
- A book's file keeps the tune's key signature (`<key><fifths>`) and pickup (the first measure `implicit="yes"`) since
  stage 2: a tune placed from a file is saved like any other, over what the book held (nothing asks, the
  user's call), and reads back the same (`FileBookStoreTest`).
- **A book's file carries the tune's piano** (since 2026-12-08) as a second part, `P2` (`../musicxml/CLAUDE.md`), only
  when there is one, and reads it back the same (`PianoBookTest`, `FileBookStoreTest`); a book with no piano is the bytes
  of before. A piano that cannot be read costs the book only its piano, never the flute's tune. A book that holds only a
  piano is not empty (`Score.isEmpty`), so its file stays.
- `saveNow` (since 2026-12-22) is `save` waited for: it says whether the disk holds the book, which the first tune's
  question needs before it is settled (`../../ui/flute/SONGBOOK.md`, "The first tune"). It outlives the screen too.
- Never commit a phone's books or settings: they are a child's tunes (root `CLAUDE.md`, "Git rules").
