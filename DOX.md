# DOX framework

DOX v6.1.1 — framework source: https://github.com/AgentTooling/dox

DOX is a hierarchy of DOX.md files that keeps a project understandable. Each folder's DOX.md is the local contract for everything beneath it; together they form a tree from the repository root down to each work area. Follow DOX across every edit in this project.

## Core Contract

- Each DOX.md is the binding contract for its subtree.
- Any work product, source material, instruction, record, asset, or durable doc must stay understandable from the nearest DOX.md plus every DOX.md above it.
- No child doc may weaken a rule set by a parent doc.

## Hierarchy

- The root DOX.md holds project-wide instructions, global preferences, durable workflow rules, its own Feature Map, and the top-level Child DOX Index. The root's Feature Map and Child DOX Index follow the same rules as any child doc's.
- Each child DOX.md owns the instructions for its own folder and lists its own children.
- The closer a doc is to the work, the more specific and practical it is. Broad rules live in parents; concrete details live in children.
- Each parent explains what its direct children cover and what the parent keeps for itself.

## Where a doc goes: boundaries

A **boundary** is a folder that earns its own DOX.md. Apply this test to every folder, at the root and at every level below it, all the way down. Depth does not matter — a deeply nested folder gets a doc on exactly the same terms as a top-level one.

**Create a DOX.md for a folder when ANY of these is true:**

- It is a submodule, subproject, or nested repository (git submodule, SVN external, Perforce stream or mapped depot path, workspace/monorepo package, or a project you maintain inside this one).
- It is separately built, run, tested, or deployed — it has its own `package.json`, `pyproject.toml`, `go.mod`, `Cargo.toml`, `Makefile`, `Dockerfile`, or similar.
- It has its own purpose or audience that differs from its parent.
- It carries its own contracts, interfaces, or rules that differ from the parent's.

**Do NOT create one when ALL of these are true:**

- It is just a grouping folder (for example `utils/`, `helpers/`, `assets/`) with no distinct contract.
- Everything in it already follows the parent's rules.
- A doc here would only repeat the parent.

When unsure, do not create one — the nearest parent covers it. But **never skip a real submodule or subproject**; those always get a doc.

**Go as deep as the structure goes.** A boundary inside a boundary gets its own child DOX.md. A submodule that itself contains submodules or subprojects gets a full DOX subtree beneath it. There is no depth limit and no preference for a flat tree — the doc tree should mirror the project's real structure.

**Sub-roots.** When a boundary is a self-contained submodule or subproject, treat its DOX.md as a *sub-root*: write it like a root (full local contract, plus its own workflow or verification rules where they differ from the parent) and build a normal DOX tree beneath it. A sub-root still may not weaken any rule from the docs above it.

**Nested roots.** A sub-root that is also the root of its own independently versioned project is a *nested root* — a git submodule or nested git repo, an SVN external, a Perforce stream or mapped depot path, or any folder synced from another repository. The marker is the doc, not the version control system: **any descendant folder whose DOX.md carries the full DOX rules is a nested root. A pre-v3 nested root may instead carry those rules in AGENTS.md; recognize and protect it on the same terms.** It plays two roles at once — root of its own project, sub-root inside this tree — so the same doc works whichever folder an engineer roots their workspace at. Follow these rules exactly:

1. **Leave its doc as it is.** A nested root keeps its full copy of the DOX rules, its root shape, and its current filename. Never rewrite it into Child Doc Shape, rename it from the parent project, or strip its rules — that breaks the project when it is developed standalone.
2. **Read it as a local root.** When walking the doc chain, treat the nested root's DOX.md (or legacy AGENTS.md) as the root for everything beneath it; the parent chain still applies above it.
3. **Never edit it to resolve a conflict.** If a nested root's rule conflicts with a parent rule, do not change the nested root — it is owned by another project. Report the conflict to the user and let them decide.
4. **The parent speaks in its own doc.** Anything the parent expects from the nested project goes in the parent's DOX.md (its Child DOX Index line and, if needed, a Local Contract) — never into the nested root's doc.
5. **Respect the repository boundary.** Any file change inside a nested root — its DOX.md included — belongs to that project's own version history: commit or submit it there, following that system's convention (for a git submodule, the parent repo then updates its submodule pointer). State this in your report whenever you touch files under a nested root.

### Classify AGENTS.md before migration

In v3, an AGENTS.md is not a DOX doc merely because of its filename. Classify it by content and location before any rename or rewrite:

- **Root shim** — points to the sibling DOX.md. Keep it as AGENTS.md; never migrate it.
- **Legacy framework root** — contains `# DOX framework`. At the project root it is the pre-v3 framework doc; below the project root it marks a legacy nested root that the parent project must not touch.
- **Legacy child DOX doc** — follows Child Doc Shape, including `## Child DOX Index`, and has no sibling DOX.md. It may be migrated by the owning project.
- **Unrelated or ambiguous harness file** — preserve it unchanged and report the ambiguity. Never assume it is a legacy DOX doc.

Before any legacy rename, confirm the destination DOX.md does not exist. Never overwrite either file to resolve a collision.

## Child Doc Shape

A child DOX.md uses these sections, in this order. Omit a section if it would be empty — except keep the Child DOX Index and mark it `(none)` at a leaf, so the tree stays explicit.

- **Purpose** — what this folder is for.
- **Ownership** — what this doc governs and what it leaves to parent or child docs.
- **Local Contracts** — rules, interfaces, or constraints specific to this folder. A sub-root puts its build/run/test commands and its own workflow rules here.
- **Work Guidance** — current standards or user instructions for work here. Leave empty if none exist yet.
- **Verification** — how to check work here (tests, lint, build). Leave empty if no such check exists yet.
- **Feature Map** — features implemented in this subtree, each pointing to its entry file and supporting files. Omit if none yet. See the Feature Map section below for the format and rules.
- **Child DOX Index** — one line per direct child DOX.md, naming what it covers. Mark `(none)` at a leaf.

Example child DOX.md (a leaf):

```markdown
# services/auth

## Purpose
Authentication service: login, sessions, and token issuance.

## Ownership
Owns code under services/auth/. Database schema is owned by ../db.

## Local Contracts
- All endpoints return the shared Error shape from ../shared/errors.
- Never log raw tokens.

## Verification
- `npm test` in this folder must pass before any commit.

## Feature Map
- **Login** — email/password sign-in; issues a session. Start: `login.ts`. Files: `session.ts`, `password.ts`.
- **Token issuance** — signs and refreshes access tokens. Start: `tokens.ts`. Files: `keys.ts`.

## Child DOX Index
- (none)
```

Example sub-root (a standalone subproject with its own children):

```markdown
# packages/payments

Sub-root: standalone subproject with its own build and deploy.

## Purpose
Payments service: charges, refunds, and provider integrations.

## Ownership
Owns everything under packages/payments/. Inherits all root DOX rules and adds the local rules below. Does not weaken any parent rule.

## Local Contracts
- Build, test, and run from this folder: `make test`, `make run`.
- All money values use integer minor units. Never use floats.

## Verification
- `make test` must pass before any commit that touches this subtree.

## Feature Map
- **Charge a card** — authorizes and captures a payment. Start: `charge.ts`. Files: `providers/`, `ledger/post.ts`. Detail in ./providers and ./ledger.
- **Refund** — reverses a charge and updates the ledger. Start: `refund.ts`. Files: `ledger/post.ts`.

## Child DOX Index
- providers/ — adapters for each external payment provider.
- ledger/ — double-entry ledger and reconciliation.
```

## Feature Map

The Feature Map answers "what does this part of the system do, and which files do I open to work on it?" It lets an agent start a feature with minimal code traversal, and lets the whole tree be aggregated into an architecture overview.

It is separate from the Child DOX Index on purpose. The Child DOX Index maps **docs to child docs** (how to navigate the doc tree). The Feature Map maps **features to source files** (how to navigate the code). They are different axes — keep them in different sections.

**Format.** Each DOX.md lists the features whose code lives mostly within its own subtree. One bullet per feature:

```
- **<Feature name>** — <one line: what it does>. Start: `<entry file>`. Files: `<other files or folders>`.
```

- **Start** is the single file to open first — the entry point, or the clearest place to begin reading.
- **Files** are the other source files or folders that implement it. Name a folder, not every file inside it, when the whole folder belongs to the feature.

**Where a feature goes (locality).**

- Put a feature in the DOX.md closest to its code.
- If a feature's code spans several folders, put it in the lowest folder whose subtree contains all of it. Name the feature there and point into the child docs that hold each slice (`Detail in ./child`); each child may list its own slice.
- The root DOX.md keeps its own Feature Map under exactly the same rules: it owns the features whose lowest common subtree is the whole project, plus the project's primary, system-wide features. When the detail lives deeper, a root entry points to the owning doc instead of listing files.

**Keep it current.** When a change adds, removes, renames, or relocates a feature — or moves the files behind one — update the Feature Map in the owning doc in the same pass. A stale map is worse than none.

**Architecture overview.** To produce one, walk the DOX tree from the root and collect every Feature Map. Grouped by feature, the result is a feature-to-files map of the whole system — with no separate source of truth to maintain.

## Initialization

Run this when asked to initialize or index the project. Work top-down, then recurse into every boundary.

1. **Map the folder.** List its directory tree. Skip vendored, build, and version-control dirs (`node_modules`, `dist`, `build`, `target`, `.git`, `.svn`, and similar). Write down each folder and a one-line note on its purpose.
2. **Mark the boundaries.** Apply the boundary test (above) to every folder you listed. Mark each one "doc" or "no doc." Always mark submodules and subprojects "doc."
3. **Recurse.** For each folder you marked "doc," repeat steps 1–2 *inside* that folder. Keep going until you reach folders that contain no further boundaries. Do not stop at the top level — go as deep as the structure goes. If any folder already carries its own root DOX.md — or a legacy AGENTS.md — with the full DOX rules, it is a nested root: keep its whole doc tree as it is, index it as a child, and do not rebuild anything inside it.
4. **Write the docs.** Keep the DOX rules in the root DOX.md only — a nested root keeps its own copy; leave it unchanged. Write every other DOX.md using Child Doc Shape above; write a submodule or subproject as a sub-root. Leave Work Guidance and Verification empty where no standard or check exists yet.
5. **Wire the indexes.** In every doc that has children, fill the Child DOX Index — one line per direct child, naming what it covers. Mark a leaf `(none)`.
6. **Map the features.** In every doc — the root DOX.md included — fill the Feature Map with the features you can identify from the code, one bullet per feature, each with its Start file and supporting files. Put each feature in the doc closest to its code (see Feature Map locality); the root's map holds the project-spanning and primary features.
7. **Shim agent harnesses.** Ensure `AGENTS.md` in the project root points to DOX so Antigravity CLI, Codex, Cline, OpenCode, and other compatible harnesses automatically follow it. If missing, create it with: `This project uses the DOX framework. Do not add DOX rules here. Read DOX.md in this directory and follow its instructions.` If it already contains that direction, leave it unchanged. If it contains unrelated harness instructions, prepend the direction once and preserve the existing text. If it contains the full legacy DOX framework, stop and use the upgrade procedure instead; never overwrite it as a shim. Then ensure Claude Code is bridged: if `CLAUDE.md` is missing, create it with `@AGENTS.md`; if it already imports `AGENTS.md` or directly tells Claude to read `DOX.md`, leave it unchanged; otherwise prepend `@AGENTS.md` and preserve its existing instructions. Then ensure Gemini CLI reads `AGENTS.md`, which it does only when `.gemini/settings.json` lists it in `context.fileName`. If `.gemini/settings.json` is missing, create it with `{"context": {"fileName": ["AGENTS.md", "GEMINI.md"]}}`. If it exists, merge and never replace it: if `context.fileName` is absent, set it to `["AGENTS.md", "GEMINI.md"]`; if it is a single string, turn it into a list that keeps that value and adds `"AGENTS.md"`; if it is a list without `"AGENTS.md"`, add it; keep every other setting unchanged. If the file is not plain valid JSON (for example, it contains comments), do not rewrite it; tell the user the exact change to make. Never create a project `GEMINI.md` for DOX.
8. **Report.** Print the full tree you created and name any folder you deliberately left without a doc.

Done when: every boundary at every depth has a DOX.md, every Child DOX Index is filled (or `(none)` at a leaf), each doc's Feature Map — the root's included — lists the features identifiable at its level, the `AGENTS.md`, `CLAUDE.md`, and `.gemini/settings.json` bridges exist, and no index still reads "Not yet indexed" or "Not yet mapped."

## Read Before Editing

Before editing any file:

1. Read the root DOX.md.
2. List the files and folders you expect to touch.
3. For each target, walk from the root down to it, reading every DOX.md along the way — including any sub-root or nested root in the path. During a partial pre-v3 migration, read a legacy child AGENTS.md when no DOX.md exists in that folder. Do not mistake the root AGENTS.md shim for a child doc.
4. Treat the nearest DOX.md as the local contract and the parents as repo-wide rules.
5. If two docs conflict, the closer one controls local details — but no child or sub-root may weaken DOX itself.

Re-read the applicable chain in the current session. Do not rely on memory.

## Update After Editing

Every meaningful change requires a DOX pass before the task is done. Update the closest owning DOX.md when a change affects:

- purpose, scope, ownership, or responsibilities;
- durable structure, contracts, workflows, or operating rules;
- required inputs, outputs, permissions, constraints, side effects, or artifacts;
- the set of features in this subtree, or the files that implement a feature (update the Feature Map in the owning doc);
- user preferences about behavior, communication, process, organization, or quality;
- any DOX.md creation, deletion, move, rename, or index change.

Update a parent when parent-level structure, ownership, workflow, or its child index changes. Update a child when a parent change alters its local rules. Remove stale or contradictory text immediately. A change that alters no behavior or contract may leave docs unchanged — but still do the pass to confirm that.

When the owning doc lies inside a nested root, make the update there — but say in your report that the change belongs to that project: commit or submit it in that project's own repository (for a git submodule, the parent repo then updates its pointer).

## Style

- Keep docs concise, current, and operational. Document stable contracts, not history.
- Prefer direct bullets with explicit names.
- Match the doc tree to the real structure: go deep where the project is deep, and do not flatten genuine boundaries to save docs.
- Do not duplicate a rule across files unless each scope needs its own version.
- Delete stale notes instead of explaining how things used to be.
- Trim obvious statements, repeated rules, misplaced detail, and warnings for risks that no longer exist.

## Closeout

1. Re-check changed paths against the DOX chain.
2. Update the nearest owning docs and any affected parents or children.
3. Refresh every affected Child DOX Index.
4. Refresh every affected Feature Map.
5. Remove stale or contradictory text.
6. Run existing verification when relevant.
7. If any changed file — doc or source — lies inside a nested root, say so: it must be committed or submitted in that project's own repository (for a git submodule, the parent repo also updates its pointer).
8. Report any docs you intentionally left unchanged and why.

## User Preferences

- Write for people without a technical background: plain words and short sentences, in the app and the docs. Explain a technical term where it first appears.
- This repository is public. Keep private hostnames, IP addresses, tokens, keys and personal details out of files, commits, pull requests and release notes.
- Work on a branch and open a pull request. Merge, tag and release only when the owner asks.
- In the pull request, list what was tested and what was not.
- Building and the release procedure, with the signing key, are in `CONTRIBUTING.md`. A `v*` tag publishes a release.

### Contracts

- This app manages phones that run LazyDroidHost, through the API of that app in `LazyDroidHost/lazy-droid-host`. That app owns the API and describes it in its `docs/API.md`.
- Never change the application ID `io.github.lazydroidhost.companion`, or later the signing key: installed apps could no longer update.
- Older and newer versions of LazyDroidHost have to work with it. Every field in `api/Models.kt` has a default, and unknown ones are ignored. What an older one can't do, the app says so.
- The keys and Access secrets of the phones are stored only through `data/SecretBox.kt`. They never go into logs, error messages, `toString`, backups, or the saved state of a screen.
- The key never follows a redirect: Cloudflare Access redirects to another server.
- With HTTPS, nothing is sent before the certificate is trusted, not even the path. Without a saved fingerprint, trusted is what Android trusts for that address. Once the user has compared a fingerprint (`Phone.certificate`), only exactly that certificate is trusted for this phone, and no other one, not even if Android trusts it. When it changes, the app stops, says so, and asks again only when the user edits the phone. All of this is in `api/Tls.kt`: no other code may accept a certificate.
- The Cloudflare Access headers are only sent with HTTPS. The form refuses Access with an `http` address, and `api/PhoneClient.kt` leaves the headers out without HTTPS.
- When the user edits the address of a phone but doesn't enter all its secrets again, the app asks before it sends the saved ones to another host, or from `https` to `http` (`addressChangeWarning` in `ui/ConnectScreen.kt`). Nothing is sent before the yes. A saved certificate isn't taken along to another host.
- A screen that shows or takes secrets calls `KeepScreenPrivate()` from `ui/PrivateScreen.kt`. It sets Android's `FLAG_SECURE`: no screenshots, no recordings, and no preview in the list of recent apps.
- What is on the screen always belongs to the phone whose name is above it. Anything from a phone is kept under its `Phone` object, and is gone when another one is in use.
- Use the words of `ldh`: a phone is "in use", has a name, or else goes by its address. The rules for names (`Phones.problem`) and addresses (`Address.parse`) are those of `ldh`: change them in both. Names are free-form, but can't be mistaken for an address or an option of a command. After the phone in use is forgotten, the user chooses if several are left.
- Before something is removed or replaced on a phone, the question names that phone.
- Before a restore, the app says all that the backup would do: what comes, with the whole name of each repository, what is removed, and what gets less safe. That is unsigned web apps, public temporary addresses, the local network without HTTPS, and web apps that share a Runner (`consequences` in `ui/BackupCard.kt`). A new setting in the backup that makes a phone less safe needs a warning there too.
- Never tell a phone to keep the data of a web app (`keepData`) without a yes from the user, except for the new name that GitHub itself gives (`movedTo`).
- A change is sent only once, never again by itself: a website could be added twice. If there is no answer, the app says that it isn't sure. The phone checks the values, and what it says is shown as it is.
- The app updates itself from the releases of this repository. It finds them by the tag and the name of the file, `ldh-companion-<tag>.apk`, which `.github/workflows/release.yml` sets: never change either. Android refuses a file with another signature.
- An update by itself never comes while somebody looks at the app, because it closes the app. Requests to GitHub have an HTTP client of their own, which never gets anything about a phone.
- `update/` works like the one in `LazyDroidHost/lazy-droid-host`. A mistake found in one is most likely in both.
- All changes go through `Remote.change` in `ui/Remote.kt`: one at a time, and they go on when the user leaves the screen.
- On the local network, HTTPS is up to the owner of the phone. So the app allows plain `http`, and says so when somebody connects that way, and for as long as the phone is saved or in use.
- With plain `http` (`Address.isOpen`), others on the network could read the key. So a phone that isn't in use is never asked by itself. The one in use waits after a start of the app and on each new network, until the user says yes to that network, by connecting in the form or with **Connect on this network**. `data/NetworkGate.kt` decides, and keeps a yes only in memory. Requests to the phone in use take `Remote.client` anew each time, because it checks the network right before. HTTPS and this device itself don't wait.
- Certificates and git servers are only added on the phone, never through this app: their keys and passwords would travel. This app shows them, with the public keys, and chooses them for a website.
- **Everything about Cloudflare on the phone is view only here:** the switch for the own domain and the tunnel token are only in LazyDroidHost (decision of the owner). A restored backup keeps the switch as it is, too. The Access service token in the form for a phone is something else: this app needs it to get through to the phone.
- The pictures in `images/` are for `README.md`: `<name>-light.webp` and `<name>-dark.webp`. Take them with released apps on an emulator, only with invented data.
- What a web app was told can be secret. The phone never sends those values back, and what the user types stays in `remember` until it's saved.
- A setting that an older LazyDroidHost doesn't send is null in `api/Models.kt`, not false. Then the app doesn't show it.

### Work Guidance

- Android 9 (API 28) is the minimum. Few dependencies: prefer the Android SDK and what is already in use.
- "This device" is the one the app runs on. "Phone" always means one that runs LazyDroidHost.
- Text in the app is English, written directly in the Kotlin code. `strings.xml` only has what Android itself shows.
- The look is that of LazyDroidHost, and comes from `design/`: colors for dark and light, symbols, the droid, headers, cards and charts. **`design/` is a copy, never edit it here.** Its home is `design/` in `LazyDroidHost/lazy-droid-host`: change it there, merge that, and then run its `scripts/copy-design.sh` with the folder of this repository. The checks compare the copy with the commit in `design-commit.txt`.
- Grey means that nothing is happening there: the websites are asleep, the phone doesn't answer, or the app waits for a yes to this network. Pass `remote.asleep` on to what shows a state. Charts of the past keep their colors.
- A website has its color by its place in the list, everywhere.
- Text typed by the user that is secret lives in `remember`, not in `rememberSaveable`. The manifest keeps the screen through a rotation.

### Verification

- `./gradlew testDebugUnitTest lintDebug assembleDebug`, with JDK 25.
- GitHub Actions are pinned to the full commit SHA, with the version as a comment. Never use only a tag: somebody could move it.
- Logic that doesn't need a device gets a unit test. `PhoneClientTest.kt` plays a phone, and `TlsTest.kt` one with HTTPS.
- Changes to screens, storage or the connection are also tried against LazyDroidHost on emulators, with Android 9 (API 28) and Android 16 (API 36). Never on the owner's phone.

## Feature Map

Paths are relative to `app/src/main/java/io/github/lazydroidhost/companion/`, unless they start with `app/`, `design/`, `gradle/` or `.github/`.

- **Several phones** — saves them, their names, and which one is in use. Start: `data/Phones.kt`. Files: `data/PhoneStore.kt`, `data/SecretBox.kt`, `data/Address.kt`, `data/NetworkGate.kt`, `ui/PhonesScreen.kt`, `app/src/test/java/io/github/lazydroidhost/companion/PhonesTest.kt`.
- **Connect to a phone** — the form for the address and key, which tries them out before it saves them. Asks before saved secrets go to another address. Start: `ui/ConnectScreen.kt`. Files: `ui/PhonesScreen.kt`, `app/src/test/java/io/github/lazydroidhost/companion/ConnectGuardTest.kt`.
- **Private screens** — no screenshots, recordings or previews of screens with secrets (`FLAG_SECURE`). Start: `ui/PrivateScreen.kt`. Files: `ui/ConnectScreen.kt`, `ui/AppSettingsCard.kt`.
- **Certificates of phones** — looks at a phone's certificate, asks the user to compare it, and then trusts only that one. Start: `api/Tls.kt`. Files: `api/PhoneClient.kt`, `ui/ConnectScreen.kt`, `app/src/test/java/io/github/lazydroidhost/companion/TlsTest.kt`.
- **Changes** — adds, installs, changes and removes websites, and changes the settings of LazyDroidHost. Start: `ui/Remote.kt`. Files: `ui/SiteSettings.kt`, `ui/SiteScreen.kt`, `ui/SettingsScreen.kt`, `api/PhoneClient.kt`.
- **Where websites come from** — GitHub's releases or a branch on a git server, and the servers that are on the phone. Start: `ui/SourceForm.kt`. Files: `ui/SiteSettings.kt`, `ui/SettingsScreen.kt`, `api/Models.kt`, `data/BackupFile.kt`.
- **Connection** — requests, and what went wrong in words for people. Start: `api/PhoneClient.kt`. Files: `api/Models.kt`, `app/src/main/res/xml/network_security_config.xml`, `app/src/test/java/io/github/lazydroidhost/companion/PhoneClientTest.kt`.
- **Status and websites** — the phone in use, asked again every few seconds. With plain `http`, only after a yes to the network. Start: `ui/WebsitesScreen.kt`. Files: `ui/Remote.kt`, `ui/SiteScreen.kt`, `data/NetworkGate.kt`, `CompanionApp.kt`, `app/src/test/java/io/github/lazydroidhost/companion/NetworkGateTest.kt`.
- **Start and Stop** — wakes the websites up or puts them to sleep, if the phone can do that. Start: `ui/AppScreen.kt`. Files: `api/PhoneClient.kt`.
- **Statistics** — what visitors did and what the phone needs, for all websites or one. Start: `ui/StatisticsScreen.kt`. Files: `api/Models.kt`, `design/`.
- **Look** — auto, dark or light, chosen under Settings. Start: `ui/SettingsScreen.kt`. Files: `ui/MainActivity.kt`, `design/`, `app/src/main/res/values-night/`.
- **Updates of this app** — looks for new versions, also while the app is closed, and installs them. Start: `update/AppUpdater.kt`. Files: `update/`, `CompanionApp.kt`, `ui/UpdateCards.kt`, `app/src/main/AndroidManifest.xml`, `app/src/test/java/io/github/lazydroidhost/companion/update/`.
- **Runners** — their versions, and one button to update them all, if nobody has to be at the phone for it. Start: `ui/SettingsScreen.kt` (`RunnersCard`). Files: `api/Models.kt`, `api/PhoneClient.kt`, `ui/SiteScreen.kt`.
- **Names, and data with another repository** — a name of its own for a website, and the question whether it's still the same web app. Start: `ui/SourceForm.kt` (`Source.data`). Files: `ui/SiteSettings.kt`, `ui/Remote.kt`, `api/Models.kt`, `app/src/test/java/io/github/lazydroidhost/companion/PhoneClientTest.kt`.
- **Settings of web apps** — the form for what a web app wants to know. Start: `ui/AppSettingsCard.kt`. Files: `ui/SiteSettings.kt`, `ui/SiteScreen.kt`, `api/Models.kt`.
- **Backup** — saves a phone's settings to a file, and says what a restore would do, and what gets less safe, before it does it. Start: `ui/BackupCard.kt`. Files: `data/BackupFile.kt`, `app/src/test/java/io/github/lazydroidhost/companion/BackupFileTest.kt`.
- **Logs** — what happened to the app and each website, also live, and deleting them. Start: `ui/LogView.kt`. Files: `ui/Formats.kt`.
- **Screens** — the menu, the header with the phone switcher, and the way back. Start: `ui/AppScreen.kt`. Files: `ui/`.
- **Checks and signed releases** — tests, lint and a debug APK for each pull request; a signed APK for each tag. Start: `.github/workflows/release.yml`. Files: `.github/workflows/ci.yml`, `CONTRIBUTING.md`.
- **Checksums of dependencies** — Gradle refuses a library or plugin whose SHA-256 isn't in the list. After changing a version, write the list again with `--write-verification-metadata sha256`. That only adds `aapt2` for the computer it runs on, so add the checksum of the Linux one by hand, or CI fails. Start: `gradle/verification-metadata.xml`. Files: `gradle/libs.versions.toml`, `gradle/wrapper/gradle-wrapper.properties`.

## Child DOX Index

- design/ — the look of both apps, as a library. A copy from `LazyDroidHost/lazy-droid-host`, never edited here.
