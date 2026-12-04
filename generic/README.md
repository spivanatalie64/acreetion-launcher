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

- applicationId: `org.acreetionos.launcher` (set for F-Droid publishing 2026-12-02: matches the platform variant / existing F-Droid entry, so this is an in-place update)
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
  dependency of the platform variant). Since 1.3-generic (issue #4) the
  -1 screen instead carries Acreetion's own feed panel: an in-process
  overlay fed by the user's own Miniflux server (open source, Apache-2.0)
  or by direct RSS/Atom feeds. It is off by default and is the variant's
  first network feature -- it adds the INTERNET permission, used only
  for the user's configured feeds. See `FEED.md`.
- **Trust hide/lock apps**: kept (launcher-internal, no LineageOS SDK use).
- **Quickstep/recents**: not part of this variant (SystemUI coupling);
  remains platform-only.

## Build

Requires JDK 21 and Android SDK platform 35 + build-tools 35.0.0
(Gradle 8.10.2 was used for the first verified build).

```
cd <repo root>
JAVA_HOME=/usr/lib/jvm/java-21-openjdk ANDROID_HOME=~/android-sdk \
  gradle -p generic assembleDebug --console=plain
```

Output: `generic/build/outputs/apk/debug/acreetion-launcher-generic-debug.apk`
(debug-signed; signing with the F-Droid repo key is a later phase).
Verified 2026-12-01: clean build succeeds end to end (~32 s on an
8-core PC) and produces a 20,523,923-byte APK, package
`org.acreetionos.launcher`, minSdk 31 / targetSdk 35, with the five
signature permissions stripped.

Notes:
- After moving or renaming source sets, run `gradle -p generic clean`
  once: kapt's incremental stub cache otherwise goes stale and Java
  files that statically import Kotlin object members fail with
  "static import only from classes and interfaces".
- Two shared sources are replaced by overlay copies in
  `src/main/java` (same class names, one hidden-API call swapped for
  its public equivalent each; see the file headers):
  `DefaultAppSearchAlgorithm` and Trust's `LoadTrustComponentsTask`.
  `prepareSharedSrc` copies `../src` to `gen/shared-src` without them.
- Library sources that exist only in a full Android tree are vendored
  unmodified under `vendor/` (IconLoaderLib, animationlib, PluginCoreLib;
  see `vendor/README.md`), with thin `R` alias classes in the overlay
  forwarding to the app R.
