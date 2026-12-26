# Proposal

## Why

The web app stopped looking plain once its pages opened in a violet sky over mountain ranges. The Android and iOS apps still open every tab on a plain bar over grey, so they look like any other app. Chosen from three sketches on Dec 26, 2026: "Violet sky", the web's own scene in its own colours.

## What Changes

- **Feed, Clubs and You open in the sky** on Android and iOS: violet from under the status bar, over two mountain ranges. Explore keeps its map, and pages opened from a tab keep their plain bars.
- **The feed's ranges are the athlete's week**, with last week's behind and today in white. They rise when the feed first opens.
- **Sliding a finger across the ranges reads each day**, with a light haptic as the day changes.
- **Coming back after saving an activity**, today's peak grows and names its time for a moment.
- **The week's figures move into the sky**, so the Your week card goes from Android and iOS. Desktop keeps it.
- **You's photo stands on the sky's edge** in a one-column window.
- **Sign-in opens in the sky** with its headline large.

This replaces two decisions of Dec 11, 2026: no mountains on the apps, and no violet band.

## Capabilities

### New Capabilities
- `ui/phone-sky`: where the sky shows on Android and iOS, what it holds, how it scrolls, and how the week is read from it.

### Modified Capabilities
- `ui/app-shell`: the Your week card heads the feed on desktop only.
- `feed/feed-cards`: the feed's first item on Android and iOS is no longer the card.

## Impact

- **Shared Kotlin:** `SkyPalette` and `SkyRanges` in `:core-model`, `SkyWeekTexts` and `YourWeekTexts` in `:app-common-api`.
- **Compose:** `TabSky`, `SkyMemory` and `AppTopBar` in `:ui-designsystem`; the feed, clubs, profile and login UIs.
- **iOS:** `Design/TabSky.swift`, `Design/SkyRanges.swift`, `Screens/WeekSky.swift`, and the same four pages.
- **Nothing else:** no lexicon, AppView, permission, stored data or dependency changes. Desktop and web look as they did.
