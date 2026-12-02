/*
 * Acreetion Launcher -- generic variant overlay.
 *
 * Minimal shim for the LineageOS SDK settings API (audit items #2-#4). The
 * only consumer in the non-quickstep sources is
 * com.android.launcher3.util.SettingsCache, which uses
 * LineageSettings.System.CONTENT_URI and LineageSettings.System.getInt().
 *
 * On a generic device there is no LineageOS settings provider. This shim
 * keeps the real provider URI, attempts a genuine read against it, and
 * falls back to the caller's default when the provider is absent (the
 * normal case off LineageOS). It lets the generic build drop the
 * org.lineageos.platform dependency entirely.
 */

package lineageos.providers;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;

/** Shim of lineageos.providers.LineageSettings (generic build only). */
public class LineageSettings {

    /** Shim of lineageos.providers.LineageSettings.System. */
    public static class System {
        public static final Uri CONTENT_URI = Uri.parse("content://lineageos.settings/system");

        /** Key for the taskbar enable setting (as in the LineageOS SDK). */
        public static final String ENABLE_TASKBAR = "enable_taskbar";

        /** Returns the Uri for the setting with the given name. */
        public static Uri getUriFor(String name) {
            return Uri.withAppendedPath(CONTENT_URI, name);
        }

        /**
         * Reads an int setting from the LineageOS system settings provider.
         * Returns {@code def} when the provider does not exist or has no
         * value for {@code name} -- always the case on non-LineageOS devices.
         */
        public static int getInt(ContentResolver resolver, String name, int def) {
            try {
                Uri uri = Uri.withAppendedPath(CONTENT_URI, name);
                try (Cursor cursor = resolver.query(uri, null, null, null, null)) {
                    if (cursor != null && cursor.moveToFirst()) {
                        int idx = cursor.getColumnIndex("value");
                        if (idx >= 0 && !cursor.isNull(idx)) {
                            return cursor.getInt(idx);
                        }
                    }
                }
            } catch (Exception ignored) {
                // Provider absent (generic device) or unreadable: use default.
            }
            return def;
        }
    }
}
