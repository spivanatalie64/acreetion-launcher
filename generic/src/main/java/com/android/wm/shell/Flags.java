/*
 * Acreetion Launcher -- generic variant overlay.
 *
 * Frozen stub of the WindowManager Shell aconfig flags class (audit item
 * #10). All methods return the aconfig default (disabled); the features
 * they gate (bubble bar, taskbar variants, split-screen extras) are
 * platform capabilities the generic variant does not claim.
 */

package com.android.wm.shell;

/** Frozen WM shell flags (generic build only). */
public final class Flags {
    private Flags() {}

    public static boolean enableAppPairs() {
        return false;
    }

    public static boolean enableBubbleAnything() {
        return false;
    }

    public static boolean enableRetrievableBubbles() {
        return false;
    }

    public static boolean enableBubbleBar() {
        return false;
    }

    public static boolean enableBubbleBarInPersistentTaskBar() {
        return false;
    }

    public static boolean enableLeftRightSplitInPortrait() {
        return false;
    }

    public static boolean enableSplitContextual() {
        return false;
    }

    public static boolean enableTaskbarNavbarUnification() {
        return false;
    }

    public static boolean enableTaskbarOnPhones() {
        return false;
    }

    public static boolean enableTinyTaskbar() {
        return false;
    }
}
