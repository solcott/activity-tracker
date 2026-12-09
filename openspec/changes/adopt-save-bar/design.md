# Design

## Context

DESIGN.md's Save bar names the rule: an edit form saves from a bar at thumb height that counts and names what changed; a create form takes the same bar to publish; the top bar keeps only the way out. The rule also says "other edit forms take it when they're redesigned". This change does that for every form left over, found by an audit on 2026-12-08.

**Already on the bar:**

| Form | Compose | iOS |
|---|---|---|
| Edit activity | `AppSaveBar` | `SaveBar` |
| Edit gear, Edit collection | `AppSaveBar` | `SaveBar` |
| Trim | `AppSaveBar` | `SaveBar` |
| Create club / Edit club profile | `AppSaveBar` | `SaveBar` |
| Create segment, Create dive site | `AppSaveBar` (`CreatePlaceParts`) | `SaveBar` (`CreatePlaceSections`) |

**Off the bar (in scope):**

| Form | Compose today | iOS today |
|---|---|---|
| Default zones (`ZonesScreen`) | top-bar text Save | `AppBarAction` Save |
| A sport's zones (`SportZonesScreen`) | top-bar text Save | `AppBarAction` Save |
| Edit profile | top-bar text Save | `AppBarAction` Save |
| Record's Save step | top-bar text Save | `AppBarAction` Save |
| Add activity (`ManualActivityScreen`) | inline filled Save after the form | `AppBarAction` Save |
| Import, one file | its own `SaveBar` (a centred button, no lines) | `AppBarAction` Save |
| Import, a batch | inline filled button in `ImportBatchParts` | its own `BatchSaveBar` |
| New and edit event (`ClubEventEditScreen`) | a hand-built `SaveBar` copy | `SaveBar` |
| Stewardship application | top-bar text Submit | `AppBarAction` Submit |
| Join activity (`AcceptInviteScreen`) | full-width filled Join over a text Decline | the same in the form |

**Sheets already agree.** Report, Propose a name, Quote, trail reports, a thread's post, the trail status sheet and an appeal all put Cancel and the confirm action in the sheet's header: `AppSheetHeader` in Compose, and the toolbar's `.cancellationAction` / `.confirmationAction` on iOS. DESIGN.md doesn't say so, which is why the critique counted them as a separate form. They need only the rule written down.

**Contracts:**
- `SavesChanges` (`:app-common-api`: `changesTitle`, `changesLine`, `saving`, `canSave`) carries an edit form's bar to both UIs.
- Create forms carry their two lines ad hoc (`ClubEventEditState.publishLine` / `publishParts`, the create-place states).

## Goals / Non-Goals

**Goals:**
- Every full-screen form commits from the one bar on both platforms. An edit names its changes; a create says what it makes and why it can't yet.
- No form has Save in its top bar, and no form hand-builds the bar.
- Edit forms ask before Back drops unsaved changes, as the bar's rule says.
- The sheet rule and the bar's two forms written into DESIGN.md.
- A guard that keeps Save out of a Compose top bar.

**Non-Goals:**
- Sheets: they keep their header actions.
- Decisions inside lists (the Inbox, Manage club's requests, duplicate decision cards): their actions are per card ("Decisions lead").
- Settings that save at once (switches, Activity defaults, Manage club): they have nothing to commit.
- Sign-in, Leave, Left elsewhere and Club review: these are single-action pages, not forms.
- Restyling the bar itself.

## Decisions

### 1. Edit forms implement `SavesChanges`
`ZonesState`, `SportZonesState` and `EditProfileState` implement `SavesChanges`, so both UIs draw the existing bar unchanged.
- **Kotlin builds the lines,** in each feature's texts object (`ZonesTexts`, `EditProfileTexts`), by comparing the form with what was loaded. Both UIs ask them, as Edit activity's `EditActivityTexts.changesTitle` / `changesLine` do.
- **Change names are the strip and field titles the form shows:**
  - zones: each threshold field ("Max heart rate"), "Update from imported activities" under it, and each zone kind ("Heart rate zones");
  - Edit profile: "Photo", "Display name", "Bio", "Sports", each detail strip ("Location", "Birthdate"…), and "Approve followers".
- **`canSave` keeps its current conditions** (loaded, not saving, every field in range) and adds "something changed".
- **Rejected: a generic dirty-tracker.** A change's name depends on the form, and the existing forms each compute their own.

### 2. Create forms share a `PublishesNew` contract
A new `PublishesNew` interface in `:app-common-api` (`publishTitle`, `publishLine`, `publishLabel`, `publishing`, `canPublish`) gives both UIs one way to draw a create form's bar.
- **Who implements it:** the Record Save step, Add activity, a one-file import, a batch import, Join activity, the stewardship application and the event form. The event form's `publishLine` / `publishParts` move under it; the create-place states and Create club adopt it while their bars keep reading as they do.
- **The two lines:** what it makes over its parts, or the reason it can't yet:
  - **The activity form** (Save step, Add activity, one-file import): "Saves to your log" over "Ride · Followers · 2 photos", from `ActivityFormTexts.publishLine` (the sport, the audience, and photos when there are any). Held: "Enter a duration to save" (Add activity's existing rule).
  - **A batch import:** the counts line `BatchCalendar.saveSummary` already gives ("13 to save · 11 new · 2 combined · 1 ignored"), with the batch's own label ("Save 13"). Compose gains the counts line it lacks today.
  - **Join activity:** "Adds your copy" over "Gravel loop · Public", labelled Join.
  - **The stewardship application:** "Sends your application" over the trails and area, labelled Submit. Held: "Choose at least one trail".
  - **An event:** unchanged ("Posts the event" over its parts).
- **Rejected: overloading `SavesChanges` with a mode flag.** "1 change" and "Publishes the site" are different sentences built from different inputs, and an interface per form keeps each one honest.

### 3. One bar component per platform
- **Compose:** `AppSaveBar` (`ui/adaptive`) takes either contract through two thin overloads in `:app-common-ui` (`SaveBar(changes)`, `PublishBar(publishes)`). `ClubEventEditUi`'s private `SaveBar` and `ImportActivityUi`'s `SaveBar` are deleted.
- **iOS:** `SaveBar` gains `init(publishes:)` beside `init(changes:)`. `BatchSaveBar` becomes that init plus the batch's failure row.
- **Placement:** on a phone or narrow window the bar sits at the bottom. A wide window with a side pane puts it at the pane's top, as today: Import and Edit activity have panes, while the zone pages and Edit profile don't, so theirs stays at the bottom.

### 4. Join activity: Join in the bar, Decline by the inviter
- **Join** is the bar's one filled action.
- **Decline** becomes a quiet text action in the trailing slot of the inviter's person row at the top ("Bob added you to this activity · Decline"), shown only when the session can decline, as today. The decline is about the invite, which that row names.
- **Rejected: a second, outlined action in the bar.** That would make the bar a decision bar on this one form.
- **Rejected: Decline at the end of the form.** It would sit below the fold on a phone.

### 5. Back asks before dropping changes
- **Compose:** the zone pages and Edit profile take the confirm that Edit activity and Edit gear use (`confirmDiscard` in the state, the same alert).
- **iOS:** they wrap in `UnsavedEditor`, which hides the stack's back and leads the bar with Cancel.
- **Not create forms:** Add activity, a batch and the application keep today's behaviour, since their drafts are either kept (import) or cheap.
- **Rejected: asking on create forms too.** It would add a dialog to Record's Save step, whose Back already returns to the recording.

### 6. Guard
A detekt rule, `NoSaveInTopBar` (`:detekt-rules`), flags any of these inside an `AppTopBar`'s `actions` lambda:
- a call to `LabelText.save`;
- a `stringResource` whose name ends in `_save`, `_submit` or `_publish`.

It runs on `*Ui.kt`. Sheets aren't caught, since `AppSheetHeader` isn't `AppTopBar`. iOS gets no lint rule: SwiftLint can't tell a sheet's toolbar from a page's. The snapshots and `checkIosScreenRegistry` reviews carry it there.

### 7. DESIGN.md
- **Save bar section:**
  - lists every form that uses each form of the bar;
  - drops "when they're redesigned";
  - adds the `PublishesNew` lines.
- **New "Sheet header" paragraph:** Cancel leading, the title, and the confirm action trailing, unavailable until it can act. On iOS it's the toolbar's cancellation and confirmation placements.
- **Do's and Don'ts** gain: "Don't put Save in a top bar or after a form's last field."

## Risks / Trade-offs

- **Edit profile's change names:** its form is wide (identity, sports, details with audiences, approve followers), so its change line may name many fields. *Mitigation:* the line lists at most three names, then "and N more", a rule in `EditProfileTexts` with a test.
- **Snapshot churn:** every moved form's references and snapshots change. *Mitigation:* update them per form, looking at each.
- **The Record Save step's bar on a small phone:** it competes with the keyboard. *Mitigation:* the bar sits above the IME inset, as Edit activity's does, and the form keeps its scroll padding.
- **A stewardship application** needs the club signed in, so its bar shows the sign-in note's reason ("Sign in as the club to submit") when that's what holds it.

## Migration Plan

UI-only, so there is nothing to migrate. Forms move one per commit, so each can be reviewed against its references. The detekt rule lands last, once nothing trips it.

## Open Questions

- Should the batch import's bar sit at the top of the side pane in a wide window, as Edit activity's does, or stay at the bottom under the calendar? The default is to follow the pane rule.
