# Lexicon Community lexicons

`calendar/` and `location/` are copied verbatim from [lexicon-community/lexicon](https://github.com/lexicon-community/lexicon) at
commit `91c50cbd84a9da8014332a6e37812c276889c8ac` (2026-05-18, "calendar.event: add rsvpExpected property"). That repository is
archived; development moved to Tangled (`lexicon.community/lexicons`). Club events (clubs/club-events) are written in these shapes so
other atproto calendar apps can read them. Never edit or extend them here: our own fields go in `app.activitytracker.club.eventDetails`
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
