# Worth — Handoff: loans, subscriptions and Vault links

Updated 2026-12-01: the work is merged to `master` for the next alpha. Sections 1–3 are the history of the paused
branch.

Written 2026-12-01, when work was paused. Read this first, then the doc it points to.

## 1. Where things stand

- Branch `feat/loans-subscriptions-vault`, based on `master`. **Not pushed, no pull request.**
- `.vscode/` is untracked and was left alone.
- All planned code is committed. `:core:testDebugUnitTest`, `:ui:testDebugUnitTest` and `:app:assembleRelease` (R8)
  passed on the last build.
- Added after the pause, on the owner's requests: one filtered list for loans and subscriptions (D33, replaces the two
  tabs in item 3 below), sentence capitals on text fields, the Material 3 date picker with the first EMI defaulting to
  today, and layout fixes for narrow screens at large fonts.

| Commit | Content | Issue |
|--------|---------|-------|
| `e017459` | Expense, afford, paid-from and link sheets scroll | #22 |
| `975e28c` | Loan form works out EMI, amount or tenure from the other two | #23 |
| `7904cc9` | Schema v4: subscriptions and Vault link columns, money math, tests | #24, #25 |
| `536ee1b` | Loans tab split into Loans & EMIs and Subscriptions | #24 |
| `acea608` | Vault link / unlink, welcome choice, Settings switch | #25 |
| `5681951` | Layout fixes for narrow screens, landscape and large fonts | #23–#25 |

Issues #22–#25 are sub-issues of #1, on the board as **In Progress**. Their scope boxes are not ticked yet.

## 2. What was asked and what was built

1. **Delink the Vault from EMIs** (later: link and unlink Vault items with EMI loans and subscriptions). The owner
   chose a *net worth link*. A loan can be tied to a holding or left out of net worth. The default for loans without
   a choice is asked on the last welcome page, is on, and is also in Settings (existing installs never see the
   welcome page again). Subscriptions are only listed on a holding.
2. **Two-way loan entry** ("loan amount, monthly EMI and days"). "Days" was read as **tenure**; confirm with the
   owner. The interest rate is always typed.
3. **Loan section tabs**: Loans & EMIs, Subscriptions.
4. **Add expense sheet scroll**, so the note field is reachable.
5. **Test on the emulator** at all screen widths.

Rules: [`03-DATA-MODEL.md`](03-DATA-MODEL.md) §3, §4, §4b, §4f. Screens:
[`05-SCREENS-AND-MOTION.md`](05-SCREENS-AND-MOTION.md) §6, §6a. Decisions: [`06-DECISIONS.md`](06-DECISIONS.md)
D31, D32. Narrow-screen rules: [`04-DESIGN-SYSTEM.md`](04-DESIGN-SYSTEM.md) §7a.

### Calls made without asking (owner may want to change them)

- Subscription charges **reduce money left** (month, pay cycle, take-home) and show as "Fixed" together with EMIs.
  A charge also logged as an expense counts twice; the sheet warns about this.
- "Start again" on a cancelled subscription creates a new entry when a charge was missed; otherwise it undoes the
  cancel.
- Unticking a loan on a holding's link sheet also removes it from net worth.

### Known limits

- Editing a subscription's amount or cycle changes past months too, because charges are computed, not stored.
- The income delete dialog mentions linked EMIs only; linked subscriptions are unlinked silently.
- At 600 dp and wider, screens stretch to full width (the rail and two panes are still open in M10).
- Landscape on a 320 dp-tall screen leaves very little room for the walkthrough page; the Vault choice needs a scroll.

## 3. Verification done (emulator `emulator-5554`, API 37)

- Upgrade from schema v3 to v4 over existing data: row counts kept, `foreign_key_check` empty.
- Loan form: tenure and amount modes gave correct figures; a loan saved.
- Subscriptions: add, cancel, start again (same day), delete with undo (links kept).
- Vault: link from a holding, unlink from loan detail, net worth and "not counted" line updated, delete holding with
  undo restored the links.
- Expense with a note saved and listed.
- Welcome page: the switch is visible on 320 dp and toggles.
- Screen sweep at 320 dp, 411 dp, 800 dp, landscape, and 360 dp with font scale 1.5; the problems found were fixed.

## 4. Checked on the release build (emulator, API 37)

- Upgrade from the `v0.0.1-alpha.1` APK (schema v3): loan and salary kept, no crash; subscription, holding and links
  then added.
- "Subtract loans in Vault" off and on, with a loan ticked and unticked on a holding.
- Daily reminder amount with a subscription matches the Expenses screen.
- Date pickers (loan, subscription, expense, Vault interest start; OK and Cancel; return after the app lock; 320 dp).
- On-screen (floating) keyboard: note field starts with a capital letter.
- Dark theme, dynamic color off, landscape (Loans, Vault and its sheets, Insights, Settings, Update, About,
  Acknowledgements), 320 dp at font scale 1.0 and 1.5.

Not checked:

- [ ] A docked soft keyboard over the note field (this emulator has a hardware keyboard, so the keyboard floats).

## 5. Next steps

1. Check the docked keyboard on a phone, then close #22.
2. Owner confirms "days" meant tenure, and the calls listed above.

## 6. Emulator notes

- `adb emu screenrecord screenshot <file>` captures the screen despite `FLAG_SECURE`; `MainActivity` stays untouched.
- The app needs a screen lock: `adb shell locksettings set-pin 1234`, afterwards
  `adb shell locksettings clear --old 1234` and `adb shell locksettings set-disabled true`.
- Widths: `adb shell wm size 640x1136; adb shell wm density 320` (320 dp), `wm size 1600x2560` at density 320
  (800 dp); reset with `wm size reset` and `wm density reset`.
- Both `com.aiyu.worth` and `com.aiyu.worth.debug` are installed with QA test records.
