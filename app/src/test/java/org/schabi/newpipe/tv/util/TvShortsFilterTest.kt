/*
 * SPDX-FileCopyrightText: 2026 NewPipe contributors <https://newpipe.net>
 * SPDX-License-Identifier: GPL-3.0-or-later
 */

package org.schabi.newpipe.tv.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType

class TvShortsFilterTest {

    @Test
    fun isShortUrlDetectsYouTubeShortsPaths() {
        assertTrue(TvShortsFilter.isShortUrl("https://www.youtube.com/shorts/abc123"))
        assertTrue(TvShortsFilter.isShortUrl("https://youtube.com/SHORTS/xyz987?feature=share"))
        assertFalse(TvShortsFilter.isShortUrl("https://www.youtube.com/watch?v=abc123"))
        assertFalse(TvShortsFilter.isShortUrl(null))
    }

    @Test
    fun filterStreamsRemovesShortsWhenHidden() {
        val regularVideo = StreamInfoItem(
            0,
            "https://www.youtube.com/watch?v=regular1",
            "Regular Video",
            StreamType.VIDEO_STREAM
        )
        val shortFlagged = StreamInfoItem(
            0,
            "https://www.youtube.com/watch?v=short1",
            "Flagged Short",
            StreamType.VIDEO_STREAM
        ).apply {
            isShortFormContent = true
        }
        val shortUrl = StreamInfoItem(
            0,
            "https://www.youtube.com/shorts/short2",
            "URL Short",
            StreamType.VIDEO_STREAM
        )

        val items = listOf(regularVideo, shortFlagged, shortUrl)

        val filtered = TvShortsFilter.filterStreams(items, hideShorts = true)
        assertEquals(listOf(regularVideo), filtered)

        val unfiltered = TvShortsFilter.filterStreams(items, hideShorts = false)
        assertEquals(items, unfiltered)
    }
}
