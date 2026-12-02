/*
 * Acreetion Launcher -- generic variant overlay.
 *
 * The full TaskbarManager lives in quickstep (platform variant only). The
 * non-quickstep sources reference exactly one member of it:
 * DeviceProfile statically imports TaskbarManager.ENABLE_TASKBAR, the
 * settings Uri for the taskbar-enable setting. This overlay class carries
 * just that constant, defined exactly as in the quickstep original
 * (via the LineageSettings shim). Generic build only.
 */

package com.android.launcher3.taskbar;

import android.net.Uri;

import lineageos.providers.LineageSettings;

/** Holds the taskbar settings Uri referenced by the base sources. */
public class TaskbarManager {

    public static final Uri ENABLE_TASKBAR = LineageSettings.System.getUriFor(
            LineageSettings.System.ENABLE_TASKBAR);
}
