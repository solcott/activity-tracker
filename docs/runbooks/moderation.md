# Moderation

How reports sent to the app's moderators are handled (moderation/report-handling): who reads them and how soon, in what order, what each action in Ozone does in the app, and how moderators get and lose access. Setting the labeler up for production is in [appview-production.md](appview-production.md), section 3.

Placeholders: `<ozone>` is the app's Ozone instance (its URL is the AppView's `LABELER_URL`), `<labeler>` its DID (`LABELER_DID`). Neither is committed anywhere.

## 1. Owner and backup

| Role | Name | Handle |
|---|---|---|
| Owner | `<owner>` | `<owner-handle>` |
| Backup | `<backup>` | `<backup-handle>` |

Both have the moderator role on `<labeler>`'s team (section 6). The owner reads the queue every day. The backup reads it whenever the owner can't.

The app can't launch while either row is a placeholder (appview-production.md, "Moderation is staffed"). Fill the names in only in the operator's private copy of this table, or with the people's consent, since the repository is public. Update it in the same week either person changes.

**Handing over for an absence.** Before the owner is away, they tell the backup the dates, and the backup reads the queue every day of them. When the owner is back, they read the comments on every report closed while they were away.

## 2. Response targets

- **A first look within 24 hours** of a report arriving, every day of the week. A first look means a moderator has opened the report and either acted or acknowledged it.
- **Urgent reports first.** Before anything else, handle every open report that may be:
  - illegal content, above all sexual content involving a minor;
  - a threat of violence;
  - self-harm.
  The app's reasons don't separate these (below), so read the note and the subject of every Violence, Sexual and Other report as it arrives.
- **Escalating urgent reports.**
  - **Sexual content involving a minor:** take it down at once (section 4), don't open, copy or forward it, and report it to the authority the operator's country requires; in the US, that's NCMEC's CyberTipline.
  - **A credible threat to someone's life:** take it down and contact the police where the person at risk is, if known.
  - **Self-harm:** don't take it down unless it encourages others to harm themselves. If it suggests someone is in immediate danger, contact emergency services where they are, if known.

  Record what you did in the report's comment in Ozone, without the content.

## 3. Triage in Ozone

Open `<ozone>` and sign in with your own account (section 6).

1. **Open the queue.** Open the queue of open reports, oldest first, so nothing waits past a day.
2. **Read the reason.** The app's report sheet sends one of these:

   | Sheet | Ozone reason | Look first for |
   |---|---|---|
   | Violence or graphic content | `reasonViolation` | threats, gore, self-harm |
   | Sexual content | `reasonSexual` | anything involving a minor |
   | Harassment or rude behavior | `reasonRude` | targeted abuse of a person |
   | Misleading or impersonation | `reasonMisleading` | an account posing as someone |
   | Spam | `reasonSpam` | |
   | Other (a note is required) | `reasonOther` | read the note |

   A report on a photo names the activity or trail report holding it, and its note says which photo by position.
3. **Look at the subject.**
   - **A Public subject** shows in Ozone, and in the app's Moderation page (Settings, on desktop and web).
   - **A non-public subject** (Followers, Mutuals, Only me) Ozone can't read. Open it only through the Moderation page (section 5).
4. **Act or acknowledge** (section 4). Write a comment on the report saying what you decided and why, in your own words. Never paste the subject's text, photos or details into a comment, a ticket or a chat.

## 4. What each action does in the app

Checked against the local stack: each Ozone action below emits the label shown (`com.atproto.label.queryLabels` on the labeler), and the actions marked none emit nothing. Ozone's Takedown on a Public activity made the AppView answer it as not found within seconds, and Reverse takedown brought it back, and `docker/scripts/moderation-smoke.sh` checks the AppView's answer to the labels. The effects are moderation/labels'.

| Ozone action | Label it emits | What others see | What the author sees |
|---|---|---|---|
| Takedown (a record) | `!takedown` on the record | It's gone from every feed, list, count and search, and opening it answers not found; its photos stop loading | It, with its photos missing |
| Takedown (an account) | `!takedown` on the DID | The profile and everything the account wrote are gone, and its non-public spaces refuse every reader | Their own content |
| Reverse takedown | the `!takedown` negated | Served again as before | — |
| Label `!hide` | `!hide` | It's out of feeds, lists, counts, search and boards; opening it directly shows it behind a warning | It, unchanged |
| Label `porn`, `sexual`, `nudity`, `graphic-media` | that value | Its photos and avatar blurred, with the reason, revealed on tap | The same blur, with a note saying why |
| Label `!warn`, `spam`, `impersonation` | that value | A warning naming the label, the content still shown | The same warning |
| Negating a label | the label negated | Served as before | — |
| Acknowledge, Escalate, Comment, Resolve appeal | none | Nothing changes | Nothing changes |

Things to know:
- **A takedown hides content in this app only.** Our Ozone has no admin access to athletes' PDSes, so the records stay in their repos and other apps still show them. To remove an account from the network, report it to its PDS's operator (for a `bsky.social` account, through Bluesky's own reporting).
- **Labels on one photo don't exist.** A label on an activity or trail report covers all its photos. To remove one photo, take down the activity it's in.
- **Labels from other labelers can't be negated here.** Bluesky's labels on an account (section 8) stay until Bluesky removes them.
- **The athlete isn't told.** The app shows the effect, not the decision, and offers no appeal of the app's own takedowns: an athlete who disagrees reports through Other, and that goes to this same queue.

## 5. Non-public subjects

Ozone can't read a Followers, Mutuals or Only me activity or comment. Open it only to review an open report on it or its author:

1. Copy the subject's URI from the report.
2. In the app, open Settings, then Moderation, and paste it. The Moderation entry shows only for a moderator or admin on `<labeler>`'s team.
3. The AppView opens it only while Ozone has an open report or review on it or its author. Otherwise it answers "not under review".
4. Each look is recorded: your DID, the subject, the report it relied on and the time, kept for a year (moderation/private-subjects). The record holds none of the content.

Don't screenshot, copy or forward what you see. Decide in Ozone, and describe the decision without the content.

## 6. Access

**Adding a moderator.** Only an admin of `<labeler>`'s team adds one:
1. The person needs a full atproto account (a handle and a PDS): Ozone checks it.
2. In Ozone, open Team and add their DID with the moderator role. Give admin only to operators.
3. Add them to the roster below, with why.

**Removing a moderator.** On the day they stop moderating, remove them from the team in Ozone and from the roster.

**The triage account** (`APPVIEW_TRIAGE_DID`) is the AppView's own account on the team, used only to check whether a subject is under review (section 5). It has the triage role, which reads statuses and can't take any action. Never give it another role. Its app password is only the AppView's secret `APPVIEW_TRIAGE_PASSWORD` on Fly: to rotate it, revoke the app password on the account's PDS, make a new one, and set the secret again.

**Roster.**

| Account | Role | Why |
|---|---|---|
| `<owner-handle>` | moderator | owner (section 1) |
| `<backup-handle>` | moderator | backup (section 1) |
| triage account | triage | the AppView's under-review check |

**Quarterly review.** Compare the roster with Ozone's Team page (`tools.ozone.team.listMembers`). Remove anyone who has stopped, and check the triage account still has only the triage role.

## 7. Club reports

A report a member sends to their club's moderators goes to the club's host and stays with the club (clubs/club-moderation). The app's moderators can't read it and don't act on it.

When a club's moderators don't act, the member can report the same content to the app's moderators: the report sheet offers both, with the club chosen by default. Such a report arrives in this queue like any other and is handled the same way. A takedown here applies everywhere the content shows, the club included.

## 8. Bluesky's labels

Production honours Bluesky's moderation labeler (`BSKY_LABELER_DID` = `did:plc:ar7c4by46qjdydhdevvrndac`, `BSKY_LABELER_URL` = `https://mod.bsky.app`), but only its labels on accounts, never on records (moderation/labels). An account Bluesky takes down or marks as spam is treated the same way here.

Our moderators can't negate those labels. An athlete who thinks Bluesky labelled them wrongly appeals to Bluesky.

## 9. Checking it end to end

Before launch (appview-production.md) and after any change to the labeler or its configuration, the owner and the backup each do this on production:

1. From a test account, report a Public activity of a second test account.
2. See the report in Ozone's queue.
3. Take the activity down.
4. Check it's gone: signed out, and as the first test account.
5. Reverse the takedown and check it's back.

Locally, `docker/scripts/moderation-smoke.sh` does the same with labels, through the AppView.
