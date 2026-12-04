# Экран деталей задачи: план реализации

> **Для исполняющего агента:** ОБЯЗАТЕЛЬНЫЙ SUB-SKILL — `superpowers:subagent-driven-development` (режим sub-agents driven). Модель суб-агентов: `opencode go/Hy4 flash free` (бесплатная); если недоступна — фолбэк `opencode go/Beam Contributor (Low)`. Ревью после каждой задачи выполняет агент-оркестратор, запустивший исполнение, не меняя модель. Шаги отмечены чекбоксами `- [ ]`.

**Goal:** Добавить в `features/tasks` экран деталей задачи с навигацией из списка, загрузкой `TaskDetails`/`TasksMeta`/пользователей сервиса, шкалой статусов, индикатором свежести, FAB-меню действий и preview-наборами.

**Architecture:** Экран живёт в том же фича-модуле `features/tasks`, что и список. Presentation делится на `presentation/list`, `presentation/details` и `presentation/shared`. Общее состояние выбранной задачи хранится в `TasksSelectionStore`, который создаёт singleton `TasksModule`. Данные пользователей загружает отдельный `UsersRepository` по `serviceId` задачи.

**Tech Stack:** Kotlin Multiplatform (`commonMain`), Compose Multiplatform, Material 3 (`1.12.0-alpha03`), Koin, Navigation3, Ktor, kotlinx.serialization, kotlinx.datetime, kotlin-test, ktor-client-mock, Compose UI Test (JVM), Gradle.

**Spec:** `docs/superpowers/specs/2026-12-04-task-details-screen-design.md`

## Global Constraints

- Ветка `feature/task-details-page`; работать в ней.
- Production-код — в `features/tasks/impl` и `features/tasks/api`; новых Gradle-модулей не создавать.
- Код в `commonMain`, API/Impl-разделение; `data`, `domain`, `presentation` — на своих местах.
- `safeNetworkCall`, `NetworkResult`, `AppException`, `KtorClient` не менять.
- Пользователи: `GET https://helpdesk.lpmti.ru/help-desk/v3/users/service/{serviceId}`; `serviceId` — сегмент пути.
- Порядок статусов задаёт бэкенд; клиент не сортирует, а сохраняет последовательность `meta/statuses`.
- В дереве статусов показываются только названия статусов, без комментариев.
- Все цвета — из `MaterialTheme.colorScheme`, кроме цвета категории с сервера, цветов свежести и чёрной кнопки закрытия/завершения.
- Hero-карточка: фон `primaryContainer`, контент `onPrimaryContainer`.
- До появления домена действий нажатие действия показывает snackbar «В разработке».
- Имена тестов — английская фраза в backticks, нижний регистр, без точки; сообщения ассертов — на русском с входными данными.
- Комментарии в коде — на русском; `kotlin.code.style=official`.
- Перед PR — `./gradlew generateCoverageBadge` и коммит `coverage-badge.svg`.
- Коммит: один `-m` на заголовок (≤40 символов, без точки) и один `-m` на весь список пунктов (`- `, точка в конце), без пустых строк между пунктами.
- После завершения работ дизайн-документ удаляется по подтверждению пользователя.

## Review Focus

- Переход из списка открывает детали с тем же `taskId`, а назад возвращает к списку — тест `navigates to details with the tapped task id` в Task 5.
- Пользователи запрашиваются по `serviceId` задачи, а не по `taskId`; при `serviceId = 0` запроса нет — тесты `requests users by task service id` и `does not request users for zero service id` в Task 3 и Task 4.
- Исполнитель не показывается, если `id` не найден среди пользователей сервиса — тест `hides assignee when the user is missing` в Task 4.
- Шкала статусов сохраняет порядок бэкенда, не превышает 4 шага и помечает текущий статус — тесты `keeps backend status order`, `limits timeline to four steps`, `marks current status` в Task 4.
- Границы свежести: ровно 1 минута, 24 часа и 3 дня не должны попадать в соседний интервал — тесты `uses exact freshness boundaries` в Task 4.
- Ошибка деталей даёт критическое состояние и snackbar, ошибка пользователей — только snackbar и сохранённые детали — тесты `shows error state when details fail` и `keeps details when users fail` в Task 4.
- Реструктуризация не ломает сборку, тесты и preview — `jvmTest` и `detekt` в Task 1.

---

## Task 1: Реструктуризация пакетов модуля задач

**Files:**
- Move: `features/tasks/impl/src/commonMain/kotlin/presentation/screen/TasksPage.kt` → `presentation/list/screen/TasksPage.kt`
- Move: `features/tasks/impl/src/commonMain/kotlin/presentation/screen/compact/TasksPageContentCompact.kt` → `presentation/list/screen/compact/TasksPageContentCompact.kt`
- Move: `features/tasks/impl/src/commonMain/kotlin/presentation/screen/shared/bars/AnimatedTabBar.kt` → `presentation/shared/bars/AnimatedTabBar.kt`
- Move: `features/tasks/impl/src/commonMain/kotlin/presentation/screen/shared/card/TaskItemCard.kt` → `presentation/shared/card/TaskItemCard.kt`
- Move: `features/tasks/impl/src/commonMain/kotlin/presentation/screen/shared/errors/ListLoadErrorText.kt` → `presentation/shared/errors/ListLoadErrorText.kt`
- Move: `features/tasks/impl/src/commonMain/kotlin/presentation/state/TasksPageState.kt` → `presentation/list/state/TasksPageState.kt`
- Move: `features/tasks/impl/src/commonMain/kotlin/presentation/effect/TasksPageEffect.kt` → `presentation/list/effect/TasksPageEffect.kt`
- Move: `features/tasks/impl/src/commonMain/kotlin/presentation/actions/TasksPageActions.kt` → `presentation/list/actions/TasksPageActions.kt`
- Move: `features/tasks/impl/src/commonMain/kotlin/presentation/viewmodel/TasksPageViewModel.kt` → `presentation/list/viewmodel/TasksPageViewModel.kt`
- Move: `features/tasks/impl/src/commonMain/kotlin/domain/intent/TasksPageIntent.kt` → `domain/intent/list/TasksPageIntent.kt`
- Move: `features/tasks/impl/src/jvmMain/kotlin/presentation/screen/compact/PreviewWrapper.kt` → `presentation/list/screen/compact/PreviewWrapper.kt`
- Move: `features/tasks/impl/src/jvmMain/kotlin/presentation/screen/compact/TasksPageContentCompactPreview.kt` → `presentation/list/screen/compact/TasksPageContentCompactPreview.kt`
- Modify: пакеты и импорты во всех перенесённых файлах, `navigation/TasksPageModule.kt`, `utils/PreviewBuilder.kt`, `model/PreviewPageData.kt`, тестах `TasksPageViewModelTest`, `TasksPageContentCompactTest`, `TasksPageErrorUiTest`, `TasksPaginationUiTest`.

**Interfaces:**
- Produces: пакеты `presentation.list.screen`, `presentation.list.screen.compact`, `presentation.list.state`, `presentation.list.effect`, `presentation.list.actions`, `presentation.list.viewmodel`, `presentation.shared.bars`, `presentation.shared.card`, `presentation.shared.errors`, `domain.intent.list`.

- [ ] **Step 1: Зафиксировать baseline**

Run: `.\gradlew :features:tasks:impl:jvmTest`
Expected: PASS до начала переноса.

Run: `.\gradlew detekt`
Expected: PASS до начала переноса.

- [ ] **Step 2: Перенести файлы**

Использовать `git mv` для каждого файла из списка Files. После переноса пакеты должны совпадать с каталогами: `package presentation.list.screen`, `package presentation.shared.card` и т.д.

- [ ] **Step 3: Обновить пакеты и импорты**

Во всех перенесённых файлах заменить `package` на новый. В файлах, которые ссылались на старые пакеты, обновить импорты: `presentation.screen.*`, `presentation.state`, `presentation.effect`, `presentation.actions`, `presentation.viewmodel`, `domain.intent`. Тестовые пакеты также привести к новым каталогам.

- [ ] **Step 4: Проверить сборку и тесты**

Run: `.\gradlew :features:tasks:impl:jvmTest`
Expected: PASS.

Run: `.\gradlew detekt`
Expected: PASS, без `InvalidPackageDeclaration`.

- [ ] **Step 5: Закоммитить**

```bash
git add features/tasks/impl/src
git commit -m "Реструктурировать пакеты модуля задач" -m "- Экран списка перенесён в presentation.list.
- Общие компоненты вынесены в presentation.shared.
- Обновлены пакеты, импорты, превью и тесты."
```

---

## Task 2: Общие лейблы и их preview

**Files:**
- Create: `features/tasks/impl/src/commonMain/kotlin/presentation/shared/label/TaskLabels.kt`
- Modify: `features/tasks/impl/src/commonMain/kotlin/presentation/shared/card/TaskItemCard.kt`
- Create: `features/tasks/impl/src/jvmMain/kotlin/presentation/shared/label/TaskLabelsPreview.kt`
- Test: существующие UI-тесты списка.

**Interfaces:**
- Produces: `CategoryLabel(value: String, colorHex: String, modifier: Modifier = Modifier)`, `StatusLabel(value: String, modifier: Modifier = Modifier)`, `ServiceLabel(value: String, modifier: Modifier = Modifier)`, `categoryContainerColor(colorHex: String): Color`.

- [ ] **Step 1: Написать preview-набор лейблов**

Создать `TaskLabelsPreview.kt` с `@Preview` для светлой и тёмной тем: категория `#FFA500`, статус «Новая», сервис «Ремонт».

- [ ] **Step 2: Убедиться, что preview не собирается**

Run: `.\gradlew :features:tasks:impl:compileKotlinJvm`
Expected: FAIL — `CategoryLabel`, `StatusLabel`, `ServiceLabel` ещё приватные в `TaskItemCard.kt`.

- [ ] **Step 3: Вынести лейблы**

Создать `TaskLabels.kt`. Перенести `CategoryLabel`, `StatusLabel`, `ServiceLabel` и приватные `toComposeColor()` / `Color.lightened()` из `TaskItemCard.kt` без изменения внешнего вида. В `TaskItemCard.kt` оставить только использование общих компонентов.

- [ ] **Step 4: Проверить тесты и preview**

Run: `.\gradlew :features:tasks:impl:jvmTest`
Expected: PASS.

Run: `.\gradlew :features:tasks:impl:compileKotlinJvm`
Expected: PASS.

- [ ] **Step 5: Закоммитить**

```bash
git add features/tasks/impl/src/commonMain/kotlin/presentation/shared features/tasks/impl/src/jvmMain/kotlin/presentation/shared
git commit -m "Вынести общие лейблы задач" -m "- Категория, статус и сервис вынесены в общий компонент.
- Список и детали используют единые цвета лейблов.
- Добавлены preview для светлой и тёмной тем."
```

---

## Task 3: Загрузка пользователей по сервису

**Files:**
- Create: `features/tasks/impl/src/commonMain/kotlin/data/dto/ServiceUserDto.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/domain/model/ServiceUser.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/data/mapper/ServiceUserToDomainMapper.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/data/repository/UsersRepository.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/data/repository/UsersRepositoryImpl.kt`
- Test: `features/tasks/impl/src/commonTest/kotlin/data/mapper/ServiceUserMapperTest.kt`
- Test: `features/tasks/impl/src/commonTest/kotlin/data/repository/UsersRepositoryTest.kt`

**Interfaces:**
- Consumes: `KtorClient`, `safeNetworkCall`, `NetworkResult`.
- Produces: `ServiceUser(id, name, surname, patronymic, services, buildings, accessLevel, groups, fullName, shortName)`; `UsersRepository.loadUsersByService(serviceId: Int): NetworkResult<List<ServiceUser>>`; `UsersRepositoryImpl(client: KtorClient)`.

- [ ] **Step 1: Написать падающие тесты маппера**

Тест `maps complete user response to domain model` проверяет поля и `fullName == "Кузьмин Константин Андреевич"`, `shortName == "Кузьмин К. А."`. Тест `filters null entries from user collections` проверяет `services`, `buildings`, `groups`. Тест `rejects user without id` ожидает `IllegalStateException`.

- [ ] **Step 2: Убедиться, что тесты падают**

Run: `.\gradlew :features:tasks:impl:jvmTest --tests "data.mapper.ServiceUserMapperTest"`
Expected: FAIL — нет `ServiceUserDto`, `ServiceUser`, `toDomain`.

- [ ] **Step 3: Реализовать DTO, модель и маппер**

`ServiceUserDto` — все поля nullable со значениями по умолчанию, `@SerialName` по контракту. `ServiceUser` — доменная модель; `fullName` и `shortName` вычисляются из непустых частей. `toDomain()` бросает `IllegalStateException("Не указан ID пользователя")` при `id == null`.

- [ ] **Step 4: Написать падающие тесты репозитория**

Тесты:

- `requests users by task service id` — URL `https://helpdesk.lpmti.ru/help-desk/v3/users/service/18`;
- `maps users response into domain models` — размер и имя;
- `returns server error for unknown service` — HTTP 400 → `NetworkResult.Error` с `ServerError.code == 400`;
- `reuses cached users for the same service` — два вызова, один HTTP-запрос;
- `does not cache failed response` — после ошибки повторный вызов снова делает запрос.

- [ ] **Step 5: Убедиться, что тесты падают**

Run: `.\gradlew :features:tasks:impl:jvmTest --tests "data.repository.UsersRepositoryTest"`
Expected: FAIL — нет `UsersRepository`/`UsersRepositoryImpl`.

- [ ] **Step 6: Реализовать репозиторий**

`UsersRepositoryImpl` с `private val cache = mutableMapOf<Int, List<ServiceUser>>()`. В `loadUsersByService` сначала вернуть `NetworkResult.Success(cache[serviceId])`, если есть. Иначе `safeNetworkCall { httpClient.get { expectSuccess = true; protocol = HTTPS; host = KtorClient.DEFAULT_BASE_URL; path("help-desk", "v3", "users", "service", serviceId.toString()) }.body<List<ServiceUserDto>>().mapNotNull { it.toDomain() } }`; успешный результат положить в cache.

- [ ] **Step 7: Проверить тесты**

Run: `.\gradlew :features:tasks:impl:jvmTest --tests "data.mapper.ServiceUserMapperTest" --tests "data.repository.UsersRepositoryTest"`
Expected: PASS.

- [ ] **Step 8: Закоммитить**

```bash
git add features/tasks/impl/src/commonMain/kotlin/data/dto/ServiceUserDto.kt features/tasks/impl/src/commonMain/kotlin/domain/model/ServiceUser.kt features/tasks/impl/src/commonMain/kotlin/data/mapper/ServiceUserToDomainMapper.kt features/tasks/impl/src/commonMain/kotlin/data/repository/UsersRepository.kt features/tasks/impl/src/commonMain/kotlin/data/repository/UsersRepositoryImpl.kt features/tasks/impl/src/commonTest/kotlin/data
git commit -m "Добавить загрузку пользователей сервиса" -m "- Добавлены DTO и доменная модель пользователя.
- Реализован запрос пользователей по id сервиса.
- Добавлены кэш, маппинг и тесты."
```

---

## Task 4: Состояние, ViewModel и логика деталей

**Files:**
- Create: `features/tasks/impl/src/commonMain/kotlin/domain/intent/details/TaskDetailsIntent.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/domain/model/TaskTimelineStep.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/domain/model/StatusFreshness.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/domain/model/TaskAction.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/domain/model/TaskActionResult.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/domain/usecase/TaskActionsUseCase.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/domain/usecase/TaskTimelineBuilder.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/domain/usecase/StatusFreshnessCalculator.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/presentation/details/state/TaskDetailsState.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/presentation/details/effect/TaskDetailsEffect.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/presentation/details/actions/TaskDetailsActions.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/presentation/details/viewmodel/TaskDetailsViewModel.kt`
- Test: `features/tasks/impl/src/commonTest/kotlin/domain/usecase/TaskTimelineBuilderTest.kt`
- Test: `features/tasks/impl/src/commonTest/kotlin/domain/usecase/StatusFreshnessCalculatorTest.kt`
- Test: `features/tasks/impl/src/commonTest/kotlin/presentation/details/viewmodel/TaskDetailsViewModelTest.kt`

**Interfaces:**
- Consumes: `TasksRepository.loadTasksMeta()`, `TasksRepository.loadTaskDetails(taskId)`, `UsersRepository.loadUsersByService(serviceId)`, `TasksMeta`, `TaskDetails`, `ServiceUser`, `AppNavigator`, `ErrorTextMapper`, `BaseViewModel`.
- Produces: `TaskDetailsState`, `TaskDetailsIntent`, `TaskDetailsEffect`, `TaskDetailsActions`, `TaskDetailsViewModel(taskId, tasksRepository, usersRepository, actionsUseCase, navigator, errorTextMapper, dispatcher)`, `TaskAction` (sealed), `TaskActionResult` (`Success`/`Error`), `buildTaskTimeline(details, meta)`, `calculateStatusFreshness(lastUpdatedAt, now)`.

- [ ] **Step 1: Написать падающие тесты таймлайна**

Тесты:

- `keeps backend status order` — `TasksMeta.statuses = linkedMapOf("NEW" to "Новая", "ACCEPTED" to "Принята", "IN_PROGRESS" to "В работе")`, текущий `ACCEPTED`; имена шагов идут в этом порядке.
- `limits timeline to four steps` — 6 статусов, текущий последний; в результате 4 шага, первый и текущий присутствуют.
- `marks current status` — шаг с текущим кодом имеет состояние `Current`, предыдущие — `Completed`.
- `handles unknown current status` — текущего кода нет в метаданных; возвращается один шаг с названием «Не указано».
- `uses creation date for the first step` — первый шаг содержит `dateCreate`.

- [ ] **Step 2: Убедиться, что тесты падают**

Run: `.\gradlew :features:tasks:impl:jvmTest --tests "domain.usecase.TaskTimelineBuilderTest"`
Expected: FAIL — нет `buildTaskTimeline`.

- [ ] **Step 3: Реализовать таймлайн**

`TaskTimelineStep(name: String, timestamp: String?, state: TaskTimelineStepState)`, `enum class TaskTimelineStepState { Completed, Current, Pending }`. `buildTaskTimeline` берёт ключи `meta.statuses` в порядке ответа, находит индекс текущего `details.status`, выбирает первый, текущий и два ближайших предыдущих индекса (если нужно — добирает следующие), сортирует по исходному порядку, ограничивает 4. Время: первый шаг — `dateCreate`; текущий — максимум из строк `history.flatMap { it.assigned + it.inProgress + it.completed }`; остальные — `null`.

- [ ] **Step 4: Написать падающие тесты свежести**

Тесты:

- `returns unknown for null date`;
- `returns now within one minute`;
- `returns recently within one day`;
- `returns days ago within three days`;
- `returns stale after three days`;
- `uses exact freshness boundaries` — 60 секунд → `Now`, 24 часа → `Recently`, 3 дня → `DaysAgo(3)`, 3 дня + 1 секунда → `Stale`.

- [ ] **Step 5: Убедиться, что тесты падают**

Run: `.\gradlew :features:tasks:impl:jvmTest --tests "domain.usecase.StatusFreshnessCalculatorTest"`
Expected: FAIL — нет `calculateStatusFreshness`.

- [ ] **Step 6: Реализовать расчёт свежести**

`sealed interface StatusFreshness { data object Unknown; data object Now; data object Recently; data class DaysAgo(val days: Int); data class Stale(val days: Int) }`. `calculateStatusFreshness(lastUpdatedAt: LocalDateTime?, now: LocalDateTime): StatusFreshness`: `null` → `Unknown`; `< 1 минуты` → `Now`; `< 24 часов` → `Recently`; `< 3 дней` → `DaysAgo(days)`; иначе → `Stale(days)`.

- [ ] **Step 7: Написать падающие тесты ViewModel**

Фейковые `TasksRepository`, `UsersRepository`, `NoopAppNavigator`, `ErrorTextMapper`. Тесты:

- `loads details users and assignee` — `serviceId = 18`, пользователи содержат `id = 11`, `statuses.inProgressUsersDto = [11]`; `state.assignee?.fullName == "Кузьмин Константин Андреевич"`.
- `does not request users for zero service id` — `serviceId = 0`; `usersRepository` не вызывался.
- `hides assignee when the user is missing` — id 99, пользователей с ним нет; `assignee == null`.
- `keeps details when users fail` — `UsersRepository` вернул ошибку; `details != null`, `assignee == null`, snackbar отправлен.
- `shows error state when details fail` — `details = null`, `error != null`, snackbar.
- `shows placeholder snackbar for an action` — `sendIntent(Action(Complete))`; snackbar «В разработке».
- `navigates back` — `sendIntent(Back)`; эффект `NavigateBack`.

- [ ] **Step 8: Убедиться, что тесты падают**

Run: `.\gradlew :features:tasks:impl:jvmTest --tests "presentation.details.viewmodel.TaskDetailsViewModelTest"`
Expected: FAIL — нет `TaskDetailsViewModel`.

- [ ] **Step 9: Реализовать состояние, intent, effect и ViewModel**

`TaskDetailsState`: `loading`, `details`, `meta: TasksMeta = TasksMeta.EMPTY`, `assignee`, `serviceUsers`, `timeline`, `lastUpdatedAt = null`, `error`.

`TaskDetailsIntent`: `Load`, `Retry`, `Back`, `OpenDiscussion`, `ChangeInfo`, `Action(TaskAction)`.

`TaskDetailsEffect`: `ShowSnackBar(message)`, `NavigateBack`.

`TaskActionsUseCase` — заглушка: `suspend fun execute(action: TaskAction): TaskActionResult`, где `TaskActionResult` — `Success`/`Error`; для текущего этапа возвращает `Success`, а ViewModel на `Action` показывает snackbar «В разработке».

`TaskDetailsViewModel` в `init` вызывает `load()`: `loadTasksMeta()`, `loadTaskDetails(taskId)`, при `serviceId > 0` — `loadUsersByService(serviceId)`, затем `resolveAssignee`, `buildTaskTimeline`, `updateState`. Ошибки — через `errorTextMapper`. `sendIntent` обрабатывает Back (`NavigateBack`), OpenDiscussion/ChangeInfo/Action (snackbar «В разработке»), Retry (`load()`).

- [ ] **Step 10: Проверить тесты**

Run: `.\gradlew :features:tasks:impl:jvmTest --tests "domain.usecase.TaskTimelineBuilderTest" --tests "domain.usecase.StatusFreshnessCalculatorTest" --tests "presentation.details.viewmodel.TaskDetailsViewModelTest"`
Expected: PASS.

- [ ] **Step 11: Закоммитить**

```bash
git add features/tasks/impl/src/commonMain/kotlin/domain features/tasks/impl/src/commonMain/kotlin/presentation/details features/tasks/impl/src/commonTest/kotlin/domain features/tasks/impl/src/commonTest/kotlin/presentation/details
git commit -m "Добавить состояние экрана деталей" -m "- Добавлены intent, effect и состояние деталей.
- Реализованы загрузка деталей, пользователей и исполнителя.
- Добавлены таймлайн, расчёт свежести и тесты."
```

---

## Task 5: Навигация, общее состояние выбора и рамка в списке

**Files:**
- Create: `features/tasks/api/src/commonMain/kotlin/navigation/TaskDetailsRoute.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/presentation/TasksSelectionStore.kt`
- Rename: `features/tasks/impl/src/commonMain/kotlin/navigation/TasksPageModule.kt` → `navigation/TasksModule.kt`
- Modify: `features/tasks/impl/src/commonMain/kotlin/presentation/list/viewmodel/TasksPageViewModel.kt`
- Modify: `features/tasks/impl/src/commonMain/kotlin/presentation/details/viewmodel/TaskDetailsViewModel.kt`
- Modify: `features/tasks/impl/src/commonMain/kotlin/presentation/list/state/TasksPageState.kt`
- Modify: `features/tasks/impl/src/commonMain/kotlin/presentation/shared/card/TaskItemCard.kt`
- Modify: `features/tasks/impl/src/commonMain/kotlin/presentation/list/screen/compact/TasksPageContentCompact.kt`
- Modify: `webApp/src/webMain/kotlin/org/lpmti/helpdeskplatform/WebAppDefinition.kt`
- Modify: `jvmApp/src/jvmMain/kotlin/org/lpmti/helpdeskplatform/JvmAppDefinition.kt`
- Test: `features/tasks/impl/src/commonTest/kotlin/presentation/list/viewmodel/TasksPageNavigationTest.kt`

**Interfaces:**
- Consumes: `TaskDetailsViewModel` из Task 4, `TasksPageViewModel`.
- Produces: `@Serializable data class TaskDetailsRoute(val taskId: Int) : NavKey`; `TasksModule`; `TasksSelectionStore(selectedTaskId: StateFlow<Int?>, select(id: Int?), clear())`; `TasksPageState.selectedTaskId: Int?`.

- [ ] **Step 1: Написать падающий тест навигации**

Тест `navigates to details with the tapped task id`: создать `TasksPageViewModel` с фейковым `TasksRepository`, `RecordingNavigator` и `TasksSelectionStore`; вызвать `sendIntent(OpenDetailsPage(6681))`; проверить, что навигатор получил `TaskDetailsRoute(6681)` и `selectionStore.selectedTaskId.value == 6681`.

- [ ] **Step 2: Убедиться, что тест падает**

Run: `.\gradlew :features:tasks:impl:jvmTest --tests "presentation.list.viewmodel.TasksPageNavigationTest"`
Expected: FAIL — нет `TaskDetailsRoute`, `TasksSelectionStore`.

- [ ] **Step 3: Добавить маршрут и store**

Создать `TaskDetailsRoute` в `tasks/api` и `TasksSelectionStore` в `tasks/impl`. Store хранит `MutableStateFlow<Int?>`, методы `select` и `clear`.

- [ ] **Step 4: Обновить list ViewModel и state**

`TasksPageState` получает `selectedTaskId: Int? = null`. `TasksPageViewModel` принимает `selectionStore: TasksSelectionStore`, в `init` собирает `selectionStore.selectedTaskId` и обновляет state; `OpenDetailsPage` вызывает `selectionStore.select(id)` и `navigator.navigate(TaskDetailsRoute(id))`. `TaskDetailsViewModel` принимает `selectionStore` и в `init` вызывает `selectionStore.select(taskId)`; при возврате назад store не очищается, чтобы рамка в списке сохранялась.

- [ ] **Step 5: Нарисовать рамку выбранной карточки**

`TaskItemCard` получает `selected: Boolean = false`. При `selected` использовать `border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary)` в `Card`. `TasksPageContentCompact` передаёт `selected = task.id == state.selectedTaskId?.toLong()`.

- [ ] **Step 6: Переименовать модуль и зарегистрировать оба маршрута**

`TasksModule` с `private val selectionStore = TasksSelectionStore()`. `serializerModule` регистрирует `TasksPageRoute` и `TaskDetailsRoute`. `resolve` создаёт `TasksPageViewModel` или `TaskDetailsViewModel` (с `taskId`), передавая store. Для деталей создать `UsersRepositoryImpl(koinInject())` и `TaskActionsUseCase()`. Обновить импорты и регистрацию в `WebAppDefinition` и `JvmAppDefinition`.

- [ ] **Step 7: Проверить тесты и сборку приложений**

Run: `.\gradlew :features:tasks:impl:jvmTest --tests "presentation.list.viewmodel.TasksPageNavigationTest"`
Expected: PASS.

Run: `.\gradlew :webApp:compileKotlinJs :jvmApp:compileKotlinJvm`
Expected: PASS.

- [ ] **Step 8: Закоммитить**

```bash
git add features/tasks/api features/tasks/impl/src/commonMain/kotlin/navigation features/tasks/impl/src/commonMain/kotlin/presentation features/tasks/impl/src/commonTest/kotlin/presentation webApp jvmApp
git commit -m "Подключить экран деталей к навигации" -m "- Добавлен маршрут деталей и общий store выбранной задачи.
- Переход из списка открывает детали с нужным id.
- Выбранная карточка выделяется рамкой."
```

---

## Task 6: UI экрана деталей, компоненты и preview

**Files:**
- Create: `features/tasks/impl/src/commonMain/kotlin/presentation/details/screen/TaskDetailsPage.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/presentation/details/screen/compact/TaskDetailsContentCompact.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/presentation/details/screen/expanded/TaskDetailsContentExpanded.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/presentation/details/component/InfoCard.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/presentation/details/component/AssigneeCard.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/presentation/details/component/StatusFreshnessIndicator.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/presentation/details/component/TaskTimeline.kt`
- Create: `features/tasks/impl/src/commonMain/kotlin/presentation/details/component/ActionsFabMenu.kt`
- Modify: `features/tasks/impl/src/commonMain/composeResources/values/strings.xml`
- Modify: `features/tasks/impl/build.gradle.kts` — добавить `implementation(libs.bundles.composeIcons)`.
- Create: `features/tasks/impl/src/jvmMain/kotlin/model/TaskDetailsPreviewData.kt`
- Create: `features/tasks/impl/src/jvmMain/kotlin/utils/TaskDetailsPreviewBuilder.kt`
- Create: `features/tasks/impl/src/jvmMain/kotlin/presentation/details/screen/PreviewWrapper.kt`
- Create: `features/tasks/impl/src/jvmMain/kotlin/presentation/details/screen/compact/TaskDetailsContentCompactPreview.kt`
- Create: `features/tasks/impl/src/jvmMain/kotlin/presentation/details/screen/expanded/TaskDetailsContentExpandedPreview.kt`
- Create: `features/tasks/impl/src/jvmMain/kotlin/presentation/details/component/AssigneeCardPreview.kt`
- Create: `features/tasks/impl/src/jvmMain/kotlin/presentation/details/component/StatusFreshnessPreview.kt`
- Create: `features/tasks/impl/src/jvmMain/kotlin/presentation/details/component/TaskTimelinePreview.kt`
- Create: `features/tasks/impl/src/jvmMain/kotlin/presentation/details/component/ActionsFabMenuPreview.kt`
- Test: `features/tasks/impl/src/jvmTest/kotlin/presentation/details/TaskDetailsContentTest.kt`

**Interfaces:**
- Consumes: `TaskDetailsState`, `TaskDetailsEffect`, `TaskDetailsActions`, `TaskDetailsIntent`, `StatusFreshness`, `TaskTimelineStep`, `ServiceUser`, `TasksMeta`.
- Produces: `TaskDetailsPage(taskDetailsViewModel)`, `TaskDetailsContentCompact(state, effect, actions)`, `TaskDetailsContentExpanded(state, effect, actions)`, `InfoCard`, `AssigneeCard`, `StatusFreshnessIndicator`, `TaskTimeline`, `ActionsFabMenu(expanded, onExpandedChange, onAction)`.

- [ ] **Step 1: Написать падающие UI-тесты**

Тест `shows task header and hero content` проверяет `№ 6681`, дату, заголовок и описание. Тест `hides assignee card when assignee is null` проверяет отсутствие текста исполнителя. Тест `keeps edit disabled` проверяет, что кнопка «Изменить» неактивна. Тест `shows discussion badge with zero` проверяет текст `0`. Тест `expands actions menu` нажимает FAB и проверяет пункт «Эскалация». Тест `shows placeholder snackbar for action` эмитит эффект и проверяет текст «В разработке».

- [ ] **Step 2: Убедиться, что тесты падают**

Run: `.\gradlew :features:tasks:impl:jvmTest --tests "presentation.details.TaskDetailsContentTest"`
Expected: FAIL — нет экрана и компонентов.

- [ ] **Step 3: Добавить строки**

В `strings.xml` добавить: `task_details_discussion`, `task_details_complete`, `task_details_info`, `task_details_edit`, `task_details_work_progress`, `task_details_assignee`, `task_details_status_unknown`, `task_details_updated_now`, `task_details_updated_recently`, `task_details_updated_days_ago`, `task_details_action_in_development`, названия действий.

- [ ] **Step 4: Реализовать компоненты**

`InfoCard` — `Card` с `surface`, поля на `surfaceContainerHigh`, значения из `TaskDetails` и `state.meta`, `TextButton("Изменить", enabled = false)`. `AssigneeCard` — `Card` на `surfaceContainerHigh`, аватар `secondaryContainer`, `shortName`/`fullName`, шеврон; не вызывается, если `assignee == null`. `StatusFreshnessIndicator` — цвет по `StatusFreshness` (`Unknown` → `outline`, `Now`/`Recently` → `#2E7D32`, `DaysAgo` → `#F9A825`, `Stale` → `#C62828`), текст через строки и плюрализацию. `TaskTimeline` — вертикальная линия `outlineVariant`, точки `primary`/`outline`, названия и время. `ActionsFabMenu` — `FloatingActionButtonMenu` + `ToggleFloatingActionButton` с иконкой `Icons.Default.MoreVert`, пункты с иконками; нажатие вызывает `onAction`.

- [ ] **Step 5: Реализовать экран**

`TaskDetailsPage` подписывается на `uiState` и `effect`, создаёт `TaskDetailsActions`, прокидывает в `AdaptiveLayoutWrapper`. Compact — одна колонка по макету; expanded — две колонки. `Scaffold` с `containerColor = MaterialTheme.colorScheme.surfaceContainerLow`, `SnackbarHost` для эффекта. Шапка: `FilledIconButton` назад, номер/дата, заголовок, кнопка «Обсуждение» с бейджем `0`, чёрная кнопка «Завершить/Закрыть». Hero — `primaryContainer`. FAB-меню — в правом нижнем углу.

- [ ] **Step 6: Добавить preview**

`TaskDetailsPreviewData` и `TaskDetailsPreviewBuilder` по образцу `PreviewPageData`/`PreviewBuilder`. `PreviewWrapper` с `LocalTaskDetailsActions` и `MaterialExpressiveTheme`. Превью: `loadedWithAssignee`, `loadedWithoutAssignee`, `loading`, `error`, `unknownMetadata`, `longContent`, `timelineCollapsed`, `freshnessNull`, `freshnessGreen`, `freshnessYellow`, `freshnessRed`, а также компонентные превью. Для раскрытого FAB-меню зафиксировать `expanded = true`.

- [ ] **Step 7: Проверить UI-тесты и компиляцию preview**

Run: `.\gradlew :features:tasks:impl:jvmTest --tests "presentation.details.TaskDetailsContentTest"`
Expected: PASS.

Run: `.\gradlew :features:tasks:impl:compileKotlinJvm`
Expected: PASS, все preview собираются.

- [ ] **Step 8: Закоммитить**

```bash
git add features/tasks/impl/src features/tasks/impl/build.gradle.kts
git commit -m "Добавить экран деталей задачи" -m "- Сверстаны compact- и expanded-версии экрана.
- Добавлены блоки информации, хода работы и FAB-меню.
- Добавлены preview и UI-тесты состояний."
```

---

## Task 7: Финальные проверки и бейдж покрытия

**Files:**
- Modify: `coverage-badge.svg`

**Interfaces:**
- Consumes: изменения Task 1–6.

- [ ] **Step 1: Прогнать все тесты**

Run: `.\gradlew allTests`
Expected: PASS на js и jvm.

- [ ] **Step 2: Прогнать линтер и проверку Gradle**

Run: `.\gradlew detekt`
Expected: PASS.

Run: `.\gradlew --warning-mode=fail help`
Expected: PASS.

- [ ] **Step 3: Обновить бейдж**

Run: `.\gradlew generateCoverageBadge`
Expected: `coverage-badge.svg` обновлён.

- [ ] **Step 4: Закоммитить бейдж**

```bash
git add coverage-badge.svg
git commit -m "Обновить бейдж покрытия" -m "- Пересчитан процент покрытия после добавления экрана деталей."
```

- [ ] **Step 5: Удалить дизайн-документ после подтверждения**

После завершения всех задач и подтверждения пользователя удалить `docs/superpowers/specs/2026-12-04-task-details-screen-design.md`:

```bash
git rm docs/superpowers/specs/2026-12-04-task-details-screen-design.md
git commit -m "Удалить дизайн-документ деталей" -m "- Документ удалён после завершения реализации."
```
