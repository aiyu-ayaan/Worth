# Worth — Design system

Material 3 Expressive on Jetpack Compose. Source of truth for every visual decision. Implementation goes in
`ui/src/main/java/com/aiyu/worth/ui/theme/`. Worth must look and move like its siblings **Findex**, **Clavis** and
**Domus**: tonal surfaces, `MaterialShapes` icon containers, grouped lists, spring motion, shared-element
transitions, predictive back.

Inputs:
- the `material-3` skill (MD3 tokens, Expressive components, Compose-first);
- `../Findex/development/docs/DESIGN_SYSTEM.md` (copied structure, tokens, motion table);
- `../Clavis/ui-common/.../components/Transitions.kt` (shared-transition helpers, predictive-back container);
- the `ui-ux-pro-max` search "personal finance expense tracker budget mobile" plus the chart domain.

What was taken from `ui-ux-pro-max`: trust blue + profit green direction, the **waterfall chart** for
income → deductions → result, line for trends, "never color alone" for gains and losses, and a text and table
fallback for every chart.

What was rejected and why: glassmorphism and blur, the Caveat/Quicksand fonts, the dark slate hex palette and the
web "product demo" landing pattern. They conflict with MD3 tonal surfaces and with the sibling apps, which the user
asked Worth to match. MD3 rules win.

---

## 1. Personality

| Trait | Expressed as |
|-------|--------------|
| Calm and trustworthy (it is your money) | Indigo primary, tonal surfaces, no shadows by default, plain numbers |
| Encouraging, not judging | Positive "left" in primary, negative in error tone **plus** a warning icon and minus sign; copy says "over by ₹2,300", never "you failed" |
| Alive | Spring motion, morphing shapes, numbers that count up, charts that draw in |

## 2. Color

- **Dynamic color is the default on Android 12+**, toggle in Settings.
- Fallback brand scheme from seed **`#4F46E5` (indigo)**, secondary derived, tertiary **`#D97706` (amber)** for
  attention (due soon, budget nearly used). The seed is deliberately different from Findex teal so the apps are
  told apart on the launcher.
- **Brand mark** "Keep" (D27): a coin settling into a cupped pocket. Launcher: pale pocket and amber coin on indigo ink; splash: primary pocket and tertiary coin on the background colour. One source of geometry: `development/brand/logo/keep.py`. Splash on API 31+ (`splash_icon_animated.xml`): plays while the process starts, and `MainActivity` uses `installSplashScreen()` directly with no keep-on-screen hold or exit-animation delay so the app launches straight through. API 28-30 show the static mark.
- Generate the full light and dark schemes (including the surface container ladder) with Material Theme Builder /
  material-color-utilities and paste them into `Color.kt`, as Findex does.

| Role | Use in Worth |
|------|--------------|
| `surface` | Screen background |
| `surfaceContainerLow` | List rows at rest, chart cards |
| `surfaceContainer` | Section cards |
| `surfaceContainerHigh` | Month hero card, bottom sheets, floating nav pill |
| `surfaceContainerHighest` | Selected rows, search field, keypad keys |
| `primaryContainer` | "Left" amount, active month chip, selected item |
| `secondaryContainer` | Chips, tonal buttons, FAB menu items |
| `tertiaryContainer` | Due-soon EMIs, budget at 80 % or more |
| `errorContainer` | Overdue EMI, over budget, negative left, delete confirm |

### Money tones (`MoneyTones`)
Income, EMI and spend need fixed meaning across dynamic themes. Like Findex `CategoryTones` (here `ToneKey`), each is a hue rendered
as a container / on-container pair (light tone 90/30, dark tone 30/90) from material-color-utilities.

| Meaning | Hue | Always paired with |
|---------|-----|--------------------|
| Income | Green | `+` sign, `ArrowDownward`/`SouthWest` "in" icon |
| EMI | Indigo (fixed `ToneKey.INDIGO`, not the dynamic primary) | `Event Repeat` icon |
| Spend | Rose | `−` sign, `ArrowUpward`/`NorthEast` "out" icon |
| Left (positive) | Primary | `Savings` icon |
| Left (negative) | Error | `Warning` icon + "over by" text |

### Category tones
Thirteen fixed hues (`ToneKey` in `theme/Tones.kt`), assigned to categories, loans and income sources by `toneKey`. Every category shows its icon and name;
color is never the only signal. Charts use the same tone as the category everywhere (row, chip, donut slice, bar).

## 3. Typography

System Roboto Flex (MD3 default, no bundled font).

| Role | Use |
|------|-----|
| `displayMedium` (emphasized) | "Left this month" on the hero card |
| `displaySmall` (emphasized) | Detail headline amount (loan outstanding, salary take-home) |
| `headlineMedium` (emphasized) | Screen titles in large app bars |
| `titleLarge` | Top app bar titles |
| `titleMedium` | Card and section titles |
| `bodyLarge` / `bodyMedium` | Rows, notes, supporting text |
| `labelLarge` | Buttons, chips, keypad |
| `labelMedium` | Chart axes and legends |

All amounts use **tabular figures** (`fontFeatureSettings = "tnum"`) so digits do not jump while counting up.
Body text is never below 14sp. Text scales with system font size; amounts wrap below their label instead of
truncating.

## 4. Shape

| Token | dp | Worth use |
|-------|----|-----------|
| `extraSmall` | 4 | Snackbar, inner corners of grouped rows |
| `small` | 8 | Text fields, menus |
| `medium` | 12 | Chart cards, keypad keys |
| `large` | 16 | List rows (outer corners), FAB |
| `largeIncreased` | 20 | Section cards |
| `extraLarge` | 28 | Bottom sheets, dialogs |
| `extraLargeIncreased` | 32 | Month hero card |
| `extraExtraLarge` | 48 | Landing illustration container |
| `full` | — | Buttons, chips, month switcher, progress |

- **Icon containers** use `MaterialShapes`: categories `Cookie9Sided` (same as Findex), loans `Clover4Leaf`,
  income `Sunny`. Pressing morphs the shape to a circle.
- **Grouped lists**: first/last row 16dp outer corners, 4dp inner corners, 2dp gaps (Findex rule).
- **Brand mark**: a `MaterialShapes.Cookie12Sided` coin with a "W" glyph. It morphs from `Circle` on the
  landing screen.

## 5. Motion

`MaterialExpressiveTheme(motionScheme = MotionScheme.expressive())`. Specs come from `MaterialTheme.motionScheme`,
never ad-hoc `tween` durations (Findex rule), except chart draw-in which uses `defaultEffectsSpec()`.

| Interaction | Spec |
|-------------|------|
| Press, select, toggle | `fastSpatialSpec()` spring with slight overshoot, scale 0.96 on press |
| Layout and size changes | `defaultSpatialSpec()` |
| Color and alpha | `defaultEffectsSpec()` |
| Forward navigation | Shared axis X (slide 10 % + fade) |
| Tab switch | Fade-through (fade + scale from 0.92) |
| Nav pill | Selected tab shows icon + label, icon pops with a bouncy twist; on scroll down all tabs stay visible while the active label hides, the container and icons scale proportionally into a compact pill with a circular active highlight, and the bar shifts closer to the bottom; expands back on scroll up |
| Card → detail | Container transform with `sharedBounds` (see [`02-ARCHITECTURE.md`](02-ARCHITECTURE.md) §4) |
| Back / predictive back | Outgoing screen scales to 0.9 with rounded corners while dragging (Clavis `PredictiveBackContainer`) |
| Month switch | Content slides in the direction of the month (next = from right) + amounts count up |
| Number change | `AnimatedContent` per digit roll, or count-up over the effects spec |
| List first load | Staggered fade + rise, 30 ms per item, max 10 items |
| Charts | Donut sweeps clockwise, bars grow from the baseline, line draws left to right, stacked bars grow from the start |
| FAB menu | `FloatingActionButtonMenu` (Clavis pattern), toggle icon morph `Add` → `Close` |
| Loading | `LoadingIndicator` (expressive) only if > 200 ms |
| Progress | `LinearWavyProgressIndicator` for month used and loan payoff |

**Reduced motion**: when `ANIMATOR_DURATION_SCALE == 0`, shared transitions become plain fades, stagger and
count-up are off, and charts render at the final state. Same helper as Clavis `rememberReducedMotion()`.

## 6. Spacing

8dp grid with a 4dp half step, tokens in `Dimens`: `xxs 2 · xs 4 · sm 8 · md 12 · lg 16 · xl 24 · xxl 32 · xxxl 48`.
Screen gutter 16dp compact, 24dp medium and up. Content max width 840dp. Touch targets ≥ 48dp.

## 7. Bottom sheets

Same component and rules as the siblings:
- `ModalBottomSheet` with `rememberModalBottomSheetState(skipPartiallyExpanded = true)` for **forms**
  (quick-add expense, link EMIs, add income entry): Clavis pattern.
- Default `ModalBottomSheet` (partial first) for **pickers and lists** (month picker, category picker, sort and
  filter): Findex pattern.
- Content: `Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = Dimens.lg).padding(bottom = Dimens.xl))`.
  Every sheet scrolls, so no field or button is lost on short screens, landscape or large fonts. Then:
  `headlineSmall` title, grouped `ListItem`s on `surfaceContainerLow`, primary action as a full-width `Button`
  (min height 48dp).
- A sheet with unsaved input asks before dismiss ("Discard this expense?").

## 7a. Narrow screens

Layouts must hold at 320 dp wide and at 1.5 font scale: amounts shrink (`MoneyText` auto-sizes on one line), chip
rows scroll sideways, and the floating pill drops the selected label below 336 dp of content width. Figures that sit
side by side (month tiles, Vault totals, Insights legends and figures) sit in a `FigureGroup`, which stacks them
under 300 dp of width per unit of font scale. A section header's action drops below a title it does not fit beside.

Text fields for names, lenders and notes use `KeyboardCapitalization.Sentences`, so the soft keyboard starts with a
capital letter.

Every date is picked in `DateDialog` (Material 3 `DatePicker`). Windows shorter than 560 dp type the date instead,
and screens narrower than the 360 dp dialog get it scaled to fit.

## 8. Charts

Drawn with Compose `Canvas`; no chart library. Every chart:
- uses theme roles and `ToneKey` / `MoneyTones`, never raw colors;
- has a visible legend and direct labels when there are 5 or fewer items;
- shows the exact value on tap (tooltip chip), with a ≥ 48dp hit area per bar or slice;
- has `Modifier.semantics { contentDescription = <one-sentence summary> }` and a "View as table" toggle;
- has an empty state ("No expenses yet this month" + add button), never an empty axis frame;
- formats numbers with the currency formatter, axes in short form (₹12k, ₹1.2L for INR).

| Chart | Where | Type |
|-------|-------|------|
| Month / salary flow | Insights, income detail | 100 % stacked bar (EMIs · spent · left) with directly labelled rows: icon, signed amount, % of income. Replaced the vertical waterfall, which collapsed to hairlines when EMIs or spend were 0 |
| Category split | Insights, category detail | Donut, top 4 + Other (no more than 5 slices) |
| Income vs spend | Insights | Grouped bars per month (6 or 12) |
| Will it last | Insights | Burn-up: cumulative spend, dashed daily-average projection, budget ceiling, run-out marker |
| Loan payoff | Loan detail | Line of outstanding balance + paid marker |
| Principal vs interest | Loan detail | Donut, 2 slices |
| Budget | Expenses, category detail | Linear wavy progress per category |

## 9. Component map

| Screen | Key components |
|--------|----------------|
| Landing | Morphing brand mark (`Morph` between `MaterialShapes`), `HorizontalPager` walkthrough with page indicator, large filled `Button` |
| Setup | `OutlinedTextField`s, currency picker sheet, `ButtonGroup` for skip/continue |
| Expenses (start tab) | `TopAppBar` with month switcher pill, month hero `Card` with `LinearWavyProgressIndicator`, upcoming EMI `LazyRow`, day-grouped list, `FloatingActionButtonMenu` |
| Navigation | Floating pill bottom bar (Rewire `FloatingNavBar`): `surfaceContainerHigh`, `CircleShape`, selected item `primaryContainer` with icon + label, others icon-only; outlined icons at rest, rounded when selected |
| Income / Loans lists | Grouped rows with `MaterialShapes` icon, summary header card, `ExtendedFloatingActionButton` |
| Loan detail | Large app bar, payoff wavy progress, charts, schedule list with paid check (shape morph), `SplitButton` mark paid / more |
| Add loan | Full-screen form, live EMI preview card that animates on each change, `SegmentedButton` months/years |
| Expenses | Month header, day sections, `FilterChip` row, swipe to delete + undo snackbar |
| Quick add | Bottom sheet with custom keypad (`ButtonGroup` rows), category chips `LazyRow`, date chip, method chips |
| Insights | `SecondaryTabRow` (Month / 6M / 12M), chart cards |
| Settings | Grouped rows with `Switch`, `ButtonGroup` theme toggle |
