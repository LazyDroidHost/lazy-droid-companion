# phase-0003 — Update companion docs and DOX

- Status: done
- Owner: executor
- Depends on: phase-0001, phase-0002
- Goal: Update `README.md` and `DOX.md` in `ldh-companion` to document plain-`http://` roaming protection (`NetworkGate`, inactive phone polling off, persistent unencrypted badges) and verify the full build.
- Done when: `ANDROID_HOME="${ANDROID_HOME:-/opt/homebrew/share/android-commandlinetools}" ./gradlew testDebugUnitTest lintDebug assembleDebug` passes and `README.md` + `DOX.md` match the implementation.
- Pattern to follow: `DOX.md:226-286`, `README.md`

## Context
Read `DOX.md` and `README.md` before editing. Follow `DOX.md` User Preferences: plain words and short sentences, public repo (no private IPs/hostnames/secrets), never edit `design/`.
Decisions made by planner:
- In `README.md`: near the existing explanation of `http://` / HTTPS on the local network, add 1–2 plain sentences stating that saved `http://` phones aren't polled in the background on the Phones tab, and that on startup or a new Wi-Fi network the app waits for you to tap **Connect on this network** before sending your key without encryption.
- In `DOX.md`:
  - Update the `http` Local Contract bullet (`DOX.md:239`) to record that plain `http://` phones (`Address.isOpen`) are never polled automatically while inactive, and pause on cold start and network changes via `data/NetworkGate.kt` until the user approves the current network.
  - Update the Feature Map (`Several phones` / `Status and websites`) to include `data/NetworkGate.kt`.

## Scope
- In: `README.md`, `DOX.md`
- Out: `app/`, `design/`, `.github/`

## Sub-tasks
1. [done] Update `README.md` with plain-language documentation of `http://` roaming pause and inactive-phone behavior — done when: `README.md` reads cleanly with no broken links or headings.
2. [done] Update `DOX.md` Local Contracts and Feature Map for `data/NetworkGate.kt` and `http://` polling rules, and run full Gradle verification — done when: `./gradlew testDebugUnitTest lintDebug assembleDebug` succeeds.

## Verify
```sh
ANDROID_HOME="${ANDROID_HOME:-/opt/homebrew/share/android-commandlinetools}" ./gradlew testDebugUnitTest lintDebug assembleDebug
```

## Escalate when
- `README.md` or `DOX.md` has a conflicting contract about `http://` polling → stop, set `Status: needs-human — reason: <exact conflict>`

## Log
- (append-only, one line per event)
- sub-task 1: added one bullet (two sentences) under "Your keys" in README.md, after the http:// bullet
- sub-task 2: DOX.md: updated the http contract and added one for NetworkGate, added NetworkGate.kt to "Several phones" and "Status and websites", and added the paused state to the "Grey means" line, which had become incomplete

## Evidence
- (append-only: command → observed result)
- checked every relative link and image path in README.md with a shell loop → all 9 exist; headings unchanged
- ls of the paths added to the DOX.md Feature Map → all exist
- ./gradlew testDebugUnitTest lintDebug assembleDebug (with ANDROID_HOME as in Verify) → BUILD SUCCESSFUL, 103 tasks: 5 executed, 98 up-to-date; test result files: 64 tests, 0 failures, 0 errors
