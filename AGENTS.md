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

## Scope

- Stay on the task and match the surrounding code. Report unrelated issues instead of fixing them.
- Don't touch `gradle/` unless asked.

## Verification

Run `./gradlew check` before committing and fix what fails; never skip or disable a check. If you can't run it,
stop and tell the user. After changes to build config, dependencies, manifests, or i18n resources, also inspect the compiled `AndroidManifest.xml`, merged `values*.xml`, and `aboutlibraries.json` artifacts.

A change to behaviour or UI isn't done when it compiles. Run it on a device or emulator through every path it
touches, edge cases included. Report what you ran, what you saw and what you couldn't check.

- The formatter is the CI gate: `./gradlew spotlessCheck` (auto-fix with `./gradlew spotlessApply`). Run it before committing.
- CI on a PR runs `./gradlew spotlessCheck assembleDebug`.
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

## AI disclosure

Attribute every commit by where its ideas came from, not who typed or reviewed it. A change has four elements:

- **Cause**: what is wrong, or the concrete behavior needed. Restating the request doesn't count.
- **Approach**: how the change solves it.
- **Design**: structure and where code lives.
- **Correctness**: bugs, edge cases or constraints caught before the change was final.

The user supplied an element only if they gave its content or the reason that decides it, e.g. "put it in the
cache, not the provider". Requests, approvals, rejections without a reason, and naming or style nits don't count.

| Tier | When | Author | Trailer |
| --- | --- | --- | --- |
| 1 | User supplied the cause or the approach | User | none |
| 2 | Agent supplied both; user supplied another element | Agent | `Co-authored-by: <user> <email>` |
| 3 | User supplied no element | Agent | none |

- Agent author: `git commit --author="<agent name> <agent noreply email>"`, with your own name and no-reply
  address. Never use the user's identity as author for tiers 2 and 3.
- Decide the tier yourself and apply it; don't announce it or ask the user to confirm it. If unsure, use the lower
  one. Re-check it when amending. Never amend pushed commits.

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

`assembleRelease` applies the Google Services + Crashlytics plugins only when `app/google-services.json` exists (and is gitignored). Without it, release builds succeed with Firebase stripped out. `app/src/main/assets/client_secrets.json` (Google Drive OAuth) is also gitignored. Debug builds (`assembleDebug`) work without these files. Signed releases are built in CI from tags using secrets.

## SQLDelight migrations (cherry-pick rule)

Tanukiyomi owns migrations `55.sqm` through `62.sqm` (`Database.Schema.version = 63`). When cherry-picking a schema migration from Mihon or TachiyomiSY, **do not overwrite `55.sqm`–`62.sqm`**; renumber the incoming migration to the next Tanukiyomi schema file (`63.sqm`, etc.).

## Dependency injection (Metro)

Metro generates a members injector **per class**: `AppGraph.inject(BaseClass)` only injects `BaseClass`'s own `@Inject` fields, not a subclass's. A subclass with its own `@Inject` fields needs its own `fun inject(subclass: Subclass)` in `AppGraph` (see `EhLoginActivity`), and must call `appGraph.inject(this)` **before** `super.onCreate` — the base `onCreate` may already use the injected fields. Missing this compiles fine and crashes at runtime with `UninitializedPropertyAccessException`.

## Modules & version catalogs

- Fork-only Gradle modules: `i18n-sy` (`SYMR`), `i18n-tnk` (`TNKMR` — put new Tanukiyomi strings here, never duplicate `i18n`/`i18n-sy` keys), `flagkit`, and `icons-sy/*` (`brands`, `custom-material-symbols`, `material-symbols`). Put new SY/Tanukiyomi strings/icons here, not in `i18n` / `icons/*`.
- Three version catalogs: `libs` (standard deps), `mihonx` (Mihon build config — SDK/Java/NDK versions), and `sylibs` (SY/Tanukiyomi deps: sqlcipher, xlog, Google Drive, zxing, flexible-adapter, compose-ratingbar, jxlCoder). Add new fork dependencies to `gradle/sy.versions.toml` and reference them as `sylibs.*`. When adding native/source-bundled deps, ensure `app/aboutlibraries/libraries/` has metadata if `aboutLibraries` doesn't pick them up automatically.
- `app` is the application module; `core`, `data`, `domain`, `presentation-*`, `source-api`, `source-local` are the standard Mihon layers.

## Formatting

- spotless + ktlint, configured in `.editorconfig`. Kotlin uses 4-space indent and allows trailing commas.
- Many ktlint rules are disabled for SY (filename, function/property naming, max-line-length, argument-list-wrapping, multiline-expression-wrapping, etc.), so SY code is not held to strict ktlint naming — but still run `spotlessApply` before committing.

## Translations

- Base English strings live in `i18n/src/commonMain/moko-resources/base/`. Translations are managed externally on Weblate (see the `weblate` remote); don't hand-edit translated locale files.

## Agent discipline

- Never add a redundant `Co-Authored-By:` trailer for the commit's own author; preserve upstream/port `Co-authored-by:` and file attribution headers accurately.
- Never claim a fix, build, or cleanup is verified unless you actually ran the matching Gradle check/tests after your final edit and inspected compiled artifacts (`AndroidManifest.xml`, merged `values*.xml`, `aboutlibraries.json`) when changing build config, dependencies, manifests, or resources.
- Surface real trade-offs (APK size deltas, format exceptions, partial fixes, skipped variants) explicitly instead of smoothing them over.
- Do not introduce silent no-ops, incomplete Material 3 theme tokens (always set all `surfaceContainer*` tokens and verify foreground contrast), copy-pasted comments, or unguarded destructive actions.
- Keep experimental reverted features (such as Discord Rich Presence) on their dedicated branch rather than `tanukiyomi/main`, and remove scratch/worktree directories before committing or pushing.
