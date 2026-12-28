/*
 * Copyright The Etesian Authors
 * SPDX-License-Identifier: AGPL-3.0-only
 */

package com.bompotis.etesian.controls;

import android.graphics.Path;

/** The superellipse (n = 2.8) every Etesian shape is made of; wider than tall, its halves at the ends. */
final class Squircle {
    static final double N = 2.8;

    private Squircle() {}

    static Path path(float l, float t, float r, float b) {
        final Path p = new Path();
        final float h = b - t, w = r - l;
        if (w <= h + 0.5f) {
            arc(p, (l + r) / 2, (t + b) / 2, w / 2, h / 2, 0, 360, true);
        } else {
            final float ry = h / 2;
            arc(p, l + ry, t + ry, ry, ry, 90, 270, true);
            arc(p, r - ry, t + ry, ry, ry, 270, 450, false);
        }
        p.close();
        return p;
    }

    /** As [path], but a box taller than [h] keeps the corners a box of height [h] has, with straight sides between. */
    static Path tall(float l, float t, float r, float b, float h) {
        if (b - t <= h + 0.5f) return path(l, t, r, b);
        final Path top = path(l, t, r, t + h);
        final Path mid = new Path();
        mid.addRect(l, t + h / 2, r, b - h / 2, Path.Direction.CW);
        top.op(path(l, b - h, r, b), Path.Op.UNION);
        top.op(mid, Path.Op.UNION);
        return top;
    }

    /** x (or y) of the superellipse of radius 1 for a cosine (or sine). */
    static float at(double c) {
        return (float) (Math.signum(c) * Math.pow(Math.abs(c), 2.0 / N));
    }

    private static void arc(Path p, float cx, float cy, float rx, float ry, double from, double to, boolean move) {
        for (double a = from; a <= to + 0.001; a += 3) {
            final double th = Math.toRadians(a);
            final float x = cx + rx * at(Math.cos(th)), y = cy - ry * at(Math.sin(th));
            if (move) { p.moveTo(x, y); move = false; } else p.lineTo(x, y);
        }
    }
}
