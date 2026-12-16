# Tanukiyomi

Tanukiyomi is a fork of [TachiyomiSY](https://github.com/jobobby04/TachiyomiSY), which is itself a fork of [Mihon](https://github.com/mihonapp/mihon) — an Android manga reader (Kotlin, Jetpack Compose, Gradle Kotlin DSL). New upstream commits are brought in by **cherry-picking** from `mihon` / `tachiyomiSY`, not by merging. Wrap Tanukiyomi-specific changes outside imports with `TNK -->` / `TNK <--` markers (or `Tanukiyomi-specific file` for new files), and preserve existing `SY -->` / `SY <--` markers.

IMPORTANT: When applicable, prefer using android-studio-index MCP tools for code navigation and refactoring.

## Code

- Android app in Kotlin and Jetpack Compose, split into Gradle modules (`app`, `domain`, `data`,
  `presentation-core`, `source-api`, ...).
- Comment only a non-obvious why: a constraint, a workaround or a decision the code can't show, as short as it can
  be. Short KDoc is fine on any declaration whose purpose its name doesn't make clear. No comments that restate the
  code, no section banners, no TODOs without an issue.
- No speculative abstractions, settings or "just in case" error handling.
- Write for the reader, not the line limit. Break complex expressions over lines and name their intermediate
  values rather than packing logic onto one line.
- Prefer plain values and direct calls. Add indirection only when something actually needs it.
- Don't shadow names. When two values would clash, give each a name that says what it is, not an arbitrary
  variant of the other.
- Add behaviour through the shared interface so every implementation gets it, rather than casting to one concrete
  type to special-case it.
- Every file holding substantial code copied from elsewhere names its source, copyright holders and licence in
  its header, wherever the code lands: `// From <repo url>` for a verbatim copy or `// Adapted from <repo url>` for
  code that was modified, split or taken partially, followed by `// Copyright <holders>, <licence>`. A source file
  that already has such a header keeps it. Licence texts reach users through the app's licences screen, not the
  repo. Code taken from a pull request to this repo needs no header; the commit credits it instead.
- **Main-thread & memory hygiene**: Never run disk, SAF, Keystore, or crash-dump I/O on the main thread. Never decode
  full-resolution bitmaps for thumbnails or background color sampling without subsampling/dimension caps. Never
  allocate shaders, gradients, or `RectF`s inside `Drawable.draw()` / `onDraw()`. Hoist list-item preference reads via
  `CompositionLocal` instead of creating per-item Flow collectors.
- **Android & Compose contracts**: Never use `Modifier.pointerInput(Unit) {}` to block touches (it is a no-op). Always
  use `setForegroundSafely()` in WorkManager workers (and update progress via `NotificationManager.notify()`, not
  repeated `setForeground()` inside a loop). When renaming or aliasing an Activity (e.g., `MainActivityHost` +
  `<activity-alias>`), grep and update every explicit component/intent/shortcut reference (`Constants.MAIN_ACTIVITY`,
  widgets, shortcuts).
- **Security boundaries**: Every new `WebView` must use a custom `WebViewClient` with `http`/`https`-only scheme
  filtering and `onRenderProcessGone`. Cap downloaded image/archive/decompression sizes before buffering in memory.
  Never scrape raw ASCII strings from binary crash tombstones. Stage update APKs only in private `cacheDir` (not
  `externalCacheDir`). Guard Quick Settings tiles with `isLocked`/app lock checks.

## Scope

- Stay on the task and match the surrounding code. Report unrelated issues instead of fixing them.
- Don't touch `gradle/` unless asked.

## Verification

Run `./gradlew check` before committing and fix what fails; never skip or disable a check. If you can't run it,
stop and tell the user. After any change to build config, dependencies, ProGuard rules, manifests, or i18n
resources, also run `assembleRelease` (and `assembleFoss` when relevant) — not just debug/benchmark — and inspect:
- `app/build/outputs/mapping/release/usage.txt` (verify reflection/annotation targets such as `@Handler` callbacks are not stripped by R8),
- `app/build/intermediates/merged_manifest/.../AndroidManifest.xml` (verify no unexpected `exported="true"` debug/tooling activities leaked in and externally launched components like widget configs are not `exported="false"`),
- compiled `values*.xml` and `aboutlibraries.json` (verify zero empty license entries and 100% GPL-3.0 binary compatibility across all variants and CI secrets).

A change to behaviour or UI isn't done when it compiles. Run it on a device or emulator through every path it
touches, edge cases included, and check layouts at both compact phone width (`360.dp`) and tablet width (`600.dp` /
landscape). Report what you ran, what you saw and what you couldn't check.

- The formatter is the CI gate: `./gradlew spotlessCheck` (auto-fix with `./gradlew spotlessApply`). Run it before committing.
- CI runs `./gradlew spotlessCheck assembleDebug testDebugUnitTest` on every push to `main` and every pull request.
- Unit tests: `./gradlew testDebugUnitTest` (all), or a single test:
  `./gradlew :app:testDebugUnitTest --tests "eu.kanade.tachiyomi.data.sync.SyncDeltaTest"`
- `Test.ps1` at the repo root is a git-tag cleanup script, **not** a test runner.
- Java toolchain is 17; CI builds on JDK 25.

## Commits

- One concern per commit; each compiles on its own.
- Imperative title in the style of the history, e.g. `Restore the window size on launch`, at most 72 characters.
  Body only for context the title can't carry.
- When a change builds on someone else's work, name it in the body and add `Co-authored-by` for the authors whose
  code or ideas it takes. Add closing keywords for the issues and pull requests it settles.

## Communication

Never speak for the user to anyone else. Don't write, post or send comments, review replies, chat messages or
any other message to maintainers, reviewers or other contributors, even when asked to. The user writes these
themselves, in their own words and whatever language they're comfortable with: maintainers would rather read a
message in another language than one an agent wrote. Give the user what they need to write it, such as facts,
links and test results, and leave the wording to them.

## Pull requests

Don't open pull requests. Give the user a link that opens one prefilled for them to submit:
`https://github.com/<repo>/compare/<base>...<fork owner>:<branch>?quick_pull=1&title=<title>&body=<body>`, with
the title and body URL-encoded. In the body, fill in only the closing keywords and, at the end, two collapsed
summaries: how the change was tested, and the prompt, covering what the user asked for and the decisions they made
along the way. Leave a placeholder for the description; the user writes it in their own words.

```markdown
<details>
<summary>Testing summary</summary>

...
</details>

<details>
<summary>Prompt summary</summary>

...
</details>
```

## Commit authorship

Every commit carries the maintainer's own git identity (`manucordob4`) as author, whoever wrote it. Don't set an
agent as author and don't add an AI `Co-authored-by` trailer. Credit other people whose code a commit ports, as
**Commits** says. Never amend pushed commits.

## Pushing and releases

- Push only to the `github` remote (`manucordob4/tanukiyomi`), and only when the maintainer asks, each time. Never
  push to `origin` (Komikku) or the upstream remotes.
- Tag a release only when the maintainer asks for it. [PUBLISHING.md](PUBLISHING.md) has the steps: version bump,
  What's new entry, then the `v<versionName>` tag that starts the release workflow.

## Cherry-picking

When cherry-picking a Mihon commit:
- Use SY code markers to find and preserve SY code in conflict regions. When adding SY code, always add the markers.
- Follow the intent of the commit, if Mihon removes something, SY should migrate any relevant code to the next alternative.

## SY code markers (required)

Any SY-specific code — i.e. anything not present in upstream Mihon — must be wrapped in markers so it can be located during cherry-picks. This applies to code **outside of imports** (new features, fields, branches, dependencies, whole files).

**Be as narrow as possible.** Mark only the SY-specific token, parameter, or statement — not the surrounding Mihon code. If only one argument in a call is SY-specific, mark that argument, not the whole call.

- Block (entire lines are SY-specific):
  ```kotlin
  // SY -->
  val historyUpdates = mutableListOf<HistoryUpdate>()
  // SY <--
  ```
- Inline (part of a line is SY-specific):
  ```kotlin
  private val /* SY --> */ newName /* SY <-- */: Test
  restoreRepository.restoreManga(entries, /* SY --> */ isSync /* SY <-- */) { ... }
  ```

**Indentation.** Block markers must be indented to match the code they surround — not left-aligned to column zero.

```kotlin
class Example {
    // SY -->
    val historyUpdates = mutableListOf<HistoryUpdate>()
    // SY <--
}
```

**Language-aware comments.** Markers must use the comment syntax of the language they appear in: `//` for Kotlin, `/* */` for inline Kotlin, `--` for SQL, `#` for shell/Python, `<!-- -->` for XML/HTML, etc.

### SY-specific files

Whole files that have no upstream Mihon counterpart do not use inline markers. Instead, place a comment directly below the imports (after the last `import`, or after `package` if there are no imports), separated by a blank line:

```kotlin
import foo.bar

/**
 * SY-specific file
 */
class Baz { ... }
```

No `// SY -->` / `// SY <--` markers are needed inside such files.

**Existing KDoc.** If the first declaration already has a KDoc, merge the marker into it as the first content line instead of adding a separate KDoc block (two adjacent KDoc blocks trigger a ktlint `dangling toplevel KDoc` error):

```kotlin
/**
 * SY-specific file
 * Existing description of the class.
 */
class Baz { ... }
```

**Exceptions.** `app/src/main/java/exh/Version.kt` is a build-system file and does not receive the marker.

## Release builds (local gotcha)

Tanukiyomi releases are 100% GPL-3.0 and must not link proprietary Firebase Analytics/Crashlytics or Google Play Services SDKs (locally or via CI secrets). `app/src/main/assets/client_secrets.json` (Google Drive OAuth) is gitignored. Debug builds (`assembleDebug`) work without it. Signed releases are built in CI from tags using secrets.

## SQLDelight migrations (cherry-pick rule)

Tanukiyomi owns migrations `55.sqm` through `64.sqm` (`Database.Schema.version = 65`). When cherry-picking a schema migration from Mihon or TachiyomiSY, **do not overwrite `55.sqm`–`64.sqm`**; renumber the incoming migration to the next Tanukiyomi schema file (`65.sqm`, etc.).

## Dependency injection (Metro)

Metro generates a members injector **per class**: `AppGraph.inject(BaseClass)` only injects `BaseClass`'s own `@Inject` fields, not a subclass's. A subclass with its own `@Inject` fields needs its own `fun inject(subclass: Subclass)` in `AppGraph` (see `EhLoginActivity`), and must call `appGraph.inject(this)` **before** `super.onCreate` — the base `onCreate` may already use the injected fields. Missing this compiles fine and crashes at runtime with `UninitializedPropertyAccessException`.

## Modules & version catalogs

- Fork-only Gradle modules: `i18n-sy` (`SYMR`), `i18n-tnk` (`TNKMR` — put new Tanukiyomi strings here, never duplicate `i18n`/`i18n-sy` keys), `flagkit`, and `icons-sy/*` (`brands`, `custom-material-symbols`, `material-symbols`). Put new SY/Tanukiyomi strings/icons here, not in `i18n` / `icons/*`.
- Three version catalogs: `libs` (standard deps), `mihonx` (Mihon build config — SDK/Java/NDK versions), and `sylibs` (SY/Tanukiyomi deps: sqlcipher, xlog, Google Drive, zxing, flexible-adapter, compose-ratingbar, jxlCoder, smbj). Add new fork dependencies to `gradle/sy.versions.toml` and reference them as `sylibs.*`. Exclude transitive debug/tooling/compiler artifacts (such as `androidx.compose.ui:ui-tooling` and `androidx.compose.compiler:compiler`) when adding third-party Compose libraries, track notable APK size contributors (e.g., `smbj` ~1.3 MB, `google_sans_flex.ttf` ~3.7 MB uncompressed / ~1.8 MB compressed), and ensure `app/aboutlibraries/libraries/` has metadata if `aboutLibraries` doesn't pick up native/source-bundled deps automatically.
- `app` is the application module; `core`, `data`, `domain`, `presentation-*`, `source-api`, `source-local` are the standard Mihon layers.

## Formatting

- spotless + ktlint, configured in `.editorconfig`. Kotlin uses 4-space indent and allows trailing commas.
- Many ktlint rules are disabled for SY (filename, function/property naming, max-line-length, argument-list-wrapping, multiline-expression-wrapping, etc.), so SY code is not held to strict ktlint naming — but still run `spotlessApply` before committing.

## Translations

- Base English strings live in `i18n/src/commonMain/moko-resources/base/`. Direct Spanish (`es`) edits in `i18n` and `i18n-sy` are allowed in Tanukiyomi (always verify format-specifier parity against `base`); don't hand-edit other non-EN/ES locale files, which are managed upstream on Weblate (see the `weblate` remote). Tanukiyomi-only strings live in `i18n-tnk`.

## Agent discipline

- Never add a redundant `Co-Authored-By:` trailer for the commit's own author; preserve upstream/port `Co-authored-by:` and file attribution headers accurately.
- Never claim a fix, build, or cleanup is verified unless you actually ran the matching Gradle check/tests after your final edit and inspected compiled artifacts (`AndroidManifest.xml`, merged `values*.xml`, `aboutlibraries.json`) when changing build config, dependencies, manifests, or resources.
- Surface real trade-offs (APK size deltas, format exceptions, partial fixes, skipped variants) explicitly instead of smoothing them over.
- Do not introduce silent no-ops, incomplete Material 3 theme tokens (always set all `surfaceContainer*` tokens and verify foreground contrast), copy-pasted comments, or unguarded destructive actions.
- Keep experimental reverted features (such as Discord Rich Presence) on their dedicated branch rather than `tanukiyomi/main`, and remove scratch/worktree directories before committing or pushing.
- Delete superseded composables, helpers, and dead code in the same commit that replaces them.
- Never create upstream merge commits on `tanukiyomi/main` (cherry-pick only), and switch `HEAD` back to `tanukiyomi/main` when finishing temporary branches.
