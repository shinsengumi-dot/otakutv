package com.gathin.tvhome;

import android.service.dreams.DreamService;

/**
 * Screensaver: the launcher's thin clock and date on black, over a slow ambient glow (ClockScene).
 * No network, no images: cheap enough for a 1 GB TV.
 */
public class ClockDream extends DreamService {

    private ClockScene scene;
    /** clock_flip: the glass flip clock in place of the thin clock; null when off. */
    private FlipClockView flip;

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(LauncherLocale.wrap(base));   // the theme's locale, as ClockActivity
    }

    @Override
    public void onAttachedToWindow() {
        super.onAttachedToWindow();
        setInteractive(false);   // any key wakes the TV back to where it was
        setFullscreen(true);
        setScreenBright(false);
        setContentView(R.layout.dream_clock);
        Config cfg = Config.load(this);
        ClockFormat.apply(getWindow().getDecorView(), cfg.clockFormat);
        if (cfg.clockFlip) {
            // The flip clock takes the thin clock's row; the date stays under it and the scene still drifts both.
            android.view.ViewGroup content = getWindow().getDecorView().findViewById(R.id.dreamContent);
            content.getChildAt(0).setVisibility(android.view.View.GONE);
            flip = new FlipClockView(this);
            flip.setDigitWidth(getResources().getDisplayMetrics().widthPixels * 0.075f);
            content.addView(flip, 0);
        }
        scene = new ClockScene(getWindow().getDecorView());
        scene.useHomeWallpaper(this);
    }

    @Override
    public void onDreamingStarted() {
        super.onDreamingStarted();
        scene.start();
        if (flip != null) flip.start();
    }

    @Override
    public void onDreamingStopped() {
        scene.stop();
        if (flip != null) flip.stop();
        super.onDreamingStopped();
    }

    @Override
    public void onDetachedFromWindow() {
        if (scene != null) scene.stop();
        super.onDetachedFromWindow();
    }
}
