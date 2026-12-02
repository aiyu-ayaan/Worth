# Worth — Product

Worth is an offline Android app that answers one question every month: **"After my salary pays my EMIs and my
spending, how much is left?"** It tracks income (salary first), loans and their EMIs, and day-to-day expenses, and
shows the money flow with clear charts.

Status: design phase. No code yet. Task list: [`../TODO.md`](../TODO.md).

---

## 1. Who it is for

A salaried person in India (first target), paid once a month, with one or more running EMIs (home loan, car loan,
personal loan, no-cost EMI on a phone) who wants to see what is really free to spend.

### The person we design for

Someone whose salary "disappears": it lands on payday, EMIs auto-debit, small UPI spends add up, and by the 20th
there is nothing left and no idea where it went. They are not lazy; they lack a simple, honest picture. Worth must
give that picture in one glance and nudge, never shame.

Design principles that follow:
1. **One number first: "Safe to spend today".** Money left after EMIs and spending, divided by days to the next
   payday. Everything else is detail.
2. **EMIs are reserved first.** On payday the linked EMIs are shown as committed money, not as money you have.
3. **Every rupee has a source.** Each expense is paid from an income (default: the main salary), each EMI is paid
   from an income. So each salary shows credited → EMIs → spent → left.
4. **Pace, not just totals.** "You have used 70 % of your salary and 15 days are left" warns early.
5. **Kind copy.** "Over by ₹2,300" with a plan, never red-only or blaming.

## 2. Core ideas

| Idea | What it means in the app |
|------|--------------------------|
| **Salary is the anchor** | A month starts from income. Each salary (income source) can have **many EMIs linked** to it, so the user sees "Salary ₹1,20,000 → EMIs ₹48,500 → take-home ₹71,500". |
| **Loan = EMI plan** | Every EMI belongs to a loan. A no-cost EMI is a loan at 0 %. The app computes the EMI, the amortization schedule, interest paid and payoff date. |
| **Everything links** | Income ← EMIs (loan paid from income) and income ← expenses (expense paid from income). Income detail shows the actual salary credited to the account, the EMIs it pays, what was spent from it, and what is left until the next payday. |
| **Month view** | Everything is grouped by calendar month: income received, EMIs due/paid, expenses by category, money left. |
| **Charts that explain** | Labelled stacked bar (salary → EMIs → expenses → left), burn-up "will it last" forecast, donut (category split), bars (income vs spend per month), line (loan balance payoff). |
| **Built for overspenders** (D24) | A daily limit fixed for the day, the cost of going over (tomorrow's lower limit), the date the money runs out at this pace, and a streak of days under the limit. |
| **Vault** (D23) | Savings, deposits, investments, gold, cash and property at current value; net worth = vault − loans owed. |
| **Offline and private** | No account, no network, no analytics. Data stays in an on-device Room database. Export and backup are user-initiated files. |

## 3. MVP features

### Landing and onboarding
- Animated landing (the "Keep" mark in a morphing `MaterialShapes` backdrop), four-page animated walkthrough of why
  the app is needed (D29).
- Setup (planned): currency (default INR, picker for others), optional display name, first salary (skippable).
- Shown only on first run.

### App lock (D28)
- Opens only for the phone's owner: fingerprint, falling back to the phone pattern / PIN / password. Locks again every
  time the app leaves the screen.
- A phone without a screen lock shows how to set one up and nothing else.
- Hidden from screenshots, screen recordings and the Recents preview.

### Navigation
- Floating pill bottom navigation (Rewire style) with four tabs: **Income · Loans · Expenses · Insights**.
  No Home tab and no extra dashboard screen. The app opens on **Expenses**. Settings is a gear on every tab's top bar.

### Month summary (top of the Expenses tab)
- Month switcher (previous/next, tap opens a month picker sheet).
- Hero card: income, EMIs, spent, **left**; wavy progress for "month used".
- Upcoming EMIs strip (next 7 days, overdue first), with mark paid.
- FAB menu: Add expense, Add income, Add loan.
- The month flow (income → EMIs → spent → left), the "will it last" burn-up and the category donut live in **Insights**.

### Income
- Income sources: Salary, Freelance, Rental, Interest, Other. Recurring monthly or one-time.
- **Income detail** (per pay cycle, payday to the day before the next payday):
  - **Credited to account**: the actual amount received this cycle (from "Mark received"), next to the expected
    amount; a difference is shown ("₹2,000 less than usual").
  - **EMIs reserved**: every linked EMI with due date and paid / due / overdue state, and the total.
  - **Spent from this salary**: expenses paid from this income this cycle, by category.
  - **Left** and **Safe to spend per day** until the next payday, plus a pace line ("70 % used, 15 days left").
  - Salary flow: stacked bar + labelled rows (income → EMIs → spent → left, with % of income). History of past cycles.
- Link / unlink EMIs through a bottom sheet (multi-select list of loans).
- Linking works from both sides: from the income (Link EMIs sheet) and from the loan (Paid from sheet), with
  inline add of the missing side, a first-run prompt and an unlinked-EMIs chip. Full flow:
  [`05-SCREENS-AND-MOTION.md`](05-SCREENS-AND-MOTION.md) §5a.
- Mark this month's salary as received (amount can differ from expected, e.g. bonus or deduction).

### Loans and EMIs
- Loan types: Home, Vehicle, Personal, Education, Consumer (no-cost EMI), Gold, Credit card EMI, Other.
- Add loan: principal, annual rate, tenure (months or years), start date, EMI day, optional linked salary.
  Live EMI preview while typing; EMI can be overridden when the bank's figure differs by rounding.
- Loan detail: payoff progress, principal vs interest donut, balance line chart, amortization schedule,
  mark installment paid / unpaid, close loan.
- Loans list: active and closed, total outstanding, total monthly EMI.

### Expenses
- Quick-add bottom sheet: amount keypad first, category chips, **paid from** income chip (default: last used, else the
  main salary), date, payment method, note.
- Month list grouped by day with day totals; swipe or long-press for edit / delete with undo snackbar.
- Filters: category, payment method, search note.
- Categories: seeded defaults (Food, Groceries, Transport, Fuel, Rent, Bills & utilities, Shopping, Health,
  Education, Entertainment, Travel, Gifts, Personal care, Other); user can add, rename, re-icon, archive.
- Monthly budget per category (optional) with progress and over-budget warning.

### Insights
- Month and 6/12-month ranges.
- Income vs spend bars, spend trend line, category donut, EMI-to-income ratio (with a plain-language hint,
  e.g. "EMIs use 40 % of your salary").
- Every chart has a text summary and an accessible table fallback.

### Settings
- Theme (system / light / dark), dynamic color toggle, currency, first day of month for budgets (default 1).
- Export a month-wise Excel (.xlsx) or PDF report of all data (done, D37). Export CSV (expenses, income, loans) and JSON backup / restore through the system file picker.
- About, version, licenses.

## 4. Post-MVP (not now)

- Loan prepayment / part-payment and rate change events.
- Recurring bills with variable amounts (rent, utilities) as auto-expenses. Fixed subscriptions are in (D32).
- Bank SMS / notification parsing.
- Home-screen widget, quick-settings tile, app shortcuts.
- Translations beyond English (strings are ready for it).
- Cloud sync, multi-user, shared wallets.
- Savings goals and value history (holdings themselves are in: Vault, D23).

## 5. Non-goals

- No bank account linking, no network access at all in MVP (no `INTERNET` permission).
- No ads, analytics or crash SDKs.
- Not an accounting tool: single user, single currency per install (currency can be changed, amounts are not
  converted).

## 6. Open sign-offs

Tracked in [`06-DECISIONS.md`](06-DECISIONS.md) §Open.
