# The MusicXML 4.0 schema, for tests only

`musicxml.xsd`, `xlink.xsd` and `xml.xsd` are copied unchanged from the MusicXML 4.0 release: the `schema/` folder of
<https://github.com/w3c/musicxml> at tag `v4.0`, fetched on 2026-11-26. `MusicXmlTest` checks every file the app writes
against them, resolving `musicxml.xsd`'s two imports from this folder so nothing is fetched. They are test resources:
they are never built into the app.

- `musicxml.xsd` and `xlink.xsd`: MusicXML 4.0, Copyright © 2004-2021 the Contributors to the MusicXML Specification,
  published by the W3C Music Notation Community Group under the W3C Community Final Specification Agreement (FSA),
  <https://www.w3.org/community/about/agreements/final/>. Its section 2.1 grants a copyright licence to reproduce,
  distribute and prepare derivative works of the specification; section 2.2 asks that a copy name the specification and
  its version: this is MusicXML 4.0.
- `xml.xsd`: the W3C's schema for the XML namespace (<http://www.w3.org/XML/1998/namespace>), which the MusicXML 4.0
  release ships beside its own and `musicxml.xsd` imports. The file carries no licence line of its own.

These files are not under the app's licence (GPL-3.0-or-later, `LICENSE` and `NOTICE` at the root). Kept here by the
repository owner's decision of 2026-11-26.
