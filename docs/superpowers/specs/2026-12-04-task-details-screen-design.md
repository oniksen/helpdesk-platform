# Экран деталей задачи: дизайн

Дата: 2026-12-04.
Ветка: `feature/task-details-page`.
Связанные документы: `docs/plans/tasks-view-and-management-roadmap.md`, `docs/plans/task-details-loading.md`, `docs/plans/task-meta-friendly-labels.md`.

## Намерение

Добавить в фичу `tasks` экран подробной информации о задаче: шапку с номером и датой, hero-блок с категорией, статусом, названием и описанием, блок «Информация», блок «Ход работы» с исполнителем и шкалой статусов, а также меню действий в правом нижнем углу. Слой загрузки деталей (`TasksRepository.loadTaskDetails`) уже существует; задача — собрать presentation-слой, навигацию и данные об исполнителях.

Экран остаётся внутри `features/tasks`, потому что относится к той же доменной возможности, что и список: тот же агрегат `Task`, тот же репозиторий, те же метаданные. Отдельный фича-модуль не создаётся.

## Цели

- Навигация из карточки списка на экран деталей по `taskId`.
- Загрузка `TaskDetails` и справочников `TasksMeta` через существующий `TasksRepository`.
- Загрузка пользователей сервиса задачи по API `GET /help-desk/v3/users/service/{serviceId}` и определение исполнителя по его `id`.
- Отображение статуса, категории, корпуса, этажа, кабинета и сервиса в человекочитаемом виде через метаданные.
- Построение шкалы статусов от создания заявки до текущего статуса, не более 4 шагов.
- Индикатор свежести статуса с серой заглушкой по умолчанию и вычислением цвета/текста при наличии даты.
- Меню действий на `FloatingActionButtonMenu` (Material 3 Expressive).
- Переиспользование цветов лейблов между списком и деталями.
- Реструктуризация presentation-слоя фичи на `list` и `details` с общим `shared`.

## Не-цели

- Реализация бизнес-логики действий («Завершить», «Эскалация», «На доработку», «Отмена задачи», «Коммерциализация», «Назначить сотрудника») — это эпик управления задачей.
- Чат и комментарии: кнопка «Обсуждение» остаётся заделом с бейджем `0`.
- Редактирование блока «Информация»: кнопка «Изменить» неактивна.
- Изменение контрактов `safeNetworkCall`, `NetworkResult`, `AppException`, `KtorClient`.
- Переработка списка задач и его пагинации.
- Создание отдельного Gradle-модуля под экран деталей.

## Анти-цели

- Дублировать `TasksRepository`, DTO и доменные модели в новом модуле.
- Смешивать контракт списка и деталей в одном DTO.
- Показывать технические тексты ошибок в UI.
- Придумывать данные, которых нет в API (например, текстовые комментарии к шагам статуса).
- Тянуть данные пользователя из `Authorization.fetchUserData(email)`: там нужен email, а в задаче есть только `id`.

## Ограничения

- Kotlin Multiplatform, общий код в `commonMain`; UI на Compose Multiplatform.
- Материалы: `material3 1.12.0-alpha03`; `FloatingActionButtonMenu`, `FloatingActionButtonMenuItem`, `ToggleFloatingActionButton` в этой версии доступны.
- Иконки для меню действий — через `libs.bundles.composeIcons` (добавляется в `features/tasks/impl`).
- Адреса API: HTTPS, хост `KtorClient.DEFAULT_BASE_URL`.
- Даты остаются строками в формате сервера; для вычисления свежести и шкалы допускается парсинг в `LocalDateTime`.
- Комментарии в коде — на русском; `kotlin.code.style=official`.
- Тесты: имя — английская фраза в backticks, нижний регистр, без точки; сообщения ассертов — на русском с входными данными; однотипные случаи — таблицей.
- Перед PR — `./gradlew generateCoverageBadge` и коммит `coverage-badge.svg`.

## Рассмотренные подходы

### 1. Экран деталей внутри `features/tasks` (выбран)

Плюсы: общий домен и репозиторий, нет дублирования DTO и мапперов, соответствует wiki («В `tasks` — список, детали задачи, история и метаданные») и roadmap (US-2 эпика #105). Минусы: модуль `features/tasks/impl` становится больше, нужна внутренняя реструктуризация пакетов.

### 2. Отдельный фича-модуль `features/task-details`

Плюсы: изоляция экрана. Минусы: `TasksRepository`, `TaskDetails`, `TasksMeta`, DTO и мапперы объявлены `internal` в `features/tasks/impl`; новый модуль не сможет их использовать. Потребуется либо дублирование, либо новый общий модуль данных (`features/tasks/core`), что меняет принятый в проекте паттерн `api` + `impl`. Для текущего масштаба не оправдано.

### 3. Отдельный репозиторий действий внутри `features/tasks`

Не является альтернативой экрану, но принят как часть структуры: пользователи и будущие действия получают собственные репозитории внутри того же модуля, чтобы не раздувать `TasksRepository`.

## Архитектура

### Структура модуля

```
features/tasks/api/src/commonMain/kotlin/navigation/
  TaskDetailsRoute.kt

features/tasks/impl/src/commonMain/kotlin/
  data/
    dto/ServiceUserDto.kt
    mapper/ServiceUserToDomainMapper.kt
    repository/TasksRepository.kt
    repository/TasksRepositoryImpl.kt
    repository/UsersRepository.kt
    repository/UsersRepositoryImpl.kt
  domain/
    intent/list/TasksPageIntent.kt
    intent/details/TaskDetailsIntent.kt
    model/ServiceUser.kt
    model/TaskDetails.kt
    model/TasksMeta.kt
  navigation/
    TasksModule.kt
  presentation/
    list/
      actions/TasksPageActions.kt
      effect/TasksPageEffect.kt
      screen/TasksPage.kt
      screen/compact/TasksPageContentCompact.kt
      state/TasksPageState.kt
      viewmodel/TasksPageViewModel.kt
    details/
      actions/TaskDetailsActions.kt
      component/ActionsFabMenu.kt
      component/AssigneeCard.kt
      component/InfoCard.kt
      component/StatusFreshness.kt
      component/TaskTimeline.kt
      effect/TaskDetailsEffect.kt
      screen/TaskDetailsPage.kt
      screen/compact/TaskDetailsContentCompact.kt
      screen/expanded/TaskDetailsContentExpanded.kt
      state/TaskDetailsState.kt
      viewmodel/TaskDetailsViewModel.kt
    shared/
      bars/
      card/
      errors/
      label/TaskLabels.kt
    error/TasksErrorMessageMapper.kt

features/tasks/impl/src/jvmMain/kotlin/
  model/TaskDetailsPreviewData.kt
  utils/TaskDetailsPreviewBuilder.kt
  presentation/
    list/screen/compact/TasksPageContentCompactPreview.kt  # переносится
    list/screen/compact/PreviewWrapper.kt                  # переносится
    details/screen/PreviewWrapper.kt
    details/screen/compact/TaskDetailsContentCompactPreview.kt
    details/screen/expanded/TaskDetailsContentExpandedPreview.kt
    details/component/ActionsFabMenuPreview.kt
    details/component/AssigneeCardPreview.kt
    details/component/StatusFreshnessPreview.kt
    details/component/TaskTimelinePreview.kt
    shared/label/TaskLabelsPreview.kt
```

Пакеты должны совпадать с каталогами: `detekt` проверяет `InvalidPackageDeclaration`. При переносе файлов списка меняются `package` и импорты, включая `jvmMain`-превью и тесты.

### Навигация

- `TaskDetailsRoute(val taskId: Int) : NavKey` — сериализуемый маршрут в `features/tasks/api`.
- `TasksPageModule` переименовывается в `TasksModule`; в `serializerModule` регистрируются оба маршрута, `canResolve` и `resolve` обрабатывают оба типа.
- `TasksModule` создаёт `TaskDetailsViewModel(taskId = key.taskId, ...)`.
- `WebAppDefinition` и `JvmAppDefinition` регистрируют `TasksModule` вместо `TasksPageModule`.
- В `TasksPageViewModel` вместо `TODO()` у `OpenDetailsPage` — `navigator.navigate(TaskDetailsRoute(intent.id))`.
- Назад на деталях — `navigator.popBackStack()`.

### Данные пользователей

`ServiceUserDto` повторяет ответ `GET /help-desk/v3/users/service/{serviceId}`:

```kotlin
@Serializable
internal data class ServiceUserDto(
    @SerialName("id") val idDto: Int? = null,
    @SerialName("name") val nameDto: String? = null,
    @SerialName("surname") val surnameDto: String? = null,
    @SerialName("patronymic") val patronymicDto: String? = null,
    @SerialName("services") val servicesDto: List<Int?>? = null,
    @SerialName("buildings") val buildingsDto: List<Int?>? = null,
    @SerialName("access_level") val accessLevelDto: String? = null,
    @SerialName("groups") val groupsDto: List<Int?>? = null,
)
```

Доменная модель `ServiceUser` содержит `id`, `name`, `surname`, `patronymic`, `services`, `buildings`, `accessLevel`, `groups` и вычисляемые `fullName` («Фамилия Имя Отчество») и `shortName` («Фамилия И. О.»).

Пример ответа (сокращён):

```json
[
  {
    "id": 11,
    "name": "Константин",
    "surname": "Кузьмин",
    "patronymic": "Андреевич",
    "services": [11, 12],
    "buildings": [],
    "access_level": "EMPLOYEE",
    "groups": [3, 4]
  }
]
```

`UsersRepository`:

```kotlin
internal interface UsersRepository {
    suspend fun loadUsersByService(serviceId: Int): NetworkResult<List<ServiceUser>>
}
```

`UsersRepositoryImpl` использует `safeNetworkCall`, `expectSuccess = true`, путь `help-desk/v3/users/service/{serviceId}` и кэширует результат по `serviceId` в памяти экземпляра.

### Состояние и ViewModel деталей

`TaskDetailsState`:

- `loading: Boolean`;
- `details: TaskDetails?`;
- `assignee: ServiceUser?`;
- `serviceUsers: List<ServiceUser>` — для истории и будущих действий;
- `timeline: List<TaskTimelineStep>`;
- `lastUpdatedAt: LocalDateTime? = null`;
- `error: String?`.

`TaskDetailsIntent`: `Load`, `Retry`, `Back`, `OpenDiscussion`, `ChangeInfo`, `Action(TaskAction)`.

`TaskDetailsEffect`: `ShowSnackBar(message)`, `NavigateBack`.

`TaskDetailsViewModel` на `BaseViewModel`:

1. Загружает `TasksMeta` через `TasksRepository`.
2. Загружает `TaskDetails` по `taskId`.
3. Если `serviceId > 0`, загружает пользователей через `UsersRepository`.
4. Определяет исполнителя по `id` в порядке приоритета:
   - `statuses.inProgressUsersDto`;
   - `statuses.assignedUsersDto`;
   - `history.flatMap { it.assigned }`.
5. Строит таймлайн и форматирует имена.
6. Ошибки маппит через `TasksErrorMessageMapper`; ошибка пользователей не скрывает детали.

### Разделение ViewModel и общее состояние

- Используются две отдельные ViewModel: `TasksPageViewModel` для списка и `TaskDetailsViewModel` для деталей. `BaseViewModel` — контракт одного экрана: один `uiState`, один `effect`, один `sendIntent`. Объединённая ViewModel смешала бы два состояния и два набора intent'ов, усложнила бы жизненный цикл и тесты.
- Общее состояние (последняя выбранная задача) не кладётся в `uiState` одной из ViewModel. Для него создаётся `TasksSelectionStore` с `MutableStateFlow<Int?>`. `TasksModule` (singleton в Koin) создаёт store и передаёт его обеим ViewModel. Список подписывается на store и рисует рамку у выбранной карточки; детали при открытии и закрытии обновляют store.
- Это не нарушает контракт `BaseViewModel`: общее состояние живёт вне `uiState` и не смешивает intent'ы экранов. Альтернатива — `SavedStateHandle`/navigation result, но store проще и переживает пересоздание экрана.

### Действия с задачей

- Для действий добавляется `TaskActionsUseCase` (или `TaskActionHandler`) в `domain/usecase`. Он принимает `TaskAction` (sealed: `Complete`, `Cancel`, `Escalate`, `Rework`, `Commercialize`, `AssignEmployee`) и возвращает `TaskActionResult` (`Success`/`Error`).
- `TaskDetailsViewModel` только преобразует `TaskDetailsIntent.Action(action)` в вызов use case, обновляет состояние выполнения и отправляет `ShowSnackBar` при ошибке. Сетевые вызовы будут в `TaskActionsRepository` вместе с эпиком управления задачей.
- Новые действия расширяют sealed-тип и use case, а не тело ViewModel. Диалоги подтверждения — отдельные UI-компоненты; ViewModel хранит только состояние диалога и выполнения.

### Ошибки

- Единый стиль со списком: `SnackbarHost` + `SnackbarHostState`, эффект `TaskDetailsEffect.ShowSnackBar(message)`.
- Ошибка загрузки деталей — критическое состояние `error` плюс snackbar; ошибки действий и пользователей — только snackbar, экран продолжает работать.
- Тексты — через `TasksErrorMessageMapper`, без технических деталей.

## UI

### Общие лейблы и цвета

Из `TaskItemCard.kt` выносятся в `presentation/shared/label/TaskLabels.kt`:

- `CategoryLabel(value, colorHex)` — фон из цвета категории с осветлением/прозрачностью, текст — цвет категории;
- `StatusLabel(value)` — `surfaceContainerHigh` / `onSurface`;
- `ServiceLabel(value)` — `tertiaryContainer` / `onTertiaryContainer`.

Список и экран деталей используют эти компоненты, поэтому цвета лейблов совпадают.

### Цветовые токены

Все цвета, кроме перечисленных исключений, берутся из `MaterialTheme.colorScheme` и не хардкодятся:

| Элемент | Токен / цвет |
|---|---|
| Фон экрана | `surfaceContainerLow` |
| Hero-карточка | `primaryContainer` / `onPrimaryContainer` |
| Чип категории | цвет категории с сервера (`defaultLabelColor`) с прозрачностью/осветлением; текст — тот же цвет (исключение) |
| Чип статуса | `surfaceContainerHigh` / `onSurface` |
| Чип сервиса | `tertiaryContainer` / `onTertiaryContainer` |
| Карточки «Информация» и «Ход работы» | `surface` / `onSurface` |
| Поля внутри «Информации» | `surfaceContainerHigh` / `onSurface` |
| Основной текст | `onSurface` |
| Вторичный текст, даты, подписи | `onSurfaceVariant` |
| Разделители и линия таймлайна | `outlineVariant` |
| Кнопка «Назад» | `surfaceContainerHigh` / `onSurface` |
| Кнопка «Обсуждение» | `primaryContainer` / `onPrimaryContainer` |
| Бейдж «Обсуждение» | `surface` / `onSurface` |
| Кнопка закрытия/завершения | чёрный фон, белый контент (исключение) |
| «Изменить» | `primary`; disabled — `onSurface` с alpha |
| Карточка исполнителя | `surfaceContainerHigh` / `onSurface` |
| Аватар исполнителя | `secondaryContainer` / `onSecondaryContainer` |
| Точки таймлайна: пройдено/текущий | `primary`; текущий — `primary` + `primaryContainer` ring |
| Точка таймлайна: ожидается | `outline` |
| Свежесть: `null` | `outline` / `onSurfaceVariant` |
| Свежесть: зелёный/жёлтый/красный | фиксированные цвета свежести (исключение) |
| FAB | `primaryContainer` / `onPrimaryContainer`; раскрытая — `primary` / `onPrimary` |
| Пункты FAB-меню | `primaryContainer` / `onPrimaryContainer` |
| Snackbar | `inverseSurface` / `inverseOnSurface` (Material 3 default) |

Исключения: цвет категории с сервера, цвета свежести и чёрная кнопка закрытия/завершения. Остальные элементы используют контейнерные, праймари, секондари и тертиари токены темы.

### Шапка

- Кнопка «Назад» — `FilledIconButton` с контейнером `surfaceContainerHigh` и иконкой `onSurface`.
- Строка «Заявка № {id}» и дата создания — `onSurfaceVariant`.
- Крупный заголовок — `TaskDetails.title`, `onSurface`.
- Кнопка «Обсуждение» (`FilledTonalButton` с `primaryContainer`/`onPrimaryContainer`) + `BadgedBox` с `Badge` = `0` (`surface`/`onSurface`).
- Кнопка «Завершить»/«Закрыть» — чёрная с белым контентом (исключение). До появления домена действий нажатие показывает snackbar «В разработке».

### Hero-карточка

- Фон — `primaryContainer`, контент — `onPrimaryContainer`.
- Сверху `CategoryLabel` и `StatusLabel`.
- Крупный заголовок `title` и описание `description`.
- Цвет категории используется только в чипе категории, не в фоне карточки.

### Блок «Информация»

- `Card` с полями: «Корпус», «Этаж», «Кабинет», «Категория».
- Значения из `TaskDetails` и `TasksMeta`.
- `TextButton("Изменить", enabled = false)`.

### Блок «Ход работы»

- Заголовок «Ход работы» и индикатор свежести.
- Карточка исполнителя:
  - скрывается, если исполнитель не определён;
  - аватар-инициалы, полное имя, шеврон (задел на карточку сотрудника);
  - ID исполнителя сохраняется в состоянии для будущих действий.
- Шкала статусов:
  - порядок задаётся бэкендом: клиент не сортирует статусы, а сохраняет последовательность ответа `meta/statuses`;
  - шаги от создания до текущего статуса;
  - максимум 4 шага: первый, текущий и два ближайших к текущему;
  - состояние шага: пройден / текущий / ожидается;
  - время: создание — `dateCreate`; текущий — последняя доступная метка из `history`; остальные — без времени, если метки нет;
  - сейчас показываются только названия статусов, без комментариев; полноценная история статусов и событий появится после интеграции соответствующего API.

### Индикатор свежести статуса

Компонент принимает `lastUpdatedAt: LocalDateTime?`:

- `null` → серый (`outline` / `onSurfaceVariant`), «Статус не известен»;
- `< 1 минуты` → зелёный `#2E7D32`, «Обновлено сейчас»;
- `< 24 часов` → зелёный `#2E7D32`, «Обновлено недавно»;
- `< 3 дней` → жёлтый `#F9A825`, «Обновлено N дней назад»;
- `>= 3 дней` → красный `#C62828`, «Обновлено N дней назад».

Русская плюрализация: «1 день», «2 дня», «3 дня», «5 дней». На текущем этапе ViewModel передаёт `null` (заглушка); логика вычисления готова и покрыта тестами.

### Меню действий

`FloatingActionButtonMenu` + `ToggleFloatingActionButton` в правом нижнем углу. Пункты:

- «Коммерциализация»;
- «Отмена задачи»;
- «Эскалация»;
- «На доработку»;
- «Назначить сотрудника».

До появления домена действий нажатие на любой пункт показывает snackbar с текстом «В разработке». Компонент проверен в `material3 1.12.0-alpha03`.

### Адаптивность

`AdaptiveLayoutWrapper`:

- **compact (мобильный экран)** — одна колонка:
  - шапка: кнопка «Назад», строка «Заявка № {id}» и дата, ниже — крупный заголовок; справа — иконка «Обсуждение» с бейджем `0` и иконка «Завершить»;
  - hero-карточка на всю ширину: чипы категории и статуса, заголовок, описание;
  - «Информация» — сетка 2×2: «Корпус», «Этаж», «Кабинет», «Категория»; «Изменить» справа сверху;
  - «Ход работы» — карточка исполнителя и вертикальный таймлайн;
  - FAB-меню — круглая кнопка с вертикальным многоточием справа снизу, пункты раскрываются вверх.
- **expanded** — две колонки: контент слева, «Ход работы» справа, меню действий справа снизу.

### Preview (jvmMain)

Превью экрана и компонентов создаются в `jvmMain` фича-модуля по образцу существующих `PreviewBuilder` / `PreviewWrapper` / `*Preview.kt`. В `commonMain` код превью не попадает.

Инфраструктура:

- `TaskDetailsPreviewData(state, effect)` — по образцу `PreviewPageData` (`model/PreviewPageData.kt`).
- `TaskDetailsPreviewBuilder` — по образцу `utils/PreviewBuilder.kt`: хранит `TaskDetailsState` и `MutableSharedFlow<TaskDetailsEffect>`, даёт `updateState { copy(...) }`, `sendEffect(...)` и `build()`; в `companion object` — дефолтные `TaskDetails`, `TasksMeta`, `List<ServiceUser>` и `List<TaskDetailsTimelineStep>`.
- Хелпер `taskDetailsPreviewData { ... }` — по образцу `previewPageData`.
- `PreviewWrapper(dark: Boolean = false, content: @Composable () -> Unit)` — по образцу существующего: `CompositionLocalProvider(LocalTaskDetailsActions provides ...)` + `MaterialExpressiveTheme` + `Surface`. Для списка остаётся его текущий `PreviewWrapper`, перенесённый в `presentation/list/screen/compact`.
- Все превью используют `@Preview` из `androidx.compose.ui.tooling.preview` и собираются в `jvmMain`.

Набор превью экрана (compact и expanded, светлая и тёмная темы):

- `loadedWithAssignee` — заполненные детали, исполнитель, шкала статусов;
- `loadedWithoutAssignee` — исполнитель не определён, карточка скрыта;
- `loading` — индикатор загрузки;
- `error` — ошибка загрузки и snackbar;
- `unknownMetadata` — пустые `TasksMeta`, неизвестные категория/статус/корпус;
- `longContent` — длинные заголовок и описание;
- `timelineCollapsed` — больше 4 статусов, шкала ограничена;
- `freshnessNull` — серая заглушка «Статус не известен»;
- `freshnessGreen`, `freshnessYellow`, `freshnessRed` — все интервалы индикатора.

Набор превью компонентов:

- `TaskLabelsPreview` — `CategoryLabel`, `StatusLabel`, `ServiceLabel` для светлой и тёмной тем;
- `AssigneeCardPreview` — с исполнителем и без;
- `StatusFreshnessPreview` — таблица состояний `null` / «сейчас» / «недавно» / дни / больше 3 дней;
- `TaskTimelinePreview` — 3 шага и усечение до 4;
- `ActionsFabMenuPreview` — меню свёрнуто и раскрыто (FAB-меню принимает `expanded` снаружи, поэтому состояние можно зафиксировать в превью).

## Тестирование

- `ServiceUserMapperTest`: полный ответ, отсутствующие поля, `null` в списках.
- `UsersRepositoryTest`: адрес запроса, маппинг ответа, ошибка сервера, кэш по `serviceId`.
- `TaskDetailsViewModelTest`: успешная загрузка, исполнитель найден, исполнитель не найден, `serviceId = 0`, ошибка пользователей не скрывает детали.
- `TaskDetailsTimelineTest`: порядок статусов, ограничение 4 шагами, текущий статус, пустые метаданные.
- `StatusFreshnessTest`: все интервалы и `null`.
- UI-тесты JVM: шапка, hero-карточка, блок информации, скрытие исполнителя, неактивная «Изменить», бейдж `0`, раскрытие FAB-меню.
- Компиляция `jvmMain`-превью входит в сборку модуля: все наборы состояний должны собираться без ошибок.
- `./gradlew allTests`, `./gradlew detekt`, `./gradlew generateCoverageBadge`.

## Принятые решения по исполнению

- Дизайн-документ: согласован.
- Способ исполнения: `sub-agents driven`.
- Модель суб-агентов: `opencode go/Hy4 flash free` (бесплатная). Если она недоступна — фолбэк на `opencode go/Beam Contributor (Low)`.
- Ревью: после каждой задачи.
- Ревью выполняет агент-оркестратор, который запустил исполнение дизайн-документа, не меняя модель.
- Ветка: остаёмся в `feature/task-details-page`.
- После завершения работ дизайн-документ не удаляется: по решению пользователя остаётся в репозитории.
- Итоговый план задач будет записан в `docs/plans/task-details-screen.md` после согласования дизайна.

## Допущения и открытые вопросы

- Порядок статусов определяется бэкендом и приходит в `meta/statuses` в нужной последовательности. Клиент не сортирует статусы, а сохраняет порядок ответа.
- Сейчас в дереве статусов показываются только названия статусов. Комментарии и подробная история статусов/событий появятся после интеграции соответствующего API.
- В `TaskDetails` нет точной метки времени для каждого статуса; шкала использует доступные даты и не подставляет выдуманные значения.
- `serviceId = 0` или отсутствие пользователей трактуется как «исполнитель не определён»: карточка скрывается, экран продолжает работать.
- Действия и «Обсуждение» — UI-заглушки до реализации соответствующих эпиков. Бейдж «Обсуждение» показывается как `0`, даже если на макете указано другое число.
