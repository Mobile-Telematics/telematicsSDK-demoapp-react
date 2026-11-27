const { createRunOncePlugin } = require('@expo/config-plugins');

const withTelematicsAppDelegate = require('./ios/withAppDelegate');
const withTelematicsSceneDelegate = require('./ios/withSceneDelegate');
const withTelematicsInfoPlist = require('./ios/withInfoPlist');
const withTelematicsPodfile = require('./ios/withPodfile');
// TEMPORARY (pre-release 3.2.0): TelematicsSDK 7.3.0-rc13 ships vendored in
// ios/Frameworks, and CocoaPods embeds it like any other pod framework, so the
// SPM app-target fix must NOT run: it would attach the remote 7.2.0 package to
// the app target and the bundle would end up with two TelematicsSDK copies.
// Restore this require and the call below once the podspec is back on
// spm_dependency with the released 7.3.0.
// const withTelematicsPodfileSpmAppTarget = require('./ios/withPodfileSpmAppTarget');
const withTelematicsGradleProperties = require('./android/withGradleProperties');
const withTelematicsProjectBuildGradle = require('./android/withProjectBuildGradle');
const withTelematicsAppBuildGradle = require('./android/withAppBuildGradle');
const withTelematicsMainApplication = require('./android/withMainApplication');

const pkg = require('../package.json');
const { MIN_EXPO_SDK } = require('./constants');

/**
 * Fails fast on Expo SDKs older than MIN_EXPO_SDK (58). Older templates are
 * not scene-based on iOS (Xcode 27 apps must adopt UIScene or iOS terminates
 * them at launch) and build Android on AGP 8, which the native SDK's
 * dependencies are outgrowing. `config.sdkVersion` is filled in from the
 * installed `expo` package; when it is absent nothing is checked.
 */
function assertSupportedExpoSdk(config) {
  const major = parseInt(String(config.sdkVersion || '').split('.')[0], 10);
  if (Number.isInteger(major) && major < MIN_EXPO_SDK) {
    throw new Error(
      `[react-native-telematics] ${pkg.name} ${pkg.version} requires Expo SDK ${MIN_EXPO_SDK} or newer ` +
        `(React Native 0.88+), but this project uses Expo SDK ${config.sdkVersion}. ` +
        'Expo SDK 58 is the first with a scene-based iOS template, which apps built with Xcode 27 ' +
        'need to launch on iOS 27, and with Android Gradle Plugin 9. See README "Version compatibility".'
    );
  }
}

/**
 * Expo config plugin for react-native-telematics.
 *
 * Wires up everything the README's "Getting started" / "Lifecycle handlers"
 * sections otherwise ask integrators to hand-edit into native projects, so it
 * survives `expo prebuild` / `expo prebuild --clean`:
 *
 * iOS:
 *  - AppDelegate: `import TelematicsSDK`, SDK init in
 *    `application(_:didFinishLaunchingWithOptions:)`, and the
 *    application-level forwards (background URL session, memory warning,
 *    will-terminate, background fetch).
 *  - SceneDelegate: the three scene lifecycle forwards. The project must be
 *    scene-based (Expo SDK 58+); otherwise prebuild fails with an explanation.
 *  - Info.plist: UIBackgroundModes, BGTaskSchedulerPermittedIdentifiers, and
 *    (unless skipped) the three usage description strings.
 *  - Podfile: `use_frameworks! :linkage => :dynamic`. (With the SPM build of
 *    the SDK there is also a `post_install` hook that attaches the
 *    TelematicsSDK Swift package product to the app target, see
 *    plugin/ios/withPodfileSpmAppTarget.js; it is switched off while the
 *    pre-release ships the SDK as a vendored xcframework.)
 *
 * Android:
 *  - MainApplication: `TelematicsSdkInitializer.initialize(this)` right after
 *    `super.onCreate()`, so the SDK is initialized on every process start,
 *    including ones where the system starts the tracking service with no JS.
 *  - gradle.properties / root build.gradle: compileSdk at least 37 when an
 *    app pins a lower value (Expo SDK 58 already uses 37).
 *  - app/build.gradle: the Telematics Maven repository (the local one in
 *    android/maven during the 3.2.0 pre-release), core library
 *    desugaring, and the netty packaging excludes.
 *
 * Every mod is idempotent (guarded by checking for its own marker before
 * writing) and non-destructive (existing user values are merged into, never
 * replaced). See plugin/README references inline in each mod for the
 * specific guard used.
 *
 * @param {import('@expo/config-plugins').ExpoConfig} config
 * @param {object} [options]
 * @param {string} [options.motionUsageDescription] Overrides NSMotionUsageDescription.
 * @param {string} [options.locationWhenInUseUsageDescription] Overrides NSLocationWhenInUseUsageDescription.
 * @param {string} [options.locationAlwaysAndWhenInUseUsageDescription] Overrides NSLocationAlwaysAndWhenInUseUsageDescription.
 * @param {boolean} [options.skipInfoPlistPermissions] Set true to skip adding the three usage
 *   description keys above, for apps that already manage Info.plist permission strings elsewhere.
 *   UIBackgroundModes and BGTaskSchedulerPermittedIdentifiers are still added either way, since
 *   those are not user-facing permission strings.
 */
function withTelematicsSDK(config, options = {}) {
  assertSupportedExpoSdk(config);

  config = withTelematicsAppDelegate(config);
  config = withTelematicsSceneDelegate(config);
  config = withTelematicsInfoPlist(config, options);
  config = withTelematicsPodfile(config);
  // config = withTelematicsPodfileSpmAppTarget(config); // TEMPORARY, see require above

  config = withTelematicsGradleProperties(config);
  config = withTelematicsProjectBuildGradle(config);
  config = withTelematicsAppBuildGradle(config);
  config = withTelematicsMainApplication(config);

  return config;
}

module.exports = createRunOncePlugin(withTelematicsSDK, pkg.name, pkg.version);
