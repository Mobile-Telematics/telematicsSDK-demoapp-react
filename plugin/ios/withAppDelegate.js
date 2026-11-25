const { withAppDelegate } = require('@expo/config-plugins');
const { usesSceneDelegate } = require('./sceneDetection');
const {
  ensureImport,
  insertAfterMethodOpeningBrace,
  insertBeforeClassClosingBrace,
  detectInheritedBaseClass,
  buildForwardMethod,
} = require('./swiftMerge');

// Idempotency markers. Each is the exact string this plugin injects for that
// piece, so a second `expo prebuild` run can detect it already ran and skip.
const INIT_MARKER = 'RPEntry.initializeSDK()';
const HANDLE_BG_SESSION_MARKER =
  'RPEntry.instance.application(application, handleEventsForBackgroundURLSession:';
const MEMORY_WARNING_MARKER =
  'RPEntry.instance.applicationDidReceiveMemoryWarning(application)';
const WILL_TERMINATE_MARKER =
  'RPEntry.instance.applicationWillTerminate(application)';
const PERFORM_FETCH_MARKER = 'RPEntry.instance.application(application) {';

// Matches `func application(_ application: UIApplication, didFinishLaunchingWithOptions ...) -> Bool {`
// across the single- or multi-line signatures Expo/RN templates use, ending on
// the method's opening brace so the caller can insert right after it.
const DID_FINISH_LAUNCHING_REGEX =
  /func\s+application\s*\(\s*_\s*application\s*:\s*UIApplication\s*,\s*didFinishLaunchingWithOptions[\s\S]*?\)\s*(?:->\s*Bool\s*)?\{/;

/**
 * Adds `import TelematicsSDK`, initializes the SDK in
 * `application(_:didFinishLaunchingWithOptions:)`, and forwards the
 * AppDelegate-level lifecycle methods (background URL session, memory
 * warning, will-terminate, background fetch).
 *
 * The active/foreground/background forwards live on SceneDelegate (see
 * ./withSceneDelegate.js): the package requires a scene-based project (Expo
 * SDK 58+), and iOS does not call the app-level equivalents on one. A project
 * that is not scene-based fails prebuild with an explanation.
 */
function withTelematicsAppDelegate(config) {
  return withAppDelegate(config, (config) => {
    if (config.modResults.language !== 'swift') {
      throw new Error(
        '[react-native-telematics] Expected a Swift AppDelegate (config.modResults.language === "swift"), ' +
          `but found "${config.modResults.language}". This config plugin only supports the Swift AppDelegate ` +
          'template used by modern Expo/React Native projects. If your project uses an Objective-C AppDelegate, ' +
          'integrate the Telematics SDK manually instead (see README "Lifecycle handlers").'
      );
    }

    let contents = config.modResults.contents;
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

    contents = ensureImport(contents, 'TelematicsSDK');

    if (!contents.includes(INIT_MARKER)) {
      const initSnippet =
        '\n    // react-native-telematics: initialize SDK\n' +
        '    RPEntry.initializeSDK()\n' +
        '    RPEntry.instance.application(application, didFinishLaunchingWithOptions: launchOptions)\n';
      contents = insertAfterMethodOpeningBrace(
        contents,
        DID_FINISH_LAUNCHING_REGEX,
        initSnippet,
        'AppDelegate.swift',
        'application(_:didFinishLaunchingWithOptions:)'
      );
    }

    // Whether `class AppDelegate: <Base>, ...` inherits real
    // UIApplicationDelegate implementations (Expo's `ExpoAppDelegate`, RN's
    // `RCTAppDelegate`/`EXAppDelegateWrapper`, ...) as opposed to the bare
    // `UIResponder` RN template, where these are just protocol requirements.
    // `insertBeforeClassClosingBrace` below throws the "could not find
    // class" error if the class itself can't be located, so a `null` here
    // (falls back to `false`) is safe -- these generated strings never get used.
    const baseClassInfo = detectInheritedBaseClass(contents, 'AppDelegate');
    const inherits = Boolean(
      baseClassInfo && baseClassInfo.inheritsImplementations
    );

    const methodsToInject = [];

    if (!contents.includes(HANDLE_BG_SESSION_MARKER)) {
      methodsToInject.push(
        inherits
          ? `
  override func application(_ application: UIApplication, handleEventsForBackgroundURLSession identifier: String, completionHandler: @escaping () -> Void) {
    var pending = 2
    let done = {
      pending -= 1
      if pending == 0 { completionHandler() }
    }
    super.application(application, handleEventsForBackgroundURLSession: identifier, completionHandler: done)
    guard RPEntry.isInitialized() else { done(); return }
    RPEntry.instance.application(application, handleEventsForBackgroundURLSession: identifier, completionHandler: done)
  }
`
          : `
  func application(_ application: UIApplication, handleEventsForBackgroundURLSession identifier: String, completionHandler: @escaping () -> Void) {
    guard RPEntry.isInitialized() else { return }
    RPEntry.instance.application(application, handleEventsForBackgroundURLSession: identifier, completionHandler: completionHandler)
  }
`
      );
    }

    if (!contents.includes(MEMORY_WARNING_MARKER)) {
      methodsToInject.push(
        buildForwardMethod(
          inherits,
          'applicationDidReceiveMemoryWarning(_ application: UIApplication)',
          'applicationDidReceiveMemoryWarning(application)',
          'applicationDidReceiveMemoryWarning(application)'
        )
      );
    }

    if (!contents.includes(WILL_TERMINATE_MARKER)) {
      methodsToInject.push(
        buildForwardMethod(
          inherits,
          'applicationWillTerminate(_ application: UIApplication)',
          'applicationWillTerminate(application)',
          'applicationWillTerminate(application)'
        )
      );
    }

    if (!contents.includes(PERFORM_FETCH_MARKER)) {
      methodsToInject.push(
        inherits
          ? `
  override func application(_ application: UIApplication, performFetchWithCompletionHandler completionHandler: @escaping (UIBackgroundFetchResult) -> Void) {
    var pending = 2
    var combinedResult: UIBackgroundFetchResult = .noData
    let done = { (result: UIBackgroundFetchResult) in
      if result == .newData || (result == .failed && combinedResult == .noData) {
        combinedResult = result
      }
      pending -= 1
      if pending == 0 { completionHandler(combinedResult) }
    }
    super.application(application, performFetchWithCompletionHandler: done)
    guard RPEntry.isInitialized() else { done(.noData); return }
    RPEntry.instance.application(application) {
      done(.newData)
    }
  }
`
          : `
  func application(_ application: UIApplication, performFetchWithCompletionHandler completionHandler: @escaping (UIBackgroundFetchResult) -> Void) {
    guard RPEntry.isInitialized() else { return }
    RPEntry.instance.application(application) {
      completionHandler(.newData)
    }
  }
`
      );
    }

    if (methodsToInject.length > 0) {
      contents = insertBeforeClassClosingBrace(
        contents,
        'AppDelegate',
        methodsToInject.join('')
      );
    }

    config.modResults.contents = contents;
    return config;
  });
}

module.exports = withTelematicsAppDelegate;
