package io.github.yyagi.tinyplayer.ui.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import io.github.yyagi.tinyplayer.data.song.Song
import io.github.yyagi.tinyplayer.ui.components.SongListItem
import io.github.yyagi.tinyplayer.ui.permission.PermissionGate
import io.github.yyagi.tinyplayer.ui.util.rememberScrollClickGuard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onSongClick: (List<Song>, Int) -> Unit = { _, _ -> },
    currentSongId: Long? = null,
) {
    val songs by viewModel.songs.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val playlists by viewModel.playlists.collectAsState()
    val listState = rememberSaveable(saver = LazyListState.Saver) { LazyListState() }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    var showMenu by remember { mutableStateOf(false) }
    var pendingExportJson by remember { mutableStateOf<String?>(null) }
    var pendingExportCount by remember { mutableStateOf(0) }

    fun showMessage(message: String) {
        coroutineScope.launch { snackbarHostState.showSnackbar(message) }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val json = pendingExportJson
        if (uri != null && json != null) {
            context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
            showMessage("ブックマーク${pendingExportCount}件を書き出しました")
        }
        pendingExportJson = null
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
        if (content == null) {
            showMessage("ファイルを読み込めませんでした")
            return@rememberLauncherForActivityResult
        }
        viewModel.importBookmarks(content) { result ->
            if (result == null) {
                showMessage("ブックマークのファイルではありません")
            } else {
                showMessage(
                    buildString {
                        append("ブックマーク${result.addedCount}件を追加しました")
                        if (result.duplicateCount > 0) append("（登録済み${result.duplicateCount}件）")
                        if (result.unmatchedCount > 0) append("、曲が見つからない${result.unmatchedCount}件")
                    },
                )
            }
        }
    }

    PermissionGate(onGranted = { viewModel.refresh() }) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("ライブラリ") },
                    actions = {
                        Box {
                            IconButton(onClick = { showMenu = true }) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "その他")
                            }
                            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("ブックマークを書き出す") },
                                    onClick = {
                                        showMenu = false
                                        viewModel.exportBookmarks { json, count ->
                                            pendingExportJson = json
                                            pendingExportCount = count
                                            exportLauncher.launch("tinyplayer-bookmarks.json")
                                        }
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("ブックマークを読み込む") },
                                    onClick = {
                                        showMenu = false
                                        importLauncher.launch(arrayOf("application/json", "text/*", "*/*"))
                                    },
                                )
                            }
                        }
                    },
                )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { innerPadding ->
            if (isLoading) {
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
            } else if (songs.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            Icons.Filled.LibraryMusic,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp).padding(bottom = 12.dp),
                            tint = MaterialTheme.colorScheme.outline,
                        )
                        Text(
                            "曲が見つかりません",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                val allowClick = rememberScrollClickGuard(listState)
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().padding(innerPadding),
                    contentPadding = PaddingValues(vertical = 8.dp),
                ) {
                    itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
                        SongListItem(
                            song = song,
                            playlists = playlists,
                            onClick = { if (allowClick()) onSongClick(songs, index) },
                            onAddToPlaylist = { playlist ->
                                viewModel.addSongToPlaylist(song.id, playlist) { playlistName ->
                                    coroutineScope.launch { snackbarHostState.showSnackbar("「$playlistName」に追加しました") }
                                }
                            },
                            onCreatePlaylist = { name ->
                                viewModel.createPlaylistAndAddSong(name, song.id) { playlistName ->
                                    coroutineScope.launch { snackbarHostState.showSnackbar("「$playlistName」に追加しました") }
                                }
                            },
                            onDeleted = { viewModel.onSongDeleted(song.id) },
                            isCurrentlyPlaying = song.id == currentSongId,
                        )
                    }
                }
            }
        }
    }
}
