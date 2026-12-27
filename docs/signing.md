# Release Signing

EvoDraw tags are built and published by the `release.yml` GitHub Actions workflow. How the released APK is signed depends on whether release-signing secrets are configured on this repository:

| Secrets configured | Asset | Release type |
|---|---|---|
| Yes | `EvoDraw-<tag>-release.apk` | Full release |
| No | `EvoDraw-<tag>-debug-signed.apk` | Pre-release (debug-signed) |

Both variants build the `release` build type (the same code as `assembleRelease`); only the signing key differs. With no secrets configured, Gradle's debug signing key is used as a fallback so the workflow always produces an installable APK.

## 1. Generate a keystore

Run this once on your machine:

```bash
keytool -genkeypair -v \
  -keystore evodraw-release.keystore \
  -alias evodraw \
  -keyalg RSA -keysize 2048 -validity 10000
```

You will be prompted for a keystore password, a key password (can be the same), and identity fields. Answer anything reasonable for the identity fields — they are not validated by Android when installing.

> Keep `evodraw-release.keystore` and its passwords backed up somewhere safe **outside** this repository. If you lose the keystore, you cannot update the app on devices that installed a previous release with the same package name (users must uninstall first). Never commit the keystore to git.

## 2. Add the secrets to the repository

On GitHub, go to **Settings → Secrets and variables → Actions → New repository secret** and add four secrets:

| Secret | Value |
|---|---|
| `EVODRAW_KEYSTORE_BASE64` | Base64 encoding of the keystore file (see below) |
| `EVODRAW_KEYSTORE_PASSWORD` | The keystore password you chose |
| `EVODRAW_KEY_ALIAS` | `evodraw` (or whatever alias you used) |
| `EVODRAW_KEY_PASSWORD` | The key password you chose |

To produce the base64 string for the keystore:

```bash
# Linux / macOS
base64 -w 0 evodraw-release.keystore        # Linux
base64 -i evodraw-release.keystore          # macOS

# Windows (PowerShell)
[Convert]::ToBase64String([IO.File]::ReadAllBytes("evodraw-release.keystore"))
```

Copy the entire output (one long line) into the `EVODRAW_KEYSTORE_BASE64` secret.

## 3. Push a tag

```bash
git tag v1.2.0
git push origin v1.2.0
```

The workflow will run unit tests, build `assembleRelease` (signed with your key), and attach `EvoDraw-v1.2.0-release.apk` to a full GitHub Release. Check the run in the **Actions** tab.

## How it works

- `.github/workflows/release.yml` decodes `EVODRAW_KEYSTORE_BASE64` to a file and exports `EVODRAW_KEYSTORE_FILE` plus the credential variables.
- `app/build.gradle.kts` reads those environment variables at configuration time and uses the `release` signing config when `EVODRAW_KEYSTORE_FILE` is set, falling back to the debug key otherwise. Locally, you can sign the same way:

```bash
EVODRAW_KEYSTORE_FILE=/path/to/evodraw-release.keystore \
EVODRAW_KEYSTORE_PASSWORD=*** \
EVODRAW_KEY_ALIAS=evodraw \
EVODRAW_KEY_PASSWORD=*** \
./gradlew assembleRelease
```

- The release assets are debug-vs-release detected by the workflow, which also decides full release vs. pre-release accordingly.
