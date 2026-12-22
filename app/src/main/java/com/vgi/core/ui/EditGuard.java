package com.vgi.core.ui;

import android.view.View;
import android.view.ViewTreeObserver;

import com.vgi.core.Session;

import java.util.ArrayList;

/**
 * FR-035: hides buttons that change farm records while the app is used by a read-only user.
 * Such buttons carry the tag {@link #TAG} (android:tag="edit" in a layout, or {@link #mark}).
 * The repository refuses the change anyway; hiding the button only spares the user a form that
 * cannot be saved. Re-checked on every layout, so buttons added or shown later are covered too.
 */
public final class EditGuard {
    public static final String TAG = "edit";

    private EditGuard() { }

    /** Tags a button made in code, and returns it. */
    public static <V extends View> V mark(V v) {
        v.setTag(TAG);
        if (!Session.canEdit()) v.setVisibility(View.GONE);
        return v;
    }

    /** Watches a screen's view for as long as it is on screen. */
    public static void watch(View root) {
        ViewTreeObserver.OnGlobalLayoutListener l = () -> hide(root);
        View.OnAttachStateChangeListener a = new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) {
                v.getViewTreeObserver().addOnGlobalLayoutListener(l);
                hide(v);
            }

            @Override public void onViewDetachedFromWindow(View v) {
                v.getViewTreeObserver().removeOnGlobalLayoutListener(l);
            }
        };
        root.addOnAttachStateChangeListener(a);
        // A view can already be on screen when the fragment reports it (FragmentManager attaches
        // it first for some transactions), and then no attach event follows.
        if (root.isAttachedToWindow()) a.onViewAttachedToWindow(root);
    }

    static void hide(View root) {
        if (Session.canEdit()) return;
        ArrayList<View> found = new ArrayList<>();
        collect(root, found);
        for (View v : found) if (v.getVisibility() != View.GONE) v.setVisibility(View.GONE);
    }

    private static void collect(View v, ArrayList<View> out) {
        if (TAG.equals(v.getTag())) out.add(v);
        if (v instanceof android.view.ViewGroup) {
            android.view.ViewGroup g = (android.view.ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) collect(g.getChildAt(i), out);
        }
    }
}
