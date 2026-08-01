package com.codex.colorosaodlyrics;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import java.lang.ref.WeakReference;
import de.robv.android.xposed.XposedHelpers;

final class AodLayoutBinding {
    private final WeakReference<View> layout;
    private final WeakReference<TextView> content;

    private AodLayoutBinding(View layout, TextView content) {
        this.layout = new WeakReference<>(layout);
        this.content = new WeakReference<>(content);
    }

    static AodLayoutBinding create(Object object) {
        if (!(object instanceof View)) return null;
        TextView text = findContent((View) object);
        if (text == null) {
            call(object, "addRootView");
            call(object, "addMediaIcon");
            call(object, "addMediaContent");
            call(object, "addMediaAuthor");
            text = findContent((View) object);
        }
        if (text == null && object instanceof ViewGroup) {
            ViewGroup root = (ViewGroup) object;
            text = new TextView(root.getContext());
            text.setTextColor(0xFFFFFFFF);
            text.setTextSize(18);
            text.setGravity(Gravity.CENTER);
            int vertical = Math.round(4 * root.getResources().getDisplayMetrics().density);
            text.setPadding(0, vertical, 0, vertical);
            root.addView(text, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        if (text == null) return null;
        hide(field(object, "mAuthorView"));
        hide(field(object, "mMediaIcon"));
        hideOtherText((View) object, text);
        text.setGravity(Gravity.CENTER);
        text.setSingleLine(false);
        text.setHorizontallyScrolling(false);
        text.setMaxLines(2);
        text.setEllipsize(null);
        return new AodLayoutBinding((View) object, text);
    }

    void render(AodLyricState.Snapshot snapshot) {
        View root = layout.get();
        TextView text = content.get();
        if (root == null || text == null) return;
        text.setText(snapshot.visible ? snapshot.text : "");
        root.setVisibility(snapshot.visible ? View.VISIBLE : View.GONE);
    }

    boolean owns(Object object) { return layout.get() == object; }

    void clear() {
        TextView text = content.get();
        View root = layout.get();
        if (text != null) text.setText("");
        if (root != null) root.setVisibility(View.GONE);
        content.clear();
        layout.clear();
    }

    private static Object field(Object object, String name) {
        try { return XposedHelpers.getObjectField(object, name); }
        catch (Throwable error) { return null; }
    }

    private static void call(Object object, String name) {
        try { XposedHelpers.callMethod(object, name); }
        catch (Throwable ignored) {}
    }

    private static TextView findContent(View root) {
        String[] fields = {"mContentView", "contentView", "mTitleView", "titleView",
                "mMusicName", "musicName", "mTextView"};
        for (String name : fields) {
            Object value = field(root, name);
            if (value instanceof TextView) return (TextView) value;
        }
        return bestTextView(root, null);
    }

    private static TextView bestTextView(View view, TextView best) {
        if (view instanceof TextView) {
            TextView candidate = (TextView) view;
            if (best == null || score(candidate) > score(best)) best = candidate;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                best = bestTextView(group.getChildAt(i), best);
            }
        }
        return best;
    }

    private static int score(TextView view) {
        int score = Math.round(view.getTextSize());
        try {
            String name = view.getResources().getResourceEntryName(view.getId()).toLowerCase();
            if (name.contains("title") || name.contains("content") || name.contains("name")) score += 1000;
            if (name.contains("author") || name.contains("artist")) score -= 1000;
        } catch (Throwable ignored) {}
        return score;
    }

    private static void hideOtherText(View view, TextView keep) {
        if (view instanceof TextView && view != keep) view.setVisibility(View.GONE);
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                hideOtherText(group.getChildAt(i), keep);
            }
        }
    }

    private static void hide(Object object) {
        if (object instanceof View) ((View) object).setVisibility(View.GONE);
    }
}
