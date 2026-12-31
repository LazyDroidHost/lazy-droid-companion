# phase-0003 — Pin CI and Gradle supply chain and update docs and DOX

- Status: done
- Owner: executor
- Depends on: phase-0001, phase-0002
- Goal: Pin all GitHub Actions in `ci.yml` and `release.yml` to 40-char commit SHAs, add Gradle wrapper `distributionSha256Sum` and cross-platform `gradle/verification-metadata.xml`, and update `DOX.md`.
- Done when: All workflow `uses:` lines use 40-char SHAs, `gradle-wrapper.properties` has `distributionSha256Sum`, `gradle/verification-metadata.xml` verifies macOS and includes Linux platform artifacts, `DOX.md` reflects all phase 0001–0002 changes, `design/` is untouched, and the Verify command exits 0.
- Pattern to follow: `.github/workflows/ci.yml:17-45`, `.github/workflows/release.yml:20-35`, and `DOX.md`.

## Context
- Exact verified commit SHAs (resolved 2026-12-31):
  - `actions/checkout@3d3c42e5aac5ba805825da76410c181273ba90b1 # v7`
  - `actions/setup-java@d1374f8ac74474200d16ef8ecee22c7ae7a51880 # v6`
  - `gradle/actions/setup-gradle@e8fca55a592a1b6a1217db26eec54c8faaf5aceb # v6`
  - `actions/upload-artifact@cf430e030ddbb5b0abf93d22962f4752f3646cd9 # v7`
  - `gradle-9.9.4-bin.zip` SHA-256 → `b2e9488498a2495d12f499d55c9a16fc48b1961ef051d384e13276e333de9f9b`
- As with `lazy-droid-host`, after generating `gradle/verification-metadata.xml` on macOS, inspect it for any `osx`/`macos`/`darwin`/`aarch` platform-specific artifacts (e.g. `aapt2-*-osx.jar`), fetch the matching `-linux` official SHA-256 from Google Maven / Maven Central, and add those entries so `ubuntu-latest` CI passes on the first run.
- In `DOX.md`: update the TLS pinning note (previously said "only that certificate works, or one that Android trusts" — now strict pinning matching `README.md:83`), add `PrivateScreen.kt` (`FLAG_SECURE`), note HTTPS-only Cloudflare Access headers, edit-address confirmation, and full backup restore warnings. (`README.md:83` already matches strict pinning.)
- Never touch `design/` or `design-commit.txt`.

## Scope
- In: `.github/workflows/ci.yml`, `.github/workflows/release.yml`, `gradle/wrapper/gradle-wrapper.properties`, `gradle/verification-metadata.xml` (new), `DOX.md`
- Out: `design/**`, `design-commit.txt`, `app/src/**`, `README.md`

## Sub-tasks
1. [done] Pin all `uses:` entries in `.github/workflows/ci.yml` and `.github/workflows/release.yml` to the exact 40-char commit SHAs in Context (with `# vN` comments). — done when: `rg -n "uses:" .github/workflows/` shows only 40-char SHA pins.
2. [done] Add `distributionSha256Sum=b2e9488498a2495d12f499d55c9a16fc48b1961ef051d384e13276e333de9f9b` to `gradle/wrapper/gradle-wrapper.properties`, generate `gradle/verification-metadata.xml` via `./gradlew --write-verification-metadata sha256 --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :design:testDebugUnitTest :design:lintDebug :app:assembleRelease`, add matching `-linux` SHA-256 entries for any macOS-specific native artifacts, and verify the full Gradle build succeeds WITHOUT `--write-verification-metadata`. — done when: the Verify command exits 0 and every `osx`/`macos`/`darwin` artifact in `gradle/verification-metadata.xml` has its matching Linux artifact entry.
3. [done] Update `DOX.md` to document strict pinning (removing any claim that Android system CAs override a saved pin), HTTPS-only Cloudflare Access headers, edit-address confirmation, `PrivateScreen.kt` (`FLAG_SECURE`), and full backup restore warnings. — done when: `rg -n "PrivateScreen" DOX.md` matches and `git diff design/ design-commit.txt` is empty.

## Verify
```sh
ANDROID_HOME="${ANDROID_HOME:-/opt/homebrew/share/android-commandlinetools}" ./gradlew --no-daemon :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :design:testDebugUnitTest :design:lintDebug :app:assembleRelease
```

## Escalate when
- Any platform-specific Linux artifact SHA-256 needed for `gradle/verification-metadata.xml` cannot be retrieved cleanly from Google Maven / Maven Central → stop, set `Status: needs-human — reason: <exact artifact name and error>`.

## Log
- (append-only, one line per event)
- sub-task 1: pinned all 7 `uses:` entries in ci.yml and release.yml to the SHAs from Context
- sub-task 2: added distributionSha256Sum, generated gradle/verification-metadata.xml with an empty Gradle home, added the Linux aapt2 checksum by hand
- sub-task 3: updated DOX.md: contracts, verification and Feature Map
- phase Verify passed; phase done

## Evidence
- (append-only: command → observed result)
- `rg -n "uses:" .github/workflows/` → 7 lines, all 40-char SHAs with `# vN`; `git ls-remote` of the 4 action repos → each SHA is the commit behind that tag today (gradle/actions v6 is an annotated tag, the pin is its commit)
- `curl https://services.gradle.org/distributions/gradle-9.9.4-bin.zip.sha256` → b2e94884…de9f9b, same as distributionSha256Sum
- `./gradlew --write-verification-metadata sha256 --no-daemon <Verify tasks>` with an empty GRADLE_USER_HOME → BUILD SUCCESSFUL, exit 0
- `grep -nE 'linux|osx|macos|darwin|aarch|windows|x86|arm64' gradle/verification-metadata.xml` → before the edit only aapt2-9.5.3-16666295-osx.jar; its -linux.jar entry was then added
- official `.sha256` from Google Maven for aapt2-9.5.3-16666295-linux.jar → fa1014cb…a2d08f, equal to `shasum -a 256` of the downloaded jar
- Verify command without --write-verification-metadata, second empty GRADLE_USER_HOME → BUILD SUCCESSFUL, exit 0 (3 executed, 180 up-to-date)
- Verify command again after the DOX.md change → BUILD SUCCESSFUL, exit 0; the same tasks in two fresh source copies (nothing up-to-date) → both exit 0, 83 tests, 0 failures
- `rg -n PrivateScreen DOX.md` → lines 234, 275; `git diff ba3921d -- design design-commit.txt` → empty
- not tested: a run on Linux or in GitHub Actions
