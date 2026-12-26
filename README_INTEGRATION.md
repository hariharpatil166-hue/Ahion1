# Integrating NeoQN_Providers.apk into Your Tsundoku / Scorpion Fork

This package lets your app load unmodified `NeoQN_Providers.apk` files directly—without editing or recompiling the APK.

## 1. Copy Files into Your Repo
Extract the `app/` folder from this zip into the root of your Android project so the files land in:
- `app/src/main/java/com/lagradost/nicehttp/NiceHttpShim.kt`
- `app/src/main/java/com/lagradost/quicknovel/MainAPI.kt`
- `app/src/main/java/com/lagradost/quicknovel/common/R.java`
- `app/src/main/java/eu/kanade/tachiyomi/extension/neoqn/NeoQnSourceAdapter.kt`
- `app/src/main/java/eu/kanade/tachiyomi/extension/neoqn/NeoQnExtensionLoader.kt`

Append the rules from `proguard-rules-neoqn.pro` to your `app/proguard-rules.pro`.

## 2. Check Dependencies in `app/build.gradle.kts`
Most providers inside `NeoQN_Providers.apk` use Jackson (`com.fasterxml.jackson.*`) and Jsoup (`org.jsoup.*`).
Ensure these are in `app/build.gradle.kts` if not already present:
```kotlin
implementation("com.fasterxml.jackson.module:jackson-module-kotlin:2.17.2")
implementation("org.jsoup:jsoup:1.17.2")
```

## 3. Initialize the Shim on App Startup (`App.kt`)
In your `Application.onCreate()` (after `NetworkHelper` is initialized), wire your app's `OkHttpClient` into the QuickNovel shim:
```kotlin
import com.lagradost.nicehttp.Requests
import com.lagradost.quicknovel.MainActivity

MainActivity.app = Requests(networkHelper.client)
```

## 4. Hook into `LocalExtensionImporter.kt` & `ExtensionLoader.kt`
- **In `LocalExtensionImporter.kt`:** When validating an imported `.apk`, if standard Mihon/Tsundoku manifest validation fails, check `NeoQnExtensionLoader.isNeoQnApk(apkFile)`. If `true`, accept it as a valid local novel extension and copy it to your local extensions directory.
- **In `ExtensionLoader.kt`:** When loading an extension APK, if `NeoQnExtensionLoader.isNeoQnApk(apkFile)` is `true`, call:
  ```kotlin
  val sources = NeoQnExtensionLoader.loadSources(context, apkFile)
  ```
  and register those `sources` alongside your normal novel extensions.
