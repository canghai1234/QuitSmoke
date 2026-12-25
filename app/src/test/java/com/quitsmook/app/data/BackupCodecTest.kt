package com.quitsmook.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class BackupCodecTest {
    @Test
    fun canonicalJsonSortsObjectKeysLikeQt() {
        val value = linkedMapOf(
            "version" to 1L,
            "app" to "QuitSmook",
            "data" to linkedMapOf(
                "settings" to listOf(linkedMapOf("value" to "20", "key" to "dailyCigarettes")),
            ),
        )
        assertEquals(
            """{"app":"QuitSmook","data":{"settings":[{"key":"dailyCigarettes","value":"20"}]},"version":1}""",
            BackupCodec.canonical(value),
        )
    }

    @Test
    fun canonicalJsonKeepsUtf8AndEscapesControls() {
        val value = mapOf("note" to "今天 \"很好\"\n下一行", "path" to "a/b\\c")
        assertEquals(
            """{"note":"今天 \"很好\"\n下一行","path":"a/b\\c"}""",
            BackupCodec.canonical(value),
        )
    }

    @Test
    fun canonicalNumbersDoNotKeepTrailingDecimals() {
        assertEquals("25", BackupCodec.canonical(25.0))
        assertEquals("0.125", BackupCodec.canonical(0.125))
        assertEquals("[1,2,3]", BackupCodec.canonical(listOf(1, 2L, 3.0)))
    }

    @Test
    fun sha256MatchesKnownVector() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            BackupCodec.sha256Hex("abc"),
        )
    }
}
