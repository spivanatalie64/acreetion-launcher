/*
 * Acreetion Launcher -- generic variant overlay.
 *
 * Frozen stub of the framework window aconfig flags class (audit item #10).
 * Only predictiveBackThreeButtonNav() is referenced by the non-quickstep
 * sources; it returns the aconfig default (disabled).
 */

package com.android.window.flags;

/** Frozen window flags (generic build only). */
public final class Flags {
    private Flags() {}

    public static boolean predictiveBackThreeButtonNav() {
        return false;
    }
}
