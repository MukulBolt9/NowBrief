package com.kakao.taxi.ui.home

import com.kakao.taxi.brief.tr
import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kakao.taxi.R
import com.kakao.taxi.brief.DayPeriod
import com.kakao.taxi.data.prefs.BriefPreferences
import com.kakao.taxi.data.repository.NowBriefRepository
import com.kakao.taxi.data.spotify.SpotifyRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.draw.alpha
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Animatable
import org.koin.compose.koinInject
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Colours for one time of day. */
private data class PeriodStyle(
    val top: Color,
    val middle: Color,
    val bottom: Color,
    val accent: Color,
    val isLight: Boolean,
)

private fun styleFor(period: DayPeriod) = when (period) {
    DayPeriod.MORNING -> PeriodStyle(Color(0xFFFFD9B8), Color(0xFFFFE8C2), Color(0xFFFFF6E9), Color(0xFFB4541A), true)
    DayPeriod.AFTERNOON -> PeriodStyle(Color(0xFF8DBFEA), Color(0xFFD5E8E6), Color(0xFFF4F1DA), Color(0xFF1B62A8), true)
    DayPeriod.EVENING -> PeriodStyle(Color(0xFF2B2A63), Color(0xFF4A3B7C), Color(0xFF6B4E8E), Color(0xFFCFC0FF), false)
    DayPeriod.NIGHT -> PeriodStyle(Color(0xFF070B16), Color(0xFF0F172A), Color(0xFF1E293B), Color(0xFF9DB8E8), false)
}

@Composable
fun BriefHomeScreen(
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDetails: (page: Int) -> Unit,
) {
    val repository: NowBriefRepository = koinInject()
    val preferences: BriefPreferences = koinInject()
    val spotify: SpotifyRepository = koinInject()

    val state by repository.briefState.collectAsStateWithLifecycle()
    val settings by preferences.settings.collectAsStateWithLifecycle()
    val connected by preferences.spotifyConnected.collectAsStateWithLifecycle()

    // Re-read the clock so the greeting, date and colours change while the screen stays open.
    val clock by produceState(DayPeriod.now() to LocalDate.now(com.kakao.taxi.brief.BANGKOK)) {
        while (true) {
            value = DayPeriod.now() to LocalDate.now(com.kakao.taxi.brief.BANGKOK)
            delay(30_000L)
        }
    }
    val (period, today) = clock

    var musicRequest by remember { mutableIntStateOf(0) }
    var music by remember { mutableStateOf<MusicState>(MusicState.Loading) }
    LaunchedEffect(connected, period, today, musicRequest) {
        if (!connected) return@LaunchedEffect
        music = MusicState.Loading
        music = try {
            spotify.pickFor(period)?.let(MusicState::Picked)
                ?: MusicState.Message(tr("ยังไม่มีเพลงแนะนำ ลองเล่นเพลงใน Spotify ก่อน", "No suggestions yet. Play something in Spotify first."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            MusicState.Message(e.message ?: tr("เชื่อมต่อ Spotify ไม่ได้", "Couldn't connect to Spotify"))
        }
    }

    val cardOrder = rememberCardOrder()
    val nameContext = androidx.compose.ui.platform.LocalContext.current
    // Each visit: the greeting types itself in, turns from gold to ink, then the rest appears.
    val typing = remember { Animatable(0f) }
    val settle = remember { Animatable(0f) }
    var revealed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        typing.animateTo(1f, tween(900, easing = LinearEasing))
        revealed = true
        settle.animateTo(1f, tween(500))
    }
    var editingCards by remember { mutableStateOf(false) }
    val askPrefs = remember { nameContext.getSharedPreferences("intro", android.content.Context.MODE_PRIVATE) }
    var askCustomise by remember { mutableStateOf(!askPrefs.getBoolean("customise_answered", false)) }
    fun answerCustomise() {
        askCustomise = false
        askPrefs.edit().putBoolean("customise_answered", true).apply()
    }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()

    val style = styleFor(period)
    val locked = rememberDeviceLocked()
    val top by animateColorAsState(style.top, tween(1200), label = "top")
    val middle by animateColorAsState(style.middle, tween(1200), label = "middle")
    val bottom by animateColorAsState(style.bottom, tween(1200), label = "bottom")
    val ink = if (style.isLight) Color(0xFF17181C) else Color(0xFFF4F5F9)

    val view = LocalView.current
    SideEffect {
        (view.context as? Activity)?.window?.let { window ->
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = style.isLight
                isAppearanceLightNavigationBars = style.isLight
            }
        }
    }

    val colors = if (style.isLight) {
        lightColorScheme(primary = style.accent, onSurface = ink, onSurfaceVariant = ink.copy(alpha = 0.68f))
    } else {
        darkColorScheme(primary = style.accent, onPrimary = Color(0xFF14152B), onSurface = ink,
            onSurfaceVariant = ink.copy(alpha = 0.72f))
    }

    MaterialTheme(colorScheme = colors) {
        CompositionLocalProvider(LocalContentColor provides ink) {
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(top, middle, bottom)))) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .verticalScroll(scroll)
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    // 1) Greeting
                    Column(Modifier.padding(start = 4.dp, end = 4.dp, top = 40.dp)) {
                        Twinkle(Modifier.size(30.dp).alpha(1f - settle.value))
                        val gold = Color(0xFFF2A65A)
                        Text(
                            typed(period.greeting, typing.value),
                            style = TextStyle(
                                brush = Brush.linearGradient(listOf(
                                    lerp(gold, ink, settle.value),
                                    lerp(Color(0xFF55C08A), ink, settle.value),
                                    lerp(gold, ink, settle.value),
                                )),
                                fontSize = 34.sp, lineHeight = 44.sp, fontWeight = FontWeight.Bold,
                            ),
                        )
                        Text(tr("ขอให้คุณมีความรู้สึกดีๆ ในวันนี้!", "Wishing you a good day!"), fontSize = 16.sp)
                    }

                    if (revealed) {
                        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                        if (askCustomise) Column {
                            CustomiseCard(
                                style.isLight,
                                onStart = {
                                    answerCustomise()
                                    editingCards = true
                                    // The editor sits at the end of the list.
                                    scope.launch {
                                        delay(100)
                                        scroll.animateScrollTo(scroll.maxValue)
                                    }
                                },
                                onLater = ::answerCustomise,
                            )
                        }

                        state.error?.let { GlassCard(style.isLight) { Text(tr("รีเฟรชไม่สำเร็จ: $it", "Refresh failed: $it"), fontSize = 14.sp) } }

                        AlertCards(state.weather.temperature.takeIf { state.weather.isAvailable }, style.isLight, state.lastUpdated)

                        // Card order follows the time of day; late at night "today" is already the new day.
                        val hour = java.time.LocalTime.now(com.kakao.taxi.brief.BANGKOK).hour
                        val showTomorrow = hour >= 18
                        val order = when (period) {
                            DayPeriod.MORNING -> listOf("weather", "calendar", "health", "music", "summary")
                            DayPeriod.AFTERNOON -> listOf("calendar", "weather", "summary", "health", "music")
                            else -> listOf("health", "music", "calendar", "summary", "weather")
                        }
                        val saved = cardOrder.value
                        val shown = if (saved.isEmpty()) {
                            order.toMutableList().apply { add(indexOf("health") + 1, "energy") }
                        } else saved
                        shown.forEach { card ->
                            key(card) {
                                when (card) {
                                    "energy" -> EnergyCard(style.isLight, state.lastUpdated)
                                    "weather" -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                        WeatherCard(state.weather, state.isLoading, style.isLight) { onOpenDetails(1) }
                                        if (state.weather.isAvailable) {
                                            HourlyCard { onOpenDetails(1) }
                                            Column { WeekCard { onOpenDetails(1) } }
                                        }
                                    }
                                    "music" -> MusicPickCard(
                            connected = connected,
                            spotify = music,
                            suggestion = state.summary.music,
                            isLight = style.isLight,
                        )
                                    "calendar" -> DayCards(style.isLight, state.lastUpdated, onRefresh, health = false, showTomorrow = showTomorrow)
                                    "health" -> DayCards(style.isLight, state.lastUpdated, onRefresh, health = true)
                                    "summary" -> SummaryNewsCard(
                            summary = state.summary,
                            news = state.news,
                            hasGeminiKey = settings.geminiApiKey.isNotBlank(),
                            isLight = style.isLight,
                            onOpenSummary = { onOpenDetails(0) },
                            onOpenNews = { onOpenDetails(2) },
                        )
                                }
                            }
                        }

                        // Not while locked, so that whoever holds the phone cannot change it.
                    if (!locked) Column { LockScreenCard(style.isLight) }

                    LanguageSwitch()
                        CardOrderEditor(shown, saved.isNotEmpty(), style.isLight, editingCards, { editingCards = it }) {
                            cardOrder.value = it
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            if (state.isLoading) {
                                Box(Modifier.size(48.dp), Alignment.Center) {
                                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                }
                            } else {
                                IconButton(onClick = { onRefresh(); musicRequest++ }) {
                                    Icon(Icons.Filled.Refresh, tr("รีเฟรช", "Refresh"))
                                }
                            }
                            if (!locked) IconButton(onClick = onOpenSettings) {
                                Icon(Icons.Filled.Settings, tr("ตั้งค่า", "Settings"))
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                        }
                    }
                }
            }
        }
    }
}
