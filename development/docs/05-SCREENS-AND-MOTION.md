# Worth — Screens, flows and motion

Screen-by-screen spec. Visual tokens are in [`04-DESIGN-SYSTEM.md`](04-DESIGN-SYSTEM.md), data rules in
[`03-DATA-MODEL.md`](03-DATA-MODEL.md). Every user-visible string goes into `ui/src/main/res/values/strings.xml`
with a feature prefix (`landing_`, `tab_`, `section_`, `income_`, `loan_`, `expense_`, `insights_`, `settings_`, `common_`).
Plurals use `<plurals>`; amounts and dates are format arguments (`%1$s`), never concatenated.

---

## 1. Landing (first run only)

1. The shape behind the mark scales in from 0.6 and morphs `Circle` → `Cookie12Sided`, the coin drops into the
   "Keep" pocket (D27), then the "Worth" wordmark and the tagline "Know what your salary is really worth." rise in.
   The shape keeps turning slowly.
2. "Get started" button (filled, large). The mark is a shared element (`worth-mark`) and travels to the pager header.
3. Reduced motion: static finished picture, no morph or loop.

## 2. Why you need Worth (walkthrough)

`HorizontalPager`, 4 pages (D29). Behind each scene a `MaterialShapes` backdrop morphs and turns as the page is
dragged; the scene has parallax and replays when its page becomes current.
Each scene is drawn at one 320dp design size and scaled to fit; in landscape it sits beside the text.

| Page | Title | Scene |
|------|-------|-------|
| 1 | Where did the salary go? | Salary ring drains from Day 1 to Day 20 while small spends pop out |
| 2 | EMIs take their cut first | EMI bars take their share, then "Really yours" grows |
| 3 | One honest limit a day | Spend line climbs, the projection crosses the budget, "Runs out early" pill |
| 4 | Yours, and only yours | Fingerprint badge with rippling rings |

Skip (text button, jumps to page 4), page dots that follow the finger, Next / "Lock it to me and start" (filled). Back
goes to the previous page, and from page 1 to the landing. The last button asks for the fingerprint or screen lock;
only success sets `onboarded = true` and opens Expenses (without a screen lock it reads "Open security settings").
It is shown once, also to installs that already hold data.

## 2a. Lock screen (D28)

Shown on every cold start and every return to the app. The mark drops in, "Worth is locked", and the system prompt
opens by itself: fingerprint, with **Use PIN** (pattern / password) as fallback. Closing the prompt leaves the lock
screen with an **Unlock** button; sensor errors show under the text. Unlocking fades and settles the app back where it
was. Without a screen lock: "Set a screen lock first" and **Open security settings**.

The last page also carries the **Subtract loans from net worth** switch (default on, D31), saved as soon as it is
toggled.

## 3. Setup (planned)

- Currency: row showing the current choice (default INR, D13), tap opens a picker sheet with search.
- Name (optional): used in the Expenses month greeting.
- First salary (optional card): name (default "Salary"), monthly amount, pay day. "Skip for now" is allowed.

## 4. Navigation and month summary

There is no Home screen (D19). The floating pill has five tabs: **Income · Commitments · Vault · Expenses · Insights** (D23). The app
opens on **Expenses**. Settings is reached only from the gear on the **Insights** top bar (D20).

The top of the **Expenses** tab is the month summary:
1. **Top bar**: tab title and month switcher pill (`‹ Nov 2026 ›`; tap opens the month picker sheet).
2. **Hero card** (`month-hero`, `extraLargeIncreased`, `surfaceContainerHigh`). Current month (D24): **"Left for
   today"** under a daily limit that stays fixed all day ("of ₹869 today · ₹2,200 spent" + a linear bar). Over the
   limit: the title turns to "Over today's limit", the amount over in error, and a pill says tomorrow's lower limit.
   From day 3, one forecast pill: "At this pace your money runs out on 21 Dec" (error) or "On pace to keep ₹x".
   A streak pill shows 2+ days in a row under the limit. **Can I afford it?** tonal button opens a sheet: type a
   price, see the verdict (within today / over today with tomorrow's new limit / more than the month has left), the
   price in days of the daily limit, and what is left for the month; "Skip it" (thanks snackbar) or "Buy and log it"
   (expense sheet with the amount filled). Then "₹x left this month". Other months: "Safe to spend
   today" / "Left" as a large amount that counts up, with "₹x left this month" under it. Three tiles below: Income, EMIs, Spent (each with icon + sign). A wavy progress shows
   how much of income is used. Negative left shows "Over by ₹x" with a warning icon. Tap → Insights.
3. **Upcoming EMIs**: `LazyRow` of loan chips (name, amount, "in 3 days" / "overdue 2 days"). Tap → loan
   detail (`loan-{id}`). Long press → mark paid with a haptic and a check morph.
4. The day-grouped expense list follows (§7).

FAB menu on Expenses: Add expense (quick-add sheet), Add income (sheet), Add loan (screen, `add-loan` transform).

Empty states: no income → hero card says "Add your salary to see what is left" with an Add income button.

## 5. Income

- **Tab (bento board)**, pulling from every area:
  - Hero tile (`primaryContainer`): **Left for today** (same fixed daily limit as Expenses, D24), "₹x left · n days to payday", wavy progress.
  - Tiles row: **Credited to account** (received or "not marked yet") | **Take-home** after all EMIs.
  - Tiles row: **EMIs** this month with the next due (opens Loans) | **Spent** this month with the top category
    (opens Expenses).
  - Unlinked-EMIs chip, then **Your income**: one card per source with "Pays n EMIs · ₹x", "+₹6,000 every 3
    months" when it has regular extra pay, and a split bar EMIs | take-home. Tap → income detail.
  - **Income sheet**: monthly incomes have a **Gets extra pay regularly** row (whole row toggles) → extra amount,
    every 1 / 2 / 3 / 4 / 6 / 12 months chips, and "Next extra pay in" month chips (D25).
- **Detail** (`income-{id}` container transform), one pay cycle at a time (‹ › to move between cycles):
  1. Current cycle: **Left for today from this salary**, a daily limit fixed for the day from this pay cycle
     (`todayBudget(cycle.left, spent today from this income, cycle.daysLeft)`), "of ₹x today · ₹y spent", and
     tomorrow's lower limit when over. Other cycles: **Left**. Then "₹x left · n days to payday" and a pace line
     ("70 % used, 15 days left" in tertiary when ahead of time).
  2. **Credited to account** card: actual credited vs expected, "Mark received" button (pre-filled, editable)
     when nothing is credited in this cycle. "Includes ₹x extra pay this month" when extra is due; **Edit this
     month's amount** opens a dialog that sets the expected amount for this cycle's month only, with "Use usual
     amount" to clear it (D25).
  3. Salary flow: stacked bar + labelled rows: income → EMIs → spent → left, with % of income.
  4. **EMIs reserved** grouped list: each linked loan with amount, due date, paid / due / overdue chip; tap → loan
     detail; "Link EMIs" tonal button → sheet.
  5. **Spent from this salary**: category bars with totals; tap → Expenses filtered to this income and category.
  6. Overflow: edit, delete (with unlink warning).
- **Link EMIs sheet** (`skipPartiallyExpanded`): multi-select list of active loans with checkboxes (shape morph on
  check). A loan already linked to another salary shows "Linked to Freelance" and moves on selection. Save
  applies all changes in one transaction.
- **Add / edit income**: sheet with name, type chips, amount, recurrence segmented button, pay day, start date.

## 5a. Linking EMIs and income — every path

A loan's EMI is paid from **at most one** income source (`loan.linkedIncomeId`, D8). One income can pay many EMIs.
The user can create and change that link from either side, at any time, and always sees the effect on take-home.

```mermaid
flowchart TD
    subgraph FromIncome["From an income"]
        I1[Income tab] --> I2[Income detail]
        I2 -->|Link EMIs| S1[Link EMIs sheet<br/>multi-select active loans]
        S1 -->|loan linked elsewhere| C1{Move from<br/>other income?}
        C1 -->|Move| SAVE
        C1 -->|Keep| S1
        S1 -->|+ Add loan| AL
        S1 -->|Save| SAVE[(one transaction)]
    end
    subgraph FromLoan["From a loan"]
        AL[Add / edit loan] -->|Paid from| S2[Paid from sheet<br/>single choice + None]
        L1[Commitments tab] --> L2[Loan detail] -->|Paid from row| S2
        S2 -->|+ Add income| AI[Add income sheet] -->|created| S2
        S2 -->|pick| SAVE
    end
    subgraph Prompts["Guided prompts"]
        O1[Setup: first salary saved] -->|Have EMIs?| AL
        U1[Unlinked chip on Income tab<br/>and Commitments tab header] --> S1
    end
    SAVE --> R[Take-home and month summary<br/>update live]
```

| Path | Where | Behavior |
|------|-------|----------|
| Link many at once | Income detail → **Link EMIs** | Sheet (`skipPartiallyExpanded`) lists active loans with checkboxes, EMI amount and current link. Unchecking unlinks. A loan linked to another income asks "Move from Freelance?" once. Live preview line: "Take-home ₹71,500 → ₹66,500". Save applies everything in one Room transaction. |
| Pick while adding a loan | Add / edit loan → **Paid from** | Row opens the single-choice sheet: each income with its take-home, plus **None** and **+ Add income**. If exactly one salary exists it is pre-selected. |
| Change later from the loan | Loan detail → **Paid from** row | Same sheet. Shows the income's name and take-home; tap the income name → income detail (`income-{id}`). |
| Add the missing side inline | Either sheet | **+ Add loan** / **+ Add income** opens its form and returns to the sheet with the new item selected, so the user never loses their place. |
| First run | Setup, after the first salary | "Do you pay any EMIs from this salary?" → Add loan with **Paid from** pre-filled; "Not now" skips. |
| Catch unlinked EMIs | Income tab and Commitments tab headers | When active loans have no income: chip "2 EMIs not linked" → Link EMIs sheet of the main salary (or a picker if several incomes exist). |
| Delete an income | Income detail overflow | Dialog: "3 EMIs will be unlinked. The loans stay." Loans keep their schedule and payments; links become empty and show in the unlinked chip. |
| Close a loan | Loan detail | Link stays for history; closed loans stop counting in take-home. |
| Expense paid from | Quick-add sheet → **Paid from** chips | Links the expense to an income; it then counts in that income's "Spent from this salary" and left. Editable later. |

Every list row of a linked loan shows "Paid from Salary" in its supporting text, and every income row shows
"Pays 3 EMIs · ₹48,500". Link changes animate the take-home amount (count-up) and the linked list (item placement
animation). Undo snackbar after unlink and move.

## 6. Loans

- **One list** (D33) of loans, EMIs and subscriptions. Filter chips under the title: **All · Loans & EMIs ·
  Subscriptions · Rents · Other** (D36); they scroll sideways on narrow screens.
- **Summary card** (`primaryContainer`) follows the filter. All: fixed cost each month, split into loans and
  subscriptions, plus total outstanding. Loans & EMIs: outstanding, monthly EMIs, active count. Subscriptions: cost
  per month, per year, active count. A figure drops under its label when both do not fit one line.
- **Rows**: running ones under **Active**, ordered by next due date; closed loans and cancelled subscriptions under
  **Ended**.
- **Add**: with All, a FAB menu (Add loan or EMI, Add subscription, Add rent, Add other cost); with a filter, an extended FAB for that kind.
- **Rent and other rows** use the subscription row with their own icon (key for a house, storefront for a shop, receipt for other). Rent sheet: House / Shop chips and a required "Paid from".
- **Subscription row**: name, cycle, next charge, paying income, amount. Add / edit is a form sheet: name, amount,
  cycle chips, first charge date, Paid from and Vault holding chips, Cancel / Start again, Delete with undo. Start
  again after a missed charge creates a new entry, so the months it was off stay uncharged.
- Subscription charges show as **Fixed** costs with EMIs on the month tiles and flow bar, and in their own list on
  income detail.
- **Loan row**: shaped icon, name, EMI, next due date and paying income, thin wavy progress, "18 of 60 paid".
- **Add loan** (full screen): type chips, name, lender, a **Work out** segmented button (EMI / Amount / Tenure) that
  decides which figure is calculated from the other two, principal, rate (%), tenure with a months/years segmented
  button under it, first EMI date (today until changed), EMI day, **Paid from** row (sheet, §5a). The **live preview card** shows EMI, total
  interest, total payable and payoff month, animating on each change. "Use bank's EMI" switch reveals an
  override field. Validation errors sit under each field.
- **Detail** (`loan-{id}`): large outstanding amount, payoff progress, principal vs interest donut, balance line
  chart, next-due card with a "Mark paid" split button, the schedule as a lazy list (month, EMI, principal,
  interest, balance, state chip), overflow: edit, link salary, close loan, delete.

## 6a. Vault (D23)

- **Hero**: net worth (display, primary; error tone and sign when negative), one-line meaning, then two tiles:
  "You own" (vault total) and "Loans owed" (outstanding on open loans; tap → Loans tab).
- **By kind** (only with two or more kinds): 100 % stacked bar + directly labelled rows (icon, kind, value, share).
- **List** grouped by kind; header shows "N holdings · total". Row: kind icon in its tone, name, then rate ("7.1 % a
  year"), goal progress or note · "Updated <date>", and today's value. Tap → **item detail** (`vault-{id}`).
- **Item detail**: today's value; growing items show Put in / Interest earned, "7.1 % a year, added quarterly" and
  "Matures <date> at ₹x"; hand-valued items show the change since the previous update ("+₹2,000 since 3 Nov", arrow
  icon). Goal card with progress. Chart: growth curve month by month (dashed after today) or the value log, x spaced
  by date, tap / drag tooltips. Value log list with the change per update. "Update value" FAB; edit in the top bar.
- **Sheet**: kind chips (scrolled to the selected kind), name (blank = kind name), **Earns interest** switch →
  amount at start, rate %, months (blank = no end), compounding (Monthly / Quarterly / 6 months / Yearly), start
  date, monthly deposit (RD / SIP) and a live "Worth ₹x today · ₹y on <maturity>" line; otherwise current value.
  Goal and note. Save; Delete (edit only) with an undo snackbar that restores the value log. Delete never depends
  on a swipe.
- Empty state with "Add to vault". Extended FAB "Add to vault" above the pill.
- **Links (D31)**: the hero says how many loans are not counted; a row with linked loans shows "₹x owed". Item
  detail lists linked loans and subscriptions, "Owed" and "Yours after loans", and a **Link** button opening a
  multi-select sheet. Loan detail has a **Count in Vault** switch and a **Vault holding** picker. The default for
  loans without a choice is asked on the last welcome page and sits in Settings.

## 7. Expenses

- **Month list**: month header with total + budget progress; filter chips (categories, methods); sticky day
  headers with day totals; rows with category shape icon, note, method, amount. Swipe left to delete (undo
  snackbar, 5 s); tap to edit in the quick-add sheet.
- **Quick-add sheet** (`skipPartiallyExpanded`): the large amount display at the top (counts as digits are typed),
  custom keypad (digits, `.`, backspace; long-press backspace clears), category chips (recent first), **Paid from**
  chip row (**required**: incomes, default last used, else the first salary; a "+ Add income" chip creates one inline), date chip (Today / Yesterday /
  pick), method chips, optional note, Save. Save closes the sheet and the new row animates
  into the list.
- **Categories**: grouped list, reorder by drag (with move up / down buttons as an alternative), add / edit sheet
  (name, icon grid, tone), archive.
- **Category detail** (`category-{id}`): month total, budget editor, 6-month bars, expense list.

## 8. Insights

Settings gear in the top bar (D20), month switcher, then cards on `surfaceContainerLow`:
1. **Left this month** (or "Over by") as one big number, "of ₹x income", and a rounded split bar EMIs | Spent | Left
   with dot, amount and % for each part.
2. **Will it last the month?** (D24): burn-up chart. Cumulative spend per day (step line, area fill), a dashed
   projection at the daily average to month end, a horizontal dashed budget line (income − EMIs) labelled
   "Budget ₹34K", a hairline at today and a dotted error marker on the run-out day. X labels 1 Dec · Today · 31 Dec.
   Verdict in words ("At ₹1,632 a day, your money runs out on 21 Dec." / "...you end the month with ₹x left.";
   "Too early to project" before day 3). Figures under it: Spent so far · Per day · Month end. Legend: You, At this
   pace, Budget.
3. **Where it went**: donut with rounded, gapped slices and the total spent in the center; top five categories as
   rows with icon, %, amount and a thin bar.
4. **Income vs spend**: six months of paired bars with dashed gridlines labelled with the scale (₹17K, ₹34K); figures under it for the selected month: income, spend + EMIs, kept / short; the selected month is full strength,
   earlier months softer, empty months a faint stub.
5. **EMI load**: semicircle gauge with a tick at 50 % and a plain verdict.

Every chart has a one-sentence `contentDescription`. Pace, Income vs spend and the loan balance line take a tap or a
sideways drag to show an inverse-surface tooltip for the nearest day / month / installment (vertical scroll still
works); tapping the same point again clears it. Donut and split bars already label every value directly. Empty month: one friendly empty card.

## 9. Settings

Appearance (theme `ButtonGroup`, dynamic color switch), Money (currency, budget start day, **Subtract loans in Vault**, D31), **Daily reminder**
(D24: whole-row switch that asks for the notification permission on Android 13+ and stays off if denied, with a
note; reminder time via the system time picker, default 9:00 PM), Data (Export data sheet: Excel or PDF, period This month / 3 / 12 / All, saved through the file picker; export CSV,
backup JSON, restore JSON, erase all data with a typed confirmation), About.

## 10. Global behaviors

- **Scroll state**: each tab keeps its scroll position across tab switches and detail screens (`saveState` /
  `restoreState`). Re-tapping the selected tab scrolls to the top and brings the pill back. Changing the month on
  Expenses or Insights starts the new month at the top. Tab top bars use `pinnedScrollBehavior`, so they tint
  when content scrolls under them.
- **FABs follow the pill**: when the pill compacts on scroll, tab FABs and the snackbar glide down with it
  (same spatial spring); list padding stays at the expanded height so content never jumps.

- Edge-to-edge, insets through the `Scaffold` padding.
- Predictive back on every screen (`android:enableOnBackInvokedCallback="true"`) and sheet dismiss.
- Snackbars for undo; no toasts.
- Haptics: confirm on mark paid, save expense, and long-press actions only.
- Adaptive: on width ≥ 600dp the pill stands upright on the left as a rail (Rewire), and list → detail uses a list-detail pane.
- Accessibility: every icon button has a content description from strings; charts have summaries; amounts are read
  with currency ("2,300 rupees") via `NumberFormat` and not the symbol alone; focus order follows the visual order.

## 11. Emulator test checklist

Run on an API 36 emulator (Pixel 8 profile) in light, dark and dynamic color, at font scale 1.0 and 1.5, and with
animations off:

1. Fresh install → landing → walkthrough → authenticate → Expenses. Leave and return: the app is locked, and after
   unlocking the same screen and open sheet are back. Add salary ₹1,20,000, pay day 1.
2. Add a home loan ₹30,00,000 @ 8.5 % / 240 months linked to salary → EMI ₹26,035; add a no-cost EMI ₹30,000 / 6
   linked to salary → ₹5,000.
3. Salary detail shows 2 linked EMIs and take-home ₹88,965.
4. Add 10 expenses across 5 categories; the Expenses month hero and the Insights donut, month flow and burn-up update; left is correct.
5. Mark an EMI paid from the upcoming EMI strip on Expenses; loan detail shows 1 of 240 paid.
6. Switch months forward and back; future months show expected income.
7. Link and unlink EMIs from both sides (§5a): income detail sheet, loan Paid from sheet, move between two incomes,
   inline add. Delete the salary → loans remain, unlinked, and the unlinked chip appears; undo works for expenses.
8. Export CSV and backup JSON, erase, restore → data identical.
9. Rotate, predictive back on each screen, shared transitions run in both directions.

Screenshots of each screen go to `development/docs/screens/`.
