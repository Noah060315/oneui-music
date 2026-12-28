package com.noah060315.oneuimusic.ui.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Reorder
import androidx.compose.material.icons.rounded.SwitchAccount
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.noah060315.oneuimusic.BuildConfig
import com.noah060315.oneuimusic.data.UserPreferences
import com.noah060315.oneuimusic.data.model.AccountOption
import com.noah060315.oneuimusic.data.model.AccountState
import com.noah060315.oneuimusic.data.model.HomeRowOrderMode
import com.noah060315.oneuimusic.data.model.MediaCardItem
import com.noah060315.oneuimusic.data.model.PreferredAudioQuality
import com.noah060315.oneuimusic.data.model.Track
import com.noah060315.oneuimusic.ui.components.ArtworkCard
import com.noah060315.oneuimusic.ui.components.OneUiGroupedCard
import com.noah060315.oneuimusic.ui.components.OneUiInsetDivider
import com.noah060315.oneuimusic.ui.components.oneUiRecoilClickable
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiSpacing
import com.noah060315.oneuimusic.ui.theme.OneUiTheme
import com.noah060315.oneuimusic.ui.theme.ThemeMode

@Composable
fun MenuScreen(
    preferences: UserPreferences,
    accountState: AccountState,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onSwitchAccount: (AccountOption) -> Unit,
    onRefreshLibrary: () -> Unit,
    onOpenLikedSongs: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenLibraryCard: (MediaCardItem) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectAudioQuality: (PreferredAudioQuality) -> Unit,
    onToggleSongVersionsOnly: (Boolean) -> Unit = {},
    onOpenHomeRowOrder: () -> Unit = {},
    onPrewarmClick: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OneUiTheme.colors
    var showPlaylists by remember { mutableStateOf(false) }
    var showAlbums by remember { mutableStateOf(false) }
    var showArtists by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var showAccountSwitcher by remember { mutableStateOf(false) }
    var prewarmStatus by remember { mutableStateOf("Ready") }

    if (showCreatePlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            containerColor = colors.surface,
            title = { Text("New playlist", color = colors.onSurfaceHighest) },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    singleLine = true,
                    label = { Text("Playlist title") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = newPlaylistName.trim().isNotEmpty(),
                    onClick = {
                        onCreatePlaylist(newPlaylistName.trim())
                        newPlaylistName = ""
                        showCreatePlaylistDialog = false
                    },
                ) { Text("Create", color = colors.primaryHigh) }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) {
                    Text("Cancel", color = colors.onSurfaceLow)
                }
            },
        )
    }

    if (showAccountSwitcher) {
        AlertDialog(
            onDismissRequest = { showAccountSwitcher = false },
            containerColor = colors.surface,
            title = { Text("Switch account", color = colors.onSurfaceHighest) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    accountState.availableAccounts.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(OneUiShapes.MiniThumb)
                                .oneUiRecoilClickable(
                                    scaleDown = OneUiMotion.RecoilListScale,
                                    shape = OneUiShapes.MiniThumb,
                                    onClick = {
                                        showAccountSwitcher = false
                                        onSwitchAccount(option)
                                    },
                                )
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AccountAvatar(
                                avatarUrl = option.avatarUrl,
                                size = 38.dp,
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = option.name,
                                    color = colors.onSurfaceHighest,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val sub = option.channelHandle ?: option.byline
                                if (!sub.isNullOrBlank()) {
                                    Text(
                                        text = sub,
                                        color = colors.onSurfaceLowest,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (option.isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Active account",
                                    tint = colors.primaryHigh,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAccountSwitcher = false }) {
                    Text("Close", color = colors.primaryHigh)
                }
            },
        )
    }

    val library = accountState.library
    val likedCount = if (accountState.isSignedIn) library.likedSongs.size else preferences.likedTracks.size
    val historyCount = if (accountState.isSignedIn) library.history.size else preferences.recentTracks.size

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
        contentPadding = PaddingValues(
            start = OneUiSpacing.ScreenHorizontal,
            end = OneUiSpacing.ScreenHorizontal,
            bottom = OneUiSpacing.BottomListClearance,
        ),
    ) {
        item(key = "menu_header") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = 12.dp, bottom = 16.dp),
            ) {
                Text(
                    text = "Menu",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.onSurfaceHighest,
                )
            }
        }

        // YouTube Music Account Card
        item(key = "account_group") {
            OneUiGroupLabel("YouTube Music account")
            OneUiGroupedCard {
                if (!accountState.isSignedIn) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = null,
                                tint = colors.primaryHigh,
                                modifier = Modifier.size(40.dp),
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Connect your account",
                                    color = colors.onSurfaceHighest,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Sync liked songs, playlists, albums, artists, and history.",
                                    color = colors.onSurfaceLowest,
                                    fontSize = 12.5.sp,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("menu_sign_in_button")
                                .oneUiRecoilClickable(
                                    scaleDown = OneUiMotion.RecoilButtonScale,
                                    shape = OneUiShapes.Pill,
                                    onClick = onSignInClick,
                                )
                                .background(colors.primary, OneUiShapes.Pill),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Sign in to YouTube Music",
                                color = Color.White,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                } else {
                    val profile = accountState.profile
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AccountAvatar(avatarUrl = profile?.avatarUrl, size = 46.dp)
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile?.name ?: "YouTube Music",
                                color = colors.onSurfaceHighest,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val subtitle = profile?.channelHandle
                                ?: profile?.email
                                ?: "Connected"
                            Text(
                                text = subtitle,
                                color = colors.onSurfaceLowest,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (library.isLoading || accountState.isAuthenticating) {
                            CircularProgressIndicator(
                                color = colors.primary,
                                strokeWidth = 2.dp,
                                modifier = Modifier
                                    .padding(end = 8.dp)
                                    .size(20.dp),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("menu_refresh_library_button")
                                    .oneUiRecoilClickable(
                                        scaleDown = OneUiMotion.RecoilButtonScale,
                                        shape = CircleShape,
                                        onClick = onRefreshLibrary,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Refresh library",
                                    tint = colors.onSurfaceLow,
                                    modifier = Modifier.size(21.dp),
                                )
                            }
                        }
                    }
                    if (accountState.availableAccounts.size > 1) {
                        OneUiInsetDivider(startInset = 56.dp)
                        OneUiMenuRow(
                            icon = Icons.Rounded.SwitchAccount,
                            title = "Switch channel or account",
                            subtitle = "${accountState.availableAccounts.size} available",
                            onClick = { showAccountSwitcher = true },
                        )
                    }
                    OneUiInsetDivider(startInset = 56.dp)
                    OneUiMenuRow(
                        icon = Icons.AutoMirrored.Rounded.Logout,
                        title = "Sign out",
                        subtitle = "Removes encrypted session and cookies from device",
                        showChevron = false,
                        onClick = onSignOutClick,
                    )
                }
            }
            Spacer(modifier = Modifier.height(22.dp))
        }

        // Library Group Card
        item(key = "library_group") {
            OneUiGroupLabel(if (accountState.isSignedIn) "YouTube Music library" else "Local library")
            OneUiGroupedCard {
                OneUiMenuRow(
                    icon = Icons.Rounded.Favorite,
                    title = "Liked songs",
                    subtitle = "$likedCount saved tracks",
                    onClick = onOpenLikedSongs,
                )
                OneUiInsetDivider(startInset = 56.dp)
                OneUiMenuRow(
                    icon = Icons.Rounded.History,
                    title = if (accountState.isSignedIn) "Listening history" else "Recently played",
                    subtitle = "$historyCount tracks",
                    onClick = onOpenHistory,
                )

                if (accountState.isSignedIn) {
                    OneUiInsetDivider(startInset = 56.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .oneUiRecoilClickable(
                                scaleDown = OneUiMotion.RecoilListScale,
                                shape = RoundedCornerShape(0.dp),
                                onClick = { showPlaylists = !showPlaylists },
                            )
                            .padding(start = 18.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                            contentDescription = null,
                            tint = colors.onSurfaceHigh,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Playlists",
                                color = colors.onSurfaceHighest,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "${library.playlists.size} playlists",
                                color = colors.onSurfaceLowest,
                                fontSize = 12.5.sp,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("menu_create_playlist_button")
                                .oneUiRecoilClickable(
                                    scaleDown = OneUiMotion.RecoilButtonScale,
                                    shape = CircleShape,
                                    onClick = { showCreatePlaylistDialog = true },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Create playlist",
                                tint = colors.primaryHigh,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    if (showPlaylists && library.playlists.isNotEmpty()) {
                        OneUiInsetDivider(startInset = 56.dp)
                        library.playlists.forEachIndexed { idx, item ->
                            MiniCardListItem(item = item, onClick = { onOpenLibraryCard(item) })
                            if (idx < library.playlists.lastIndex) {
                                OneUiInsetDivider(startInset = 72.dp)
                            }
                        }
                    }

                    OneUiInsetDivider(startInset = 56.dp)
                    OneUiMenuRow(
                        icon = Icons.Rounded.Album,
                        title = "Saved albums",
                        subtitle = "${library.albums.size} albums",
                        onClick = { showAlbums = !showAlbums },
                    )
                    if (showAlbums && library.albums.isNotEmpty()) {
                        OneUiInsetDivider(startInset = 56.dp)
                        library.albums.forEachIndexed { idx, item ->
                            MiniCardListItem(item = item, onClick = { onOpenLibraryCard(item) })
                            if (idx < library.albums.lastIndex) {
                                OneUiInsetDivider(startInset = 72.dp)
                            }
                        }
                    }

                    OneUiInsetDivider(startInset = 56.dp)
                    OneUiMenuRow(
                        icon = Icons.Rounded.People,
                        title = "Artists & subscriptions",
                        subtitle = "${library.artists.size} artists",
                        onClick = { showArtists = !showArtists },
                    )
                    if (showArtists && library.artists.isNotEmpty()) {
                        OneUiInsetDivider(startInset = 56.dp)
                        library.artists.forEachIndexed { idx, item ->
                            MiniCardListItem(item = item, onClick = { onOpenLibraryCard(item) })
                            if (idx < library.artists.lastIndex) {
                                OneUiInsetDivider(startInset = 72.dp)
                            }
                        }
                    }
                }
            }
            if (!library.errorMessage.isNullOrBlank()) {
                Text(
                    text = library.errorMessage,
                    color = colors.functionalRed,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(start = 16.dp, top = 6.dp),
                )
            }
            Spacer(modifier = Modifier.height(22.dp))
        }

        // Playback & Appearance Group Card
        item(key = "settings_group") {
            OneUiGroupLabel("Playback & appearance")
            OneUiGroupedCard {
                // Audio Quality Row
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = colors.primaryHigh,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = "Streaming audio quality",
                                color = colors.onSurfaceHighest,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "Applied when resolving InnerTubeX streams",
                                color = colors.onSurfaceLowest,
                                fontSize = 12.5.sp,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PreferredAudioQuality.entries.forEach { quality ->
                            val selected = preferences.audioQuality == quality
                            val label = quality.name.lowercase().replaceFirstChar { it.uppercase() }
                            OneUiChoicePill(
                                label = label,
                                selected = selected,
                                onClick = { onSelectAudioQuality(quality) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                OneUiInsetDivider(startInset = 56.dp)

                // Song versions only toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .oneUiRecoilClickable(
                            scaleDown = OneUiMotion.RecoilListScale,
                            shape = RoundedCornerShape(0.dp),
                            onClick = { onToggleSongVersionsOnly(!preferences.songVersionsOnly) },
                        )
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = colors.primaryHigh,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Song versions only",
                            color = colors.onSurfaceHighest,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Prefer official audio tracks and skip music video versions",
                            color = colors.onSurfaceLowest,
                            fontSize = 12.5.sp,
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Switch(
                        checked = preferences.songVersionsOnly,
                        onCheckedChange = onToggleSongVersionsOnly,
                        modifier = Modifier.testTag("menu_song_versions_toggle"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = colors.primary,
                        ),
                    )
                }

                OneUiInsetDivider(startInset = 56.dp)

                OneUiMenuRow(
                    icon = Icons.Rounded.Reorder,
                    title = "Home row layout",
                    subtitle = if (preferences.homeRowOrderMode == HomeRowOrderMode.AUTOMATIC) {
                        "Automatic • Quick picks, Listen again, Radios & more"
                    } else {
                        "Manual • Custom row order"
                    },
                    onClick = onOpenHomeRowOrder,
                )

                OneUiInsetDivider(startInset = 56.dp)

                // Theme Selector Row
                Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = colors.accentIndigo,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = "Theme",
                                color = colors.onSurfaceHighest,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = "Authentic One UI 8/9 SESL color tokens",
                                color = colors.onSurfaceLowest,
                                fontSize = 12.5.sp,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ThemeMode.entries.forEach { mode ->
                            val selected = preferences.themeMode == mode
                            val label = when (mode) {
                                ThemeMode.DARK -> "Dark"
                                ThemeMode.LIGHT -> "Light"
                                ThemeMode.SYSTEM -> "System"
                            }
                            OneUiChoicePill(
                                label = label,
                                selected = selected,
                                onClick = { onSelectTheme(mode) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                OneUiInsetDivider(startInset = 56.dp)

                OneUiMenuRow(
                    icon = Icons.Rounded.Bolt,
                    title = "Prewarm stream engine",
                    subtitle = prewarmStatus,
                    onClick = {
                        prewarmStatus = "Prewarming InnerTubeX..."
                        onPrewarmClick()
                    },
                )
            }
            Spacer(modifier = Modifier.height(22.dp))
        }

        // About Group Card
        item(key = "about_group") {
            OneUiGroupLabel("About")
            OneUiGroupedCard {
                OneUiMenuRow(
                    icon = Icons.Rounded.Info,
                    title = "Samsung Music (One UI Compose)",
                    subtitle = "v${BuildConfig.VERSION_NAME} • InnerTubeX + Media3 + SESL Tokens",
                    showChevron = false,
                    onClick = {},
                )
            }
        }
    }
}

@Composable
private fun AccountAvatar(
    avatarUrl: String?,
    size: androidx.compose.ui.unit.Dp,
) {
    val colors = OneUiTheme.colors
    if (!avatarUrl.isNullOrBlank()) {
        AsyncImage(
            model = avatarUrl,
            contentDescription = "Account avatar",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(colors.surfaceContainer),
        )
    } else {
        Icon(
            imageVector = Icons.Rounded.AccountCircle,
            contentDescription = "Account avatar",
            tint = colors.primaryHigh,
            modifier = Modifier.size(size),
        )
    }
}

@Composable
private fun MiniCardListItem(
    item: MediaCardItem,
    onClick: () -> Unit,
) {
    val colors = OneUiTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .oneUiRecoilClickable(
                scaleDown = OneUiMotion.RecoilListScale,
                shape = RoundedCornerShape(0.dp),
                onClick = onClick,
            )
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtworkCard(
            imageUrl = item.thumbnailUrl,
            title = item.title,
            size = 42.dp,
            shape = OneUiShapes.MiniThumb,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                color = colors.onSurfaceHighest,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = item.subtitle,
                color = colors.onSurfaceLowest,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun OneUiGroupLabel(text: String) {
    Text(
        text = text,
        color = OneUiTheme.colors.onSurfaceLowest,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 16.dp, bottom = 8.dp),
    )
}

@Composable
private fun OneUiMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    showChevron: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = OneUiTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .oneUiRecoilClickable(
                scaleDown = OneUiMotion.RecoilListScale,
                shape = RoundedCornerShape(0.dp),
                onClick = onClick,
            )
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.onSurfaceHigh,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.onSurfaceHighest,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = colors.onSurfaceLowest,
                fontSize = 12.5.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (showChevron) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.muted,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun OneUiChoicePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OneUiTheme.colors
    Box(
        modifier = modifier
            .height(36.dp)
            .oneUiRecoilClickable(
                scaleDown = OneUiMotion.RecoilButtonScale,
                shape = OneUiShapes.Pill,
                onClick = onClick,
            )
            .background(
                color = if (selected) colors.primary else colors.surfacePill,
                shape = OneUiShapes.Pill,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) colors.onSurfaceHighest else colors.onSurfaceLow,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        )
    }
}
