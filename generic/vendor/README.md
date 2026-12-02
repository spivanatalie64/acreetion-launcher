# Vendored upstream sources (generic variant only)

The generic build compiles these AOSP/LineageOS library sources directly,
because they exist only inside a full Android source tree (audit item #5)
and the launcher's base sources cannot compile without them. They are
unmodified upstream sources (Apache-2.0), vendored so the generic variant
stays self-contained. The Soong/platform build links the in-tree versions
and never sees this directory.

## iconloaderlib/

- Source: LineageOS `android_frameworks_libs_systemui`, branch
  `lineage-22.2`, directory `iconloaderlib/` (`src/` + `res/`).
- Provides `com.android.launcher3.icons.*` (BaseIconFactory, BitmapInfo,
  IconNormalizer, ...) and `com.android.launcher3.util` helpers
  (SafeCloseable, ComponentKey, FlagOp, SQLiteCacheHelper, UserIconInfo)
  that the base launcher sources import.
- Note: `src_full_lib/` (IconFactory, SimpleIconCache) was not vendored;
  nothing in the non-quickstep sources references it.

## animationlib/

- Source: LineageOS `android_frameworks_libs_systemui`, branch
  `lineage-22.2`, directory `animationlib/` (`src/` + `res/`).
- Provides the real `com.android.app.animation` sources (Interpolators,
  InterpolatorsAndroidX, MathUtils, Animations) and the standard /
  emphasized interpolator resources the launcher's own res references.
  Linked by the Soong build as part of Launcher3ResLib.

## plugincore/

- Source: AOSP `platform/frameworks/base`, branch `android15-release`,
  directory `packages/SystemUI/plugin_core/src/com/android/systemui/plugins/`
  (PluginCoreLib).
- Provides `com.android.systemui.plugins.Plugin`, `PluginListener`,
  `PluginManager`, `PluginFragment`, `PluginLifecycleManager` and the
  `annotations` package that `../src_plugins` interfaces extend/use.
