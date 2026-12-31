# GOAL — Protect http:// phones on roaming Wi-Fi in LDH Companion

## Goal
- Goal ID: 20261231-companion-http-roaming
- Outcome: Stop LDH Companion from leaking saved admin keys over plain `http://` on foreign or shared Wi-Fi networks by disabling background polling of inactive `http://` phones, pausing active `http://` polling on cold start and network changes until confirmed, and showing persistent unencrypted indicators.
- Done when: `ANDROID_HOME="${ANDROID_HOME:-/opt/homebrew/share/android-commandlinetools}" ./gradlew testDebugUnitTest lintDebug assembleDebug` passes with new unit tests for `NetworkGate`, all `http://` polling call sites respect the network gate, persistent unencrypted badges/banners are shown, and `DOX.md` / `README.md` are updated.
- Goal status: completed
- Goal status meaning: drafting | approved | executing | blocked-on-human | in-review | awaiting-acceptance | completed | abandoned
- Last completed phase: phase-0003

## Execution
- Execution mode: delegated
- Planner tier: Antigravity (Gemini High)
- Executor tier: Claude Code (opus, effort: high) via herdr-subagent
- Full verification: ANDROID_HOME="${ANDROID_HOME:-/opt/homebrew/share/android-commandlinetools}" ./gradlew testDebugUnitTest lintDebug assembleDebug

## Git
- Repository: yes
- Strategy: isolated-branch
- Starting branch: main
- Work branch: goal/20261231-companion-http-roaming
- Baseline commit: a94bef66c3c6e6b8732731c25ad3fd341a444218
- Starting upstream at start: origin/main@a94bef66c3c6e6b8732731c25ad3fd341a444218
- Work upstream at start: none

## Phases
- [done] phase-0001 — Add NetworkGate and active-network watcher
- [done] phase-0002 — Gate http:// polling and add unencrypted badges and prompt
- [done] phase-0003 — Update companion docs and DOX

## Handoff
- Current position: completed
- Next role: planner
- Next action: none
- Last verified evidence: Full verification passed (./gradlew testDebugUnitTest --rerun lintDebug assembleDebug; 64 tests, 0 failures, lint 0 errors)
- Blockers: none

## Review
- Reviewed by: Antigravity (Gemini High)
- Verification result: pass — Gradle (testDebugUnitTest --rerun 64/64, lintDebug 0 errors, assembleDebug ok)
- Diff reviewed: a94bef66c3c6e6b8732731c25ad3fd341a444218..6f137fc (read in full; zero scope drift across 13 non-ledger files; design/ and AndroidManifest.xml untouched)
- Findings: none

## Log
- created ledger with 3 phases
- user approved goal, isolated branch goal/20261231-companion-http-roaming, and execution (Gates A–C)
- delegated phase-0001 to claude (opus, effort: high) via herdr-subagent
- phase-0001 done: NetworkGate, active-network watcher and 7 unit tests
- planner accepted phase-0001 and delegated phase-0002 to claude (opus, effort: high) via herdr-subagent
- phase-0002 done: http:// polling waits for a yes on each network; badges, notice and prompt added
- planner accepted phase-0002 and delegated phase-0003 to claude (opus, effort: high) via herdr-subagent
- phase-0003 done: README.md and DOX.md describe the http:// network gate; full build passes
- Gate D planner review passed with no findings; status set to awaiting-acceptance
- user accepted goal and chose squash; squashed 11 goal commits into one commit on goal/20261231-companion-http-roaming with completed ledger retained
