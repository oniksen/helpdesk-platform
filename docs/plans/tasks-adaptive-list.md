# Адаптивность списка задач: план реализации

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Сделать список задач адаптивным: на средних и больших разрешениях показывать карточки сеткой в несколько колонок, на телефоне сохранить компактный вид. Общие контракты, пагинация и обработка ошибок не меняются.

**Architecture:** `TasksPageContentShell` передаёт в `AdaptiveLayoutWrapper` три самостоятельные реализации экрана (`compact`, `medium`, `expanded`). Каждая имеет свой `Scaffold`, шапку, табы, pager, snackbar и обработку ошибок; общими остаются `TaskItemCard`, state/effect и действия. Medium использует `LazyVerticalGrid` с 2 фиксированными колонками, expanded — адаптивную сетку с ограничением ширины области списка. Пагинация по-прежнему запускается из последнего видимого индекса.

**Tech Stack:** Kotlin Multiplatform, Compose Multiplatform, `androidx.compose.foundation.lazy.grid`, `androidx.window.core.layout.WindowSizeClass`, `AdaptiveLayoutWrapper`, Koin, Compose UI tests (jvmTest), detekt.

**Spec:** `docs/superpowers/specs/2026-12-03-tasks-adaptive-list-design.md`.

## Global Constraints

- Вариант вёрстки выбирается по ширине окна: compact < 600 dp, medium 600–839 dp, expanded ≥ 840 dp.
- Medium — `GridCells.Fixed(2)`; expanded — `GridCells.Adaptive(minSize = 300.dp)` с `widthIn(max = 1440.dp)` и центрированием только области списка. `TopAppBar` и табы остаются на всю ширину.
- Число колонок считается по ширине области списка, а не окна; навигационный drawer/rail потребляет часть ширины.
- Тег `tasks_list` остаётся на прокручиваемом контейнере (LazyColumn и LazyVerticalGrid), `tasks_grid` — на внешней обёртке сетки, `tasks_loading` — на индикаторе загрузки.
- `TaskItemCard` не дублируется; допускается опциональный параметр формы с сохранением текущего поведения по умолчанию.
- Имена тестов — английская фраза в backticks, сообщения ассертов — на русском.
- `./gradlew allTests` и `./gradlew detekt` должны проходить; перед PR — `./gradlew generateCoverageBadge`.

## Review Focus

- Expanded-ветка на окне 840 dp даёт 1 колонку, если минимальная ширина колонки выбрана слишком большой — критерий medium/expanded «используются» тогда выполняется формально.
- `TasksPaginationUiTest` на 768 dp внезапно попадает в medium-сетку, и `performScrollToNode` должен по-прежнему находить тег `tasks_list`.
- Интеграционный тест, передающий `windowSizeClass` 1000 dp при поверхности 411 dp, запускает expanded-ветку на слишком узком холсте и делает проверку числа колонок бессмысленной.
- Footer «Конец списка» в сетке, если не занять всю ширину через `GridItemSpan`, выглядит ячейкой и ломает скролл-наблюдатель.
- Дублирование обвязки в трёх экранах со временем расходится — важно не потерять snackbar и обработку критической ошибки в новых экранах.

---

### Task 1: Сделать `AdaptiveLayoutWrapper` тестируемым по ширине

**Files:**
- Modify: `core/uiadaptive/src/commonMain/kotlin/AdaptiveLayoutWrapper.kt`

**Interfaces:**
- Produces: `AdaptiveLayoutWrapper(state, effect, compact, medium, expanded, windowSizeClass = currentWindowAdaptiveInfoV2().windowSizeClass)` и аналог без state/effect.

- [ ] **Step 1: Добавить опциональный параметр `windowSizeClass` в обе перегрузки, сохранив текущее значение по умолчанию.**
- [ ] **Step 2: Запустить `./gradlew :core:uiadaptive:compileKotlinJvm` и убедиться, что сборка зелёная.**
- [ ] **Step 3: Закоммитить.**

```bash
git add core/uiadaptive/src/commonMain/kotlin/AdaptiveLayoutWrapper.kt
git commit -m "Добавить опциональный WindowSizeClass в AdaptiveLayoutWrapper" -m "- Значение по умолчанию сохранено.
- Позволяет тестам явно выбирать ветку вёрстки."
```

### Task 2: Добавить параметр формы в `TaskItemCard`

**Files:**
- Modify: `features/tasks/impl/src/commonMain/kotlin/presentation/screen/shared/card/TaskItemCard.kt`

**Interfaces:**
- Produces: `TaskItemCard(data, listPosition, shape: Shape? = null)`; при `null` форма вычисляется как сейчас.

- [ ] **Step 1: Добавить опциональный параметр `shape` и использовать его вместо вычисленной формы, если передан.**
- [ ] **Step 2: Запустить `./gradlew :features:tasks:impl:jvmTest --tests "presentation.screen.compact.TasksPageContentCompactTest"` и убедиться, что тесты проходят.**
- [ ] **Step 3: Закоммитить.**

```bash
git add features/tasks/impl/src/commonMain/kotlin/presentation/screen/shared/card/TaskItemCard.kt
git commit -m "Добавить опциональную форму карточки задачи" -m "- Существующие вызовы работают без изменений."
```

### Task 3: Общий composable сетки задач

**Files:**
- Create: `features/tasks/impl/src/commonMain/kotlin/presentation/screen/shared/TasksGrid.kt`

**Interfaces:**
- Consumes: `List<TaskModel>`, `hasNextPage`, `onLastVisibleIndexChange`.
- Produces: `TasksGrid(list, hasNextPage, onLastVisibleIndexChange, columns, modifier)`; тег `tasks_list` на `LazyVerticalGrid`, `tasks_loading` на индикаторе, внешняя обёртка с тегом `tasks_grid`.

- [ ] **Step 1: Написать composable с `LazyVerticalGrid`, наблюдателем последнего видимого индекса, единым скруглением карточек (24 dp) и footer-элементами на всю ширину.**
- [ ] **Step 2: Вынести константу `TASKS_GRID_TEST_TAG`.**
- [ ] **Step 3: Запустить `./gradlew :features:tasks:impl:compileKotlinJvm` и убедиться, что сборка зелёная.**
- [ ] **Step 4: Закоммитить.**

```bash
git add features/tasks/impl/src/commonMain/kotlin/presentation/screen/shared/TasksGrid.kt
git commit -m "Добавить composable сетки задач" -m "- Общий контейнер для medium и expanded.
- Пагинация через последний видимый индекс."
```

### Task 4: Экран medium

**Files:**
- Create: `features/tasks/impl/src/commonMain/kotlin/presentation/screen/medium/TasksPageContentMedium.kt`

**Interfaces:**
- Consumes: `TasksPageState`, `SharedFlow<TasksPageEffect>`, `LocalTasksPageActions`.
- Produces: `TasksPageContentMedium(state, effect)` со своим `Scaffold`, шапкой, табами, pager, snackbar, обработкой критической ошибки и сеткой 2 колонки.

- [ ] **Step 1: Скопировать обвязку из `TasksPageContentCompact` и заменить `TasksList` на `TasksGrid(columns = GridCells.Fixed(2))`.**
- [ ] **Step 2: Убедиться, что `./gradlew :features:tasks:impl:compileKotlinJvm` зелёный.**
- [ ] **Step 3: Закоммитить.**

```bash
git add features/tasks/impl/src/commonMain/kotlin/presentation/screen/medium/TasksPageContentMedium.kt
git commit -m "Добавить экран задач для medium-разрешений" -m "- Сетка из 2 колонок.
- Собственная обвязка экрана."
```

### Task 5: Экран expanded

**Files:**
- Create: `features/tasks/impl/src/commonMain/kotlin/presentation/screen/expanded/TasksPageContentExpanded.kt`

**Interfaces:**
- Consumes: те же, что у medium.
- Produces: `TasksPageContentExpanded(state, effect)` с адаптивной сеткой и `widthIn(max = 1440.dp)` для области списка.

- [ ] **Step 1: Скопировать обвязку из compact и заменить список на `TasksGrid` с `GridCells.Adaptive(minSize = 300.dp)` и ограничением ширины области списка.**
- [ ] **Step 2: Проверить сборку `./gradlew :features:tasks:impl:compileKotlinJvm`.**
- [ ] **Step 3: Закоммитить.**

```bash
git add features/tasks/impl/src/commonMain/kotlin/presentation/screen/expanded/TasksPageContentExpanded.kt
git commit -m "Добавить экран задач для expanded-разрешений" -m "- Адаптивная сетка с ограничением ширины.
- Собственная обвязка экрана."
```

### Task 6: Подключить варианты в `TasksPage`

**Files:**
- Modify: `features/tasks/impl/src/commonMain/kotlin/presentation/screen/TasksPage.kt`

**Interfaces:**
- Produces: `TasksPage(tasksPageViewModel, windowSizeClass = currentWindowAdaptiveInfoV2().windowSizeClass)` и `TasksPageContentShell(state, effect, windowSizeClass = ...)` с передачей `medium` и `expanded`.

- [ ] **Step 1: Добавить опциональный параметр `windowSizeClass` в `TasksPage` и `TasksPageContentShell`.**
- [ ] **Step 2: Передать `medium` и `expanded` в `AdaptiveLayoutWrapper`.**
- [ ] **Step 3: Проверить сборку `./gradlew :features:tasks:impl:compileKotlinJvm`.**
- [ ] **Step 4: Закоммитить.**

```bash
git add features/tasks/impl/src/commonMain/kotlin/presentation/screen/TasksPage.kt
git commit -m "Подключить medium и expanded варианты списка задач" -m "- Маршрутизация через AdaptiveLayoutWrapper.
- Добавлен опциональный WindowSizeClass для тестов."
```

### Task 7: UI-тесты medium и expanded

**Files:**
- Create: `features/tasks/impl/src/jvmTest/kotlin/presentation/screen/medium/TasksPageContentMediumTest.kt`
- Create: `features/tasks/impl/src/jvmTest/kotlin/presentation/screen/expanded/TasksPageContentExpandedTest.kt`

**Interfaces:**
- Consumes: `TasksPageContentMedium`, `TasksPageContentExpanded`, `TASKS_GRID_TEST_TAG`, `TASKS_LIST_TEST_TAG`.

- [ ] **Step 1: Написать тест medium: при поверхности 700 dp сетка отрисовывается, первые две карточки в одной строке, поля карточки видны.**
- [ ] **Step 2: Написать тест expanded: при 1000 dp сетка отрисовывается, footer занимает всю ширину, число колонок проверяется по bounds.**
- [ ] **Step 3: Запустить новые тесты и убедиться, что они проходят.**
- [ ] **Step 4: Закоммитить.**

```bash
git add features/tasks/impl/src/jvmTest/kotlin/presentation/screen/medium features/tasks/impl/src/jvmTest/kotlin/presentation/screen/expanded
git commit -m "Добавить UI-тесты medium и expanded списка задач" -m "- Проверены сетка и поля карточки.
- Проверен footer на всю ширину."
```

### Task 8: Тест маршрутизации оболочки

**Files:**
- Create: `features/tasks/impl/src/jvmTest/kotlin/presentation/screen/TasksPageContentShellTest.kt`

**Interfaces:**
- Consumes: `TasksPageContentShell`, `TASKS_LIST_TEST_TAG`, `TASKS_GRID_TEST_TAG`.

- [ ] **Step 1: Написать тесты: 400 dp → `tasks_list`, 700 dp → `tasks_grid`, 1000 dp → `tasks_grid`.**
- [ ] **Step 2: Запустить тест и убедиться, что он проходит.**
- [ ] **Step 3: Закоммитить.**

```bash
git add features/tasks/impl/src/jvmTest/kotlin/presentation/screen/TasksPageContentShellTest.kt
git commit -m "Добавить тест маршрутизации вёрстки списка задач" -m "- Проверены compact, medium и expanded ветки."
```

### Task 9: Пагинация в сетке

**Files:**
- Modify: `features/tasks/impl/src/jvmTest/kotlin/presentation/screen/TasksPaginationUiTest.kt`

**Interfaces:**
- Consumes: `TasksPage`, `TASKS_LIST_TEST_TAG`.

- [ ] **Step 1: Закрепить `windowSizeClass` medium для сценария 768 dp (или разделить на compact и medium сценарии).**
- [ ] **Step 2: Добавить сценарий expanded (1000 dp) и убедиться, что страницы подгружаются без пропусков.**
- [ ] **Step 3: Запустить `TasksPaginationUiTest` и убедиться, что он проходит.**
- [ ] **Step 4: Закоммитить.**

```bash
git add features/tasks/impl/src/jvmTest/kotlin/presentation/screen/TasksPaginationUiTest.kt
git commit -m "Обновить тесты пагинации для широких разрешений" -m "- Покрыты medium и expanded варианты.
- Страницы подгружаются без пропусков."
```

### Task 10: Превью и detekt

**Files:**
- Modify/Create: preview files in `features/tasks/impl/src/jvmMain/kotlin/presentation/screen/medium` and `.../expanded`.

**Interfaces:**
- Consumes: `TasksPageContentMedium`, `TasksPageContentExpanded`, `PreviewWrapper`.

- [ ] **Step 1: Добавить превью для medium и expanded экранов.**
- [ ] **Step 2: Запустить `./gradlew detekt` и устранить замечания.**
- [ ] **Step 3: Запустить `./gradlew :features:tasks:impl:jvmTest`.**
- [ ] **Step 4: Обновить бейдж покрытия `./gradlew generateCoverageBadge` и закоммитить.**
- [ ] **Step 5: Проверить `git status --short`.**

```bash
git add coverage-badge.svg
git commit -m "Обновить бейдж покрытия" -m "- Пересчёт после добавления тестов адаптивности."
```

---

План complete and saved to `docs/plans/tasks-adaptive-list.md`. Пожалуйста, просмотрите план. Does it capture what you want? Начинаю реализацию после вашего подтверждения.