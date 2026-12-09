# Тесты ключевого сценария авторизации: дизайн

Дата: 2026-12-08.

Ветка: `docs/authorization-key-tests-design`.

Worktree: `C:\Users\admin\Documents\projects\helpdesk-platform-docs-authorization-key-tests-design`.

Связанная задача: `oniksen/helpdesk-platform#200`; родительская задача: `oniksen/helpdesk-platform#187`.

## Намерение

Закрыть ключевое требование задачи #200: ключевые тесты входа и восстановления сессии должны проходить на JS и JVM. Сейчас общий `AuthorizationScreenViewModel` поддерживает оба таргета, но теста успешного `AuthorizationScreenIntent.Authorize` нет, а тесты восстановления сессии есть только в JVM. Общий сценарий не требует раздельных реализаций для JS и JVM: различие платформ скрыто за `LoginStrategy`, `Authorization`, `AuthStateStorage` и CI.

Проверка на Windows и macOS выполняется в CI; локально достаточно прогнать общие JS/JVM-тесты. Отдельные дефекты, найденные при проверке, должны быть зафиксированы и устранены до релиза, но их исправление не входит в этот только-документационный дизайн.

## Что найдено

- `features/authorization/impl/src/commonMain/kotlin/presentation/viewmodel/AuthorizationScreenViewModel.kt`
  - `LoginMode.Credentials` включает восстановление сохранённой сессии, если `Authorization.getAutoLogin()` возвращает `true`.
  - `restoreAuthState()` ограничен таймаутом `RESTORE_TIMEOUT_MS = 10_000`; при успехе есть задержка 1 секунда и `openHomeScreen()`.
  - `openHomeScreen()` вызывает `AppNavigator.navigateAndClearBackStack(TasksPageRoute)`.
  - `authorize()` для `LoginMode.Credentials` проверяет непустой email с `@`, trim у email и непустой пароль.
  - Успешный `AuthorizationScreenIntent.Authorize` получает `AuthResponse`, `fetchUserData(email)`, сохраняет `AuthData(token, cookies)`, `UserData`, `autoLogin`, затем вызывает `persistAuthState()` при `autoLogin=true` или `clearAuthState()` при `false`, задержку 1 секунда и переход в задачи.
- `features/authorization/impl/src/commonMain/kotlin/domain/intent/AuthorizationScreenIntent.kt`
  - `AuthorizationScreenIntent.Authorize(credentials: LoginCredentials? = null, autoLogin: Boolean = false)`.
- `features/authorization/impl/src/commonTest/kotlin/presentation/error/AuthorizationErrorMessageMapperTest.kt`
  - Проверяет только выбор сообщений об ошибках.
- `features/authorization/impl/src/jvmTest/kotlin/presentation/viewmodel/AuthorizationScreenViewModelTest.kt`
  - Есть два теста восстановления сессии, только JVM; используются собственные `Fake*`.
- `features/authorization/impl/src/jvmTest/kotlin/presentation/screen/AuthorizationRememberMeWarningTest.kt`
  - Отдельный JVM Compose UI test предупреждения о remember me; не заменяет scenario test.
- `core/authorization/impl/src/commonMain/kotlin/data/repository/AuthorizationImpl.kt`
  - `persistAuthState()` сохраняет только `autoLogin`, `token`, `userEmail`; `restoreAuthState()` читает это состояние, восстанавливает `authData`, `autoLogin`, запрашивает `UserData` по email, очищает invalid/rejected session и сохраняет сессию при network/server ошибках.
- `core/authorization/impl/src/jvmTest/kotlin/data/repository/AuthorizationImplTest.kt`
  - Нижний слой session recovery проверен, но только JVM; не заменяет общий ViewModel-сценарий.
- `core/di/infra/src/jvmMain/kotlin/JvmAuthModules.kt`
  - JVM регистрирует `CredentialsLoginStrategy`.
- `core/di/infra/src/jsMain/kotlin/WebAuthModules.kt`
  - JS регистрирует `MaxLoginStrategy`.
- `core/authorization/impl/src/jvmMain/kotlin/login/CredentialsLoginStrategy.kt`
  - JVM `LoginStrategy` передаёт email/пароль в `Authorization.helpdeskAuth`.
- `core/authorization/impl/src/jsMain/kotlin/login/MaxLoginStrategy.kt`
  - JS `LoginStrategy` получает initData и вызывает `Authorization.helpdeskAuth(maxInitData)`.

## Ключевой кейс

Основная тестовая граница — `AuthorizationScreenViewModel`, а не OS-специфичный `LoginStrategy`, Ktor `AuthorizationImpl`, файловое хранилище или экранная вёрстка.

Общий scenario на JS + JVM:

1. `LoginMode.Credentials`.
2. `getAutoLogin()` для отдельного login test возвращает `false`, чтобы `init` не запускал restore параллельно.
3. `LoginStrategy.authorize(credentials)` возвращает `AuthResponse`.
4. `Authorization.fetchUserData(credentials.email)` возвращает реальный value-object `UserData`.
5. Отправить `AuthorizationScreenIntent.Authorize(credentials, autoLogin = true)`.
6. Продвинуть virtual time на 1 секунду после завершения работы `authorize`.
7. Проверить сохранение и навигацию; real login request и disk persistence проверяются на нижних слоях/CI отдельно.

Входные данные: `LoginCredentials(email = "user@example.com", password = "secret")`; точный пароль в assertions/logs не выводить. `AuthResponse` заполняется минимальными непустыми test values: `bearerToken`, `cookies`, `userId`, `email`. `UserData` заполняется минимальными valid values; `accessLevel`, `role`, `buildings`, `services` не влияют на scenario.

Ожидаемые взаимодействия для `autoLogin=true`:

- `LoginStrategy.authorize(credentials)`.
- `Authorization.fetchUserData("user@example.com")`.
- `Authorization.saveAuthData(AuthData(token = authResponse.bearerToken, cookies = authResponse.cookies))`.
- `Authorization.saveUser(userData)`.
- `Authorization.saveAutoLogin(true)`.
- `Authorization.persistAuthState()`.
- `Authorization.clearAuthState()` не вызывается.
- `AppNavigator.navigateAndClearBackStack(TasksPageRoute)` вызывается один раз.
- `AuthorizationScreenViewModel` передаёт `credentials`, включая пароль, только в `LoginStrategy.authorize`, но не вызывает `Authorization.helpdeskAuth`. На JVM `CredentialsLoginStrategy` дальше передаёт email + password в `Authorization.helpdeskAuth`; пароль не сохраняется в `AuthStateDto`, `AuthData`, `AuthorizationState`, effects, logs или persisted session.

Отдельный session recovery scenario на JS + JVM:

1. `LoginMode.Credentials`.
2. `getAutoLogin()` возвращает `true`.
3. `restoreAuthState()` возвращает `true` или `false`.
4. При `true`: продвинуть virtual time на 1 секунду; `navigateAndClearBackStack(TasksPageRoute)` вызывается один раз; `inProgress` остаётся `true`; `authResultMessage == "Успешная авторизация"`.
5. При `false`: переход не вызывается; `inProgress == false`; форма входа доступна; ошибка показывается через `AuthorizationScreenEffect.ShowSnackBar`, если scenario включает проверку effect.
6. `restoreAuthState()` вызывается один раз.

Существующие JVM tests можно перенести в `commonTest`, а не дублировать. Минимальный набор:

- `successful login saves session and opens tasks`.
- `successful login clears session when remember me is disabled`, только если нужно закрыть вторую ветку `autoLogin=false`.
- `session recovery opens tasks when session is restored`.
- `session recovery shows login when session is not restored`.
- `shows login form when restore does not finish`, сохранить из JVM как shared virtual-time test.
- `invalid credentials are rejected before calling login strategy`, только если расширять key case; однородные empty/invalid inputs оформить таблицей.

Не создавать отдельный тест на каждое мелкое граничное значение; однотипные случаи группировать в таблицы `private companion object`, как в project conventions.

## Цели

- Один `commonTest`, исполняемый `jsTest` + `jvmTest`.
- Использовать Mokkery mocks вместо собственных fakes, где возможно.
- Mokkery `mock<...>(autoUnit)`, `every`, `everySuspend`, `returns`, `calls`, `any`, `verify`, `verifySuspend`; real value objects вместо mocks для `AuthResponse`, `LoginCredentials`, `AuthData`, `UserData`, `TasksPageRoute`.
- Не проверять, что mock возвращает то, что ему приказали; проверять реакцию `AuthorizationScreenViewModel` и реальные вызовы границ.
- Virtual time (`runTest`, `UnconfinedTestDispatcher(testScheduler)`, `runCurrent`, `advanceTimeBy`); не использовать реальный `delay`.
- Для `Dispatchers.Main` использовать test dispatcher и сбрасывать `Dispatchers.resetMain()` после теста.
- `Dispatchers.setMain`, `resetMain`, `UnconfinedTestDispatcher`, `runCurrent`, `advanceTimeBy` и `TestResult` брать из `kotlinx-coroutines-test`.
- Тесты комментировать на русском, если комментарии нужны; комментарии в test assertions — на русском и с входными данными.
- Имена тестов — читаемая английская фраза в backticks, lower case, без точки.
- Production-код не менять, если общий scenario проходит; если тест обнаруживает defect, минимально исправить production cause и добавить regression evidence.
- Подтвердить, что `AuthorizationScreenCompact` передаёт `LoginCredentials` через `AuthorizationScreenActions.authorize`, но screen rendering не является ключевым кейсом.

## Не-цели

- Не добавлять новый testing framework; использовать Mokkery `3.5.0`, уже подключённый в проекте.
- Не дублировать один scenario отдельно для JS и JVM; `commonTest` уже запускается на обоих таргетах.
- Не заменять shared scenario реальным server test, real disk test, Android/iOS, web UI screenshot test или OS-specific test.
- Не тестировать финальный дизайн экрана.
- Не расширять coverage до всех error branches, cancellation, changes in timeout policy, invalid credentials, `autoLogin=false`, logout, `Silent`, `MaxLoginStrategy`, `CredentialsLoginStrategy`, `AuthorizationImpl`, `AuthStateStorage`, Ktor DTO или retry policy без отдельного решения.
- Не менять CI workflow в рамках этого тестового дизайна, если пользователь не подтвердил отдельно; real Windows/macOS checks выполняются в CI.
- Не считать `build-jvm-app`, JS build или unit test на Linux доказательством реальной проверки Windows/macOS.

## Анти-цели

- Не делать tests, которые проходят при отсутствии production behavior.
- Не сравнивать значение само с собой.
- Не менять production code только чтобы test стал проще.
- Не ослаблять assertions, skipping OS checks, `detekt`, `allTests`, coverage badge или CI.
- Не создавать `FakeLoginStrategy`, `FakeAuthorization`, `FakeNavigator`, `FakeErrorTextMapper`, если Mokkery mock доступен.
- Не проверять пароль в snapshots, logs, `AuthorizationState`, persisted JSON или test reports.
- Не заявлять, что Windows/macOS проверены локально; в этой задаче реальные OS checks отданы в CI.

## Ограничения

- Kotlin Multiplatform: JS `browser`, JVM; shared code в `commonMain`, shared tests в `commonTest`.
- Комментарии в коде — на русском; `kotlin.code.style=official`.
- `features/authorization/impl` сейчас не подключает Mokkery; добавить `alias(libs.plugins.mokkery)`.
- `features/authorization/impl` commonTest сейчас не подключает `kotlinx-coroutines-test`; добавить `implementation(libs.kotlinx.coroutines.test)`. JVM test уже использует эту зависимость, но commonTest нужен отдельно.
- `libs.plugins.mokkery = dev.mokkery`, version `3.5.0`; `libs.kotlinx.coroutines.test` уже используется другими KMP-модулями.
- Существующие JVM tests нельзя просто скопировать в `commonTest`, если останется такой же test class в `jvmTest`; перенести test class в commonTest и удалить JVM duplicate.
- `AuthorizationRememberMeWarningTest` остаётся JVM UI test.
- `LoginMode.Silent` в `init` автоматически вызывает `authorize()`; для shared login test использовать `LoginMode.Credentials`.
- `LoginMode.Credentials` restore при `getAutoLogin=true` и login test нельзя смешивать в одном ViewModel без учёта параллельного `restoreAuthState`.
- `CredentialsLoginStrategy` — JVM, `MaxLoginStrategy` — JS; shared test не должен предполагать `CredentialsLoginStrategy` на JS или `MaxLoginStrategy` на JVM.
- `Authorization.fetchUserData` получает email из credentials в `LoginMode.Credentials`; `CredentialsLoginStrategy` отдельно получает email + password только на JVM.
- Пароль не записывается на диск и не попадает в `AuthStateDto`, `AuthData`, `AuthorizationState`, effects/logs; transient local password field в `AuthorizationScreenCompact` очищается после нажатия «Войти». `AuthStateDto` содержит только `autoLogin`, `token`, `userEmail`.
- `AuthResponse.cookies`, `maxInitData` не должны попадать в session assertions кроме `AuthData.cookies`, который `Authorization.saveAuthData` получает в памяти.
- OS verification in CI: `windows-latest`, `macos-15`, `ubuntu-latest`, JDK 21; real login/session checks and OS artifact checks запускать на Windows/macOS CI. `pr-main.yml` currently has Windows/macOS `jvm-windows` / `jvm-macos` package builds; `checks` runs `allTests` + `detekt` on Ubuntu. Отдельное изменение CI не входит в этот документ, но без test steps/stage текущие OS jobs не доказывают authorization behavior.
- Required pre-PR checks: `./gradlew allTests`, `./gradlew detekt`, `./gradlew generateCoverageBadge`; commit updated `coverage-badge.svg`.
- `docs` changes in this task do not require production version bump; release JVM version bump in issue #200 remains separate.

## Рассмотренные подходы

### 1. Общий `commonTest` для `AuthorizationScreenViewModel` + Mokkery (выбран)

Перенести существующий JVM session recovery test в `features/authorization/impl/src/commonTest/kotlin/presentation/viewmodel/AuthorizationScreenViewModelTest.kt`, заменить `Fake*` на Mokkery mocks, добавить successful login scenario, добавить `autoLogin` branch при необходимости, запустить `jsTest` + `jvmTest`.

Плюсы: один источник scenario, одновременно JS + JVM, нет OS-specific assumptions, minimal production changes, uses existing Mokkery conventions in `features/tasks` commonTest. Минусы: нужно подключить Mokkery + coroutines test в `features/authorization`; shared test не проверяет реальные OS-specific `LoginStrategy`, Ktor, disk persistence; `commonTest` test scheduling должно быть аккуратно настроено.

### 2. Отдельные JS/JVM tests

Дублировать те же assertions в `jsTest` + `jvmTest`.

Плюсы: можно добавить platform-specific assertions позже. Минусы: duplicated maintenance, drift, не даёт большего coverage key case, OS checks всё равно не проверяются. Не выбран.

### 3. Нижний слой `AuthorizationImpl` / `LoginStrategy`

Тестировать `AuthorizationImpl`, `CredentialsLoginStrategy`, `MaxLoginStrategy`, `AuthStateStorage`, Ktor `MockEngine`, persisted restart.

Плюсы: проверяет server/persistence/platform boundary. Минусы: больше fakes/platform setup, не доказывает key ViewModel login + restore scenario, Ktor mock dependencies, OS verification; не выбран для key case. Может быть отдельным follow-up, не частью минимального change.

## Дизайн изменения

### Source set и module

- Модуль: `features/authorization/impl`.
- Основной test file: `src/commonTest/kotlin/presentation/viewmodel/AuthorizationScreenViewModelTest.kt`.
- Production code: `features/authorization/impl/src/commonMain/kotlin/presentation/viewmodel/AuthorizationScreenViewModel.kt` только если regression test выявит дефект.
- Build changes: `features/authorization/impl/build.gradle.kts`.
  - `alias(libs.plugins.mokkery)`.
  - commonTest `implementation(libs.kotlinx.coroutines.test)`.
- Не менять `LoginStrategy`, `Authorization`, `AuthSession`, `LoginCredentials`, `AuthResponse`, `UserData`, `AuthData`, `TasksPageRoute`.

### Mocks

- `LoginStrategy`: mock `mode`, `authorize`.
- `Authorization`: mock `getAutoLogin`, `restoreAuthState`, `fetchUserData`, `saveAuthData`, `saveUser`, `saveAutoLogin`, `persistAuthState`, `clearAuthState`; остальные members не настраивать и не вызывать.
- `AppNavigator`: mock `navigateAndClearBackStack`; verify `TasksPageRoute`; остальные navigation methods autoUnit.
- `ErrorTextMapper`: stub `map(any<Throwable>())`, `map(any<String>())`; failure effect test can capture `AuthorizationScreenEffect.ShowSnackBar`.
- No custom fake classes for interfaces; no password matching in logs.
- `LoginMode`, `LoginCredentials`, `AuthResponse`, `AuthData`, `UserData`, `TasksPageRoute`, `AppException` remain real.

### Test scheduling

- `@OptIn(ExperimentalCoroutinesApi::class)`.
- `@AfterTest fun tearDown() = Dispatchers.resetMain()`.
- В `runTest` создать `UnconfinedTestDispatcher(testScheduler)` и `Dispatchers.setMain(dispatcher)`.
- `sendIntent(...)`, `runCurrent()`, `advanceTimeBy(1_000)`, `runCurrent()`.
- Restore test: constructor launches restore; `runCurrent()`; `advanceTimeBy(1_000)`; `runCurrent()`.
- Restore timeout test: `advanceTimeBy(10_000)`; `runCurrent()`; verify no navigation; `inProgress == false`.
- Assertions messages are in Russian and include relevant input/case; `assertEquals(expected, actual, message)`, `assertTrue(condition, message)`.
- Shared cases table `RECOVERY_CASES`, `LOGIN_CASES`, etc. only for homogeneous cases.

### Scenario assertions

Login:

- `LoginCredentials.email.trim().isNotEmpty()`, `@`, password non-empty are not tested as key success unless invalid-cases table added.
- `credentials.email` is passed unchanged after ViewModel local trim validation; no new trim behavior is introduced by test.
- `saveAuthData`, `saveUser`, `saveAutoLogin`, `persistAuthState`, `navigateAndClearBackStack`.
- `clearAuthState` `not` verified if testing `autoLogin=true`; verify `persistAuthState` `exactly(1)`.
- `inProgress` remains `true` on successful navigation; `authResultMessage == "Успешная авторизация"`.
- `authResultMessage` `null` at start, set during authorize; success path final value is `"Успешная авторизация"`.

Session recovery:

- `restoreAuthState()` called only if `getAutoLogin()`.
- `inProgress == true` while restoring; `authResultMessage == "Восстановление сессии"`, then `"Сессия восстановлена"`, then `"Успешная авторизация"` on success.
- `restoreAuthState=true`: `navigateAndClearBackStack(TasksPageRoute)` `exactly(1)`.
- `restoreAuthState=false`: no navigation; `inProgress == false`; `authResultMessage` final value is `userMessageOf(Res.string.auth_error_result.key)`, not raw exception; `ShowSnackBar` may be verified.
- Failed restore in the ViewModel test must not add calls to `persistAuthState`, `saveAuthData`, `saveUser`, `saveAutoLogin`, `clearAuthState`; whether `AuthorizationImpl.restoreAuthState` itself clears persisted session depends on failure type and is covered separately in `AuthorizationImplTest`.
- Cancellation/timeout test uses `hangOnRestore`; virtual time, not real sleeping.

### Real Windows/macOS CI

- Run shared JS/JVM tests on `windows-latest`, `macos-15`, `ubuntu-latest`.
- CI command per targeted test: `./gradlew :features:authorization:impl:jsTest :features:authorization:impl:jvmTest`.
- CI full checks: `./gradlew allTests`, `./gradlew detekt`, `./gradlew generateCoverageBadge`.
- Real login + session recovery on Windows/macOS runs in CI; no claim from local unit test.
- Real checks verify built artifacts, remember-me persisted session, corrupted session recovery, invalid/expired token handling as assigned by issue #200 and CI; no hard-coded secrets in repo or test logs. Credentials for real checks must come from CI secrets/variables if required; this repo currently uses test credentials only if CI provides them.
- `pr-main` Windows/macOS jobs currently build packages; this document records CI verification expectations but does not modify workflows.

## Процесс и решения

- **Согласие на дизайн-документ:** пользователь явно запросил «Приступай к написанию дизайн документа».
- **Ключевой кейс:** пользователь выбрал первый вариант из предложенных; уточнил «использовать моки, а не фейки, по возможности». Выбран shared commonTest + Mokkery; scenario зафиксирован выше.
- **Approaches considered:** см. «Рассмотренные подходы».
- **Способ исполнения:** `native driven`; один агент выполняет задачи по порядку в текущей сессии после approval design + plan.
- **Review:** не применимо; `sub-agents driven` не выбран.
- **Branch/worktree:** создан отдельный sibling-worktree рядом с корневым проектом `C:\Users\admin\Documents\projects\helpdesk-platform`; создана ветка `docs/authorization-key-tests-design`; база — `develop` корневого проекта на commit `165ac87d49ec507c79d43a62085e698248341a94`. Worktree path и branch указаны выше.
- **Cleanup:** дизайн-документ оставить после завершения; не удалять.
- **Real Windows/macOS:** выполняются в CI пользователем; этот документ не утверждает локальную OS verification.
- **No template changes:** `.github/ISSUE_TEMPLATE` не изменяется; это design doc, а не Epic/User Story/Task decomposition.

## Проверка дизайна

1. Targeted tests: `.\gradlew.bat :features:authorization:impl:jsTest :features:authorization:impl:jvmTest`.
2. Full checks: `.\gradlew.bat allTests detekt`.
3. Coverage badge: `.\gradlew.bat generateCoverageBadge`.
4. `git status --short`: единственные изменения — test source, test dependencies/plugin, possible minimal production fix, this design doc, updated `coverage-badge.svg`.
5. CI Windows/macOS: test + real login/session checks run in CI; no secrets in repo/logs; failed defects fixed before release.

## Что оставлено исполнителю

- Точные Mokkery matcher details и verification modes, если API требует корректировки.
- Точное место test value construction и helper `createViewModel`, без custom fakes.
- Whether to include optional `autoLogin=false`, invalid form, `restoreAuthState=false`, timeout tests after key login + restored/failed restore tests.
- Whether to add separate `AuthorizationImpl` shared persistence tests later; not required for key ViewModel case.
- Whether CI workflow needs explicit Windows/macOS test steps in addition to existing package builds; not changed by this doc.
- Exact CI secret names for real login checks, if real checks require credentials; repo currently has no such test credentials in this document.

## Acceptance criteria for this document

- Key case and why are explicit.
- Goals, non-goals, anti-goals, constraints, approaches, chosen design, and builder checklist are explicit.
- Tests are test-only by default; production changes require reproduced defect + minimal fix.
- JS + JVM coverage in `commonTest`; real Windows/macOS in CI.
- Mocks over custom fakes; no secrets; no weakened checks.
- Existing JVM tests are migrated, not duplicated.
- Project test naming/assertion/grouping conventions are included.
- Process choices are recorded: consent, key case, approach, `native driven`, no subagent review, separate worktree + branch, base, cleanup.
- Required verification commands are listed.
