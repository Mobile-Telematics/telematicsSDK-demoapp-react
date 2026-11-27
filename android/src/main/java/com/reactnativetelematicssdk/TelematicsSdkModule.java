package com.reactnativetelematicssdk;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.util.Log;

import org.json.JSONException;
import org.json.JSONObject;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.ActivityCompat;

import android.location.Location;

import com.facebook.react.bridge.ActivityEventListener;
import com.facebook.react.bridge.Promise;
import com.facebook.react.bridge.ReactApplicationContext;
import com.facebook.react.bridge.Arguments;
import com.facebook.react.bridge.WritableMap;
import com.facebook.react.modules.core.DeviceEventManagerModule;

import com.telematicssdk.tracking.TrackingApi;
import com.telematicssdk.tracking.model.SdkConfig;
import com.telematicssdk.tracking.model.SdkRealTimeChannelConfig;
import com.telematicssdk.tracking.model.track.TrackingMode;
import com.telematicssdk.tracking.utils.permissions.TrackingPermissionsWizardActivity;
import com.telematicssdk.tracking.utils.permissions.TrackingPermissionsWizardThemeMode;
import com.telematicssdk.tracking.model.realtime.configuration.AccidentDetectionSensitivity;
import com.telematicssdk.tracking.SpeedViolation;

public class TelematicsSdkModule extends NativeTelematicsSdkSpec
    implements ActivityEventListener {

  public static final String NAME = "TelematicsSdk";
  private static final String TAG = "TelematicsSdkModule";

  private Promise permissionsPromise = null;
  private final ReactApplicationContext reactContext;
  private boolean hasListeners = false;
  private boolean tagsCallbackRegistered = false;

  private final TrackingApi api = TrackingApi.getInstance();
  private final TagsProcessor tagsProcessor;
  private final LocationListenerImpl locationListener;
  private final TrackingStateListenerImpl trackingStateListener;

  public TelematicsSdkModule(ReactApplicationContext reactContext) {
    super(reactContext);
    this.reactContext = reactContext;
    this.tagsProcessor = new TagsProcessor(reactContext);
    this.locationListener = new LocationListenerImpl(this);
    this.trackingStateListener = new TrackingStateListenerImpl(this);
    this.reactContext.addActivityEventListener(this);
  }

  @Override
  @NonNull
  public String getName() {
    return NAME;
  }

  @Override
  public void addListener(String eventName) {
    if (!hasListeners) {
      hasListeners = true;
      try {
        api.setLocationListener(locationListener);
        api.registerCallback(trackingStateListener);
      } catch (Exception ignored) {
      }
    }
  }

  @Override
  public void removeListeners(double count) {
    if (hasListeners) {
      hasListeners = false;
      try {
        api.setLocationListener(null);
        api.unregisterCallback(trackingStateListener);
      } catch (Exception ignored) {
      }
    }
  }

  boolean hasListeners() {
    return hasListeners;
  }

  @Override
  public void invalidate() {
    super.invalidate();
    try {
      api.setLocationListener(null);
      api.unregisterCallback(trackingStateListener);
      if (api.getTagsProcessingCallback() == tagsProcessor) {
        api.removeTagsProcessingCallback();
      }
      hasListeners = false;
      tagsCallbackRegistered = false;
    } catch (Exception ignored) {
    }
  }

  void emitLocationChanged(@Nullable Location location) {
    if (!hasListeners || location == null) return;

    WritableMap payload = Arguments.createMap();
    payload.putDouble("latitude", location.getLatitude());
    payload.putDouble("longitude", location.getLongitude());

    reactContext.runOnUiQueueThread(() ->
      reactContext
        .getJSModule(DeviceEventManagerModule.RCTDeviceEventEmitter.class)
        .emit("onLocationChanged", payload)
    );
  }

  void emitTrackingStateChanged(boolean state) {
    if (!hasListeners) return;

    reactContext.runOnUiQueueThread(() ->
      reactContext
        .getJSModule(DeviceEventManagerModule.RCTDeviceEventEmitter.class)
        .emit("onTrackingStateChanged", state)
    );
  }

  // MARK: - Lifecycle

  @Override
  public void initializeSdk(Promise promise) {
    if (!api.isInitialized()) {
      // Normally already done in Application.onCreate(), see TelematicsSdkInitializer.
      TelematicsSdkInitializer.initialize(this.getReactApplicationContext());
      api.setLocationListener(locationListener);
      api.registerCallback(trackingStateListener);
      hasListeners = true;
    }
    ensureTagsProcessingCallbackRegistered();
    promise.resolve(null);
  }

  private void ensureTagsProcessingCallbackRegistered() {
    if (!tagsCallbackRegistered || api.getTagsProcessingCallback() != tagsProcessor) {
      api.addTagsProcessingCallback(tagsProcessor);
      tagsCallbackRegistered = true;
    }
  }

  @Override
  public void isInitializedSdk(Promise promise) {
    promise.resolve(api.isInitialized());
  }

  // MARK: - Device token

  @Override
  public void getDeviceId(Promise promise) {
    promise.resolve(api.getDeviceId());
  }

  @Override
  public void getDeviceIdRegistrationState(Promise promise) {
    var state = api.getDeviceIdRegistrationState();
    Long checkedAtMillis = state.getCheckedAtMillis();

    WritableMap payload = Arguments.createMap();
    payload.putString("status", state.getStatus().name());
    payload.putDouble("checkedAtMillis", checkedAtMillis == null ? 0 : checkedAtMillis.doubleValue());
    promise.resolve(payload);
  }

  @Override
  public void setDeviceId(String deviceId, Promise promise) {
    api.setDeviceID(deviceId);
    promise.resolve(null);
  }

  @Override
  public void logout(Promise promise) {
    api.logout();
    promise.resolve(null);
  }

  // MARK: - Permissions & tracking

  @Override
  public void isAllRequiredPermissionsAndSensorsGranted(Promise promise) {
    promise.resolve(api.areAllRequiredPermissionsAndSensorsGranted());
  }

  @Override
  public void isSdkEnabled(Promise promise) {
    promise.resolve(api.isSdkEnabled());
  }

  @Override
  public void isTracking(Promise promise) {
    promise.resolve(api.isTracking());
  }

  @Override
  public void setEnableSdk(boolean enable, Promise promise) {
    if (ActivityCompat.checkSelfPermission(
      this.getReactApplicationContext(),
      Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED
    ) {
      promise.reject(
        "INVALID_PERMISSION",
        "Missing permission Manifest.permission.ACCESS_FINE_LOCATION"
      );
      return;
    }
    api.setEnableSdk(enable);
    promise.resolve(null);
  }

  @Override
  public void startManualTracking(Promise promise) {
    api.startTracking();
    promise.resolve(null);
  }

  @Override
  public void startTrackAsPersistent(Promise promise) {
    api.startPersistentTracking();
    promise.resolve(null);
  }

  @Override
  public void stopManualTracking(Promise promise) {
    api.stopTracking();
    promise.resolve(null);
  }

  @Override
  public void setMaxPersistentTrackingInterval(double minutes, Promise promise) {
    try {
      api.setMaxPersistentTrackingInterval((int) minutes);
      promise.resolve(null);
    } catch (IllegalArgumentException e) {
      promise.reject("INVALID_ARGUMENT", e.getMessage(), e);
    }
  }

  @Override
  public void getMaxPersistentTrackingInterval(Promise promise) {
    promise.resolve((double) api.getMaxPersistentTrackingInterval());
  }

  @Override
  public void setTrackingMode(double trackingMode, Promise promise) {
    int value = (int) trackingMode;
    TrackingMode mode = switch (value) {
      case 0 -> TrackingMode.Standard;
      case 1 -> TrackingMode.Persistent;
      default -> null;
    };

    if (mode == null) {
      promise.reject("INVALID_ARGUMENT", "trackingMode is invalid");
      return;
    }

    api.setTrackingMode(mode);
    promise.resolve(null);
  }

  @Override
  public void getTrackingMode(Promise promise) {
    int mode = switch (api.getTrackingMode()) {
      case Standard -> 0;
      case Persistent -> 1;
    };

    promise.resolve(mode);
  }

  @Override
  public void getTrackingState(Promise promise) {
    var state = api.getTrackingState();

    WritableMap payload = Arguments.createMap();
    payload.putString("automaticTrackingStatus", state.getAutomaticTrackingStatus().name());
    payload.putString("manualTrackingStatus", state.getManualTrackingStatus().name());
    promise.resolve(payload);
  }

  // MARK: - Upload

  @Override
  public void uploadUnsentTrips(Promise promise) {
    api.uploadUnsentTrips();
    promise.resolve(null);
  }

  @Override
  public void getUnsentTripCount(Promise promise) {
    int count = api.getUnsentTripCount();
    promise.resolve((double) count);
  }

  // MARK: - Heartbeats

  @Override
  public void sendCustomHeartbeats(String reason, Promise promise) {
    api.sendCustomHeartbeats(reason);
    promise.resolve(null);
  }

  // MARK: - Wizard

  @Override
  public void showPermissionWizardWithOptions(String themeMode, boolean blockEarlyExit,
      boolean skipWizardPages, Promise promise) {
    if (!api.areAllRequiredPermissionsGranted()) {
      permissionsPromise = promise;
      this.getReactApplicationContext().
        startActivityForResult(TrackingPermissionsWizardActivity.Companion.getStartWizardIntent(
          this.getReactApplicationContext(),
          permissionWizardThemeMode(themeMode),
          blockEarlyExit,
          skipWizardPages
        ), TrackingPermissionsWizardActivity.WIZARD_PERMISSIONS_CODE, null);
    } else {
      promise.resolve(true);
    }
  }

  private TrackingPermissionsWizardThemeMode permissionWizardThemeMode(String themeMode) {
    return switch (themeMode) {
      case "light" -> TrackingPermissionsWizardThemeMode.Light;
      case "dark" -> TrackingPermissionsWizardThemeMode.Dark;
      default -> TrackingPermissionsWizardThemeMode.System;
    };
  }

  private void handleWizardActivityResult(int requestCode, int resultCode, Intent data) {
    if (requestCode == TrackingPermissionsWizardActivity.WIZARD_PERMISSIONS_CODE) {
      if (permissionsPromise == null) return;
      switch (resultCode) {
        case TrackingPermissionsWizardActivity.WIZARD_RESULT_ALL_GRANTED:
          permissionsPromise.resolve(true);
          break;
        case TrackingPermissionsWizardActivity.WIZARD_RESULT_NOT_ALL_GRANTED:
        case TrackingPermissionsWizardActivity.WIZARD_RESULT_CANCELED:
          permissionsPromise.resolve(false);
          break;
        default:
          return;
      }
      permissionsPromise = null;
    }
  }

  // MARK: - Properties, sub-units, activity log

  @Override
  public void setProperties(String propertiesJson, Promise promise) {
    var properties = parseStringDictionary(propertiesJson, "properties", promise);
    if (properties == null) return;
    try {
      api.setProperties(properties);
      promise.resolve(null);
    } catch (IllegalStateException e) {
      rejectSdkStateError(promise, e);
    }
  }

  @Override
  public void getProperties(Promise promise) {
    promise.resolve(new JSONObject(api.getProperties()).toString());
  }

  @Override
  public void clearProperties(Promise promise) {
    api.clearProperties();
    promise.resolve(null);
  }

  @Override
  public void setSubUnits(String subUnitsJson, Promise promise) {
    var subUnits = parseStringDictionary(subUnitsJson, "subUnits", promise);
    if (subUnits == null) return;
    try {
      api.setSubUnits(subUnits);
      promise.resolve(null);
    } catch (IllegalStateException e) {
      rejectSdkStateError(promise, e);
    }
  }

  @Override
  public void getSubUnits(Promise promise) {
    promise.resolve(new JSONObject(api.getSubUnits()).toString());
  }

  @Override
  public void clearSubUnits(Promise promise) {
    api.clearSubUnits();
    promise.resolve(null);
  }

  @Override
  public void addActivityLog(String text, String dataJson, Promise promise) {
    var data = parseStringDictionary(dataJson, "data", promise);
    if (data == null) return;
    try {
      api.addActivityLog(text, data);
      promise.resolve(null);
    } catch (IllegalArgumentException e) {
      promise.reject("INVALID_ARGUMENT", e.getMessage(), e);
    } catch (IllegalStateException e) {
      rejectSdkStateError(promise, e);
    }
  }

  private void rejectSdkStateError(Promise promise, IllegalStateException error) {
    promise.reject("SDK_STATE_ERROR", error.getMessage(), error);
  }

  @Nullable
  private java.util.Map<String, String> parseStringDictionary(
      String json, String argumentName, Promise promise) {
    try {
      var jsonObject = new JSONObject(json);
      var result = new java.util.LinkedHashMap<String, String>(jsonObject.length());
      var keys = jsonObject.keys();
      while (keys.hasNext()) {
        var key = keys.next();
        var value = jsonObject.opt(key);
        if (!(value instanceof String)) {
          promise.reject("INVALID_ARGUMENT", argumentName + " must contain only string values");
          return null;
        }
        result.put(key, (String) value);
      }
      return result;
    } catch (JSONException e) {
      promise.reject("INVALID_ARGUMENT", argumentName + " must be a JSON object", e);
      return null;
    }
  }

  @Override
  public void onActivityResult(
      android.app.Activity activity,
      int requestCode,
      int resultCode,
      Intent data) {
    handleWizardActivityResult(requestCode, resultCode, data);
  }

  @Override
  public void onNewIntent(Intent intent) {
    // no-op
  }

  // MARK: - Accidents / RTLD

  @Override
  public void setAccidentDetectionSensitivity(double value, Promise promise) {
    int intValue = (int) value;
    AccidentDetectionSensitivity sensitivity = switch (intValue) {
      case 1 -> AccidentDetectionSensitivity.Sensitive;
      case 2 -> AccidentDetectionSensitivity.Tough;
      default -> AccidentDetectionSensitivity.Normal;
    };

    api.setAccidentDetectionMode(sensitivity);
    promise.resolve(null);
  }

  @Override
  public void setAccidentDetectionEnabled(boolean enable, Promise promise) {
    // tracking 4.2.0 turned setAccidentDetectionEnabled into a no-op: accident
    // detection comes from the server-side SDK configuration. Kept so existing
    // JS callers resolve.
    promise.resolve(null);
  }

  @Override
  public void isAccidentDetectionEnabled(Promise promise) {
    promise.resolve(api.isAccidentDetectionEnabled());
  }

  // MARK: - Tags API

  @Override
  public void getFutureTrackTags(Promise promise) {
    if (!api.isInitialized()) {
      promise.reject("Error", "Tracking api is not initialized");
      return;
    }
    ensureTagsProcessingCallbackRegistered();
    if (!tagsProcessor.setOnGetTags(promise)) {
      return;
    }
    api.getFutureTrackTags();
  }

  @Override
  public void addFutureTrackTag(String tag, @Nullable String source, Promise promise) {
    Log.d(TAG, "Adding new track");
    if (!api.isInitialized()) {
      promise.reject("Error", "Tracking api is not initialized");
      return;
    }
    ensureTagsProcessingCallbackRegistered();
    if (!tagsProcessor.setOnAddTag(promise)) {
      return;
    }
    api.addFutureTrackTag(tag, source);
  }

  @Override
  public void removeFutureTrackTag(String tag, @Nullable String source, Promise promise) {
    Log.d(TAG, "Removing track");
    if (!api.isInitialized()) {
      promise.reject("Error", "Tracking api is not initialized");
      return;
    }
    ensureTagsProcessingCallbackRegistered();
    if (!tagsProcessor.setOnTagRemove(promise)) {
      return;
    }
    api.removeFutureTrackTag(tag);
  }

  @Override
  public void removeAllFutureTrackTags(Promise promise) {
    Log.d(TAG, "Removing all tracks");
    if (!api.isInitialized()) {
      promise.reject("Error", "Tracking api is not initialized");
      return;
    }
    ensureTagsProcessingCallbackRegistered();
    if (!tagsProcessor.setOnAllTagsRemove(promise)) {
      return;
    }
    api.removeAllFutureTrackTags();
  }

  // MARK: - Speed violations (flattened params)

  @Override
  public void registerSpeedViolations(double speedLimitKmH, double speedLimitTimeout, Promise promise) {
    int speedLimitTimeoutSeconds = (int) speedLimitTimeout;
    long timeoutMs = (long) speedLimitTimeoutSeconds * 1000L;

    api.registerSpeedViolations(
      (float) speedLimitKmH,
      timeoutMs,
      new SpeedViolationsListenerImpl(this)
    );
    promise.resolve(null);
  }

  void emitSpeedViolation(SpeedViolation speedViolation) {
    WritableMap payload = Arguments.createMap();
    payload.putDouble("date", speedViolation.getDate());
    payload.putDouble("latitude", speedViolation.getLatitude());
    payload.putDouble("longitude", speedViolation.getLong());
    payload.putDouble("speed", speedViolation.getYourSpeed());
    payload.putDouble("speedLimit", speedViolation.getSpeedLimit());

    reactContext.runOnUiQueueThread(() ->
      reactContext
        .getJSModule(DeviceEventManagerModule.RCTDeviceEventEmitter.class)
        .emit("onSpeedViolation", payload)
    );
  }

  // MARK: - Android-only

  @Override
  public void setAndroidAutoStartEnabled(boolean enable, boolean permanent, Promise promise) {
    api.setAutoStartEnabled(enable, permanent);
    promise.resolve(null);
  }

  @Override
  public void isAndroidAutoStartEnabled(Promise promise) {
    promise.resolve(api.isAutoStartEnabled());
  }

  // MARK: - iOS-only stubs (required by codegen, no-op on Android)

  @Override
  public void isAggressiveHeartbeats(Promise promise) {
    promise.reject("PLATFORM_ERROR", "isAggressiveHeartbeats is not available on Android");
  }

  @Override
  public void setAggressiveHeartbeats(boolean enable, Promise promise) {
    promise.reject("PLATFORM_ERROR", "setAggressiveHeartbeats is not available on Android");
  }

  @Override
  public void setDisableTracking(boolean value, Promise promise) {
    promise.reject("PLATFORM_ERROR", "setDisableTracking is not available on Android");
  }

  @Override
  public void isDisableTracking(Promise promise) {
    promise.reject("PLATFORM_ERROR", "isDisableTracking is not available on Android");
  }

  @Override
  public void setIosAutoStartEnabled(boolean enable, Promise promise) {
    promise.reject("PLATFORM_ERROR", "setIosAutoStartEnabled is not available on Android");
  }

  @Override
  public void isIosAutoStartEnabled(Promise promise) {
    promise.reject("PLATFORM_ERROR", "isIosAutoStartEnabled is not available on Android");
  }

  // MARK: - SDK configuration and heartbeats (tracking 4.2.0+)

  private boolean requireInitialized(Promise promise) {
    if (api.isInitialized()) {
      return true;
    }
    promise.reject(
      "SDK_NOT_INITIALIZED",
      "TelematicsSDK is not initialized. Call initializeSdk() before using this method."
    );
    return false;
  }

  @Override
  public void getSdkConfigs(Promise promise) {
    if (!requireInitialized(promise)) return;
    promise.resolve(sdkConfigsPayload(api.getSdkConfig()));
  }

  @Override
  public void refreshSdkConfig(Promise promise) {
    if (!requireInitialized(promise)) return;
    // false when the device ID is invalid or a refresh was already queued
    // for it within the last minute.
    promise.resolve(api.refreshSdkConfig());
  }

  @Override
  public void getHeartbeatsCount(Promise promise) {
    if (!requireInitialized(promise)) return;
    promise.resolve(api.getHeartbeatsCount());
  }

  @Override
  public void getLastHeartbeatsSyncDate(Promise promise) {
    if (!requireInitialized(promise)) return;
    java.util.Date date = api.getLastHeartbeatsSyncDate();
    if (date == null) {
      promise.resolve(null);
    } else {
      promise.resolve((double) date.getTime());
    }
  }

  // Same shape as the iOS payload (see ios/TelematicsSdk.swift sdkConfigsPayload).
  private WritableMap sdkConfigsPayload(SdkConfig c) {
    WritableMap user = Arguments.createMap();
    user.putString("status", c.getUser().getStatus().name());

    WritableMap accidents = Arguments.createMap();
    accidents.putBoolean("enabled", c.getAccidents().getEnabled());
    accidents.putBoolean("bufferRawSamplesEnabled", c.getAccidents().getEnableBufferRawSamples());
    accidents.putString("bufferRawSamplesMode", c.getAccidents().getBufferRawSamplesMode().name());
    accidents.putBoolean("liveAccidentsDataEnabled", c.getAccidents().getLiveAccidentsDataEnabled());
    accidents.putDouble("liveAccidentsDataLimitSecs", (double) c.getAccidents().getLiveAccidentsDataLimitSecs());
    putRealTimeChannel(accidents, "liveAccidentsDataChannel", c.getAccidents().getChannel());

    WritableMap accelerometer = Arguments.createMap();
    accelerometer.putDouble("rateHz", c.getSensors().getAccelerometer().getRateHz());
    WritableMap gyroscope = Arguments.createMap();
    gyroscope.putDouble("rateHz", c.getSensors().getGyroscope().getRateHz());
    WritableMap sensors = Arguments.createMap();
    sensors.putMap("accelerometer", accelerometer);
    sensors.putMap("gyroscope", gyroscope);

    WritableMap heartbeats = Arguments.createMap();
    heartbeats.putString("mode", c.getHeartbeats().getMode().name());

    WritableMap tripsTracking = Arguments.createMap();
    tripsTracking.putBoolean("enabled", c.getTripsTracking().getEnabled());
    tripsTracking.putBoolean("pointQuantilesEnabled", c.getTripsTracking().getEnablePointQuantiles());

    WritableMap schedule = Arguments.createMap();
    schedule.putBoolean("enabled", c.getSchedule().getEnabled());

    WritableMap debug = Arguments.createMap();
    debug.putBoolean("logsEnabled", c.getDebug().getLogs().getEnabled());

    WritableMap liveTracking = Arguments.createMap();
    liveTracking.putBoolean("enabled", c.getLiveTracking().getEnabled());
    putRealTimeChannel(liveTracking, "channel", c.getLiveTracking().getChannel());

    WritableMap payload = Arguments.createMap();
    payload.putString("deviceId", c.getDeviceId());
    payload.putBoolean("isFetchedFromServer", c.isFetchedFromServer());
    java.util.Date fetchedAt = c.getConfigFetchedAt();
    if (fetchedAt == null) {
      payload.putNull("configFetchedAtMillis");
    } else {
      payload.putDouble("configFetchedAtMillis", (double) fetchedAt.getTime());
    }
    payload.putMap("user", user);
    payload.putMap("accidents", accidents);
    payload.putMap("heartbeats", heartbeats);
    payload.putMap("tripsTracking", tripsTracking);
    payload.putMap("schedule", schedule);
    payload.putMap("sensors", sensors);
    payload.putMap("debug", debug);
    payload.putMap("liveTracking", liveTracking);
    return payload;
  }

  // The Android SDK always returns a channel object and fills it with empty
  // values until the server sends one; iOS returns nil instead. Report both as
  // null so JS sees the same contract: null until there is a usable channel.
  private static void putRealTimeChannel(WritableMap target, String key, SdkRealTimeChannelConfig ch) {
    if (ch == null || ch.getEndpoint() == null || ch.getEndpoint().trim().isEmpty()) {
      target.putNull(key);
      return;
    }
    WritableMap map = Arguments.createMap();
    map.putString("endpoint", ch.getEndpoint());
    map.putDouble("frqSec", (double) ch.getFrqSec());
    map.putString("imei", ch.getImei());
    map.putInt("port", ch.getPort());
    String topic = ch.getTopic();
    if (topic == null || topic.isEmpty()) {
      map.putNull("topic");
    } else {
      map.putString("topic", topic);
    }
    map.putInt("type", ch.getType());
    target.putMap(key, map);
  }

  @Override
  public void isWrongAccuracyState(Promise promise) {
    promise.reject("PLATFORM_ERROR", "isWrongAccuracyState is not available on Android");
  }

  @Override
  public void requestIOSLocationAlwaysPermission(Promise promise) {
    promise.reject("PLATFORM_ERROR", "requestIOSLocationAlwaysPermission is not available on Android");
  }

  @Override
  public void requestIOSMotionPermission(Promise promise) {
    promise.reject("PLATFORM_ERROR", "requestIOSMotionPermission is not available on Android");
  }

  @Override
  public void getApiLanguage(Promise promise) {
    promise.reject("PLATFORM_ERROR", "getApiLanguage is not available on Android");
  }

  @Override
  public void setApiLanguage(String language, Promise promise) {
    promise.reject("PLATFORM_ERROR", "setApiLanguage is not available on Android");
  }

  @Override
  public void configureIosPermissionWizard(String configurationJson, Promise promise) {
    promise.reject("PLATFORM_ERROR", "configureIosPermissionWizard is not available on Android");
  }

  @Override
  public void configureIosMissingPermissionsAlert(String configurationJson, Promise promise) {
    promise.reject("PLATFORM_ERROR", "configureIosMissingPermissionsAlert is not available on Android");
  }

  @Override
  public void setIosMissingPermissionsAlertEnabled(boolean enabled, Promise promise) {
    promise.reject("PLATFORM_ERROR", "setIosMissingPermissionsAlertEnabled is not available on Android");
  }
}
