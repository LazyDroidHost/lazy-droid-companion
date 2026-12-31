# phase-0002 — Guard edit-address credential reuse and protect secret screens with FLAG_SECURE

- Status: done
- Owner: executor
- Depends on: phase-0001
- Goal: Require explicit user confirmation before reusing saved secrets on a changed host or `https` -> `http` downgrade in `ConnectScreen`, refuse saving Cloudflare Access on `http://`, and set `FLAG_SECURE` while `ConnectScreen` or secret `AppSettingsCard` is visible.
- Done when: `ANDROID_HOME="${ANDROID_HOME:-/opt/homebrew/share/android-commandlinetools}" ./gradlew --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` exits 0 with unit tests for the address-change confirmation logic and `KeepScreenPrivate()` wired into `ConnectScreen.kt` and `AppSettingsCard.kt`.
- Pattern to follow: `app/src/main/java/io/github/lazydroidhost/companion/ui/ConnectScreen.kt:69-145` for dialog and validation flow, and `app/src/main/java/io/github/lazydroidhost/companion/ui/AppSettingsCard.kt:34-55`.

## Context
- Covers two Low findings from `security-assessment-report/13-ldh-companion.md`:
  1. Edit-address credential guard (`ui/ConnectScreen.kt`):
     - When `access` is enabled and `where` starts with `http://` (`!where.toHttpUrl().isHttps`), set `problem = "Cloudflare Access needs an https address."` and refuse before sending any request.
     - Extract a small `internal` pure helper (e.g., `internal enum class AddressChange { NONE, HOST_CHANGED, DOWNGRADED_TO_HTTP }` and `internal fun addressChangeWarning(savedAddress: String?, newAddress: String, reusingSecrets: Boolean): AddressChange`):
       - Returns `NONE` if `savedAddress == null` or `!reusingSecrets`.
       - Parses both URLs with `toHttpUrlOrNull()`.
       - If `old.isHttps && !next.isHttps` → `DOWNGRADED_TO_HTTP` (highest-risk warning, even if host also changed, or handle both cleanly in dialog copy).
       - Else if `!old.host.equals(next.host, ignoreCase = true)` → `HOST_CHANGED`.
       - Else → `NONE` (port-only change on same host or `http` -> `https` upgrade on same host does not nag).
     - In `ConnectScreen.kt`, compute `val reusingSecrets = saved != null && (key.isBlank() || (access && (accessId.isBlank() || accessSecret.isBlank())))`. Before calling `certificate()` or `status()`, if `addressChangeWarning(saved?.address, where, reusingSecrets) != AddressChange.NONE` and the user has not yet confirmed this `where`, show an `AlertDialog` explaining clearly in plain words what is happening (either sending the saved key to another address, or downgrading from `https` to unencrypted `http` — or both if both changed) with `"Send"` and `"Cancel"` buttons. Only proceed after `"Send"`.
     - If `saved != null` and host changed, also treat `trusted` carefully: only keep `trusted` automatically if the host did not change (so changing to a different self-signed host prompts `CertificateQuestion` unless user compares it).
  2. `FLAG_SECURE` (`ui/PrivateScreen.kt`, `ui/ConnectScreen.kt`, `ui/AppSettingsCard.kt`):
     - Create `app/src/main/java/io/github/lazydroidhost/companion/ui/PrivateScreen.kt` with a reference-counted `@Composable internal fun KeepScreenPrivate()` that adds `WindowManager.LayoutParams.FLAG_SECURE` on `Activity.window` on `0 -> 1` and clears it on `1 -> 0` on dispose.
     - Call `KeepScreenPrivate()` in `ConnectScreen` and in `AppSettingsCard` when `asked.settings.any { it.secret }`.
- Never edit `design/`.

## Scope
- In: `app/src/main/java/io/github/lazydroidhost/companion/ui/ConnectScreen.kt`, `app/src/main/java/io/github/lazydroidhost/companion/ui/PrivateScreen.kt` (new), `app/src/main/java/io/github/lazydroidhost/companion/ui/AppSettingsCard.kt`, `app/src/test/java/io/github/lazydroidhost/companion/ConnectGuardTest.kt` (new)
- Out: `design/**`, `app/src/main/java/io/github/lazydroidhost/companion/ui/MainActivity.kt`

## Sub-tasks
1. [done] In `ui/ConnectScreen.kt`: (a) reject `access && !where.toHttpUrl().isHttps` with `"Cloudflare Access needs an https address."`; (b) add `internal enum class AddressChange` and `internal fun addressChangeWarning(...)`; (c) prompt an explicit confirmation `AlertDialog` before probing/sending whenever editing a saved phone changes the host or downgrades `https` to `http` while reusing any saved secret, and clear `trusted` if the host changed before probing. — done when: `ConnectScreen.kt` compiles cleanly and `ConnectGuardTest.kt` tests new phone, same host/port change, `http`->`https` upgrade, host change with reused key, host change with newly typed key, `https`->`http` downgrade with reused key, and `https`->`http` downgrade with newly typed key.
2. [done] Create `ui/PrivateScreen.kt` with reference-counted `@Composable internal fun KeepScreenPrivate()` and call it in `ui/ConnectScreen.kt` and `ui/AppSettingsCard.kt` (when `asked.settings.any { it.secret }`). — done when: `rg -n "KeepScreenPrivate" app/src/main/java/io/github/lazydroidhost/companion/ui/` matches definition + both call sites and `:app:assembleDebug :app:testDebugUnitTest :app:lintDebug` passes.

## Verify
```sh
ANDROID_HOME="${ANDROID_HOME:-/opt/homebrew/share/android-commandlinetools}" ./gradlew --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

## Escalate when
- Any Lint or Compose warning/error occurs in `ConnectScreen.kt` or `PrivateScreen.kt` → stop, set `Status: needs-human — reason: <exact error>`.

## Log
- (append-only, one line per event)
- sub-task 1: ConnectScreen refuses Access without https, asks before saved secrets go to another host or from https to http, and keeps the trusted fingerprint only for the host it belongs to; ConnectGuardTest added. Left ongoing only because of the "compiles cleanly" question
- sub-task 2: PrivateScreen.kt counts per window; called in ConnectScreen and in AppSettingsCard if a setting is secret. Written in the same edit as sub-task 1, before the warnings were seen
- escalated: Compose deprecation warnings in ConnectScreen.kt, older than this phase
- planner accepted the two pre-existing PasswordVisualTransformation deprecation warnings in ConnectScreen.kt (no new warnings introduced), re-ran Verify, and closed phase-0002

## Evidence
- (append-only: command → observed result)
- `./gradlew --no-daemon :app:testDebugUnitTest --tests '*ConnectGuardTest'` → BUILD SUCCESSFUL; tests=7 failures=0 errors=0 skipped=0
- `rg -n KeepScreenPrivate app/src/main/java/io/github/lazydroidhost/companion/ui/` → PrivateScreen.kt:15 (definition), ConnectScreen.kt:55, AppSettingsCard.kt:36
- Verify: `./gradlew --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug` → exit 0, BUILD SUCCESSFUL; 75 tests, 0 failures, 0 errors, 0 skipped; lint has 3 warnings, none in a file of this phase (OldTargetApi, InsecureBaseConfiguration, DataExtractionRules)
- the same run, compiler output → 2 deprecation warnings at ConnectScreen.kt:249 (VisualTransformation, PasswordVisualTransformation); none in PrivateScreen.kt
- `:app:compileDebugKotlin --rerun-tasks` on an export of 913598a (before the code of this phase) → the same 2 warnings at ConnectScreen.kt:180
- not tested: the dialogs and FLAG_SECURE on a device or emulator
