package com.sonara.shared.db

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DatabaseFileMigrationTest {
    private fun sqliteBytes(payload: String): ByteArray =
        "SQLite format 3\u0000".toByteArray() + payload.toByteArray()

    @Test
    fun copiesLegacyDatabaseAndSidecarsKeepingLegacy() {
        val dir = Files.createTempDirectory("sonara-db-migration").toFile()
        try {
            val legacy = File(dir, "song.db").apply { writeBytes(sqliteBytes("library")) }
            File(dir, "song.db-wal").writeBytes(sqliteBytes("wal"))
            val target = File(dir, "sonara.db")

            val opened = migrateLegacyDatabaseFile(target, listOf(legacy))

            assertEquals(target, opened)
            assertContentEquals(legacy.readBytes(), target.readBytes())
            assertTrue(File(dir, "song.db-wal").isFile)
            assertTrue(File(dir, "sonara.db-wal").isFile)
            assertTrue(legacy.isFile, "legacy must stay until Room opens the new file")
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun existingTargetWinsAndMissingLegacyIsNoOp() {
        val dir = Files.createTempDirectory("sonara-db-migration").toFile()
        try {
            val target = File(dir, "sonara.db").apply { writeBytes(sqliteBytes("current")) }
            val legacy = File(dir, "song.db").apply { writeBytes(sqliteBytes("old")) }
            assertEquals(target, migrateLegacyDatabaseFile(target, listOf(legacy)))
            assertContentEquals(sqliteBytes("current"), target.readBytes())

            val fresh = File(dir, "fresh/sonara.db")
            assertEquals(fresh, migrateLegacyDatabaseFile(fresh, listOf(File(dir, "missing.db"))))
            assertFalse(fresh.exists())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun invalidTargetIsRecopiedFromLegacy() {
        val dir = Files.createTempDirectory("sonara-db-migration").toFile()
        try {
            val legacy = File(dir, "song.db").apply { writeBytes(sqliteBytes("library")) }
            val target = File(dir, "sonara.db").apply { writeBytes(ByteArray(0)) }
            File(dir, "sonara.db-wal").writeBytes(sqliteBytes("stale"))

            val opened = migrateLegacyDatabaseFile(target, listOf(legacy))

            assertEquals(target, opened)
            assertContentEquals(legacy.readBytes(), target.readBytes())
            assertFalse(File(dir, "sonara.db-wal").exists(), "stale sidecar must not be replayed")
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun corruptLegacyFallsBackToLegacyFile() {
        val dir = Files.createTempDirectory("sonara-db-migration").toFile()
        try {
            val legacy = File(dir, "metrolist.db").apply { writeText("not a database at all........") }
            val target = File(dir, "sonara.db")

            val opened = migrateLegacyDatabaseFile(target, listOf(legacy))

            assertEquals(legacy, opened)
            assertFalse(target.exists(), "partial copy must be rolled back")
            assertTrue(legacy.isFile)
        } finally {
            dir.deleteRecursively()
        }
    }
}
