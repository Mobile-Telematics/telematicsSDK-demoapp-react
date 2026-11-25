/**
 * Shared constants for the react-native-telematics Expo config plugin.
 *
 * These mirror the native SDK versions and required toolchain values documented
 * in the README ("Getting started" / "Lifecycle handlers" sections). They must
 * stay in lockstep with android/build.gradle, ios/TelematicsSdk.swift and
 * react-native-telematics-sdk.podspec, which are owned outside this plugin.
 */
module.exports = {
  // com.telematicssdk:tracking:4.2.0 declares minCompileSdk=37 in its AAR
  // metadata, and React Native 0.88 (the minimum this package supports) and
  // Expo SDK 58 build on compileSdk 37 by default. The plugin only raises a
  // lower explicit value.
  MIN_COMPILE_SDK: 37,

  // Oldest Expo SDK this package supports. Expo SDK 58 is the first with
  // React Native 0.88, a UIScene-based iOS template and AGP 9 on Android.
  MIN_EXPO_SDK: 58,

  // com.telematicssdk:tracking:4.2.0 fails the build unless the HOST app enables
  // core library desugaring: the requirement is not inherited from the library
  // module, so every consuming app has to opt in itself.
  DESUGAR_JDK_LIBS: 'com.android.tools:desugar_jdk_libs:2.1.5',

  // The Telematics SDK pulls in netty, whose META-INF entries collide during
  // packaging in the host app. Same story as desugaring: the library module's
  // own packaging block does not apply to the app.
  PACKAGING_EXCLUDES: [
    'META-INF/INDEX.LIST',
    'META-INF/io.netty.versions.properties',
    'META-INF/versions/9/OSGI-INF/MANIFEST.MF',
  ],

  // Maven repository that hosts com.telematicssdk:tracking.
  MAVEN_URL:
    'https://s3.us-east-2.amazonaws.com/android.telematics.sdk.production/',

  // TEMPORARY (pre-release 3.2.0): com.telematicssdk:tracking:4.2.0 is not on
  // MAVEN_URL yet; the package ships it as a local Maven repository in
  // android/maven, resolved through the autolinked module's project dir.
  // Restore MAVEN_URL in withAppBuildGradle once 4.2.0 is published.
  LOCAL_MAVEN_REPO_URL:
    'uri("${project(\':react-native-telematics\').projectDir}/maven")',

  // BGTaskScheduler identifiers required by the iOS SDK for background refresh/processing.
  BG_TASK_IDENTIFIERS: [
    'sdk.damoov.apprefreshtaskid',
    'sdk.damoov.appprocessingtaskid',
  ],

  DEFAULT_MOTION_USAGE_DESCRIPTION:
    'This app uses motion data to automatically detect trips.',
  DEFAULT_LOCATION_WHEN_IN_USE_USAGE_DESCRIPTION:
    'This app uses your location to detect and record trips.',
  DEFAULT_LOCATION_ALWAYS_AND_WHEN_IN_USE_USAGE_DESCRIPTION:
    'This app uses your location in the background to detect and record trips, even when the app is closed.',
};
