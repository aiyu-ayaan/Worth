# Worth — Decisions

Each decision has an id. Change a decision by adding a new entry that supersedes it; do not rewrite history.

| ID | Decision | Why |
|----|----------|-----|
| D1 | Native Android, Kotlin, Compose, `androidx.compose.material3` `1.5.0-alpha26` (Expressive APIs) | Same stack and version as Findex and Clavis, which already compile with it. |
| D2 | Modules `:app`, `:core`, `:ui`; **all strings in `:ui`** | Findex layout; one place for translations later. |
| D3 | Package `com.aiyu.worth` | Matches sibling naming (`com.aiyu.findex`, `com.aiyu.clavis`). |
| D4 | Room for all records, DataStore for settings only | Findex rule; records need queries, relations and transactions. |
| D5 | Money as `Long` minor units, rates as basis points, `BigDecimal` only inside math | Avoids floating-point drift; exact sums. |
| D6 | EMI rounded HALF_UP to whole currency unit; last installment absorbs remainder | Matches how Indian lenders quote EMIs; schedule always closes at 0. |
| D7 | Schedule computed, only paid installments stored | No stale rows when loan terms are edited. |
| D8 | Salary ↔ EMI link is `loan.linkedIncomeId` (many loans → one income, nullable, SET NULL on delete) | Simplest model for "a salary with multiple EMIs"; one loan is paid from one income. |
| D9 | ~~Navigation: PushDrawer + Home hub + FAB menu~~ **Superseded by D19.** | The siblings use no bottom bar: Findex uses `PushDrawer`, Clavis uses `FloatingActionButtonMenu`. The user asked for the same UI. Home section cards also give natural shared-element entry points. |
| D10 | Bottom sheets: `skipPartiallyExpanded = true` for forms (Clavis), default for pickers (Findex) | Both sibling patterns, each where it fits. |
| D11 | Charts drawn with Compose `Canvas`, no chart library | Full control over theme tones, motion and accessibility; small APK; no extra dependency. |
| D12 | ~~No `INTERNET` permission in MVP~~ **Amended by D26.** | Finance data stays on device; nothing to update yet. A GitHub updater like Clavis D24 can be added later with a new decision. |
| D13 | Default currency **INR on every device** (revised: was locale-based, which showed $ on non-Indian locales); change it in Settings → Currency; no conversion | First target user is in India; multi-currency is out of scope. |
| D14 | Seed color indigo `#4F46E5`, tertiary amber; dynamic color default on | Trust tone for finance; distinct from Findex teal on the launcher. |
| D15 | `ui-ux-pro-max` glassmorphism / custom font suggestions rejected | Conflict with MD3 tonal surfaces and with the sibling look. |
| D16 | Navigation Compose type-safe routes + one `SharedTransitionLayout` around the `NavHost` | Same as Clavis; enables container transforms between any two destinations. |
| D17 | Commits `scope(Change) : Message`, no co-author trailer | Same convention as the siblings. |
| D18 | `android:allowBackup="false"` | Finance data leaves the device only through the user's own JSON backup (M9), never silently through cloud auto-backup. |
| D19 | Navigation: **floating pill bottom bar** (Rewire `FloatingNavBar`) with four tabs Income · Loans · Expenses · Insights (**amended by D23**: Vault is a fifth tab); **no Home tab or dashboard screen**; app opens on Expenses; Settings is a gear on the Insights top bar (D20); month summary sits at the top of Expenses, month flow and donut in Insights | Owner asked for bottom navigation like `../Rewire` and for no extra Home screen. Rewire's pill keeps five-or-fewer tabs readable at 360dp and hides on scroll. Supersedes D9. |
| D20 | Settings only from a gear on the **Insights** top bar | Owner request; other tabs keep their top bars clean. |
| D21 | Expenses link to an income (`expense.incomeId`, SET NULL); **Paid from is mandatory in the UI** (default: last used income, user can pick another or add one inline); income detail works per **pay cycle** (payday to payday), the global summary per calendar month | Lets each salary show credited → EMIs → spent → left; a pay cycle matches how a salaried person actually runs out of money. |
| D22 | Headline metric is **Safe to spend per day** | Designed for a user who loses track of money: one honest number beats totals. |
| D23 | **Vault** tab (5th pill tab, after Loans): savings, deposits, investments, retirement, gold, cash, property and other holdings at their current value; shows vault total and **net worth** = vault − outstanding on open loans. Value is edited in place, no history or goals yet. Schema v2 via Room `AutoMigration` (never destructive) | Owner asked for a place to list savings and other holdings; pulls "savings and investments" forward from post-MVP. Net worth makes loans and savings readable as one number. |
| D24 | Built for a user **with no control over spending**: the Expenses hero leads with a **daily limit fixed for the day** ("Left for today"), overspending shows its cost (tomorrow's lower limit), a month-end **run-out date** at the current pace, and a **streak** of days under the limit. Insights gets a burn-up chart with projection. Supersedes the "Safe to spend today" headline of D22 on Expenses for the current month | Owner: the app is for someone whose biggest problem is uncontrolled spending. A number that moves while you spend invites "just a bit more"; a fixed limit, a visible consequence and a date the money runs out are the levers that change behavior. |
| D25 | Schema v3: vault items can **earn interest** (rate, compounding, start, maturity, monthly deposit for RD / SIP-style saving), keep a **value log** and a **goal**; incomes get **regular extra pay** (amount every N months from a month) and a **per-month override**. All additive Room `AutoMigration` 2 → 3 with a backfill of the value log | Owner asked for FD interest and recurring deposits, and for a salary that pays extra every 3 months plus a way to edit this month's salary. Computing growth from terms beats asking the user to retype an FD value every month. |
| D26 | Amends D12: permit `INTERNET` and `REQUEST_INSTALL_PACKAGES` strictly for unauthenticated GitHub profile fetch (About screen) and GitHub Releases self-updater (`aiyu-ayaan/Worth`, `PackageInstaller` session with `UpdateInstallReceiver`). Finance data stays strictly offline on-device; still no analytics, ads, or crash SDKs | Matches D12's planned exception and the sibling Rewire updater; lets direct-APK installs stay up to date across Stable/Beta/Alpha channels without a store or backend. |
| D27 | Logo: **Keep**, a coin settling into a cupped pocket (what you keep from each pay), replacing the placeholder W on a scalloped coin. Launcher: pale pocket `#E2DFFF` and amber coin `#FFB77D` on indigo `#424178`; splash follows light/dark (primary pocket, tertiary coin) and animates part by part on API 31+ | Chosen by the owner (2026-12-01) from three concepts (`development/brand/logo/`). Sibling of Clavis's Sleeve (an item held in a container), no rupee, arrow, piggy bank or shield clichés, and it holds at 16 px. A trademark search is still to do. |
| D28 | **App lock is in MVP and always on**: fingerprint (class 3; class 2 or 3 on Android 9–10) with the phone pattern / PIN / password as fallback, on every cold start and every return from background; a phone without a screen lock cannot open the app; `FLAG_SECURE` on the window. While locked the shell is **removed** from the composition (not covered), so no sheet or dialog stays on top. It is a UI gate: the Room database is not encrypted beyond Android app-private storage. Answers O4 and amends O3 | Owner: the app holds salary data and nobody else may use it. |
| D29 | The welcome flow is a landing plus a **four-page "why you need Worth" walkthrough** (salary vanishing, EMIs first, daily limit, privacy), drawn in Compose with theme colors, outside the `NavHost`, shown once to every install. Currency / name / first-salary setup is still planned | Owner asked for a proper animated welcome screen explaining why the app is needed. |

## Open (need the owner's sign-off; defaults applied until answered)

| ID | Question | Default used now |
|----|----------|------------------|
| O1 | ~~Default currency~~ Answered: INR default, changeable in Settings (D13). | — |
| O2 | The request said "create a book with proper animation". Was this the landing/onboarding flow, or a separate "book" feature (for example a ledger / passbook view)? | Treated as the animated landing + onboarding walkthrough. No separate book feature is planned until confirmed. |
| O3 | MVP leaves out cloud sync, SMS parsing, multi-user, app lock. OK? | Amended by D28: app lock is in. The rest stays post-MVP ([`01-PRODUCT.md`](01-PRODUCT.md) §4). |
| O4 | ~~Should the app lock be in MVP?~~ Answered: yes (D28). | — |
