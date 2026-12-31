# phase-0001 — Add NetworkGate and active-network watcher

- Status: done
- Owner: executor
- Depends on: none
- Goal: Add a pure, unit-tested `NetworkGate` for per-network approval of plain `http://` phones and wire Android's `ConnectivityManager` default network handle into `CompanionApp` with zero new permissions.
- Done when: `ANDROID_HOME="${ANDROID_HOME:-/opt/homebrew/share/android-commandlinetools}" ./gradlew :app:testDebugUnitTest --tests "io.github.lazydroidhost.companion.NetworkGateTest"` passes and `:app:compileDebugKotlin` succeeds.
- Pattern to follow: `app/src/main/java/io/github/lazydroidhost/companion/data/Address.kt`, `app/src/main/java/io/github/lazydroidhost/companion/CompanionApp.kt`, `app/src/test/java/io/github/lazydroidhost/companion/PhonesTest.kt`

## Context
Read `DOX.md` before editing. `ACCESS_NETWORK_STATE` is already declared in `app/src/main/AndroidManifest.xml:15` — do NOT add any new permission (especially no location permission). Never edit `design/`.
Decisions made by planner:
1. **`app/src/main/java/io/github/lazydroidhost/companion/data/NetworkGate.kt`**:
   - Pure Kotlin class (no Android imports, so it runs on plain JVM JUnit tests) backed by `MutableStateFlow<Map<String, Approved>>` where `Approved(val address: String, val network: Long)`.
   - Exposes `val approvals: StateFlow<Map<String, Approved>>` (or a helper `fun allowed(phone: Phone, network: Long?): Boolean` plus `StateFlow` revision/state so Compose recomposes immediately on approval or network change).
   - Rules for `allowed(phone: Phone, network: Long?)`:
     - If `!Address.isOpen(phone.address)` (`https://` or loopback `localhost`/`127.x`/`::1`), ALWAYS return `true` (even when `network == null`).
     - If `Address.isOpen(phone.address)`: return `network != null && approvals.value[phone.id] == Approved(phone.address, network)`.
     - Notice keying approval by BOTH `phone.address` AND `network` means editing a phone's address to another `http://` host automatically invalidates old approval, and switching Wi-Fi networks (new `networkHandle`) or cold-starting the app (empty in-memory map) immediately pauses polling!
   - Methods:
     - `fun approve(phone: Phone, network: Long?)`: if `network != null && Address.isOpen(phone.address)`, records `phone.id -> Approved(phone.address, network)`.
     - `fun forget(id: String)`: removes `id` from `approvals`.
2. **`app/src/main/java/io/github/lazydroidhost/companion/CompanionApp.kt`**:
   - Hold `val openNetworks = NetworkGate()` and `private val _network = MutableStateFlow<Long?>(null); val network: StateFlow<Long?> = _network`.
   - In `onCreate()`, initialize `_network.value = connectivity.activeNetwork?.networkHandle` and register `connectivity.registerDefaultNetworkCallback(...)` (minSdk is 28, so `registerDefaultNetworkCallback` and `Network.networkHandle` are available on all supported Android versions):
     - `onAvailable(network: Network)` → `_network.value = network.networkHandle`
     - `onLost(network: Network)` → if `_network.value == network.networkHandle`, set `_network.value = connectivity.activeNetwork?.networkHandle` (or `null` if none).
   - Wrap registration in `runCatching` (matching defensive Android platform patterns in this codebase) so a device quirk never crashes `onCreate()`.

## Scope
- In: `app/src/main/java/io/github/lazydroidhost/companion/data/NetworkGate.kt` (new), `app/src/main/java/io/github/lazydroidhost/companion/CompanionApp.kt`, `app/src/test/java/io/github/lazydroidhost/companion/NetworkGateTest.kt` (new)
- Out: `design/`, `app/src/main/AndroidManifest.xml`, `app/src/main/java/io/github/lazydroidhost/companion/ui/`, `app/src/main/java/io/github/lazydroidhost/companion/api/`, `README.md`, `DOX.md`

## Sub-tasks
1. [done] Create `data/NetworkGate.kt` implementing per-phone, per-address, per-network in-memory approval for `Address.isOpen` phones — done when: `:app:compileDebugKotlin` succeeds.
2. [done] Wire `openNetworks` and `ConnectivityManager.registerDefaultNetworkCallback` (`network: StateFlow<Long?>`) into `CompanionApp.kt` without adding any manifest permission — done when: `:app:compileDebugKotlin` succeeds.
3. [done] Create `NetworkGateTest.kt` covering: `https://` and `http://127.0.0.1` always allowed (including `network == null`), `http://` LAN phone paused on cold start, approved on current network (and not for another phone), immediately paused on network handle change or `network == null`, invalidated when address changes, and cleared on `forget(id)` — done when: `NetworkGateTest` passes cleanly.

## Verify
```sh
ANDROID_HOME="${ANDROID_HOME:-/opt/homebrew/share/android-commandlinetools}" ./gradlew :app:testDebugUnitTest --tests "io.github.lazydroidhost.companion.NetworkGateTest"
```

## Escalate when
- `ConnectivityManager.registerDefaultNetworkCallback` or `networkHandle` triggers any API-level lint error for minSdk 28 → stop, set `Status: needs-human — reason: <exact error>`
- Existing tests fail after editing `CompanionApp.kt` → stop, set `Status: needs-human — reason: <test name and failure>`

## Log
- (append-only, one line per event)
- sub-task 1: created `data/NetworkGate.kt` (`approvals`, `allowed`, `approve`, `forget`; nested `NetworkGate.Approved`)
- sub-task 2: added `openNetworks`, `network` and `watchNetwork()` to `CompanionApp.kt`; if registration fails, `network` becomes null, so `http://` phones stay paused (choice of the executor: the phase only asked for `runCatching`)
- sub-task 3: created `NetworkGateTest.kt` with 7 tests
- for the planner: while a VPN is the default network, a change of the Wi-Fi below it may keep the same handle, so an approval could carry over (reasoned, not tested)

## Evidence
- (append-only: command → observed result)
- sub-task 1: `./gradlew :app:compileDebugKotlin` → BUILD SUCCESSFUL
- sub-task 2: `./gradlew :app:compileDebugKotlin` → BUILD SUCCESSFUL; `git status` shows `AndroidManifest.xml` unchanged
- sub-task 3 and Verify: `./gradlew :app:testDebugUnitTest --tests "io.github.lazydroidhost.companion.NetworkGateTest"` → BUILD SUCCESSFUL; 7 tests, 0 failures, 0 errors, 0 skipped
- extra, for "Escalate when": `./gradlew testDebugUnitTest lintDebug` → BUILD SUCCESSFUL; 64 app tests, 0 failures; no `NewApi` issue, and none in `CompanionApp.kt` or `NetworkGate.kt`
- not tested: the network callback on a device or emulator
