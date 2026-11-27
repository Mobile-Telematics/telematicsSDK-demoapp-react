# Telematics SDK

A React Native wrapper for tracking the person's driving behavior such as speeding, turning, braking and several other things on iOS and Android.

> **3.2.0 is a pre-release.** It is built on native SDKs that are not
> published yet and ships them inside the package: TelematicsSDK
> **7.3.0-rc13** on iOS (`ios/Frameworks/TelematicsSDK.xcframework`) and
> `com.telematicssdk:tracking` **4.2.0** on Android (`android/maven`, see
> [Getting started > Android](#android), step 2). See
> [CHANGELOG](CHANGELOG.md) for the API changes.

## Version compatibility

---

| | Minimum |
| --- | --- |
| React Native | **0.88** |
| Expo SDK | **58** |
| Xcode | **27** |
| iOS deployment target | 15.1 |
| Android | Android Gradle Plugin 9 (9.2.1 with React Native 0.88), Gradle 9.4.1, `compileSdk 37`, `minSdk 24` |

- iOS native SDK: `7.3.0-rc13` (vendored xcframework)
- Android native SDK: `com.telematicssdk:tracking:4.2.0` (local Maven
  repository in the package)

**Why these minimums.** 3.2.0 drops React Native 0.83–0.87 and Expo SDK 55–57:

- **iOS: Xcode 27 and the UIScene life cycle.** TelematicsSDK 7.3.0 is built
  with Xcode 27 (Swift 6.4). Swift binary frameworks can only be used by the
  same or a newer compiler, so the app must also be built with Xcode 27, and
  apps built with the iOS 27 SDK must adopt the UIScene life cycle, or iOS
  terminates them at launch ("UIScene life cycle is required for apps built
  with this SDK"). React Native 0.88 and Expo SDK 58 are the first versions
  whose templates are scene-based. See [iOS scene
  lifecycle](#ios-scene-lifecycle).
- **Android: Android Gradle Plugin 9.** React Native 0.83–0.86 are tied to
  AGP 8 (the React Native Gradle plugin of those versions does not work on
  AGP 9), while current AndroidX libraries the native SDK depends on, such as
  Compose 1.12, already require AGP 9.1 or newer. React Native 0.87+ and Expo
  SDK 58 build on AGP 9.2.1, Gradle 9.4.1 and `compileSdk 37`. Android SDK
  Platform 37 is on the stable channel, so hosted CI workers (EAS and
  similar) can build it.

The Expo config plugin stops `expo prebuild` with an explanatory error on Expo
SDK older than 58 or on a project that is not scene-based, and the iOS pod
checks the React Native version.

**Verified for 3.2.0** (TelematicsSDK 7.3.0-rc13, tracking 4.2.0 build 10)
with Xcode 27.2 (iOS 27.2 simulator) and an Android API 34 emulator:

| Project | iOS | Android |
| --- | --- | --- |
| Example app, bare React Native 0.88.1 (Metro, new architecture) | runs; SDK config fetched from the server, including the live tracking and live accident data channels | debug runs; SDK config fetched; the SDK service restarts after the process is killed without crashing |
| Blank Expo SDK 58 app (React Native 0.88.1), package installed from the packed tarball | Release builds and runs; SDK config fetched | release with R8 (the template default) builds and runs; SDK config fetched |

The Android permission-wizard activity is supplied by the plugin manifest and is
merged automatically by React Native autolinking. Do not declare it in the host
app manually.

The Android wizard notification and UI strings, images, colours, and dimensions
can be overridden with standard Android app resources. See [Android app
resources](https://docs.damoov.com/docs/android-app-resources).

Here you can find short video guides, how to add React Native Telematics SDK to your iOS and Android apps:

[Watch the video](https://youtu.be/qHAaAw_-IXI)

[Watch the video](https://youtu.be/kZecA6hQi0Q)

## Choose your integration path

---

react-native-telematics supports two integration paths, depending on how your
app manages its native `ios`/`android` projects. Pick the one that matches
your project before following any instructions below: on the Expo path the
config plugin applies the native changes for you, on the bare path you make
them by hand.

- **Expo (CNG / `expo prebuild`)**: your `ios`/`android` folders are generated
  by `expo prebuild` and are not meant to be edited by hand; they are wiped
  and regenerated every time you run it. Use the [Expo config
  plugin](#expo-config-plugin) to apply the native changes automatically. Do
  not hand-edit `ios/` or `android/` on this path. Start with the [Expo
  quickstart](#expo-quickstart) below.
- **Bare React Native**: your `ios/` and `android/` folders live in your repo
  and you edit them directly; there is no prebuild step. Start with the [Bare
  React Native quickstart](#bare-react-native-quickstart) below.

If you are not sure which path applies: a project with an `"expo"` key in
`app.json`/`app.config.js` that you build with `expo prebuild` or EAS Build is
on the Expo path. A project created with `npx react-native init` (or
permanently ejected from Expo), where `ios`/`android` are committed to git and
edited directly, is on the bare React Native path.

### Expo quickstart

1. Install the package:

   ```sh
   yarn add react-native-telematics
   ```

2. Add the config plugin to `app.json` / `app.config.js`. See the [Expo config
   plugin](#expo-config-plugin) section below for the full options table:

   ```json
   {
     "expo": {
       "plugins": ["react-native-telematics"]
     }
   }
   ```

3. Generate the native projects:

   ```sh
   npx expo prebuild
   ```

   Use `npx expo prebuild --clean` to regenerate `ios`/`android` from scratch,
   for example after upgrading the package or changing plugin options.

   **Upgrading from 3.1.x: use `--clean`.** 3.1.x attached the TelematicsSDK
   Swift package to the app target; 3.2.0 vendors the SDK instead.

   Requires Expo SDK 58 or newer, whose iOS project is scene-based; the plugin
   stops prebuild with an explanation on older SDKs. See [iOS scene
   lifecycle](#ios-scene-lifecycle).

4. Run the app on each platform:

   ```sh
   npx expo run:android
   npx expo run:ios
   ```

5. Confirm the native module is wired up:

   ```js
   const initialized = await TelematicsSdk.isInitializedSdk();
   // initialized === true
   ```

   If this resolves to `false`, see [SDK initializing](#sdk-initializing) and
   [Lifecycle handlers](#lifecycle-handlers).

6. Complete the runtime sequence so the SDK actually records trips: see
   [Making the SDK record trips](#making-the-sdk-record-trips) below. Steps 1
   to 5 only wire the native module in; on their own they record nothing.

### Bare React Native quickstart

1. Install the package:

   ```sh
   yarn add react-native-telematics
   ```

2. Install iOS pods:

   ```sh
   cd ios && pod install
   ```

3. Apply the Android host settings: the Maven repository, core library
   desugaring, packaging excludes, and the SDK initialization in
   `MainApplication`. Follow the consolidated checklist in [Getting started >
   Android](#android). Bare apps must add these by hand; the [Expo config
   plugin](#expo-config-plugin) does not run outside Expo.

4. Apply the iOS `Info.plist` keys and add the lifecycle handlers to your
   AppDelegate and SceneDelegate (the app must be scene-based; React Native
   0.88's template is). Follow [Getting
   started > iOS](#ios) and [Lifecycle handlers](#lifecycle-handlers).
   `RPEntry.initializeSDK()` must be the first SDK call your app makes;
   skipping it crashes the app at launch, see the warning in [Lifecycle
   handlers](#lifecycle-handlers).

5. Run the app on each platform:

   ```sh
   npx react-native run-android
   npx react-native run-ios
   ```

6. Confirm the native module is wired up:

   ```js
   const initialized = await TelematicsSdk.isInitializedSdk();
   // initialized === true
   ```

   If this resolves to `false`, see [SDK initializing](#sdk-initializing) and
   [Lifecycle handlers](#lifecycle-handlers).

7. Complete the runtime sequence so the SDK actually records trips: see
   [Making the SDK record trips](#making-the-sdk-record-trips) below. Steps 1
   to 6 only wire the native module in; on their own they record nothing.

### Making the SDK record trips

Both paths above end at the same place: the native module is linked and
initialized, and nothing is being recorded yet. A working integration needs
four more things, in this order. This sequence is the same for Expo and bare
React Native.

1. **Get a device token.** The SDK identifies a driver by a device token
   (also called a virtual device ID), which you create through the Damoov API
   using the InstanceId and InstanceKey from your DataHub workspace. See
   [Initial app setup & credentials](#initial-app-setup--credentials). The
   token is a GUID; an arbitrary string is rejected by the native SDK.

2. **Register the token with the SDK**, once per user, and confirm it was
   accepted:

   ```js
   await TelematicsSdk.setDeviceId('00000000-0000-0000-0000-000000000000');

   const deviceId = await TelematicsSdk.getDeviceId();
   const state = await TelematicsSdk.getDeviceIdRegistrationState();
   console.log(deviceId, state.status, state.checkedAtMillis);
   ```

3. **Get the permissions granted.** Nothing is recorded until every required
   permission and sensor is available. Show the wizard, then check the result
   rather than assuming it succeeded:

   ```js
   let granted = await TelematicsSdk.isAllRequiredPermissionsAndSensorsGranted();

   if (!granted) {
     await TelematicsSdk.showPermissionWizard();
     granted = await TelematicsSdk.isAllRequiredPermissionsAndSensorsGranted();
   }
   ```

   On Android this covers precise location, background location on Android
   10+, activity recognition, and battery-optimization exclusion. See
   [Permissions & Sensors](#permissions--sensors) for wizard customization,
   and [iOS permissions UI configuration](#ios-permissions-ui-configuration)
   for the iOS wizard.

4. **Enable the SDK**, only once permissions are granted:

   ```js
   if (granted) {
     await TelematicsSdk.setEnableSdk(true);
   }
   ```

   See [Enabling and disabling SDK](#enabling-and-disabling-sdk) and
   [Tracking](#tracking) for manual and persistent tracking modes.

Once that is done, the integration is live. Confirm it:

```js
console.log(await TelematicsSdk.isInitializedSdk());                     // true
console.log(await TelematicsSdk.isAllRequiredPermissionsAndSensorsGranted()); // true
console.log(await TelematicsSdk.isSdkEnabled());                         // true
console.log(await TelematicsSdk.isTracking());                           // true
```

With automatic tracking the SDK starts and stops trips on its own once the
device starts moving; recorded trips appear in your DataHub workspace after
they are uploaded. If trips are recorded but never arrive, the usual cause on
iOS is missing lifecycle forwarding, since the background upload completes in
`handleEventsForBackgroundURLSession`: see [Lifecycle
handlers](#lifecycle-handlers).

## AI agent integration skill

**We provide an AI agent skill that helps integrate Damoov TelematicsSDK into RN applications.** The skill can guide coding agents such as Claude Code, OpenAI Codex, and other AI coding tools through verified TelematicsSDK integration patterns, including dependency setup, lifecycle forwarding, tracking flows, tags, and migration away from deprecated APIs.

Skill repository: [Mobile-Telematics/telematics-sdk-skills](https://github.com/Mobile-Telematics/telematics-sdk-skills).

## Example app

---

To run a TelematicsSdkExample application make sure that you have Node.js LTS version installed or install it from the official Node.js [site](https://nodejs.org/uk/). Also, make sure that you correctly configured the development environment according to [React Native site](https://reactnative.dev/docs/environment-setup) instructions.

TelematicsSdkExample application is located in example directory

### Inside the project folder install dependencies

```sh
yarn
```

### To run an Android example

```sh
yarn example android

     -- or --

cd example
npx react-native run-android
```

### To run an iOS example

```sh
yarn example ios

     -- or --

cd example
npx react-native run-ios
```

## Installation

---

```sh
yarn add react-native-telematics
```

or:

```sh
npm install react-native-telematics
```

For iOS, install pods after adding the package:

```sh
cd ios
pod install
```

For Android, React Native autolinking connects the native module automatically. Rebuild the app after installing the package:

```sh
npx react-native run-android
```

If Metro was already running, restart it with cache reset:

```sh
npx react-native start --reset-cache
```

## Importing the library into your app

---

Import the default SDK instance from `react-native-telematics`. Named exports provide enums and event listener helpers:

```js
import { useEffect } from 'react';
import { Platform } from 'react-native';
import TelematicsSdk, {
  TrackingMode,
  addOnLocationChangedListener,
  addOnLowPowerModeListener,
  addOnRtldColectedData,
  addOnSpeedViolationListener,
  addOnTrackingStateChangedListener,
  addOnWrongAccuracyAuthorizationListener,
} from 'react-native-telematics';
```

Initialize the SDK once when your app starts, then set the virtual device id/token that you received from your backend or DataHub flow:

```js
export function App() {
  useEffect(() => {
    const subscriptions: Array<{ remove: () => void }> = [];

    const initTelematics = async () => {
      await TelematicsSdk.initializeSdk();

      const initialized = await TelematicsSdk.isInitializedSdk();
      if (!initialized) {
        return;
      }

      await TelematicsSdk.setDeviceId('YOUR_DEVICE_ID');

      const permissionsGranted = await TelematicsSdk.showPermissionWizard();

      if (permissionsGranted) {
        await TelematicsSdk.setEnableSdk(true);
        await TelematicsSdk.startManualTracking();
      }
    };

    initTelematics().catch(console.error);

    subscriptions.push(
      addOnLocationChangedListener(({ latitude, longitude }) => {
        console.log('Location changed:', latitude, longitude);
      })
    );

    subscriptions.push(
      addOnTrackingStateChangedListener((isTracking) => {
        console.log('Tracking state changed:', isTracking);
      })
    );

    subscriptions.push(
      addOnSpeedViolationListener((event) => {
        console.log('Speed violation:', event);
      })
    );

    if (Platform.OS === 'ios') {
      subscriptions.push(
        addOnLowPowerModeListener(({ enabled }) => {
          console.log('Low power mode:', enabled);
        })
      );

      subscriptions.push(
        addOnWrongAccuracyAuthorizationListener(() => {
          console.log('Wrong location accuracy authorization');
        })
      );

      subscriptions.push(
        addOnRtldColectedData(() => {
          console.log('RTLD data collected');
        })
      );
    }

    return () => {
      subscriptions.forEach((subscription) => subscription.remove());
    };
  }, []);

  return null;
}
```

Platform-specific listeners must only be registered on the matching platform. For example, `addOnLowPowerModeListener`, `addOnWrongAccuracyAuthorizationListener`, and `addOnRtldColectedData` are iOS-only.

## Getting started

---

### Initial app setup & credentials

---

For commercial use, you need create a developer workspace in [DataHub](https://userdatahub.com/user/registration) and get InstanceId and InstanceKey auth keys to work with our API.

### Android

---

The Android SDK keeps a foreground notification to comply with Android background execution requirements. You can customize the notification text and icons from your app resources.

Follow this way to configure it: [
Assets for Android apps](https://docs.damoov.com/docs/android-sdk-integration)

Add permissions in your project's AndroidManifest.xml:

```xml
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_WIFI_STATE" />
```

Remove from your app AndroidManifest.xml line:

```xml
    android:allowBackup="true"
```

Version 3.2.0 brings the Android SDK transitively through the React Native
plugin; do not add a separate `com.telematicssdk:tracking` dependency to the
host app. Complete the following checklist in the host app's Gradle files.
None of these settings are inherited from the SDK's own module, so every
consuming app has to add them itself -- except where noted, the [Expo config
plugin](#expo-config-plugin) adds each of them automatically during
`expo prebuild`, so Expo apps that use the plugin can skip doing this by hand.

1. **`compileSdk 37`.** `com.telematicssdk:tracking:4.2.0` declares
   `minCompileSdk=37`. React Native 0.88 and Expo SDK 58 already build on 37,
   so there is normally nothing to change. The module follows the app's
   `compileSdk`; `TelematicsSdk_compileSdkVersion` overrides it for this module
   alone, and the build stops with a clear error below 37. Keep `minSdk` at 24
   or higher.

2. **Telematics Maven repository**, in `android/app/build.gradle`.

   **3.2.0 pre-release:** `tracking:4.2.0` is not published yet and ships
   inside this package as a local Maven repository. Point the app at it:

   ```groovy
   repositories {
     maven {
       url = uri("${project(':react-native-telematics').projectDir}/maven")
       content { includeGroup("com.telematicssdk") }
     }
   }
   ```

   Once 4.2.0 is published this goes back to the public repository:

   ```groovy
   repositories {
     maven { url "https://s3.us-east-2.amazonaws.com/android.telematics.sdk.production/" }
   }
   ```

   If the host uses `RepositoriesMode.PREFER_SETTINGS` in
   `android/settings.gradle`, add the repository to
   `dependencyResolutionManagement.repositories` instead. Project paths are not
   available in `settings.gradle`, so point at the package folder directly:
   `maven { url = uri(file("../node_modules/react-native-telematics/android/maven")) }`.
   The Expo config plugin adds the repository to `app/build.gradle` for you.

3. **Kotlin: nothing to change.** `com.telematicssdk:tracking:4.2.0` brings
   `kotlin-stdlib` 2.3.x. The Kotlin 2.2 compiler that React Native 0.88 and
   Expo SDK 58 use reads it as is (a Kotlin compiler reads metadata one version
   ahead), so keep the template's Kotlin Gradle Plugin version; do not raise
   it or add `-Xskip-metadata-version-check`.

4. **Core library desugaring**, or the build fails with:

   ```
   Dependency 'com.telematicssdk:tracking:4.2.0' requires core library desugaring to be enabled for :app.
   ```

   ```groovy
   android {
       compileOptions {
           coreLibraryDesugaringEnabled true
       }
   }
   dependencies {
       coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
   }
   ```

   The Expo config plugin enables this for you.

5. **Packaging excludes for netty `META-INF` entries**, or the build fails
   with duplicate `META-INF` entries from the netty jars the SDK depends on
   (`io.netty:netty-codec`, `netty-transport`, `netty-buffer`,
   `netty-resolver`, etc.):

   ```groovy
   android {
       packaging {
           resources {
               excludes += [
                   'META-INF/INDEX.LIST',
                   'META-INF/io.netty.versions.properties',
                   'META-INF/versions/9/OSGI-INF/MANIFEST.MF'
               ]
           }
       }
   }
   ```

   The Expo config plugin adds these excludes for you.

6. **Initialize the SDK in `Application.onCreate()`.** The SDK's tracking
   service can be started by the system with no UI and no JS running: a sticky
   restart after the process was killed, a reboot, background trip detection.
   Calling `initializeSdk()` from JS alone is too late for that case, and the
   service then runs against an uninitialized SDK. Add one call right after
   `super.onCreate()` in `android/app/src/main/java/.../MainApplication.kt`:

   ```kotlin
   import com.reactnativetelematicssdk.TelematicsSdkInitializer

   override fun onCreate() {
     super.onCreate()
     TelematicsSdkInitializer.initialize(this)
     loadReactNative(this)
   }
   ```

   `initializeSdk()` from JS stays valid: it no longer initializes anything
   once this ran, and only registers the module's tags-processing callback.
   The Expo config plugin adds this call for you.

7. **R8 / ProGuard (minified release builds): nothing to add, normally.** The
   SDK's MQTT client (`hivemq-mqtt-client`) references optional netty modules
   and logging backends that are not part of the app and are never used. R8
   treats those references as errors, so a minified release build fails with
   `Missing classes detected while running R8` and a list of `io.netty.*`,
   `org.slf4j.*` and `org.apache.logging.log4j.*` classes. This package ships
   the matching `-dontwarn` rules as consumer rules
   ([android/consumer-rules.pro](android/consumer-rules.pro)), and Gradle
   applies them to the app automatically. This matters on Expo SDK 58 and newer,
   whose template enables `android.enableMinifyInReleaseBuilds` by default, and
   on any bare app with `minifyEnabled true`.

   Add them to `android/app/proguard-rules.pro` yourself only if your build
   does not apply library consumer rules (for example a custom R8 setup):

   ```proguard
   -dontwarn io.netty.channel.epoll.**
   -dontwarn io.netty.handler.codec.http.**
   -dontwarn io.netty.handler.proxy.**
   -dontwarn io.netty.internal.tcnative.**
   -dontwarn org.apache.log4j.**
   -dontwarn org.apache.logging.log4j.**
   -dontwarn org.slf4j.**
   -dontwarn org.eclipse.jetty.alpn.**
   -dontwarn org.eclipse.jetty.npn.**
   -dontwarn reactor.blockhound.**
   ```

   Verified on Expo SDK 58 with minification on: the release build succeeds,
   and the SDK starts, syncs heartbeats and fetches its configuration.

### iOS

---

Add permissions in your app's `ios/<App>/Info.plist`:

```xml
<key>UIBackgroundModes</key>
<array>
    <string>fetch</string>
    <string>location</string>
    <string>remote-notification</string>
</array>
<key>NSMotionUsageDescription</key>
<string>Please, provide permissions for this Demo</string>
<key>NSLocationWhenInUseUsageDescription</key>
<string>Please, provide permissions for this Demo</string>
<key>NSLocationAlwaysUsageDescription</key>
<string>Please, provide permissions for this Demo</string>
<key>NSLocationAlwaysAndWhenInUseUsageDescription</key>
<string>Please, provide permissions for this Demo</string>
```

In iOS 13 and later, adding a BGTaskSchedulerPermittedIdentifiers key to the Info.plist disables the application:performFetchWithCompletionHandler: and setMinimumBackgroundFetchInterval: methods.

```xml
<key>BGTaskSchedulerPermittedIdentifiers</key>
		<array>
    	<string>sdk.damoov.apprefreshtaskid</string>
    	<string>sdk.damoov.appprocessingtaskid</string>
		</array>
```

And run in your project ios folder:

```sh
pod install
```

#### iOS dependency manager notes (CocoaPods + Swift Package Manager)

> **3.2.0 pre-release: skip the manual SPM step below.** TelematicsSDK
> 7.3.0-rc13 ships inside this package as a vendored xcframework, and CocoaPods
> embeds it into the app on `pod install`. Keep `use_frameworks! :linkage =>
> :dynamic`, but do **not** add the `telematicsSDK-iOS-new-SPM` package to your
> app target: that would add a second, older copy of TelematicsSDK. If an
> earlier version of this package made you add it, remove it from the app
> project's **Package Dependencies**. The instructions below apply again once
> 7.3.0 is published.

This React Native wrapper uses **CocoaPods** for React Native iOS integration, but the native **TelematicsSDK** itself is pulled via **Swift Package Manager** (SPM) using React Native's `spm_dependency` support.

Because TelematicsSDK is a **dynamic framework**, and many apps call TelematicsSDK from both:

- the **React Native module** (this package), and
- the app's **AppDelegate / SceneDelegate** (native project code),

we recommend the following integration.

##### Option 1 (recommended): add TelematicsSDK via SPM to your app target

1. In your app `ios/Podfile`, enable dynamic frameworks:

- `use_frameworks! :linkage => :dynamic`

2. In Xcode, add the TelematicsSDK SPM package to your **app target**:

- Open your `.xcworkspace`
- Select the **app project** → **Package Dependencies** → **+**
- Add package URL: `https://github.com/Mobile-Telematics/telematicsSDK-iOS-new-SPM.git`
- Select product **TelematicsSDK**
- Set dependency rule to **Exact Version** and use version **7.2.0**
- Ensure it’s added to your **app target** (not only to Pods targets)

3. Verify TelematicsSDK is embedded:

- Target → **General** → **Frameworks, Libraries, and Embedded Content**
- `TelematicsSDK.framework` should be present and set to **Embed & Sign**

##### On Expo: no manual Xcode step needed

The steps above are for **bare React Native** projects, where `ios/` is
committed to your repo and edited by hand. On **Expo**, `expo prebuild`
regenerates `ios/<App>.xcodeproj/project.pbxproj` from scratch every time, so
a manual Xcode edit does not survive it.

The [Expo config plugin](#expo-config-plugin) does this step for you instead.
React Native's own `spm_dependency(...)` helper (see
`node_modules/react-native/scripts/cocoapods/spm.rb`) registers the Swift
package on the Pods project and attaches the product only to the CocoaPods
*pod* target, never to the *app* target, and CocoaPods'
`Pods-<App>-frameworks.sh` embed script only embeds pods, not Swift Package
products. Without the fix, `TelematicsSDK.framework` links but is never
copied into `<App>.app/Frameworks/`, and the app crashes at launch with:

```
Library not loaded: @rpath/TelematicsSDK.framework/TelematicsSDK
```

Verified: without the fix the app crashes at launch with that error; with it,
`TelematicsSDK.framework` is present in `<App>.app/Frameworks/` and loads. See
[Expo config plugin > What it does](#what-it-does) for the mechanism.

### Lifecycle handlers

Proper application lifecycle handling is extremely important for the TelematicsSdk. In order to use SDK you need to add lifecycle handlers to your application AppDelegate and Scene Delegate:

> **`RPEntry.initializeSDK()` must be the first SDK call, before any
> forward.** Omitting it does not degrade quietly: it crashes the app at
> launch. Verified twice on a simulator, `EXC_BREAKPOINT (SIGTRAP)` on the
> main thread, with this stack:
>
> ```
> libswiftCore.dylib  _assertionFailure(_:_:file:line:flags:)
> TelematicsSDK       static RPEntry.instance.getter + 100 (RPEntry.swift:48)
> ```
>
> Once from `AppDelegate.application(_:didFinishLaunchingWithOptions:)` and
> once from `SceneDelegate.sceneWillEnterForeground(_:)` -- any access to
> `RPEntry.instance` before `RPEntry.initializeSDK()` has run hits the same
> trap. Call `RPEntry.initializeSDK()` in
> `application(_:didFinishLaunchingWithOptions:)` before forwarding, exactly
> as shown below, and guard every other forward with
> `RPEntry.isInitialized()` as shown, so a forward that can run before launch
> finishes (or on a path that skipped initialization) returns instead of
> crashing.

##### App and Scene delegate methods

```swift
import TelematicsSDK


//AppDelegate
func application(_ application: UIApplication, didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]?) -> Bool {
    RPEntry.initializeSDK()
    RPEntry.instance.application(application, didFinishLaunchingWithOptions: launchOptions)
    return true
}

func application(_ application: UIApplication, handleEventsForBackgroundURLSession identifier: String, completionHandler: @escaping () -> Void) {
    guard RPEntry.isInitialized() else { return }
    RPEntry.instance.application(application, handleEventsForBackgroundURLSession: identifier, completionHandler: completionHandler)
}

func applicationDidReceiveMemoryWarning(_ application: UIApplication) {
    guard RPEntry.isInitialized() else { return }
    RPEntry.instance.applicationDidReceiveMemoryWarning(application)
}

func applicationWillTerminate(_ application: UIApplication) {
    guard RPEntry.isInitialized() else { return }
    RPEntry.instance.applicationWillTerminate(application)
}

func application(_ application: UIApplication, performFetchWithCompletionHandler completionHandler: @escaping (UIBackgroundFetchResult) -> Void) {
    guard RPEntry.isInitialized() else { return }
    RPEntry.instance.application(application) {
        completionHandler(.newData)
    }
}
```

Apps that are not scene-based would forward these from AppDelegate instead.
3.2.0 requires a scene-based app (see [iOS scene lifecycle](#ios-scene-lifecycle)),
so use the SceneDelegate methods below; this block is kept for reference:

```swift
func applicationDidEnterBackground(_ application: UIApplication) {
    guard RPEntry.isInitialized() else { return }
    RPEntry.instance.applicationDidEnterBackground(application)
}

func applicationWillEnterForeground(_ application: UIApplication) {
    guard RPEntry.isInitialized() else { return }
    RPEntry.instance.applicationWillEnterForeground(application)
}

func applicationDidBecomeActive(_ application: UIApplication) {
    guard RPEntry.isInitialized() else { return }
    RPEntry.instance.applicationDidBecomeActive(application)
}
```

Implement these in your SceneDelegate:

```swift
func sceneDidBecomeActive(_ scene: UIScene) {
    guard RPEntry.isInitialized() else { return }
    RPEntry.instance.sceneDidBecomeActive(scene)
}

func sceneWillEnterForeground(_ scene: UIScene) {
    guard RPEntry.isInitialized() else { return }
    RPEntry.instance.sceneWillEnterForeground(scene)
}

func sceneDidEnterBackground(_ scene: UIScene) {
    guard RPEntry.isInitialized() else { return }
    RPEntry.instance.sceneDidEnterBackground(scene)
}
```

## React Native wrapper usage

```js
import TelematicsSdk, {
  AccidentDetectionSensitivity,
  ApiLanguage,
  TrackingMode,
  addOnLowPowerModeListener,
  addOnLocationChangedListener,
  addOnTrackingStateChangedListener,
  addOnWrongAccuracyAuthorizationListener,
  addOnRtldColectedData,
  addOnSpeedViolationListener,
} from 'react-native-telematics';
```

### SDK initializing

On Android, `initializeSdk()` performs the actual SDK initialization; call it
before any other API.

On iOS, the authoritative initialization is native:
`RPEntry.initializeSDK()` in your AppDelegate's
`application(_:didFinishLaunchingWithOptions:)`, see [Lifecycle
handlers](#lifecycle-handlers). Calling `initializeSdk()` from JS also
initializes the SDK, as a safety net if that native call has not already
happened, but it does not remove the need for the AppDelegate call: the
lifecycle forwards run at launch, before any JS executes, so an app that
relies on the JS call alone still crashes at launch (see the warning in
[Lifecycle handlers](#lifecycle-handlers)).

```js
// Safety-net initialization on iOS; the authoritative call is
// RPEntry.initializeSDK() in AppDelegate. Performs real initialization on
// Android. Call it before any other API.
await TelematicsSdk.initializeSdk();
```

Every other bridge method rejects with error code `SDK_NOT_INITIALIZED` when
the SDK has not been initialized. Use `isInitializedSdk()` to check first:

```js
// Returns whether the native SDK is initialized
const initialized = await TelematicsSdk.isInitializedSdk();
```

### Device Id (virtual token)

```js
// Get current device id/token
const deviceId = await TelematicsSdk.getDeviceId();
```

```js
// Get the latest device id registration state and the time it was checked
const deviceIdRegistrationState =
  await TelematicsSdk.getDeviceIdRegistrationState();
console.log(
  deviceIdRegistrationState.status,
  deviceIdRegistrationState.checkedAtMillis
);
```

```js
// Set device id/token
await TelematicsSdk.setDeviceId('YOUR_DEVICE_ID');
```

### Logout

```js
// Performs a full logout and disable SDK
await TelematicsSdk.logout();
```

### Permissions & Sensors

```js
// Checks whether all required permissions and sensors are granted/available
const allGranted =
  await TelematicsSdk.isAllRequiredPermissionsAndSensorsGranted();
```

```js
// Shows the native permissions wizard with native default appearance and behaviour.
const isGranted = await TelematicsSdk.showPermissionWizard();
```

The wizard explains why the SDK needs permissions. Do not enable tracking until
`isAllRequiredPermissionsAndSensorsGranted()` returns `true`.

`showPermissionWizard()` resolves `true` only when all required permissions and
sensors are available. On Android, it requests precise location, background
location on Android 10+, activity recognition, and battery-optimization
exclusion. Check the final merged manifest if your application overrides
permissions; the plugin contributes the wizard activity and required SDK
declarations automatically.

To customize Android, pass options to `showPermissionWizard`. `themeMode`
controls the visual appearance; `blockEarlyExit` prevents dismissing the wizard
before completion, and `skipWizardPages` omits informational pages. Both
booleans default to `false`; `themeMode` defaults to `system`. Enable
`blockEarlyExit` only when the product must keep the user in the wizard. See the
[Android SDK integration guide](https://docs.damoov.com/docs/android-sdk-integration)
for Android integration and customization details.

```js
const isGranted = await TelematicsSdk.showPermissionWizard({
  themeMode: 'system',
  blockEarlyExit: false,
  skipWizardPages: false,
});
```

On iOS, keep `showPermissionWizard()` parameterless (or use the same
cross-platform call) and customize the wizard with
`configureIosPermissionWizard`. Configure the missing-permissions alert with
`configureIosMissingPermissionsAlert` and
`setIosMissingPermissionsAlertEnabled`.

> Migration note: the two-boolean permission-wizard API from releases before
> 3.1.0 was removed. Pass an options object instead.

### Trip metadata

Use trip metadata to associate trips with business entities, such as an order,
driver, vehicle, or shift.

#### Properties

Properties are a persistent flat key-value dictionary attached to trips.

Setting Properties replaces the whole dictionary. When tracking is active,
changing the dictionary ends the current trip and starts a new trip with the
updated Properties. Passing the same dictionary does not restart tracking.

Properties remain active for subsequent trips until they are replaced or
cleared. They are cleared automatically on logout or when the device ID changes.

**Set Properties**

Sets the whole Properties dictionary. If tracking is active and the dictionary
differs from the current one, the SDK completes the current trip and starts a
new trip with the updated Properties.

```js
await TelematicsSdk.setProperties({ policy: 'standard' });
```

**Get Properties**

Returns the current Properties dictionary. Use it to inspect the active metadata
or to update one entry before setting the complete replacement dictionary.

```js
const properties = await TelematicsSdk.getProperties();
```

**Clear Properties**

Removes all Properties. If tracking is active and Properties are not already
empty, the SDK completes the current trip and starts a new trip without
Properties.

```js
await TelematicsSdk.clearProperties();
```

Properties must contain from 1 to 20 entries. Keys and values must not be empty
and must not exceed 255 characters. Use `clearProperties()` to remove all
Properties.

#### Sub-units

Sub-units are a persistent flat key-value dictionary for analytical trip
classification, for example a driver, vehicle, or session.

Setting or clearing Sub-units does not restart active tracking. Changes made
while a trip is active are applied to the next trip. Sub-units remain active
until they are replaced or cleared, and are cleared automatically on logout or
when the device ID changes.

**Set Sub-units**

Sets the whole Sub-units dictionary. This method does not restart tracking.

```js
await TelematicsSdk.setSubUnits({ vehicle: 'fleet-42' });
```

**Get Sub-units**

Returns the current Sub-units dictionary. Use it to inspect the active metadata
or to update one entry before setting the complete replacement dictionary.

```js
const subUnits = await TelematicsSdk.getSubUnits();
```

**Clear Sub-units**

Removes all Sub-units. This method does not restart tracking.

```js
await TelematicsSdk.clearSubUnits();
```

Sub-units must contain from 1 to 5 entries. Keys and values must not be empty
and must not exceed 255 characters. Use `clearSubUnits()` to remove all
Sub-units.

### Activity log

Use Activity Log to attach business events to the current active trip without
stopping or splitting it, for example a delivery, checkpoint, or depot arrival.

Activity Log entries can be added only while tracking is active. Each trip
supports up to 100 entries. The `text` parameter is required and limited to
1,000 characters. The `data` dictionary is optional; pass an empty dictionary
when no additional metadata is needed.

**Add Activity Log**

```js
await TelematicsSdk.addActivityLog('Trip started manually', {
  tripId: '42',
});
```

When Properties change during tracking, the current trip is completed. Its
existing Activity Log entries remain attached to that completed trip; the new
trip starts with an empty Activity Log.

### iOS permissions UI configuration

The following iOS-only APIs configure the permissions UI introduced in native
SDK 7.2. The wizard guides the user through *Location While Using*, *Location
Always*, and *Motion & Fitness*. Always location, precise location, and Motion
& Fitness are required for reliable automatic trip detection.

Call the configuration methods before showing the wizard or starting a tracking
flow. Each configuration is partial: omitted fields retain native defaults.

```ts
import { Platform } from 'react-native';

if (Platform.OS === 'ios') {
  await TelematicsSdk.configureIosPermissionWizard({
    locationAlways: {
      title: 'Allow location access',
      body: 'Location access lets us record your trips.',
      primaryButtonTitle: 'Continue',
    },
    lightTheme: {
      primaryElementColor: '#0066CC',
      buttonTextColor: '#FFFFFF',
    },
  });

  await TelematicsSdk.configureIosMissingPermissionsAlert({
    title: 'Permissions needed',
    body: 'Enable Location and Motion & Fitness in Settings.',
    fixInSettingsButtonTitle: 'Open Settings',
    isBlocking: false,
  });
  await TelematicsSdk.setIosMissingPermissionsAlertEnabled(true);
}
```

`IosPermissionWizardPageConfiguration` customizes the `locationWhenInUse`,
`locationAlways`, and `motion` pages. `IosPermissionWizardStatusConfiguration`
customizes the status page, including the permission-state labels and Settings
action. `IosPermissionWizardTheme` accepts all colour fields in `#RRGGBB` or
`#AARRGGBB` format for `lightTheme` and `darkTheme`. For the full native visual
customization reference, see [iOS permission
wizard](https://docs.damoov.com/docs/new-permission-wizard-in-ios).

Use the missing-permissions alert when permissions are incomplete or later
revoked. Set `isBlocking` only when the user must resolve permissions before
continuing; otherwise they can dismiss it with the configured skip action.
Disable this alert when the app provides its own permission-remediation flow.

### Enabling and disabling SDK

```js
// Enable or disable SDK globally
await TelematicsSdk.setEnableSdk(true);
await TelematicsSdk.setEnableSdk(false);
```

```js
// Check SDK enabled status
const isEnabled = await TelematicsSdk.isSdkEnabled();
```

### Tracking

```js
// Start tracking
await TelematicsSdk.startManualTracking();
```

```js
// Start one persistent manual tracking session
// Configure the 5..600 minute interval before starting it.
await TelematicsSdk.setMaxPersistentTrackingInterval(120);
await TelematicsSdk.startTrackAsPersistent();
```

```js
// Stop tracking
await TelematicsSdk.stopManualTracking();
```

```js
// Check tracking state
const tracking = await TelematicsSdk.isTracking();
```

```js
// Set and get the maximum persistent tracking session duration, in minutes
await TelematicsSdk.setMaxPersistentTrackingInterval(120);
const maxPersistentInterval =
  await TelematicsSdk.getMaxPersistentTrackingInterval();
```

```js
// Use standard or persistent mode for SDK-started and manually-started tracking
await TelematicsSdk.setTrackingMode(TrackingMode.Persistent);
const trackingMode = await TelematicsSdk.getTrackingMode();
```

```js
// Get automatic and manual tracking availability states
const trackingState = await TelematicsSdk.getTrackingState();
console.log(
  trackingState.automaticTrackingStatus,
  trackingState.manualTrackingStatus
);
```

### Trips

```js
// Upload locally stored, unsent trips
await TelematicsSdk.uploadUnsentTrips();
```

```js
// Get number of unsent trips stored locally
const unsentTripCount = await TelematicsSdk.getUnsentTripCount();
```

### Heartbeats

```js
// Send custom heartbeat with an app-defined reason
await TelematicsSdk.sendCustomHeartbeats('RN_HEARTBEAT_TEST');
```

### Future Tags API (deprecated)

> Future Tags are deprecated on iOS and Android. They remain available for
> backwards compatibility; migrate new integrations to Properties APIs.

```js
// Add future tag
const addResult = await TelematicsSdk.addFutureTrackTag(
  'future_tag_name',
  'future_tag_source'
);
```

```js
// Get all future tags
const tagsResult = await TelematicsSdk.getFutureTrackTags();
```

```js
// Remove single future tag
const removeResult = await TelematicsSdk.removeFutureTrackTag(
  'future_tag_name',
  'future_tag_source'
);
```

```js
// Remove all future tags
const clearResult = await TelematicsSdk.removeAllFutureTrackTags();
```

### Accident detection

```js
// Enable or disable accident detection.
// No-op since TelematicsSDK 7.3.0 / tracking 4.2.0: accident detection comes
// from the server-side SDK configuration (see "SDK configuration" below).
await TelematicsSdk.setAccidentDetectionEnabled(true);
await TelematicsSdk.setAccidentDetectionEnabled(false);
```

```js
// Check accident detection status
const accidentsEnabled = await TelematicsSdk.isAccidentDetectionEnabled();
```

```js
// Set accident detection sensitivity
await TelematicsSdk.setAccidentDetectionSensitivity(
  AccidentDetectionSensitivity.Normal
);
await TelematicsSdk.setAccidentDetectionSensitivity(
  AccidentDetectionSensitivity.Sensitive
);
await TelematicsSdk.setAccidentDetectionSensitivity(
  AccidentDetectionSensitivity.Tough
);
```

### SDK configuration

The Damoov backend assigns each device a configuration that drives accident
detection, heartbeats, live tracking, live accident data and sensor sampling
rates. Real-time data, which replaces the removed `isRTLDEnabled()`, is
`liveTracking.enabled`. Requires TelematicsSDK 7.3.0+ on iOS and `tracking`
4.2.0+ on Android.

Real time channels (`liveTracking.channel`,
`accidents.liveAccidentsDataChannel`) are `SdkRealTimeChannel` objects
(`endpoint`, `port`, `imei`, `frqSec`, `topic`, `type`) or `null` until the
server sends a complete one. After a detected accident the SDK streams live
data through `accidents.liveAccidentsDataChannel` for
`accidents.liveAccidentsDataLimitSecs` seconds (240 by default) when
`accidents.liveAccidentsDataEnabled` is `true`; the app does not need to do
anything for it.

```js
import { SdkUserStatus } from 'react-native-telematics';

const configs = await TelematicsSdk.getSdkConfigs();
if (configs.user.status === SdkUserStatus.Active && configs.accidents.enabled) {
  // accident detection is on for this device
}

if (configs.liveTracking.enabled && configs.liveTracking.channel) {
  const { endpoint, port } = configs.liveTracking.channel;
}

// Ask the SDK to refetch it; read it again later with getSdkConfigs().
// Android resolves false if a refresh was already queued in the last minute.
const queued = await TelematicsSdk.refreshSdkConfig();

// Heartbeats bookkeeping
const heartbeats = await TelematicsSdk.getHeartbeatsCount();
const lastSync = await TelematicsSdk.getLastHeartbeatsSyncDate(); // epoch ms or null
```

### Speed violations

```js
// Configure speed limit monitoring
await TelematicsSdk.registerSpeedViolations({
  speedLimitKmH: 80,
  speedLimitTimeout: 10, // seconds
});
```

## Events (listeners)

> All listeners return a subscription with `.remove()`.

### Low Power Mode (iOS only)

```js
const lowPowerSub = addOnLowPowerModeListener(({ enabled }) => {
  console.log('Low power mode:', enabled);
});

// Don't forget to remove listener
lowPowerSub.remove();
```

### Location changed (cross-platform)

```js
const locationSub = addOnLocationChangedListener(({ latitude, longitude }) => {
  console.log('Location:', latitude, longitude);
});

// Don't forget to remove listener
locationSub.remove();
```

### Tracking state changed (cross-platform)

```js
const trackingSub = addOnTrackingStateChangedListener((state) => {
  console.log('Tracking state:', state);
});

// Don't forget to remove listener
trackingSub.remove();
```

### Speed violation (cross-platform)

```js
const speedSub = addOnSpeedViolationListener((event) => {
  console.log('Speed violation:', event);
});

// Don't forget to remove listener
speedSub.remove();
```

### Wrong accuracy authorization (iOS only)

```js
const wrongAccuracySub = addOnWrongAccuracyAuthorizationListener(() => {
  console.log('Wrong accuracy authorization (iOS)');
});

// Don't forget to remove listener
wrongAccuracySub.remove();
```

### RTLD data collected (iOS only)

```js
const rtldCollectedSub = addOnRtldColectedData(() => {
  console.log('RTLD data collected (iOS)');
});

// Don't forget to remove listener
rtldCollectedSub.remove();
```

## Platform specific

### iOS specific

```js
// Get / set API language (iOS only)
const apiLanguage = await TelematicsSdk.getApiLanguage();
await TelematicsSdk.setApiLanguage(ApiLanguage.english);
```

```js
// Automatic trip start (iOS only, SDK 7.3.0+)
await TelematicsSdk.setIosAutoStartEnabled(false);
const autoStart = await TelematicsSdk.isIosAutoStartEnabled();
```

```js
// Deprecated (iOS only): aggressive heartbeat mode. Deprecated in SDK 7.3.0
// without a replacement; the mode now comes from getSdkConfigs().heartbeats.
const aggressive = await TelematicsSdk.isAggressiveHeartbeats();
await TelematicsSdk.setAggressiveHeartbeats(true);
```

```js
// Deprecated (iOS only): use setIosAutoStartEnabled / isIosAutoStartEnabled.
// setDisableTracking(true) turns automatic start off AND stops the active trip.
await TelematicsSdk.setDisableTracking(true);
const isDisabled = await TelematicsSdk.isDisableTracking();
```

```js
// Wrong accuracy state (iOS only)
const wrongAccuracyState = await TelematicsSdk.isWrongAccuracyState();
```

```js
// Request iOS permissions (iOS only)
await TelematicsSdk.requestIOSLocationAlwaysPermission();
await TelematicsSdk.requestIOSMotionPermission();
```

### Android specific

```js
// Configure SDK autostart (Android only)
await TelematicsSdk.setAndroidAutoStartEnabled({
  enable: true,
  permanent: true,
});
const autoStartEnabled = await TelematicsSdk.isAndroidAutoStartEnabled();
```

## Expo config plugin

Version 3.2.0 ships a config plugin so Expo projects using [Continuous Native
Generation](https://docs.expo.dev/workflow/continuous-native-generation/)
(`expo prebuild`) get a working integration without hand-editing the
generated `ios`/`android` directories. It automates everything described
above under "Getting started" and "Lifecycle handlers": every edit below
survives `expo prebuild` and `expo prebuild --clean`.

Add it to `app.json` / `app.config.js`:

```json
{
  "expo": {
    "plugins": [
      [
        "react-native-telematics",
        {
          "motionUsageDescription": "This app uses motion data to automatically detect trips.",
          "locationWhenInUseUsageDescription": "This app uses your location to detect and record trips.",
          "locationAlwaysAndWhenInUseUsageDescription": "This app uses your location in the background to detect and record trips, even when the app is closed.",
          "skipInfoPlistPermissions": false
        }
      ]
    ]
  }
}
```

All options are optional; the values above are the plugin's own defaults.

| Option | Type | Default | Purpose |
|---|---|---|---|
| `motionUsageDescription` | `string` | see above | `NSMotionUsageDescription` |
| `locationWhenInUseUsageDescription` | `string` | see above | `NSLocationWhenInUseUsageDescription` |
| `locationAlwaysAndWhenInUseUsageDescription` | `string` | see above | `NSLocationAlwaysAndWhenInUseUsageDescription` |
| `skipInfoPlistPermissions` | `boolean` | `false` | Skips adding the three usage description keys above, for apps that already manage Info.plist permission strings elsewhere (for example via another config plugin). `UIBackgroundModes` and `BGTaskSchedulerPermittedIdentifiers` are still added either way, since those aren't user-facing permission strings. |

The plugin requires Expo SDK 58 or newer and `@expo/config-plugins`, which
every Expo project already has as a transitive dependency of `expo` itself;
nothing extra to install in the common case.

### What it does

**iOS**

- **AppDelegate**: adds `import TelematicsSDK`, calls `RPEntry.initializeSDK()`
  and forwards to `RPEntry.instance` inside
  `application(_:didFinishLaunchingWithOptions:)`, and adds the
  `handleEventsForBackgroundURLSession` / `applicationDidReceiveMemoryWarning`
  / `applicationWillTerminate` / `performFetchWithCompletionHandler` forwards.
- **SceneDelegate**: adds the `sceneDidBecomeActive` /
  `sceneWillEnterForeground` / `sceneDidEnterBackground` forwards. iOS does not
  call the app-level equivalents on scene-based apps. A project that is not
  scene-based (no `SceneDelegate.swift`, no `UIApplicationSceneManifest`) fails
  prebuild with an explanation; see [iOS scene lifecycle](#ios-scene-lifecycle).
- **Info.plist**: merges `UIBackgroundModes` (`fetch`, `location`,
  `remote-notification`) and `BGTaskSchedulerPermittedIdentifiers`
  (`sdk.damoov.apprefreshtaskid`, `sdk.damoov.appprocessingtaskid`) into
  whatever arrays are already there, and adds the three usage description
  keys unless one is already set or `skipInfoPlistPermissions` is true.
  Existing values are never overwritten.
- **Podfile**: ensures dynamic linkage (`use_frameworks! :linkage =>
  :dynamic`), required because TelematicsSDK is a dynamic framework pulled in
  via SPM (see "iOS dependency manager notes" above). On the modern Expo
  Podfile template this is done through `ios.useFrameworks` in
  `Podfile.properties.json` rather than editing the Podfile itself, so it
  can't conflict with another plugin's edits to that file.
- **Swift Package Manager app-target fix** (switched off in the 3.2.0
  pre-release, which vendors the SDK instead; see the note in [iOS dependency
  manager notes](#ios-dependency-manager-notes-cocoapods--swift-package-manager)): adds the TelematicsSDK Swift
  Package product (exact version `7.2.0`) to the application target itself,
  not just the CocoaPods pod target, via a `post_install` hook injected into
  the generated Podfile (marked `@react-native-telematics-sdk
  spm-app-target-fix`, and idempotent). This is the Expo equivalent of the
  manual Xcode step described in [iOS dependency manager
  notes](#ios-dependency-manager-notes-cocoapods--swift-package-manager); see
  that section for why it is needed and the crash it avoids.

**Android**

- `MainApplication`: adds `TelematicsSdkInitializer.initialize(this)` right
  after `super.onCreate()` (see Android step 6 under "Getting started").
- `android/gradle.properties` / `android/build.gradle`: raises
  `compileSdk` to 37 only if the app pins a lower value (Expo SDK 58 already
  resolves 37). Kotlin is left alone; see the Kotlin step under "Getting
  started > Android".
- `android/app/build.gradle`: adds the Telematics Maven repository (in the
  3.2.0 pre-release the local one shipped in the package, `android/maven`), core
  library desugaring (`compileOptions { coreLibraryDesugaringEnabled true }`
  plus the `coreLibraryDesugaring` dependency), and the netty `META-INF`
  packaging excludes -- see "Android" under "Getting started" above for why
  each of these is required.

### iOS scene lifecycle

An app built with the iOS 27 SDK (Xcode 27) must adopt the UIScene life
cycle, or UIKit terminates it at launch inside
`__UIApplicationEvaluateRuntimeIssueForNoSceneLifecycleAdoption`. Apple
describes the requirement in [TN3187: Migrating to the UIKit scene-based life
cycle](https://developer.apple.com/documentation/technotes/tn3187-migrating-to-the-uikit-scene-based-life-cycle).
Because TelematicsSDK 7.3.0 is built with Xcode 27, every app using it is
built with Xcode 27 too, so 3.2.0 requires a scene-based app:

| Project | Scene support | What to do |
| --- | --- | --- |
| Expo SDK 58 and newer | `expo prebuild` generates `SceneDelegate.swift` and the scene manifest. | Nothing; the plugin adds the scene forwards. |
| Expo SDK 57 and older | Not scene-based by default. | Not supported; upgrade to Expo SDK 58. The plugin stops prebuild with an explanation. |
| Bare React Native 0.88+ | The template ships `SceneDelegate.swift`. | Add the forwards from [Lifecycle handlers](#lifecycle-handlers). |

### Remote builds (EAS and other hosted CI)

Nothing extra is needed: an Expo app using this plugin builds on a hosted worker
with the same Android SDK components a stock Expo SDK 58 app needs. Android SDK
Platform 37 (`compileSdk 37`) is on the stable channel. The plugin's Gradle
footprint is the Telematics Maven repository, core library desugaring and the
netty packaging excludes.

In the 3.2.0 pre-release the SDK comes from the local Maven repository inside
the package, so the worker needs no access to the Telematics Maven repository.
Once 4.2.0 is published it will again need `s3.us-east-2.amazonaws.com`.

### Notes and limitations

- Every edit is idempotent and non-destructive: re-running `expo prebuild` (with
  or without `--clean`) does not duplicate imports, methods, or array
  entries, and existing user values are merged into, never replaced.
- The plugin only understands the standard Swift AppDelegate/SceneDelegate
  template and Groovy `build.gradle` files that current Expo/React Native
  projects generate. If your project's AppDelegate, SceneDelegate, or
  `build.gradle`/`build.gradle.kts` has an unrecognized shape (for example a
  Kotlin DSL Gradle file, or an Objective-C AppDelegate), the plugin throws a
  descriptive error naming the file and what it expected, instead of silently
  producing a broken project -- follow the manual steps in "Getting started"
  and "Lifecycle handlers" above for that file.
