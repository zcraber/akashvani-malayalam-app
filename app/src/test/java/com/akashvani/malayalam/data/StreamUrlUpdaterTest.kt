package com.akashvani.malayalam.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamUrlUpdaterTest {

    private val sampleHtml = """
        <!DOCTYPE html>
        <html>
        <body>
          <ul class="station-list">
            <li data-channel="101">
              <div class="station-search">
                <span class="channel-name">Akashvani Devikulam</span>
                <span class="channel-state">Kerala</span>
                <span class="channel-language">Malayalam</span>
              </div>
              <a class="epg-button" href="https://akashvani.gov.in/epg/101">EPG</a>
            </li>
            <li data-channel="102">
              <div class="station-search">
                <span class="channel-name">Akashvani Kannur</span>
                <span class="channel-state">Kerala</span>
                <span class="channel-language">Malayalam</span>
              </div>
            </li>
            <li data-channel="103">
              <div class="station-search">
                <span class="channel-name">FM Rainbow Kochi</span>
                <span class="channel-state">Kerala</span>
                <span class="channel-language">Malayalam</span>
              </div>
            </li>
            <li data-channel="104">
              <div class="station-search">
                <span class="channel-name">Akashvani Kochi</span>
                <span class="channel-state">Kerala</span>
                <span class="channel-language">Malayalam</span>
              </div>
            </li>
            <li data-channel="105">
              <div class="station-search">
                <span class="channel-name">Akashvani Calicut</span>
                <span class="channel-state">Kerala</span>
                <span class="channel-language">Malayalam</span>
              </div>
            </li>
            <li data-channel="106">
              <div class="station-search">
                <span class="channel-name">Akashvani Kozhikode Real FM</span>
                <span class="channel-state">Kerala</span>
                <span class="channel-language">Malayalam</span>
              </div>
            </li>
            <li data-channel="107">
              <div class="station-search">
                <span class="channel-name">Akashvani Manjeri</span>
                <span class="channel-state">Kerala</span>
                <span class="channel-language">Malayalam</span>
              </div>
            </li>
            <li data-channel="108">
              <div class="station-search">
                <span class="channel-name">Akashvani Thrissur</span>
                <span class="channel-state">Kerala</span>
                <span class="channel-language">Malayalam</span>
              </div>
            </li>
            <li data-channel="109">
              <div class="station-search">
                <span class="channel-name">Akashvani Kerala</span>
                <span class="channel-state">Kerala</span>
                <span class="channel-language">Malayalam</span>
              </div>
            </li>
            <li data-channel="110">
              <div class="station-search">
                <span class="channel-name">Vividh Bharati Malayalam</span>
                <span class="channel-state">Kerala</span>
                <span class="channel-language">Malayalam</span>
              </div>
            </li>
            <li data-channel="111">
              <div class="station-search">
                <span class="channel-name">Akashvani Kavaratti</span>
                <span class="channel-state">Lakshadweep</span>
                <span class="channel-language">Malayalam</span>
              </div>
            </li>
          </ul>
          <script>
            var channels = {
              '101': { title: 'Devikulam', live_url: 'https://radio.wavespb.com/live/new_devikulam.m3u8' },
              '102': { title: 'Kannur', live_url: 'https://radio.wavespb.com/live/b82c91a395fc4a7d/b82c91a395fc4a7d.m3u8' },
              '103': { title: 'Rainbow Kochi', live_url: 'https://radio.wavespb.com/live/new_rainbow_kochi.m3u8' },
              '104': { title: 'Kochi', live_url: 'https://radio.wavespb.com/live/new_kochi.m3u8' },
              '105': { title: 'Calicut', live_url: 'https://radio.wavespb.com/live/new_calicut.m3u8' },
              '106': { title: 'Real FM', live_url: 'https://radio.wavespb.com/live/new_realfm.m3u8' },
              '107': { title: 'Manjeri', live_url: 'https://radio.wavespb.com/live/58390a2ed33cea4a/58390a2ed33cea4a.m3u8' },
              '108': { title: 'Thrissur', live_url: 'https://radio.wavespb.com/live/f70fdeca437dc326/f70fdeca437dc326.m3u8' },
              '109': { title: 'Kerala', live_url: 'https://radio.wavespb.com/live/6ff13de7ea9b53d7/6ff13de7ea9b53d7.m3u8' },
              '110': { title: 'VB Malayalam', live_url: 'https://radio.wavespb.com/live/new_vb.m3u8' },
              '111': { title: 'Kavaratti', live_url: 'https://radio.wavespb.com/live/ffb3825f86c4b9e3/ffb3825f86c4b9e3.m3u8' }
            };
          </script>
        </body>
        </html>
    """.trimIndent()

    @Test
    fun extractChannelsAndStations_parsesAllEntries() {
        val channels = StreamUrlUpdater.extractChannelsFromScript(sampleHtml)
        assertEquals(11, channels.size)

        val scraped = StreamUrlUpdater.extractStationsFromHtml(sampleHtml, channels)
        assertEquals(11, scraped.size)
        assertEquals("https://akashvani.gov.in/epg/101", scraped.first().epgUrl)
        assertEquals(
            "https://radio.wavespb.com/live/new_devikulam.m3u8",
            scraped.first().streamUrl
        )
    }

    @Test
    fun applyUpdates_matchesAllStationsWithoutVariantCollisions() {
        val testTargets = DefaultStations.all.map { it.copy(logoResId = 0) }
        val result = StreamUrlUpdater.applyUpdates(testTargets, sampleHtml)

        assertEquals(11, result.matchedCount)
        assertEquals(6, result.changes.size)

        val byId = result.stations.associateBy { it.id }
        assertEquals(
            "https://radio.wavespb.com/live/new_rainbow_kochi.m3u8",
            byId.getValue("rainbow-kochi").streamUrl
        )
        assertEquals(
            "https://radio.wavespb.com/live/new_kochi.m3u8",
            byId.getValue("kochi").streamUrl
        )
        assertEquals(
            "https://radio.wavespb.com/live/new_calicut.m3u8",
            byId.getValue("calicut").streamUrl
        )
        assertEquals(
            "https://radio.wavespb.com/live/new_realfm.m3u8",
            byId.getValue("kozhikode-real-fm").streamUrl
        )
        assertEquals(
            "https://radio.wavespb.com/live/new_vb.m3u8",
            byId.getValue("vb-malayalam").streamUrl
        )
        assertTrue(byId.getValue("devikulam").epgId == "101")
    }
}
