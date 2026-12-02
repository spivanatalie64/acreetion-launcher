/*
 * Acreetion Launcher -- generic variant overlay.
 *
 * Frozen stub of the framework window aconfig flags class (audit item #10).
 * Covers every method the non-quickstep sources reference; all return the
 * aconfig default (disabled).
 */

package com.android.window.flags;

/** Frozen window flags (generic build only). */
public final class Flags {
    private Flags() {}

    public static boolean predictiveBackThreeButtonNav() {
        return false;
    }

    public static boolean enableBubbleAnything() {
        return false;
    }

    public static boolean enableDesktopWindowingMode() {
        return false;
    }

    public static boolean enableDesktopWindowingWallpaperActivity() {
        return false;
    }

    public static boolean enableRetrievableBubbles() {
        return false;
    }
}
