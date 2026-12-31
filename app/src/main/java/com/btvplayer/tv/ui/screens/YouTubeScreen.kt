package com.btvplayer.tv.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.btvplayer.tv.data.LocalStore
import com.btvplayer.tv.ui.components.GlassPillButton
import com.btvplayer.tv.ui.components.GlassTextField
import com.btvplayer.tv.ui.components.generateQrBitmap
import com.btvplayer.tv.ui.i18n.AppStrings
import com.btvplayer.tv.ui.theme.GlassFocusCard
import com.btvplayer.tv.ui.theme.GlassSurface
import com.btvplayer.tv.ui.theme.LiquidPalette
import com.btvplayer.tv.youtube.YtChannel
import com.btvplayer.tv.youtube.YtVideo
import com.btvplayer.tv.youtube.YouTubeAuth
import com.btvplayer.tv.youtube.YouTubeClient

private enum class YtTab { HOME, SUBSCRIPTIONS, CHANNELS, HISTORY, FOOTBALL, ACCOUNT, LOGIN }

/**
 * The YouTube section: our own screens, our own player, never a hand-off to another app.
 * Tabs: Home, Subscriptions, Channels, History, Football, My account, and QR sign-in.
 * Subscriptions/History work locally on the box; signing in with Google (device QR flow)
 * brings the account's real subscriptions and channel in on top of that.
 */
@Composable
fun YouTubeScreen(
    strings: AppStrings,
    onBack: () -> Unit,
    onPlay: (YtVideo) -> Unit
) {
    val context = LocalContext.current
    val store = remember { LocalStore(context) }

    var tab by remember { mutableStateOf(YtTab.HOME) }
    var query by remember { mutableStateOf("") }
    var videos by remember { mutableStateOf<List<YtVideo>>(emptyList()) }
    var homeVideos by remember { mutableStateOf<List<YtVideo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var searched by remember { mutableStateOf(false) }
    var retryTick by remember { mutableStateOf(0) }

    var followed by remember { mutableStateOf(store.loadYtFollowed()) }
    var history by remember { mutableStateOf(store.loadYtHistory()) }
    var selectedChannel by remember { mutableStateOf<YtChannel?>(null) }
    var accountChannel by remember { mutableStateOf<YtChannel?>(null) }
    var accountSubs by remember { mutableStateOf<List<YtChannel>>(emptyList()) }
    var signedIn by remember { mutableStateOf(store.loadYtTokens().second.isNotBlank()) }

    var deviceCode by remember { mutableStateOf<YouTubeAuth.DeviceCode?>(null) }
    var loginError by remember { mutableStateOf<String?>(null) }

    val firstControl = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        repeat(20) {
            if (runCatching { firstControl.requestFocus() }.isSuccess) return@LaunchedEffect
            kotlinx.coroutines.delay(30)
        }
    }
    BackHandler(enabled = true) {
        if (selectedChannel != null) {
            selectedChannel = null
            tab = YtTab.CHANNELS
        } else onBack()
    }

    fun play(video: YtVideo) {
        store.recordYtHistory(video)
        history = store.loadYtHistory()
        onPlay(video)
    }

    fun toggleFollow(channel: YtChannel) {
        followed = if (followed.any { it.id == channel.id }) {
            followed.filterNot { it.id == channel.id }
        } else {
            listOf(channel) + followed
        }
        store.saveYtFollowed(followed)
    }

    suspend fun validAccessToken(): String? {
        val (access, refresh, expiresAt) = store.loadYtTokens()
        if (access.isNotBlank() && System.currentTimeMillis() < expiresAt - 60_000) return access
        if (refresh.isBlank() || !YouTubeAuth.configured) return null
        return runCatching { YouTubeAuth.refresh(refresh) }.getOrNull()?.also { tokens ->
            store.saveYtTokens(tokens.accessToken, tokens.refreshToken, tokens.expiresAtMs)
        }?.accessToken
    }

    suspend fun loadAccount() {
        val token = validAccessToken() ?: return
        runCatching { YouTubeAuth.myChannel(token) }.getOrNull()?.let { accountChannel = it }
        runCatching { YouTubeAuth.subscriptions(token) }.getOrNull()?.let { accountSubs = it }
        signedIn = true
    }

    suspend fun loadTab(which: YtTab) {
        error = null
        when (which) {
            YtTab.HOME -> {
                loading = true
                runCatching { YouTubeClient.home() }
                    .onSuccess { videos = it; homeVideos = it }
                    .onFailure { error = it.message ?: "YouTube did not answer" }
                loading = false
            }
            YtTab.FOOTBALL -> {
                loading = true
                runCatching { YouTubeClient.football() }
                    .onSuccess { videos = it }
                    .onFailure { error = it.message ?: "YouTube did not answer" }
                loading = false
            }
            YtTab.HISTORY -> {
                history = store.loadYtHistory()
                videos = history
                loading = false
            }
            YtTab.SUBSCRIPTIONS -> {
                loading = true
                loadAccount()
                val ids = (accountSubs.map { it.id } + followed.map { it.id }).distinct()
                if (ids.isEmpty()) {
                    videos = emptyList()
                } else {
                    runCatching { YouTubeClient.channelsVideos(ids) }
                        .onSuccess { videos = it }
                        .onFailure { error = it.message ?: "YouTube did not answer" }
                }
                loading = false
            }
            YtTab.CHANNELS -> {
                if (homeVideos.isEmpty()) {
                    loading = true
                    runCatching { YouTubeClient.home() }
                        .onSuccess { homeVideos = it }
                        .onFailure { error = it.message ?: "YouTube did not answer" }
                    loading = false
                }
                loadAccount()
            }
            YtTab.ACCOUNT -> {
                loading = false
                loadAccount()
            }
            YtTab.LOGIN -> loading = false
        }
    }

    LaunchedEffect(tab, retryTick) {
        if (tab != YtTab.LOGIN) deviceCode = null
        if (selectedChannel == null) loadTab(tab)
    }

    // QR sign-in: request a device code, show it as a QR, poll until approved on the phone.
    LaunchedEffect(tab) {
        if (tab == YtTab.LOGIN && YouTubeAuth.configured && !signedIn) {
            loginError = null
            runCatching {
                val device = YouTubeAuth.requestDeviceCode()
                deviceCode = device
                val tokens = YouTubeAuth.pollForTokens(device)
                store.saveYtTokens(tokens.accessToken, tokens.refreshToken, tokens.expiresAtMs)
                signedIn = true
                loadAccount()
                tab = YtTab.ACCOUNT
            }.onFailure { loginError = it.message }
        }
    }

    LaunchedEffect(query, searched) {
        val q = query.trim()
        if (searched && q.isNotEmpty()) {
            loading = true
            error = null
            selectedChannel = null
            runCatching { YouTubeClient.search(q) }
                .onSuccess { videos = it }
                .onFailure { error = it.message ?: "YouTube did not answer" }
            loading = false
            searched = false
        }
    }

    val channels = remember(homeVideos, followed, accountSubs) {
        val fromVideos = homeVideos
            .filter { it.channelId.isNotBlank() }
            .distinctBy { it.channelId }
            .map { YtChannel(it.channelId, it.channel.ifBlank { it.channelId }) }
        (accountSubs + followed + fromVideos).distinctBy { it.id }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B1220))
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassPillButton(
                label = strings.back,
                onClick = onBack,
                modifier = Modifier.focusRequester(firstControl)
            )
            Text(
                text = strings.youtubeTitle,
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.width(420.dp)) {
                GlassTextField(
                    label = strings.youtubeSearch,
                    value = query,
                    onValueChange = { query = it },
                    placeholder = strings.youtubeSearchHint
                )
            }
            GlassPillButton(
                label = strings.youtubeSearch,
                onClick = { if (query.trim().isNotEmpty()) searched = true }
            )
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(
                listOf(
                    YtTab.HOME to strings.ytTabHome,
                    YtTab.SUBSCRIPTIONS to strings.ytTabSubscriptions,
                    YtTab.CHANNELS to strings.ytTabChannel,
                    YtTab.HISTORY to strings.ytTabHistory,
                    YtTab.FOOTBALL to strings.ytTabFootball,
                    YtTab.ACCOUNT to strings.ytTabAccount,
                    YtTab.LOGIN to strings.ytTabLogin
                )
            ) { (which, label) ->
                GlassPillButton(
                    label = label,
                    primary = tab == which && selectedChannel == null,
                    onClick = {
                        selectedChannel = null
                        tab = which
                    }
                )
            }
        }

        selectedChannel?.let { channel ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(channel.name, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                GlassPillButton(
                    label = if (followed.any { it.id == channel.id }) strings.ytFollowing else strings.ytFollow,
                    onClick = { toggleFollow(channel) }
                )
            }
        }

        when {
            loading -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Color.White)
            }
            error != null -> GlassSurface(
                shape = RoundedCornerShape(20.dp),
                strong = true,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.youtubeFailed, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(error ?: "", color = LiquidPalette.TextSecondary, fontSize = 12.sp)
                    GlassPillButton(label = strings.youtubeRetry, onClick = { retryTick += 1 })
                }
            }
            tab == YtTab.LOGIN && selectedChannel == null -> LoginPanel(
                strings = strings,
                signedIn = signedIn,
                accountName = accountChannel?.name.orEmpty(),
                device = deviceCode,
                loginError = loginError,
                onSignOut = {
                    store.clearYtTokens()
                    signedIn = false
                    accountChannel = null
                    accountSubs = emptyList()
                }
            )
            tab == YtTab.ACCOUNT && selectedChannel == null -> AccountPanel(
                strings = strings,
                signedIn = signedIn,
                account = accountChannel,
                subscriptionsCount = accountSubs.size,
                followedCount = followed.size,
                historyCount = history.size,
                onGoLogin = { tab = YtTab.LOGIN },
                onSignOut = {
                    store.clearYtTokens()
                    signedIn = false
                    accountChannel = null
                    accountSubs = emptyList()
                }
            )
            tab == YtTab.CHANNELS && selectedChannel == null -> {
                if (channels.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(strings.youtubeEmpty, color = LiquidPalette.TextSecondary, fontSize = 14.sp)
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(channels, key = { it.id }) { channel ->
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                GlassFocusCard(
                                    onClick = {
                                        selectedChannel = channel
                                        loading = true
                                        error = null
                                    },
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (channel.avatar.isNotBlank()) {
                                            AsyncImage(
                                                model = channel.avatar,
                                                contentDescription = channel.name,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.size(64.dp).clip(CircleShape)
                                            )
                                        } else {
                                            Box(
                                                modifier = Modifier.size(64.dp).clip(CircleShape)
                                                    .background(Color(0x33FFFFFF)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    channel.name.take(1),
                                                    color = Color.White,
                                                    fontSize = 24.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                        Text(
                                            channel.name,
                                            color = Color.White,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                GlassPillButton(
                                    label = if (followed.any { it.id == channel.id }) {
                                        strings.ytFollowing
                                    } else strings.ytFollow,
                                    onClick = { toggleFollow(channel) }
                                )
                            }
                        }
                    }
                }
            }
            videos.isEmpty() -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = when (tab) {
                        YtTab.HISTORY -> strings.ytHistoryEmpty
                        YtTab.SUBSCRIPTIONS -> strings.ytSubscriptionsEmpty
                        else -> strings.youtubeEmpty
                    },
                    color = LiquidPalette.TextSecondary,
                    fontSize = 14.sp
                )
            }
            else -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (tab == YtTab.HISTORY && selectedChannel == null) {
                    GlassPillButton(
                        label = strings.ytClearHistory,
                        onClick = {
                            store.clearYtHistory()
                            history = emptyList()
                            videos = emptyList()
                        }
                    )
                }
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(videos, key = { it.id }) { video ->
                        YouTubeCard(video = video, onClick = { play(video) })
                    }
                }
            }
        }
    }

    // Opening a channel loads its real videos into the same grid.
    LaunchedEffect(selectedChannel) {
        val channel = selectedChannel ?: return@LaunchedEffect
        loading = true
        error = null
        runCatching { YouTubeClient.channel(channel.id) }
            .onSuccess { (_, list) -> videos = list }
            .onFailure { error = it.message ?: "YouTube did not answer" }
        loading = false
    }
}

@Composable
private fun LoginPanel(
    strings: AppStrings,
    signedIn: Boolean,
    accountName: String,
    device: YouTubeAuth.DeviceCode?,
    loginError: String?,
    onSignOut: () -> Unit
) {
    GlassSurface(shape = RoundedCornerShape(20.dp), strong = true, modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when {
                signedIn -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = strings.ytSignedInAs + " " + accountName,
                        color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold
                    )
                    GlassPillButton(label = strings.ytSignOut, onClick = onSignOut)
                }
                !YouTubeAuth.configured -> Text(
                    text = strings.ytLoginNotConfigured,
                    color = LiquidPalette.TextSecondary, fontSize = 14.sp
                )
                device == null -> CircularProgressIndicator(color = Color.White)
                else -> {
                    val qr = remember(device.verificationUrlComplete) {
                        generateQrBitmap(device.verificationUrlComplete, 320)
                    }
                    if (qr != null) {
                        Image(
                            bitmap = qr,
                            contentDescription = "QR",
                            modifier = Modifier.size(190.dp).clip(RoundedCornerShape(12.dp))
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(strings.ytLoginTitle, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text(strings.ytLoginSub, color = LiquidPalette.TextSecondary, fontSize = 13.sp)
                        Text(
                            device.userCode,
                            color = LiquidPalette.GoldAccent, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold
                        )
                        Text(device.verificationUrl, color = LiquidPalette.TextSecondary, fontSize = 12.sp)
                        Text(strings.ytLoginWaiting, color = LiquidPalette.TextSecondary, fontSize = 12.sp)
                        loginError?.let { Text(it, color = LiquidPalette.GoldAccent, fontSize = 12.sp) }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountPanel(
    strings: AppStrings,
    signedIn: Boolean,
    account: YtChannel?,
    subscriptionsCount: Int,
    followedCount: Int,
    historyCount: Int,
    onGoLogin: () -> Unit,
    onSignOut: () -> Unit
) {
    GlassSurface(shape = RoundedCornerShape(20.dp), strong = true, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (signedIn && account != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (account.avatar.isNotBlank()) {
                        AsyncImage(
                            model = account.avatar,
                            contentDescription = account.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(64.dp).clip(CircleShape)
                        )
                    }
                    Column {
                        Text(account.name, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        if (account.subscribers.isNotBlank()) {
                            Text(
                                account.subscribers,
                                color = LiquidPalette.TextSecondary, fontSize = 12.sp
                            )
                        }
                    }
                }
                Text(
                    text = strings.ytTabSubscriptions + ": " + subscriptionsCount,
                    color = LiquidPalette.TextSecondary, fontSize = 13.sp
                )
                GlassPillButton(label = strings.ytSignOut, onClick = onSignOut)
            } else {
                Text(strings.ytAccountLocal, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = strings.ytTabHistory + ": " + historyCount + "   ·   " +
                        strings.ytTabSubscriptions + ": " + followedCount,
                    color = LiquidPalette.TextSecondary, fontSize = 13.sp
                )
                GlassPillButton(label = strings.ytTabLogin, primary = true, onClick = onGoLogin)
            }
        }
    }
}

@Composable
private fun YouTubeCard(video: YtVideo, onClick: () -> Unit) {
    GlassFocusCard(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x22FFFFFF))
            ) {
                if (video.thumbnail.isNotBlank()) {
                    AsyncImage(
                        model = video.thumbnail,
                        contentDescription = video.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (video.duration.isNotBlank()) {
                    Text(
                        text = video.duration,
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color(0xCC000000))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = video.title,
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
            Text(
                text = listOf(video.channel, video.meta).filter { it.isNotBlank() }.joinToString(" · "),
                color = LiquidPalette.TextSecondary,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}
