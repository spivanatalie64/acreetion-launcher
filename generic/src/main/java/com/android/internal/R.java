/*
 * Acreetion Launcher -- generic variant overlay.
 *
 * Compile-time-only stand-in for the framework's internal R class. The
 * base sources reference exactly one internal resource
 * (SettingsActivity: com.android.internal.R.bool.config_supportAutoRotation),
 * which is not in the public SDK. At runtime the boot classpath's real
 * com.android.internal.R always wins over this copy (parent-first class
 * loading), so the real resource id is used on device; the value below
 * is never read. Generic build only.
 */

package com.android.internal;

/** Compile-time stand-in; see header. */
public final class R {

    private R() {
    }

    public static final class bool {
        public static final int config_supportAutoRotation = 0;

        private bool() {
        }
    }
}
