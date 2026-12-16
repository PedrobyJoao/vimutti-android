## Run locally

Requires Android 8.0+ (API 26) on a device or emulator.

### Standard setup

Install JDK 21 and the Android SDK (via Android Studio):

- Android SDK Platform 36
- Build Tools 36.0.0
- Platform Tools

Set `ANDROID_HOME` to your Android SDK directory.

### Nix setup

With Nix flakes enabled, enter the development shell:

```sh
nix develop
```

This provides Java, Android Studio, and the Android SDK.

### Build, run, and test

Run these from the project root, using either setup above:

```sh
# Build the debug APK
./gradlew assembleDebug

# Install on a running emulator or USB-debugging device
./gradlew installDebug

# Run debug unit tests during development
./gradlew testDebugUnitTest

# Run Android instrumentation tests on a connected device or emulator
./gradlew connectedDebugAndroidTest
```

#### Run the same checks as CI before pushing

From the project root, with Node.js and npm available:

```bash
npm ci --prefix .github/tests --ignore-scripts --no-audit --no-fund
npm test --prefix .github/tests
./gradlew --no-daemon testReleaseUnitTest assembleRelease
```
