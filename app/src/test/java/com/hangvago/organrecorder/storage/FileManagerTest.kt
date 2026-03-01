package com.hangvago.organrecorder.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for FileManager utility functions.
 *
 * Note: These tests cover the utility functions that don't require Android context.
 * For full FileManager testing, use instrumented tests with AndroidTest.
 */
class FileManagerTest {

    @Test
    fun `formatFileSize handles bytes correctly`() {
        assertEquals("0 B", formatFileSize(0))
        assertEquals("1 B", formatFileSize(1))
        assertEquals("500 B", formatFileSize(500))
        assertEquals("1023 B", formatFileSize(1023))
    }

    @Test
    fun `formatFileSize handles kilobytes correctly`() {
        assertEquals("1.0 KB", formatFileSize(1024))
        assertEquals("1.5 KB", formatFileSize(1536))
        assertEquals("10.0 KB", formatFileSize(10240))
        assertEquals("999.9 KB", formatFileSize(1023 * 1024))
    }

    @Test
    fun `formatFileSize handles megabytes correctly`() {
        assertEquals("1.0 MB", formatFileSize(1024 * 1024))
        assertEquals("1.5 MB", formatFileSize((1.5 * 1024 * 1024).toLong()))
        assertEquals("100.0 MB", formatFileSize(100L * 1024 * 1024))
        assertEquals("500.5 MB", formatFileSize((500.5 * 1024 * 1024).toLong()))
    }

    @Test
    fun `formatFileSize handles gigabytes correctly`() {
        assertEquals("1.0 GB", formatFileSize(1024L * 1024 * 1024))
        assertEquals("2.5 GB", formatFileSize((2.5 * 1024 * 1024 * 1024).toLong()))
        assertEquals("10.0 GB", formatFileSize(10L * 1024 * 1024 * 1024))
    }

    @Test
    fun `formatDuration handles seconds correctly`() {
        assertEquals("0:00", formatDuration(0))
        assertEquals("0:01", formatDuration(1000))
        assertEquals("0:30", formatDuration(30000))
        assertEquals("0:59", formatDuration(59000))
    }

    @Test
    fun `formatDuration handles minutes correctly`() {
        assertEquals("1:00", formatDuration(60000))
        assertEquals("1:30", formatDuration(90000))
        assertEquals("5:45", formatDuration(345000))
        assertEquals("59:59", formatDuration(3599000))
    }

    @Test
    fun `formatDuration handles hours correctly`() {
        assertEquals("1:00:00", formatDuration(3600000))
        assertEquals("1:30:00", formatDuration(5400000))
        assertEquals("2:15:30", formatDuration(8130000))
        assertEquals("10:05:03", formatDuration(36303000))
    }

    @Test
    fun `formatDuration handles long durations correctly`() {
        // 24 hours
        assertEquals("24:00:00", formatDuration(86400000))
        // 100 hours
        assertEquals("100:00:00", formatDuration(360000000))
    }

    @Test
    fun `AudioFileMetadata getExtension works correctly`() {
        val metadata = FileManager.AudioFileMetadata(
            uri = android.net.Uri.parse("content://test"),
            displayName = "test.mp3",
            size = 1024,
            mimeType = "audio/mpeg",
            duration = 30000,
            dateModified = System.currentTimeMillis()
        )

        assertEquals("mp3", metadata.getExtension())
    }

    @Test
    fun `AudioFileMetadata getExtension handles no extension`() {
        val metadata = FileManager.AudioFileMetadata(
            uri = android.net.Uri.parse("content://test"),
            displayName = "test",
            size = 1024,
            mimeType = "audio/mpeg",
            duration = 30000,
            dateModified = System.currentTimeMillis()
        )

        assertEquals("", metadata.getExtension())
    }

    @Test
    fun `AudioFileMetadata getExtension handles multiple dots`() {
        val metadata = FileManager.AudioFileMetadata(
            uri = android.net.Uri.parse("content://test"),
            displayName = "my.audio.file.mp3",
            size = 1024,
            mimeType = "audio/mpeg",
            duration = 30000,
            dateModified = System.currentTimeMillis()
        )

        assertEquals("mp3", metadata.getExtension())
    }

    @Test
    fun `AudioFileMetadata getFormattedSize uses formatFileSize`() {
        val metadata = FileManager.AudioFileMetadata(
            uri = android.net.Uri.parse("content://test"),
            displayName = "test.mp3",
            size = 1024 * 1024, // 1 MB
            mimeType = "audio/mpeg",
            duration = 30000,
            dateModified = System.currentTimeMillis()
        )

        assertEquals("1.0 MB", metadata.getFormattedSize())
    }

    @Test
    fun `AudioFileMetadata getFormattedDuration returns null for null duration`() {
        val metadata = FileManager.AudioFileMetadata(
            uri = android.net.Uri.parse("content://test"),
            displayName = "test.mp3",
            size = 1024,
            mimeType = "audio/mpeg",
            duration = null,
            dateModified = System.currentTimeMillis()
        )

        assertEquals(null, metadata.getFormattedDuration())
    }

    @Test
    fun `AudioFileMetadata getFormattedDuration formats duration correctly`() {
        val metadata = FileManager.AudioFileMetadata(
            uri = android.net.Uri.parse("content://test"),
            displayName = "test.mp3",
            size = 1024,
            mimeType = "audio/mpeg",
            duration = 90000, // 1:30
            dateModified = System.currentTimeMillis()
        )

        assertEquals("1:30", metadata.getFormattedDuration())
    }

    @Test
    fun `FileManager supported audio types contains expected formats`() {
        assertTrue(FileManager.SUPPORTED_AUDIO_TYPES.contains("audio/mpeg"))
        assertTrue(FileManager.SUPPORTED_AUDIO_TYPES.contains("audio/mp4"))
        assertTrue(FileManager.SUPPORTED_AUDIO_TYPES.contains("audio/wav"))
        assertTrue(FileManager.SUPPORTED_AUDIO_TYPES.contains("audio/ogg"))
        assertTrue(FileManager.SUPPORTED_AUDIO_TYPES.contains("audio/flac"))
    }

    @Test
    fun `FileManager supported audio types has correct count`() {
        // Should support at least these common formats
        assertTrue(FileManager.SUPPORTED_AUDIO_TYPES.size >= 7)
    }
}
