# Acreetion Launcher -- generic variant

A Gradle build of the non-quickstep Launcher3 sources (`../src` +
`../src_no_quickstep`, the same source shape as the Soong `Trebuchet`
module) against the **public Android SDK only**. The resulting APK installs
on any Android 12+ device: no LineageOS tree, no platform signing, no
privileged permissions.

The Soong build (`../Android.bp`) is unchanged and remains the platform
(LineageOS) variant. See `launcher-stabilization-audit-2026-12-01.md`
(workspace copy) for the dependency inventory this build answers.

## Identity

- applicationId: `org.acreetion.launcher` (changeable before publishing)
- namespace / R class: `com.android.launcher3` (unchanged; all sources
  reference it)
- minSdk 31, targetSdk 35, compileSdk 35

## What is different from the platform variant

- **Manifest** (`src/main/AndroidManifest.xml`): signature uses-permissions
  stripped (BIND_APPWIDGET, READ_DEVICE_CONFIG, ROTATE_SURFACE_FLINGER,
  WAKEUP_SURFACE_FLINGER, ACCESS_CONTEXTUAL_SEARCH). Widgets still work via
  the normal user-granted bind flow. No privileged/system_ext form.
- **LineageSettings shim** (`src/main/java/lineageos/providers/`): replaces
  the `org.lineageos.platform` dependency; reads fall back to defaults when
  the Lineage provider is absent.
- **Frozen Flags** (`src/main/java/com/android/launcher3/Flags.java`):
  checked-in replacement for the Soong aconfig codegen, all flags at their
  aconfig default (disabled). Regenerate with `tools/gen_flags.py`.
- **ROM-library stubs** (`src/main/java/com/android/app/animation`,
  `com/android/systemui/...`, `com/android/wm/shell`,
  `com/android/window/flags`, `com/google/android/msdl/...`): minimal
  stand-ins for animationlib Interpolators, SystemUI shared flags/stats,
  WM shell / window flags, contextual-education GestureType, and the MSDL
  haptics library (no-op player).
- **Default workspaces** (`src/main/res/xml/`): LineageOS app entries
  (org.lineageos.twelve) removed. Regenerate with `tools/clean_workspaces.py`.
- **Google feed**: not linked (`libs/libGoogleFeed.jar` is a Soong-only
  dependency of the platform variant); the generic build has no -1 screen
  feed.
- **Trust hide/lock apps**: kept (launcher-internal, no LineageOS SDK use).
- **Quickstep/recents**: not part of this variant (SystemUI coupling);
  remains platform-only.

## Build

Requires JDK 21 and Android SDK platform 35 + build-tools 35.0.0.

```
cd generic
ANDROID_HOME=~/android-sdk JAVA_HOME=<jdk21> gradle :assembleDebug
```

Output: `build/outputs/apk/debug/generic-debug.apk` (debug-signed).
