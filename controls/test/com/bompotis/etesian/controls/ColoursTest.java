package com.bompotis.etesian.controls;

import static org.junit.Assert.*;

import org.junit.Test;

public class ColoursTest {
    @Test public void aMixGoesFromOneToTheOther() {
        assertEquals(0xFF102030, Colours.mix(0xFF102030, 0xFFFFFFFF, 0f));
        assertEquals(0xFFFFFFFF, Colours.mix(0xFF102030, 0xFFFFFFFF, 1f));
        assertEquals(0xFF808080, Colours.mix(0xFF000000, 0xFFFFFFFF, .5f));
    }

    @Test public void lightWordsAreForDarkPages() {
        assertTrue(Colours.isLight(0xFFFFFFFF));
        assertTrue(Colours.isLight(0xFFC8C8C8));
        assertFalse(Colours.isLight(0xFF282828));
        assertFalse(Colours.isLight(0xFF6A6A6A));
    }

    @Test public void theShapeReachesItsEdges() {
        assertEquals(1f, Squircle.at(1), 0f);
        assertEquals(-1f, Squircle.at(-1), 0f);
        assertTrue(Squircle.at(Math.cos(Math.PI / 4)) > Math.cos(Math.PI / 4)); // fuller than a circle
    }
}
