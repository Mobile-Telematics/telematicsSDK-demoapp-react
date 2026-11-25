const { withProjectBuildGradle } = require('@expo/config-plugins');
const { MIN_COMPILE_SDK } = require('../constants');

const COMPILE_SDK_REGEX = /(compileSdkVersion|compileSdk)(\s*=\s*)(\d+)/;
// Modern Expo prebuild templates apply this plugin instead of declaring a
// literal `ext {}` block; it seeds compileSdk from a version catalog that is
// itself overridden via gradle.properties (see ./withGradleProperties.js), so
// there is no build.gradle text to patch for compileSdk on these templates.
const EXPO_ROOT_PROJECT_PLUGIN_REGEX =
  /apply\s+plugin:\s*["']expo-root-project["']/;

function ensureCompileSdk(contents) {
  const match = COMPILE_SDK_REGEX.exec(contents);
  if (!match) {
    throw new Error(
      '[react-native-telematics] Could not find "compileSdkVersion" (or "compileSdk") in the root ' +
        'android/build.gradle ext block. react-native-telematics requires compileSdk ' +
        `${MIN_COMPILE_SDK} or higher. Set it manually (see README).`
    );
  }

  const current = parseInt(match[3], 10);
  if (current >= MIN_COMPILE_SDK) {
    return contents;
  }

  return contents.replace(COMPILE_SDK_REGEX, `$1$2${MIN_COMPILE_SDK}`);
}

/**
 * Ensures the root android/build.gradle declares compileSdkVersion/compileSdk
 * >= 37 (com.telematicssdk:tracking:4.2.0 declares minCompileSdk=37), on
 * templates that declare it as a literal value. Modern Expo templates
 * (`expo-root-project`) take it from gradle.properties instead, see
 * ./withGradleProperties.js.
 *
 * Only supports the Groovy build.gradle Expo/RN templates generate; throws a
 * clear error naming the file for Kotlin DSL (build.gradle.kts) projects
 * rather than silently doing nothing.
 */
function withTelematicsProjectBuildGradle(config) {
  return withProjectBuildGradle(config, (config) => {
    if (config.modResults.language !== 'groovy') {
      throw new Error(
        '[react-native-telematics] Expected the root android/build.gradle to be Groovy, but found ' +
          `"${config.modResults.language}". This config plugin does not yet support Kotlin DSL ` +
          '(build.gradle.kts) project files. Set compileSdk to 37 manually (see README).'
      );
    }

    if (!EXPO_ROOT_PROJECT_PLUGIN_REGEX.test(config.modResults.contents)) {
      config.modResults.contents = ensureCompileSdk(config.modResults.contents);
    }

    return config;
  });
}

module.exports = withTelematicsProjectBuildGradle;
// Exposed for unit testing the pure string transform directly.
module.exports.ensureCompileSdk = ensureCompileSdk;
