package com.btvplayer.tv.ui.components

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DataUsage
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.btvplayer.tv.data.AppLanguage
import com.btvplayer.tv.data.DataUsageInfo
import com.btvplayer.tv.data.PrayerTimes
import com.btvplayer.tv.data.SpeedTestResult
import com.btvplayer.tv.data.VideoQuality
import com.btvplayer.tv.data.WeatherCity
import com.btvplayer.tv.data.WeatherInfo
import com.btvplayer.tv.ui.theme.GlassFocusCard
import com.btvplayer.tv.ui.theme.GlassSurface
import com.btvplayer.tv.ui.theme.IosToggleSwitch
import com.btvplayer.tv.ui.theme.LiquidPalette

/** Round glass icon button used in the top bar. */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Box(
        modifier = modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(if (focused) Color(0x33FFFFFF) else Color(0x14FFFFFF))
            .border(1.dp, if (focused) Color(0xCCFFFFFF) else Color(0x28FFFFFF), CircleShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .focusable(interactionSource = interaction),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = LiquidPalette.TextPrimary, modifier = Modifier.size(19.dp))
    }
}

/** Full-screen glass sheet: the shared frame for every popup so nothing looks like stock Android. */
@Composable
fun GlassSheet(
    title: String,
    onClose: () -> Unit,
    content: @Composable () -> Unit
) {
    // Focus has to start on a real control inside the sheet, and it must never leave while the
    // sheet is open. requestFocus is retried for the frames where the sheet is composed but not
    // placed yet, which is why the old single call could fail and leave focus behind the popup.
    val firstControl = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(Unit) {
        repeat(20) {
            if (runCatching { firstControl.requestFocus() }.isSuccess) return@LaunchedEffect
            kotlinx.coroutines.delay(30)
        }
    }

    // Back closes the sheet and nothing else: it can never fall through and close the app.
    BackHandler(enabled = true) { onClose() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB3000000))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose)
            .onPreviewKeyEvent { ev ->
                val direction = when (ev.key) {
                    Key.DirectionUp -> FocusDirection.Up
                    Key.DirectionDown -> FocusDirection.Down
                    Key.DirectionLeft -> FocusDirection.Left
                    Key.DirectionRight -> FocusDirection.Right
                    else -> null
                }
                if (direction == null) {
                    false
                } else {
                    if (ev.type == KeyEventType.KeyDown) {
                        focusManager.moveFocus(direction)
                    }
                    // Direction keys are swallowed here, so focus can never walk out to the screen
                    // behind the sheet while it is open.
                    true
                }
            },
        contentAlignment = Alignment.Center
    ) {
        // Every popup is the same fixed size and the body scrolls inside it, so the three sheets
        // look like one family and none of them is a tall mostly-empty card.
        GlassSurface(
            shape = RoundedCornerShape(30.dp),
            strong = true,
            modifier = Modifier
                .width(700.dp)
                .height(392.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(title, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                    GlassPillButton(
                        label = "✕",
                        onClick = onClose,
                        modifier = Modifier.focusRequester(firstControl)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    content()
                }
            }
        }
    }
}

private fun ar(language: AppLanguage, arText: String, enText: String) =
    if (language == AppLanguage.AR) arText else enText

// ---------------- Data popup ----------------

@Composable
fun DataUsagePopup(
    language: AppLanguage,
    usage: DataUsageInfo,
    quality: VideoQuality,
    dataSaver: Boolean,
    speedResult: SpeedTestResult?,
    speedRunning: Boolean,
    onQualityChange: (VideoQuality) -> Unit,
    onToggleDataSaver: () -> Unit,
    onRunSpeedTest: () -> Unit,
    onReset: () -> Unit,
    onClose: () -> Unit
) {
    GlassSheet(title = ar(language, "البيانات والجودة", "Data & quality"), onClose = onClose) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard(
                label = ar(language, "استهلاك الشهر", "This month"),
                value = formatBytes(usage.monthBytes),
                modifier = Modifier.weight(1f)
            )
            StatCard(
                label = ar(language, "منذ تشغيل الجهاز", "Since device start"),
                value = formatBytes(usage.sessionBytes),
                modifier = Modifier.weight(1f)
            )
        }

        Text(
            ar(language, "جودة المشاهدة", "Video quality"),
            color = LiquidPalette.TextSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VideoQuality.values().forEach { q ->
                GlassPillButton(
                    label = ar(language, q.labelAr, q.labelEn),
                    primary = q == quality,
                    onClick = { onQualityChange(q) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(ar(language, "وضع توفير البيانات", "Data saver"), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Text(
                    ar(language, "يقلل الجودة والمعاينة لتوفير النت", "Lower quality and no previews to save data"),
                    color = LiquidPalette.TextMuted,
                    fontSize = 11.sp
                )
            }
            IosToggleSwitch(checked = dataSaver, modifier = Modifier.clickable { onToggleDataSaver() })
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            GlassPillButton(
                label = if (speedRunning) ar(language, "جاري القياس...", "Testing...")
                else ar(language, "قياس سرعة النت", "Speed test"),
                icon = Icons.Rounded.Speed,
                onClick = onRunSpeedTest
            )
            GlassPillButton(
                label = ar(language, "تصفير العداد", "Reset counter"),
                onClick = onReset
            )
            if (speedResult != null) {
                Text(
                    String.format(java.util.Locale.US, "%.1f Mbps", speedResult.downMbps),
                    color = LiquidPalette.EmeraldLive,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    GlassSurface(shape = RoundedCornerShape(20.dp), modifier = modifier) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(label, color = LiquidPalette.TextMuted, fontSize = 11.sp)
            Spacer(Modifier.height(6.dp))
            Text(value, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 MB"
    val mb = bytes / 1048576.0
    return if (mb >= 1024) String.format(java.util.Locale.US, "%.2f GB", mb / 1024) else String.format(java.util.Locale.US, "%.0f MB", mb)
}

// ---------------- Weather popup ----------------

@Composable
fun WeatherPopup(
    language: AppLanguage,
    city: WeatherCity,
    cities: List<WeatherCity>,
    weather: WeatherInfo?,
    prayers: PrayerTimes?,
    loading: Boolean,
    onCityChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onClose: () -> Unit
) {
    GlassSheet(title = ar(language, "الطقس ومواقيت الصلاة", "Weather & prayer times"), onClose = onClose) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            cities.forEach { c ->
                GlassPillButton(
                    label = ar(language, c.nameAr, c.nameEn),
                    primary = c.id == city.id,
                    onClick = { onCityChange(c.id) }
                )
            }
        }

        GlassSurface(shape = RoundedCornerShape(24.dp), strong = true) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(ar(language, city.nameAr, city.nameEn), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        text = when {
                            loading -> ar(language, "جاري التحميل...", "Loading...")
                            weather != null -> ar(language, weather.descriptionAr, weather.descriptionEn)
                            else -> ar(language, "تعذر تحميل الطقس", "Weather unavailable")
                        },
                        color = LiquidPalette.TextSecondary,
                        fontSize = 13.sp
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(
                        if (weather != null && weather.tempC > 28) Icons.Rounded.WbSunny else Icons.Rounded.Cloud,
                        contentDescription = null,
                        tint = LiquidPalette.GoldAccent,
                        modifier = Modifier.size(30.dp)
                    )
                    Text(
                        text = if (weather != null) "${weather.tempC.toInt()}°" else "--",
                        color = Color.White,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }

        if (prayers != null) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrayerChip(ar(language, "الفجر", "Fajr"), prayers.fajr, Modifier.weight(1f))
                PrayerChip(ar(language, "الشروق", "Sunrise"), prayers.sunrise, Modifier.weight(1f))
                PrayerChip(ar(language, "الظهر", "Dhuhr"), prayers.dhuhr, Modifier.weight(1f))
                PrayerChip(ar(language, "العصر", "Asr"), prayers.asr, Modifier.weight(1f))
                PrayerChip(ar(language, "المغرب", "Maghrib"), prayers.maghrib, Modifier.weight(1f))
                PrayerChip(ar(language, "العشاء", "Isha"), prayers.isha, Modifier.weight(1f))
            }
            if (prayers.hijriDate.isNotBlank()) {
                Text(prayers.hijriDate, color = LiquidPalette.TextMuted, fontSize = 11.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            }
        } else {
            Text(
                ar(language, "تعذر تحميل مواقيت الصلاة", "Prayer times unavailable"),
                color = LiquidPalette.TextMuted,
                fontSize = 12.sp
            )
        }

        GlassPillButton(label = ar(language, "تحديث", "Refresh"), icon = Icons.Rounded.Thermostat, onClick = onRefresh)
    }
}

@Composable
private fun PrayerChip(label: String, time: String, modifier: Modifier = Modifier) {
    GlassSurface(shape = RoundedCornerShape(16.dp), modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, color = LiquidPalette.TextMuted, fontSize = 10.sp)
            Text(time.ifBlank { "--:--" }, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}

// ---------------- Voice search ----------------

/**
 * Voice search through the TV remote microphone. Android TV routes the remote mic to the system
 * recogniser, so the app asks the system for a spoken query and searches the catalog with the text.
 */
@Composable
fun rememberVoiceSearchLauncher(language: AppLanguage, onQuery: (String) -> Unit): () -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val text = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!text.isNullOrBlank()) onQuery(text)
        }
    }
    return {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (language == AppLanguage.AR) "ar-EG" else "en-US")
            putExtra(RecognizerIntent.EXTRA_PROMPT, if (language == AppLanguage.AR) "اتكلم عشان أبحث" else "Say what to search for")
        }
        runCatching { launcher.launch(intent) }
    }
}

@Composable
fun VoiceSearchHint(onClose: () -> Unit, language: AppLanguage) {
    GlassSheet(title = ar(language, "البحث الصوتي", "Voice search"), onClose = onClose) {
        Text(
            ar(
                language,
                "دوس على زرار المايك في الريموت واتكلم. هدوّر على القناة أو الفيلم أو المسلسل وأشغله لك.",
                "Press the mic button on your remote and speak. I search channels, movies and series and open it for you."
            ),
            color = LiquidPalette.TextSecondary,
            fontSize = 14.sp
        )
    }
}

/** Shown when the user switches "open on device start" on: says what to allow and opens the screen. */
@Composable
fun BootStartHelpPopup(
    language: AppLanguage,
    onOpenSettings: () -> Unit,
    onClose: () -> Unit
) {
    GlassSheet(title = ar(language, "فتح التطبيق مع الجهاز", "Open on device start"), onClose = onClose) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(
                ar(
                    language,
                    "التطبيق مسموح له يشتغل مع تشغيل الجهاز، لكن أجهزة شاومي وأجهزة أندرويد TV كتير بتمنع التشغيل التلقائي من إعداداتها. " +
                        "دوس الزرار اللي تحت وسمح لـ B Tv Player بالتشغيل التلقائي، وبعد كده التطبيق هيفتح لوحده مع الجهاز.",
                    "The app is allowed to start with the device, but many Xiaomi and Android TV boxes block automatic start in their own settings. " +
                        "Press the button below and allow B Tv Player to start automatically; after that it opens by itself when the box starts."
                ),
                color = LiquidPalette.TextSecondary,
                fontSize = 14.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassPillButton(
                    label = ar(language, "افتح إعدادات التشغيل التلقائي", "Open autostart settings"),
                    primary = true,
                    onClick = onOpenSettings
                )
                GlassPillButton(label = ar(language, "تمام", "Got it"), onClick = onClose)
            }
        }
    }
}

/** Calendar-style day picker for Sports: any day from a month back to a month ahead. */
@Composable
fun SportsDayPickerPopup(
    language: AppLanguage,
    selectedOffset: Int,
    onSelect: (Int) -> Unit,
    onClose: () -> Unit
) {
    GlassSheet(title = ar(language, "اختار اليوم", "Pick a day"), onClose = onClose) {
        val isArabic = language == AppLanguage.AR
        val dayFormat = java.text.SimpleDateFormat(
            if (isArabic) "EEEE d MMMM" else "EEEE d MMMM",
            if (isArabic) java.util.Locale("ar") else java.util.Locale.US
        )
        val todayMs = System.currentTimeMillis()
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .height(430.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items((30 downTo -30).toList()) { offset ->
                val date = java.util.Date(todayMs + offset * 86_400_000L)
                val suffix = if (offset == 0) ar(language, "  •  النهارده", "  •  Today") else ""
                GlassPillButton(
                    label = dayFormat.format(date) + suffix,
                    primary = offset == selectedOffset,
                    onClick = {
                        onSelect(offset)
                        onClose()
                    }
                )
            }
        }
    }
}
