/*
 * Acreetion Launcher -- generic variant overlay.
 *
 * Reconstruction of frameworks/libs/systemui animationlib's
 * com.android.app.animation.Interpolators (audit items #5/#7), which the
 * base launcher sources use but which only exists inside a full AOSP tree.
 * Constants use the same standard curves as the AOSP original (material /
 * emphasized easing); helper methods implement the same progress-mapping
 * semantics. Generic build only -- the Soong/platform build links the real
 * library.
 */

package com.android.app.animation;

import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.Interpolator;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;

/** Standard interpolators used across Launcher (generic-build stub). */
public class Interpolators {

    public static final Interpolator LINEAR = new LinearInterpolator();

    public static final Interpolator ACCELERATE = new AccelerateInterpolator();
    public static final Interpolator ACCELERATE_1_5 = new AccelerateInterpolator(1.5f);
    public static final Interpolator ACCELERATE_2 = new AccelerateInterpolator(2f);

    public static final Interpolator ACCELERATE_DECELERATE =
            new AccelerateDecelerateInterpolator();

    public static final Interpolator DECELERATE = new DecelerateInterpolator();
    public static final Interpolator DECELERATE_1_5 = new DecelerateInterpolator(1.5f);
    public static final Interpolator DECELERATE_1_7 = new DecelerateInterpolator(1.7f);
    public static final Interpolator DECELERATE_2 = new DecelerateInterpolator(2f);
    public static final Interpolator DECELERATE_3 = new DecelerateInterpolator(3f);
    public static final Interpolator DECELERATE_QUINT = new PathInterpolator(0.22f, 0.61f, 0.36f, 1f);
    public static final Interpolator DECELERATED_EASE = new PathInterpolator(0f, 0f, 0.2f, 1f);

    public static final Interpolator EMPHASIZED = new PathInterpolator(0.05f, 0f, 0f, 1f);
    public static final Interpolator EMPHASIZED_ACCELERATE =
            new PathInterpolator(0.3f, 0f, 0.8f, 0.15f);
    public static final Interpolator EMPHASIZED_DECELERATE =
            new PathInterpolator(0.05f, 0.7f, 0.1f, 1f);

    /** Material "standard" easing, a.k.a. fast-out-slow-in. */
    public static final Interpolator FAST_OUT_SLOW_IN = new PathInterpolator(0.4f, 0f, 0.2f, 1f);
    public static final Interpolator STANDARD = new PathInterpolator(0.2f, 0f, 0f, 1f);

    /** Always at the final frame. */
    public static final Interpolator FINAL_FRAME = input -> 1f;
    /** Instant: never progresses. */
    public static final Interpolator INSTANT = input -> 0f;

    public static final Interpolator SCROLL = new PathInterpolator(0.25f, 0.46f, 0.45f, 0.94f);
    public static final Interpolator SCROLL_CUBIC = new PathInterpolator(0.33f, 0f, 0.67f, 1f);

    public static final Interpolator ZOOM_OUT = new PathInterpolator(0f, 0f, 0.2f, 1f);

    private Interpolators() {}

    /**
     * Returns an interpolator that plays only the [start, end] sub-range of
     * {@code interpolator}'s curve as input goes 0 -> 1.
     */
    public static Interpolator clampToProgress(Interpolator interpolator, float start, float end) {
        return input -> interpolator.getInterpolation(start + input * (end - start));
    }

    /**
     * Returns an interpolator that maps input in [start, end] onto the full
     * [0, 1] range of {@code interpolator}'s curve (clamped outside).
     */
    public static Interpolator mapToProgress(Interpolator interpolator, float start, float end) {
        return input -> {
            float t = (input - start) / (end - start);
            if (t < 0f) t = 0f;
            if (t > 1f) t = 1f;
            return interpolator.getInterpolation(t);
        };
    }

    /** Returns an interpolator that plays {@code interpolator} in reverse. */
    public static Interpolator reverse(Interpolator interpolator) {
        return input -> 1f - interpolator.getInterpolation(1f - input);
    }

    /** Interpolator suitable for scroll/fling animations at the given velocity. */
    public static Interpolator scrollInterpolatorForVelocity(float velocity) {
        return SCROLL_CUBIC;
    }
}
