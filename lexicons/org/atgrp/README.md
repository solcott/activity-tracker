# Atmosphere Groups lexicons

Copied verbatim from two upstream sources, each at the commit `../../upstream.json` pins, with each file's hash:

- the [Atmosphere Groups spec](https://tangled.org/atmospheregroups.org/spec) on Tangled (`atmosphere-groups`): everything here but
  `labeler.json` and `mod/`;
- the [group host](https://github.com/bluesky-social/group-host) (`group-host`), whose image the local stack runs: `labeler.json` and
  `mod/`, which add the host's own `org.atgrp.internal.*` refs.

Clubs (`app.activitytracker.club.*`) build on these. Never edit or extend them here: `./gradlew check` fails on any change, and the
`upstream-lexicon-bump` skill bumps them. They are generated into `core/lexicon`'s `lexicon/atgrp` package, with the differences
`lexicon-overrides.json` declares.

The spec's Lexicon schemas are used under the MIT licence (its prose is CC BY 4.0 and isn't copied here):

```
MIT License

Copyright (c) 2026 Atmosphere Groups contributors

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

The group host's files are used under the Apache License 2.0
(<https://github.com/bluesky-social/group-host/blob/main/LICENSE>).
