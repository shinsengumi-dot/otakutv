package com.gathin.tvhome;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.Rect;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.util.DisplayMetrics;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.io.File;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Displays and rotates a theme's local wallpaper images while Home is visible. */
final class WallpaperPlayer {
    private final FrameLayout root;
    private final ImageView image;
    /** The next picture while a fade or slide brings it in; null with wallpaper_transition none. */
    private final ImageView incoming;
    /** wallpaper_transition: none, fade or slide. */
    private final String transition;
    /** wallpaper_rotation_seconds: the player ticks itself instead of waiting for Home's minute tick. */
    private final boolean ownTick;
    private boolean animating;
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!active || closed) return;
            // The picture waits while the remote is in use: a change under a moving focus drops frames on small GPUs
            // and pulls the eye away from what is being chosen.
            long quiet = System.currentTimeMillis() - lastInput;
            if (quiet < INPUT_QUIET_MS) {
                root.postDelayed(this, INPUT_QUIET_MS - quiet + 50);
                return;
            }
            update();
            root.postDelayed(this, interval);
        }
    };
    private static final long INPUT_QUIET_MS = 2_500L;
    /** The last remote key press, from noteInput(); a seconds rotation waits until the remote has been still. */
    private long lastInput;
    /** dock_frost: a small blurred copy of the picture on screen, for the dock's frosted glass. */
    private final boolean frostEnabled;
    private Bitmap frost;
    private java.util.function.Consumer<Bitmap> frostListener;
    /** glass_lens: a clear software copy of the picture for LiquidLensView, swapped with the frost. */
    private final boolean lensEnabled;
    private Bitmap lens, lensPending;
    private java.util.function.Consumer<Bitmap> lensListener;
    static final int FROST_WIDTH = GlassConfig.FROST_WIDTH;
    private final int backgroundColor;
    private final List<File> files;
    private final long interval;
    private final String order;
    private final SharedPreferences preferences;
    private final ExecutorService decoder = Executors.newSingleThreadExecutor();
    private final Random random = new Random();
    private final int width;
    /** config wallpaper_true_color: ARGB_8888 instead of RGB_565. */
    private final Bitmap.Config bitmapConfig;
    private final int height;
    /** wallpaper_dim as an ARGB black, painted into each picture once instead of a full-screen shade view. */
    private final int dimColor;
    /** The picture on screen, released once the next one has been drawn. */
    private Bitmap current;
    private boolean active;
    private boolean closed;
    private boolean loading;
    private String displayed = "";
    /** wallpaper_captions: the shown picture's name from wallpapers/captions.txt; null when off or there are none. */
    private final TextView caption;
    private final Map<String, String> names;
    /** The grid is scrolled away from the dock, so the caption is faded out (scrolledAway). */
    private boolean captionAway;
    /** wallpaper_moods: the collection's groups by time of day; empty rotates through all of it. */
    private final Map<String, Set<String>> moods;
    /** config.xml latitude and longitude for the sun's times, and today's {sunrise, sunset} once worked out. */
    private final String latitude, longitude;
    private LocalDate sunDay;
    private int[] sun;

    WallpaperPlayer(Context context, FrameLayout root, Config config) {
        this.root = root;
        backgroundColor = config.backgroundColor;
        files = new ArrayList<>(config.wallpapers);
        interval = config.wallpaperRotationSeconds > 0 ? config.wallpaperRotationSeconds * 1_000L
                : config.wallpaperRotationMinutes * 60_000L;
        ownTick = config.wallpaperRotationSeconds > 0;
        transition = config.wallpaperTransition;
        frostEnabled = config.dockFrost;
        // Only where MainActivity builds the lens: a single row, with motion.
        lensEnabled = config.dockFrost && config.glassLens && config.singleRow && config.animations && !config.reducedMotion;
        bitmapConfig = config.wallpaperTrueColor ? Bitmap.Config.ARGB_8888 : Bitmap.Config.RGB_565;
        // The dim is painted into the picture (decode), so no full-screen shade layer is drawn on every frame.
        dimColor = config.wallpaperDim > 0 ? (config.wallpaperDim * 255 / 100) << 24 : 0;
        order = config.wallpaperOrder;
        preferences = context.getSharedPreferences("wallpaper_rotation", Context.MODE_PRIVATE);
        moods = config.wallpaperMoods;
        latitude = moods.isEmpty() ? "" : context.getString(R.string.latitude);
        longitude = moods.isEmpty() ? "" : context.getString(R.string.longitude);
        // Playback state belongs to one collection. Changing the collection starts from its first
        // picture instead of resuming a filename that belonged to the previous one.
        String collection = collectionKey(files);
        if (!collection.equals(preferences.getString("collection", ""))) {
            preferences.edit().putString("collection", collection)
                    .remove("image").remove("changed").apply();
        }
        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        width = metrics.widthPixels;
        height = metrics.heightPixels;
        image = new ImageView(context);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        names = config.wallpaperCaptions && config.wallpaperEnabled && !files.isEmpty()
                ? WallpaperCaptions.read(files.get(0).getParentFile()) : Collections.emptyMap();
        caption = names.isEmpty() ? null : makeCaption(context, root);
        if (config.wallpaperEnabled && !files.isEmpty()) {
            root.addView(image, 0, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }
        if (config.wallpaperEnabled && files.size() > 1 && !"none".equals(transition)) {
            incoming = new ImageView(context);
            incoming.setScaleType(ImageView.ScaleType.CENTER_CROP);
            incoming.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            incoming.setVisibility(View.GONE);
            root.addView(incoming, 1, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        } else {
            incoming = null;
        }
        if (config.wallpaperEnabled && !files.isEmpty()) showFirst();
    }

    /**
     * The picture Home opens with is decoded right here, on the main thread, as the single wallpaper always was:
     * Home's first frame already has it instead of drawing the plain colour and the picture popping in later.
     * Only the later changes of a rotation decode in the background.
     */
    private void showFirst() {
        String previous = preferences.getString("image", "");
        List<File> playable = playable();
        File first = WallpaperRotation.find(playable, previous);
        if (first == null) first = WallpaperRotation.pick(playable, previous, order, random);
        while (first != null) {
            Bitmap[] frostOut = new Bitmap[2];
            Bitmap bitmap = decode(first, frostOut);
            if (bitmap != null) {
                show(bitmap);
                lensPending = frostOut[1];
                setFrost(frostOut[0]);
                // The picture covers the whole screen: the root's plain colour under it is overdraw.
                root.setBackground(null);
                displayed = first.getName();
                showCaption(false);
                if (!displayed.equals(previous)) {
                    preferences.edit().putString("image", displayed)
                            .putLong("changed", System.currentTimeMillis()).apply();
                }
                return;
            }
            files.remove(first);   // unreadable or over 4K: try another, or keep the plain colour
            playable = playable();
            first = WallpaperRotation.pick(playable, previous, order, random);
        }
    }

    void start() {
        active = true;
        update();
        if (ownTick) {
            root.removeCallbacks(tick);
            root.postDelayed(tick, interval);
        }
    }

    void stop() {
        active = false;
        root.removeCallbacks(tick);
    }

    /** Drops the wallpaper texture when Home is hidden and Android asks the process to free memory. */
    void releaseForMemoryPressure() {
        if (current == null) return;
        finishTransition();
        image.setImageDrawable(null);
        // The renderer may still have a queued frame that references this hardware bitmap. Drop our references and
        // let Android reclaim its native buffer after rendering releases it instead of recycling it mid-frame.
        current = null;
        displayed = "";
        lensPending = null;
        setFrost(null);
        root.setBackgroundColor(backgroundColor);
    }

    /** The pictures the rotation picks from now: wallpaper_moods' group for the time of day, or the whole collection. */
    private List<File> playable() {
        if (moods.isEmpty()) return files;
        LocalDateTime now = LocalDateTime.now();
        if (!now.toLocalDate().equals(sunDay)) {
            sunDay = now.toLocalDate();
            sun = WallpaperMood.sun(sunDay, latitude, longitude, ZoneId.systemDefault());
        }
        return WallpaperMood.select(files, moods, WallpaperMood.timeOfDay(now.getHour() * 60 + now.getMinute(), sun[0], sun[1]));
    }

    void close() {
        active = false;
        closed = true;
        root.removeCallbacks(tick);
        decoder.shutdownNow();
    }

    void update() {
        if (!active || closed || loading || animating || files.isEmpty()) return;
        // Home's minute tick also calls this: a seconds rotation keeps its pause while the remote is in use.
        if (ownTick && System.currentTimeMillis() - lastInput < INPUT_QUIET_MS) return;
        String previous = preferences.getString("image", "");
        // A picture outside the time of day's group (the group changed) is replaced at once, not after the interval.
        List<File> playable = playable();
        File selected = WallpaperRotation.find(playable, previous);
        long changed = preferences.getLong("changed", 0);
        if (selected == null || WallpaperRotation.due(changed, System.currentTimeMillis(), interval)) {
            selected = WallpaperRotation.pick(playable, previous, order, random);
        }
        if (selected == null || selected.getName().equals(displayed)) return;
        File next = selected;
        loading = true;
        decoder.execute(() -> {
            Bitmap[] frostOut = new Bitmap[2];
            Bitmap bitmap = decode(next, frostOut);
            root.post(() -> {
                loading = false;
                if (closed || !active) {
                    if (bitmap != null) bitmap.recycle();
                    return;
                }
                if (bitmap == null) {
                    files.remove(next);
                    Log.w("TvHome.Wallpaper", "Skipping unreadable image: " + next.getName());
                    update();
                    return;
                }
                lensPending = frostOut[1];
                showAnimated(bitmap, frostOut[0]);
                displayed = next.getName();
                showCaption(true);
                if (!displayed.equals(previous) || changed == 0) {
                    preferences.edit().putString("image", displayed)
                            .putLong("changed", System.currentTimeMillis()).apply();
                }
            });
        });
    }

    /**
     * Small light text under the top-right buttons, above everything else and never focusable. It sits a gap
     * below the buttons' row rather than flush against it; the offset is fixed, so a taller top bar (font scale,
     * an extra date line) eats into that gap — and it has to stay clear of the clock block and of the tiles.
     */
    private static TextView makeCaption(Context context, FrameLayout root) {
        float dp = context.getResources().getDisplayMetrics().density;
        TextView text = new TextView(context);
        text.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        text.setTextColor(0xD9FFFFFF);
        text.setShadowLayer(6 * dp, 0, dp, 0xCC000000);
        // Room for the shadow (6 dp of blur, 1 dp down) inside the view: Home's root, and the layer a fade draws
        // through, cut everything at the view's edges, which left a hard-edged dark box around the text. The
        // margins below take the padding back, so the text stays where it was.
        int pad = Math.round(8 * dp);
        text.setPadding(pad, pad, pad, pad);
        // "Tanjiro Kamado | 竈門炭治郎" in captions.txt: a second, smaller line under the first.
        text.setMaxLines(2);
        text.setGravity(Gravity.END);
        text.setEllipsize(TextUtils.TruncateAt.END);
        text.setMaxWidth(Math.round(520 * dp) + 2 * pad);
        text.setFocusable(false);
        text.setAlpha(0f);
        try {
            text.setTypeface(UiFont.get(context, R.string.font_regular));
        } catch (Exception ignored) {
            // the system font is fine
        }
        FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.END);
        params.topMargin = Math.round(137 * dp) - pad;
        params.setMarginEnd(Math.round(62 * dp) - pad);
        // In a holder of its own, so scrolling can fade it (scrolledAway) without fighting the picture-change fade.
        FrameLayout holder = new FrameLayout(context);
        holder.addView(text, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        root.addView(holder, params);
        return text;
    }

    /**
     * Home scrolled away from the dock (true) or back to it (false). The caption sits on the screen, not in the
     * grid, so rows scrolled up under it would put the text over the tiles: it fades out while the grid is scrolled.
     */
    void scrolledAway(boolean away) {
        if (caption == null || away == captionAway) return;
        captionAway = away;
        View holder = (View) caption.getParent();
        holder.animate().cancel();
        holder.animate().alpha(away ? 0f : 1f).setDuration(away ? 150 : 300).start();
    }

    /** The displayed picture's name, faded across a change; a picture without a name hides the caption. */
    private void showCaption(boolean fade) {
        if (caption == null) return;
        String name = names.get(displayed);
        caption.animate().cancel();
        if (name == null) {
            caption.setAlpha(0f);
            return;
        }
        caption.setContentDescription(name);
        if (!fade || caption.getAlpha() == 0f) {
            caption.setText(twoLines(name));
            caption.setAlpha(1f);
            return;
        }
        caption.animate().alpha(0f).setDuration(250).withEndAction(() -> {
            caption.setText(twoLines(name));
            caption.animate().alpha(1f).setDuration(350).start();
        }).start();
    }

    /** "Latin | 日本語": the part after " | " goes on a second line, smaller and softer. */
    private static CharSequence twoLines(String name) {
        int bar = name.indexOf(" | ");
        if (bar < 0) return name;
        String first = name.substring(0, bar).trim(), second = name.substring(bar + 3).trim();
        SpannableString text = new SpannableString(first + '\n' + second);
        int start = first.length() + 1;
        text.setSpan(new RelativeSizeSpan(0.82f), start, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setSpan(new ForegroundColorSpan(0xB3FFFFFF), start, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return text;
    }

    /** Names plus sizes: enough to notice a different collection without hashing every image. */
    private static String collectionKey(List<File> images) {
        StringBuilder key = new StringBuilder();
        for (File file : images) key.append(file.getName()).append(':').append(file.length()).append(';');
        return key.toString();
    }

    /** Puts a picture on screen and releases the previous one after a frame has drawn the new one. */
    private void show(Bitmap bitmap) {
        Bitmap old = current;
        current = bitmap;
        // The wallpaper covers the whole root; avoid drawing the fallback colour under it.
        root.setBackground(null);
        image.setImageBitmap(bitmap);
        if (old != null && old != bitmap) image.postDelayed(old::recycle, 500);
    }

    /** A rotation's change: with wallpaper_transition, the new picture fades or slides in over the old one. */
    private void showAnimated(Bitmap bitmap, Bitmap nextFrost) {
        if (incoming == null || current == null) {
            show(bitmap);
            setFrost(nextFrost);
            return;
        }
        Bitmap old = current;
        current = bitmap;
        animating = true;
        // glass_lens: the lens fades out for the slide (its picture would otherwise stand still over the moving one)
        // and back in with the new picture when setFrost hands it over.
        if (lensEnabled && lensListener != null) lensListener.accept(null);
        incoming.setImageBitmap(bitmap);
        incoming.setVisibility(View.VISIBLE);
        Runnable end = () -> {
            image.setTranslationX(0f);
            image.setImageBitmap(bitmap);
            incoming.setVisibility(View.GONE);
            incoming.setImageDrawable(null);
            incoming.setAlpha(1f);
            incoming.setTranslationX(0f);
            animating = false;
            // The dock's glass changes once the slide is over. Swapped as the slide starts, its one software render
            // landed on the animation's first frames (80 % janky at rest on a Mali-450); a cross-fade redrew the grid
            // for its whole length (42 %). Here it costs one frame after the motion.
            setFrost(nextFrost);
            if (old != bitmap) image.postDelayed(old::recycle, 500);
        };
        if ("slide".equals(transition)) {
            incoming.setAlpha(1f);
            incoming.setTranslationX(width);
            image.animate().translationX(-width).setDuration(800)
                    .setInterpolator(new DecelerateInterpolator(1.5f)).start();
            incoming.animate().translationX(0f).setDuration(800)
                    .setInterpolator(new DecelerateInterpolator(1.5f)).withEndAction(end).start();
        } else {
            incoming.setTranslationX(0f);
            incoming.setAlpha(0f);
            incoming.animate().alpha(1f).setDuration(900).withEndAction(end).start();
        }
    }

    /** Ends a running fade or slide at once, so the view holds the current picture alone. */
    private void finishTransition() {
        if (incoming == null || !animating) return;
        image.animate().cancel();
        incoming.animate().cancel();
        image.setTranslationX(0f);
        if (current != null) image.setImageBitmap(current);
        incoming.setVisibility(View.GONE);
        incoming.setImageDrawable(null);
        incoming.setAlpha(1f);
        incoming.setTranslationX(0f);
        animating = false;
    }

    /** Remote key pressed: a seconds rotation holds the next picture until the remote is still again. */
    void noteInput() {
        lastInput = System.currentTimeMillis();
    }

    /** dock_frost: called now with the current frost (or null) and again each time the picture changes. */
    void setFrostListener(java.util.function.Consumer<Bitmap> listener) {
        frostListener = listener;
        if (listener != null) listener.accept(frost);
    }

    /** glass_lens: called now with the current clear copy (or null) and again with each picture's. */
    void setLensListener(java.util.function.Consumer<Bitmap> listener) {
        lensListener = listener;
        if (listener != null) listener.accept(lens);
    }

    /** The clear copy for the lens: the picture as CENTER_CROP shows it, GlassConfig.LENS_SOURCE_WIDTH wide. */
    private Bitmap makeLens(Bitmap decoded) {
        int dw = decoded.getWidth(), dh = decoded.getHeight(), cw = dw, ch = dh;
        if ((long) dw * height > (long) dh * width) cw = (int) ((long) dh * width / height);
        else ch = (int) ((long) dw * height / width);
        int lw = GlassConfig.LENS_SOURCE_WIDTH, lh = Math.max(1, Math.round(lw * (float) height / width));
        Bitmap out = Bitmap.createBitmap(lw, lh, Bitmap.Config.ARGB_8888);
        new Canvas(out).drawBitmap(decoded, new Rect((dw - cw) / 2, (dh - ch) / 2, (dw + cw) / 2, (dh + ch) / 2),
                new Rect(0, 0, lw, lh), new Paint(Paint.FILTER_BITMAP_FLAG));
        return out;
    }

    private void setFrost(Bitmap next) {
        if (lensEnabled) {
            lens = lensPending;   // never recycled, like the frost: a display list may still hold the old one
            if (lensListener != null) lensListener.accept(lens);
        }
        // Never recycled: a display list can still hold the old one, and at 160x90 it is about 56 KB.
        frost = next;
        if (frostListener != null) frostListener.accept(next);
    }

    /**
     * The picture as CENTER_CROP shows it, shrunk to 160 px wide at the screen's shape, saturated a little and
     * box-blurred three times: drawn back over the dock at screen size, it reads as frosted glass over the picture.
     */
    private Bitmap makeFrost(Bitmap decoded) {
        int dw = decoded.getWidth(), dh = decoded.getHeight();
        int cw = dw, ch = dh;
        if ((long) dw * height > (long) dh * width) cw = (int) ((long) dh * width / height);
        else ch = (int) ((long) dw * height / width);
        int fw = FROST_WIDTH, fh = Math.max(1, Math.round(FROST_WIDTH * (float) height / width));
        Bitmap small = Bitmap.createBitmap(fw, fh, Bitmap.Config.ARGB_8888);
        Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        ColorMatrix saturate = new ColorMatrix();
        saturate.setSaturation(GlassConfig.FROST_SATURATION);
        paint.setColorFilter(new ColorMatrixColorFilter(saturate));
        Rect src = new Rect((dw - cw) / 2, (dh - ch) / 2, (dw + cw) / 2, (dh + ch) / 2);
        new Canvas(small).drawBitmap(decoded, src, new Rect(0, 0, fw, fh), paint);
        int[] px = new int[fw * fh];
        small.getPixels(px, 0, fw, 0, 0, fw, fh);
        FrostBlur.blur(px, fw, fh, GlassConfig.FROST_RADIUS, GlassConfig.FROST_PASSES);
        small.setPixels(px, 0, fw, 0, 0, fw, fh);
        return small;
    }

    private Bitmap decode(File file, Bitmap[] frostOut) {
        try {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(file.getPath(), options);
            int width = options.outWidth, height = options.outHeight;
            if (width <= 0 || height <= 0) return null;
            int sample = WallpaperSize.sampleSize(width, height, this.width, this.height);
            if (!WallpaperSize.accepted(width / sample, height / sample)) return null;
            options.inJustDecodeBounds = false;
            options.inSampleSize = sample;
            int[] scale = WallpaperSize.coverScale(width / sample, height / sample, this.width, this.height);
            if (scale != null) {
                options.inScaled = true;
                options.inDensity = scale[0];
                options.inTargetDensity = scale[1];
            }
            options.inPreferredConfig = bitmapConfig;
            // Into sRGB once, here. A photo with an Adobe RGB or Display P3 profile otherwise keeps that colour space
            // and the GPU converts the full-screen picture on every frame: ~90% late frames on a MiTV-MOOQ1 (Mali,
            // Android 10) against 0% for the same picture without the profile.
            options.inPreferredColorSpace = android.graphics.ColorSpace.get(android.graphics.ColorSpace.Named.SRGB);
            options.inMutable = dimColor != 0;
            Bitmap decoded = BitmapFactory.decodeFile(file.getPath(), options);
            if (decoded == null) return null;
            if (dimColor != 0) new Canvas(decoded).drawColor(dimColor);
            if (frostEnabled) {
                try {
                    frostOut[0] = makeFrost(decoded);
                    if (lensEnabled) frostOut[1] = makeLens(decoded);
                } catch (Exception | OutOfMemoryError ignored) {
                    frostOut[0] = null;   // the dock keeps its plain band
                }
            }
            // One copy in GPU memory instead of a software bitmap plus its texture; the decode stays off the UI
            // thread for rotations, and Home's return no longer uploads 4-8 MB to the GPU.
            Bitmap gpu = decoded.copy(Bitmap.Config.HARDWARE, false);
            if (gpu == null) return decoded;
            decoded.recycle();
            return gpu;
        } catch (Exception | OutOfMemoryError failure) {
            return null;
        }
    }
}
