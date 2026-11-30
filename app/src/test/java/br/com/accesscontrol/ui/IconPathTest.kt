package br.com.accesscontrol.ui

import br.com.accesscontrol.ui.components.expandArcFlags
import org.junit.Assert.assertEquals
import org.junit.Test

class IconPathTest {
    @Test fun splits_compact_arc_flags() {
        assertEquals("M22 16.9a2 2 0 0 1 -2.2 2 ", expandArcFlags("M22 16.9a2 2 0 01-2.2 2"))
        assertEquals("M3 12a9 9 0 1 0 9 -9 9.5 9.5 0 0 0 -6.6 2.7 L3 8",
            expandArcFlags("M3 12a9 9 0 109-9 9.5 9.5 0 00-6.6 2.7L3 8"))
    }
}
