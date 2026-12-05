# Distribute Tapt to friends

Firebase App Distribution can distribute the signed APK at no cost, with no
Play Console account. Run the commands below from the repo root.

## 1. Create the release signing key

Use `keytool` from your JDK. Choose your keystore password when prompted.

```sh
keytool -genkeypair -v -keystore tapt-release.p12 -storetype PKCS12 \
  -alias tapt-release -keyalg RSA -keysize 4096 -validity 10000
cp keystore.properties.example keystore.properties
chmod 600 tapt-release.p12 keystore.properties
```

Edit `keystore.properties` at the repo root. Set `storePassword` and
`keyPassword` to the password you just chose. PKCS12 uses the same password
for both when generated with this command. Keep `keyAlias=tapt-release` and
`storeFile=tapt-release.p12` if you used the command above. `storeFile` can
also be an absolute path. Escape literal backslashes as `\\` in the properties
file. Keep a secure backup of the keystore and password. Android updates
must be signed with the same key.

## 2. Connect to the existing Tapt Firebase project

1. In Firebase Console, open the existing Tapt project that the backend uses
   for push. Under **Project settings → General → Your apps**, add an Android
   app with package name `al.mafz.tapt`, or select that app if it already exists.
2. Download that app's `google-services.json` and save it as
   `app/google-services.json`. This file configures push and tells Gradle
   which Firebase app should receive the APK.
3. Open **App Distribution**, select the Android app, and click **Get started**
   if prompted. Under **Testers & Groups**, create a **Friends** group, check
   that its alias is `friends`, and add your friends' email addresses there.

The signing files and `google-services.json` are gitignored. Debug builds
work without the signing files. Without `google-services.json`, they build
with push disabled.

## 3. Sign in and upload

Install the [Firebase CLI](https://firebase.google.com/docs/cli#install_the_firebase_cli)
and sign in with the Google account that can manage App Distribution for Tapt.

```sh
firebase login
```

For service-account authentication, give the account the **Firebase App
Distribution Admin** role on the Tapt project. Keep its private key JSON
outside the repo and point Gradle to it using an absolute path.

```sh
export GOOGLE_APPLICATION_CREDENTIALS=/absolute/path/to/service-account.json
```

The first release starts at `versionCode 44` and `versionName "1.7.7.2"`.
For subsequent releases, increase `versionCode` above the last distributed
code and update `versionName` in `app/build.gradle` (for example, to
`45` and `"1.7.7.3"`). Commit the version bump so the next release starts
from the latest version. Write the release notes in the gitignored
`release-notes.txt` at the repo root.

```sh
./gradlew assembleRelease appDistributionUploadRelease
```

The signed APK is written to `app/build/outputs/apk/release/app-release.apk`
and sent to the `friends` group. The release uses `https://api.tapt.mafz.al`
and has R8 minification disabled.

## 4. What friends receive

1. Firebase emails each new tester an invitation. Open it on Android, sign in
   with Google, and accept it. Returning testers get an email when a new build
   is available.
2. Download **Firebase App Tester** from the prompt and sign in with the same
   Google account. Select Tapt, download the release, and install it.
3. If Android prompts to allow installs from unknown sources, allow the
   source that opened the APK. On Android 8 or newer, tap **Allow from this
   source** for the browser or Firebase App Tester as prompted.

A previous Tapt build signed with a different key (such as a debug build)
must be uninstalled before the first release APK can be installed. Uninstalling
erases that installation's local app data.
