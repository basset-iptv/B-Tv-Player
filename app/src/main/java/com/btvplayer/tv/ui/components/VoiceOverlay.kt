package com.btvplayer.tv.ui.components

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.btvplayer.tv.data.AppLanguage
import com.btvplayer.tv.ui.theme.GlassSurface
import com.btvplayer.tv.ui.theme.LocalThemeColors
import com.btvplayer.tv.ui.theme.LiquidPalette

/**
 * Our own listening experience: the SpeechRecognizer service behind a glass sheet with bars that
 * pulse with the microphone level, instead of the system recogniser dialog.
 */
@Composable
fun VoiceListeningOverlay(
    language: AppLanguage,
    onResult: (String) -> Unit,
    onFallbackToSystem: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val isArabic = language == AppLanguage.AR
    val colors = LocalThemeColors.current

    var level by remember { mutableStateOf(0f) }
    var partial by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(if (isArabic) "بتكلم..." else "Listening...") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableStateOf(0) }
    var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }

    fun stopAndRelease() {
        runCatching { recognizer?.stopListening() }
        runCatching { recognizer?.destroy() }
        recognizer = null
    }

    fun startListening() {
        errorText = null
        partial = ""
        status = if (isArabic) "بتكلم..." else "Listening..."
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onFallbackToSystem()
            return
        }
        stopAndRelease()
        val engine = runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
        if (engine == null) {
            onFallbackToSystem()
            return
        }
        recognizer = engine
        engine.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { status = if (isArabic) "اتفضل اتكلم" else "Go ahead" }
            override fun onBeginningOfSpeech() { status = if (isArabic) "سامعك..." else "Hearing you..." }
            override fun onRmsChanged(rmsdB: Float) { level = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f) }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { level = 0f }
            override fun onError(error: Int) {
                level = 0f
                errorText = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                        if (isArabic) "مسمعتش حاجة، جرب تاني" else "Didn't catch that, try again"
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                        if (isArabic) "محتاج إذن المايك" else "Microphone permission is needed"
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        if (isArabic) "مشكلة في الشبكة" else "Network problem"
                    else -> if (isArabic) "حصلت مشكلة في الاستماع" else "Listening failed"
                }
            }
            override fun onResults(results: Bundle?) {
                level = 0f
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (text.isBlank()) {
                    errorText = if (isArabic) "مسمعتش حاجة، جرب تاني" else "Didn't catch that, try again"
                } else {
                    onResult(text)
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (text.isNotBlank()) partial = text
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (isArabic) "ar-EG" else "en-US")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        runCatching { engine.startListening(intent) }
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startListening() else errorText = if (isArabic) "لازم تسمح بالمايك عشان أسمعك" else "Microphone permission is required"
    }

    LaunchedEffect(attempt) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted) startListening() else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    DisposableEffect(Unit) { onDispose { stopAndRelease() } }

    BackHandler(enabled = true) {
        stopAndRelease()
        onClose()
    }

    val animatedLevel by animateFloatAsState(targetValue = level, animationSpec = tween(120), label = "voiceLevel")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB3000000)),
        contentAlignment = Alignment.Center
    ) {
        GlassSurface(
            shape = RoundedCornerShape(34.dp),
            strong = true,
            modifier = Modifier.width(720.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(28.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (isArabic) "البحث الصوتي" else "Voice search",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold
                )

                // Siri-style bars driven by the mic level
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.height(84.dp)
                ) {
                    listOf(0.45f, 0.75f, 1f, 0.62f, 0.9f, 0.55f, 0.8f, 0.4f, 0.65f).forEach { factor ->
                        Box(
                            modifier = Modifier
                                .width(9.dp)
                                .height((12 + 62 * animatedLevel * factor).dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(colors.accent, colors.accentAlt)
                                    )
                                )
                        )
                    }
                }

                Text(
                    text = partial.ifBlank { status },
                    color = LiquidPalette.TextSecondary,
                    fontSize = 15.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                errorText?.let { message ->
                    Text(message, color = colors.danger, fontSize = 13.sp, textAlign = TextAlign.Center)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    GlassPillButton(
                        label = if (isArabic) "جرب تاني" else "Try again",
                        primary = true,
                        onClick = {
                            stopAndRelease()
                            attempt += 1
                        }
                    )
                    GlassPillButton(
                        label = if (isArabic) "اقفل" else "Close",
                        onClick = {
                            stopAndRelease()
                            onClose()
                        }
                    )
                    Spacer(Modifier.width(4.dp))
                    GlassPillButton(
                        label = if (isArabic) "استخدم بحث الجهاز" else "Use system search",
                        onClick = {
                            stopAndRelease()
                            onFallbackToSystem()
                        }
                    )
                }
            }
        }
    }
}
