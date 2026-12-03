# Tasks List Error Handling Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Привести список задач к #110: 400 показывает предупреждение вместо списка, snackbar и останавливает polling; остальные ошибки сохраняют список и показывают только snackbar; успешный пустой список ошибкой не считается.

**Architecture:** Обработка ошибок страницы выносится в явный `onPageLoadError` во `TasksPageViewModel`: тип `AppException.TasksException` определяет критичность, остальные ошибки не меняют данные списка. Повтор сетевых ошибок и 5xx остаётся за `HttpRequestRetry` в `KtorClientImpl`; UI не добавляет ручной retry. Поведение закрепляется unit-тестами ViewModel и UI-тестами.

**Tech Stack:** Kotlin Multiplatform, Compose Multiplatform, kotlinx.coroutines, Ktor (включая `HttpRequestRetry`), Koin, kotlinx-coroutines-test, JUnit.

**Spec:** дизайн-документ `docs/superpowers/specs/2026-12-02-tasks-list-error-handling-design.md` удалён после завершения по решению пользователя; принятые решения зафиксированы в задачах этого плана.

## Global Constraints

- Kotlin 2.4.20, общий код в `commonMain`, UI на Compose Multiplatform.
- Критическая ошибка — только `AppException.TasksException` (HTTP 400). Пустой успешный `TasksPage` ошибкой не является.
- Кнопки повтора в UI нет: сетевые ошибки и 5xx повторяет `HttpRequestRetry` в `KtorClientImpl` (5 попыток, exponential backoff).
- Публичные контракты `TasksRepository`, `TasksPageState`, `TasksPageEffect` не меняются.
- Имена тестов — английская фраза в backticks, сообщения ассертов — на русском.
- Комментарии в коде — на русском.
- `./gradlew allTests` и `./gradlew detekt` должны проходить.
- Перед PR — `./gradlew generateCoverageBadge` и коммит `coverage-badge.svg`.

## Review Focus

- 400 после успешно загруженной страницы: список заменяется предупреждением, polling останавливается, старые элементы не показываются.
- Успешный пустой список: нет предупреждения и snackbar, polling продолжается.
- Одинаковая некритичная ошибка каждые 5 секунд: snackbar показывается один раз, polling продолжается.
- 400 на первой странице: предупреждение и snackbar, приложение не падает, новых запросов нет.
- Некритичная ошибка второй страницы: элементы первой остаются видимыми и доступными для скролла.

---

## File Structure

- `features/tasks/impl/src/commonMain/kotlin/presentation/viewmodel/TasksPageViewModel.kt` — классификация ошибок, сообщения, дедупликация snackbar, остановка polling.
- `features/tasks/impl/src/commonTest/kotlin/presentation/viewmodel/TasksPageViewModelTest.kt` — unit-тесты поведения ViewModel с фейковым репозиторием.
- `features/tasks/impl/src/jvmTest/kotlin/presentation/screen/compact/TasksPageContentCompactTest.kt` — UI-тесты предупреждения, snackbar и сохранения списка.
- `features/tasks/impl/src/commonMain/kotlin/data/repository/TasksRepositoryImpl.kt` — разбор 400 без превышения `ThrowsCount`.
- `features/tasks/impl/src/jvmMain/kotlin/utils/PreviewBuilder.kt` — переименованный `PreviewData.kt`.
- `features/tasks/impl/src/jvmMain/kotlin/presentation/screen/compact/PreviewWrapper.kt` — файл, перенесённый в свой пакет.
- `coverage-badge.svg` — обновляется перед PR.

---

### Task 0: Зафиксировать дизайн и план

**Files:**
- Create: `docs/superpowers/specs/2026-12-02-tasks-list-error-handling-design.md`
- Create: `docs/superpowers/plans/2026-12-02-tasks-list-error-handling.md`

**Interfaces:**
- Consumes: согласованное описание #110.
- Produces: закоммиченные дизайн и план, на которые ссылаются задачи 1–4.

- [ ] **Step 1: Закоммитить документы**

```bash
git add docs/superpowers/specs/2026-12-02-tasks-list-error-handling-design.md docs/superpowers/plans/2026-12-02-tasks-list-error-handling.md
git commit -m "Добавить дизайн и план ошибок списка" -m "- Зафиксированы сценарии критических и некритичных ошибок.
- Добавлен план реализации с тестами и проверками."
```

---

### Task 1: Явная обработка ошибок и unit-тесты ViewModel

**Files:**
- Modify: `features/tasks/impl/src/commonMain/kotlin/presentation/viewmodel/TasksPageViewModel.kt`
- Create: `features/tasks/impl/src/commonTest/kotlin/presentation/viewmodel/TasksPageViewModelTest.kt`

**Interfaces:**
- Consumes: `TasksRepository.loadPage(...)`, `NetworkResult`, `AppException`, `TasksPage`, `TasksPageEffect.ShowSnackBar`.
- Produces: `TasksPageViewModel(tasksRepository, navigator, dispatcher: CoroutineDispatcher = Dispatchers.Default)`, `onPageLoadError(error: AppException)`, `toUserMessage(): String`, константа `CRITICAL_LIST_ERROR_MESSAGE = "Не удалось загрузить список задач"`.

- [ ] **Step 1: Написать падающие тесты на понятное сообщение и дедупликацию snackbar**

Создать `TasksPageViewModelTest.kt`. На класс повесить `@OptIn(ExperimentalCoroutinesApi::class)`: `setMain` и `UnconfinedTestDispatcher` требуют opt-in. В тесте использовать фейковый репозиторий, `UnconfinedTestDispatcher(testScheduler)` для `Dispatchers.Main` и тот же диспетчер передавать в ViewModel.

```kotlin
@Test
fun `shows a friendly message for a server error`() = runTest {
    val repository = FakeTasksRepository { _, _ ->
        NetworkResult.Error(AppException.Network.ServerError(500, "Ошибка сервера: 500"))
    }
    val viewModel = createViewModel(repository)
    val effects = collectEffects(viewModel)
    runCurrent()

    assertEquals(
        listOf("Сервис временно недоступен"),
        effects.filterIsInstance<TasksPageEffect.ShowSnackBar>().map { it.message },
        "Snackbar не должен показывать технический текст ошибки",
    )
}

@Test
fun `does not repeat the same snackbar while the error persists`() = runTest {
    val repository = FakeTasksRepository { _, _ ->
        NetworkResult.Error(AppException.Network.NoInternet())
    }
    val viewModel = createViewModel(repository)
    val effects = collectEffects(viewModel)
    runCurrent()
    advanceTimeBy(5_000)
    runCurrent()
    advanceTimeBy(5_000)
    runCurrent()

    assertEquals(
        1,
        effects.filterIsInstance<TasksPageEffect.ShowSnackBar>().size,
        "Одинаковая ошибка при polling не должна повторять snackbar",
    )
}
```

В `@AfterTest` вызывать `Dispatchers.resetMain()`, чтобы не влиять на соседние тесты.

Вспомогательные функции теста:

```kotlin
private fun TestScope.createViewModel(repository: TasksRepository): TasksPageViewModel {
    val dispatcher = UnconfinedTestDispatcher(testScheduler)
    Dispatchers.setMain(dispatcher)
    return TasksPageViewModel(
        tasksRepository = repository,
        navigator = NoopAppNavigator,
        dispatcher = dispatcher,
    )
}

private fun TestScope.collectEffects(
    viewModel: TasksPageViewModel,
): List<TasksPageEffect> {
    val effects = mutableListOf<TasksPageEffect>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
        viewModel.effect.collect { effects += it }
    }
    return effects
}
```

`NoopAppNavigator` реализовать по образцу `TasksPaginationUiTest`:

```kotlin
private object NoopAppNavigator : AppNavigator {
    override fun navigate(route: NavKey) = Unit
    override fun popBackStack() = Unit
    override fun navigateAndClearBackStack(route: NavKey) = Unit
}
```

Фейковый репозиторий фиксирует номера страниц:

```kotlin
private class FakeTasksRepository(
    private val result: (page: Int, attempt: Int) -> NetworkResult<TasksPage>,
) : TasksRepository {
    val requestedPages = mutableListOf<Int>()

    override suspend fun loadPage(
        page: Int,
        pageSize: Int,
        filters: Filters,
        sort: Sort,
    ): NetworkResult<TasksPage> {
        requestedPages += page
        return result(page, requestedPages.count { it == page })
    }

    override suspend fun loadTaskDetails(taskId: Int): NetworkResult<TaskDetails> =
        error("Не используется в тестах")

    override suspend fun loadTasksMeta(): NetworkResult<TasksMeta> =
        NetworkResult.Success(TasksMeta.EMPTY)
}
```

- [ ] **Step 2: Запустить тесты и убедиться, что они падают**

Run: `.\gradlew :features:tasks:impl:jvmTest --tests "presentation.viewmodel.TasksPageViewModelTest"`

Expected: FAIL — в snackbar приходит технический текст, а одинаковая ошибка повторяется несколько раз.

- [ ] **Step 3: Реализовать явную обработку ошибок в `TasksPageViewModel`**

Добавить в конструктор `private val dispatcher: CoroutineDispatcher = Dispatchers.Default` и заменить `scope.launch(Dispatchers.Default)` на `scope.launch(dispatcher)`.

Инициализировать `pollingJob` через `CoroutineStart.LAZY`, а затем запускать его:

```kotlin
pollingJob = scope.launch(start = CoroutineStart.LAZY) {
    // текущий init-блок
}
pollingJob?.start()
```

Это устраняет гонку: при мгновенном ответе 400 дочерняя корутина загрузки может вызвать `onPageLoadError` раньше, чем `pollingJob` получит значение. Без ленивого старта `pollingJob?.cancel()` в тесте и на быстром диспетчере может не сработать.

Вынести обработку ошибок страницы и общий показ snackbar:

```kotlin
private fun onPageLoadError(error: AppException) {
    if (uiState.value.listError != null) return
    showSnackBar(error.toUserMessage())
    if (error is AppException.TasksException) {
        pollingJob?.cancel()
        updateState { copy(listError = CRITICAL_LIST_ERROR_MESSAGE) }
    }
}

private fun onTasksMetaError(error: AppException) {
    showSnackBar(error.toUserMessage())
}

private fun showSnackBar(message: String) {
    val previous = lastShownErrorMessage.value
    if (previous == message) return
    if (!lastShownErrorMessage.compareAndSet(previous, message)) return
    updateEffect { TasksPageEffect.ShowSnackBar(message = message) }
}
```

Хранить последнее сообщение в `MutableStateFlow<String?>`, чтобы обращения из разных корутин были безопасными. При успешной загрузке страницы сбрасывать его в `null`.

В success-ветке `loadPage` перед обновлением состояния проверять, что критическая ошибка ещё не установлена:

```kotlin
?.let { result ->
    if (uiState.value.listError != null) return@let
    lastShownErrorMessage.value = null
    // существующее обновление currentList и hasNextPage
}
```

Это защищает от гонки: запрос, начатый до 400, может завершиться успехом позже и не должен стирать предупреждение и возвращать список.

Добавить приватное расширение:

```kotlin
private fun AppException.toUserMessage(): String = when (this) {
    is AppException.TasksException -> CRITICAL_LIST_ERROR_MESSAGE
    is AppException.Network.NoInternet -> "Нет подключения к интернету"
    is AppException.Network.Timeout -> "Время ожидания истекло"
    is AppException.Network.ServerError -> "Сервис временно недоступен"
    else -> "Не удалось загрузить задачи"
}
```

В `init` для `loadTasksMeta()` использовать `onTasksMetaError`, для `loadPage(...)` — `onPageLoadError`. Пустой успешный ответ не должен вызывать ни один из обработчиков ошибок.

- [ ] **Step 4: Запустить тесты и убедиться, что они проходят**

Run: `.\gradlew :features:tasks:impl:jvmTest --tests "presentation.viewmodel.TasksPageViewModelTest"`

Expected: PASS.

- [ ] **Step 5: Добавить регрессионные тесты критической и некритичной ошибок**

Добавить в тот же тестовый класс:

1. `stops polling after a critical list error` — репозиторий всегда возвращает `NetworkResult.Error(AppException.TasksException.ListIncorrectProp())`; после `runCurrent()` и `advanceTimeBy(10_000)` число вызовов `loadPage` не увеличивается, `uiState.value.listError` не `null`.
2. `sets the critical error when a later page fails with 400` — страница 1 успешна, страница 2 возвращает `TasksException`; после `sendIntent(TasksPageIntent.LastVisibleIndexChanged(9))` и `runCurrent()` `listError` не `null`, новых запросов после `advanceTimeBy(10_000)` нет.
3. `keeps loaded tasks when the next page fails with a network error` — страница 1 успешна, страница 2 возвращает `NoInternet`; после перехода на страницу 2 `currentList.size == 10`, `listError == null`, snackbar отправлен.
4. `does not stop polling when the list is successfully empty` — репозиторий возвращает успешный `TasksPage` с пустым `data`; `listError == null`, snackbar нет, после `advanceTimeBy(5_000)` запросов стало больше.

Для перехода на вторую страницу использовать `TasksPageIntent.LastVisibleIndexChanged(9)`: при `DEFAULT_PAGE_SIZE = 10` и пороге 3 это даёт страницу 2.

- [ ] **Step 6: Запустить все тесты ViewModel**

Run: `.\gradlew :features:tasks:impl:jvmTest --tests "presentation.viewmodel.TasksPageViewModelTest"`

Expected: PASS для всех тестов класса.

- [ ] **Step 7: Закоммитить**

```bash
git add features/tasks/impl/src/commonMain/kotlin/presentation/viewmodel/TasksPageViewModel.kt features/tasks/impl/src/commonTest/kotlin/presentation/viewmodel/TasksPageViewModelTest.kt
git commit -m "Закрепить обработку ошибок списка задач" -m "- Добавлена явная обработка критических и некритичных ошибок списка.
- Добавлены unit-тесты ошибок загрузки, пустого списка и остановки polling.
- Технические тексты ошибок заменены понятными сообщениями."
```

---

### Task 2: UI-тесты предупреждения, snackbar и сохранения списка

**Files:**
- Modify: `features/tasks/impl/src/jvmTest/kotlin/presentation/screen/compact/TasksPageContentCompactTest.kt`

**Interfaces:**
- Consumes: `TasksPageState(currentList, listError)`, `TasksPageEffect.ShowSnackBar(message)`, `TasksPageContentCompact`.
- Produces: UI-тесты, подтверждающие, что `listError` скрывает список, а snackbar без `listError` список не скрывает.

- [ ] **Step 1: Переименовать существующий тест предупреждения**

Переименовать `shows the error instead of the task list` в `shows the warning instead of the task list on a critical error`. Assertions не менять: при `listError != null` узел `TASKS_LIST_TEST_TAG` отсутствует, текст ошибки отображается.

- [ ] **Step 2: Добавить тест сохранения списка при snackbar**

```kotlin
@Test
fun `keeps the task list when a snackbar is shown`() = runComposeUiTest {
    val effect = MutableSharedFlow<TasksPageEffect>(extraBufferCapacity = 1)
    setContent {
        TasksScreen(
            state = TasksPageState(
                currentList = listOf(task),
                hasNextPage = false,
            ),
            effect = effect,
        )
    }

    waitForIdle()
    effect.tryEmit(TasksPageEffect.ShowSnackBar(SNACKBAR_MESSAGE))

    waitUntilAtLeastOneExists(hasText(SNACKBAR_MESSAGE), timeoutMillis = 3_000L)
    onNodeWithTag(TASKS_LIST_TEST_TAG).assertIsDisplayed()
}
```

- [ ] **Step 3: Запустить UI-тесты**

Run: `.\gradlew :features:tasks:impl:jvmTest --tests "presentation.screen.compact.TasksPageContentCompactTest"`

Expected: PASS. Тест сохранения списка должен проходить на текущем UI, потому что некритичная ошибка не выставляет `listError`.

- [ ] **Step 4: Закоммитить**

```bash
git add features/tasks/impl/src/jvmTest/kotlin/presentation/screen/compact/TasksPageContentCompactTest.kt
git commit -m "Добавить UI-тесты ошибок списка задач" -m "- Проверено, что предупреждение скрывает список только при критической ошибке.
- Добавлен тест сохранения списка при показе snackbar."
```

---

### Task 3: Починить `detekt` в модуле задач

**Files:**
- Modify: `features/tasks/impl/src/commonMain/kotlin/data/repository/TasksRepositoryImpl.kt`
- Modify: `features/tasks/impl/src/commonMain/kotlin/presentation/screen/shared/errors/ListLoadErrorText.kt`
- Modify: `features/tasks/impl/src/commonTest/kotlin/data/repository/TasksPageRepositoryTest.kt`
- Rename: `features/tasks/impl/src/jvmMain/kotlin/utils/PreviewData.kt` → `features/tasks/impl/src/jvmMain/kotlin/utils/PreviewBuilder.kt`
- Move: `features/tasks/impl/src/jvmMain/kotlin/utils/PreviewWrapper.kt` → `features/tasks/impl/src/jvmMain/kotlin/presentation/screen/compact/PreviewWrapper.kt`

**Interfaces:**
- Consumes: `AppException.TasksException`, `AppException.Network.ServerError`.
- Produces: `private fun badRequestException(errorCode: String?): AppException`; файлы превью с корректными именами и пакетами.

- [ ] **Step 1: Вынести маппинг 400 в отдельную функцию**

В `TasksRepositoryImpl.loadPage` оставить два `throw`: один для 400, один для остальных неуспешных статусов. Разбор кода ошибки вынести в приватную функцию:

```kotlin
private fun badRequestException(errorCode: String?): AppException = when (errorCode) {
    "incorrect_prop" -> AppException.TasksException.ListIncorrectPaginationProp()
    else -> AppException.TasksException.ListIncorrectProp()
}
```

В блоке 400 заменить `when` на `throw badRequestException(errorCode)`.

- [ ] **Step 2: Добавить перевод строки в конец файлов**

Добавить завершающий перевод строки в `ListLoadErrorText.kt` и `TasksPageRepositoryTest.kt`; сейчас `detekt` сообщает `NewLineAtEndOfFile`.

- [ ] **Step 3: Переименовать и перенести файлы превью**

```bash
git mv features/tasks/impl/src/jvmMain/kotlin/utils/PreviewData.kt features/tasks/impl/src/jvmMain/kotlin/utils/PreviewBuilder.kt
git mv features/tasks/impl/src/jvmMain/kotlin/utils/PreviewWrapper.kt features/tasks/impl/src/jvmMain/kotlin/presentation/screen/compact/PreviewWrapper.kt
```

`PreviewWrapper` уже объявлен в пакете `presentation.screen.compact`, поэтому после переноса `InvalidPackageDeclaration` исчезнет. Импорт `utils.previewPageData` в `TasksPageContentCompactPreview.kt` не меняется.

- [ ] **Step 4: Запустить `detekt`**

Run: `.\gradlew detekt`

Expected: BUILD SUCCESSFUL, пять прежних замечаний отсутствуют.

- [ ] **Step 5: Запустить тесты модуля**

Run: `.\gradlew :features:tasks:impl:jvmTest`

Expected: PASS.

- [ ] **Step 6: Закоммитить**

```bash
git add features/tasks/impl/src/commonMain/kotlin/data/repository/TasksRepositoryImpl.kt features/tasks/impl/src/commonMain/kotlin/presentation/screen/shared/errors/ListLoadErrorText.kt features/tasks/impl/src/commonTest/kotlin/data/repository/TasksPageRepositoryTest.kt features/tasks/impl/src/jvmMain/kotlin/utils/PreviewBuilder.kt features/tasks/impl/src/jvmMain/kotlin/presentation/screen/compact/PreviewWrapper.kt
git commit -m "Починить detekt в модуле задач" -m "- Уменьшено число throw в загрузке страницы.
- Исправлены имена файлов превью и их пакеты.
- Добавлены завершающие переводы строк."
```

---

### Task 4: Полный прогон проверок и бейдж покрытия

**Files:**
- Modify: `coverage-badge.svg`

**Interfaces:**
- Consumes: все изменения задач 1–3.
- Produces: подтверждение `allTests` и `detekt`, обновлённый бейдж.

- [ ] **Step 1: Прогнать все тесты**

Run: `.\gradlew allTests`

Expected: BUILD SUCCESSFUL.

- [ ] **Step 2: Прогнать линтер**

Run: `.\gradlew detekt`

Expected: BUILD SUCCESSFUL.

- [ ] **Step 3: Обновить бейдж покрытия**

Run: `.\gradlew generateCoverageBadge`

Expected: `coverage-badge.svg` обновлён.

- [ ] **Step 4: Закоммитить бейдж**

```bash
git add coverage-badge.svg
git commit -m "Обновить бейдж покрытия" -m "- Пересчитан процент покрытия после добавления тестов."
```

- [ ] **Step 5: Проверить рабочее дерево**

Run: `git status --short`

Expected: пустой вывод.
