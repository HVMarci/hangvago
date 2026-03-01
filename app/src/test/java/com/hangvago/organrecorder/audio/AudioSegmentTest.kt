package com.hangvago.organrecorder.audio

import org.junit.Assert.*
import org.junit.Test

class AudioSegmentTest {

    @Test
    fun `test segment duration calculation`() {
        val segment = AudioSegment(
            startTimeMs = 1000,
            endTimeMs = 3000,
            isSilent = false,
            averageAmplitudeDb = -20.0
        )

        assertEquals(2000L, segment.durationMs)
    }

    @Test
    fun `test segment overlaps - complete overlap`() {
        val segment = AudioSegment(
            startTimeMs = 1000,
            endTimeMs = 3000,
            isSilent = false,
            averageAmplitudeDb = -20.0
        )

        assertTrue(segment.overlaps(500, 3500))
        assertTrue(segment.overlaps(1500, 2500))
    }

    @Test
    fun `test segment overlaps - partial overlap`() {
        val segment = AudioSegment(
            startTimeMs = 1000,
            endTimeMs = 3000,
            isSilent = false,
            averageAmplitudeDb = -20.0
        )

        assertTrue(segment.overlaps(500, 1500))
        assertTrue(segment.overlaps(2500, 3500))
    }

    @Test
    fun `test segment overlaps - no overlap`() {
        val segment = AudioSegment(
            startTimeMs = 1000,
            endTimeMs = 3000,
            isSilent = false,
            averageAmplitudeDb = -20.0
        )

        assertFalse(segment.overlaps(0, 500))
        assertFalse(segment.overlaps(3500, 4000))
    }

    @Test
    fun `test segment overlaps - edge cases`() {
        val segment = AudioSegment(
            startTimeMs = 1000,
            endTimeMs = 3000,
            isSilent = false,
            averageAmplitudeDb = -20.0
        )

        // Edge touching but not overlapping
        assertFalse(segment.overlaps(0, 1000))
        assertFalse(segment.overlaps(3000, 4000))
    }

    @Test
    fun `test segment contains - inside range`() {
        val segment = AudioSegment(
            startTimeMs = 1000,
            endTimeMs = 3000,
            isSilent = false,
            averageAmplitudeDb = -20.0
        )

        assertTrue(segment.contains(1000))
        assertTrue(segment.contains(2000))
        assertTrue(segment.contains(2999))
    }

    @Test
    fun `test segment contains - outside range`() {
        val segment = AudioSegment(
            startTimeMs = 1000,
            endTimeMs = 3000,
            isSilent = false,
            averageAmplitudeDb = -20.0
        )

        assertFalse(segment.contains(500))
        assertFalse(segment.contains(3000))
        assertFalse(segment.contains(3500))
    }

    @Test
    fun `test silent segment properties`() {
        val segment = AudioSegment(
            startTimeMs = 0,
            endTimeMs = 1000,
            isSilent = true,
            averageAmplitudeDb = -50.0
        )

        assertTrue(segment.isSilent)
        assertTrue(segment.averageAmplitudeDb < -40.0)
    }

    @Test
    fun `test non-silent segment properties`() {
        val segment = AudioSegment(
            startTimeMs = 0,
            endTimeMs = 1000,
            isSilent = false,
            averageAmplitudeDb = -20.0
        )

        assertFalse(segment.isSilent)
        assertTrue(segment.averageAmplitudeDb > -40.0)
    }

    @Test
    fun `test zero duration segment`() {
        val segment = AudioSegment(
            startTimeMs = 1000,
            endTimeMs = 1000,
            isSilent = true,
            averageAmplitudeDb = -96.0
        )

        assertEquals(0L, segment.durationMs)
    }

    @Test
    fun `test segment equality`() {
        val segment1 = AudioSegment(
            startTimeMs = 1000,
            endTimeMs = 2000,
            isSilent = true,
            averageAmplitudeDb = -50.0
        )

        val segment2 = AudioSegment(
            startTimeMs = 1000,
            endTimeMs = 2000,
            isSilent = true,
            averageAmplitudeDb = -50.0
        )

        val segment3 = AudioSegment(
            startTimeMs = 1000,
            endTimeMs = 2000,
            isSilent = false,
            averageAmplitudeDb = -50.0
        )

        assertEquals(segment1, segment2)
        assertNotEquals(segment1, segment3)
    }

    @Test
    fun `test segment copy`() {
        val original = AudioSegment(
            startTimeMs = 1000,
            endTimeMs = 2000,
            isSilent = true,
            averageAmplitudeDb = -50.0
        )

        val copy = original.copy(isSilent = false)

        assertEquals(original.startTimeMs, copy.startTimeMs)
        assertEquals(original.endTimeMs, copy.endTimeMs)
        assertEquals(original.averageAmplitudeDb, copy.averageAmplitudeDb, 0.001)
        assertNotEquals(original.isSilent, copy.isSilent)
    }
}
