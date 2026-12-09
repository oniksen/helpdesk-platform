# Убрать email из консольных сообщений GateApp: дизайн

Дата: 2026-12-08.
Задача: `oniksen/helpdesk-platform#168`; родительская задача: `#156`.
Статус: дизайн-документ одобрен пользователем; реализация не начинается.

## Намерение

Убрать адрес электронной почты пользователя из консольного вывода гейта. Диагностика выбора канала обновлений должна оставаться полезной, но не раскрывать личность пользователя расширениям браузера, удалённой поддержке и людям, видящим консоль.

Задача дорабатывает `webShell/src/jsMain/kotlin/org/lpmti/helpdeskplatform/gate/GateApp.kt`, точку `GateApp.resolveLink`, которая сейчас печатает `email`, `allowed`, `selected`, `channel`. Отдельно требуется проверить, что на ошибке `dataSource.fetchChannelsFile()` email всё равно не попадает в консоль.

## Цели

- В `console.log` выводить только канал `channel`, выбранный `ChannelSelection.select`, и результат выбора: предварительно выбранный канал `access?.selected`.
- Не выводить `email`, `allowed`, производные от email идентификаторы/hash, полные объекты `ChannelAccess`, исключения или stack trace с пользовательскими данными.
- Оставить поведение выбора канала без изменений: `ChannelSelection.select`, `ChannelsFile.accessFor`, `storage.lastChannel`, `storage.lastUrl`, манифест, fallback и редирект не меняются.
- Покрыть успешный сценарий, `selected == null`, отсутствие записи/настроек и сценарий `fetchChannelsFile` error. Проверить, что синтетический email и другие поля `ChannelAccess`, кроме `selected`, отсутствуют в консольном выводе.
- Сохранить сообщения на русском языке, существующий префикс `[gate]`, проектные конвенции Kotlin и стиль тестов.
- Поиск по `webShell` не находит `email=$email`, `email=`, логирование `authorization.getUserData().email`, `ChannelAccess.allowed`, `ChannelAccess.users` и другие console-вызовы с email.
- `detekt`, `allTests`, `generateCoverageBadge` и `git status` проверяются перед созданием PR; `coverage-badge.svg` обновляется, если изменилось.

## Не-цели

- Не менять авторизацию, `Authorization.fetchUserData`, `ChannelsFile`, сервер `channels.json`, правила приоритета каналов или передачу `email` в `ChannelsFile.accessFor`.
- Не вводить session id, анонимный hash, логирование пользователя или другие идентификаторы: они не требуются текущим AC.
- Не удалять `console.log`, если его можно сохранить безопасно.
- Не перерабатывать `GateServiceWorker`, другие `console.*`, релизные материалы `docs/security/2026-11-23-security-audit.md`, найденный отдельно `api_key`, JS `fetch` URL или сетевой слой.
- Не закрывать задачу `#168`, не менять статус на доске, не коммитить и не создавать PR без отдельного запроса.
- Не трогать посторонние незакоммиченные изменения в текущем checkout.

## Анти-цели

- Удалить `email`, но оставить `allowed`, `selected`, `channel`, полное `access` или raw `Throwable`, если они могут восстановить личность пользователя или выйти за формат лога.
- Проверить только успешный путь и пропустить `fetchChannelsFile` error.
- Изменить `ChannelSelection`, `ChannelsFile`, формат `channels.json`, `docs/`, `.github/`, Gradle-файлы или сгенерированные файлы без необходимости.
- Считать `detekt` достаточным вместо содержательных тестов.
- Смешать этот security-fix с другими правками сессии пользователя в том же diff.

## Текущее поведение

```kotlin
val access = channelsDeferred.await()?.accessFor(email)
val channel = ChannelSelection.select(access, storage.lastChannel)
console.log(
    "[gate] Каналы пользователя: email=$email, allowed=${access?.allowed.orEmpty()}, " +
        "selected=${access?.selected}, channel=$channel",
)
```

- `fetchChannelsFile()` внутри `async` обёрнут в `runCatching { ... }.getOrNull()`; ошибка каналов не доходит до общего `catch`, но `console.log` уже получает `email`.
- `channelsDeferred.await()?.accessFor(email) == null` означает `channels.json` недоступен или его чтение/разбор завершились ошибкой; `ChannelSelection.select` использует последний известный канал или `ChannelSelection.DEFAULT_CHANNEL`.
- Если `channels.json` загружен, `ChannelsFile.accessFor(email)` выбирает запись по `email.lowercase()` либо `default`; сам email не нужен для вывода в консоль.
- `GateApp.run()` сейчас печатает raw `$e` через `console.error`, а `GateServiceWorker` печатает raw `$e` через `console.warn`. Они не являются источником explicit email `email=$email`, но при реализации нужно сканировать их output; raw exception message нельзя считать автоматически безопасным.
- Связанных PR по задаче нет. Основные `console.*`-вызовы клиента находятся в `GateApp` и `GateServiceWorker`.

## Ограничения

- Сообщения на русском языке; заголовок `[gate]` и текущая структура сообщения сохраняются, кроме удаляемых полей.
- Kotlin Multiplatform; `GateApp` находится в `webShell`, JS target. Новых зависимостей не планируется.
- `ChannelSelection` требует `ChannelAccess`, включая `allowed`, `selected`; `allowed` нельзя удалить из входных данных, если `selected` должен проверяться по доступным каналам. Удаляется только его вывод в лог.
- Комментарии в коде — на русском.
- Имена тестов — читаемая английская фраза в backticks, нижний регистр, без точки; ассерты — на русском с входными данными; однотипные случаи — таблицей.
- В `webShell` сейчас нет `jsTest`; если тесты не подключены, добавляется минимально необходимая JS test source set без новых внешних зависимостей, если Kotlin test доступен.
- В текущем checkout `develop` есть посторонние незакоммиченные изменения. Worktree создаётся от зафиксированного локального `develop`, не от грязного working tree, и не переносит эти изменения.
- Перед PR обязательно обновить `coverage-badge.svg`; общие проектные проверки — `.\gradlew detekt`, `.\gradlew allTests`, `.\gradlew generateCoverageBadge`; `.\gradlew --warning-mode=fail help`, если меняются Gradle-файлы (в этом дизайне менять их не планируется).

## Целевой формат консольного сообщения

Сохраняем только безопасные поля:

```text
[gate] Каналы пользователя: selected=<previously-selected-channel-or-null>, channel=<chosen-channel>
```

- `selected` = `access?.selected`.
- `channel` = результат `ChannelSelection.select(access, storage.lastChannel)`.
- Удаляются `email=...`, `allowed=...`.
- `email` по-прежнему передаётся только в `ChannelsFile.accessFor`, но не в renderer/logger.
- На `fetchChannelsFile` error `selected=null`, `channel=storage.lastChannel` или `ChannelSelection.DEFAULT_CHANNEL`, если `storage.lastChannel` пуст; email в output не попадает.
- При выводе raw `Throwable`, `Throwable.message`, `toString()`, stack trace или произвольных объектов обеспечить ту же гарантию no-PII; допустимы stable error code или безопасный тип ошибки. Эта часть не должна менять `console.error`, если тесты подтверждают, что email не может попасть в output; финальное решение оставлено исполнителю после проверки, потому что текущий task AC требует отсутствие персональных данных именно на канальной ошибке.

## Подходы

1. **Минимальная очистка (выбрано).** Из `console.log` удалить `email` и `allowed`, сохранить `selected` + `channel`; не менять `ChannelSelection`, `ChannelsFile`, манифест, fallback, редирект. Добавить focused tests на output, no-PII, `selected=null`, `fetchChannelsFile` error. Дополнительно scan raw exception output. Плюс: минимальный diff, сохраняется диагностика. Минус: полную защиту от произвольных PII в raw exception output нужно доказать tests/source inspection.
2. **Анонимный идентификатор (не выбрано).** Заменить `email` на session id/hash. Сохраняет diagnostic context, но расширяет output за пределы AC, требует определить источник/политику идентификатора и проверить, что это не производные от email данные. Не подходит под формулировку «только канал и результат выбора».
3. **Удалить `console.log` (не выбрано).** Полностью исключить output выбора канала. Минимизирует риск, но теряет полезную диагностику, которую invariants задачи просят сохранить.

## Реализация

### 1. Создать отдельный worktree и ветку (сразу после одобрения документа)

Рекомендуемое имя ветки: `fix/user-session-security`.
Рекомендуемый каталог: `../helpdesk-platform-user-session-security`, то есть sibling-каталог рядом с текущим проектом `helpdesk-platform`; на этой машине путь — `C:\Users\admin\Documents\projects\helpdesk-platform-user-session-security`.
База: локальная `develop`, выбрана пользователем; по текущему project convention PR идёт в `develop`.
Не использовать `origin/develop`, `main`, `origin/main`, если пользователь отдельно не меняет выбор.

Команда, которую исполнитель запускает только после явного одобрения документа, из корня текущего checkout:

```powershell
git worktree add -b fix/user-session-security ../helpdesk-platform-user-session-security develop
```

Дальнейшие правки, тесты, `detekt`, `allTests`, `generateCoverageBadge`, commits (если будут отдельно запрошены) выполняются в `../helpdesk-platform-user-session-security`, а не в текущем грязном checkout. Посторонние изменения не stash'атся, не checkout'ятся, не коммитятся и не переносятся.

Если каталог или ветка `fix/user-session-security` уже существуют, сначала прочитать `git worktree list`, `git branch`, `git status` и уточнить, не использовать `git worktree add --force`. Создание worktree — отдельное действие, заложенное в этом дизайне; выполнение команды сейчас не требуется.

### 2. Изменить только `GateApp.resolveLink`

- Сохранить `resolveLink(email: String)`, потому что `email` нужен для `channelsDeferred.await()?.accessFor(email)`.
- Заменить renderer `console.log`, удалив `email=$email`, `allowed=${access?.allowed.orEmpty()}`.
- Новый output: `selected=${access?.selected}`, `channel=$channel`.
- Не менять входные данные `ChannelSelection.select`, `storage`, `manifest`, `lastUrlFallback`, `window.location.replace`.
- Не вводить `allowed` в отдельные поля output.

Целевой фрагмент:

```kotlin
console.log(
    "[gate] Каналы пользователя: selected=${access?.selected}, channel=$channel",
)
```

### 3. Проверить и, если нужно, минимально обезопасить raw exception output

Минимум для текущего task — проверить `GateApp.console.error`, `GateServiceWorker.console.warn`, `GateApp.console.log`, `webResources`, `webShell`, `webApp`, `core`, `features`, `maxminiappapi`, `webShell`-сборку на прямое и косвенное логирование email.

Если тест или source inspection показывает, что `GateApp.run()` `console.error("[gate] Ошибка запуска: $e")` может вывести email, заменить `$e`, `e.toString()`, `e.message`, stack trace на безопасный output (`stable error code` или тип ошибки). Сообщение `[gate] Ошибка запуска` на русском языке сохраняется. То же требование применяется к `GateServiceWorker` raw `$e`, если проверка показывает путь к пользовательским данным; иначе зафиксировать это как проверенную не-цель, а не менять код без доказательства.

### 4. Тесты

Добавить focused tests (рекомендуемый source set `webShell/src/jsTest`). Если `GateApp` сложно протестировать без scaffolding, сначала выделить pure renderer для строки лога, но не заменять GateApp-level проверку ошибочного сценария проверкой только helper'а.

Обязательные сценарии:

1. `prints only channel and selection without email` — output содержит `selected`, `channel`, `[gate]`, но не синтетический email `person@example.invalid`, не `email=`, не `allowed=`, не `allowed`, не `users`, не `ChannelAccess`, не raw exception.
2. `omits personal data when channels file is unavailable` — `fetchChannelsFile` завершается `Throwable`, output `console.log` не содержит email/PII; output `console.error` не содержит содержимое исключения; `channel` = последний канал или `ChannelSelection.DEFAULT_CHANNEL`; `selected=null`.
3. `omits personal data when channels file has no user data` — `ChannelsFile` загружен, записи по email нет; output не содержит email; выбирается `default`, затем `selected`/`channel` по `ChannelSelection`; `allowed` не выводится.
4. `keeps selected and chosen channel diagnostic fields` — `access.selected`, `access.allowed`, `lastChannel`, synthetic email заданы; output содержит только `selected`, `channel`, `[gate]`, result prefix, без `allowed`.
5. `omits personal data when selected channel is null` — `access == null` или `access.selected == null`; output `selected=null`, `channel=<fallback>`, без PII.
6. `does not print raw exception contents` — исключение с синтетическим email в `message`, `toString`, `stackTrace`; output не содержит email и не печатает raw `e`.

Существующие `ChannelSelectionTest`, mapper/update tests не менять, если поведение выбора канала не меняется. Не менять тесты, чтобы замаскировать leak; при ошибке теста исправлять renderer/logging output.

### 5. Поиск и верификация

Из worktree:

```powershell
.\gradlew :webShell:jsTest
.\gradlew detekt
.\gradlew allTests
.\gradlew generateCoverageBadge
```

Если `:webShell:jsTest` недоступен, указать точный Gradle test task после проверки `.\gradlew :webShell:tasks`; не заявлять успех без реального output. Дополнительные поисковые проверки:

```powershell
rg -n "console\.(log|error|warn|info|debug).*email|email=\$email|email=.*\$|allowed=\$\{access|allowed=.*orEmpty" webShell webResources webApp core features maxminiappapi
rg -n "console\.(log|error|warn|info|debug)" webShell webResources webApp core features maxminiappapi
```

Поиск по всему client source не должен находить `email=$email`, `console.log(...email...)`, `console.error(...email...)`, `console.warn(...email...)`, `console.info(...email...)`, `console.debug(...email...)`, output `allowed`, output `users`, raw `ChannelAccess`. Использования `email` в `accessFor(email)`, `fetchUserData(authResponse.email)`, `AuthorizationImpl` URL не считаются console logging. `docs/security/2026-11-23-security-audit.md`, `api_key=helpdesk`, `Console`-подобные библиотеки и серверные logs вне client scope не менять.

Перед PR сверить каждый AC из #168:

- **AC1:** в output `GateApp.console.log` нет email; output содержит `channel`, `selected`, а не `allowed`; email не заменяется hash/session id.
- **AC2:** `fetchChannelsFile` error не приводит к output с email/PII; `console.error`, если печатает exception, печатает только безопасный код/тип, не raw message.
- **AC3:** code search не находит email logging; `detekt` `BUILD SUCCESSFUL`; tests и `allTests` `BUILD SUCCESSFUL`; `generateCoverageBadge` выполнен, `coverage-badge.svg` закоммичен, если будет PR/commit; `git status` не содержит посторонних изменений, перенесённых из исходного checkout.

## Ревью

Способ исполнения: **native driven** — один агент выполняет задачи по порядку в текущей сессии; `sub-agents driven` не выбран.
Отдельный sub-agent review не применяется. Обязательная проверка перед завершением:

1. `git diff` показывает только задачу #168, `GateApp.kt`, focused tests, `coverage-badge.svg`, этот дизайн-документ и, только если доказано необходимостью, raw-exception sanitization.
2. Сверить AC1–AC3 построчно.
3. Повторить fresh verification после последней правки; не заявлять `detekt`, `allTests`, tests или coverage без вывода команд.
4. Не закрывать GitHub issue, не менять board status, не коммитить и не создавать PR без отдельного подтверждения.

## Worktree, ветка, очистка, процессные решения

- **Дизайн-документ:** создаётся по явному запросу; пользователь выбрал **минимальную очистку**, **native driven**, базу **develop**; этот файл одобрен пользователем. Реализация начинается только после одобрения реализационного плана.
- **Worktree:** сразу после одобрения документа создать sibling-каталог `../helpdesk-platform-user-session-security` рядом с текущим проектом; команда — `git worktree add -b fix/user-session-security ../helpdesk-platform-user-session-security develop`.
- **Ветка:** `fix/user-session-security`, тип `fix`, latin kebab-case, префикс обязателен; база — `develop`; отдельная ветка для правок безопасности сессии пользователя; номер задачи в имя ветки не добавляется; связь с `#168` фиксируется в описании PR. Все правки этой задачи — в этом worktree/ветке.
- **Посторонние изменения:** текущий checkout `develop` содержит изменения `TaskDetails*`, не связанные с #168; они не должны попасть в worktree, commit или diff. Не выполнять `git stash`, `git checkout`, `git reset`, `git clean`, удаление файлов в исходном checkout.
- **Исполнение:** native driven; sub-agents driven не выбран; review-режим для sub-agents не применяется; TODO ведётся через harness `todowrite`, статусы обновляются сразу после каждой задачи.
- **План:** после одобрения этого дизайн-документа invoke `writing-plans`; сначала не реализовывать изменения.
- **Очистка дизайн-документа:** **не удалять** после завершения; сохранить `docs/superpowers/specs/2026-12-08-user-session-security-design.md` как историю решений. Ответ на вопрос «удалить после завершения?» — **нет**.

## Открытые вопросы

Нет блокирующих вопросов. Допущение: термин «результат выбора» соответствует `selected` + `channel` в текущем логе; `channel` — итог `ChannelSelection.select`, `selected` — предварительно выбранный канал. Если под «только канал и результат выбора» нужен один field `channel`, удалить `selected`; это меняет только формат output, не алгоритм выбора.
