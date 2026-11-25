const fs = require('fs');
const { withDangerousMod } = require('@expo/config-plugins');
const {
  usesSceneDelegate,
  findSceneDelegatePath,
} = require('./sceneDetection');
const {
  ensureImport,
  insertBeforeClassClosingBrace,
  detectInheritedBaseClass,
  buildForwardMethod,
} = require('./swiftMerge');

const SCENE_ACTIVE_MARKER = 'RPEntry.instance.sceneDidBecomeActive(scene)';
const SCENE_FOREGROUND_MARKER =
  'RPEntry.instance.sceneWillEnterForeground(scene)';
const SCENE_BACKGROUND_MARKER =
  'RPEntry.instance.sceneDidEnterBackground(scene)';

/**
 * Forwards `sceneDidBecomeActive` / `sceneWillEnterForeground` /
 * `sceneDidEnterBackground` on SceneDelegate, for scene-based projects only.
 *
 * `withAppDelegate` cannot reach SceneDelegate.swift (it is a different file,
 * and Expo config-plugins has no dedicated SceneDelegate mod), so this uses
 * `withDangerousMod` to read/write it directly. Non-scene-based projects are
 * not supported and fail with an explanation (Expo SDK 58+ is scene-based).
 */
function withTelematicsSceneDelegate(config) {
  return withDangerousMod(config, [
    'ios',
    (config) => {
      const platformProjectRoot = config.modRequest.platformProjectRoot;

      if (!usesSceneDelegate(platformProjectRoot)) {
        throw new Error(
          '[react-native-telematics] This iOS project is not scene-based (no SceneDelegate.swift and ' +
            'no UIApplicationSceneManifest in Info.plist). react-native-telematics requires the UIScene ' +
            'life cycle: apps built with Xcode 27 (iOS 27 SDK) must adopt it or iOS terminates them at ' +
            'launch, and the SDK takes its lifecycle callbacks from SceneDelegate. Expo SDK 58 and newer ' +
            'generate a scene-based project; upgrade to Expo SDK 58+. See README "iOS scene lifecycle".'
        );
      }

      const sceneDelegatePath = findSceneDelegatePath(platformProjectRoot);
      if (!sceneDelegatePath) {
        // Info.plist declares a scene manifest but there is no SceneDelegate.swift
        // to inject into, e.g. a project that relies on a framework-provided scene
        // delegate. Falling back to the AppDelegate-level forwards would be worse
        // than failing: iOS does not call those on a scene-based app, so tracking
        // would degrade silently with nothing to point at.
        throw new Error(
          '[react-native-telematics] This project declares UIApplicationSceneManifest in ' +
            'Info.plist, but no SceneDelegate.swift was found to add the scene lifecycle forwards to. ' +
            'The SDK needs sceneDidBecomeActive / sceneWillEnterForeground / sceneDidEnterBackground, ' +
            'and iOS does not deliver the app-level equivalents once an app is scene-based, so they ' +
            'cannot be used instead.\n\n' +
            'Add a SceneDelegate.swift next to AppDelegate.swift and point UISceneDelegateClassName ' +
            'at it. Expo SDK 58 and newer generate one with expo prebuild; see the README section ' +
            'on the iOS scene lifecycle.'
        );
      }

      let contents = fs.readFileSync(sceneDelegatePath, 'utf8');
      contents = ensureImport(contents, 'TelematicsSDK');

      // Same detection as withAppDelegate.js: the standard Expo/RN template is
      // `class SceneDelegate: UIResponder, UIWindowSceneDelegate`, where these
      // are bare protocol requirements (plain `func`, no `super`). A project
      // whose SceneDelegate instead inherits from a named base class that
      // already implements them would need `override func` + `super`, exactly
      // like AppDelegate's ExpoAppDelegate/RCTAppDelegate case -- handle it the
      // same way even though no such base class is known to ship today.
      const baseClassInfo = detectInheritedBaseClass(contents, 'SceneDelegate');
      const inherits = Boolean(
        baseClassInfo && baseClassInfo.inheritsImplementations
      );

      const methodsToInject = [];

      if (!contents.includes(SCENE_ACTIVE_MARKER)) {
        methodsToInject.push(
          buildForwardMethod(
            inherits,
            'sceneDidBecomeActive(_ scene: UIScene)',
            'sceneDidBecomeActive(scene)',
            'sceneDidBecomeActive(scene)'
          )
        );
      }

      if (!contents.includes(SCENE_FOREGROUND_MARKER)) {
        methodsToInject.push(
          buildForwardMethod(
            inherits,
            'sceneWillEnterForeground(_ scene: UIScene)',
            'sceneWillEnterForeground(scene)',
            'sceneWillEnterForeground(scene)'
          )
        );
      }

      if (!contents.includes(SCENE_BACKGROUND_MARKER)) {
        methodsToInject.push(
          buildForwardMethod(
            inherits,
            'sceneDidEnterBackground(_ scene: UIScene)',
            'sceneDidEnterBackground(scene)',
            'sceneDidEnterBackground(scene)'
          )
        );
      }

      if (methodsToInject.length > 0) {
        contents = insertBeforeClassClosingBrace(
          contents,
          'SceneDelegate',
          methodsToInject.join('')
        );
      }

      fs.writeFileSync(sceneDelegatePath, contents);
      return config;
    },
  ]);
}

module.exports = withTelematicsSceneDelegate;
