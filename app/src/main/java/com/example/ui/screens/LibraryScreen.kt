package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.components.TrackItem
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.HiResGold
import com.example.ui.theme.LocalAppColors
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.VioletSecondary
import com.example.ui.viewmodel.LibraryTab
import com.example.ui.viewmodel.MusicPlayerViewModel

@Composable
fun LibraryScreen(
    viewModel: MusicPlayerViewModel,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppColors.current
    val allTracks by viewModel.allTracks.collectAsState()
    val hiResTracks by viewModel.hiResTracks.collectAsState()
    val youTubeTracks by viewModel.youTubeTracks.collectAsState()
    val activeYouTubeTrack by viewModel.activeYouTubeTrack.collectAsState()
    val favoriteTracks by viewModel.favoriteTracks.collectAsState()
    val recentlyPlayed by viewModel.recentlyPlayed.collectAsState()
    val playerState by viewModel.playerState.collectAsState()
    val selectedTab by viewModel.selectedTab.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val themeMode by viewModel.themeMode.collectAsState()

    // SAF file picker for importing local audio files (FLAC, WAV, MP3, etc.)
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importAudioFile(uri)
        }
    }

    // Determine displayed tracks based on Tab and Search
    val baseList = when (selectedTab) {
        LibraryTab.ALL -> allTracks
        LibraryTab.HI_RES -> hiResTracks
        LibraryTab.YOUTUBE -> youTubeTracks
        LibraryTab.FAVORITES -> favoriteTracks
        LibraryTab.RECENT -> recentlyPlayed
    }

    val filteredTracks = remember(baseList, searchQuery) {
        if (searchQuery.isBlank()) {
            baseList
        } else {
            baseList.filter {
                it.title.contains(searchQuery, ignoreCase = true) ||
                it.artist.contains(searchQuery, ignoreCase = true) ||
                it.album.contains(searchQuery, ignoreCase = true) ||
                it.formatTag.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
    ) {
        // App Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.dam_mp3_logo),
                        contentDescription = "Logo DAM MUSIC PLAYER",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "DAM MUSIC PLAYER",
                        fontWeight = FontWeight.Black,
                        fontSize = 17.sp,
                        color = colors.textPrimary,
                        letterSpacing = 0.5.sp
                    )
                    Text(
                        text = "Pemutar Musik Fidelitas Tinggi",
                        fontSize = 11.sp,
                        color = colors.primary
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                // Theme Mode Selector Button
                IconButton(
                    onClick = { viewModel.setShowThemeDialog(true) },
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(colors.card)
                        .border(1.dp, colors.border, CircleShape)
                        .testTag("theme_toggle_button")
                ) {
                    Icon(
                        imageVector = when (themeMode) {
                            AppThemeMode.DARK -> Icons.Default.DarkMode
                            AppThemeMode.LIGHT -> Icons.Default.LightMode
                            AppThemeMode.SYSTEM -> Icons.Default.BrightnessAuto
                        },
                        contentDescription = "Pilih Tema Tampilan",
                        tint = when (themeMode) {
                            AppThemeMode.LIGHT -> Color(0xFFF59E0B)
                            AppThemeMode.DARK -> Color(0xFF00E5FF)
                            AppThemeMode.SYSTEM -> Color(0xFFA855F7)
                        },
                        modifier = Modifier.size(19.dp)
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Hi-Res Badge Header Indicator
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0x22F59E0B))
                        .border(1.dp, HiResGold.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.WorkspacePremium,
                            contentDescription = null,
                            tint = HiResGold,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "24-BIT",
                            color = HiResGold,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = 0.5.sp,
                            modifier = Modifier.padding(start = 3.dp)
                        )
                    }
                }
            }
        }

        // Search Bar
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { viewModel.setSearchQuery(it) },
            placeholder = { Text("Cari judul, artis, format (FLAC, WAV)...", color = colors.textMuted, fontSize = 13.sp) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Cari",
                    tint = colors.primary,
                    modifier = Modifier.size(20.dp)
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { viewModel.setSearchQuery("") }) {
                        Icon(
                            imageVector = Icons.Default.Clear,
                            contentDescription = "Hapus pencarian",
                            tint = colors.textMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .testTag("library_search_input"),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.card,
                unfocusedContainerColor = colors.card,
                focusedBorderColor = colors.primary,
                unfocusedBorderColor = colors.border,
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary
            )
        )

        // Filter Tabs (Semua, Hi-Res, YouTube, Favorit, Terakhir Diputar)
        val ytTabLabel = stringResource(id = R.string.yt_tab_label, youTubeTracks.size)
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val tabs = listOf(
                LibraryTab.ALL to "Semua Lagu (${allTracks.size})",
                LibraryTab.HI_RES to "Hi-Res Lossless (${hiResTracks.size})",
                LibraryTab.YOUTUBE to ytTabLabel,
                LibraryTab.FAVORITES to "Favorit (${favoriteTracks.size})",
                LibraryTab.RECENT to "Terakhir Diputar"
            )

            items(tabs) { (tab, title) ->
                val isSelected = selectedTab == tab
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (isSelected) colors.primary else colors.card)
                        .border(
                            width = if (isSelected) 0.dp else 1.dp,
                            color = colors.border,
                            shape = RoundedCornerShape(20.dp)
                        )
                        .clickable { viewModel.setSelectedTab(tab) }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                        .testTag("filter_tab_${tab.name}")
                ) {
                    Text(
                        text = title,
                        color = if (isSelected) (if (colors.isDark) ObsidianBg else Color.White) else colors.textSecondary,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.sp
                    )
                }
            }
        }

        // Quick Import / Scan Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = {
                    filePicker.launch(arrayOf("audio/*", "application/octet-stream"))
                },
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .testTag("import_audio_btn"),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.card,
                    contentColor = colors.primary
                ),
                border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.FileUpload,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Impor File FLAC/WAV",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            OutlinedButton(
                onClick = { viewModel.scanDeviceAudio() },
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .testTag("scan_device_btn"),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = colors.card,
                    contentColor = colors.textSecondary
                ),
                border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
                contentPadding = PaddingValues(horizontal = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.FolderOpen,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Pindai Perangkat",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        // Add YouTube URL Action Button
        OutlinedButton(
            onClick = { viewModel.setShowAddYouTubeDialog(true) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .height(48.dp)
                .testTag("add_youtube_url_btn"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = Color(0x1AFF0033),
                contentColor = Color(0xFFFF0033)
            ),
            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0x66FF0033))
        ) {
            Icon(
                imageVector = Icons.Default.PlayCircle,
                contentDescription = null,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(id = R.string.yt_button_label),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Tracks List or Empty State
        if (filteredTracks.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = if (selectedTab == LibraryTab.YOUTUBE) Icons.Default.PlayCircle else Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = if (selectedTab == LibraryTab.YOUTUBE) Color(0xFFFF0033) else colors.textMuted,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = when {
                            searchQuery.isNotEmpty() -> "Lagu tidak ditemukan"
                            selectedTab == LibraryTab.YOUTUBE -> stringResource(id = R.string.yt_empty_title)
                            else -> "Belum ada lagu di tab ini"
                        },
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        fontSize = 16.sp
                    )
                    Text(
                        text = when {
                            searchQuery.isNotEmpty() ->
                                "Coba kata kunci lain atau pilih tab 'Semua Lagu'."
                            selectedTab == LibraryTab.YOUTUBE ->
                                stringResource(id = R.string.yt_empty_desc)
                            else ->
                                "Impor file audio resolusi tinggi Anda, pindai memori perangkat, atau tambahkan URL YouTube."
                        },
                        color = colors.textSecondary,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(top = 4.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 120.dp)
            ) {
                items(
                    items = filteredTracks,
                    key = { it.id }
                ) { track ->
                    val isCurrent = playerState.currentTrack?.id == track.id || activeYouTubeTrack?.id == track.id
                    TrackItem(
                        track = track,
                        isCurrentTrack = isCurrent,
                        isPlaying = isCurrent && (playerState.isPlaying || activeYouTubeTrack?.id == track.id),
                        isBuffering = isCurrent && !track.isYouTube && playerState.isBuffering,
                        onClick = {
                            viewModel.playTrack(track, filteredTracks)
                        },
                        onToggleFavorite = {
                            viewModel.toggleFavorite(track)
                        },
                        onAddToPlaylist = {
                            viewModel.openAddToPlaylist(track)
                        },
                        onShowDetails = {
                            viewModel.setShowTrackDetails(track)
                        },
                        onDeleteTrack = {
                            viewModel.deleteTrack(track)
                        }
                    )
                }
            }
        }
    }
}
