<p align="center">
  <img src="development/brand/logo/worth-icon.svg" alt="Worth logo" width="96" />
</p>

# Worth

<p align="center">
  <b>After your salary pays your EMIs and your spending, how much is left?</b><br>
  An offline-first personal finance tracker for Android, built with Jetpack Compose and Material 3 Expressive.
</p>

<p align="center">
  <a href="https://github.com/aiyu-ayaan/Worth/commits/master"><img src="https://img.shields.io/github/last-commit/aiyu-ayaan/Worth/master" alt="Last commit" /></a>
  <img src="https://img.shields.io/badge/Android-9.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 9.0+" />
  <img src="https://img.shields.io/badge/Kotlin-2.4-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin 2.4" />
  <img src="https://img.shields.io/badge/Compose-Material%203%20Expressive-4285F4?logo=jetpackcompose&logoColor=white" alt="Material 3 Expressive" />
  <img src="https://img.shields.io/badge/data-on--device%20only-0f766e" alt="On-device only" />
</p>

---

Worth is a private, salary-anchored personal finance tracker for Android. Each income source can have multiple EMIs linked to it, day-to-day expenses are logged against an income source, and interactive charts show **income → EMIs → spent → left** alongside a daily safe-to-spend pace.

**No account, no bank linking, no analytics.** All financial records stay in an on-device Room database (`worth.db`). Network access is used strictly for unauthenticated GitHub profile fetching (About) and GitHub Releases self-update checks.

## Highlights

- **Salary-anchored cash flow**: Track income sources (`SALARY`, `FREELANCE`, `RENTAL`, `INTEREST`, `OTHER`) as monthly or one-time entries, with pay-cycle tracking, regular extra-pay intervals, per-month expected overrides, and actual received amounts.
- **Linked loans & EMIs**: Model loans (`HOME`, `VEHICLE`, `PERSONAL`, `EDUCATION`, `CONSUMER`, `GOLD`, `CREDIT_CARD`, `OTHER`) with automatic EMI calculation (`EmiCalculator`), bank-EMI override, full amortization schedules, installment paid/unpaid toggles, auto-close on payoff, and bidirectional income linking (`LinkEmisSheet` / `PaidFromSheet`).
- **Subscriptions**: Recurring charges with their own cycle, cancel and restart; they count as fixed costs in money left and can be listed on a Vault holding.
- **Daily spending control & pace**: Fixed daily allowance ("Left for today"), automatic tomorrow-limit adjustment when overspent, month-end run-out forecast, under-limit streak, and a **"Can I afford this?"** pre-purchase check (`AffordSheet`) that can log the spend directly.
- **Quick-add expenses**: Keypad-first bottom sheet (`ExpenseSheet`) with category chips, paid-from income source, date, and payment method (`UPI`, `CARD`, `CASH`, `BANK`, `OTHER`), grouped by day with swipe-to-delete and undo.
- **Net worth Vault**: Track savings, deposits, investments, retirement, gold, cash, and property (`VaultItem`), interest-earning compounding (`MONTHLY`, `QUARTERLY`, `HALF_YEARLY`, `YEARLY`), value history logs (`VaultValue`), savings goals, and live net worth (`vault − outstanding debt`, counting only the loans you choose to subtract).
- **Insights & interactive charts**: Month flow stacked breakdown, 6-month income vs. spend bars, category donut, spending pace burn-up with projection and run-out marker, EMI load gauge, and tap/drag chart tooltips with accessibility summaries.
- **App lock**: Fingerprint with phone pattern / PIN fallback on every open; content is hidden from screenshots and Recents.
- **Animated welcome**: A landing and a four-page walkthrough of why the app helps, shown once.
- **Daily spending reminder**: Optional scheduled notification at a chosen hour (`DailyReminder`, `ReminderReceiver`) using an inexact alarm that re-arms across reboots and app updates, with amounts hidden on the lock screen.
- **Material 3 Expressive UI**: Built in Jetpack Compose (`1.5.0-alpha26`) with dynamic color, indigo fallback light/dark color schemes, a scroll-compacting floating pill navigation bar (`FloatingNavBar`), and shared element transitions.
- **Exact integer money math**: Stored amounts use `Long` minor units and interest rates use basis points—no `Double` or `Float` rounding drift for stored balances.
- **In-app GitHub Releases updater**: Built-in updater (`AppUpdater`, `UpdateScreen`) supporting release channels (`STABLE`, `BETA`, `ALPHA`) with APK download and system installer handoff.

## Navigation & screens

Worth uses type-safe Navigation Compose (`@Serializable` routes in [`Routes.kt`](ui/src/main/java/com/aiyu/worth/ui/navigation/Routes.kt)) inside a single `SharedTransitionLayout` in [`WorthApp.kt`](ui/src/main/java/com/aiyu/worth/ui/WorthApp.kt), with a floating pill bar across five top-level tabs:

<p align="center">
  <img src="docs/navigation-graph.svg" alt="Worth navigation graph" />
</p>

| Surface | Role |
|---|---|
| **Expenses** *(Start)* | Month switcher, hero card (safe to spend today, left, income/EMI/spent tiles), upcoming EMI strip, FAB menu, day-grouped expenses, `ExpenseSheet`, `AffordSheet` |
| **Income** | Bento overview of monthly cash flow, income sources with split bars, `IncomeSheet`, and `IncomeDetailRoute` with pay-cycle breakdown and `LinkEmisSheet` |
| **Loans** | Active and closed loans, total outstanding and monthly EMI, `AddLoanRoute` with live EMI preview, `LoanDetailRoute` with amortization schedule, and `PaidFromSheet`; a Subscriptions tab with `SubscriptionSheet` |
| **Vault** | Net worth hero, breakdown by holding kind, `VaultSheet`, and `VaultItemRoute` with value history chart, savings goal progress and linked loans and subscriptions (`VaultLinkSheet`) |
| **Insights** | Month flow, spending pace burn-up, 6-month income vs. spend bars, category donut, EMI load gauge, and entry point to `SettingsRoute` |
| **Settings & About** | Theme mode, dynamic color, currency (default `INR`), daily reminder, update channel (`UpdateRoute`), `AboutRoute`, and `AcknowledgementsRoute` |

## Architecture

Worth is organized into three Gradle modules with a strict dependency rule (`:app → :ui → :core`):

<p align="center">
  <img src="docs/architecture.svg" alt="Worth module architecture" />
</p>

- **`:app`** (`com.aiyu.worth`): `WorthApplication` (`@HiltAndroidApp`), `MainActivity` (edge-to-edge, animated splash screen), `UpdateInstallReceiver`, and Android manifest.
- **`:ui`** (`com.aiyu.worth.ui`): Jetpack Compose screens, Material 3 Expressive theme (`WorthTheme`, `MoneyTones`, `Dimens`), `AppViewModel`, `UpdateViewModel`, custom canvas charts, `DailyReminder`, and **all `strings.xml` resources** (enforced at build time by the `checkStringsOnlyInUi` Gradle task in [`build.gradle.kts`](build.gradle.kts)).
- **`:core`** (`com.aiyu.worth.core`): Room database (`WorthDatabase` v4 with 11 entities: `income_source`, `income_override`, `income_entry`, `loan`, `emi_payment`, `subscription`, `category`, `expense`, `budget`, `vault_item`, `vault_value`), `WorthRepository`, `SettingsRepository` (DataStore), pure Kotlin money/EMI math (`EmiCalculator`, `MonthKey`, `Summaries`), `GitHubProfile`, and `AppUpdater`.

For a deeper dive into state ownership and lifecycle, see [`development/docs/02-ARCHITECTURE.md`](development/docs/02-ARCHITECTURE.md).

## Permissions explained

Worth declares only the permissions required for its local features and optional GitHub update/profile checks in [`AndroidManifest.xml`](app/src/main/AndroidManifest.xml):

| Permission | Purpose |
|---|---|
| **Internet** | Unauthenticated GitHub profile fetch (About screen) and GitHub Releases update checks/downloads. |
| **Request install packages** | Install downloaded APK updates through the Android system package installer. |
| **Post notifications** *(Optional)* | Deliver the daily spending reminder notification. |
| **Receive boot completed** | Re-arm the inexact daily reminder alarm after device reboot or app update. |

`android:allowBackup` is set to `false` so financial records are never automatically backed up to cloud backup providers.

## Development & build

### Prerequisites

- Android Studio (with AGP 9.4.0 support) or standalone Android SDK + `adb`
- JDK 17
- Android SDK 37 (`compileSdk = 37`, `targetSdk = 36`, `minSdk = 28`)

### Build commands

```bash
# Clone the repository
git clone https://github.com/aiyu-ayaan/Worth.git
cd Worth

# Assemble debug APK
./gradlew :app:assembleDebug

# Run core money math & release parser unit tests
./gradlew :core:testDebugUnitTest

# Build, install, and launch on a connected device or running emulator
./run.sh
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

### Releases

Start a commit subject on `master` with `!alpha`, `!beta`, `!stable`, `!fix`, `!feat` or `!major`. CI opens a release
PR; merging it publishes a signed `Worth-<version>.apk` on GitHub Releases. [`VERSION`](VERSION) is the only version
source. Local release builds are signed when a git-ignored `keystore.properties` exists.

```bash
node scripts/release-version.mjs --check
node scripts/release-notes.mjs --check
./gradlew :app:assembleRelease
```

### Emulator runner (`run.sh`)

[`run.sh`](run.sh) builds `:app:installDebug`, launches `com.aiyu.worth.debug/com.aiyu.worth.MainActivity`, and can boot the first available AVD automatically if no device is connected:

- `./run.sh --logs` (`-l`): Stream app logcat after launching.
- `./run.sh --clean` (`-c`): Run `./gradlew clean` before building.
- `./run.sh --reset-display` (`-r`): Reset `wm size` and `wm density` overrides on the emulator.
- `./run.sh --avd <name>`: Target a specific AVD when no emulator is running.

## Privacy & ethics

- **On-device financial data**: Income, loans, EMIs, expenses, budgets, and vault holdings live exclusively in the local Room database (`worth.db`), and app preferences live in DataStore (`settings`).
- **Zero telemetry**: No analytics, crash reporting, or advertising SDKs are included.
- **Explicit network scope**: Network calls are limited to unauthenticated GitHub REST API requests for the About screen profile and GitHub Releases self-update checks.

## Related docs

- [`development/docs/01-PRODUCT.md`](development/docs/01-PRODUCT.md) — Product scope, design principles, and MVP/post-MVP plan
- [`development/docs/02-ARCHITECTURE.md`](development/docs/02-ARCHITECTURE.md) — Module boundaries, navigation graph, and shared transitions
- [`development/docs/03-DATA-MODEL.md`](development/docs/03-DATA-MODEL.md) — Room entities, EMI math, and month summary rules
- [`development/docs/04-DESIGN-SYSTEM.md`](development/docs/04-DESIGN-SYSTEM.md) — Material 3 Expressive tokens, typography, shapes, and motion
- [`development/docs/05-SCREENS-AND-MOTION.md`](development/docs/05-SCREENS-AND-MOTION.md) — Screen specifications, user flows, and QA checklist
- [`development/docs/06-DECISIONS.md`](development/docs/06-DECISIONS.md) — Architectural and product decisions log
- [`development/TODO.md`](development/TODO.md) — Milestone roadmap and task tracking
