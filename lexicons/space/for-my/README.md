# for-my.space lexicons

`activity.json` and `defs.json` are copied verbatim from [larakin.systems/for-my](https://tangled.org/larakin.systems/for-my) on
Tangled, its source of truth, at commit `8a1a31c3cc6f2aec2d94e24b3374bd39bf22da55` (`main` as of 2026-12-08), where they are Beta v1.
`space.for-my.activity` is the app-neutral record other atproto fitness apps write; the AppView reads it as a shared activity
(feed/formy-activities). Never edit or extend them here. They are generated into `core/lexicon`'s `lexicon/formy` package, with the
differences `lexicon-overrides.json` declares; bump both together.

They are used under the MIT licence:

```
MIT License

Copyright (c) 2026 for-my.space contributors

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
