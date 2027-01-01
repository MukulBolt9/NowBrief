package com.kakao.taxi.ui.home

import com.kakao.taxi.brief.tr
import androidx.compose.ui.graphics.graphicsLayer
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kakao.taxi.data.model.MusicRecommendation
import com.kakao.taxi.data.model.NewsArticle
import com.kakao.taxi.data.model.NowBriefSummary
import com.kakao.taxi.data.model.WeatherData
import com.kakao.taxi.data.spotify.SpotifyPick
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

sealed interface MusicState {
    data object Loading : MusicState
    data class Picked(val pick: SpotifyPick) : MusicState
    data class Message(val text: String) : MusicState
}

private val CardShape = RoundedCornerShape(30.dp)

private fun thaiCondition(condition: String): String {
    val c = condition.lowercase()
    return when {
        "thunder" in c -> tr("พายุฝนฟ้าคะนอง", "Thunderstorm")
        "snow" in c -> tr("หิมะตก", "Snow")
        "drizzle" in c -> tr("ฝนปรอย", "Drizzle")
        "rain" in c || "shower" in c -> tr("ฝนตก", "Rain")
        "fog" in c -> tr("มีหมอก", "Fog")
        "overcast" in c -> tr("เมฆครึ้ม", "Overcast")
        "cloud" in c -> tr("มีเมฆบางส่วน", "Partly cloudy")
        "clear" in c -> tr("ท้องฟ้าแจ่มใส", "Clear")
        else -> condition
    }
}

/** Translucent "frosted" card. Over a smooth gradient, translucency gives the look without a blur pass. */
@Composable
fun GlassCard(
    isLight: Boolean,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val fill = Color.White.copy(alpha = if (isLight) 0.55f else 0.10f)
    val border = BorderStroke(1.dp, Color.White.copy(alpha = if (isLight) 0.75f else 0.18f))
    // Each card rises into place once.
    val enter = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        enter.animateTo(1f, androidx.compose.animation.core.tween(450))
    }
    Column(
        modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = enter.value
                translationY = (1f - enter.value) * 24.dp.toPx()
            }
            .clip(CardShape)
            .background(fill)
            .border(border, CardShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(20.dp),
        content = content,
    )
}

@Composable
private fun CardLabel(text: String) {
    Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
    Spacer(Modifier.height(10.dp))
}

@Composable
fun WeatherCard(weather: WeatherData, isLoading: Boolean, isLight: Boolean, onClick: () -> Unit) {
    GlassCard(isLight, onClick = onClick) {
        CardLabel(if (weather.isAvailable) tr("อากาศ · ${weather.cityName}", "Weather · ${weather.cityName}") else tr("อากาศ", "Weather"))
        if (!weather.isAvailable) {
            Text(if (isLoading) tr("กำลังโหลดพยากรณ์อากาศ…", "Loading forecast…") else tr("โหลดข้อมูลอากาศไม่ได้ กดรีเฟรชเพื่อลองใหม่", "Couldn't load weather. Tap refresh."))
            return@GlassCard
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${weather.temperature.roundToInt()}°", fontSize = 52.sp, fontWeight = FontWeight.Light)
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(thaiCondition(weather.condition), fontSize = 18.sp, fontWeight = FontWeight.Medium)
                val high = weather.high
                val low = weather.low
                if (high != null && low != null) {
                    Text(tr("สูงสุด ${high.roundToInt()}°  ต่ำสุด ${low.roundToInt()}°", "High ${high.roundToInt()}°  Low ${low.roundToInt()}°"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(weather.icon, fontSize = 36.sp)
        }
    }
}

private fun openLink(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, tr("ไม่มีแอปที่เปิดลิงก์นี้ได้", "No app can open this link"), Toast.LENGTH_SHORT).show()
    }
}

/** Downloads album art. A failure just leaves the placeholder showing. */
@Composable
private fun rememberRemoteImage(url: String?): ImageBitmap? {
    val image by produceState<ImageBitmap?>(null, url) {
        value = null
        if (url == null) return@produceState
        value = withContext(Dispatchers.IO) {
            try {
                val connection = URL(url).openConnection() as HttpURLConnection
                connection.connectTimeout = 8_000
                connection.readTimeout = 8_000
                try {
                    connection.inputStream.use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
                } finally {
                    connection.disconnect()
                }
            } catch (_: IOException) {
                null
            }
        }
    }
    return image
}

@Composable
fun MusicPickCard(
    connected: Boolean,
    spotify: MusicState,
    suggestion: MusicRecommendation?,
    isLight: Boolean,
) {
    val context = LocalContext.current
    GlassCard(isLight) {
        CardLabel(tr("เพลงตามอารมณ์", "Music for your mood"))
        if (connected) {
            when (spotify) {
                MusicState.Loading -> Text(tr("กำลังหาเพลงสำหรับตอนนี้…", "Finding music…"))
                is MusicState.Message -> Text(spotify.text)
                is MusicState.Picked -> with(spotify.pick) {
                    Track(rememberRemoteImage(imageUrl), title, subtitle, reason) {
                        openLink(context, openUrl)
                    }
                }
            }
        } else if (suggestion != null) {
            Track(null, suggestion.title, suggestion.artist, suggestion.reason) {
                openLink(context, "https://open.spotify.com/search/${Uri.encode("${suggestion.title} ${suggestion.artist}")}")
            }
        } else {
            Text(tr("เชื่อมต่อ Spotify ในการตั้งค่าเพื่อดูเพลงจากที่คุณฟัง", "Connect Spotify in Settings to see picks"))
        }
    }
}

@Composable
private fun Track(art: ImageBitmap?, title: String, subtitle: String, reason: String, onPlay: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(72.dp).clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            if (art != null) {
                Image(art, contentDescription = tr("ปกเพลง", "Cover art"), contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize())
            } else {
                Icon(Icons.Filled.MusicNote, null, tint = MaterialTheme.colorScheme.primary)
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (reason.isNotBlank()) {
                Text(reason, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    Button(onClick = onPlay, modifier = Modifier.fillMaxWidth()) {
        Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(tr("เล่นใน Spotify", "Play in Spotify"))
    }
}

@Composable
fun SummaryNewsCard(
    summary: NowBriefSummary,
    news: List<NewsArticle>,
    hasGeminiKey: Boolean,
    isLight: Boolean,
    onOpenSummary: () -> Unit,
    onOpenNews: () -> Unit,
) {
    GlassCard(isLight) {
        CardLabel(if (hasGeminiKey) tr("สรุปประจำวันและข่าว · AI", "Daily brief and news · AI") else tr("สรุปประจำวันและข่าว", "Daily brief and news"))
        val text = listOf(summary.daySummary, summary.newsSummary).filter { it.isNotBlank() }
        if (text.isEmpty()) Text(tr("สรุปของคุณจะแสดงที่นี่", "Your brief will appear here"))
        text.forEach {
            Text(it, lineHeight = 22.sp)
            Spacer(Modifier.height(8.dp))
        }
        news.take(3).forEach { article ->
            Column(Modifier.fillMaxWidth().clickable(onClick = onOpenNews).padding(vertical = 8.dp)) {
                Text(article.title, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(article.source, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (!hasGeminiKey) {
            Text(tr("เพิ่ม Gemini API key ในการตั้งค่าเพื่อรับสรุปจาก AI", "Add a Gemini API key in Settings for AI summaries"), fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onOpenSummary) { Text(tr("สรุปฉบับเต็ม", "Full brief")) }
            TextButton(onClick = onOpenNews) { Text(tr("ข่าวทั้งหมด", "All news")) }
        }
    }
}
