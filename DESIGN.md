---
name: Activity Tracker
description: Track your training and find where to go, natively on every platform.
colors:
  ridgeline-violet: "#5B3FC4"
  ridgeline-violet-dark: "#CABEFF"
  ridgeline-violet-container: "#E6DEFF"
  ridgeline-violet-container-dark: "#4929B2"
  dusk-slate: "#605B71"
  dusk-slate-container: "#E6DFF9"
  blaze-amber: "#7C5800"
  blaze-amber-dark: "#F5B83D"
  blaze-amber-container: "#FFDEA8"
  paper-grey: "#FAFAFA"
  card-white: "#FFFFFF"
  surface-container: "#EEEEEE"
  surface-container-highest: "#E2E2E2"
  ink: "#1C1C1C"
  ink-muted: "#474747"
  outline: "#757575"
  outline-variant: "#C6C6C6"
  night-ground: "#141316"
  night-container: "#201F23"
  night-ink: "#E6E1E6"
  night-outline-variant: "#48454E"
  error: "#BA1A1A"
  error-dark: "#FFB4AB"
  trail-easiest: "#FFFFFF"
  trail-easiest-casing: "#424242"
  trail-easy: "#2E7D32"
  trail-intermediate: "#1565C0"
  trail-difficult: "#111111"
  trail-unrated: "#757575"
  route-start: "#43A047"
  route-end: "#E53935"
  route-break: "#FFA000"
  web-sky: "#5B3FC4"
  web-sky-dark: "#33267A"
  web-far-range: "#7C63DC"
  web-far-range-dark: "#4A3A9E"
  web-near-range: "#B9A8FF"
  web-near-range-dark: "#6E5AC8"
  web-dusk: "#2B2140"
  web-dusk-dark: "#1F1830"
  club-sage: "#34503F"
  club-sand: "#5A472B"
  club-slate: "#2F4460"
  club-clay: "#65333F"
typography:
  display:
    fontFamily: "Inter, system-ui, sans-serif"
    fontSize: "34px"
    fontWeight: 600
    lineHeight: "40px"
    letterSpacing: "-0.3px"
  headline:
    fontFamily: "Inter, system-ui, sans-serif"
    fontSize: "22px"
    fontWeight: 600
    lineHeight: "28px"
    letterSpacing: "-0.2px"
  title:
    fontFamily: "Inter, system-ui, sans-serif"
    fontSize: "15px"
    fontWeight: 600
    lineHeight: "22px"
  body:
    fontFamily: "Inter, system-ui, sans-serif"
    fontSize: "14px"
    fontWeight: 400
    lineHeight: "20px"
  label:
    fontFamily: "Inter, system-ui, sans-serif"
    fontSize: "12px"
    fontWeight: 500
    lineHeight: "16px"
rounded:
  xs: "4px"
  sm: "6px"
  md: "8px"
  lg: "12px"
  xl: "16px"
  full: "9999px"
spacing:
  hairline: "2px"
  xs: "4px"
  sm: "8px"
  md: "12px"
  lg: "16px"
  xl: "24px"
  xxl: "32px"
components:
  button-primary:
    backgroundColor: "{colors.ridgeline-violet}"
    textColor: "{colors.card-white}"
    rounded: "{rounded.full}"
    padding: "10px 24px"
    height: "40px"
  button-secondary:
    backgroundColor: "{colors.paper-grey}"
    textColor: "{colors.ridgeline-violet}"
    rounded: "{rounded.full}"
    padding: "10px 24px"
    height: "40px"
  button-text:
    textColor: "{colors.ridgeline-violet}"
    rounded: "{rounded.full}"
    padding: "10px 12px"
  button-destructive:
    backgroundColor: "{colors.paper-grey}"
    textColor: "{colors.error}"
    rounded: "{rounded.full}"
    padding: "10px 24px"
    height: "40px"
  tile:
    backgroundColor: "{colors.surface-container}"
    rounded: "{rounded.lg}"
    padding: "12px"
  notice:
    backgroundColor: "{colors.paper-grey}"
    textColor: "{colors.ink}"
    rounded: "{rounded.xl}"
    padding: "16px"
  numeral:
    backgroundColor: "{colors.surface-container-highest}"
    textColor: "{colors.ink}"
    rounded: "{rounded.full}"
    size: "28px"
  chip-filter:
    backgroundColor: "{colors.paper-grey}"
    textColor: "{colors.ink-muted}"
    rounded: "{rounded.md}"
    height: "32px"
  chip-filter-selected:
    backgroundColor: "{colors.dusk-slate-container}"
    textColor: "{colors.ink}"
    rounded: "{rounded.md}"
    height: "32px"
  result-chip:
    textColor: "{colors.ink}"
    rounded: "{rounded.xs}"
    padding: "3px 8px"
  highlight:
    rounded: "{rounded.md}"
    padding: "8px 12px"
    height: "40px"
  highlight-selected:
    backgroundColor: "{colors.dusk-slate-container}"
    rounded: "{rounded.md}"
    padding: "8px 12px"
    height: "40px"
  text-field:
    backgroundColor: "{colors.paper-grey}"
    textColor: "{colors.ink}"
    rounded: "{rounded.xs}"
    padding: "16px"
  web-header:
    backgroundColor: "{colors.web-sky}"
    textColor: "{colors.card-white}"
    height: "60px"
  web-add-pill:
    backgroundColor: "{colors.card-white}"
    textColor: "{colors.web-sky}"
    rounded: "{rounded.full}"
    padding: "8px 16px"
  web-footer:
    backgroundColor: "{colors.web-dusk}"
    textColor: "{colors.card-white}"
    padding: "20px 32px 40px"
---

# Design System: Activity Tracker

<!-- impeccable:design-map -->
Name: Activity Tracker
Colors: primary: ridgeline-violet #5B3FC4; secondary: dusk-slate #605B71; tertiary: blaze-amber #7C5800; neutral: paper-grey #FAFAFA; error: error #BA1A1A; semantic: trail-easiest #FFFFFF (+38 more in the sidecar)
Fonts: Inter (display, headline, title, body, label)
Type sizes: display 34px, headline 22px, title 15px, body 14px, label 12px
Spacing: hairline 2px, xs 4px, sm 8px, md 12px, lg 16px, xl 24px, xxl 32px
Radius: xs 4px, sm 6px, md 8px, lg 12px, xl 16px, full 9999px
North Star: "The Trailhead Board"
Rules:
- The Sign Colours Mean Difficulty Rule. Green, blue and black lines with their casings are reserved for trail ratings.
- (+15 more)
Don't:
- Don't colour static text violet or amber: sport labels, ranks, notes, change figures, warnings.
- Don't hand-build a strip, a stat, a toggle row or a page-link row.
- Don't use colour literals in iOS screens.
- Don't use orange as the brand primary, now or in any replacement palette.
- Don't use trail-sign green, blue or black for anything but difficulty ratings.
- Don't add custom drop shadows to tiles or rows.
- Don't make iOS look like Material, or Android look like iOS.
- Don't let the violet drift toward blue, or use a purple for a chart's other lines: either would read as the brand or as a trail rating.
- Don't tint the light neutrals violet; they're plain grey by design.
- Don't put form fields on a live capture screen; they wait for the Save step.
- Don't let a filter hide items by default; list everything until the athlete narrows it.
- Don't outline or box a group, or put a tile inside a tile.
- Don't use tabs for a setting, radios for a filter, or chips for a page's views.
- Don't draw a privacy zone in the brand colour or show where the athlete chose it: only the stored circle, dashed in ink.
- Don't put a filled button on every row of a list; one filled action per card or region.
- Don't fill a destructive action, or colour a notice that isn't a failure in the error colour.
- (+3 more)
Components (119): Buttons, Destructive, Create actions, Chips, Interactive highlight, Card rows, Lists, Section headings, Strips, Explanations, Settings search, AI use, Privacy zones map, Map browse, Place row, Mention, Amenity card, Route row, Grade chip, Result chip, Place sign, Winner's band, Place page, Activity header, Live capture, GPS status, Heart rate status, Month grid (+92 more in DESIGN.md)
Map: ui/designsystem/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/theme/Color.kt
Map: iosApp/iosApp/Design/AppColors.swift
Map: ui/designsystem/src/commonMain/kotlin/io/github/solcott/activitytracker/app/ui/adaptive
Map: iosApp/iosApp/Design
Map: iosApp/iosApp/Screens/RouteParts.swift
Map: iosApp/iosApp/Screens/ActivityForm.swift
Map: feature/detail/ui
Map: feature/inbox
Full: .impeccable/design-full.md (read a section when you need its detail)
