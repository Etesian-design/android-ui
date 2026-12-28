package com.bompotis.etesian.widgets

import com.bompotis.etesian.theme.EtesianBackground
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WidgetLooksTest {
    @Test fun everyBackgroundCanBeChosenAndIsReadBack() {
        assertEquals(EtesianBackground.Style.values().toSet(), WidgetLooks.all.map { it.first }.toSet())
        EtesianBackground.Style.values().forEach { assertEquals(it, WidgetLooks.parse(it.name)) }
    }

    @Test fun withoutAChoiceItFollowsTheBackground() {
        assertNull(WidgetLooks.parse(null))
        assertNull(WidgetLooks.parse("A_LOOK_OF_ANOTHER_VERSION"))
    }
}
