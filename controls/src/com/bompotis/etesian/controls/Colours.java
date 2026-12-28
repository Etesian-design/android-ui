/*
 * Copyright The Etesian Authors
 * SPDX-License-Identifier: AGPL-3.0-only
 */

package com.bompotis.etesian.controls;

/** Colour sums, without android.graphics.Color so they run in plain unit tests. */
final class Colours {
    private Colours() {}

    static int mix(int c, int with, float f) {
        int out = 0xFF000000;
        for (int s = 0; s <= 16; s += 8) {
            out |= Math.round(((c >> s) & 0xFF) * (1 - f) + ((with >> s) & 0xFF) * f) << s;
        }
        return out;
    }

    /** Whether text of this colour is meant for a dark page. */
    static boolean isLight(int c) {
        return 0.299 * ((c >> 16) & 0xFF) + 0.587 * ((c >> 8) & 0xFF) + 0.114 * (c & 0xFF) > 140;
    }
}
