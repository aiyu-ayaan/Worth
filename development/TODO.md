# Worth — Roadmap and tasks

Tick items as they land, in the same commit. Docs: [`docs/01-PRODUCT.md`](docs/01-PRODUCT.md),
[`docs/02-ARCHITECTURE.md`](docs/02-ARCHITECTURE.md), [`docs/03-DATA-MODEL.md`](docs/03-DATA-MODEL.md),
[`docs/04-DESIGN-SYSTEM.md`](docs/04-DESIGN-SYSTEM.md), [`docs/05-SCREENS-AND-MOTION.md`](docs/05-SCREENS-AND-MOTION.md),
[`docs/06-DECISIONS.md`](docs/06-DECISIONS.md).

Board: GitHub project "Aiyu Dev Board" (#4). Tracking issue: #1 `[tracking] Worth MVP`. One sub-issue per milestone.

---

## M0 — Plan and design docs (#2)
- [x] Product scope and MVP (`01-PRODUCT.md`)
- [x] Architecture with module, layer, navigation and data-flow diagrams (`02-ARCHITECTURE.md`)
- [x] Data model and money rules (`03-DATA-MODEL.md`)
- [x] Design system (`04-DESIGN-SYSTEM.md`) from `material-3` + `ui-ux-pro-max` + siblings
- [x] Screens, flows, motion and emulator checklist (`05-SCREENS-AND-MOTION.md`)
- [x] Decisions and open sign-offs (`06-DECISIONS.md`)
- [x] `CLAUDE.md`, `.gitignore`, this TODO
- [x] GitHub tracking issue + milestone sub-issues on the board
- [ ] Owner answers open sign-offs O1–O4

## M1 — Scaffold and design tokens (#3)
- [x] Gradle: `settings.gradle.kts`, `libs.versions.toml` (copied from Findex), modules `:app`, `:core`, `:ui`
- [x] Hilt app class, `MainActivity` edge-to-edge, splash screen, predictive back enabled
- [x] `WorthTheme` (MaterialExpressiveTheme, dynamic color, indigo fallback light/dark schemes with full surface ladder)
- [x] Typography with emphasized roles and tabular amounts, `Shapes`, `Dimens`, `MoneyTones`, `ToneKey` tones
- [x] `SharedKeys`, `sharedBoundsOrSelf`, `sharedElementOrSelf`, `rememberReducedMotion`; predictive back through the NavHost pop transition (Findex)
- [x] Floating pill bottom navigation (Rewire) with 4 tabs + type-safe `NavHost` inside `SharedTransitionLayout` (D19; replaced the PushDrawer shell)
- [x] `strings.xml` in `:ui` only; `checkStringsOnlyInUi` Gradle task fails the build if `:app`/`:core` add string resources
- [x] Adaptive launcher icon + monochrome (brand mark)
- [x] `run.sh` (build, install, launch on emulator)
- [x] `./gradlew :app:assembleDebug` passes
- [x] Emulator check (API 37 image): tabs, fade-through, Settings hides the pill, back to Expenses, dark mode

## M2 — Core data and money math (#4)
- [x] Room entities, DAOs, `WorthDatabase`, exported schemas
- [ ] Category seeding (names passed from `:ui` strings) — repository API done, called from `:ui` in M7
- [x] `MonthKey`, due-date clamp (currency formatter lives in `:ui`, M4)
- [x] `EmiCalculator` + amortization schedule + due-date clamp
- [x] `WorthRepository` (one `Ledger` flow + writes) and pure summaries: `MonthSummary`, `IncomeCycle`, `LoanStatus`, `upcomingEmis`, `takeHome`
- [x] Settings DataStore
- [x] Unit tests for every **(test)** rule in `03-DATA-MODEL.md`

## M3 — Landing, onboarding, setup (#5)
- [x] Landing with morphing brand mark, shared `worth-mark`
- [x] 4-page "why you need Worth" pager with animated scenes and scroll-linked shape morph (D29)
- [ ] Setup: currency picker sheet, name, first salary
- [x] `onboarded` flag shows the welcome flow once

## M3a — App lock (#18, D28)
- [x] Lock on cold start and return from background; shell removed while locked
- [x] Fingerprint with pattern / PIN / password fallback; blocked without a screen lock
- [x] `FLAG_SECURE`; platform picker dialogs close with their screen
- [x] Emulator check (API 37): PIN, fingerprint, wrong finger, lockout, rotation, screen off, process death
- [ ] Check on an Android 9 or 10 device (class 2 biometric branch)

## M4 — Month summary on Expenses (#6)
- [x] Expenses top bar with month switcher (‹ ›)
- [ ] Month picker sheet
- [x] Month hero card (safe to spend today, count-up left, income/EMI/spent tiles, wavy progress)
- [x] Upcoming EMI strip with long-press mark paid
- [x] FAB menu (expense / income / loan)
- [x] Empty states

## M5 — Income and EMI linking (#7)
- [x] Income tab as a bento board (safe to spend, credited, take-home, EMIs, spent, sources with split bars) + add/edit sheet
- [x] Income detail per pay cycle: credited vs expected, EMIs reserved, spent from this salary, left, safe to spend per day, pace warning
- [x] Link EMIs sheet (multi-select, "will move" label, live take-home preview, one transaction)
- [ ] Confirm dialog before moving an EMI from another income
- [x] Unlinked-EMIs chip on Income and Loans tab headers
- [ ] Setup prompt "Do you pay any EMIs from this salary?" → Add loan pre-filled
- [x] Mark received per cycle (credited vs expected)
- [ ] Received history list
- [x] Delete with unlink warning

- [x] Variable salary: regular extra pay every N months, and edit one month's expected amount (D25)

## M6 — Loans (#8)
- [x] Loan list (Active / Closed, totals)
- [x] Add/edit loan with live EMI preview and bank-EMI override
- [x] Paid-from sheet (single choice, None, + Add income inline) on add/edit loan and loan detail
- [x] Loan detail: payoff progress, principal/interest donut, balance line, schedule, mark paid / unpaid
- [x] Close / delete loan, auto-close when fully paid

## M6a — Vault (#14)
- [x] `vault_item` entity, DAO, Room auto-migration 1 → 2
- [x] Ledger + repository save / delete / undo restore
- [x] `netWorth` (vault − outstanding on open loans) with a unit test
- [x] Vault tab (5th pill tab), hero with net worth, split by kind, grouped list
- [x] Add / edit sheet with delete + undo
- [x] Value history and savings goals (schema v3, D25)
- [x] Interest-earning holdings: FD / RD / SIP with compounding, maturity and growth chart
- [x] Item detail screen with value chart, change since last update, goal progress

## M7 — Expenses and budgets (#9)
- [x] Quick-add sheet with keypad, category chips, paid-from income chips, date and method chips
- [x] Month list with day sections, swipe delete + undo, edit
- [ ] Filters (category, method, paid from)
- [ ] Categories screen (add/edit/archive/reorder) and category detail
- [ ] Per-category monthly budget with progress and warnings

## M7a — Spending control (D24)
- [x] Fixed daily limit, "Left for today", over-limit state with tomorrow's lower limit
- [x] Month-end forecast with run-out date; under-limit streak
- [x] Insights burn-up chart with projection, budget line, run-out marker
- [x] Income tab hero shows the same daily limit as Expenses
- [x] "Today" refreshes when the app resumes on a new day
- [x] Same daily limit on Income detail (pay-cycle based)
- [x] Daily reminder notification at a chosen hour (inexact alarm, re-armed on fire / boot / update / app start; amounts hidden on the lock screen)
- [x] "Can I afford ₹x?" check before buying (sheet from the Expenses hero; skip / buy and log it)

## M8 — Insights (#10)
- [x] Settings gear on the Insights top bar (only entry to Settings)
- [ ] Month / 6M / 12M tabs
- [x] Month flow (income → EMIs → spent → left) as stacked bar + labelled rows, 6-month income vs spend bars, category donut, EMI-to-income ratio
- [x] Spending pace chart (cumulative spend vs safe pace) and EMI load gauge
- [x] Chart tap / horizontal-drag tooltips (pace, income vs spend, loan balance); semantics summaries
- [ ] "View as table"

## M9 — Settings and data (#11)
- [x] Theme, dynamic color, currency (budget start day not yet)
- [x] Month-wise Excel and PDF export (Settings > Data > Export, SAF) (#28)
- [ ] CSV export, JSON backup and validated restore (SAF)
- [ ] Erase all data with typed confirmation
- [x] About

## M10 — Motion and polish (#12)
- [ ] All shared transitions from the `02-ARCHITECTURE.md` §4 table, both directions
- [ ] Stagger, count-up, chart draw-in, month slide
- [ ] Predictive back on every screen and sheet
- [ ] Reduced-motion path verified
- [ ] Pill becomes a left rail and list-detail panes on ≥ 600dp
- [ ] Accessibility pass (TalkBack, font scale 1.5, contrast, touch targets)

## M11 — Emulator QA (#13)
- [ ] Run the checklist in `05-SCREENS-AND-MOTION.md` §11 on an API 36 emulator
- [ ] Light, dark, dynamic color; animations off; rotation
- [ ] Screenshots in `docs/screens/`
- [ ] Fix found bugs, re-run

## Releases (D30)
- [x] Release workflow, version and notes scripts, signing config from env or `keystore.properties`
- [x] Release (R8) build walked on the emulator
- [x] `worth` signing key and the four `ANDROID_*` repository secrets
- [x] First alpha `v0.0.1-alpha.1`

## Loans, subscriptions and Vault links (#22–#25)
- [x] Sheets scroll; loan form works out EMI, amount or tenure
- [x] Subscriptions (D32); Vault link and unlink (D31)
- [x] Loans and subscriptions in one filtered list (D33); card spacing and sentence capitals on text fields
- [x] Material 3 date picker everywhere; first EMI date defaults to today
- [x] Figures stack on narrow screens with large fonts
- [ ] Docked-keyboard check on a phone (#22): [`docs/07-HANDOFF.md`](docs/07-HANDOFF.md)

## Post-MVP
- [ ] Loan prepayment / rate change
- [x] Recurring subscriptions (D32)
- [ ] Recurring bills with variable amounts
- [ ] Widget, shortcuts, QS tile
- [ ] Translations

## Commitments, rate solver, rents (#27)

- [x] Debug-only lock skip; debug builds allow screenshots
- [x] Loans tab renamed Commitments (D34); collapsed pill enlarged
- [x] Rate solver and Reducing / Flat method, schema v5 (D35)
- [x] Rents (house, shop) and Other, schema v6 (D36)
