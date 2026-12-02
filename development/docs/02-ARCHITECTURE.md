# Worth — Architecture

Native Android, Kotlin, Jetpack Compose with Material 3 Expressive, Hilt, Room. Module layout mirrors the sibling
app Findex (`../Findex`), and the shared-transition helpers mirror Clavis (`../Clavis/ui-common/.../Transitions.kt`).
Update the diagrams in this file with every structural change.

---


## 1. Modules

| Module | Package | Owns |
|--------|---------|------|
| `:app` | `com.aiyu.worth` | `@HiltAndroidApp`, `MainActivity`, manifest, launcher icon, splash. Nothing else. |
| `:ui` | `com.aiyu.worth.ui` | Theme, components, navigation, screens, ViewModels, charts, **all `strings.xml`** (and future locale folders). |
| `:core` | `com.aiyu.worth.core` | Room database, DAOs, repositories, money and EMI math, settings DataStore, CSV/JSON export. No UI, no string resources. |

```mermaid
graph TD
    subgraph ":app"
        App[WorthApplication<br/>@HiltAndroidApp]
        Main[MainActivity<br/>edge-to-edge, splash]
    end

    subgraph ":ui"
        Strings[res/values/strings.xml<br/>all user text]
        Theme[WorthTheme<br/>MaterialExpressiveTheme]
        Shell[WorthApp<br/>FloatingNavBar pill + SharedTransitionLayout + NavHost]
        Screens[Landing · Onboarding · Income · Loans · Vault · Expenses · Insights · Settings]
        Charts[charts/<br/>Split bar · Donut · Bars · Line]
        VMs[ViewModels<br/>StateFlow UiState]
    end

    subgraph ":core"
        Repos[WorthRepository<br/>Ledger flow + writes]
        Money[money/<br/>EmiCalculator · MonthKey · Summaries<br/>MonthSummary · IncomeCycle · LoanStatus · NetWorth]
        DB[(Room: worth.db<br/>income_source · income_entry · loan · emi_payment<br/>category · expense · budget)]
        Prefs[(DataStore<br/>settings only)]
        Port[backup/<br/>CsvExporter · JsonBackup<br/>export/ ExportReport · XlsxWriter]
    end

    App --> Main --> Theme --> Shell --> Screens
    Screens --> Charts
    Screens --> VMs --> Repos --> DB
    Repos --> Money
    VMs --> Prefs
    VMs --> Port --> Repos
```

Dependency rule: `:app → :ui → :core`. `:core` never imports Android UI or `R` from `:ui`. Strings that `:core`
needs (CSV headers) are passed in from `:ui`.

## 2. Layers inside a feature

```mermaid
graph LR
    Screen[XxxScreen<br/>stateless composable] -->|events| VM[XxxViewModel]
    VM -->|StateFlow&lt;XxxUiState&gt;| Screen
    VM --> Repo[XxxRepository]
    Repo --> Dao[XxxDao] --> Room[(Room)]
    Repo --> Math[EmiCalculator / MonthSummary]
```

- Screens take `UiState` + lambdas and are previewable. The `...Route` composable gets the ViewModel through
  `hiltViewModel()`.
- MVP shortcut: one activity-scoped `AppViewModel` exposes the whole `Ledger` and `Settings` as `StateFlow`s and
  a write helper (`act { }`); screens derive their state with the pure functions in `core/money` inside `remember`.
  Split into per-feature ViewModels when a screen grows its own logic.
- Repositories return `Flow` for reads and `suspend` functions for writes. All DB work is on `Dispatchers.IO`
  (Room handles this for suspend/Flow).
- Money math is pure Kotlin in `:core/money` and is unit tested on the JVM.

## 3. Navigation

Type-safe Navigation Compose (`@Serializable` routes).

```mermaid
graph TD
    Landing --> Walkthrough -->|authenticate| Expenses
    Start((App start)) -->|not onboarded| Landing
    Start -->|onboarded| Lock[Lock screen] -->|authenticate| Expenses
    Expenses -.->|app leaves the screen| Lock
    subgraph Tabs["Floating pill tabs"]
        Income
        Loans
        Vault
        Expenses
        Insights
    end
    Income --> IncomeDetail
    IncomeDetail -. sheet .-> LinkEmiSheet
    Loans --> LoanDetail
    LoanDetail -. sheet .-> PaidFromSheet
    Loans --> AddLoan
    Loans -. sheet .-> SubscriptionSheet
    LoanDetail -. sheet .-> HoldingSheet
    VaultItem -. sheet .-> VaultLinkSheet
    VaultItem --> LoanDetail
    AddLoan -. sheet .-> PaidFromSheet
    Expenses -. sheet .-> QuickAddExpense
    Expenses -. FAB menu .-> AddLoan
    Expenses --> Categories --> CategoryDetail
    Vault -. sheet .-> VaultItemSheet
    Vault --> VaultItem
    VaultItem -. sheet .-> VaultItemSheet
    Vault -. Loans owed .-> Loans
    Insights -. gear .-> Settings
```

- Top-level destinations are the five tabs of the floating pill (D19, D23, Rewire `FloatingNavBar`): Income, Commitments,
  Vault, Expenses (start), Insights. Each tab keeps its own back stack (`saveState` / `restoreState`); Back from another
  tab returns to Expenses, Back on Expenses leaves the app. Tab switches use fade-through.
- The pill floats over content and compacts on scroll down (keeping all five icons visible, hiding the active label,
  scaling container and icons down proportionally, and shifting closer to the bottom edge); screens add
  `LocalBottomBarInsets.content` to their bottom scroll padding. It is hidden on non-tab screens (details, Settings,
  add forms).
- Settings opens from the gear on the **Insights** top bar only (D20).
- Landing and walkthrough (D29) run once and sit **outside** the `NavHost`: `WorthApp` shows `WelcomeScreen` until
  the DataStore flag `onboarded` is set, so Expenses stays the graph's start destination. The welcome flow has its
  own `SharedTransitionLayout`.
- Sheets (`QuickAddExpense`, `LinkEmiSheet`, `PaidFromSheet`, month picker, category picker, sort/filter) are
  `ModalBottomSheet`s owned by the screen, not nav destinations.

### App lock gate (D28)

`gateFor(onboarded, unlocked)` in `ui/lock` picks **Welcome**, **Locked** or **Open**; only Open composes the shell.
`unlocked` is memory-only state in `AppViewModel` (a new process starts locked) and is cleared on `ON_STOP` unless the
activity is only changing configuration. The shell sits in a `SaveableStateProvider`, so the back stack and form state
return after unlocking, while its sheets and dialogs leave the screen with it. Dates are picked in the Compose
`DateDialog`, which is covered by the same rule; the platform time picker is shown with `rememberDialogPresenter()`
for the same reason. `MainActivity` is a `FragmentActivity` (needed by
`androidx.biometric`) and sets `FLAG_SECURE`.

## 4. Shared transitions

One `SharedTransitionLayout` wraps the `NavHost`. `LocalSharedTransitionScope` and `LocalNavAnimatedScope` are
provided per destination (same helpers as Clavis: `sharedBoundsOrSelf`, `sharedElementOrSelf`; no-op with reduced
motion or in previews). Keys live in `SharedKeys`:

| Key | From → To |
|-----|-----------|
| `worth-mark` | Landing hero → walkthrough header (welcome flow only) |
| `month-hero` | Expenses month hero card → Insights header |
| `income-{id}` | Income row (Income tab, "Paid from" row on loan detail) → Income detail (container transform) |
| `loan-{id}` | Loan row (Commitments tab, upcoming EMI strip, linked EMIs on income detail) → Loan detail |
| `vault-{id}` | Vault row → Vault item detail |
| `add-loan` | FAB menu item → Add loan screen |
| `category-{id}` | Category row / donut legend → Category detail |
| `amount-{id}` | Amount text inside a card → detail headline (shared element) |

## 5. Data flow for the month summary

```mermaid
sequenceDiagram
    participant UI as ExpensesScreen
    participant VM as MonthViewModel
    participant SR as SummaryRepository
    participant DB as Room
    UI->>VM: month changed (MonthKey)
    VM->>SR: observeMonth(month)
    SR->>DB: income_entry, income_source, loan, emi_payment, expense (Flows)
    DB-->>SR: rows
    SR-->>VM: MonthSummary(income, emiDue, emiPaid, spent, left, byCategory, upcoming)
    VM-->>UI: HomeUiState
```

`MonthSummary` rules are defined in [`03-DATA-MODEL.md`](03-DATA-MODEL.md) §4.

## 6. Build setup

- Versions copied from `../Findex/gradle/libs.versions.toml` (AGP 9.4, Kotlin 2.4.10, Compose BOM 2026.08.00,
  material3 `1.5.0-alpha26`, Hilt 2.60.1, Room 2.8.4, Navigation 2.9.6, KSP, kotlinx-serialization).
- `minSdk 28`, `targetSdk 36`, `compileSdk` same as Findex.
- Expressive opt-ins set in Gradle compiler options (as Findex does).
- Room schemas exported to `core/schemas/` and committed.
- Commands: `./gradlew :app:assembleDebug`, `./gradlew :core:testDebugUnitTest`, `./run.sh` (install + launch on
  the running emulator).

## Background work

- **Daily reminder** (D24): `ui/reminder/DailyReminder` schedules one inexact `AlarmManager.setWindow` alarm (no
  exact-alarm permission). `ReminderReceiver` (Hilt, declared in the `:app` manifest) re-arms it on every fire, on
  `BOOT_COMPLETED` / `MY_PACKAGE_REPLACED`, and `WorthApp` re-arms on start; it reads the ledger and posts today's
  limit with a `VISIBILITY_PRIVATE` notification whose public version has no amounts.
