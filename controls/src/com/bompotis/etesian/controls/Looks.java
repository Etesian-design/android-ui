/*
 * Copyright The Etesian Authors
 * SPDX-License-Identifier: AGPL-3.0-only
 */

package com.bompotis.etesian.controls;

import android.content.res.ColorStateList;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Animatable;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;

/**
 * The drawings, from the design system (etesian-design: HdSwitch, HdCheckBox, HdRadioButton, HdSlider, HdProgressBar,
 * HdBusyIndicator, HdButton, HdTextField) and the same as the Etesian system's own for other apps
 * (frameworks/base EtesianSwitchLook and friends). Tints an app or its theme sets are ignored: the colours are these.
 */
final class Looks {
    static final float TRACK_W = 42f, TRACK_H = 26f, KNOB = 18f, INSET = 3f; // measured on the N9
    static final float BOX = 28f, RIM = 2f, BUTTON_H = 40f, FIELD_H = 40f;
    static final int N9_BLUE = 0xFF1885DE;

    private Looks() {}

    abstract static class Base extends Drawable {
        final float mD;
        final Paint mPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        boolean mOn, mEnabled = true, mPressed, mFocused;
        int mAlpha = 255;

        Base(float d) { mD = d; }

        @Override public boolean isStateful() { return true; }

        @Override
        protected boolean onStateChange(int[] state) {
            boolean on = false, en = false, pr = false, fo = false;
            for (int s : state) {
                if (s == android.R.attr.state_checked) on = true;
                if (s == android.R.attr.state_enabled) en = true;
                if (s == android.R.attr.state_pressed) pr = true;
                if (s == android.R.attr.state_focused) fo = true;
            }
            final boolean changed = on != mOn || en != mEnabled || pr != mPressed || fo != mFocused;
            mOn = on;
            mEnabled = en;
            mPressed = pr;
            mFocused = fo;
            if (changed) invalidateSelf();
            return changed;
        }

        int alpha() { return mEnabled ? mAlpha : mAlpha / 2; }

        void fill(Canvas c, Path p, int colour) {
            mPaint.setShader(null);
            mPaint.setStyle(Paint.Style.FILL);
            mPaint.setColor(colour);
            mPaint.setAlpha((colour >>> 24) * alpha() / 255);
            c.drawPath(p, mPaint);
        }

        void shade(Canvas c, Path p, float top, float bottom, int[] colours, float[] at) {
            mPaint.setStyle(Paint.Style.FILL);
            mPaint.setColor(0xFF000000);
            mPaint.setShader(new LinearGradient(0, top, 0, bottom, colours, at, Shader.TileMode.CLAMP));
            mPaint.setAlpha(alpha());
            c.drawPath(p, mPaint);
            mPaint.setShader(null);
        }

        @Override public void setAlpha(int a) { mAlpha = a; invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter cf) {}
        @Override public void setTintList(ColorStateList tint) {}
        @Override public void setTintMode(PorterDuff.Mode mode) {}
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** A switch's track: dark when off, the accent lit from the top when on. */
    static final class Track extends Base {
        private final int mAccent;

        Track(float d, int accent) { super(d); mAccent = accent; }

        @Override public int getIntrinsicWidth() { return Math.round(TRACK_W * mD); }
        @Override public int getIntrinsicHeight() { return Math.round(TRACK_H * mD); }

        /** The knob travels inside this. */
        @Override
        public boolean getPadding(Rect p) {
            final int i = Math.round(INSET * mD);
            p.set(i, 0, i, 0);
            return true;
        }

        @Override
        public void draw(Canvas c) {
            final Rect b = getBounds();
            final float h = TRACK_H * mD, t = b.exactCenterY() - h / 2, i = mD * 0.75f;
            fill(c, Squircle.path(b.left, t, b.right, t + h), mOn ? Colours.mix(mAccent, 0xFF000000, .1f) : 0xFF181818);
            final Path in = Squircle.path(b.left + i, t + i, b.right - i, t + h - i);
            if (mOn) {
                shade(c, in, t, t + h, new int[] {Colours.mix(mAccent, 0xFFFFFFFF, .18f), mAccent,
                        Colours.mix(mAccent, 0xFF000000, .05f)}, new float[] {0f, .35f, 1f});
            } else {
                fill(c, in, 0xFF2D2E2D);
            }
        }
    }

    /** The knob: a white squircle; its box is the track's height, so it sits inset. */
    static final class Knob extends Base {
        Knob(float d) { super(d); }

        @Override public int getIntrinsicWidth() { return Math.round(KNOB * mD); }
        @Override public int getIntrinsicHeight() { return Math.round(TRACK_H * mD); }

        @Override
        public void draw(Canvas c) {
            final Rect b = getBounds();
            final float k = KNOB * mD / 2, x = b.exactCenterX(), y = b.exactCenterY();
            fill(c, Squircle.path(x - k, y - k, x + k, y + k), 0xFFFFFFFF);
        }
    }

    /** A check box, or a radio button: the same squircle with a smaller one in it. */
    static final class Box extends Base {
        private final boolean mRadio, mDark;
        private final int mAccent;

        Box(float d, boolean radio, boolean dark, int accent) {
            super(d);
            mRadio = radio;
            mDark = dark;
            mAccent = accent;
        }

        // 6dp around it, as the framework's own has
        @Override public int getIntrinsicWidth() { return Math.round((BOX + 12) * mD); }
        @Override public int getIntrinsicHeight() { return Math.round((BOX + 12) * mD); }

        @Override
        public void draw(Canvas c) {
            final Rect b = getBounds();
            final float s = BOX * mD, l = b.exactCenterX() - s / 2, t = b.exactCenterY() - s / 2, r = RIM * mD;
            fill(c, Squircle.path(l, t, l + s, t + s), mOn ? mAccent : mDark ? 0xFFC8C8C8 : 0xFF505050);
            fill(c, Squircle.path(l + r, t + r, l + s - r, t + s - r),
                    mOn && !mRadio ? mAccent : mDark ? 0xFF161616 : 0xFFFFFFFF);
            if (!mOn) return;
            if (mRadio) {
                final float m = 6 * mD, x = b.exactCenterX(), y = b.exactCenterY();
                fill(c, Squircle.path(x - m, y - m, x + m, y + m), mAccent);
                return;
            }
            final float u = s / 24f;
            final Path tick = new Path();
            tick.moveTo(l + 5 * u, t + 12.5f * u);
            tick.lineTo(l + 9.5f * u, t + 17 * u);
            tick.lineTo(l + 19 * u, t + 7 * u);
            mPaint.setStyle(Paint.Style.STROKE);
            mPaint.setStrokeWidth(3 * u);
            mPaint.setStrokeCap(Paint.Cap.ROUND);
            mPaint.setStrokeJoin(Paint.Join.ROUND);
            mPaint.setColor(0xFFFFFFFF);
            mPaint.setAlpha(alpha());
            c.drawPath(tick, mPaint);
        }
    }

    /** A flat squircle over the whole of its bounds. */
    static final class Shape extends Base {
        private final int mColour;

        Shape(int colour) {
            super(1);
            mColour = colour;
        }

        @Override
        public void draw(Canvas c) {
            final Rect b = getBounds();
            fill(c, Squircle.path(b.left, b.top, b.right, b.bottom), mColour);
        }

        @Override
        public void getOutline(android.graphics.Outline o) {
            final Rect b = getBounds();
            o.setPath(Squircle.path(b.left, b.top, b.right, b.bottom));
        }
    }

    /** A slider's groove (4dp, shaded inside) or a progress bar (6dp), filled with the accent to the level. */
    static final class Bar extends Base {
        private final boolean mGroove, mDark;
        private final int mAccent;

        Bar(float d, boolean groove, boolean dark, int accent) {
            super(d);
            mGroove = groove;
            mDark = dark;
            mAccent = accent;
        }

        @Override public int getIntrinsicHeight() { return Math.round((mGroove ? 4 : 6) * mD); }
        @Override protected boolean onLevelChange(int level) { invalidateSelf(); return true; }

        @Override
        public void draw(Canvas c) {
            final Rect b = getBounds();
            final float h = (mGroove ? 4 : 6) * mD, t = b.exactCenterY() - h / 2, rad = mGroove ? mD : h / 2;
            fill(c, bar(b.left, t, b.right, t + h, rad), mGroove ? 0xFF3A3A3A : mDark ? 0x29FFFFFF : 0x1F000000);
            final float x = b.left + b.width() * getLevel() / 10000f;
            if (x > b.left) fill(c, bar(b.left, t, Math.max(x, b.left + 2 * rad), t + h, rad), mAccent);
            if (mGroove) {
                shade(c, bar(b.left, t, b.right, t + h, rad), t, t + h, new int[] {0x80000000, 0}, null);
            }
        }

        private static Path bar(float l, float t, float r, float b, float rad) {
            final Path p = new Path();
            p.addRoundRect(l, t, r, b, rad, rad, Path.Direction.CW);
            return p;
        }
    }

    /** A slider's thumb: a 30dp white squircle lit from the top, on a soft shadow. */
    static final class Thumb extends Base {
        private final Paint mShadow = new Paint(Paint.ANTI_ALIAS_FLAG);

        Thumb(float d) {
            super(d);
            mShadow.setColor(0x80000000);
            mShadow.setMaskFilter(new BlurMaskFilter(2.5f * d, BlurMaskFilter.Blur.NORMAL));
        }

        @Override public int getIntrinsicWidth() { return Math.round(30 * mD); }
        @Override public int getIntrinsicHeight() { return Math.round(30 * mD); }

        @Override
        public void draw(Canvas c) {
            final Rect b = getBounds();
            final float s = 15 * mD * (mPressed ? 1.06f : 1f), x = b.exactCenterX(), y = b.exactCenterY();
            mShadow.setAlpha(alpha() / 2);
            c.drawPath(Squircle.path(x - s, y - s + 2 * mD, x + s, y + s + 2 * mD), mShadow);
            shade(c, Squircle.path(x - s, y - s, x + s, y + s), y - s, y + s,
                    new int[] {0xFFFFFFFF, 0xFFF1F1F2, 0xFFD6D6D9}, new float[] {0, .5f, 1});
        }
    }

    /** The busy indicator: a light segment running round a squircle's outline. */
    static final class Busy extends Base implements Animatable {
        private static final long ROUND_MS = 1100;
        private final int mAccent;
        private final PathMeasure mMeasure = new PathMeasure();
        private final Runnable mNext = this::invalidateSelf;
        private boolean mRunning;

        Busy(float d, int accent) { super(d); mAccent = accent; }

        @Override public int getIntrinsicWidth() { return Math.round(32 * mD); }
        @Override public int getIntrinsicHeight() { return Math.round(32 * mD); }

        @Override
        protected void onBoundsChange(Rect b) {
            final float s = Math.min(b.width(), b.height()) / 2f * .92f, x = b.exactCenterX(), y = b.exactCenterY();
            mMeasure.setPath(Squircle.path(x - s, y - s, x + s, y + s), true);
        }

        @Override
        public void draw(Canvas c) {
            final float len = mMeasure.getLength();
            if (len == 0) return;
            final Rect b = getBounds();
            mPaint.setStyle(Paint.Style.STROKE);
            mPaint.setStrokeWidth(Math.min(b.width(), b.height()) * .07f);
            mPaint.setStrokeCap(Paint.Cap.ROUND);
            mPaint.setColor(mAccent);
            mPaint.setAlpha(alpha() * 18 / 100);
            final Path p = new Path();
            mMeasure.getSegment(0, len, p, true);
            c.drawPath(p, mPaint);
            final float from = len * (SystemClock.uptimeMillis() % ROUND_MS) / ROUND_MS, to = from + len / 4;
            p.reset();
            mMeasure.getSegment(from, Math.min(to, len), p, true);
            if (to > len) mMeasure.getSegment(0, to - len, p, true);
            mPaint.setAlpha(alpha());
            c.drawPath(p, mPaint);
            if (mRunning) scheduleSelf(mNext, SystemClock.uptimeMillis() + 16);
        }

        @Override public void start() { mRunning = true; invalidateSelf(); }
        @Override public void stop() { mRunning = false; unscheduleSelf(mNext); }
        @Override public boolean isRunning() { return mRunning; }
    }

    /** A button: squircle ends, lit from the top; pressed, the light leaves. */
    static final class Lit extends Base {
        private final int mBase;

        Lit(float d, int base) { super(d); mBase = base; }

        @Override
        public void draw(Canvas c) {
            final Rect b = getBounds();
            // a 48dp touch target keeps a 40dp button in its middle; a taller one (two lines) fills it
            final float h = b.height() <= 56 * mD ? Math.min(b.height(), BUTTON_H * mD) : b.height();
            final float t = b.top + (b.height() - h) / 2, l = b.left + 2 * mD, r = b.right - 2 * mD;
            if (r - l < h) return;
            final boolean light = Colours.isLight(mBase);
            final int top = Colours.mix(mBase, 0xFFFFFFFF, .1f), bottom = Colours.mix(mBase, 0xFF000000, .12f);
            final Path p = Squircle.tall(l, t, r, t + h, BUTTON_H * mD);
            shade(c, p, t, t + h, mPressed ? new int[] {bottom, mBase} : new int[] {top, mBase, bottom}, null);
            mPaint.setStyle(Paint.Style.STROKE);
            mPaint.setStrokeWidth(Math.max(1f, mD));
            mPaint.setColor(Colours.mix(mBase, 0xFF000000, light ? .22f : .3f));
            mPaint.setAlpha(alpha());
            c.drawPath(p, mPaint);
        }

        @Override public int getMinimumHeight() { return Math.round(BUTTON_H * mD); }
    }

    /** A text field: a squircle-ended box with a faint shade inside its top; its edge is the accent while typing. */
    static final class Field extends Base {
        private final boolean mDark;
        private final int mAccent;

        Field(float d, boolean dark, int accent) { super(d); mDark = dark; mAccent = accent; }

        @Override
        public void draw(Canvas c) {
            final Rect b = getBounds();
            final float e = (mFocused ? 2f : 1f) * mD, i = e / 2, t = b.top + i;
            final Path p = Squircle.tall(b.left + i, t, b.right - i, b.bottom - i, FIELD_H * mD);
            fill(c, p, mDark ? 0xFF161616 : 0xFFFFFFFF);
            shade(c, p, t, t + 4 * mD, new int[] {0x0F000000, 0}, null);
            mPaint.setStyle(Paint.Style.STROKE);
            mPaint.setStrokeWidth(e);
            final int edge = mFocused ? mAccent : mDark ? 0x38FFFFFF : 0x2E000000;
            mPaint.setColor(edge);
            mPaint.setAlpha((edge >>> 24) * alpha() / 255);
            c.drawPath(p, mPaint);
        }
    }

    /** Behind a row of segments: a light groove with squircle ends. */
    static final class Groove extends Base {
        Groove(float d) { super(d); }

        @Override
        public void draw(Canvas c) {
            final Rect b = getBounds();
            final float i = mD / 2;
            final Path p = Squircle.tall(b.left + i, b.top + i, b.right - i, b.bottom - i, BUTTON_H * mD);
            shade(c, p, b.top, b.bottom, new int[] {0xFFF6F6F7, 0xFFEBEBEC, 0xFFD9D9DB}, null);
            mPaint.setStyle(Paint.Style.STROKE);
            mPaint.setStrokeWidth(mD);
            mPaint.setColor(0xFFB9B9BC);
            mPaint.setAlpha(alpha());
            c.drawPath(p, mPaint);
        }
    }

    /** One segment: the accent, lit, when it is the selected one; else nothing. */
    static final class Segment extends Base {
        private final int mAccent;
        private boolean mSelected;

        Segment(float d, int accent) { super(d); mAccent = accent; }

        @Override
        protected boolean onStateChange(int[] state) {
            boolean sel = false;
            for (int s : state) sel |= s == android.R.attr.state_selected;
            final boolean changed = sel != mSelected;
            mSelected = sel;
            if (changed) invalidateSelf();
            return super.onStateChange(state) | changed;
        }

        @Override
        public void draw(Canvas c) {
            final Rect b = getBounds();
            final Path p = Squircle.tall(b.left + mD, b.top + mD, b.right - mD, b.bottom - mD, BUTTON_H * mD);
            if (mSelected) {
                shade(c, p, b.top, b.bottom, new int[] {Colours.mix(mAccent, 0xFFFFFFFF, .18f), mAccent,
                        Colours.mix(mAccent, 0xFF000000, .08f)}, null);
            } else if (mPressed) {
                fill(c, p, 0x1F000000);
            }
        }
    }
}
