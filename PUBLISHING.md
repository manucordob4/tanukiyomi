# Publishing Tanukiyomi

How to publish Tanukiyomi from its own GitHub repository, sign release APKs in CI and ship updates that the app's
update checker picks up.

## 1. Repository slug

The app reads its repository from a single field in `app/build.gradle.kts`:

```kotlin
buildConfigField("String", "GITHUB_REPO", """"manucordob4/tanukiyomi"""")
```

The update checker, the About screen's GitHub link and the privacy policy link all use it. If the repository gets
another owner or name, change it there, and also search and replace `manucordob4/tanukiyomi` in `README.md`,
`CONTRIBUTING.md`, `CODE_OF_CONDUCT.md` and `.github/ISSUE_TEMPLATE/`, which can't read the build file.

## 2. Create the repository and push

1. On GitHub, create an **empty** repository named `tanukiyomi` (no README, licence or `.gitignore`).
2. From your local clone:

   ```bash
   git remote add github https://github.com/manucordob4/tanukiyomi.git
   git push github tanukiyomi/main:main
   ```

3. In **Settings → Actions → General**, allow GitHub Actions. The release workflow asks for `contents: write`
   itself, so the default workflow permissions are enough.

`build_check.yml` runs `spotlessCheck assembleDebug testDebugUnitTest` on every push to `main` and every pull
request.

## 3. Create the signing key

Generate the keystore once and keep it, with its passwords, somewhere safe outside the repository. **If you lose it,
users can't install updates over the version they have; they'd have to uninstall it and lose their data.**

```bash
keytool -genkeypair -v \
  -keystore tanukiyomi-release.jks \
  -alias tanukiyomi \
  -keyalg RSA -keysize 4096 \
  -validity 10000
```

`keytool` asks for the keystore password, the key password and the certificate's name fields. Then encode it:

```bash
base64 -i tanukiyomi-release.jks | tr -d '\n' > tanukiyomi-release.jks.base64
```

## 4. Add the repository secrets

In **Settings → Secrets and variables → Actions → New repository secret**, add:

| Secret | Value | Required |
| --- | --- | --- |
| `SIGNING_KEY` | The content of `tanukiyomi-release.jks.base64` | Yes |
| `KEY_ALIAS` | The alias given to `keytool` (`tanukiyomi` above) | Yes |
| `KEY_STORE_PASSWORD` | The keystore password | Yes |
| `KEY_PASSWORD` | The key password | Yes |
| `GOOGLE_SERVICES_JSON` | The full text of `google-services.json` | No, see section 7 |
| `CLIENT_SECRETS_JSON` | The full text of `client_secrets.json` | No, see section 8 |

With the GitHub CLI you can do the same from a terminal, for example
`gh secret set SIGNING_KEY < tanukiyomi-release.jks.base64` or `gh secret set GOOGLE_SERVICES_JSON < google-services.json`.

## 5. Make a release

1. Bump the version in `app/build.gradle.kts`: raise `versionCode` by one and set `versionName`, e.g. `1.0.1`.
2. Add an entry at the top of `app/src/main/res/raw/changelog_release.xml`; the app's **What's new** shows it.
3. Commit, push `main`, then tag the commit with `v` followed by `versionName` and push the tag:

   ```bash
   git tag v1.0.0
   git push github v1.0.0
   ```

`release.yml` then:

- fails at once if the tag isn't `v<versionName>`;
- writes `google-services.json` and `client_secrets.json` from the secrets, when set;
- runs `assembleRelease` and signs the APKs with `apksigner`;
- creates a GitHub Release named `Tanukiyomi v1.0.0` with `Tanukiyomi-universal.apk`, `Tanukiyomi-arm64-v8a.apk`,
  `Tanukiyomi-armeabi-v7a.apk`, `Tanukiyomi-x86.apk` and `Tanukiyomi-x86_64.apk`, and a changelog listing the
  commit titles since the previous `v*` tag. The first release has no previous tag and just says it's the first one.

A tag with a `-`, such as `v1.1.0-beta1`, becomes a pre-release.

## 6. What the update checker expects

Only release builds (`app.tanukiyomi`) check for updates; debug builds don't. The checker:

- reads `https://api.github.com/repos/<GITHUB_REPO>/releases/latest`, which skips drafts and pre-releases;
- compares the tag (without the leading `v`) with the installed `versionName`, number by number, so `1.10.0` is newer
  than `1.9.5`;
- downloads the asset named `Tanukiyomi-<the device's ABI>.apk`, else `Tanukiyomi-universal.apk`;
- says there's no update while the repository has no release yet.

Android installs an update only if it has a higher `versionCode` and the same signing key, so always bump
`versionCode` and sign with the same keystore.

### Versioning

Tanukiyomi starts at `versionName` `1.0.0` and `versionCode` `88`. The code continues past TachiyomiSY's `86` (and Tanukiyomi's `DeleteOldChapterCacheMigration` at `87`) instead of restarting at `1` because:

- Android refuses to install a lower `versionCode` over an installed build, so the debug build already on your device
  (`app.tanukiyomi.debug`, code 87) would no longer update;
- app migrations (`app/src/main/java/mihon/core/migration/migrations`) run when the stored code is below their
  `version`; every existing one is at 87 or below, so going to 88 runs none of them again.

When you cherry-pick a migration from Mihon or TachiyomiSY, set its `version` to the next Tanukiyomi `versionCode`,
not the upstream number, or users who already passed that number never run it.

### SQLDelight database migrations

Tanukiyomi adds migrations `55.sqm`–`61.sqm` (`Database.Schema.version = 62`) on top of upstream `54.sqm`. That means Tanukiyomi has its own database schema lineage from `v1.0.0` onward:

- When cherry-picking a schema change from Mihon or TachiyomiSY, **renumber the upstream `.sqm` file to the next Tanukiyomi migration (`62.sqm`, etc.)** — never overwrite `55.sqm`–`61.sqm`.
- Users migrating from future upstream TachiyomiSY/Mihon releases whose DB version reached `55+` cannot upgrade in place and should transfer via backup/restore instead.

### Native APK size

`sylibs.jxlCoder` (`io.github.awxkee:jxl-coder:2.6.1`, used for optional lossless JPEG/PNG re-encoding on download) bundles ~5 MB of native `.so` libraries per ABI (~20.7 MB uncompressed / ~9.1 MB compressed in `Tanukiyomi-universal.apk`).

## 7. Firebase (optional)

Release builds include the Google Services / Crashlytics plugins and SDKs only when `app/google-services.json` exists.
Without the file, release and `foss` builds exclude the Firebase dependencies and `FirebaseConfig` stays disabled:
`FirebaseApp.initializeApp` is skipped, nothing is initialized or sent, and the **Analytics and Crash logs** options in
**Settings → Security and privacy** and onboarding are hidden.

To use Firebase:

1. In the [Firebase console](https://console.firebase.google.com/), create a project and add an Android app with the
   package name `app.tanukiyomi`.
2. Download `google-services.json`, put it at `app/google-services.json` for local release builds (it's gitignored)
   and save its text as the `GOOGLE_SERVICES_JSON` secret.
3. Enable Crashlytics and Analytics in the console.

If you publish builds with Firebase, update the **Privacy** section of `README.md` if you collect more than it says;
the About screen's privacy policy link opens that section.

## 8. Google Drive sync (optional)

Google Drive sync and backup upload read `app/src/main/assets/client_secrets.json` (gitignored). Without it the
app works, but signing in to Google Drive fails.

What the code needs, from `GoogleDriveSyncService.kt`:

- redirect URI `eu.kanade.google.oauth:/oauth2redirect`, which `AndroidManifest.xml` routes to
  `GoogleDriveLoginActivity` (note: because TachiyomiSY and Komikku also register `eu.kanade.google.oauth`, having
  multiple forks installed on the same device will prompt Android's app chooser on OAuth callback);
- scopes `https://www.googleapis.com/auth/drive.file` and `https://www.googleapis.com/auth/drive.appdata`;
- a file `GoogleClientSecrets.load` accepts:

  ```json
  {
    "installed": {
      "client_id": "<id>.apps.googleusercontent.com",
      "client_secret": "<secret, if the client has one>",
      "auth_uri": "https://accounts.google.com/o/oauth2/auth",
      "token_uri": "https://oauth2.googleapis.com/token",
      "redirect_uris": ["eu.kanade.google.oauth:/oauth2redirect"]
    }
  }
  ```

Steps in the [Google Cloud console](https://console.cloud.google.com/):

1. Create a project and enable the **Google Drive API**.
2. Configure the OAuth consent screen with the two scopes above and add yourself as a test user (or publish the app).
3. Create an OAuth client ID of type **Android**: package name `eu.kanade.google.oauth`, the SHA-1 of the key that
   signs the APK (`apksigner verify --print-certs <apk>`), and, under advanced settings, **Enable custom URI scheme**.
   Android clients have no secret. This was tested on a device on 2026-12-09 with the debug key. Before the first
   release, add a client with the release key's SHA-1 and test sign-in with a release APK; if the debug client's ID
   doesn't work there, use the release client's ID in the `CLIENT_SECRETS_JSON` secret.
4. Write `client_secrets.json` in the shape above, put it in `app/src/main/assets/` for local builds and save its text
   as the `CLIENT_SECRETS_JSON` secret.
5. While the app is in testing, Google ends each sign-in after 7 days. To publish it, fill in the home page and
   privacy policy links on the branding page (the README and its Privacy section work) and press **Publish app**.
   The two Drive scopes are non-sensitive, so Google doesn't need to verify the app.
