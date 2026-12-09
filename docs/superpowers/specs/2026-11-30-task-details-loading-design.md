# Загрузка деталей задачи: дизайн

Дата: 2026-11-30.
Ветка: `feature/task-details-page` (создана от `develop`).

## Намерение

Добавить в `TasksRepository` метод получения подробной информации о задаче по её `id` и реализовать его по образцу `loadPage`: `safeNetworkCall` → `httpClient.get` → `.body<Dto>()` → `toDomain()`. Это слой данных для будущего экрана деталей (TASK-2.2 роадмапа); экран, навигация и ViewModel в эту работу не входят.

## Контракт источника

- `GET {{base_url}}/help-desk/v3/tasks/{{task_id}}` — `id` передаётся сегментом пути, не параметром запроса.
- Успех (HTTP 200): объект задачи — `id`, `title`, `description`, `date_create`, `date_close`, `service_id` (число), `initiator`, `contacts`, `building`, `floor`, `room`, `status`, `commercial`, `category`, `statuses`, `history`, `reopen`, `rework`, `reject`.
- Ошибка: HTTP 400 и тело `{"message": "unknown_task"}`; остальные ошибки того же вида с другим кодом.

## Цели

- Новый метод в `TasksRepository`, возвращающий `NetworkResult<TaskDetails>`; аргумент — `taskId: Int` (совпадает с `TasksPageIntent.OpenDetailsPage(id: Int)` и `TaskData.id`).
- Реализация в `TasksRepositoryImpl`: HTTPS, хост `helpdesk.lpmti.ru` (как в `loadPage`), путь `help-desk/v3/tasks/<id>`, разбор ответа в DTO и маппинг в доменную модель внутри `safeNetworkCall`.
- Отдельные DTO для ответа деталей: `TaskDetailsDto` и вложенные DTO для `history`, `reopen`, `rework`, `reject`; `statuses` переиспользует существующий `StatusesDto`. Все поля nullable с значениями по умолчанию, `@SerialName` — по образцу `TaskDataDto`.
- Доменная модель `TaskDetails` и вложенные модели; маппер `toDomain()` в `data/mapper/ToDomainMapper.kt`, переиспользующий существующий маппер `StatusesDto`.
- Значения по умолчанию на уровне маппера — в стиле `loadPage`: строки «Не указано», пустые списки, `0` для счётчиков.
- Тесты маппера (полный ответ и ответ с пропущенными полями) и тест репозитория: проверка адреса запроса и преобразования ответа, а также превращения HTTP-ошибки в `NetworkResult.Error`.

## Не-цели

- Экран деталей, маршрут, ViewModel и их состояние (`TasksPageIntent.OpenDetailsPage` остаётся `TODO()`).
- Изменения в `core/*`: `safeNetworkCall`, `NetworkResult`, `AppException`, `KtorClient`.
- Переработка `loadPage`, `TasksPageDto`, `TaskDataDto`, `TaskData` и списка задач.

## Анти-цели

- Смешивать контракт списка и деталей в одном DTO: у деталей другой набор полей и `service_id` — число, а не строка.
- Парсить тело ошибки и пробрасывать `unknown_task` в UI в рамках этой задачи: это изменило бы общий слой ошибок и вывело работу за пределы слоя данных.

## Ограничения

- Kotlin Multiplatform, общий код в `commonMain`; API/Impl-разделение; Ktor + kotlinx.serialization + `safeNetworkCall`.
- Стиль проекта: комментарии на русском, `kotlin.code.style=official`, имена тестов — английская фраза в backticks, сообщения ассертов на русском с входными данными, однотипные случаи таблицей.
- Работа ведётся в текущей ветке `feature/task-details-page`, нативный режим выполнения в текущей сессии: без `subagent-driven-development` и без смены модели.
- Перед PR — `./gradlew generateCoverageBadge` и коммит обновлённого `coverage-badge.svg` вместе с изменениями.
- План после согласования — `docs/plans/task-details-loading.md`; спека — этот файл.

## Подходы

1. **Отдельные DTO и модель деталей (выбран).** `TaskDetailsDto` с вложенными DTO, новая доменная модель и маппер; `StatusesDto`/`Statuses` переиспользуются. Плюс: контракт деталей изолирован от списка, где `service_id` — строка и нет `history`/счётчиков. Минус: часть полей дублируется между `TaskDataDto` и `TaskDetailsDto`.
2. **Расширить `TaskDataDto`/`TaskData` новыми полями.** Меньше дублирования, но меняется контракт `TasksPageDto` и список, конфликтуют типы `service_id`, возрастает риск регрессии UI списка. Отвергнут.
3. **Один общий DTO для списка и деталей с необязательными полями.** Один класс на оба эндпоинта, но смешивает два контракта и заставляет домен списка быть размытым. Отвергнут.

Ошибки: `safeNetworkCall` уже превращает `ClientRequestException` (400) в `NetworkResult.Error(AppException.Network.ServerError(400, ...))` — так же, как в `loadPage`. Тело `{"message": ...}` не разбирается; если нужно показывать именно серверный текст `unknown_task`, это отдельная задача на общий слой ошибок.

## Решения, которые остаются за исполнителем

- Конкретные имена вложенных DTO, моделей и файлов, структура кода.
- Внутренняя реализация маппера и тестов — по существующим паттернам `ToDomainMapper.kt` и `TasksPaginationUiTest`.

## Уточнения контракта, принятые как предположение

- `history[].assigned`, `history[].in_progress` и `history[].completed` — строки-временные метки (как в примере: `2026-11-30 11:40:15`); id пользователя в истории — `history[].user_id`.
- `reopen_history` и `reject_history` — строки; `rework_history` — объекты `{rework_id, reason, rework_date_time}`, в домен попадает `rework_date_time`. В примере массивы пустые.
- `date_create`, `date_close` остаются строками в формате сервера (`30.11.2026 11:11:33`), без парсинга в даты.
