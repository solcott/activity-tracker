# Lexicon Community lexicons

`calendar/event.json`, `calendar/rsvp.json`, `calendar/collection.json` and `location/` are copied verbatim from
[lexicon.community/lexicons](https://tangled.org/lexicon.community/lexicons) on Tangled, its source of truth, at the commit
`../../upstream.json` pins for `lexicon-community`, with each file's hash. The GitHub repository
(`lexicon-community/lexicon`) is only a mirror, archived at `91c50cbd`. `calendar/collection.json`, the community's calendar space type, is
the type of each club's events space (clubs/club-events). That space also holds our own collections beside the calendar's, which the
protocol allows and the type's declaration doesn't list, so our grants for it name every collection they write. Club events (clubs/club-events) are written in these shapes so
other atproto calendar apps can read them. Never edit or extend them here (`./gradlew check` fails on any change; bump them with the `upstream-lexicon-bump` skill): our own fields go in `app.activitytracker.club.eventDetails`
and `club.rsvpDetails`. They are mirrored in `core/lexicon`'s `lexicon/community` package; bump both together.

They are used under the MIT licence:

```
MIT License

Copyright (c) 2024 Lexicon Community

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```
