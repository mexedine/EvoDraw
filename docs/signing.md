# Release Signing

EvoDraw's release workflow builds and publishes a **release-variant APK signed with your own Android upload/release key**. It does not publish a debug-signed fallback. Configure the four repository Actions secrets before creating a new release tag or manually dispatching a release.

## 1. Generate a keystore once

Run this command in a trusted environment with JDK 17 or newer:

```bash
keytool -genkeypair -v \
  -keystore evodraw-release.keystore \
  -alias evodraw \
  -keyalg RSA -keysize 2048 -validity 10000
```

Choose a strong password. The key password may be the same as the keystore password. The identity fields are certificate metadata and do not need to be publicly identifying.

Keep the keystore and both passwords backed up securely outside this repository. **Never commit the keystore or paste it into chat.** If the key is lost, you cannot publish compatible updates to installs signed with it unless you use a supported signing-key upgrade path.

## 2. Encode the keystore

Create a single-line Base64 value:

```bash
# Linux
base64 -w 0 evodraw-release.keystore

# macOS
base64 -i evodraw-release.keystore

# Windows PowerShell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("evodraw-release.keystore"))
```

## 3. Add four GitHub Actions repository secrets

Open **Repository → Settings → Secrets and variables → Actions → New repository secret** and add:

| Secret | Value |
|---|---|
| `EVODRAW_KEYSTORE_BASE64` | The complete Base64 output from step 2 |
| `EVODRAW_KEYSTORE_PASSWORD` | The keystore password |
| `EVODRAW_KEY_ALIAS` | `evodraw` (or the alias you chose) |
| `EVODRAW_KEY_PASSWORD` | The key password |

Do not add these values to workflow files, issues, PR comments, or chat.

## 4. Publish

After the secrets are configured, push a `vMAJOR.MINOR.PATCH` tag or use **Actions → Build APK & Create Release → Run workflow**. The workflow runs unit tests, restores the keystore into the runner's temporary directory, builds `assembleRelease`, verifies the APK signature, and attaches `EvoDraw-vX.Y.Z-release.apk` to the GitHub Release.

The scheduled workflow also checks the root `VERSION` file hourly and publishes it if that version does not already have a release. It will fail clearly rather than silently publishing a debug-signed APK if signing secrets are missing.

## Local build behavior

Gradle reads `EVODRAW_KEYSTORE_FILE`, `EVODRAW_KEYSTORE_PASSWORD`, `EVODRAW_KEY_ALIAS`, and `EVODRAW_KEY_PASSWORD`. If the key-password variable is omitted, it falls back to the keystore password. When no keystore path is provided, a local `assembleRelease` build falls back to the debug signing key; the GitHub publishing workflow does not permit that fallback.
