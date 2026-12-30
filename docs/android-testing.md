# Android internal testing release

This guide prepares KasiConnect for Google Play internal testing using Codemagic.
It preserves the existing iOS workflow configured in Codemagic's UI; it does not
add a `codemagic.yaml` that could require migrating that workflow.

## What is already configured

- Android application ID: `za.co.kasiconnect`
- Minimum Android version: Android 7.0 (API 24)
- App version: `0.1.0+2` in `mobile/pubspec.yaml`
- Release builds require an upload keystore. They use Codemagic's Android
  signing variables or a private local `mobile/android/key.properties`; they
  never fall back to the debug key.
- Production API URL:
  `https://kasiconnect-production.up.railway.app/api/v1`

## One-time setup

### 1. Prepare Google Play Console

1. Enrol in a Google Play developer account and create the KasiConnect app.
2. Use package name `za.co.kasiconnect`. It must match the Android
   `applicationId` and cannot be changed after the Play app is created.
3. Complete the Play Console app setup that blocks testing releases, including
   app access instructions, content rating, target audience, ads declaration,
   Data safety, store listing, and a public privacy-policy URL. Answer these
   accurately for the actual app and its data practices.
4. Create an **Internal testing** track. Do not start a production rollout for
   this pilot.

### 2. Create and safeguard the Android upload key

Create an upload keystore with Java `keytool` on a trusted computer. Store its
passwords securely and keep a protected offline backup. Never commit the
keystore or passwords to Git or send them in chat.

```powershell
keytool -genkey -v -keystore kasiconnect-upload.jks -storetype JKS `
  -keyalg RSA -keysize 2048 -validity 10000 -alias kasiconnect-upload
```

If Google Play App Signing is offered, enable it. The upload key signs uploads;
Google manages the app-signing key used for installs. Losing the upload key
backup can block future updates.

### 3. Add the key to Codemagic

1. In Codemagic, open **Team settings → codemagic.yaml settings → Code signing
   identities → Android keystores** (wording may vary with the dashboard).
2. Upload `kasiconnect-upload.jks`; enter the keystore password, alias
   `kasiconnect-upload`, key password, and reference name
   `kasiconnect-upload`.
3. Keep the original keystore and recovery details in a secure backup outside
   the repository.

The Android Gradle release configuration reads Codemagic's `CM_KEYSTORE_PATH`,
`CM_KEYSTORE_PASSWORD`, `CM_KEY_ALIAS`, and `CM_KEY_PASSWORD` variables. Do not
add these values to repository variables or source files.

### 4. Configure the Android workflow in Codemagic

Add a Flutter Android workflow to the existing Codemagic app, leaving its
current iOS workflow intact:

1. Select the repository/`main` branch and set the Flutter project directory to
   `mobile`.
2. Use Flutter `3.50.4` and a compatible Java 21+ build image.
3. Select **Android code signing** and the `kasiconnect-upload` keystore
   reference.
4. Run these commands from `mobile`:

   ```sh
   flutter pub get
   flutter analyze
   flutter test
   flutter build appbundle --release \
     --dart-define=API_BASE_URL=https://kasiconnect-production.up.railway.app/api/v1
   ```

5. Add `build/app/outputs/bundle/release/*.aab` as a build artifact.
6. For automated publishing after the first Play upload, configure a Google
   Play service account with access limited to this app, store its JSON key as
   a Codemagic secret, and select the **Internal testing** track. Do not commit
   the JSON key. See [Codemagic's Google Play publishing guide](https://docs.codemagic.io/yaml-publishing/google-play/)
   for service-account setup. If you keep publishing manual, download the AAB
   artifact and upload it in Play Console instead.

The production URL must be HTTPS. Do not use the emulator URL
`10.0.2.2` in a release build.

### 5. Upload the first Android bundle

Codemagic's Google Play publishing guide requires the first app release to be
uploaded manually before automated publishing. Run the workflow, download its
signed `.aab` artifact, and create the first release on the Play Console
**Internal testing** track. Follow the Play Console's current first-release
instructions; do not roll it out to Production.

The app version is taken from `mobile/pubspec.yaml` (`0.1.0+2`, where `2` is
the Android version code). Every upload to Play must have a version code higher
than the latest one already uploaded. Increment the number after `+` before
each new upload if the current value has been consumed.

## Invite Android testers

1. In Play Console, open **Testing → Internal testing → Testers**. Add tester
   email addresses or a Google Group, save, and publish the internal release.
2. Copy the tester opt-in link and share it with those testers.
3. Testers open the link while signed into Google Play with an allowed account,
   opt in, then install/update KasiConnect from the Play Store.
4. Keep testers on the internal track and send them the opt-in link again if
   they change Google accounts or lose access.

## Verify the end-to-end pilot

- Confirm Railway's backend and admin deployments are healthy and the mobile
  app is configured with the Railway backend URL above.
- Verify SMS delivery and photo storage using the production providers.
- Submit a test business from an invited Android device, then review it in the
  production admin portal. Do not use real business or personal information
  without consent.
- Exercise location permission/address search, camera/gallery upload, listing
  submission, logout/login, and Android navigation on at least one real device.
- Remove test listings and tester access when the pilot ends, as appropriate.

## Local release build

For a local signed release only, create `mobile/android/key.properties` with
these four properties and point `storeFile` at the private keystore. This file
is ignored by Git:

```properties
storePassword=YOUR_KEYSTORE_PASSWORD
keyPassword=YOUR_KEY_PASSWORD
keyAlias=kasiconnect-upload
storeFile=C:\\private\\kasiconnect-upload.jks
```

Never put actual secrets in this example or commit the real file.
