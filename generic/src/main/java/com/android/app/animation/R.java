/*
 * Acreetion Launcher -- generic variant overlay.
 *
 * In the Soong build, animationlib is a library module whose manifest
 * package is com.android.app.animation, so AAPT generates an R class in
 * that package and Animations.kt references it by same-package
 * resolution. The generic Gradle build compiles the vendored animationlib
 * sources into the app module, where only com.android.launcher3.R is
 * generated. This alias provides the com.android.app.animation.R surface
 * the vendored sources use, forwarding to the app R (whose entries
 * include the animationlib resources via the merged res). Generic build
 * only; the vendored sources themselves are unmodified.
 */

package com.android.app.animation;

/** Alias of the app R for the fields animationlib sources reference. */
public final class R {

    private R() {
    }

    public static final class id {
        public static final int ongoing_animation = com.android.launcher3.R.id.ongoing_animation;

        private id() {
        }
    }
}
