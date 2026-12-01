# Worth — Handoff: loans, subscriptions and Vault links

Written 2026-12-01, when work was paused. Read this first, then the doc it points to.

## 1. Where things stand

- Branch `feat/loans-subscriptions-vault`, based on `master`. **Not pushed, no pull request.**
- `.vscode/` is untracked and was left alone.
- All planned code is committed. `:core:testDebugUnitTest`, `:ui:testDebugUnitTest` and `:app:installDebug` passed on
  the last build. The release (R8) build was not run on these changes.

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

## 4. Still to check

- [ ] Repeat the 320 dp sweep: the last layout fixes (short month name, stacked Months / Years, donut legend wrap,
      theme buttons, date chips) were made after it and re-checked at 360 dp with large font, landscape and 800 dp.
- [ ] Expense hero tiles at font scale 1.5 after the minimum text size changed to 8 sp (not looked at).
- [ ] Look at the last landscape screenshots (Vault sheets, Insights, Settings), About, Acknowledgements and Update.
- [ ] Dark theme and dynamic color.
- [ ] Full soft keyboard over the note field (the emulator only showed the floating keyboard toolbar).
- [ ] "Subtract loans in Vault" **off**, end to end (only the unit test covers it).
- [ ] Daily reminder amount with a subscription.
- [ ] Release build.

## 5. Next steps

1. Finish section 4.
2. Push the branch and open a pull request to `master`. Do not add a `!alpha` / `!fix` / `!feat` marker unless a
   release is wanted (D30).
3. Tick the scope boxes on #22–#25 and close them with `Closes #N` once pushed and verified.
4. Done: `docs/navigation-graph.svg`, `docs/architecture.svg` and the README show schema v4 and the new sheets.

## 6. Emulator notes

- `FLAG_SECURE` blocks screenshots. For QA, comment it out in `MainActivity` **and restore it before committing**. It
  is restored now.
- The app needs a screen lock: `adb shell locksettings set-pin 1234`, afterwards
  `adb shell locksettings clear --old 1234` and `adb shell locksettings set-disabled true`.
- Widths: `adb shell wm size 640x1136; adb shell wm density 320` (320 dp), `wm size 1600x2560` at density 320
  (800 dp); reset with `wm size reset` and `wm density reset`.
- Emulator settings (size, density, font scale, rotation, animations, keyboard, lock) were reset when work paused.
  Auto-rotate was set to on; its earlier value was not recorded.
- The debug app still holds test records added during QA (for example a "Personal" loan, a "Netflix" subscription
  and a "chai" expense).
