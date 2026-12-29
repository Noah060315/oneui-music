package com.noah060315.oneuimusic.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Reorder
import androidx.compose.material.icons.rounded.SwitchAccount
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.noah060315.oneuimusic.BuildConfig
import com.noah060315.oneuimusic.data.LocalLibraryState
import com.noah060315.oneuimusic.data.UserPreferences
import com.noah060315.oneuimusic.data.model.AccountOption
import com.noah060315.oneuimusic.data.model.AccountState
import com.noah060315.oneuimusic.data.model.HomeRowOrderMode
import com.noah060315.oneuimusic.data.model.MediaCardItem
import com.noah060315.oneuimusic.data.model.PreferredAudioQuality
import com.noah060315.oneuimusic.data.model.Track
import com.noah060315.oneuimusic.ui.components.ArtworkCache
import com.noah060315.oneuimusic.ui.components.ArtworkCard
import com.noah060315.oneuimusic.ui.components.OneUiGroupedCard
import com.noah060315.oneuimusic.ui.components.OneUiInsetDivider
import com.noah060315.oneuimusic.ui.components.oneUiRecoilClickable
import com.noah060315.oneuimusic.ui.theme.OneUiMotion
import com.noah060315.oneuimusic.ui.theme.OneUiShapes
import com.noah060315.oneuimusic.ui.theme.OneUiSpacing
import com.noah060315.oneuimusic.ui.theme.OneUiTheme
import com.noah060315.oneuimusic.ui.theme.ThemeMode

private val OneUiDividerInset = 68.dp
private val ViewingAreaHeight = 196.dp
private val CollapsedHeaderHeight = 56.dp

/**
 * Menu screen redesigned around Samsung's official One UI design principles:
 * - Upper **Viewing Area** with centered large title & glanceable subtitle that smoothly collapses
 *   into a compact pinned app bar as the user scrolls.
 * - Lower **Interaction Area** organized into distinct rounded **Focus Blocks** (`26.dp` cards)
 *   for comfortable one-handed thumb reach.
 * - Tinted circular icon badges, concise row labels, highlighted blue value subtexts,
 *   right-aligned toggle switches, and `48.dp` minimum touch targets throughout.
 */
@Composable
fun MenuScreen(
    preferences: UserPreferences,
    accountState: AccountState,
    localLibraryState: LocalLibraryState = LocalLibraryState(),
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onSwitchAccount: (AccountOption) -> Unit,
    onRefreshLibrary: () -> Unit,
    onOpenLikedSongs: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenOfflineLibrary: () -> Unit = {},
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
    val density = LocalDensity.current
    val listState = rememberLazyListState()

    var showPlaylists by remember { mutableStateOf(false) }
    var showAlbums by remember { mutableStateOf(false) }
    var showArtists by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var showAccountSwitcher by remember { mutableStateOf(false) }
    var prewarmStatus by remember { mutableStateOf("Ready") }

    val collapseRangePx = with(density) { (ViewingAreaHeight - CollapsedHeaderHeight).toPx() }
    val collapseProgress by remember(collapseRangePx) {
        derivedStateOf {
            when {
                listState.firstVisibleItemIndex > 0 -> 1f
                collapseRangePx <= 0f -> 0f
                else -> (listState.firstVisibleItemScrollOffset / collapseRangePx).coerceIn(0f, 1f)
            }
        }
    }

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
                            AccountAvatar(avatarUrl = option.avatarUrl, size = 38.dp)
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

    val isPremium = accountState.isPremium
    val qualityName = preferences.audioQuality.name.lowercase().replaceFirstChar { it.uppercase() }
    val qualityLabel = when {
        isPremium -> "$qualityName • YouTube Music Premium (up to 256 kbps)"
        accountState.isSignedIn -> "$qualityName • Standard (256 kbps requires Premium)"
        else -> "$qualityName • Sign in with Premium for 256 kbps"
    }
    val rowLayoutLabel = if (preferences.homeRowOrderMode == HomeRowOrderMode.AUTOMATIC) {
        "Automatic"
    } else {
        "Manual order"
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(
                start = OneUiSpacing.ScreenHorizontal,
                end = OneUiSpacing.ScreenHorizontal,
                bottom = OneUiSpacing.BottomListClearance,
            ),
        ) {
            // 1. One UI Viewing Area (spacious centered large header for comfortable glanceability)
            item(key = "menu_viewing_area") {
                val viewingAlpha = (1f - collapseProgress * 1.45f).coerceIn(0f, 1f)
                val viewingShift = collapseProgress * 28f
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .height(ViewingAreaHeight)
                        .graphicsLayer {
                            alpha = viewingAlpha
                            translationY = viewingShift
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 24.dp),
                    ) {
                        Text(
                            text = "Menu",
                            color = colors.onSurfaceHighest,
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Normal,
                            letterSpacing = (-0.6).sp,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (accountState.isSignedIn) {
                                accountState.profile?.name ?: "YouTube Music connected"
                            } else {
                                "Library, playback & appearance"
                            },
                            color = colors.onSurfaceLowest,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // 2. Focus Block: Account
            item(key = "account_group") {
                OneUiFocusBlockHeader("Account")
                OneUiGroupedCard {
                    if (!accountState.isSignedIn) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 18.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OneUiIconBadge(
                                    icon = Icons.Rounded.AccountCircle,
                                    tint = colors.primaryHigh,
                                    size = 44.dp,
                                    iconSize = 28.dp,
                                )
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "YouTube Music",
                                        color = colors.onSurfaceHighest,
                                        fontSize = 16.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "Sync songs, playlists, and history",
                                        color = colors.onSurfaceLowest,
                                        fontSize = 13.sp,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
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
                                    text = "Sign in",
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    } else {
                        val profile = accountState.profile
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 18.dp, end = 8.dp, top = 14.dp, bottom = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AccountAvatar(avatarUrl = profile?.avatarUrl, size = 48.dp)
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = profile?.name ?: "YouTube Music",
                                        color = colors.onSurfaceHighest,
                                        fontSize = 16.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false),
                                    )
                                    if (isPremium) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Box(
                                            modifier = Modifier
                                                .background(colors.primary.copy(alpha = 0.18f), OneUiShapes.Pill)
                                                .padding(horizontal = 8.dp, vertical = 2.dp),
                                        ) {
                                            Text(
                                                text = "Premium",
                                                color = colors.primaryHigh,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                            )
                                        }
                                    }
                                }
                                val subtitle = profile?.channelHandle
                                    ?: profile?.email
                                    ?: "Connected"
                                Text(
                                    text = subtitle,
                                    color = colors.primaryHigh,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (library.isLoading || accountState.isAuthenticating) {
                                Box(
                                    modifier = Modifier.size(48.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(
                                        color = colors.primaryHigh,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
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
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        }

                        if (accountState.availableAccounts.size > 1) {
                            OneUiInsetDivider(startInset = OneUiDividerInset)
                            OneUiSettingsRow(
                                icon = Icons.Rounded.SwitchAccount,
                                iconTint = colors.primaryHigh,
                                title = "Switch account",
                                subtitle = "${accountState.availableAccounts.size} available",
                                valueHighlight = true,
                                onClick = { showAccountSwitcher = true },
                            )
                        }

                        OneUiInsetDivider(startInset = OneUiDividerInset)
                        OneUiSettingsRow(
                            icon = Icons.AutoMirrored.Rounded.Logout,
                            iconTint = colors.functionalRed,
                            title = "Sign out",
                            subtitle = "Remove session from this device",
                            showChevron = false,
                            onClick = onSignOutClick,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }

            // 3. Focus Block: Library (Quick-Access One UI Tiles + Expandable Lists)
            item(key = "library_group") {
                OneUiFocusBlockHeader(
                    if (accountState.isSignedIn) "YouTube Music library" else "Library",
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OneUiQuickLibraryTile(
                        icon = Icons.Rounded.Favorite,
                        iconTint = colors.functionalRed,
                        title = "Liked songs",
                        countLabel = "$likedCount saved",
                        onClick = onOpenLikedSongs,
                        modifier = Modifier.weight(1f),
                    )
                    OneUiQuickLibraryTile(
                        icon = Icons.Rounded.History,
                        iconTint = colors.primaryHigh,
                        title = if (accountState.isSignedIn) "History" else "Recent",
                        countLabel = "$historyCount tracks",
                        onClick = onOpenHistory,
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                OneUiGroupedCard {
                    val localSubtitle = when {
                        !localLibraryState.hasPermission -> "Tap to allow access"
                        localLibraryState.isLoading -> "Scanning audio files..."
                        localLibraryState.tracks.isEmpty() -> "No audio files found"
                        else -> "${localLibraryState.tracks.size} songs"
                    }
                    OneUiSettingsRow(
                        icon = Icons.Rounded.PhoneAndroid,
                        iconTint = Color(0xFF28B59B),
                        title = "On this device",
                        subtitle = localSubtitle,
                        valueHighlight = localLibraryState.hasPermission && localLibraryState.tracks.isNotEmpty(),
                        onClick = onOpenOfflineLibrary,
                        modifier = Modifier.testTag("menu_on_this_device_row"),
                    )
                }

                if (accountState.isSignedIn) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OneUiGroupedCard {
                        // Playlists expandable row with quick "+" action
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
                            OneUiIconBadge(
                                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                                tint = colors.primaryHigh,
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Playlists",
                                    color = colors.onSurfaceHighest,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${library.playlists.size} playlists",
                                    color = colors.primaryHigh,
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
                            Icon(
                                imageVector = if (showPlaylists) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (showPlaylists) "Collapse playlists" else "Expand playlists",
                                tint = colors.muted,
                                modifier = Modifier
                                    .padding(end = 10.dp)
                                    .size(20.dp),
                            )
                        }
                        AnimatedVisibility(
                            visible = showPlaylists && library.playlists.isNotEmpty(),
                            enter = fadeIn(tween(180)) + expandVertically(tween(220)),
                            exit = fadeOut(tween(140)) + shrinkVertically(tween(180)),
                        ) {
                            Column {
                                OneUiInsetDivider(startInset = OneUiDividerInset)
                                library.playlists.forEachIndexed { idx, item ->
                                    MiniCardListItem(item = item, onClick = { onOpenLibraryCard(item) })
                                    if (idx < library.playlists.lastIndex) {
                                        OneUiInsetDivider(startInset = 72.dp)
                                    }
                                }
                            }
                        }

                        OneUiInsetDivider(startInset = OneUiDividerInset)
                        OneUiSettingsRow(
                            icon = Icons.Rounded.Album,
                            iconTint = colors.accentIndigo,
                            title = "Saved albums",
                            subtitle = "${library.albums.size} albums",
                            valueHighlight = true,
                            trailingIcon = if (showAlbums) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            onClick = { showAlbums = !showAlbums },
                        )
                        AnimatedVisibility(
                            visible = showAlbums && library.albums.isNotEmpty(),
                            enter = fadeIn(tween(180)) + expandVertically(tween(220)),
                            exit = fadeOut(tween(140)) + shrinkVertically(tween(180)),
                        ) {
                            Column {
                                OneUiInsetDivider(startInset = OneUiDividerInset)
                                library.albums.forEachIndexed { idx, item ->
                                    MiniCardListItem(item = item, onClick = { onOpenLibraryCard(item) })
                                    if (idx < library.albums.lastIndex) {
                                        OneUiInsetDivider(startInset = 72.dp)
                                    }
                                }
                            }
                        }

                        OneUiInsetDivider(startInset = OneUiDividerInset)
                        OneUiSettingsRow(
                            icon = Icons.Rounded.People,
                            iconTint = Color(0xFF28B59B),
                            title = "Artists",
                            subtitle = "${library.artists.size} subscribed",
                            valueHighlight = true,
                            trailingIcon = if (showArtists) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            onClick = { showArtists = !showArtists },
                        )
                        AnimatedVisibility(
                            visible = showArtists && library.artists.isNotEmpty(),
                            enter = fadeIn(tween(180)) + expandVertically(tween(220)),
                            exit = fadeOut(tween(140)) + shrinkVertically(tween(180)),
                        ) {
                            Column {
                                OneUiInsetDivider(startInset = OneUiDividerInset)
                                library.artists.forEachIndexed { idx, item ->
                                    MiniCardListItem(item = item, onClick = { onOpenLibraryCard(item) })
                                    if (idx < library.artists.lastIndex) {
                                        OneUiInsetDivider(startInset = 72.dp)
                                    }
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
                        modifier = Modifier.padding(start = 16.dp, top = 8.dp),
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
            }

            // 4. Focus Block: Playback
            item(key = "playback_group") {
                OneUiFocusBlockHeader("Playback")
                OneUiGroupedCard {
                    Column(
                        modifier = Modifier
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OneUiIconBadge(
                                icon = Icons.Rounded.GraphicEq,
                                tint = colors.primaryHigh,
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Audio quality",
                                    color = colors.onSurfaceHighest,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = qualityLabel,
                                    color = if (isPremium) colors.primaryHigh else colors.onSurfaceLowest,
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
                                    enabled = true,
                                    onClick = { onSelectAudioQuality(quality) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    OneUiInsetDivider(startInset = OneUiDividerInset)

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
                        OneUiIconBadge(
                            icon = Icons.Rounded.MusicNote,
                            tint = Color(0xFF28B59B),
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Song versions only",
                                color = colors.onSurfaceHighest,
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Prefer official audio tracks",
                                color = colors.onSurfaceLowest,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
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

                    OneUiInsetDivider(startInset = OneUiDividerInset)

                    OneUiSettingsRow(
                        icon = Icons.Rounded.Reorder,
                        iconTint = colors.accentIndigo,
                        title = "Home row layout",
                        subtitle = rowLayoutLabel,
                        valueHighlight = true,
                        onClick = onOpenHomeRowOrder,
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
            }

            // 5. Focus Block: Appearance & Engine
            item(key = "appearance_group") {
                OneUiFocusBlockHeader("Appearance")
                OneUiGroupedCard {
                    Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            OneUiIconBadge(
                                icon = Icons.Rounded.Palette,
                                tint = colors.accentIndigo,
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Theme",
                                    color = colors.onSurfaceHighest,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    text = when (preferences.themeMode) {
                                        ThemeMode.DARK -> "Dark"
                                        ThemeMode.LIGHT -> "Light"
                                        ThemeMode.SYSTEM -> "Follow system"
                                    },
                                    color = colors.primaryHigh,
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

                    OneUiInsetDivider(startInset = OneUiDividerInset)

                    OneUiSettingsRow(
                        icon = Icons.Rounded.Bolt,
                        iconTint = Color(0xFFF09D38),
                        title = "Prewarm stream engine",
                        subtitle = prewarmStatus,
                        valueHighlight = prewarmStatus != "Ready",
                        onClick = {
                            prewarmStatus = "Prewarming..."
                            onPrewarmClick()
                        },
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
            }

            // 6. Focus Block: About
            item(key = "about_group") {
                OneUiFocusBlockHeader("About")
                OneUiGroupedCard {
                    OneUiSettingsRow(
                        icon = Icons.Rounded.Info,
                        iconTint = colors.onSurfaceLow,
                        title = "Samsung Music",
                        subtitle = "Version ${BuildConfig.VERSION_NAME}",
                        showChevron = false,
                        onClick = {},
                    )
                }
            }
        }

        // Pinned compact One UI App Bar fading in cleanly as the Viewing Area collapses
        val barAlpha = ((collapseProgress - 0.55f) / 0.45f).coerceIn(0f, 1f)
        if (barAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(colors.background.copy(alpha = barAlpha * 0.94f))
                    .statusBarsPadding()
                    .height(CollapsedHeaderHeight),
                contentAlignment = Alignment.CenterStart,
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .padding(horizontal = OneUiSpacing.ScreenHorizontal + 4.dp),
                ) {
                    Text(
                        text = "Menu",
                        color = colors.onSurfaceHighest.copy(alpha = barAlpha),
                        fontSize = 21.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun OneUiFocusBlockHeader(text: String) {
    Text(
        text = text,
        color = OneUiTheme.colors.onSurfaceLowest,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 18.dp, bottom = 8.dp),
    )
}

@Composable
private fun OneUiIconBadge(
    icon: ImageVector,
    tint: Color,
    size: Dp = 36.dp,
    iconSize: Dp = 20.dp,
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
private fun OneUiQuickLibraryTile(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    countLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OneUiTheme.colors
    Column(
        modifier = modifier
            .clip(OneUiShapes.SectionCard)
            .oneUiRecoilClickable(
                scaleDown = OneUiMotion.RecoilCardScale,
                shape = OneUiShapes.SectionCard,
                onClick = onClick,
            )
            .background(colors.surface, OneUiShapes.SectionCard)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OneUiIconBadge(icon = icon, tint = iconTint, size = 38.dp, iconSize = 21.dp)
        Column {
            Text(
                text = title,
                color = colors.onSurfaceHighest,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = countLabel,
                color = colors.onSurfaceLowest,
                fontSize = 12.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AccountAvatar(
    avatarUrl: String?,
    size: Dp,
) {
    val colors = OneUiTheme.colors
    val context = LocalContext.current
    if (!avatarUrl.isNullOrBlank()) {
        val request = remember(context, avatarUrl) {
            ArtworkCache.buildRequest(context, avatarUrl)
        }
        AsyncImage(
            model = request,
            contentDescription = "Account avatar",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(colors.surfaceContainer),
        )
    } else {
        OneUiIconBadge(
            icon = Icons.Rounded.AccountCircle,
            tint = colors.primaryHigh,
            size = size,
            iconSize = size * 0.65f,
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
private fun OneUiSettingsRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    valueHighlight: Boolean = false,
    showChevron: Boolean = true,
    trailingIcon: ImageVector = Icons.Rounded.ChevronRight,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = OneUiTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .oneUiRecoilClickable(
                scaleDown = OneUiMotion.RecoilListScale,
                shape = RoundedCornerShape(0.dp),
                onClick = onClick,
            )
            .padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OneUiIconBadge(icon = icon, tint = iconTint)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colors.onSurfaceHighest,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = subtitle,
                color = if (valueHighlight) colors.primaryHigh else colors.onSurfaceLowest,
                fontSize = 12.5.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (showChevron) {
            Icon(
                imageVector = trailingIcon,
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
    enabled: Boolean = true,
) {
    val colors = OneUiTheme.colors
    val clickModifier = if (enabled) {
        Modifier.oneUiRecoilClickable(
            scaleDown = OneUiMotion.RecoilButtonScale,
            shape = OneUiShapes.Pill,
            onClick = onClick,
        )
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .height(48.dp)
            .then(clickModifier)
            .background(
                color = when {
                    !enabled -> colors.surfaceContainer
                    selected -> colors.primary
                    else -> colors.surfacePill
                },
                shape = OneUiShapes.Pill,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = when {
                !enabled -> colors.muted
                selected -> Color.White
                else -> colors.onSurfaceLow
            },
            fontSize = 13.5.sp,
            fontWeight = if (selected && enabled) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
