/*
 * Copyright The Etesian Authors
 * SPDX-License-Identifier: AGPL-3.0-only
 */

package com.bompotis.etesian.controls;

import android.app.Activity;
import android.app.Application;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.content.res.TypedArray;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import android.view.inspector.WindowInspector;
import android.widget.AbsSeekBar;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.Switch;
import android.widget.TextView;

import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.List;

/**
 * The N9's switches, check boxes, radio buttons, sliders, progress bars, busy indicators, text fields and dialog
 * buttons in every window of an app, whichever library made them (the framework, AppCompat or Material). On an Etesian
 * phone the system does this for other people's apps; Etesian's own apps carry it, so they look the same on any phone.
 *
 * <pre>
 * EtesianControls.install(application, 0xFF1885DE);
 * </pre>
 *
 * A control that is meant to look otherwise: {@link #leave}.
 */
public final class EtesianControls {
    private static final String TAG = "EtesianControls";

    private final int mAccent;

    private EtesianControls(int accent) {
        mAccent = accent;
    }

    /** Styles all windows [app] opens from now on; [accent] is the app's colour (a switch that is on...). */
    public static void install(Application app, int accent) {
        final EtesianControls c = new EtesianControls(accent);
        app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            // Not onActivityCreated: asking for the decor before the app's setContentView breaks its requestWindowFeature.
            @Override public void onActivityPostCreated(Activity a, Bundle b) { c.watch(a.getWindow().getDecorView()); }
            @Override public void onActivityStarted(Activity a) { c.watch(a.getWindow().getDecorView()); }
            @Override public void onActivityCreated(Activity a, Bundle b) {}
            @Override public void onActivityResumed(Activity a) {}
            @Override public void onActivityPaused(Activity a) {}
            @Override public void onActivityStopped(Activity a) {}
            @Override public void onActivitySaveInstanceState(Activity a, Bundle b) {}
            @Override public void onActivityDestroyed(Activity a) {}
        });
    }

    /** Styles [dialog] before it is first drawn (one the app does not pass here is styled as it takes the focus). */
    public static void apply(Dialog dialog, int accent) {
        if (dialog.getWindow() != null) new EtesianControls(accent).watch(dialog.getWindow().getDecorView());
    }

    /** The face of a button in [base]'s colour, for one the app draws itself. */
    public static android.graphics.drawable.Drawable button(android.content.Context c, int base) {
        return new Looks.Lit(c.getResources().getDisplayMetrics().density, base);
    }

    /** The design system's squircle in this box, for what an app draws itself; wider than tall, its halves at the ends. */
    public static android.graphics.Path squircle(float left, float top, float right, float bottom) {
        return Squircle.path(left, top, right, bottom);
    }

    /** A plain squircle in [colour] that fills its view: a badge, a small button's face. */
    public static android.graphics.drawable.Drawable shape(int colour) {
        return new Looks.Shape(colour);
    }

    /** What a row of segments (tabs) stands on. */
    public static android.graphics.drawable.Drawable segments(android.content.Context c) {
        return new Looks.Groove(c.getResources().getDisplayMetrics().density);
    }

    /** One segment's face: lit in [accent] when its view is selected. */
    public static android.graphics.drawable.Drawable segment(android.content.Context c, int accent) {
        return new Looks.Segment(c.getResources().getDisplayMetrics().density, accent);
    }

    /** [view], and what is in it, keeps its own look. */
    public static void leave(View view) {
        view.setTag(R.id.etesian_controls_leave, Boolean.TRUE);
    }

    private void watch(View root) {
        if (root.getTag(R.id.etesian_controls_done) != null) return;
        root.setTag(R.id.etesian_controls_done, Boolean.TRUE);
        final boolean[] dirty = {true};
        final ViewTreeObserver.OnGlobalLayoutListener laidOut = () -> dirty[0] = true;
        // Before each frame is drawn, what was added since the last one; when there was something, it is measured again
        // first. Each frame and not only after a layout: a list puts in the rows that scroll into view without one, and
        // their switches kept Android's look until something else on the page was laid out.
        final ViewTreeObserver.OnPreDrawListener draw = () -> {
            if (style(root)) {
                dirty[0] = true;
                return false;
            }
            if (!dirty[0]) return true;
            dirty[0] = false;
            if (Log.isLoggable(TAG, Log.DEBUG)) tell(root);
            return true;
        };
        // A dialog or a menu is a window of its own: it takes the focus from this one.
        final ViewTreeObserver.OnWindowFocusChangeListener focus = has -> {
            for (View w : WindowInspector.getGlobalWindowViews()) watch(w);
        };
        final Runnable add = () -> {
            final ViewTreeObserver o = root.getViewTreeObserver();
            o.addOnGlobalLayoutListener(laidOut);
            o.addOnPreDrawListener(draw);
            o.addOnWindowFocusChangeListener(focus);
        };
        add.run(); // moved to the window's own observer when the view is attached
        style(root);
    }

    /** For the checks (tools/check-controls.sh, "adb shell setprop log.tag.EtesianControls DEBUG"). */
    private static void tell(View root) {
        final List<String> stock = stock(root);
        Log.d(TAG, "window " + root.getContext().getClass().getSimpleName() + ": "
                + (stock.isEmpty() ? "all ours" : "stock " + stock));
    }

    /** Styles what is new under [v]; whether there was anything. */
    private boolean style(View v) {
        if (v.getTag(R.id.etesian_controls_leave) != null) return false;
        boolean any = false;
        if (v.getTag(R.id.etesian_controls_done) == null && isControl(v)) {
            v.setTag(R.id.etesian_controls_done, Boolean.TRUE);
            try {
                any = one(v);
            } catch (RuntimeException e) {
                Log.w(TAG, "could not style " + v.getClass().getName(), e);
            }
        }
        if (v instanceof ViewGroup) {
            final ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) any |= style(g.getChildAt(i));
        }
        return any;
    }

    private static boolean isControl(View v) {
        return v instanceof Button || v instanceof EditText || v instanceof ProgressBar
                || v instanceof android.widget.CheckedTextView;
    }

    private boolean one(View v) {
        final float d = v.getResources().getDisplayMetrics().density;
        if (v instanceof CompoundButton) return compound((CompoundButton) v, d);
        if (v instanceof ProgressBar) return bar((ProgressBar) v, d);
        if (v instanceof android.widget.CheckedTextView) return choice((android.widget.CheckedTextView) v, d);
        if (v instanceof EditText) return field((EditText) v, d);
        return button((Button) v, d);
    }

    private boolean compound(CompoundButton b, float d) {
        if (b instanceof Switch) {
            final Switch s = (Switch) b;
            s.setThumbTintList(null);
            s.setTrackTintList(null);
            s.setShowText(false);
            s.setThumbDrawable(new Looks.Knob(d));
            s.setTrackDrawable(new Looks.Track(d, mAccent));
            s.setSwitchMinWidth(Math.round(Looks.TRACK_W * d));
        } else if (isA(b, "androidx.appcompat.widget.SwitchCompat")) {
            call(b, "setThumbTintList", ColorStateList.class, null);
            call(b, "setTrackTintList", ColorStateList.class, null);
            call(b, "setShowText", boolean.class, false);
            call(b, "setThumbIconDrawable", Drawable.class, null); // MaterialSwitch's icon in the knob
            call(b, "setTrackDecorationDrawable", Drawable.class, null); // and its outline
            call(b, "setThumbDrawable", Drawable.class, new Looks.Knob(d));
            call(b, "setTrackDrawable", Drawable.class, new Looks.Track(d, mAccent));
            call(b, "setSwitchMinWidth", int.class, Math.round(Looks.TRACK_W * d));
            b.requestLayout();
        } else if ((b instanceof CheckBox || b instanceof RadioButton) && !isA(b, "com.google.android.material.chip.Chip")
                && b.getButtonDrawable() != null) {
            b.setButtonTintList(null);
            call(b, "setSupportButtonTintList", ColorStateList.class, null);
            call(b, "setButtonIconDrawable", Drawable.class, null); // MaterialCheckBox's own tick
            call(b, "setUseMaterialThemeColors", boolean.class, false);
            b.setButtonDrawable(new Looks.Box(d, b instanceof RadioButton, onDark(b), mAccent));
            b.requestLayout(); // in a list's row it was measured for Android's smaller box, and ours was cut off
        } else {
            return false;
        }
        b.refreshDrawableState(); // the new drawables start blank
        return true;
    }

    /** A row of a dialog's list of choices: its mark stands beside the words, or is the row's check mark. */
    private boolean choice(android.widget.CheckedTextView t, float d) {
        final Drawable[] at = t.getCompoundDrawablesRelative();
        final Drawable mark = t.getCheckMarkDrawable();
        if (mark == null && (at[0] == null || !at[0].isStateful())) return false;
        final boolean many = t.getParent() instanceof android.widget.AbsListView
                && ((android.widget.AbsListView) t.getParent()).getChoiceMode()
                        == android.widget.AbsListView.CHOICE_MODE_MULTIPLE;
        final Drawable box = new Looks.Box(d, !many, onDark(t), mAccent);
        if (mark != null) {
            t.setCheckMarkTintList(null);
            t.setCheckMarkDrawable(box);
        } else {
            t.setCompoundDrawableTintList(null);
            t.setCompoundDrawablesRelativeWithIntrinsicBounds(box, at[1], at[2], at[3]);
        }
        t.refreshDrawableState();
        return true;
    }

    private boolean bar(ProgressBar p, float d) {
        if (p instanceof AbsSeekBar) {
            final AbsSeekBar s = (AbsSeekBar) p;
            s.setProgressTintList(null);
            s.setProgressBackgroundTintList(null);
            s.setSecondaryProgressTintList(null);
            s.setThumbTintList(null);
            s.setSplitTrack(false);
            s.setProgressDrawable(new Looks.Bar(d, true, onDark(s), mAccent));
            s.setThumb(new Looks.Thumb(d));
            s.setThumbOffset(0);
            s.setMinHeight(Math.round(32 * d));
            s.setMaxHeight(Math.round(32 * d));
        } else if (p.isIndeterminate()) {
            final Drawable was = p.getIndeterminateDrawable();
            // a wide one is a bar that runs, not a wheel
            if (was == null || p.getWidth() > 2 * Math.max(1, p.getHeight())) return false;
            p.setIndeterminateTintList(null);
            p.setIndeterminateDrawable(new Looks.Busy(d, mAccent));
        } else {
            if (p.getProgressDrawable() == null) return false;
            p.setProgressTintList(null);
            p.setProgressBackgroundTintList(null);
            p.setProgressDrawable(new Looks.Bar(d, false, onDark(p), mAccent));
        }
        p.refreshDrawableState();
        return true;
    }

    /** Only a field with the library's own look (an underline, or Material's box): one the app drew is left. */
    private boolean field(EditText e, float d) {
        final View box = materialBox(e);
        if (box != null) call(box, "setBoxBackgroundMode", int.class, 0);
        else if (!(e.getBackground() instanceof InsetDrawable) && !(e.getBackground() instanceof RippleDrawable)) return false;
        final int side = Math.round(Looks.FIELD_H * d / 3), above = Math.round(8 * d);
        e.setBackground(new Looks.Field(d, onDark(e), mAccent));
        e.setBackgroundTintList(null);
        call(e, "setSupportBackgroundTintList", ColorStateList.class, null);
        e.setPaddingRelative(side, above, side, above);
        e.setMinimumHeight(Math.round(Looks.FIELD_H * d));
        e.refreshDrawableState();
        return true;
    }

    /** A dialog's buttons, when they are Android's plain words: grey ones and, for the main action, the accent. */
    private boolean button(Button b, float d) {
        final int id = b.getId();
        if (id != android.R.id.button1 && id != android.R.id.button2 && id != android.R.id.button3) return false;
        if (b.getBackgroundTintList() != null && (b.getBackgroundTintList().getDefaultColor() >>> 24) > 80) return false;
        if (b.getBackground() != null && !(b.getBackground() instanceof RippleDrawable)
                && !(b.getBackground() instanceof InsetDrawable)) return false; // drawn by the app
        final boolean main = id == android.R.id.button1, dark = onDark(b);
        final int base = main ? mAccent : dark ? 0xFF2A2A2A : 0xFFFFFFFF;
        final int text = main || dark ? 0xFFFFFFFF : 0xFF000000;
        if (isA(b, "com.google.android.material.button.MaterialButton")) {
            // it throws over a background that is not its own: the same colours and round ends through its settings
            b.setBackgroundTintList(ColorStateList.valueOf(base));
            call(b, "setCornerRadius", int.class, Math.round(Looks.BUTTON_H * d / 2));
        } else {
            b.setBackground(new Looks.Lit(d, base));
            b.setBackgroundTintList(null);
            call(b, "setSupportBackgroundTintList", ColorStateList.class, null);
        }
        final int side = Math.round(16 * d);
        b.setPaddingRelative(side, b.getPaddingTop(), side, b.getPaddingBottom());
        b.setStateListAnimator(null);
        b.setElevation(0);
        b.setAllCaps(false);
        b.setTypeface(Typeface.create(b.getTypeface(), Typeface.BOLD));
        b.setTextColor(new ColorStateList(new int[][] {{-android.R.attr.state_enabled}, {}},
                new int[] {(text & 0xFFFFFF) | 0x80000000, text}));
        if (b.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ((ViewGroup.MarginLayoutParams) b.getLayoutParams()).setMarginStart(Math.round(8 * d));
        }
        b.refreshDrawableState();
        return true;
    }

    /** Whether [v] stands on a dark page: its own words are light, or its theme's are. */
    private static boolean onDark(View v) {
        if (v instanceof TextView && !(v instanceof Button && !(v instanceof CompoundButton)) && ((TextView) v).length() > 0) {
            return Colours.isLight(((TextView) v).getCurrentTextColor());
        }
        final TypedArray a = v.getContext().obtainStyledAttributes(new int[] {android.R.attr.textColorPrimary});
        final int c = a.getColor(0, 0xFF000000);
        a.recycle();
        return Colours.isLight(c);
    }

    private static View materialBox(EditText e) {
        ViewParent p = e.getParent();
        for (int i = 0; i < 3 && p instanceof View; i++, p = p.getParent()) {
            if (isA(p, "com.google.android.material.textfield.TextInputLayout")) return (View) p;
        }
        return null;
    }

    private static boolean isA(Object o, String name) {
        for (Class<?> k = o.getClass(); k != null; k = k.getSuperclass()) if (name.equals(k.getName())) return true;
        return false;
    }

    /** Calls a public setter if this version of the widget's library has it. */
    private static void call(Object o, String name, Class<?> type, Object arg) {
        try {
            o.getClass().getMethod(name, type).invoke(o, arg);
        } catch (NoSuchMethodException e) {
            // nothing to undo
        } catch (IllegalAccessException | InvocationTargetException e) {
            Log.w(TAG, name, e);
        }
    }

    /**
     * For an app's tests: the controls on screen that still have Android's own look, as "class id" (empty: none).
     */
    public static List<String> stock(View root) {
        final List<String> out = new ArrayList<>();
        collect(root, out);
        return out;
    }

    private static void collect(View v, List<String> out) {
        if (v.getTag(R.id.etesian_controls_leave) != null || v.getVisibility() != View.VISIBLE) return;
        Drawable look = null;
        boolean control = true;
        if (v instanceof Switch) look = ((Switch) v).getTrackDrawable();
        else if (isA(v, "androidx.appcompat.widget.SwitchCompat")) {
            try {
                look = (Drawable) v.getClass().getMethod("getTrackDrawable").invoke(v);
            } catch (ReflectiveOperationException e) {
                // counted as stock
            }
        } else if (v instanceof CheckBox || v instanceof RadioButton) {
            look = ((CompoundButton) v).getButtonDrawable();
            control = look != null;
        } else if (v instanceof android.widget.CheckedTextView) {
            final android.widget.CheckedTextView t = (android.widget.CheckedTextView) v;
            look = t.getCheckMarkDrawable() != null ? t.getCheckMarkDrawable() : t.getCompoundDrawablesRelative()[0];
            control = look != null && look.isStateful();
        } else if (v instanceof ProgressBar) {
            final ProgressBar p = (ProgressBar) v;
            look = p.isIndeterminate() ? p.getIndeterminateDrawable() : p.getProgressDrawable();
        } else if (v instanceof EditText) {
            look = v.getBackground();
            control = look instanceof InsetDrawable || look instanceof RippleDrawable;
        } else control = false;
        if (control && !(look instanceof Looks.Base)) {
            String id = "";
            if (v.getId() != View.NO_ID) {
                try {
                    id = " " + v.getResources().getResourceEntryName(v.getId());
                } catch (android.content.res.Resources.NotFoundException e) {
                    // no name
                }
            }
            out.add(v.getClass().getSimpleName() + id);
        }
        if (v instanceof ViewGroup) {
            for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) collect(((ViewGroup) v).getChildAt(i), out);
        }
    }
}
