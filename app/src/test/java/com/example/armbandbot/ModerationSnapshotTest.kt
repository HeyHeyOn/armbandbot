package com.heyheyon.armbandbot

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ModerationSnapshotTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun simultaneousPostAndReplyHoldsNeverOverwriteOneAnother() {
        val at = 1797900000000L
        val contents = listOf("post", "reply 81", "reply 82")
        val files = contents.map { saveModerationSnapshot(folder.root, "lab", "23", at, it) }
        assertEquals(contents, files.map { it.readText() })
        assertEquals(listOf(at, at + 1, at + 2), files.map { blockedSnapshotRecordedAtFromName(it.name) })
    }
}
