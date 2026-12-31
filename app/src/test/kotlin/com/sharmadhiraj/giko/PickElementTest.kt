package com.sharmadhiraj.giko

import com.sharmadhiraj.giko.helper.pickElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PickElementTest {
    private val screen = mapOf(1 to "", 7 to "7", 8 to "4", 12 to "8", 15 to "5", 20 to "Delete", 21 to "Delete", 22 to "Storage, 45 GB used")

    @Test
    fun `the label wins over a mixed up number`() {
        assertEquals(12, pickElement(screen, 8, "8"))
        assertEquals(15, pickElement(screen, 99, "5"))
        assertEquals(8, pickElement(screen, 8, "4"))
    }

    @Test
    fun `accepts a part of a long label and elements without one`() {
        assertEquals(22, pickElement(screen, 22, "Storage"))
        assertEquals(1, pickElement(screen, 1, "search icon"))
        assertEquals(20, pickElement(screen, 20, ""))
        assertEquals(21, pickElement(screen, 21, "delete"))
    }

    @Test
    fun `refuses what does not fit`() {
        assertThrows(IllegalArgumentException::class.java) { pickElement(screen, 7, "Delete") }
        assertThrows(IllegalArgumentException::class.java) { pickElement(screen, 8, "Send") }
        assertThrows(IllegalArgumentException::class.java) { pickElement(screen, 99, "") }
    }
}
