# phase-0001 — Enforce strict certificate pinning, HTTPS-only Access headers, and full backup restore warnings

- Status: done
- Owner: executor
- Depends on: none
- Goal: Make `Tls.Pinned` accept only the pinned fingerprint, stop `PhoneClient` from sending Cloudflare Access headers over plain `http://`, and show full repository paths plus security-flag warnings in the backup restore confirmation dialog.
- Done when: `ANDROID_HOME="${ANDROID_HOME:-/opt/homebrew/share/android-commandlinetools}" ./gradlew --no-daemon :app:testDebugUnitTest :app:lintDebug` exits 0 with unit tests verifying all three behaviors.
- Pattern to follow: `app/src/main/java/io/github/lazydroidhost/companion/api/Tls.kt:28-66`, `app/src/main/java/io/github/lazydroidhost/companion/api/PhoneClient.kt:152-167`, `app/src/main/java/io/github/lazydroidhost/companion/data/BackupFile.kt:14-42`, and `app/src/main/java/io/github/lazydroidhost/companion/ui/BackupCard.kt:95-107`.

## Context
- Covers three Low findings from `security-assessment-report/13-ldh-companion.md`:
  1. Strict pinning (`api/Tls.kt`): when `phone.certificate != null`, `Tls.trusting()` must accept ONLY the pinned SHA-256 fingerprint — remove the Android system-CA fallback in `Tls.Pinned.checkServerTrusted` (throw `CertificateException("Certificate does not match pinned fingerprint")` on mismatch) and in the `HostnameVerifier` (`leafOf(session)?.let(::fingerprint) == pinned` only). Unpinned phones (`phone.certificate == null`) still use `plain` and trust system CAs normally.
  2. HTTPS-only Cloudflare Access headers (`api/PhoneClient.kt`): in `ask()`, attach `CF-Access-Client-Id` and `CF-Access-Client-Secret` ONLY when `url.isHttps && phone.accessId != null && phone.accessSecret != null`. Note that `PhoneClientTest.kt:52-59` currently tests `CF-Access-Client-*` against plain HTTP `MockWebServer`; update `PhoneClientTest.kt` to assert those headers are NOT sent over `http://` and add an HTTPS assertion in `TlsTest.kt` proving they ARE sent over `https://`.
  3. Backup restore confirmation (`data/BackupFile.kt`, `ui/BackupCard.kt`): in LazyDroidHost backup JSON (`SiteSettings`), the field names are `allowUnsigned: Boolean`, `temporary: Boolean` (NOT `temporaryAddress`), `localNetwork: Boolean`, `https: Boolean`, and `runner: Int`.
     - Format `BackupFile.Site.title` as `"${repo ?: "New website"} (port $port)"` so full `owner/name` or `git.host/owner/name` is shown.
     - Format removed sites in `consequences()` using `"${it.repo ?: it.name} (port ${it.port})"` instead of `it.name`.
     - Add plain-language warnings in `consequences()` when any site in the backup has:
       - `allowUnsigned`: `"Allows unsigned web apps for <titles>: whoever can publish there can run a program on $phone."`
       - `temporary`: `"Opens a public temporary address for <titles>."`
       - `localNetwork && !https`: `"Opens to the local network without HTTPS for <titles>."`
       - Shared Runners (`backup.sites.filter { it.runner > 0 }.groupBy { it.runner }.filterValues { it.size > 1 }`): `"Shares a Runner between <grouped titles>: those web apps can read each other's data and secrets."`
     - Make `consequences` `internal` so `BackupFileTest.kt` can test it directly.
- Never edit `design/`.

## Scope
- In: `app/src/main/java/io/github/lazydroidhost/companion/api/Tls.kt`, `app/src/test/java/io/github/lazydroidhost/companion/TlsTest.kt`, `app/src/main/java/io/github/lazydroidhost/companion/api/PhoneClient.kt`, `app/src/test/java/io/github/lazydroidhost/companion/PhoneClientTest.kt`, `app/src/main/java/io/github/lazydroidhost/companion/data/BackupFile.kt`, `app/src/main/java/io/github/lazydroidhost/companion/ui/BackupCard.kt`, `app/src/test/java/io/github/lazydroidhost/companion/BackupFileTest.kt`
- Out: `design/**`, `app/src/main/java/io/github/lazydroidhost/companion/ui/ConnectScreen.kt`, `DOX.md`, `README.md`

## Sub-tasks
1. [done] Update `api/Tls.kt` so `Tls.trusting()` and `Tls.Pinned` accept ONLY the pinned certificate fingerprint (no system-CA fallback when `pinned` is set), and update `TlsTest.kt` (`nobodyHasToCompareWhatAndroidTrusts` + a dedicated strict-pinning test) to verify that a pinned phone refuses even a CA-trusted certificate with another fingerprint while unpinned phones still accept CA-trusted certificates. Also verify in `TlsTest.kt` that `CF-Access-Client-Id` and `CF-Access-Client-Secret` ARE sent over `https://`. — done when: `TlsTest` passes.
2. [done] Update `api/PhoneClient.kt` `ask()` so `CF-Access-Client-Id` and `CF-Access-Client-Secret` are attached only when `url.isHttps`, and update `PhoneClientTest.kt` to assert those headers are omitted over `http://` (keeping the newline-rejection test working via `key` or HTTPS URL so secret-header sanitization remains tested). — done when: `PhoneClientTest` passes.
3. [done] Update `data/BackupFile.kt` (`Site` fields `allowUnsigned`, `temporary`, `localNetwork`, `https`, `runner`, and full `"${repo ?: "New website"} (port $port)"` in `title`) and `ui/BackupCard.kt` (`internal fun consequences(...)` showing full repo for removed sites plus warnings for `allowUnsigned`, `temporary`, `localNetwork && !https`, and shared `runner > 0`). Update and expand `BackupFileTest.kt` to test full repo display (including git server host), removed-site full repo display, and every security-flag warning (and confirm clean backups omit the warnings). — done when: `BackupFileTest` passes.

## Verify
```sh
ANDROID_HOME="${ANDROID_HOME:-/opt/homebrew/share/android-commandlinetools}" ./gradlew --no-daemon :app:testDebugUnitTest :app:lintDebug
```

## Escalate when
- Any existing test in `PhoneClientTest.kt`, `TlsTest.kt`, or `BackupFileTest.kt` depends on an invariant that conflicts with strict pinning or HTTPS-only Access headers → stop, set `Status: needs-human — reason: <exact test name and conflict>`.

## Log
- (append-only, one line per event)
- sub-task 1: Tls.Pinned and its hostname verifier accept only the pinned fingerprint; TlsTest has aComparedCertificateIsTheOnlyOne and checks CF-Access headers over https
- sub-task 2: ask() attaches the CF-Access headers only with url.isHttps; PhoneClientTest asserts they are absent over http, and tests newline rejection with the key over http and the secret over https
- sub-task 3: BackupFile.Site reads the security flags and shows the whole repository; consequences() is internal, names whole repositories for removed sites and warns about unsigned apps, temporary addresses, local network without HTTPS and shared Runners (one line per Runner)
- phase verified and closed

## Evidence
- (append-only: command → observed result)
- `./gradlew --no-daemon :app:testDebugUnitTest --tests '*TlsTest'` → BUILD SUCCESSFUL; TlsTest tests=8 failures=0 errors=0 skipped=0
- `./gradlew --no-daemon :app:testDebugUnitTest --tests '*PhoneClientTest' --tests '*TlsTest'` → BUILD SUCCESSFUL; PhoneClientTest tests=17 failures=0 errors=0; TlsTest tests=8 failures=0 errors=0
- `./gradlew --no-daemon :app:testDebugUnitTest --tests '*BackupFileTest'` → BUILD SUCCESSFUL; BackupFileTest tests=8 failures=0 errors=0
- Verify: `./gradlew --no-daemon :app:testDebugUnitTest :app:lintDebug` → exit 0, BUILD SUCCESSFUL; 68 tests, 0 failures, 0 errors, 0 skipped; lint reports 3 warnings, none in a file of this phase (OldTargetApi, InsecureBaseConfiguration, DataExtractionRules)
