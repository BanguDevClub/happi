package com.cassiofernando.happi.data

import org.junit.Assert.assertEquals
import org.junit.Test

class BirthdayRepositoryTest {

    @Test
    fun `tag names are trimmed and inner whitespace collapsed`() {
        assertEquals("Family", BirthdayRepository.cleanTagName("  Family  "))
        assertEquals("Best friends", BirthdayRepository.cleanTagName("  Best   friends "))
    }
}
