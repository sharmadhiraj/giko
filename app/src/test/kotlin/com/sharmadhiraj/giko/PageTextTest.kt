package com.sharmadhiraj.giko

import com.sharmadhiraj.giko.helper.pickLines
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PageTextTest {
    private val page = "Mount Everest\n\n  Its height is   8,848.86 m.\nIt has many names.\nHillary and Tenzing made the first ascent in 1953.\nसगरमाथा नेपालमा छ।"

    @Test
    fun `returns the matching lines in their own order`() {
        assertEquals("Its height is 8,848.86 m.\nHillary and Tenzing made the first ascent in 1953.", pickLines(page, "first ascent, height"))
        assertEquals("सगरमाथा नेपालमा छ।", pickLines(page, "सगरमाथा"))
        assertTrue(pickLines(page, "price").startsWith("Nothing on this page"))
    }

    @Test
    fun `returns the start of a long page when nothing is wanted`() {
        assertEquals(5, pickLines(page, "").lines().size)
        assertTrue(pickLines("word ".repeat(9_000), "").length < 12_100)
    }
}
