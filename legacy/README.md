# Acreetion Launcher Legacy -- Android 5.0 (API 21) variant

A separate legacy variant of Acreetion Launcher for old devices, version
1.0-legacy, package `org.acreetionos.launcher.legacy`, label
"Acreetion Launcher Legacy". It coexists with the modern launcher
(`org.acreetionos.launcher`, minSdk 31) and never replaces it.

## Why a separate codebase

The modern launcher is LineageOS 22.2 (Android 15) Trebuchet. Its 544
source files use APIs that do not exist on Android 5.0 -- e.g.
`android.content.pm.ShortcutInfo` (API 25) in 24 files, `WindowInsets`
in 19 files, `AdaptiveIconDrawable` (API 26) in 6 files, plus hidden
APIs and SystemUI shared libraries that the generic build has to stub
even for Android 12+. Lowering `minSdk` to 21 in that codebase would
produce an APK whose manifest claims Android 5.0 support it does not
have. So this variant is built from an era-appropriate base instead.

## Base

AOSP Launcher3, tag `android-5.1.1_r38` (Android 5.1.1), from
https://android.googlesource.com/platform/packages/apps/Launcher3
commit baa7179475e1e30ff1bde8482aa7896e37f733ef, Apache-2.0
(see the upstream NOTICE / MODULE_LICENSE_APACHE2 in that repo).
Its own manifest targets SDK 21 with minSdk 16.

Adaptations, all inside this `legacy/` directory (the modern shared
sources are untouched):
- Gradle build (AGP 8.5.2) instead of the AOSP Soong/Make build;
  support-v13/v4 28.0.0 from Google Maven replaces the platform
  support library.
- Package/applicationId `org.acreetionos.launcher.legacy`; settings
  provider authority and launcher permissions moved to the legacy
  namespace so it cannot clash with a stock Launcher3/Trebuchet.
- Excluded: the backup agent (needed protobuf-nano and the platform
  backup framework) and the WallpaperPicker activities (needed the
  Gallery3d renderer from a different AOSP app). Wallpaper picking
  through the system still works; the in-launcher cropper does not ship.
- Rebrand: app label "Acreetion Launcher Legacy", purple "A" icon.
- Compile adaptations for building a 2015 codebase against a modern
  SDK (behavior unchanged): `FloatMath.sqrt` -> `Math.sqrt` (removed
  from newer android.jar stubs), `Canvas.CLIP_SAVE_FLAG` -> plain
  `save()`, one AAPT1 `<add-resource>` tag -> a real string, the
  WallpaperPicker `Theme` styles copied in, the excluded backup
  agent's `dataChanged` call dropped, and wallpaper-dimension
  suggestion replaced with the same display-size heuristic inline.
  The wallpaper button now points at the AOSP system wallpaper
  picker app (`com.android.wallpaperpicker`) instead of the excluded
  in-launcher cropper.

## Acreetion features in this variant

- At A Glance Lite: a home-screen widget (add it from the widget
  picker) showing the date, the next calendar event and the next
  alarm, read on-device via CalendarContract and AlarmManager --
  both API 21 APIs. No network, no Google services.
- No INTERNET permission anywhere in the manifest.

## Honestly NOT in this variant

- App predictions (issue #3) are NOT ported: the modern predictor is a
  FloatingHeaderRow in the Android 15 drawer code; the 5.1 drawer has
  no such hook, and bolting one on would not be the same feature.
  Deferred, not faked.
- At A Glance is a widget here, not the pinned top row of the modern
  build, for the same reason: the 5.1 workspace has no pinned
  first-screen container.
- Weather: still none, same as the modern build -- no on-device,
  no-Google weather source exists.

## Build

JDK 17 or 21, Android SDK platform 35, Gradle 8.10.2:

    cd legacy && gradle :app:assembleRelease (or ./gradlew if the wrapper is present)

CI builds this project and the modern generic variant on GitHub
Actions (see `.github/workflows/build-launcher.yml` in the repo root).
CI artifacts are unsigned/test-signed; release signing with the
Acreetion suite key stays a local step, exactly like the modern build.
