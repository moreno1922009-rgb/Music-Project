package com.mochyy.mochymusic.account

import org.junit.Assert.assertEquals
import org.junit.Test

class OceansAuthReturnTest {
    @Test fun acceptsOneCodeWithoutModifyingIt() {
        for (code in listOf("a", "Ab-c_d1", "x".repeat(512))) {
            assertEquals(code, returnedAuthCode(listOf(code), false))
        }
    }

    @Test fun errorOverridesEvenAValidCode() {
        assertEquals("", returnedAuthCode(listOf("valid"), true))
    }

    @Test fun rejectsMissingOrAmbiguousResults() {
        assertEquals("", returnedAuthCode(emptyList(), false))
        assertEquals("", returnedAuthCode(listOf("one", "two"), false))
        assertEquals("", returnedAuthCode(listOf("one", "one"), false))
    }

    @Test fun rejectsEmptyOversizedOrMalformedCodes() {
        for (code in listOf("", " ", " a", "x y", "x\ny", "x\u0000y", "x".repeat(513))) {
            assertEquals("", returnedAuthCode(listOf(code), false))
        }
    }
}
