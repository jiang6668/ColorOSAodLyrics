package com.codex.colorosaodlyrics;

import android.content.BroadcastReceiver;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.MediaMetadata;
import android.graphics.drawable.Drawable;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.AttributeSet;
import android.view.View;
import android.widget.TextView;
import android.widget.ImageView;
import java.lang.reflect.Method;
import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public final class HookEntry implements IXposedHookLoadPackage {
    private static final String TAG = "ColorOSAodLyrics";
    private static final String TARGET =
            "com.oplusos.systemui.aod.aodclock.off.media.AodMediaLayout";
    private static final String LYRIC_VIEW_TAG = "Cslyric_LyricView";
    private static final String ACTION_TEST = "Codex_AOD_LYRIC";
    private static final AodLyricState STATE = new AodLyricState();
    private static volatile Handler mainHandler;
    private static final List<AodLayoutBinding> BINDINGS = new CopyOnWriteArrayList<>();
    private static final List<java.lang.ref.WeakReference<View>> PLUGIN_MEDIA_VIEWS =
            new CopyOnWriteArrayList<>();
    private static final List<java.lang.ref.WeakReference<View>> PLUGIN_CLOCK_VIEWS =
            new CopyOnWriteArrayList<>();
    private static volatile boolean lyricHookInstalled;
    private static volatile boolean receiverRegistered;
    private static volatile boolean toggleReceiverRegistered;
    private static volatile boolean screenReceiverRegistered;
    private static volatile String lastCapturedLyric = "";
    private static volatile boolean aodDescribed;
    private static volatile boolean pluginClockHooksInstalled;
    private static volatile boolean pluginMediaHookInstalled;
    private static volatile boolean marqueeLyricHookInstalled;
    private static volatile boolean clockCanvasHookInstalled;
    private static final long LYRIC_IDLE_TIMEOUT_MS = 5 * 60 * 1000L;
    private static final List<PendingHide> PENDING_IDLE_HIDES = new CopyOnWriteArrayList<>();
    private static volatile Context systemUiContext;
    private static volatile long lastLyricOutputAt;
    private static volatile long inactivityGeneration;

    @Override public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) {
        if (lpparam == null || !"com.android.systemui".equals(lpparam.packageName)) return;
        try {
            hookAodLayout(lpparam.classLoader);
            log("GM1913 AodMediaLayout hooks installed");
        } catch (Throwable error) {
            log("GM1913 hook unavailable: " + error);
            XposedBridge.log(error);
        }
        try {
            hookLyricViewDiscovery();
            hookAodPluginViews();
        } catch (Throwable error) {
            log("lyric discovery hook unavailable: " + error);
        }
        try {
            hookStatusIcons(lpparam.classLoader);
        } catch (Throwable error) {
            log("status icon hooks unavailable: " + error);
        }
        try {
            XposedHelpers.findAndHookMethod("com.android.systemui.SystemUIApplication",
                    lpparam.classLoader, "onCreate", new XC_MethodHook() {
                        @Override protected void afterHookedMethod(MethodHookParam param) {
                            if (param.thisObject instanceof Context) {
                                Context context = (Context) param.thisObject;
                                registerTestReceiver(context);
                                registerToggleReceiver(context);
                            }
                        }
                    });
        } catch (Throwable error) {
            log("SystemUI initialization hook unavailable: " + error);
        }
    }

    private static void hookAodLayout(ClassLoader loader) {
        Class<?> type = XposedHelpers.findClass(TARGET, loader);
        XposedHelpers.findAndHookConstructor(type, Context.class, AttributeSet.class, int.class,
                new XC_MethodHook() {
                    @Override protected void afterHookedMethod(MethodHookParam param) {
                        View layout = (View) param.thisObject;
                        Context context = layout.getContext();
                        registerTestReceiver(context);
                        registerToggleReceiver(context);
                        layout.post(() -> bindAodLayout(layout));
                    }
                });
        XposedHelpers.findAndHookMethod(type, "onPrimaryMetadataOrStateChanged",
                MediaMetadata.class, int.class, new XC_MethodHook() {
                    @Override protected void afterHookedMethod(MethodHookParam param) {
                        STATE.onPlaybackState((Integer) param.args[1], param.args[0] != null);
                        if (param.thisObject instanceof View) {
                            bindAodLayout((View) param.thisObject);
                        }
                        renderAll();
                    }
                });
        XposedHelpers.findAndHookMethod(type, "onMediaLayoutDestroy", new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam param) {
                for (AodLayoutBinding binding : BINDINGS) {
                    if (binding.owns(param.thisObject)) {
                        binding.clear();
                        BINDINGS.remove(binding);
                    }
                }
            }
        });
    }

    private static void bindAodLayout(View layout) {
        for (AodLayoutBinding existing : BINDINGS) {
            if (existing.owns(layout)) return;
        }
        AodLayoutBinding binding = AodLayoutBinding.create(layout);
        if (binding == null) {
            log("AodMediaLayout content unavailable after attach");
            describeAod(layout);
            return;
        }
        BINDINGS.add(binding);
        renderAll();
        log("AodMediaLayout bound after attach");
    }

    private static void hookRenderedLyricText() {
        XposedHelpers.findAndHookMethod(TextView.class, "setText", CharSequence.class,
                TextView.BufferType.class, new XC_MethodHook() {
                    @Override protected void afterHookedMethod(MethodHookParam param) {
                        CharSequence value = (CharSequence) param.args[0];
                        String text = value == null ? "" : value.toString().trim();
                        if (!"com.makino.cslyric.lyric.widget.MarqueeTextView"
                                .equals(param.thisObject.getClass().getName())) return;
                        if (!text.isEmpty() && !text.equals(lastCapturedLyric)) {
                            lastCapturedLyric = text;
                            onLyric(text);
                        }
                        clampMarqueeStart((View) param.thisObject);
                    }
                });
    }

    private static void hookStatusIcons(ClassLoader loader) {
        XposedHelpers.findAndHookMethod(View.class, "setVisibility", int.class,
                new XC_MethodHook() {
                    @Override protected void beforeHookedMethod(MethodHookParam param) {
                        View view = (View) param.thisObject;
                        String className = view.getClass().getName();
                        if (("com.oplus.egview.widget.AodMediaView".equals(className)
                                || TARGET.equals(className))
                                && STATE.snapshot().visible
                                && shouldKeepAod(view.getContext())) {
                            param.args[0] = View.VISIBLE;
                            view.post(view::invalidate);
                            return;
                        }
                        try {
                            String name = view.getResources().getResourceEntryName(view.getId());
                            if ("mobile_type".equals(name)) {
                                param.args[0] = View.GONE;
                            }
                        } catch (Throwable ignored) {}
                    }
                });
        XposedHelpers.findAndHookMethod(View.class, "setAlpha", float.class,
                new XC_MethodHook() {
                    @Override protected void beforeHookedMethod(MethodHookParam param) {
                        View view = (View) param.thisObject;
                        if (view.getClass().getName().endsWith("AodClockLayout")
                                && shouldKeepAod(view.getContext())
                                && (Float) param.args[0] < 0.82f) {
                            param.args[0] = 0.82f;
                        }
                    }
                });
        XC_MethodHook hideMobileType = new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam param) {
                View view = (View) param.thisObject;
                try {
                    if ("mobile_type".equals(view.getResources()
                            .getResourceEntryName(view.getId()))) {
                        view.setVisibility(View.GONE);
                    }
                } catch (Throwable ignored) {}
            }
        };
        XposedHelpers.findAndHookMethod(ImageView.class, "setImageResource", int.class,
                hideMobileType);
        XposedHelpers.findAndHookMethod(ImageView.class, "setImageDrawable", Drawable.class,
                hideMobileType);
        Class<?> battery = XposedHelpers.findClass(
                "com.oplusos.systemui.statusbar.widget.StatBatteryMeterView", loader);
        XC_MethodHook hideBattery = new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam param) {
                ((View) param.thisObject).setVisibility(View.GONE);
            }
        };
        XposedHelpers.findAndHookConstructor(battery, Context.class, hideBattery);
        XposedHelpers.findAndHookConstructor(battery, Context.class, AttributeSet.class, hideBattery);
        XposedHelpers.findAndHookConstructor(battery, Context.class, AttributeSet.class,
                int.class, hideBattery);

        Class<?> mobile = XposedHelpers.findClass(
                "com.oplusos.systemui.statusbar.OplusStatusBarMobileView", loader);
        XC_MethodHook hideHd = new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam param) {
                View root = (View) param.thisObject;
                hideHdRepeatedly(root);
            }
        };
        XposedHelpers.findAndHookConstructor(mobile, Context.class, hideHd);
        XposedHelpers.findAndHookConstructor(mobile, Context.class, AttributeSet.class, hideHd);
        XposedHelpers.findAndHookConstructor(mobile, Context.class, AttributeSet.class,
                int.class, hideHd);
        XposedHelpers.findAndHookMethod(mobile, "applyMobileState",
                "com.android.systemui.statusbar.phone.StatusBarSignalPolicy$MobileIconState",
                new XC_MethodHook() {
                    @Override protected void afterHookedMethod(MethodHookParam param) {
                        hideHdRepeatedly((View) param.thisObject);
                    }
                });
        log("status icon hide hooks installed");
    }

    private static void hideMobileType(View root) {
        String[] ids = {"mobile_type"};
        for (String name : ids) {
            int id = root.getResources().getIdentifier(name, "id", "com.android.systemui");
            View icon = id == 0 ? null : root.findViewById(id);
            if (icon != null) icon.setVisibility(View.GONE);
        }
    }

    private static void hideHdRepeatedly(View root) {
        Runnable hide = () -> {
            hideMobileType(root);
            String[] ids = {"mobile_volte", "mobile_hd", "volte", "hd_icon"};
            for (String name : ids) {
                int id = root.getResources().getIdentifier(name, "id", "com.android.systemui");
                View icon = id == 0 ? null : root.findViewById(id);
                if (icon != null) icon.setVisibility(View.GONE);
            }
            describeStatusTree(root);
        };
        root.post(hide);
        root.postDelayed(hide, 300);
        root.postDelayed(hide, 1500);
    }

    private static volatile boolean statusTreeDescribed;

    private static synchronized void describeStatusTree(View root) {
        if (statusTreeDescribed) return;
        statusTreeDescribed = true;
        StringBuilder result = new StringBuilder("mobile status tree:");
        appendStatusTree(root, result);
        log(result.toString());
    }

    private static void appendStatusTree(View view, StringBuilder result) {
        String id = "no-id";
        try { id = view.getResources().getResourceEntryName(view.getId()); }
        catch (Throwable ignored) {}
        result.append(' ').append(id).append(':')
                .append(view.getClass().getSimpleName()).append(':')
                .append(view.getVisibility()).append(';');
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                appendStatusTree(group.getChildAt(i), result);
            }
        }
    }

    private static void hookAodPluginViews() {
        XposedHelpers.findAndHookMethod(View.class, "onAttachedToWindow", new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam param) {
                View view = (View) param.thisObject;
                String name = view.getClass().getName();
                if ("com.oplus.egview.widget.AodMediaView".equals(name)) {
                    installPluginMediaHook(view);
                    PLUGIN_MEDIA_VIEWS.add(new java.lang.ref.WeakReference<>(view));
                    registerTestReceiver(view.getContext());
                    log("plugin AodMediaView attached");
                } else if (name.endsWith("AodClockLayout")) {
                    installPluginClockHooks(view);
                    installClockCanvasHook(view);
                    PLUGIN_CLOCK_VIEWS.add(new java.lang.ref.WeakReference<>(view));
                    scheduleAodMovement(view);
                    view.invalidate();
                } else if ("com.makino.cslyric.lyric.widget.MarqueeTextView".equals(name)) {
                    installMarqueeLyricHook(view);
                }
            }
        });
    }

    private static synchronized void installPluginMediaHook(View mediaView) {
        if (pluginMediaHookInstalled) return;
        try {
            Method onDraw = mediaView.getClass().getDeclaredMethod("onDraw", Canvas.class);
            onDraw.setAccessible(true);
            XposedBridge.hookMethod(onDraw, new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam param) {
                    AodLyricState.Snapshot snapshot = STATE.snapshot();
                    if (!snapshot.visible) return;
                    if (clockCanvasHookInstalled) {
                        param.setResult(null);
                        return;
                    }
                    View view = (View) param.thisObject;
                    Canvas canvas = (Canvas) param.args[0];
                    Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
                    paint.setColor(0xFFFFFFFF);
                    paint.setTextAlign(Paint.Align.CENTER);
                    String[] lines = snapshot.text.split("\\n", 2);
                    float density = view.getResources().getDisplayMetrics().density;
                    float scaledDensity = view.getResources().getDisplayMetrics().scaledDensity;
                    float availableWidth = Math.max(1f, view.getWidth() - 12f * density);
                    float availableHeight = Math.max(1f, view.getHeight() - 8f * density);
                    paint.setTextSize(22f * scaledDensity);
                    float widest = 0f;
                    for (String line : lines) widest = Math.max(widest, paint.measureText(line));
                    if (widest > availableWidth) {
                        paint.setTextSize(paint.getTextSize() * availableWidth / widest);
                    }
                    Paint.FontMetrics metrics = paint.getFontMetrics();
                    float lineHeight = metrics.descent - metrics.ascent;
                    float neededHeight = lineHeight * lines.length;
                    if (neededHeight > availableHeight) {
                        paint.setTextSize(paint.getTextSize() * availableHeight / neededHeight);
                        metrics = paint.getFontMetrics();
                        lineHeight = metrics.descent - metrics.ascent;
                    }
                    float centerY = view.getHeight() / 2f - (metrics.ascent + metrics.descent) / 2f;
                    if (lines.length == 1) {
                        canvas.drawText(lines[0], view.getWidth() / 2f, centerY, paint);
                    } else {
                        canvas.drawText(lines[0], view.getWidth() / 2f,
                                centerY - lineHeight / 2f, paint);
                        canvas.drawText(lines[1], view.getWidth() / 2f,
                                centerY + lineHeight / 2f, paint);
                    }
                    view.setVisibility(View.VISIBLE);
                    param.setResult(null);
                }
            });
            Method onMeasure = mediaView.getClass().getDeclaredMethod(
                    "onMeasure", int.class, int.class);
            onMeasure.setAccessible(true);
            XposedBridge.hookMethod(onMeasure, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam param) {
                    View view = (View) param.thisObject;
                    float density = view.getResources().getDisplayMetrics().density;
                    int screenWidth = view.getResources().getDisplayMetrics().widthPixels;
                    int width = Math.min(Math.round(300f * density),
                            Math.round(screenWidth * 0.88f));
                    int height = Math.round(72f * density);
                    XposedHelpers.callMethod(view, "setMeasuredDimension", width, height);
                }
            });
            pluginMediaHookInstalled = true;
            log("plugin AodMediaView canvas hook installed");
        } catch (Throwable error) {
            log("plugin AodMediaView canvas hook failed: " + error);
        }
    }

    private static synchronized void installPluginClockHooks(View clockLayout) {
        if (pluginClockHooksInstalled) return;
        boolean installed = false;
        for (Method method : clockLayout.getClass().getDeclaredMethods()) {
            String name = method.getName();
            if (!("hideClock".equals(name) || "hideDisplay".equals(name))
                    || method.getReturnType() != Void.TYPE) continue;
            method.setAccessible(true);
            XposedBridge.hookMethod(method, new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam param) {
                    if (param.thisObject instanceof View
                            && shouldKeepAod(((View) param.thisObject).getContext())) {
                        rememberIdleHide(method, (View) param.thisObject,
                                param.args == null ? new Object[0] : param.args.clone());
                        finishHideAfterWake(method, (View) param.thisObject,
                                param.args == null ? new Object[0] : param.args.clone());
                        param.setResult(null);
                    }
                }
            });
            installed = true;
        }
        pluginClockHooksInstalled = installed;
        log("plugin AOD lifetime hooks installed=" + installed);
    }

    private static final java.util.Map<View, Boolean> MOVING_AOD_VIEWS =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    private static final java.util.Map<View, Boolean> PENDING_WAKE_HIDES =
            java.util.Collections.synchronizedMap(new java.util.WeakHashMap<>());
    private static int aodPosition;
    private static volatile int currentAodPosition;

    private static void finishHideAfterWake(Method method, View layout, Object[] args) {
        if (PENDING_WAKE_HIDES.put(layout, Boolean.TRUE) != null) return;
        final int[] attempts = {0};
        final Runnable[] check = new Runnable[1];
        check[0] = () -> {
            if (!layout.isAttachedToWindow()) {
                PENDING_WAKE_HIDES.remove(layout);
                return;
            }
            PowerManager power = (PowerManager) layout.getContext()
                    .getSystemService(Context.POWER_SERVICE);
            if (power != null && power.isInteractive()) {
                PENDING_WAKE_HIDES.remove(layout);
                try {
                    XposedBridge.invokeOriginalMethod(method, layout, args);
                    log("completed deferred AOD hide after wake");
                } catch (Throwable error) {
                    log("deferred AOD hide failed: " + error);
                }
                return;
            }
            if (++attempts[0] >= 40) {
                PENDING_WAKE_HIDES.remove(layout);
                return;
            }
            layout.postDelayed(check[0], 25L);
        };
        layout.postDelayed(check[0], 25L);
    }

    private static void scheduleAodMovement(View layout) {
        if (MOVING_AOD_VIEWS.put(layout, Boolean.TRUE) != null) return;
        android.view.ViewParent parent = layout.getParent();
        while (parent instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) parent;
            group.setClipChildren(false);
            group.setClipToPadding(false);
            parent = group.getParent();
        }
        final Runnable[] movement = new Runnable[1];
        movement[0] = () -> {
            if (!layout.isAttachedToWindow()) {
                MOVING_AOD_VIEWS.remove(layout);
                return;
            }
            if (shouldKeepAod(layout.getContext())) {
                int position = aodPosition++ % 6;
                currentAodPosition = position;
                float[] vertical = {0.20f, 0.32f, 0.44f, 0.56f, 0.68f, 0.80f};
                int[] location = new int[2];
                layout.getLocationOnScreen(location);
                int screenWidth = layout.getResources().getDisplayMetrics().widthPixels;
                int screenHeight = layout.getResources().getDisplayMetrics().heightPixels;
                float currentCenterY = layout.getClass().getName().endsWith("AodClockLayout")
                        ? location[1] + screenHeight * 0.3175f
                        : location[1] + layout.getHeight() / 2f;
                layout.setTranslationX(0f);
                layout.setTranslationY(layout.getTranslationY()
                        + screenHeight * vertical[position] - currentCenterY);
                layout.invalidate();
                log("AOD lyric position=" + position + " centerY="
                        + Math.round(screenHeight * vertical[position]));
            }
            layout.postDelayed(movement[0], 60000L);
        };
        layout.post(movement[0]);
    }

    private static boolean shouldKeepAod(Context context) {
        if (!"1".equals(Settings.Secure.getString(
                context.getContentResolver(), AodToggleProtocol.ACTIVE_KEY))) return false;
        long outputAt = lastLyricOutputAt;
        if (outputAt == 0L
                || SystemClock.elapsedRealtime() - outputAt >= LYRIC_IDLE_TIMEOUT_MS) return false;
        PowerManager power = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        return power != null && !power.isInteractive();
    }

    private static void clampMarqueeStart(View view) {
        view.post(() -> {
            try {
                Field field = view.getClass().getDeclaredField("mLeftX");
                field.setAccessible(true);
                float inset = 2 * view.getResources().getDisplayMetrics().density;
                if (field.getFloat(view) < inset) {
                    field.setFloat(view, inset);
                    view.invalidate();
                }
            } catch (Throwable error) {
                log("marquee start clamp unavailable: " + error);
            }
        });
    }

    private static synchronized void describeAod(View layout) {
        if (aodDescribed) return;
        aodDescribed = true;
        Class<?> type = layout.getClass();
        StringBuilder fields = new StringBuilder("AOD fields:");
        for (Field field : type.getDeclaredFields()) {
            fields.append(' ').append(field.getName()).append(':')
                    .append(field.getType().getSimpleName()).append(';');
        }
        log(fields.toString());
        StringBuilder methods = new StringBuilder("AOD methods:");
        for (Method method : type.getDeclaredMethods()) {
            methods.append(' ').append(method.getName()).append(';');
        }
        log(methods.toString());
    }

    private static void hookLyricViewDiscovery() {
        XposedHelpers.findAndHookMethod(View.class, "setTag", Object.class, new XC_MethodHook() {
            @Override protected void afterHookedMethod(MethodHookParam param) {
                if (LYRIC_VIEW_TAG.equals(param.args[0])) installLyricHook(param.thisObject);
            }
        });
    }

    private static synchronized void installLyricHook(Object lyricView) {
        if (lyricHookInstalled || lyricView == null) return;
        try {
            Method method = lyricView.getClass().getDeclaredMethod("handleText", String.class);
            method.setAccessible(true);
            XposedBridge.hookMethod(method, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam param) {
                    onLyric((String) param.args[0]);
                    keepLyricInsideScreen((View) param.thisObject);
                }
            });
            Method progress = lyricView.getClass().getDeclaredMethod("updateProgress", int.class);
            progress.setAccessible(true);
            XposedBridge.hookMethod(progress, new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam param) {
                    View view = (View) param.thisObject;
                    String displayed = findDisplayedText(view, "");
                    if (!displayed.isEmpty() && !displayed.equals(lastCapturedLyric)) {
                        lastCapturedLyric = displayed;
                        onLyric(displayed);
                    }
                    keepLyricInsideScreen(view);
                }
            });
            installMarqueeLyricHook((View) lyricView);
            lyricHookInstalled = true;
            log("CSLyric handleText hook installed: " + lyricView.getClass().getName());
        } catch (Throwable error) {
            log("CSLyric handleText hook failed: " + error);
        }
    }

    private static void installMarqueeLyricHook(View view) {
        if (marqueeLyricHookInstalled) return;
        if ("com.makino.cslyric.lyric.widget.MarqueeTextView"
                .equals(view.getClass().getName())) {
            for (Method method : view.getClass().getDeclaredMethods()) {
                if (!"setLyric".equals(method.getName())
                        || method.getParameterTypes().length != 1) continue;
                method.setAccessible(true);
                XposedBridge.hookMethod(method, new XC_MethodHook() {
                    @Override protected void afterHookedMethod(MethodHookParam param) {
                        try {
                            Field type = param.thisObject.getClass().getDeclaredField("type");
                            type.setAccessible(true);
                            if (type.getInt(param.thisObject) != 0) return;
                            Object model = XposedHelpers.callMethod(
                                    param.thisObject, "getCurrentLyric");
                            Object text = model == null ? null
                                    : XposedHelpers.getObjectField(model, "text");
                            if (text instanceof String && !((String) text).trim().isEmpty()) {
                                onLyric((String) text);
                            }
                            clampMarqueeStart((View) param.thisObject);
                        } catch (Throwable error) {
                            log("setLyric capture failed: " + error);
                        }
                    }
                });
                marqueeLyricHookInstalled = true;
                log("CSLyric MarqueeTextView.setLyric hook installed");
                return;
            }
        }
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                installMarqueeLyricHook(group.getChildAt(i));
            }
        }
    }

    private static void onLyric(String lyric) {
        if (lyric != null && !lyric.trim().isEmpty()) {
            STATE.onPlaybackState(android.media.session.PlaybackState.STATE_PLAYING, true);
            lastLyricOutputAt = SystemClock.elapsedRealtime();
            Context context = systemUiContext;
            if (context != null) {
                Settings.Secure.putString(context.getContentResolver(),
                        AodToggleProtocol.LAST_LYRIC_KEY, lyric.trim());
                Settings.Secure.putString(context.getContentResolver(),
                        AodToggleProtocol.LAST_LYRIC_AT_KEY,
                        Long.toString(System.currentTimeMillis()));
                createOverride(context).resume();
                scheduleInactivityTimeout(context, lastLyricOutputAt);
            }
        }
        STATE.onLyric(lyric);
        renderAll();
        log("lyric updated");
    }

    private static void keepLyricInsideScreen(View lyricView) {
        lyricView.post(() -> {
            int inset = Math.round(2 * lyricView.getResources().getDisplayMetrics().density);
            int left = leftmostScreenX(lyricView, Integer.MAX_VALUE);
            if (left < inset) {
                lyricView.setTranslationX(lyricView.getTranslationX() + inset - left);
            }
        });
    }

    private static String findDisplayedText(View view, String best) {
        if (view.getVisibility() != View.VISIBLE) return best;
        if (view instanceof android.widget.TextView) {
            CharSequence text = ((android.widget.TextView) view).getText();
            if (text != null) {
                String candidate = text.toString().trim();
                if (candidate.length() > best.length()) best = candidate;
            }
        }
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                best = findDisplayedText(group.getChildAt(i), best);
            }
        }
        return best;
    }

    private static int leftmostScreenX(View view, int current) {
        if (view.getVisibility() == View.VISIBLE) {
            int[] location = new int[2];
            view.getLocationOnScreen(location);
            current = Math.min(current, location[0]);
        }
        if (view instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                current = leftmostScreenX(group.getChildAt(i), current);
            }
        }
        return current;
    }

    private static void registerTestReceiver(Context context) {
        if (receiverRegistered || context == null) return;
        synchronized (HookEntry.class) {
            if (receiverRegistered) return;
            context.getApplicationContext().registerReceiver(new BroadcastReceiver() {
                @Override public void onReceive(Context ignored, Intent intent) {
                    onLyric(intent == null ? null : intent.getStringExtra("lyric"));
                }
            }, new IntentFilter(ACTION_TEST));
            receiverRegistered = true;
        }
    }

    private static void registerToggleReceiver(Context context) {
        if (toggleReceiverRegistered || context == null) return;
        synchronized (HookEntry.class) {
            if (toggleReceiverRegistered) return;
            Context app = context.getApplicationContext();
            systemUiContext = app;
            app.registerReceiver(new BroadcastReceiver() {
                @Override public void onReceive(Context ignored, Intent intent) {
                    handleToggleCommand(app, intent);
                }
            }, new IntentFilter(AodToggleProtocol.ACTION_COMMAND),
                    AodToggleProtocol.PERMISSION, mainHandler());
            toggleReceiverRegistered = true;
            registerScreenReceiver(app);
            if (createOverride(app).isEnabledByModule()) {
                restoreRecentLyric(app);
                if (lastLyricOutputAt == 0L) {
                    lastLyricOutputAt = SystemClock.elapsedRealtime();
                }
                scheduleInactivityTimeout(app, lastLyricOutputAt);
            }
            log("all-day AOD command receiver registered");
        }
    }

    private static void registerScreenReceiver(Context context) {
        if (screenReceiverRegistered) return;
        synchronized (HookEntry.class) {
            if (screenReceiverRegistered) return;
            IntentFilter filter = new IntentFilter();
            filter.addAction(Intent.ACTION_SCREEN_OFF);
            context.registerReceiver(new BroadcastReceiver() {
                @Override public void onReceive(Context ignored, Intent intent) {
                    if (intent == null || !Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) {
                        return;
                    }
                    restoreRecentLyric(context);
                    mainHandler().postDelayed(() -> {
                        AodLyricState.Snapshot snapshot = STATE.snapshot();
                        if (!snapshot.visible || !shouldKeepAod(context)) return;
                        for (java.lang.ref.WeakReference<View> reference : PLUGIN_CLOCK_VIEWS) {
                            View view = reference.get();
                            if (view != null) {
                                view.setVisibility(View.VISIBLE);
                                view.setAlpha(Math.max(view.getAlpha(), 0.82f));
                                view.invalidate();
                            }
                        }
                        renderAll();
                        log("AOD lyric restored for new screen-off cycle");
                    }, 300L);
                }
            }, filter);
            screenReceiverRegistered = true;
        }
    }

    private static void handleToggleCommand(Context context, Intent intent) {
        AodSecureOverride override = createOverride(context);
        String command = intent == null ? null
                : intent.getStringExtra(AodToggleProtocol.EXTRA_COMMAND);
        boolean success;
        if (AodToggleProtocol.ENABLE.equals(command)) {
            success = override.enable();
            if (success) {
                lastLyricOutputAt = SystemClock.elapsedRealtime();
                scheduleInactivityTimeout(context, lastLyricOutputAt);
            }
        } else if (AodToggleProtocol.DISABLE.equals(command)) {
            success = override.disable();
            if (success) {
                inactivityGeneration++;
                lastLyricOutputAt = 0L;
                PENDING_IDLE_HIDES.clear();
                clearPersistedLyric(context);
            }
        }
        else success = AodToggleProtocol.QUERY.equals(command);
        sendToggleResult(context, success, override.isEnabledByModule(),
                success ? "" : "SystemUI could not update the secure setting");
    }

    private static AodSecureOverride createOverride(Context context) {
        ContentResolver resolver = context.getContentResolver();
        return new AodSecureOverride(new AodSecureOverride.Store() {
            public String get(String key) { return Settings.Secure.getString(resolver, key); }
            public boolean put(String key, String value) {
                return Settings.Secure.putString(resolver, key, value);
            }
            public boolean remove(String key) {
                return Settings.Secure.putString(resolver, key, null);
            }
        });
    }

    private static void sendToggleResult(Context context, boolean success,
            boolean enabled, String message) {
        Intent result = new Intent(AodToggleProtocol.ACTION_RESULT);
        result.setPackage("com.codex.colorosaodlyrics");
        result.putExtra(AodToggleProtocol.EXTRA_SUCCESS, success);
        result.putExtra(AodToggleProtocol.EXTRA_ENABLED, enabled);
        result.putExtra(AodToggleProtocol.EXTRA_MESSAGE, message);
        context.sendBroadcast(result);
    }

    private static void renderAll() {
        AodLyricState.Snapshot snapshot = STATE.snapshot();
        mainHandler().post(() -> {
            for (AodLayoutBinding binding : BINDINGS) binding.render(snapshot);
            for (java.lang.ref.WeakReference<View> reference : PLUGIN_MEDIA_VIEWS) {
                View view = reference.get();
                if (view == null) {
                    PLUGIN_MEDIA_VIEWS.remove(reference);
                } else {
                    if (snapshot.visible) view.setVisibility(View.VISIBLE);
                    view.invalidate();
                }
            }
            for (java.lang.ref.WeakReference<View> reference : PLUGIN_CLOCK_VIEWS) {
                View view = reference.get();
                if (view == null) PLUGIN_CLOCK_VIEWS.remove(reference);
                else view.invalidate();
            }
        });
    }

    private static synchronized void installClockCanvasHook(View clockView) {
        if (clockCanvasHookInstalled) return;
        Class<?> declaringClass = clockView.getClass();
        Method dispatchDraw = null;
        while (declaringClass != null && View.class.isAssignableFrom(declaringClass)) {
            try {
                dispatchDraw = declaringClass.getDeclaredMethod("dispatchDraw", Canvas.class);
                break;
            } catch (NoSuchMethodException ignored) {
                declaringClass = declaringClass.getSuperclass();
            }
        }
        if (dispatchDraw == null) {
            log("AOD clock dispatchDraw method unavailable");
            return;
        }
        dispatchDraw.setAccessible(true);
        final String hookedClass = declaringClass.getName();
        XposedBridge.hookMethod(dispatchDraw, new XC_MethodHook() {
                    @Override protected void afterHookedMethod(MethodHookParam param) {
                        View view = (View) param.thisObject;
                        if (!view.getClass().getName().endsWith("AodClockLayout")) return;
                        AodLyricState.Snapshot snapshot = STATE.snapshot();
                        if (!snapshot.visible || !shouldKeepAod(view.getContext())) return;
                        int[] location = new int[2];
                        view.getLocationOnScreen(location);
                        int screenWidth = view.getResources().getDisplayMetrics().widthPixels;
                        int screenHeight = view.getResources().getDisplayMetrics().heightPixels;
                        float[] vertical = {0.20f, 0.32f, 0.44f, 0.56f, 0.68f, 0.80f};
                        float centerX = screenWidth / 2f - location[0];
                        float centerY = screenHeight
                                * (vertical[currentAodPosition] + 0.03f) - location[1];
                        drawLyric((Canvas) param.args[0], view, snapshot.text,
                                centerX, centerY, screenWidth * 0.88f);
                    }
                });
        clockCanvasHookInstalled = true;
        log("AOD clock canvas lyric hook installed on " + hookedClass);
    }

    private static void drawLyric(Canvas canvas, View view, String text,
            float centerX, float centerY, float availableWidth) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(0xFFFFFFFF);
        paint.setTextAlign(Paint.Align.CENTER);
        paint.setFakeBoldText(true);
        paint.setTextSize(22f * view.getResources().getDisplayMetrics().scaledDensity);
        String[] lines = text.split("\\n", 2);
        float widest = 0f;
        for (String line : lines) widest = Math.max(widest, paint.measureText(line));
        if (widest > availableWidth) {
            paint.setTextSize(paint.getTextSize() * availableWidth / widest);
        }
        Paint.FontMetrics metrics = paint.getFontMetrics();
        float lineHeight = metrics.descent - metrics.ascent;
        Rect clip = new Rect();
        canvas.getClipBounds(clip);
        float firstOffset = lines.length == 1 ? 0f : -lineHeight / 2f;
        float lastOffset = lines.length == 1 ? 0f : lineHeight / 2f;
        float minBaseline = clip.top - metrics.ascent - firstOffset;
        float maxBaseline = clip.bottom - metrics.descent - lastOffset;
        float baseline = centerY - (metrics.ascent + metrics.descent) / 2f;
        baseline = Math.max(minBaseline, Math.min(maxBaseline, baseline));
        if (lines.length == 1) {
            canvas.drawText(lines[0], centerX, baseline, paint);
        } else {
            canvas.drawText(lines[0], centerX, baseline - lineHeight / 2f, paint);
            canvas.drawText(lines[1], centerX, baseline + lineHeight / 2f, paint);
        }
    }


    private static void rememberIdleHide(Method method, View view, Object[] args) {
        for (PendingHide pending : PENDING_IDLE_HIDES) {
            if (pending.view.get() == view && pending.method.equals(method)) return;
        }
        PENDING_IDLE_HIDES.add(new PendingHide(method, view, args));
        Context context = systemUiContext;
        if (context != null) scheduleInactivityTimeout(context, lastLyricOutputAt);
    }

    private static void scheduleInactivityTimeout(Context context, long outputAt) {
        if (outputAt == 0L) return;
        long generation = ++inactivityGeneration;
        long delay = Math.max(0L,
                LYRIC_IDLE_TIMEOUT_MS - (SystemClock.elapsedRealtime() - outputAt));
        mainHandler().postDelayed(() -> {
            if (generation != inactivityGeneration || outputAt != lastLyricOutputAt) return;
            if (SystemClock.elapsedRealtime() - outputAt < LYRIC_IDLE_TIMEOUT_MS) return;
            AodSecureOverride override = createOverride(context);
            if (!override.isEnabledByModule()) return;
            if (!override.suspend()) {
                log("failed to suspend AOD after lyric inactivity");
                return;
            }
            STATE.onPlaybackState(android.media.session.PlaybackState.STATE_STOPPED, false);
            clearPersistedLyric(context);
            renderAll();
            for (PendingHide pending : PENDING_IDLE_HIDES) pending.invoke();
            PENDING_IDLE_HIDES.clear();
            log("AOD suspended after five minutes without lyrics");
        }, delay);
    }

    private static void restoreRecentLyric(Context context) {
        ContentResolver resolver = context.getContentResolver();
        String lyric = Settings.Secure.getString(resolver, AodToggleProtocol.LAST_LYRIC_KEY);
        String timestamp = Settings.Secure.getString(
                resolver, AodToggleProtocol.LAST_LYRIC_AT_KEY);
        if (lyric == null || lyric.trim().isEmpty() || timestamp == null) return;
        try {
            long age = Math.max(0L, System.currentTimeMillis() - Long.parseLong(timestamp));
            if (age >= LYRIC_IDLE_TIMEOUT_MS) {
                clearPersistedLyric(context);
                return;
            }
            STATE.onLyric(lyric);
            STATE.onPlaybackState(android.media.session.PlaybackState.STATE_PLAYING, true);
            lastLyricOutputAt = SystemClock.elapsedRealtime() - age;
            log("restored recent lyric after SystemUI restart");
        } catch (NumberFormatException error) {
            clearPersistedLyric(context);
        }
    }

    private static void clearPersistedLyric(Context context) {
        ContentResolver resolver = context.getContentResolver();
        Settings.Secure.putString(resolver, AodToggleProtocol.LAST_LYRIC_KEY, null);
        Settings.Secure.putString(resolver, AodToggleProtocol.LAST_LYRIC_AT_KEY, null);
    }

    private static final class PendingHide {
        final Method method;
        final java.lang.ref.WeakReference<View> view;
        final Object[] args;

        PendingHide(Method method, View view, Object[] args) {
            this.method = method;
            this.view = new java.lang.ref.WeakReference<>(view);
            this.args = args;
        }

        void invoke() {
            View target = view.get();
            if (target == null) return;
            try {
                XposedBridge.invokeOriginalMethod(method, target, args);
            } catch (Throwable error) {
                log("idle AOD hide failed: " + error);
            }
        }
    }

    private static Handler mainHandler() {
        Handler current = mainHandler;
        if (current != null) return current;
        synchronized (HookEntry.class) {
            if (mainHandler == null) mainHandler = new Handler(Looper.getMainLooper());
            return mainHandler;
        }
    }

    private static void log(String message) {
        XposedBridge.log(TAG + ": " + message);
    }
}
