package com.tejaswi.stickerbatch.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PackNamesTest {
    @Test
    fun namesMatchRegardlessOfCaseAndExtraWhitespace() {
        assertTrue(PackNames.match("My Reaction Pack", "  my   reaction pack  "))
    }

    @Test
    fun differentNamesRemainDistinct() {
        assertFalse(PackNames.match("Work Memes", "Weekend Memes"))
    }
}
