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
        Shell[WorthApp<br/>PushDrawer + SharedTransitionLayout + NavHost]
        Screens[Landing · Onboarding · Home · Income · Loans · Expenses · Insights · Settings]
        Charts[charts/<br/>Waterfall · Donut · Bars · Line]
        VMs[ViewModels<br/>StateFlow UiState]
    end

    subgraph ":core"
        Repos[Repositories<br/>Income · Loan · Expense · Category · Summary]
        Money[money/<br/>Money · EmiCalculator · Amortization · MonthKey]
        DB[(Room: worth.db<br/>income_source · income_entry · loan · emi_payment<br/>category · expense · budget)]
        Prefs[(DataStore<br/>settings only)]
        Port[backup/<br/>CsvExporter · JsonBackup]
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
- ViewModels expose one `StateFlow<UiState>` built with `combine` + `stateIn(WhileSubscribed(5_000))`.
- Repositories return `Flow` for reads and `suspend` functions for writes. All DB work is on `Dispatchers.IO`
  (Room handles this for suspend/Flow).
- Money math is pure Kotlin in `:core/money` and is unit tested on the JVM.

## 3. Navigation

Type-safe Navigation Compose (`@Serializable` routes).

```mermaid
graph TD
    Landing --> Onboarding --> Setup --> Home
    Home --> IncomeList --> IncomeDetail
    IncomeDetail -. sheet .-> LinkEmiSheet
    Home --> LoanList --> LoanDetail
    Home --> AddLoan
    LoanList --> AddLoan
    Home --> ExpenseList
    Home -. sheet .-> QuickAddExpense
    ExpenseList -. sheet .-> QuickAddExpense
    ExpenseList --> Categories --> CategoryDetail
    Home --> Insights
    Home --> Settings
```

- Top-level destinations (Home, Income, Loans, Expenses, Insights, Settings) are opened from the **PushDrawer**
  (Findex pattern) and from the Home section cards.
- Landing/onboarding run once. A DataStore flag `onboarded` picks the start destination.
- Sheets (`QuickAddExpense`, `LinkEmiSheet`, month picker, category picker, sort/filter) are `ModalBottomSheet`s
  owned by the screen, not nav destinations.

## 4. Shared transitions

One `SharedTransitionLayout` wraps the `NavHost`. `LocalSharedTransitionScope` and `LocalNavAnimatedScope` are
provided per destination (same helpers as Clavis: `sharedBoundsOrSelf`, `sharedElementOrSelf`; no-op with reduced
motion or in previews). Keys live in `SharedKeys`:

| Key | From → To |
|-----|-----------|
| `worth-mark` | Landing hero → Onboarding → Home top bar logo |
| `section-{name}` | Home section card → section screen (M1 shell; replaced by real entry points as features land) |
| `month-hero` | Home hero card → Insights header |
| `income-{id}` | Income card → Income detail (container transform) |
| `loan-{id}` | Loan card (Home strip or Loan list) → Loan detail |
| `add-loan` | FAB menu item → Add loan screen |
| `category-{id}` | Category row / donut legend → Category detail |
| `amount-{id}` | Amount text inside a card → detail headline (shared element) |

## 5. Data flow for the month summary

```mermaid
sequenceDiagram
    participant UI as HomeScreen
    participant VM as HomeViewModel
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
