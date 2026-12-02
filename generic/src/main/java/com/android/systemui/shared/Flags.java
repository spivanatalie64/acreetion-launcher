/*
 * Acreetion Launcher -- generic variant overlay.
 *
 * Frozen stub of the SystemUI shared aconfig flags class (audit item #10).
 * Only newCustomizationPickerUi() is referenced by the non-quickstep
 * sources; it returns the aconfig default (disabled) for the generic build.
 */

package com.android.systemui.shared;

/** Frozen SystemUI shared flags (generic build only). */
public final class Flags {
    private Flags() {}

    public static boolean newCustomizationPickerUi() {
        return false;
    }
}
