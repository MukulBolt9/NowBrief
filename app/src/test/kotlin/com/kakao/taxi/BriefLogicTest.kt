package com.kakao.taxi

import com.kakao.taxi.brief.DayPeriod
import com.kakao.taxi.brief.conciseWeather
import com.kakao.taxi.brief.nextTrigger
import com.kakao.taxi.data.spotify.MusicPicker
import com.kakao.taxi.data.spotify.MusicSource
import com.kakao.taxi.data.spotify.Pkce
import com.kakao.taxi.data.spotify.SpotifyPick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class BriefLogicTest {
    @Test
    fun periodBoundaries() {
        assertEquals(DayPeriod.NIGHT, DayPeriod.fromHour(4))
        assertEquals(DayPeriod.MORNING, DayPeriod.fromHour(5))
        assertEquals(DayPeriod.AFTERNOON, DayPeriod.fromHour(12))
        assertEquals(DayPeriod.EVENING, DayPeriod.fromHour(17))
        assertEquals(DayPeriod.NIGHT, DayPeriod.fromHour(21))
    }

    @Test
    fun weatherLine() {
        assertEquals("31°C • Clear", conciseWeather(30.6, "Clear Sky"))
    }

    @Test
    fun nextTriggerIsStrictlyInTheFuture() {
        val zone = ZoneId.of("Asia/Bangkok")
        val at = ZonedDateTime.of(2026, 12, 31, 18, 0, 0, 0, zone)
        assertEquals(at.plusDays(1), nextTrigger(at, 18 * 60))
        assertEquals(at, nextTrigger(at.minusMinutes(1), 18 * 60))
    }

    @Test
    fun nextTriggerKeepsWallClockAcrossDaylightSaving() {
        val zone = ZoneId.of("Europe/London")
        val before = ZonedDateTime.of(2027, 3, 27, 8, 0, 0, 0, zone)
        val next = nextTrigger(before, 7 * 60 + 30)
        assertEquals(7, next.hour)
        assertEquals(30, next.minute)
        assertEquals(28, next.dayOfMonth)
    }

    @Test
    fun pkceChallengeMatchesRfc7636Example() {
        assertEquals(
            "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM",
            Pkce.challenge("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"),
        )
        assertEquals(86, Pkce.randomString().length)
    }

    @Test
    fun musicPickPrefersMoodPlaylistThenSourceOrder() {
        fun pick(name: String) = SpotifyPick(name, "", null, "https://open.spotify.com/$name", "")
        val all = mapOf(
            MusicSource.RECENT to listOf(pick("recent")),
            MusicSource.TOP to listOf(pick("top")),
            MusicSource.PLAYLISTS to listOf(pick("Morning Coffee"), pick("Network")),
        )
        assertEquals("Morning Coffee", MusicPicker.choose(DayPeriod.MORNING, 3, all)?.title)
        assertEquals("recent", MusicPicker.choose(DayPeriod.EVENING, 3, all)?.title)
        assertNull(MusicPicker.choose(DayPeriod.NIGHT, 0, emptyMap()))
    }
}
