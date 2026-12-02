/*
 * Acreetion Launcher -- generic variant overlay.
 *
 * In the Soong build, IconLoaderLib is a library module whose manifest
 * package is com.android.launcher3.icons, so AAPT generates an R class in
 * that package and the library sources reference it (some via an explicit
 * import, the rest by same-package resolution). The generic Gradle build
 * compiles the vendored IconLoaderLib sources into the app module, where
 * only com.android.launcher3.R is generated. This alias class provides
 * the com.android.launcher3.icons.R surface the vendored sources use,
 * forwarding to the app R (whose entries include the IconLoaderLib
 * resources via the merged res). Generic build only; the vendored
 * sources themselves are unmodified.
 */

package com.android.launcher3.icons;

/** Alias of the app R for the fields IconLoaderLib sources reference. */
public final class R {

    private R() {
    }

    public static final class attr {
        public static final int disabledIconAlpha = com.android.launcher3.R.attr.disabledIconAlpha;
        public static final int loadingIconColor = com.android.launcher3.R.attr.loadingIconColor;

        private attr() {
        }
    }

    public static final class color {
        public static final int badge_tint_clone = com.android.launcher3.R.color.badge_tint_clone;
        public static final int badge_tint_instant = com.android.launcher3.R.color.badge_tint_instant;
        public static final int badge_tint_private = com.android.launcher3.R.color.badge_tint_private;
        public static final int badge_tint_work = com.android.launcher3.R.color.badge_tint_work;
        public static final int themed_badge_icon_background_color =
                com.android.launcher3.R.color.themed_badge_icon_background_color;
        public static final int themed_badge_icon_color =
                com.android.launcher3.R.color.themed_badge_icon_color;
        public static final int themed_icon_background_color =
                com.android.launcher3.R.color.themed_icon_background_color;
        public static final int themed_icon_color = com.android.launcher3.R.color.themed_icon_color;

        private color() {
        }
    }

    public static final class drawable {
        public static final int ic_clone_app_badge = com.android.launcher3.R.drawable.ic_clone_app_badge;
        public static final int ic_instant_app_badge =
                com.android.launcher3.R.drawable.ic_instant_app_badge;
        public static final int ic_private_profile_app_badge =
                com.android.launcher3.R.drawable.ic_private_profile_app_badge;
        public static final int ic_work_app_badge = com.android.launcher3.R.drawable.ic_work_app_badge;

        private drawable() {
        }
    }

    public static final class string {
        public static final int calendar_component_name =
                com.android.launcher3.R.string.calendar_component_name;
        public static final int clock_component_name =
                com.android.launcher3.R.string.clock_component_name;

        private string() {
        }
    }
}
