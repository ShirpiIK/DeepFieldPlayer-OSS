# Build the released source

This public source snapshot corresponds to official version 0.14 (versionCode 14, applicationId com.shirpi.deepfield). It includes the same Kotlin code, resources, manifest and dependency versions as the signed APK.

Install JDK 17, Android SDK platform 35, compatible build tools, and Gradle 8.11.1. Run:

```sh
gradle :app:testDebugUnitTest :app:assembleDebug
```

For an independently signed release, create your own PKCS#12 Android signing keystore with alias `deepfield`, a secure password and appropriate certificate lifetime. Set environment variables `DEEPFIELD_KEYSTORE` (absolute keystore path) and `DEEPFIELD_SIGNING_PASSWORD` (store/key password) in your build environment, then run:

```sh
gradle :app:testDebugUnitTest :app:assembleRelease
```

Verify with Android SDK Build Tools `apksigner verify --verbose --print-certs app/build/outputs/apk/release/app-release.apk`. Your independently signed package cannot update the official release; either uninstall the old app after backing up its data or change the application ID for a separate install. Never commit private signing credentials.

The official release uses the same build command and a private publisher certificate. No publisher key is needed to examine, compile, modify or distribute your own build under the applicable license. See THIRD_PARTY_NOTICES.md for exact dependency source and build information.
