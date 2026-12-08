package app.oceans.music

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsTest {
    @Test fun sortsLinesAndAppliesOffsets() {
        val lines = parseLrc("[offset:-100]\n[00:03.050][00:01.5]Una ola\n[ar:Oceans]")
        assertEquals(listOf(1400L, 2950L), lines.map { it.start })
        assertEquals(listOf("Una ola", "Una ola"), lines.map { it.text })
        assertTrue(lines.all { it.words.isEmpty() })
    }

    @Test fun preservesTimedWordsAndVisibleText() {
        val line = parseLrc("[00:08.00]<00:08.00>Luces <00:08.85>sobre <00:09.55>el <00:10.05>agua").single()
        assertEquals("Luces sobre el agua", line.text)
        assertEquals(listOf(8000L, 8850L, 9550L, 10050L), line.words.map { it.start })
        assertEquals(line.text, line.words.joinToString("") { it.text })
    }
}
