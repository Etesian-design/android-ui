package com.bompotis.etesian.widgets

import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetFitTest {
    @Test fun aLowWidgetGivesItsRoomToTheItems() {
        assertEquals(WidgetFit(title = true, items = true, pictures = true), WidgetFit.of(300f, 180f, false))
        assertEquals(WidgetFit(title = false, items = true, pictures = false), WidgetFit.of(110f, 100f, false))
        assertEquals(WidgetFit(title = false, items = true, pictures = true), WidgetFit.of(300f, 180f, true))
        assertEquals(WidgetFit(title = false, items = false, pictures = true), WidgetFit.of(300f, 56f, true))
    }

    @Test fun theDayEndsAtMidnightWhereTheUserIs() {
        val z = ZoneId.of("Europe/Athens")
        val now = ZonedDateTime.of(2026, 10, 24, 23, 30, 0, 0, z)
        assertEquals(ZonedDateTime.of(2026, 10, 25, 0, 0, 0, 0, z).toInstant().toEpochMilli(), WidgetFit.nextDay(now.toInstant().toEpochMilli(), z))
    }
}
