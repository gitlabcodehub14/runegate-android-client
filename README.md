# RuneGate

RuneGate is an original, Android-first private-world lobby frontend built with Kotlin, Jetpack Compose, Firebase Authentication, and Cloud Firestore. It lists worlds from Firestore and records an authenticated user's lobby presence. It does **not** implement a game engine, RuneScape protocol, or connection to a game server.

## Firebase setup

`app/google-services.json` is a buildable-shaped placeholder because Firebase configuration is unique to your project. Replace it with the Android configuration file downloaded from Firebase Console for package name `com.runegate.mobile`. In Firebase, enable **Anonymous** sign-in, create a Cloud Firestore database, and deploy `firestore.rules`.

Create documents in the `worlds` collection with fields like:

```json
{
  "name": "Example World",
  "description": "A relaxed community world",
  "region": "US East",
  "status": "online",
  "players": 12,
  "capacity": 500
}
```

World documents are client read-only. The app writes each signed-in user's own `presence/{uid}` document when they tap **Enter Lobby**.

## Build

Open this directory in Android Studio, or run `gradle :app:assembleDebug` with Android SDK platform 35 and a compatible Gradle installation. The APK build workflow runs on pushes, pull requests, and manual dispatches and publishes the debug APK as an artifact.
