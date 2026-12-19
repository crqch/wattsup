# Google Drive backup setup

watts up can optionally save its JSON backup to the user's Google Drive using on-device Google
authorization. There is no watts up auth server, no client secret and no API key inside the app.

## How it works

- **Authentication:** the Android Play services `AuthorizationClient` performs the Google account
  picker and consent entirely on the device. watts up does not store accounts, emails or access
  tokens. Access tokens live for about an hour and are reacquired silently after first consent.
- **Permission:** the app requests only `https://www.googleapis.com/auth/drive.file`. Google
  describes this as a non-sensitive scope: the app can create files and access only files it
  creates or the user opens with it. It cannot read the rest of the user's Drive.
- **Storage:** backups are stored as a visible `wattsup-backup.json` file in the user's My Drive.
  The format is identical to local export/import (`wattsup-backup`, schema version 1, workouts
  plus `trackingSince`). A visible file survives reinstalling the app, which the hidden
  `appDataFolder` does not: Google deletes that folder when the app is uninstalled.
- **Actions:** Settings → Google Drive has `back up to google drive` and
  `restore from google drive`. Restore downloads, validates and shows a confirmation dialog before
  replacing local history. Imported workouts are never queued for the global counter.
- **Optional:** local export and import keep working if Play services is unavailable or the user
  never connects Drive.

## Google Cloud setup

The client code is already wired and the project's OAuth client IDs are recorded per build type
in `BuildConfig.GOOGLE_DRIVE_CLIENT_ID`:

- debug APK: `1083530918601-6gqmqgbffrc7mlbfk6otn0tpr9t45fhk.apps.googleusercontent.com`
- production APK: `1083530918601-b17c0n4vp5kfsu2bpbqrfcoflhfc9igs.apps.googleusercontent.com`

Play services `AuthorizationClient` still identifies the app by package name and signing
certificate; it does not require passing the Android client ID into the request. Make sure each
client ID above is an **Android** OAuth client configured with the matching package name and SHA-1
from the table below. If those IDs are Web clients instead, create matching Android clients too.
No API key is needed or embedded.

1. Create or choose a project in the [Google Cloud Console](https://console.cloud.google.com/).
2. Enable **Google Drive API** under **APIs & Services → Library**.
3. Configure **OAuth consent screen**:
   - User type: **External** (or Internal for a private Workspace-only build).
   - App name: `watts up`, support email and developer email.
   - Scopes: add `https://www.googleapis.com/auth/drive.file`.
   - While Testing, add the Google accounts you will test with as test users.
4. Under **Credentials → Create credentials → OAuth client ID**, create Android clients for the
   package names and signing certificates you install:

| Build | Package name | Signing certificate SHA-1 |
| --- | --- | --- |
| Debug (full and lite) | `com.wattsup.app.debug` | `F7:A0:F8:D8:6A:F2:4A:24:7F:C9:95:0D:7C:75:6E:59:55:08:09:03` |
| Release (full and lite) | `com.wattsup.app` | `7B:8E:10:D1:B0:EE:CE:F3:3B:E9:49:76:81:1C:08:F7:4B:EB:0C:B3` |

The lite and full editions share the same application IDs and signing keys, so the same OAuth
clients cover both. If you sign release builds with a different keystore, or if you later enroll
in Play App Signing, add the corresponding SHA-1 instead.

To print the certificates again:

```bash
keytool -list -v -keystore ~/.android/debug.keystore \
  -alias androiddebugkey -storepass android -keypass android

keytool -list -v -keystore keystore/wattsup-release.jks \
  -alias <keyAlias from keystore.properties>
```

5. If you distribute the APK publicly outside test users, complete Google's basic OAuth branding
   verification for the consent screen. With `drive.file` this is lighter than restricted Drive
   scopes, but users can still see an unverified-app notice until verification is done.

## Testing notes

- Real Google sign-in requires a device or emulator with Google Play services and at least one
  Google account signed in.
- The first backup or restore shows the Google account chooser and Drive consent. Later actions
  normally reuse the existing grant without prompting.
- Automated tests fake `GoogleDriveGateway` and mock the Drive REST endpoints. They never contact
  Google or require credentials.
- If the build is missing its OAuth Android client, the app shows a friendly configuration error
  and leaves local backup/export unaffected.

## Files

- `data/GoogleDriveAuth.kt`: Play services authorization wrapper and scope constant.
- `data/GoogleDriveApi.kt`: minimal Drive v3 REST client (search, resumable upload, download).
- `data/GoogleDriveClient.kt`: backup encode/decode and gateway interface.
- `AppContainer.kt`: creates the real gateway or accepts a test fake.
- `MainViewModel.kt`: consent resolution, backup, validation preview, confirmed restore.
- `ui/screens/SettingsScreen.kt`: Settings → Google Drive rows and restore confirmation dialog.
- `ui/WattsApp.kt`: launches the consent IntentSender and routes the activity result.
