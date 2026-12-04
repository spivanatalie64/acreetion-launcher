/*
 * Acreetion Launcher -- feed panel (generic variant, issue #4).
 *
 * The generic variant's launcher activity: stock Launcher, except the
 * default -1 overlay is the Google-free FeedOverlayManager instead of
 * the stock no-op. The generic manifest points the HOME activity here;
 * no shared-source files are modified.
 */
package com.android.launcher3.acreetion;

import com.android.launcher3.Launcher;
import com.android.systemui.plugins.shared.LauncherOverlayManager;

public class AcreetionLauncher extends Launcher {

    @Override
    protected LauncherOverlayManager getDefaultOverlay() {
        return new FeedOverlayManager(this);
    }
}
