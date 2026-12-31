package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("DAM MUSIC PLAYER", appName)
    }

    @Test
    fun `test track formatting and hi-res detection`() {
        val track = Track(
            id = 1,
            title = "Test FLAC Hi-Res",
            artist = "Audiophile Master",
            album = "Test Album",
            durationMs = 185000L,
            uriString = "/path/to/test.flac",
            formatTag = "FLAC",
            bitDepth = 24,
            sampleRate = 96000,
            bitrateKbps = 4608,
            isHiRes = true
        )

        assertEquals("03:05", track.formattedDuration)
        assertTrue(track.isHiRes)
        assertEquals(24, track.bitDepth)
        assertEquals(96000, track.sampleRate)
    }
}
