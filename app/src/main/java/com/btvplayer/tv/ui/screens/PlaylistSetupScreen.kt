package com.btvplayer.tv.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.btvplayer.tv.data.PlaylistConfig
import com.btvplayer.tv.data.PlaylistType
import com.btvplayer.tv.data.QrCompanionServer
import com.btvplayer.tv.ui.components.GlassPillButton
import com.btvplayer.tv.ui.components.GlassTextField
import com.btvplayer.tv.ui.components.generateQrBitmap
import com.btvplayer.tv.ui.i18n.AppStrings
import com.btvplayer.tv.ui.theme.GlassSurface
import com.btvplayer.tv.ui.theme.LiquidPalette
import java.util.UUID

@Composable
fun PlaylistSetupScreen(
    strings: AppStrings,
    syncing: Boolean,
    errorText: String?,
    onConnect: (PlaylistConfig) -> Unit,
    onLoadDemo: () -> Unit,
    onClose: () -> Unit
) {
    var mode by remember { mutableStateOf(PlaylistType.XTREAM) }
    var name by remember { mutableStateOf("My IPTV") }
    var server by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var m3uUrl by remember { mutableStateOf("") }
    var qrReceived by remember { mutableStateOf(false) }

    val qrServer = remember {
        QrCompanionServer(port = 8787) { received ->
            qrReceived = true
            onConnect(received)
        }
    }
    val qrUrl = remember { qrServer.localUrl() }
    val qrBitmap = remember(qrUrl) { generateQrBitmap(qrUrl, 340) }

    DisposableEffect(Unit) {
        qrServer.start()
        onDispose { qrServer.stop() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 36.dp, vertical = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassSurface(
            shape = RoundedCornerShape(34.dp),
            strong = true,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(strings.playlistSetupTitle, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    GlassPillButton(label = strings.back, icon = Icons.Rounded.ArrowBack, onClick = onClose)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Phone QR Code Panel
                    Column(
                        modifier = Modifier
                            .width(260.dp)
                            .clip(RoundedCornerShape(26.dp))
                            .background(Color(0x18FFFFFF))
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Text(strings.qrTitle, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                        if (qrBitmap != null) {
                            Box(
                                modifier = Modifier
                                    .size(164.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color.White)
                                    .padding(10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(bitmap = qrBitmap, contentDescription = "QR", modifier = Modifier.fillMaxSize())
                            }
                        }
                        Text(qrUrl, color = LiquidPalette.AppleBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = strings.qrSub,
                            color = LiquidPalette.TextSecondary,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center
                        )
                        if (qrReceived) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = LiquidPalette.EmeraldLive, modifier = Modifier.size(15.dp))
                                Text(strings.qrReceived, color = LiquidPalette.EmeraldLive, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        } else {
                            Text(strings.qrWaiting, color = LiquidPalette.TextMuted, fontSize = 10.sp)
                        }
                    }

                    // Remote Input Form
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GlassPillButton(
                                label = strings.xtreamTab,
                                primary = mode == PlaylistType.XTREAM,
                                onClick = { mode = PlaylistType.XTREAM }
                            )
                            GlassPillButton(
                                label = strings.m3uTab,
                                primary = mode == PlaylistType.M3U_URL,
                                onClick = { mode = PlaylistType.M3U_URL }
                            )
                        }

                        GlassTextField(label = strings.playlistName, value = name, onValueChange = { name = it }, placeholder = "My IPTV")

                        if (mode == PlaylistType.XTREAM) {
                            GlassTextField(label = strings.serverUrl, value = server, onValueChange = { server = it }, placeholder = "http://provider.com:8080")
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                GlassTextField(label = strings.username, value = username, onValueChange = { username = it }, modifier = Modifier.weight(1f))
                                GlassTextField(label = strings.password, value = password, onValueChange = { password = it }, isPassword = true, modifier = Modifier.weight(1f))
                            }
                        } else {
                            GlassTextField(label = strings.m3uTab, value = m3uUrl, onValueChange = { m3uUrl = it }, placeholder = "http://.../get.php?type=m3u_plus")
                        }

                        if (!errorText.isNullOrBlank()) {
                            Text(errorText, color = LiquidPalette.DangerRed, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }

                        Spacer(Modifier.height(4.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            GlassPillButton(
                                label = if (syncing) strings.syncing else strings.connectAndSync,
                                primary = true,
                                onClick = {
                                    if (!syncing) {
                                        val cfg = PlaylistConfig(
                                            id = UUID.randomUUID().toString(),
                                            name = name.ifBlank { "My IPTV" },
                                            type = mode,
                                            serverUrl = server.trim(),
                                            username = username.trim(),
                                            password = password.trim(),
                                            m3uUrl = m3uUrl.trim()
                                        )
                                        onConnect(cfg)
                                    }
                                }
                            )
                            GlassPillButton(
                                label = strings.loadDemo,
                                icon = Icons.Rounded.PlayArrow,
                                onClick = onLoadDemo
                            )
                            if (syncing) {
                                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}
