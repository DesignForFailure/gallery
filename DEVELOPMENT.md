<!-- Modified by DesignForFailure, 2026: build prerequisites and branding. -->
# Development notes

## Prerequisites

* JDK 21 (CI uses Temurin 21). The Gradle wrapper (`Android/src/gradlew`) downloads Gradle itself.
* Android SDK with the platform `platforms;android-37.0`. The Android Gradle plugin also installs `build-tools;35.0.0` on first use. Accept the SDK licences first (`sdkmanager --licenses`, or `yes | sdkmanager --licenses`), otherwise the first build stops with "Failed to install the following Android SDK packages as some licences have not been accepted".
* Point Gradle at the SDK with `ANDROID_HOME`, or with `sdk.dir=...` in `Android/src/local.properties` (untracked).
* A git checkout (the build records the commit it was made from, shown in the app under "About and licenses").
* Internet access for the first build (Gradle, Maven and plugin downloads, the protobuf compiler).

## Build and test from the command line

```
cd Android/src
./gradlew testDebugUnitTest      # JVM unit tests
./gradlew assembleRelease        # app/build/outputs/apk/release/app-release.apk
```

A build works without a Hugging Face application; only sign-in and gated model downloads need one (next section). The licence checker runs separately: `python3 scripts/check_upstream_licensing.py` from the repository root (see the README).

## Product name, application id and icon

`Android/src/app/branding.properties` is the one place that holds the app name, the Android application id and the repository the app links to. The values in it are placeholders; changing `application_id` makes Android treat the result as a different app. The icon is `res/drawable/fork_icon.xml`, a neutral placeholder.

## Signing

The deep-link scheme of the app is the application id in lower case, so it changes with `application_id` too; notifications scheduled under an old scheme stop opening the app.

The build writes `assets/legal/THIRD_PARTY_NOTICES.txt` from `third_party_notices/` (texts and `manifest.txt`) and copies the LiteRT-LM notice file out of its artifact. When you add a dependency whose POM names an MIT, BSD, CC0 or similar license, `assembleRelease` fails until you add its license file there and a line to `manifest.txt`. The "About and licenses" screen shows the commit the app was built from; it ends in `-dirty` when the working tree had uncommitted changes (for example your own `branding.properties`), and then `SOURCE_OFFER.txt` asks the distributor for those changes too.

Without `Android/src/keystore.properties` the release APK is signed with the Android debug key, which is fine for testing and wrong for distribution. Copy `Android/src/keystore.properties.example` to `keystore.properties`, fill in your own keystore and build again. The file and key files are git-ignored.

## Build app locally (Hugging Face sign-in)

## Build app locally

To use model downloads that need a Hugging Face login, you need to configure it with your own HuggingFace Developer Application ([official doc](https://huggingface.co/docs/hub/oauth#creating-an-oauth-app)). This is required for the model download functionality to work correctly.

After you've created a developer application:

1. In [`ProjectConfig.kt`](Android/src/app/src/main/java/com/google/ai/edge/gallery/common/ProjectConfig.kt), replace the placeholders for `clientId` and `redirectUri` with the values from your HuggingFace developer application.

1. In [`app/build.gradle.kts`](Android/src/app/build.gradle.kts), modify the `manifestPlaceholders["appAuthRedirectScheme"]` value to match the redirect URL you configured in your HuggingFace developer application.
