# Worth — Screens, flows and motion

Screen-by-screen spec. Visual tokens are in [`04-DESIGN-SYSTEM.md`](04-DESIGN-SYSTEM.md), data rules in
[`03-DATA-MODEL.md`](03-DATA-MODEL.md). Every user-visible string goes into `ui/src/main/res/values/strings.xml`
with a feature prefix (`landing_`, `home_`, `income_`, `loan_`, `expense_`, `insights_`, `settings_`, `common_`).
Plurals use `<plurals>`; amounts and dates are format arguments (`%1$s`), never concatenated.

---

## 1. Landing (first run only)

1. The brand mark scales in from 0.6 and morphs `Circle` → `Cookie12Sided`. The "Worth" wordmark fades up.
   Tagline: "Know what your salary is really worth."
2. "Get started" button (filled, large). The mark is a shared element (`worth-mark`) and travels to the
   onboarding pager.
3. Reduced motion: static mark, no morph.

## 2. Onboarding walkthrough

`HorizontalPager`, 3 pages. Each has a morphing `MaterialShapes` illustration container (shapes change as the
pager scrolls, progress tied to `pagerState.currentPageOffsetFraction`):

| Page | Title | Body |
|------|-------|------|
| 1 | Start from your salary | Add your salary once. Worth tracks it every month. |
| 2 | Link every EMI | Attach your loans to the salary that pays them and see your real take-home. |
| 3 | See where it goes | Log spends in two taps and read your month in one chart. |

Skip (text button) and Next / Continue (filled). Back gesture moves to the previous page.

## 3. Setup

- Currency: row showing the current choice (default from locale; INR when the region is IN), tap opens a picker
  sheet with search.
- Name (optional): used in the Home greeting.
- First salary (optional card): name (default "Salary"), monthly amount, pay day. "Skip for now" is allowed.
- Finish sets `onboarded = true` and navigates to Home. The mark travels to the Home top bar.

## 4. Home

Top to bottom:
1. **Top bar**: mark (opens drawer; menu glyph morphs as in Findex), greeting, month switcher pill
   (`‹ Nov 2026 ›`). Tapping the month opens the month picker sheet.
2. **Hero card** (`month-hero`, `extraLargeIncreased`, `surfaceContainerHigh`): "Left this month" as a large
   amount that counts up. Three tiles below: Income, EMIs, Spent (each with icon + sign). A wavy progress shows
   how much of income is used. Negative left shows "Over by ₹x" with a warning icon.
3. **Month flow**: waterfall card. Tap opens Insights.
4. **Upcoming EMIs**: `LazyRow` of loan chips (name, amount, "in 3 days" / "overdue 2 days"). Tap → loan
   detail (`loan-{id}`). Long press → mark paid with a haptic and a check morph.
5. **Where it went**: donut + legend (top 4 + Other). Tap a slice → expenses filtered by that category.
6. **Recent**: last 5 expenses as a grouped list. "See all" → Expenses.
7. **Salaries**: small cards per salary with take-home after linked EMIs (`income-{id}`).

FAB menu: Add expense (opens the quick-add sheet), Add income (sheet), Add loan (screen, `add-loan` transform).

Empty states: no income → card "Add your salary to see what is left"; no expenses → donut replaced by a friendly
empty card with an add button.

## 5. Income

- **List**: header card with total expected monthly income. Grouped rows: icon, name, type, amount, "pays 3 EMIs".
- **Detail** (`income-{id}` container transform): headline take-home amount (`amount-{id}` shared element),
  breakdown (salary − EMIs = take-home) as a mini waterfall, **Linked EMIs** section (rows → loan detail),
  "Link EMIs" tonal button → sheet, received history by month with a "Mark this month received" button
  (pre-filled with the expected amount, editable).
- **Link EMIs sheet** (`skipPartiallyExpanded`): multi-select list of active loans with checkboxes (shape morph on
  check). A loan already linked to another salary shows "Linked to Freelance" and moves on selection. Save
  applies all changes in one transaction.
- **Add / edit income**: sheet with name, type chips, amount, recurrence segmented button, pay day, start date.

## 6. Loans

- **List**: header with total outstanding and total monthly EMI. Tabs: Active / Closed. Row: shaped icon, name,
  lender, EMI, "18 of 60 paid" + thin wavy progress.
- **Add loan** (full screen): type chips, name, lender, principal, rate (%), tenure with a months/years segmented
  button, first EMI date, EMI day, link to salary (dropdown). The **live preview card** shows EMI, total
  interest, total payable and payoff month, animating on each change. "Use bank's EMI" switch reveals an
  override field. Validation errors sit under each field.
- **Detail** (`loan-{id}`): large outstanding amount, payoff progress, principal vs interest donut, balance line
  chart, next-due card with a "Mark paid" split button, the schedule as a lazy list (month, EMI, principal,
  interest, balance, state chip), overflow: edit, link salary, close loan, delete.

## 7. Expenses

- **Month list**: month header with total + budget progress; filter chips (categories, methods); sticky day
  headers with day totals; rows with category shape icon, note, method, amount. Swipe left to delete (undo
  snackbar, 5 s); tap to edit in the quick-add sheet.
- **Quick-add sheet** (`skipPartiallyExpanded`): the large amount display at the top (counts as digits are typed),
  custom keypad (digits, `.`, backspace; long-press backspace clears), category chips (recent first), date chip
  (Today / Yesterday / pick), method chips, optional note, Save. Save closes the sheet and the new row animates
  into the list.
- **Categories**: grouped list, reorder by drag (with move up / down buttons as an alternative), add / edit sheet
  (name, icon grid, tone), archive.
- **Category detail** (`category-{id}`): month total, budget editor, 6-month bars, expense list.

## 8. Insights

Tabs: Month · 6 months · 12 months. Cards: waterfall (Month), income vs spend bars, spend trend line, category
donut, EMI-to-income ratio gauge with a sentence ("EMIs take 38 % of your income. Many lenders prefer under 50 %.").
Each card has "View as table".

## 9. Settings

Appearance (theme `ButtonGroup`, dynamic color switch), Money (currency, budget start day), Data (export CSV,
backup JSON, restore JSON, erase all data with a typed confirmation), About.

## 10. Global behaviors

- Edge-to-edge, insets through the `Scaffold` padding.
- Predictive back on every screen (`android:enableOnBackInvokedCallback="true"`), drawer close and sheet dismiss.
- Snackbars for undo; no toasts.
- Haptics: confirm on mark paid, save expense, and long-press actions only.
- Adaptive: on width ≥ 600dp, Home uses two columns, and list → detail uses a list-detail pane.
- Accessibility: every icon button has a content description from strings; charts have summaries; amounts are read
  with currency ("2,300 rupees") via `NumberFormat` and not the symbol alone; focus order follows the visual order.

## 11. Emulator test checklist

Run on an API 36 emulator (Pixel 8 profile) in light, dark and dynamic color, at font scale 1.0 and 1.5, and with
animations off:

1. Fresh install → landing → onboarding → setup with salary ₹1,20,000, pay day 1.
2. Add a home loan ₹30,00,000 @ 8.5 % / 240 months linked to salary → EMI ₹26,035; add a no-cost EMI ₹30,000 / 6
   linked to salary → ₹5,000.
3. Salary detail shows 2 linked EMIs and take-home ₹88,965.
4. Add 10 expenses across 5 categories; Home donut and waterfall update; left is correct.
5. Mark an EMI paid from the Home strip; loan detail shows 1 of 240 paid.
6. Switch months forward and back; future months show expected income.
7. Delete the salary → loans remain, unlinked; undo works for expenses.
8. Export CSV and backup JSON, erase, restore → data identical.
9. Rotate, predictive back on each screen, shared transitions run in both directions.

Screenshots of each screen go to `development/docs/screens/`.
