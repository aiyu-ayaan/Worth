# Worth

Android-only, offline personal finance tracker. Salary is the anchor: each income source can have many EMIs
(loans) linked to it, monthly expenses are logged by category, and charts show income → EMIs → spend → left.
Material 3 Expressive UI that matches the sibling apps Findex (`../Findex`), Clavis (`../Clavis`) and Domus
(`../domus/apps/android`).

Status: three modules, theme and a floating pill with 5 tabs (Income, Loans, Vault, Expenses, Insights); data layer, Expenses, Income, Loans, Subscriptions, Vault, Insights, the welcome walkthrough and the app lock are built; setup, budgets, export and polish are open. Tasks: `development/TODO.md`.

## Read first

| Need | File |
|------|------|
| Scope, MVP, post-MVP, non-goals | `development/docs/01-PRODUCT.md` |
| Modules, layers, navigation, shared-transition keys | `development/docs/02-ARCHITECTURE.md` |
| Entities, EMI math, month summary rules | `development/docs/03-DATA-MODEL.md` |
| Colors, type, shape, motion, sheets, charts | `development/docs/04-DESIGN-SYSTEM.md` |
| Screen specs, flows, emulator checklist | `development/docs/05-SCREENS-AND-MOTION.md` |
| Decisions and open sign-offs | `development/docs/06-DECISIONS.md` |
| Paused work: loans, subscriptions, Vault links; what is left to check | `development/docs/07-HANDOFF.md` |

Update the matching doc and `TODO.md` in the same commit as any change that alters them. Architecture changes
update the diagrams in `02-ARCHITECTURE.md`.

## Modules

- `:app` (`com.aiyu.worth`): application, activity, manifest, icon, splash.
- `:ui` (`com.aiyu.worth.ui`): theme, components, navigation, screens, ViewModels, charts, **all `strings.xml`**.
- `:core` (`com.aiyu.worth.core`): Room, repositories, money/EMI math, settings, export. No UI, no string resources.

## Hard rules

1. **All user-visible strings live in `ui/src/main/res/values/strings.xml`** (plus future locale folders). Never add
   string resources to `:app` or `:core`. No hardcoded text in composables. Use `<plurals>` and format arguments.
2. Money is `Long` minor units; rates are basis points. No `Double`/`Float` for stored money.
3. Colors only through `MaterialTheme.colorScheme`, `MoneyTones` and `ToneKey`. No raw `Color(0x…)` in screens.
   Gain/loss is never shown by color alone (sign + icon).
4. Spacing through `Dimens`, shapes through `MaterialTheme.shapes` / `MaterialShapes`, motion through
   `MaterialTheme.motionScheme`.
5. Room for records, DataStore for settings only.
6. `INTERNET` and `REQUEST_INSTALL_PACKAGES` are permitted strictly for unauthenticated GitHub profile fetch (About) and GitHub Releases self-update (D26 amending D12); finance data never leaves the device, and no analytics, ads or crash SDKs are allowed.
7. Bottom sheets follow `04-DESIGN-SYSTEM.md` §7; shared transitions use the `SharedKeys` helpers and respect reduced
   motion.

## Conventions

- Commit at each milestone: `scope(Change) : Message`, e.g. `ui(Home) : Add waterfall chart`.
- Never add a co-author trailer.
- `development/` is for AI agents: docs in `development/docs/`, tasks in `development/TODO.md`.
- Track work on the "Aiyu Dev Board" (GitHub project #4) under the `[tracking] Worth MVP` issue.

## Commands

```bash
./gradlew :app:assembleDebug        # debug APK
./gradlew :core:testDebugUnitTest   # money math and repository tests
./run.sh                            # build, install and launch on the running emulator
```
