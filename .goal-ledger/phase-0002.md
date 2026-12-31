# phase-0002 — Gate http:// polling and add unencrypted badges and prompt

- Status: done
- Owner: executor
- Depends on: phase-0001
- Goal: Stop automatic polling of inactive `http://` phones on `PhonesScreen`, pause active `http://` polling on cold start or network change with a one-tap Connect prompt, and display persistent unencrypted warnings on `http://` phones.
- Done when: `ANDROID_HOME="${ANDROID_HOME:-/opt/homebrew/share/android-commandlinetools}" ./gradlew :app:testDebugUnitTest :app:lintDebug` passes and every polling call site (`Remote`, `PhonesScreen`, `LogView`, `StatisticsScreen`, `WebsitesScreen`) is gated when `http://` is not approved on the current network.
- Pattern to follow: `app/src/main/java/io/github/lazydroidhost/companion/ui/Remote.kt`, `app/src/main/java/io/github/lazydroidhost/companion/ui/PhonesScreen.kt`, `app/src/main/java/io/github/lazydroidhost/companion/ui/AppScreen.kt`, `app/src/main/java/io/github/lazydroidhost/companion/ui/ConnectScreen.kt`

## Context
Read `DOX.md` before editing. Never edit `design/`. Use plain words and short sentences for people without a technical background.
Every background API request site in `ui/` was audited:
- `Remote.kt`: `rememberRemote` (`remote.follow()`) and `rememberAnswer(...)`
- `PhonesScreen.kt`: `rememberState(app, phone)` (polls every saved phone every 15 s)
- `LogView.kt`: `LaunchedEffect` polling `client.log(...)`
- `StatisticsScreen.kt`: `rememberAnswer` polling `remote.client.statistics(...)`
- `WebsitesScreen.kt`: `rememberAnswer` polling `remote.client.statistics(...)`
- `ConnectScreen.kt`: explicit user-initiated `Connect`/`Save` button

Decisions made by planner:
1. **`Remote.kt`**:
   - Add `val open: Boolean = Address.isOpen(phone.address)` on `Remote`.
   - Track `var paused by mutableStateOf(false)` and `var offline by mutableStateOf(false)` on `Remote`, plus a callback `val connectHere: () -> Unit` (calling `app.openNetworks.approve(phone, app.network.value)`).
   - Update `Remote.asleep`: `paused || problem != null || status?.awake == false`.
   - In `rememberRemote(app, phone)`: collect `app.network` and `app.openNetworks.approvals` with `collectAsStateWithLifecycle()`. Compute `val allowed = app.openNetworks.allowed(phone, network)`. Set `remote.paused = !allowed` and `remote.offline = remote.open && network == null`.
   - In `LaunchedEffect(owner, remote, allowed)`: ONLY call `remote.follow()` when `allowed` is `true`! (When `allowed` flips to `false` on a network change, Compose cancels the effect immediately so polling stops at once.)
   - In `Remote.change(...)`: if `paused`, return early (or set `refusal = "Connect on this network first."`) so no mutation can send a key while paused.
   - Add `enabled: Boolean = true` parameter to `rememberAnswer(vararg key: Any?, every: Long, enabled: Boolean = true, ask: suspend () -> T): T?` — when `!enabled`, do NOT run the polling loop in `LaunchedEffect(owner, enabled, *key)`.
   - In `WithStatus(remote, edit, content)`:
     - When `remote.paused`: render a `Box(Modifier.wholeWidth())` with `Section("Connection isn't encrypted", Symbol.WARNING, tint = palette.warn)` containing plain text explaining that this phone uses plain `http://` and the app waits on each network before sending the key, a primary `Button("Connect on this network", enabled = !remote.offline) { remote.connectHere() }` (plus `Muted("No network connection right now.")` when `remote.offline`), and `OutlinedButton(onClick = edit) { Text("Change address or key") }`. Do NOT render `content(status)` while paused (or do not poll — returning before `content(status)` also ensures no nested `WebsitesScreen`/`StatisticsScreen` `rememberAnswer` starts while paused!).
     - When `!remote.paused && remote.open`: show a compact persistent unencrypted notice (`Box(Modifier.wholeWidth()) { Section("Connection isn't encrypted", Symbol.WARNING, tint = palette.warn) { Muted("Your key travels in plain text on this network. Turn on HTTPS in LazyDroidHost under Connect > Admin page.") } }`) — or keep it clean and non-intrusive at the top/bottom of `WithStatus` (putting it as a compact `WholeWidth` warning card or `StateMark` row; let's use a compact `Box(Modifier.wholeWidth()) { Panel { StateMark("Not encrypted — key travels in plain text on this network", Symbol.WARNING, palette.warn) } }` so it stays one crisp line on every tab without pushing all content down!).
2. **`AppScreen.kt` & `LogView.kt` & `StatisticsScreen.kt` & `WebsitesScreen.kt`**:
   - In `PhoneHeader` (`AppScreen.kt:132`): when `remote.paused`, show subtitle `"Waiting for you to connect"` and hide Start/Stop buttons (`val awake = status?.awake?.takeIf { !remote.paused && remote.problem == null }`).
   - In `AppScreen.kt:94` (`Tab.LOG`): wrap `LogView` or check `remote.paused` inside `LogView` (better: check `if (remote.paused)` right at the top of `LogView` — since `SiteScreen` also renders `LogView` — rendering the same paused `ConnectOnThisNetwork(remote, edit)` composable and returning BEFORE `LogView`'s `LaunchedEffect` runs! Pass `edit` or reuse a small internal `PausedCard(remote, edit)` composable from `Remote.kt`!). Check `SiteScreen.kt` to see how `SiteScreen` calls `LogView` and pass `edit` or omit the edit button if needed (even better: `SiteScreen` ALREADY has `edit: () -> Unit` at `AppScreen.kt:115`!).
   - In `StatisticsScreen.kt` and `WebsitesScreen.kt`: pass `enabled = !remote.paused` to `rememberAnswer(...)` as defense-in-depth.
3. **`PhonesScreen.kt`**:
   - Collect `network by app.network.collectAsStateWithLifecycle()` and `approvals by app.openNetworks.approvals.collectAsStateWithLifecycle()`.
   - For each phone, compute `val open = Address.isOpen(phone.address)` and `val shouldPoll = !open || (phone.id == phones.inUseId && app.openNetworks.allowed(phone, network))`.
   - Pass `enabled = shouldPoll` into `rememberState(app, phone, enabled = shouldPoll)` so inactive `http://` phones NEVER send a single HTTP request!
   - When `open`, show a persistent unencrypted badge on the phone's card (`StateMark("Not encrypted", Symbol.WARNING, palette.warn)`).
   - For unpolled `http://` phones (`!shouldPoll`), display clear status text: `(if (phone.id == phones.inUseId) "In use. " else "") + "Not checked automatically over plain HTTP. Tap Use to connect."` (or if `phone.id == phones.inUseId`, `"In use. Waiting for you to connect on this network."`).
   - On `Forget` confirmation (`PhonesScreen.kt:116`), also call `app.openNetworks.forget(phone.id)`.
   - Fix `Header` subtitle counts (`PhonesScreen.kt:57-68`): count `polled = all.count { shouldPoll }` so `asked` compares against `polled` instead of `all.size` (otherwise the header stays stuck on `"N phones"` whenever an unpolled `http://` phone exists).
4. **`ConnectScreen.kt`**:
   - After `PhoneClient(app.http, whole).status()` succeeds and `app.store.update { it.with(whole) }` runs (`ConnectScreen.kt:96-97`), call `app.openNetworks.approve(whole, app.network.value)` so the user is not immediately prompted again on the very network they just connected on!

## Scope
- In: `app/src/main/java/io/github/lazydroidhost/companion/ui/Remote.kt`, `app/src/main/java/io/github/lazydroidhost/companion/ui/PhonesScreen.kt`, `app/src/main/java/io/github/lazydroidhost/companion/ui/AppScreen.kt`, `app/src/main/java/io/github/lazydroidhost/companion/ui/ConnectScreen.kt`, `app/src/main/java/io/github/lazydroidhost/companion/ui/LogView.kt`, `app/src/main/java/io/github/lazydroidhost/companion/ui/SiteScreen.kt`, `app/src/main/java/io/github/lazydroidhost/companion/ui/StatisticsScreen.kt`, `app/src/main/java/io/github/lazydroidhost/companion/ui/WebsitesScreen.kt`
- Out: `design/`, `app/src/main/java/io/github/lazydroidhost/companion/api/`, `app/src/main/java/io/github/lazydroidhost/companion/update/`, `README.md`, `DOX.md`

## Sub-tasks
1. [done] Update `Remote.kt` (`open`, `paused`, `offline`, `connectHere`, gated `rememberRemote` & `rememberAnswer`, `PausedCard` and compact persistent unencrypted notice in `WithStatus`) and `ConnectScreen.kt` (approve on successful connect/save) — done when: `:app:compileDebugKotlin` succeeds.
2. [done] Update `PhonesScreen.kt` to never auto-poll inactive `http://` phones, show persistent `"Not encrypted"` badge on every `http://` phone card, clear approval on Forget, and keep Header awake/asked counts accurate — done when: `:app:compileDebugKotlin` succeeds.
3. [done] Update `AppScreen.kt`, `LogView.kt`, `SiteScreen.kt`, `StatisticsScreen.kt`, and `WebsitesScreen.kt` so `PhoneHeader` reflects paused state and no tab polls while `remote.paused` is true — done when: `:app:testDebugUnitTest :app:lintDebug` passes with zero errors.

## Verify
```sh
ANDROID_HOME="${ANDROID_HOME:-/opt/homebrew/share/android-commandlinetools}" ./gradlew :app:testDebugUnitTest :app:lintDebug
```

## Escalate when
- Any existing `design/` component lacks a layout/modifier needed by `PausedCard` or the persistent badge (remember `design/` must NEVER be edited here) → stop, set `Status: needs-human — reason: <exact missing piece>`
- Any screen other than the listed `Scope: In` files calls `PhoneClient` or `remote.client` automatically → stop, set `Status: needs-human — reason: <file:line>`

## Log
- (append-only, one line per event)
- sub-task 1: gated `rememberRemote`, `rememberAnswer` and `Remote.change`; added `PausedCard` and `OpenNotice`; ConnectScreen approves after a successful connect or save, for the network that was in use when the user tapped the button
- sub-task 1: `Remote.client` is now a getter that checks the network again for each request and throws a `PhoneException` if it isn't approved, because the screen hears about a new network a moment late; this also covers the backup button in BackupCard
- sub-task 2: PhonesScreen asks only https phones and the approved phone in use; badge on every open phone; Forget clears the approval; the header counts only phones that are asked ("1 of 2 checked phones is awake")
- sub-task 3: PhoneHeader shows the paused state and hides Start/Stop; LogView returns before its polling while paused; Log tab shows the notice; statistics and curves pass `enabled`

## Evidence
- (append-only: command → observed result)
- sub-task 1: `./gradlew :app:compileDebugKotlin` → BUILD SUCCESSFUL
- sub-task 2: `./gradlew :app:compileDebugKotlin` → BUILD SUCCESSFUL
- sub-task 3 and Verify: `ANDROID_HOME="${ANDROID_HOME:-/opt/homebrew/share/android-commandlinetools}" ./gradlew :app:testDebugUnitTest :app:lintDebug` → exit 0, BUILD SUCCESSFUL; 64 tests, 0 failed; lint 0 errors, 3 warnings
- not done: no run on a device or emulator, and no new unit test for the screens
