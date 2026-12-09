# Remove Email From Gate Console Messages Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Убрать email пользователя из консольных сообщений `GateApp`, сохранив безопасную диагностику выбора канала.

**Architecture:** Минимально очищается единственный `console.log` в `GateApp.resolveLink`: из output удаляются `email`, `allowed`, сохраняются `selected`, `channel`. Формат строки выделяется pure renderer `renderChannelSelectionLog(selected, channel)`, который тестируется без моков GateApp; алгоритм `ChannelSelection`, `ChannelsFile`, манифест, fallback и редирект не меняются. Посторонний raw `Throwable` output проверяется отдельно; он изменяется только если test/source inspection доказывает путь к PII.

**Tech Stack:** Kotlin Multiplatform, Kotlin/JS, Kotlin test, Gradle, webShell; без новых зависимостей.

**Spec:** `docs/superpowers/specs/2026-12-08-user-session-security-design.md`.

## Global Constraints

- Сообщения на русском языке; комментарии в коде — на русском.
- Сохранить префикс `[gate]`; output `console.log` содержит `selected`, `channel`, а не `email`, `allowed`, производные email, полные объекты `ChannelAccess`, raw exception или stack trace.
- `selected` = `access?.selected`; `channel` = результат `ChannelSelection.select(access, storage.lastChannel)`.
- Не менять `ChannelSelection`, `ChannelsFile`, `ChannelAccess`, `ChannelsFile.accessFor`, `storage`, манифест, `lastUrlFallback`, `window.location.replace`, сервер `channels.json`.
- `resolveLink(email: String)` сохраняет `email`; `email` используется только для `channelsDeferred.await()?.accessFor(email)`, не для console output.
- Ошибка `fetchChannelsFile` по-прежнему конвертируется `runCatching { ... }.getOrNull()`; `channelsDeferred.await() == null` не выводит PII.
- `fetchChannelsFile` error `selected=null`; `channel=storage.lastChannel`, если он непустой, иначе `ChannelSelection.DEFAULT_CHANNEL`.
- Имена веток: `fix/user-session-security`; тип `fix`, latin kebab-case; номер задачи в имя ветки не добавляется.
- Имена тестов — читаемая английская фраза в backticks, нижний регистр, без точки; сообщения ассертов — на русском с входными данными; однотипные случаи — таблицей.
- `native driven`; не использовать `sub-agents driven`.
- Создание worktree/ветки, коммиты, push, PR, закрытие issue, изменение board status — только по отдельному подтверждению, если не запрошены явно; этот план сам по себе не даёт разрешения.
- Посторонние незакоммиченные изменения в текущем checkout не трогать; не выполнять `git stash`, `git checkout`, `git reset`, `git clean`, удаление посторонних файлов.
- Дизайн-документ сохраняется после завершения; не удалять.
- `detekt`, `allTests`, `generateCoverageBadge`; перед PR обновить `coverage-badge.svg`.
- Дизайн-документ `docs/superpowers/specs/2026-12-08-user-session-security-design.md` и этот план — reference; реализация ограничена задачей `#168`.

## Review Focus

- `channelsDeferred.await() == null` because `fetchChannelsFile` failed: `console.log` prints no email, no `allowed`, no raw exception; `channel` uses last known or `ChannelSelection.DEFAULT_CHANNEL`; `selected=null`.
- `channels.json` loaded but no user-specific match: `ChannelsFile.accessFor(email)` returns `default`, but `email` itself never reaches output; `allowed` is used by `ChannelSelection.select` but not printed.
- `access == null`, `access.selected == null`, `access.allowed == emptyList()`, `access.allowed == null`-like malformed source is impossible for valid `ChannelsFile`, but `selected=null`, `allowed=[]`, `lastChannel` empty/non-empty cases are verified through `ChannelSelection`; output has only `selected`, `channel`.
- `access.selected` not in `access.allowed`, `access.allowed` non-empty: output prints original `selected`, `channel` = first `allowed`, not full `allowed`; no email field.
- `access.selected` in `access.allowed`, `access.selected` blank/null: `ChannelSelection` trims blank selected, chooses `allowed.firstOrNull`, `storage.lastChannel`, `ChannelSelection.DEFAULT_CHANNEL`; output has only `selected`, `channel`; no extra diagnostic payload.
- Startup `Throwable`, `Throwable.message`, `toString`, stack trace contain synthetic email: `GateApp.run()` raw `$e` and `GateServiceWorker` raw `$e` are inspected; on `fetchChannelsFile` error no raw exception output occurs; raw exception output is sanitized if PII path is proven.
- `GateServiceWorker` registration error: output does not add email; existing raw `$e` is scanned, changed only if it can carry PII.
- `renderChannelSelectionLog` receives synthetic `person@example.invalid`, `allowed`, `email`, `users`, `access`-like data in caller scope: renderer receives only `selected`, `channel`, so output cannot contain unpassed fields; output shape is pinned by test.
- `selected` / `channel` are valid server-configured channel names; this task removes user email field, not redesign `ChannelSelection` validation for malformed `channels.json`.

## File Structure

- `webShell/src/jsMain/kotlin/org/lpmti/helpdeskplatform/gate/GateApp.kt` — replace `console.log` payload; add internal pure `renderChannelSelectionLog`; keep `resolveLink` selection logic unchanged.
- `webShell/src/jsTest/kotlin/org/lpmti/helpdeskplatform/gate/GateAppLogTest.kt` — create focused JS tests for rendered output, no-PII output, `selected=null`, unavailable channels scenario, disallowed `email`/`allowed`, raw exception conditions where testable.
- `webShell/src/jsMain/kotlin/org/lpmti/helpdeskplatform/gate/GateServiceWorker.kt` — inspect raw `$e`; modify only if PII output path is proven; no explicit email currently added.
- `docs/superpowers/specs/2026-12-08-user-session-security-design.md` — already approved source design; no contract change.
- `docs/superpowers/plans/2026-12-08-user-session-security.md` — this plan.
- `coverage-badge.svg` — regenerate before PR; only generated diff retained if updated.
- `webShell/build.gradle.kts` — no change planned; add no dependency; check existing Kotlin test availability first.

## Worktree

### Task 0: Create isolated worktree and branch after document/plan approval

**Files:**
- No source files modified in original checkout.
- New worktree: `../helpdesk-platform-user-session-security`.
- On this machine target directory: `C:\Users\admin\Documents\projects\helpdesk-platform-user-session-security`.
- New branch: `fix/user-session-security`.
- Base: `develop`, chosen by user; current local `develop` has unrelated uncommitted changes, which are not transferred.

**Interfaces:**
- Consumes: approved design `docs/superpowers/specs/2026-12-08-user-session-security-design.md`, approved plan `docs/superpowers/plans/2026-12-08-user-session-security.md`, local committed `develop`.
- Produces: clean sibling worktree on `fix/user-session-security`; subsequent implementation happens there.

- [ ] **Step 1: Check current state**

Run from original checkout root:

```powershell
git status --short
git worktree list
git branch -a
```

Expected: original checkout has only unrelated pre-existing changes; `fix/user-session-security` does not exist; `../helpdesk-platform-user-session-security` does not exist. If branch or directory exists, stop and inspect; do not use `git worktree add --force`.

- [ ] **Step 2: Create worktree**

```powershell
git worktree add -b fix/user-session-security ../helpdesk-platform-user-session-security develop
```

Expected: new sibling directory created; new branch `fix/user-session-security` points to local `develop`; original checkout remains unchanged.

- [ ] **Step 3: Verify worktree**

```powershell
git worktree list
git -C ../helpdesk-platform-user-session-security rev-parse --abbrev-ref HEAD
git -C ../helpdesk-platform-user-session-security status --short
```

Expected: current branch in new worktree is `fix/user-session-security`; `git status --short` in new worktree is empty; no files copied from original checkout's working tree. The approved design/plan files are used only if they have already been committed to `develop`, or copied/applied intentionally inside the new worktree without carrying unrelated changes; do not implement source changes outside the worktree.

---

### Task 1: Add failing tests for safe channel-selection output

**Files:**
- Create: `webShell/src/jsTest/kotlin/org/lpmti/helpdeskplatform/gate/GateAppLogTest.kt`
- Modify later in Task 2: `webShell/src/jsMain/kotlin/org/lpmti/helpdeskplatform/gate/GateApp.kt`

**Interfaces:**
- Consumes: planned `renderChannelSelectionLog(selected: String?, channel: String): String`.
- Produces: pinned output `[gate] Каналы пользователя: selected=<selected-or-null>, channel=<channel>`; no `email`, `allowed`, `users`, `ChannelAccess`, raw exception fields.

- [ ] **Step 1: Check test scaffolding**

Run:

```powershell
.\gradlew :webShell:tasks
```

Expected: identify JS test task, normally `:webShell:jsTest`; confirm `kotlin.test.Test`, `kotlin.test.assertEquals`, `kotlin.test.assertFalse` availability through Kotlin test; no Gradle changes unless a test runtime is truly missing.

- [ ] **Step 2: Write failing test for output shape**

```kotlin
package org.lpmti.helpdeskplatform.gate

import kotlin.test.Test
import kotlin.test.assertEquals

class GateAppLogTest {
    @Test
    fun `channel selection log contains only channel and selection`() {
        val output = renderChannelSelectionLog(
            selected = "stable",
            channel = "beta",
        )

        assertEquals(
            "[gate] Каналы пользователя: selected=stable, channel=beta",
            output,
            "В лог должны попадать только selected и channel; входные данные: selected=stable, channel=beta",
        )
    }
}
```

- [ ] **Step 3: Run test to verify it fails**

Run:

```powershell
.\gradlew :webShell:jsTest
```

Expected: FAIL, `renderChannelSelectionLog` unresolved reference, or output mismatch if renderer already exists; do not change test expectations to match leaking output.

- [ ] **Step 4: Add no-PII test for unavailable channels**

Append test:

```kotlin
@Test
fun `channel selection log omits personal data when channels file is unavailable`() {
    val output = renderChannelSelectionLog(
        selected = null,
        channel = "stable",
    )

    assertEquals(
        "[gate] Каналы пользователя: selected=null, channel=stable",
        output,
        "При ошибке каналов выводить только selected=null и channel=stable",
    )
    assertFalse(output.contains("person@example.invalid"), "Email не должен попадать в output; output=$output")
    assertFalse(output.contains("email="), "Поле email не должно попадать в output; output=$output")
    assertFalse(output.contains("allowed="), "Поле allowed не должно попадать в output; output=$output")
    assertFalse(output.contains("users="), "Поле users не должно попадать в output; output=$output")
}
```

- [ ] **Step 5: Add test that disallowed diagnostic fields are not emitted**

Append test; caller scope contains synthetic `email`, `allowed`, `users`, `access`, but renderer accepts only `selected`, `channel`; assert output equals exact safe string and contains no `email`, `allowed`, `users`, `person@example.invalid`, `allowed`, `users`. Use `person@example.invalid`, synthetic `allowed = listOf("stable")`, synthetic `email = "person@example.invalid"`; no real PII.

- [ ] **Step 6: Add `fetchChannelsFile` error scenario test if scaffolding permits**

Create/extend GateApp test with `fetchChannelsFile` throwing `Throwable("person@example.invalid")`; `fetchManifest` returns valid manifest or `storage.lastUrl` fallback prevents `lastUrlFallback` error; `window.location.replace` is stubbed or `resolveLink` is tested in isolation; capture `console.log`, `console.error`, `console.warn`; assert no `person@example.invalid`, no `email=`, no `allowed=`, no raw exception contents; assert `selected=null`, `channel=<last-known-or-default>`. If Kotlin/JS `window.location.replace` cannot be stubbed simply, pin `renderChannelSelectionLog(null, ChannelSelection.select(null, lastChannel))` + source inspection, and state what was not checked; do not claim full integration test passed.

- [ ] **Step 7: Run no-PII tests**

Run `.\gradlew :webShell:jsTest`; expected FAIL only because renderer not implemented / previous output contained `email`, `allowed`, not because test expectations are changed.

---

### Task 2: Implement minimal safe renderer and replace `GateApp` `console.log`

**Files:**
- Modify: `webShell/src/jsMain/kotlin/org/lpmti/helpdeskplatform/gate/GateApp.kt`
- Test: `webShell/src/jsTest/kotlin/org/lpmti/helpdeskplatform/gate/GateAppLogTest.kt`

**Interfaces:**
- Consumes: `access?.selected`, `channel`; `access?.allowed` remains input to `ChannelSelection.select`; `email` remains input to `ChannelsFile.accessFor`.
- Produces: `internal fun renderChannelSelectionLog(selected: String?, channel: String): String`.
- Does not produce/consume session id/hash, anonymous user id, `allowed` output, email output, PII output.

- [ ] **Step 1: Add renderer**

```kotlin
internal fun renderChannelSelectionLog(selected: String?, channel: String): String =
    "[gate] Каналы пользователя: selected=$selected, channel=$channel"
```

Place it in `GateApp.kt`, package `org.lpmti.helpdeskplatform.gate`, no new file. `selected=$selected` renders `null` when no selection; `channel` is always non-empty per `ChannelSelection.select`.

- [ ] **Step 2: Replace `console.log`**

Replace current `email=...`, `allowed=...`, `selected=...`, `channel=...` message with:

```kotlin
console.log(renderChannelSelectionLog(selected = access?.selected, channel = channel))
```

Keep `val access`, `val channel`, `manifest`, `target`, `storage`, `ResolvedLink`, `lastUrlFallback`, `email`, `ChannelSelection.select`, `ChannelsFile.accessFor` unchanged.

- [ ] **Step 3: Run focused tests**

Run `.\gradlew :webShell:jsTest`; expected PASS for renderer/no-PII tests; run `ChannelSelectionTest` in `core:update:impl` if available; no changes to `ChannelSelectionTest` unless test infrastructure requires, and no masking failures.

- [ ] **Step 4: Check raw exception output before considering scope expansion**

Inspect and test `GateApp.run()` `console.error("[gate] Ошибка запуска: $e")`, `GateServiceWorker` `console.warn("[gate] Не удалось зарегистрировать Service Worker: $e")`, `GateApp.console.log`. Use synthetic `Throwable("person@example.invalid")`, `Throwable.message`, `toString`, stack trace scan. Only if output can contain PII, replace raw `$e`, `e.toString()`, `e.message`, stack trace with stable safe error code or safe exception type. Keep `[gate]` and Russian text. On `fetchChannelsFile` error no raw `fetchChannelsFile` exception is printed because `runCatching.getOrNull()`. Record what was checked and what was not checked; do not claim `GateServiceWorker` changed unless it was.

- [ ] **Step 5: Search source**

```powershell
rg -n "email=\$email|email=" webShell webResources webApp core features maxminiappapi
rg -n "console\.(log|error|warn|info|debug).*email|console\.(log|error|warn|info|debug).*\.email" webShell webResources webApp core features maxminiappapi
rg -n "allowed=\$\{access|allowed=.*orEmpty|users=" webShell webResources webApp core features maxminiappapi
rg -n "console\.(log|error|warn|info|debug)" webShell webResources webApp core features maxminiappapi
```

Expected: no `email=$email`, no console call containing `email`, `.email`, `email=`, `allowed`, `users`, `ChannelAccess`, raw `$e` output proven to carry PII. Remaining `email` uses are `resolveLink(email)`, `accessFor(email)`, `authResponse.email`, `AuthorizationImpl` request URL, docs, tests; `allowed` uses remain in `ChannelSelection`; raw `$e` outputs remain only if scan/test shows no PII. `docs/security`, `api_key=helpdesk`, `fetch` URLs are out of scope.

---

### Task 3: Full verification, coverage, diff review

**Files:**
- Read: changed `GateApp.kt`, `GateAppLogTest.kt`, optional sanitized `GateServiceWorker.kt`.
- Update generated: `coverage-badge.svg`.
- No Gradle changes.

**Interfaces:**
- Consumes: implementation from Task 2; verification commands; AC1–AC3 from `#168`; process constraints.
- Produces: evidence `detekt`, `allTests`, `generateCoverageBadge`, search results, `git diff`; no claims without command output.

- [ ] **Step 1: Run linter**

```powershell
.\gradlew detekt
```

Expected `BUILD SUCCESSFUL`; 0 issues. If `detekt` fails on changed code, fix cause; if baseline unrelated failure exists, report exactly; do not weaken checks.

- [ ] **Step 2: Run full tests**

```powershell
.\gradlew allTests
```

Expected `BUILD SUCCESSFUL`; report failures honestly; no skipped test renamed or test edited to hide leak.

- [ ] **Step 3: Run targeted test**

```powershell
.\gradlew :webShell:jsTest
```

Expected `BUILD SUCCESSFUL`; no-PII tests + renderer tests PASS; `ChannelSelection` behavior unchanged. If full integration test was not possible, list what was verified by renderer test + source scan + what was not checked.

- [ ] **Step 4: Regenerate coverage badge**

```powershell
.\gradlew generateCoverageBadge
```

Expected `BUILD SUCCESSFUL`; `coverage-badge.svg` updated only if generated output changed; include it in changed files if PR/commit will be made later.

- [ ] **Step 5: Check Gradle warnings if Gradle changed**

Only if `webShell/build.gradle.kts`, `build.gradle.kts`, `settings.gradle.kts`, `gradle/`, `buildSrc`, `build-logic`, `gradle.properties`, `gradle-wrapper.properties`, or plugin aliases changed:

```powershell
.\gradlew --warning-mode=fail help
```

Expected `BUILD SUCCESSFUL`. This is not expected for current scope.

- [ ] **Step 6: Check diff and AC**

```powershell
git diff --check
git diff
git status --short
```

Self-review checklist:

1. `GateApp` output contains `[gate]`, `selected`, `channel`; no `email`, `allowed`, `users`, raw exception, PII.
2. `email` passed to `accessFor(email)` still uses original lowercased server lookup per `ChannelsFile`; not printed.
3. `fetchChannelsFile` error output `selected=null`, `channel=storage.lastChannel` or `ChannelSelection.DEFAULT_CHANNEL`, no email; `console.error` on `fetchChannelsFile` error is not involved.
4. `fetchChannelsFile` success no-user case `ChannelsFile.accessFor` returns `default`; output no email; `allowed` used for selection but not printed.
5. `ChannelSelection` tests still prove `selected`, `allowed`, `lastChannel`, `DEFAULT_CHANNEL`, `selected in allowed`, `allowed.firstOrNull`, blank `selected`, blank `lastChannel`, `selected==null`, `access==null`.
6. No changes outside `#168`; no changes to `docs/security`, `api_key`, `AuthorizationImpl`, `GateServiceWorker`, `ChannelsFile`, `ChannelSelection`, Gradle, or unrelated `TaskDetails*`.
7. Original checkout uncommitted changes remain in original checkout, not in this worktree/diff.
8. Design doc status and plan checkboxes are updated as work progresses; no GitHub issue/board changes.
9. Pre-PR `coverage-badge.svg` update recorded.
10. Fresh verification output exists for every success claim.

- [ ] **Step 7: Map AC1–AC3**

- **AC1:** `GateApp.console.log` contains no email; rendered output contains only `selected`, `channel`; `email`/`allowed` removed. Evidence `GateAppLogTest`, source scan, `GateApp.kt`.
- **AC2:** `fetchChannelsFile` error test/source check shows no personal data; `access == null`, `selected=null`, `channel=fallback`, no raw exception; `console.error` no-PII check result recorded.
- **AC3:** code search no email logging; `.\gradlew detekt` `BUILD SUCCESSFUL`; `.\gradlew allTests` `BUILD SUCCESSFUL`; `.\gradlew :webShell:jsTest` `BUILD SUCCESSFUL`; `.\gradlew generateCoverageBadge` `BUILD SUCCESSFUL`; `git diff --check` clean.

## Review Focus Tests

- `fetchChannelsFile` failure output no PII; verified in `channel selection log omits personal data when channels file is unavailable` + `fetchChannelsFile` error scenario if scaffolding permits.
- `channels.json` no user match output no PII; verified `channels.json loaded but no user-specific match` scenario + `ChannelSelectionTest`.
- `selected=null`, `allowed=[]`, `lastChannel` empty/non-empty output safe; verified renderer + `ChannelSelectionTest`.
- `selected` not in `allowed`, `allowed` non-empty output does not print full `allowed`; verified renderer output shape.
- Raw exception containing synthetic email output safe or source inspection records not reachable / sanitized; verified `GateApp` + `GateServiceWorker`.
- No `console.log`, `console.error`, `console.warn`, `console.info`, `console.debug` anywhere in client outputs `email`, `.email`, `email=`, `allowed`, `users`, `ChannelAccess`, raw exception message.

## Self-Review

- **Spec coverage:** Worktree Task 0 implements spec requirement; Task 1 pins output shape/no-PII; Task 2 implements minimal cleanup; Task 3 checks raw exception output, tests, no-PII search, `detekt`, `allTests`, coverage, AC1–AC3. `GateServiceWorker` explicitly inspected but not changed unless PII path is proven. No email replacement hash/session id. No `GateApp` removal. No `ChannelSelection` change. No `console.log` removal. No unrelated scope.
- **Step scan:** Every step has checkable result. No `TBD`, no vague edge cases, no unnamed tests, no unnamed helper, no implementation body beyond exact renderer and replacement. Full GateApp integration test has explicit fallback if scaffolding prevents it; then record what was not checked rather than claim it passed.
- **Type consistency:** `renderChannelSelectionLog(selected: String?, channel: String): String`; called with `selected = access?.selected`, `channel = channel`. No other name/signature variants. `access?.selected` is `String?`; `channel` is `String`; `email` remains `String`. `GateServiceWorker` unchanged by default. `coverage-badge.svg` generated. Branch `fix/user-session-security`; worktree `../helpdesk-platform-user-session-security`.
- **Review Focus:** Five+ failure modes listed; each mapped to test/source inspection; existing `ChannelSelection` tests reused; renderer test added; `fetchChannelsFile` error test added if scaffolding permits, otherwise explicitly reported as not checked.
- **Proportion:** Plan is longer than minimal diff because it preserves process/worktree/verification constraints; core implementation is one renderer + one `console.log` replacement + focused tests.

## Execution Handoff

Plan complete and saved to `docs/superpowers/plans/2026-12-08-user-session-security.md`. Please review the plan. Does it capture what you want?

Execution method has already been supplied: **native driven**. After plan review/approval, use `superpowers:executing-plans`. Create the worktree as Task 0 only after explicit approval; do not implement from original checkout or carry over unrelated changes. No implementation has started.
