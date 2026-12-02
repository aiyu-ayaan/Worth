# Worth — Data model and money rules

All records live in Room (`worth.db`, module `:core`). DataStore holds settings only. This file is the contract for
the money math; unit tests in `:core` must cover every rule marked **(test)**.

---

## 1. Money representation

- Amounts are `Long` **minor units** (paise for INR, cents for USD). Never `Double` or `Float` for stored money.
- Rates are `Int` **basis points** per year (10.50 % = `1050`).
- Dates are `java.time.LocalDate` stored as `epochDay: Long`. Months are `MonthKey(year, month)` stored as
  `Int yyyymm` (e.g. `202611`).
- Currency is one ISO 4217 code in settings (default `INR`). Display uses `android.icu.text.NumberFormat`
  with the device locale, so INR shows Indian grouping (`₹1,00,000`). Fraction digits come from
  `Currency.defaultFractionDigits`; the app shows whole units on summary cards and full precision in detail.

## 2. Entities

```mermaid
erDiagram
    INCOME_SOURCE ||--o{ INCOME_ENTRY : "received as"
    INCOME_SOURCE |o--o{ LOAN : "pays EMIs of (linkedIncomeId)"
    LOAN ||--o{ EMI_PAYMENT : "has"
    INCOME_SOURCE |o--o{ EXPENSE : "pays (incomeId)"
    CATEGORY ||--o{ EXPENSE : "groups"
    CATEGORY ||--o| BUDGET : "limited by"
    VAULT_ITEM ||--o{ VAULT_VALUE : "value log"
    INCOME_SOURCE ||--o{ INCOME_OVERRIDE : "amount for one month"
    INCOME_SOURCE |o--o{ SUBSCRIPTION : "pays"
    VAULT_ITEM |o--o{ LOAN : "tied to (vaultItemId)"
    VAULT_ITEM |o--o{ SUBSCRIPTION : "listed on (vaultItemId)"
```

| Table | Columns | Notes |
|-------|---------|-------|
| `income_source` | `id`, `name`, `type` (SALARY, FREELANCE, RENTAL, INTEREST, OTHER), `amountMinor`, `recurrence` (MONTHLY, ONE_TIME), `payDay` (1–31), `startEpochDay`, `endEpochDay?`, `toneKey`, `archived`, `createdAt`, `extraMinor` (0), `extraEveryMonths` (0 = none), `extraStartMonth?` (yyyymm) | Expected income. Extra columns (v3) model regular variable pay, e.g. ₹6,000 every 3 months. |
| `income_override` | PK (`sourceId` → income_source CASCADE, `month` yyyymm), `amountMinor` | Hand-set expected amount for one month (v3); wins over amount + extra. |
| `income_entry` | `id`, `sourceId?` → income_source (SET NULL), `amountMinor`, `receivedEpochDay`, `month` (yyyymm), `note` | Actual money received. One-off income has `sourceId = null` or a ONE_TIME source. |
| `loan` | `id`, `name`, `lender`, `type` (HOME, VEHICLE, PERSONAL, EDUCATION, CONSUMER, GOLD, CREDIT_CARD, OTHER), `principalMinor`, `annualRateBps`, `rateType` (REDUCING default, or FLAT; v5), `tenureMonths`, `firstEmiEpochDay`, `emiDay` (1–31), `emiMinor`, `emiOverridden`, `linkedIncomeId?` → income_source (**SET NULL**), `paidBefore` (installments paid before tracking; Add loan defaults it to the dues already past), `autoDebit` (default true: an installment counts as paid on its due date), `closedEpochDay?`, `toneKey`, `createdAt`; v4: `inVault?`, `vaultItemId?` → vault_item (**SET NULL**) | **Linking:** many loans may point to one salary. That is the "salary with multiple EMIs" feature. `inVault` null = follow the `loansInVault` setting (D31). |
| `subscription` | `id`, `name`, `amountMinor`, `everyMonths` (1, 3, 6, 12), `startEpochDay` (first charge), `linkedIncomeId?` → income_source (SET NULL), `vaultItemId?` → vault_item (SET NULL), `cancelledEpochDay?`, `toneKey`, `createdAt`, `kind` (SUBSCRIPTION, RENT_HOME, RENT_SHOP, OTHER; v6) | Recurring charges (D32), added in v4. Rents and other fixed costs share the table (D36); a rent must be linked to an income when one exists. Charges are computed, never stored. |
| `emi_payment` | `id`, `loanId` → loan (**CASCADE**), `installmentNo` (1..n), `paidEpochDay`, `amountMinor`, unique(`loanId`, `installmentNo`) | Only paid installments are stored. The schedule itself is computed, never stored. |
| `category` | `id`, `name`, `iconKey`, `toneKey`, `sortOrder`, `archived`, `isDefault` | Seeded on first launch from string resources passed in by `:ui`. |
| `expense` | `id`, `amountMinor`, `categoryId` → category (**RESTRICT**; archive instead of delete), `spentEpochDay`, `month` (yyyymm), `method` (CASH, UPI, CARD, BANK, OTHER), `incomeId?` → income_source (**SET NULL**), `note`, `createdAt` | Index on (`month`, `spentEpochDay`), `categoryId`, `incomeId`. `incomeId` = "paid from"; default is the last used income, else the first salary. |
| `budget` | `categoryId` (PK) → category (CASCADE), `monthlyLimitMinor` | Same limit every month (MVP). |
| `vault_item` | `id`, `name`, `type` (SAVINGS, DEPOSIT, INVESTMENT, RETIREMENT, GOLD, CASH, PROPERTY, OTHER), `amountMinor`, `note`, `toneKey`, `updatedAt`, `createdAt`; v3: `goalMinor?`, `rateBps?`, `compounding?` (MONTHLY, QUARTERLY, HALF_YEARLY, YEARLY), `startEpochDay?`, `maturityEpochDay?`, `monthlyDepositMinor` (0) | Things the user owns (D23). Without a rate, `amountMinor` is the current value typed by the user. With a rate (D25), `amountMinor` is the lump sum on the start date and the value is computed (§4e). Table added in v2. |
| `vault_value` | `id`, `itemId` → vault_item (CASCADE), `epochDay`, `amountMinor`; unique (`itemId`, `epochDay`) REPLACE | Value log of hand-valued items: a row when the value changes, one per day. v3 migration backfills one row per existing item. Undo of a delete restores the log. |

Delete rules:
- Delete an income source: its loans and expenses keep existing and lose the link (`linkedIncomeId` / `incomeId = null`). Its entries keep
  existing with `sourceId = null`. The UI warns how many EMIs will be unlinked. **(test)**
- Delete a vault item: its loans and subscriptions lose the link; undo restores the links with the item.
- Delete a loan: its `emi_payment` rows are deleted (cascade). The UI confirms with an undo snackbar.
- Categories with expenses cannot be deleted, only archived. Archived categories still show in history.

## 3. EMI math (`EmiCalculator`)

Monthly rate `r = annualRateBps / 10000 / 12`, tenure `n` months, principal `P` (minor units).
Computed in `BigDecimal` with `MathContext.DECIMAL128`, rounded once at the end.

- `r > 0`: `EMI = P · r · (1+r)^n / ((1+r)^n − 1)`, rounded **HALF_UP to the whole currency unit**
  (₹, not paise), because Indian lenders quote whole-rupee EMIs. **(test)** e.g. P = ₹10,00,000, 10 %, 240 months
  → ₹9,650.
- `r = 0` (no-cost EMI): `EMI = floor(P / n)` to the whole unit; the **last installment absorbs the remainder**
  so the sum equals `P` exactly. **(test)** e.g. ₹10,000 / 3 → 3,333 + 3,333 + 3,334.
- If the user overrides the EMI (`emiOverridden = true`), the schedule uses the overridden value.
- Validation: `P > 0`, `0 ≤ rate ≤ 60 %`, `1 ≤ n ≤ 480`. Reject an override smaller than the first month's
  interest (the loan would never close). **(test)**

### Working out the amount or the tenure
**Flat rate (v5).** `rateType = FLAT` charges interest on the full amount for the whole term: `EMI = (P + P·rate·n/12) / n`,
rounded HALF_UP to the whole unit; the schedule books the same interest every month (total interest / n) and the last row
absorbs the remainder. **(test)** Banks such as Axis quote only the EMI, so the form also works the **rate** out of
amount, EMI and tenure (`EmiCalculator.rateFor`, bisection over 0-60 %, closest basis point; no answer when EMI × n is
below the amount or the rate would pass 60 %). **(test)** Both methods are shown side by side
(`EmiCalculator.equivalentRate`): 12 % flat over 12 months is about 21.5 % reducing. **(test)**

The form takes any two of EMI, loan amount and tenure (the rate is always entered).
- Amount from EMI: `P = EMI · ((1+r)^n − 1) / (r · (1+r)^n)`, rounded HALF_UP to the whole unit; `r = 0` gives
  `EMI · n`. **(test)**
- Tenure from EMI: the fewest months whose standard EMI is at most the typed one, so the last installment absorbs
  the difference. No answer when the EMI does not exceed the first month's interest or needs over 480 months.
  **(test)**
- A typed EMI that differs from the formula is stored as an override (`emiOverridden`).

### Amortization schedule
For `k = 1..n`: `interest_k = round_half_up(balance · r)` (minor units), `principal_k = EMI − interest_k`,
`balance -= principal_k`. The **last row** pays the remaining balance plus its interest, so the final balance is
exactly 0. **(test)** Sum of principal parts equals `P`. **(test)**

### Due dates
Installment `k` is due in month `firstEmiMonth + (k − 1)` on `emiDay`, **clamped to the last day of that month**
(EMI day 31 → 28/29 February, 30 April). **(test)** The same clamp applies to income `payDay`. **(test)**

### Loan status
- An installment is PAID when `number ≤ paidBefore`, or it has an `emi_payment` row, or `autoDebit` and its due date ≤ today. **(test)**
- `paidCount` = installments in state PAID. `outstanding` = schedule balance after the highest paid installment.
- Installment state: PAID, DUE (due date this month, not paid), OVERDUE (due date < today, not paid),
  UPCOMING.
- A loan is closed when the user closes it or when every installment is paid (auto-close sets
  `closedEpochDay`).

## 4. Month summary (`MonthSummary`)

For a month `M`:

| Field | Rule |
|-------|------|
| `incomeReceived` | Sum of `income_entry` in `M`. |
| `incomeExpected` | Sum of active MONTHLY sources whose start ≤ end of `M` and end (if any) ≥ start of `M`, plus ONE_TIME sources dated in `M`. |
| `income` (shown) | `incomeReceived` if any entry exists in `M`, otherwise `incomeExpected` (labeled "expected"). Past months with no entries show 0 received and the expected figure in muted text. **(test)** |
| `emiDue` | Sum of EMIs of every active loan with an installment due in `M`. |
| `emiPaid` | Sum of `emi_payment.amountMinor` whose installment is due in `M`. |
| `spent` | Sum of `expense` in `M`. |
| `subscriptions` | Sum of subscription charges falling in `M` (§4f). `committed = emiDue + subscriptions`. |
| `left` | `income − committed − spent`. Can be negative; shown with a minus sign, error tone and a warning icon (never color alone). **(test)** |
| `byCategory` | Spent per category, sorted descending; donut groups everything after the top 4 into "Other". |
| `upcoming` | Unpaid installments due from today through today + 7 days, overdue first. |

Per-salary take-home: `salary.amountMinor − Σ emiMinor of active loans with linkedIncomeId = salary.id − Σ (amountMinor / everyMonths) of its running subscriptions`. **(test)**

Month flow order (stacked bar and labelled rows): `income` → `−committed` → `−spent` → `left`.

`safeToSpendPerDay` (Expenses hero) = `max(left, 0) / daysLeftInMonth` where `daysLeftInMonth` counts today; for a
past month it is not shown. **(test)**

## 4a. Pay cycle per income (`IncomeCycle`)

An income with `payDay = d` has cycles `[payday_k, payday_{k+1} − 1 day]`, paydays clamped to the month's last day.
The current cycle is the one containing today. **(test)** e.g. payDay 31: 31 Jan–27 Feb, 28 Feb–30 Mar.

| Field | Rule |
|-------|------|
| `credited` | Sum of `income_entry` of this source received inside the cycle. `null` when nothing is marked received yet. |
| `expected` | `income_source.amountMinor`. |
| `base` | `credited ?: expected` (shown as "expected" when not credited). |
| `emis` | Linked active loans with an installment due inside the cycle: name, amount, due date, state. |
| `emiTotal` | Sum of those installments. |
| `spent` | Sum of expenses with `incomeId = source.id` inside the cycle. |
| `subscriptions` | Charges in the cycle of subscriptions this income pays. |
| `left` | `base − emiTotal − subscriptions − spent`. **(test)** |
| `safeToSpendPerDay` | `max(left, 0) / daysLeftInCycle` (counts today). **(test)** |
| `usedFraction` / `timeFraction` | `(emiTotal + subscriptions + spent) / base` and `daysElapsed / cycleLength`; the pace warning shows when used − time > 0.15. **(test)** |

## 4b. Net worth (`NetWorth`)

| Field | Rule |
|-------|------|
| `assets` | Sum of `vault_item.amountMinor`. |
| `debt` | Sum of `LoanStatus.outstanding` over loans that are not closed **and counted**: `loan.inVault ?: settings.loansInVault`. **(test)** |
| `excluded` | Open loans left out, shown under the figure. |
| `net` | `assets − debt` (may be negative). **(test)** |

## 4c. Spending control (`TodayBudget`, `SpendForecast`, streak) — D24

| Rule | Definition |
|------|------------|
| `allowance` (today's limit) | `max(left + spentToday, 0) / daysLeft` (days left counts today). Fixed for the day: spending today lowers only `leftToday = allowance − spentToday`. **(test)** |
| `tomorrowAllowance` | `max(left, 0) / (daysLeft − 1)`; null on the last day. Shown when today is over, so the cost of overspending is visible. **(test)** |
| `dailyAverage`, `projected` | `spentSoFar / daysElapsed`; `spentSoFar + dailyAverage × daysRemaining`. `reliable` only from day 3. **(test)** |
| `runsOutDay` | Budget = income − EMIs. Already crossed: the day the running total reached it; else `today + ceil((budget − spent) / average)` when the projection exceeds the budget; else null. **(test)** |
| Afford check | `affordCheck(amount, left, spentToday, daysLeft)`: within today's limit / over today (shows tomorrow's new limit) / more than the month has left; `daysOfLimit = amount / today's allowance`. **(test)** |
| Streak | Days in a row, ending yesterday, with spend ≤ `budget / daysInMonth`. **(test)** |

## 4d. Variable income

| Rule | Definition |
|------|------------|
| `extraIn(month)` | `extraMinor` when `extraEveryMonths > 0`, month ≥ `extraStartMonth` and the month gap is a multiple of `extraEveryMonths`; else 0. **(test)** |
| `expectedIn(month)` | `income_override` for that month if set, else `amountMinor + extraIn(month)`. Used by the month summary and by pay cycles (a cycle belongs to the month its payday falls in). **(test)** |

## 4e. Vault growth (D25)

| Rule | Definition |
|------|------------|
| Value on a date | Lump sum from `startEpochDay` + each `monthlyDepositMinor` from its monthly anniversary, each grown `(1 + r/m)^periods` for whole compounding periods then simple interest `r × days / 365` for the rest; stops at `maturityEpochDay`. **(test)** |
| Invested | Lump sum + deposits made so far; interest earned = value − invested. **(test)** |
| Net worth | Uses value on today for every item. |

## 4f. Subscriptions (D32)

| Rule | Definition |
|------|------------|
| Charge dates | `start + k × everyMonths` months for `k ≥ 0`, each counted from the start (day 31 clamps to short months without drifting); none after `cancelledEpochDay`. **(test)** |
| Next charge | First charge date on or after today; none once cancelled. **(test)** |
| Monthly cost | `amountMinor / everyMonths` (list total and take-home). |
| Money left | Each charge reduces the month and the paying income's cycle by its full amount, so it must not also be logged as an expense. **(test)** |

## 5. Settings (DataStore)

`onboarded: Boolean`, `currencyCode: String`, `displayName: String`, `themeMode: SYSTEM|LIGHT|DARK`,
`dynamicColor: Boolean`, `budgetStartDay: Int (1)`, `loansInVault: Boolean (true)`. Nothing else goes into DataStore.

## 6. Backup and export

- Excel / PDF report (D37): `buildExportReport(ledger, from, to, ...)` in `core/export/` reuses `monthSummary`, `loanStatus` and the vault functions; no new math. Sheets: Summary (formulas, best/weakest month), Categories (category x month), Loans, Subscriptions, Vault, then one sheet per month. The PDF has a cover with charts, then one section per month. Money is written as numbers from minor units, never `Double`.

- CSV: one file per table type, UTF-8, ISO dates, amounts in major units with `.` decimal point.
- JSON backup: `{ "schema": 1, "exportedAt": ..., "incomeSources": [...], ... }`. Restore replaces all data after a
  confirmation dialog, inside one Room transaction. Restore validates the schema version and every foreign key
  before writing; a bad file changes nothing. **(test)**
- Files are written through the Storage Access Framework (`CreateDocument` / `OpenDocument`); no storage
  permission.
