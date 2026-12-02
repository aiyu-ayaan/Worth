# Changelog

## [0.0.1-alpha.3](https://github.com/aiyu-ayaan/Worth/compare/v0.0.1-alpha.2...v0.0.1-alpha.3) (2026-12-02)

### Other changes

* Month-wise Excel and PDF export
* Hold the app lock while the save picker is open, light PDF palette; docs
* Add PDF renderer, export sheet and Settings Data section
* Add month-wise export model and XLSX writer
* Add rents and other costs with kind icons
* Work out the rate from amount, EMI and tenure with reducing or flat method
* Enlarge the collapsed pill
* Solve the rate from amount, EMI and tenure; add flat rate
* Rename Loans tab to Commitments
* Add debug-only skip button and allow screenshots in debug builds

## [0.0.1-alpha.2](https://github.com/aiyu-ayaan/Worth/compare/v0.0.1-alpha.1...v0.0.1-alpha.2) (2026-12-01)

### Features

* Subscriptions: recurring charges with their own cycle, cancel and restart, counted in money left
* Loans, EMIs and subscriptions in one list, with filters and a summary of the fixed cost each month
* Vault: tie a loan to a holding or leave it out of net worth, and list subscriptions on a holding
* Loan form works out the EMI, the loan amount or the tenure from the other two
* Material 3 date picker everywhere; a new loan starts its first EMI today

### Bug fixes

* Add expense and other sheets scroll, so every field is reachable
* Text fields start with a capital letter
* Layouts hold on narrow screens, in landscape and at large font sizes
* The whole Dynamic color row toggles the setting

### Upgrading

* The database moves to a new version and keeps your records

## 0.0.1-alpha.1 (2026-12-01)

First alpha. Offline personal finance tracker for Android 9 and later.

### Features

* Income sources with pay cycles, variable pay and linked EMIs
* Loans with EMI calculation, bank EMI override, payoff schedule and charts
* Quick-add expenses with a daily limit, month-end forecast, streak and "Can I afford it?" check
* Vault for savings, deposits and investments with interest, goals and net worth
* Insights: month flow, spending pace, income against spending and category charts
* App lock with fingerprint or screen lock, nothing visible while locked
* Welcome walkthrough, daily spending reminder, theme and currency settings
* In-app updates from GitHub Releases

### Not yet in this alpha

* First-run setup, category management and budgets
* CSV export, backup and restore
