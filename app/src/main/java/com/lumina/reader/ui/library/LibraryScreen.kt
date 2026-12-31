package com.lumina.reader.ui.library

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.lumina.reader.data.local.entity.BookEntity
import com.lumina.reader.data.local.entity.ShelfEntity
import com.lumina.reader.data.preferences.AppLanguage
import com.lumina.reader.data.preferences.LibrarySortOrder
import com.lumina.reader.data.repository.EpubAutoScanner
import com.lumina.reader.ui.stats.ReadingStatsSheet
import com.lumina.reader.ui.theme.LiterataFontFamily
import com.lumina.reader.ui.i18n.LocalStrings
import com.lumina.reader.ui.theme.LocalReaderPalette
import java.io.File
import java.time.LocalDate
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun LibraryScreen(
    viewModel: LibraryViewModel,
    onOpenBook: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalReaderPalette.current
    val strings = LocalStrings.current
    val snackbarHostState = remember { SnackbarHostState() }
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var showStatsSheet by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var showCreateShelfDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var shelfPendingDelete by remember { mutableStateOf<ShelfEntity?>(null) }
    var bookForShelfDialog by remember { mutableStateOf<BookEntity?>(null) }
    var hasStoragePermission by remember {
        mutableStateOf(EpubAutoScanner.hasAllFilesPermission(context))
    }

    val legacyPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasStoragePermission = granted || EpubAutoScanner.hasAllFilesPermission(context)
        if (hasStoragePermission) {
            viewModel.scanDeviceEpubs()
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importEpub(uri)
        }
    }

    val backupExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackup(uri)
        }
    }

    val backupImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importBackup(uri)
        }
    }

    fun requestAutoDetectPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val intent = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
            runCatching { context.startActivity(intent) }.onFailure {
                context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        } else {
            legacyPermissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    // Otomatis cek izin & pindai EPUB setiap kali pengguna membuka / kembali ke aplikasi
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = EpubAutoScanner.hasAllFilesPermission(context)
                hasStoragePermission = granted
                if (granted) {
                    viewModel.scanDeviceEpubs()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let { message ->
            snackbarHostState.showSnackbar(message)
            viewModel.clearStatusMessage()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = palette.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = palette.background,
                    titleContentColor = palette.onBackground,
                    actionIconContentColor = palette.onBackground
                ),
                title = {
                    Text(
                        text = "Lumina",
                        fontFamily = LiterataFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        letterSpacing = (-0.4).sp
                    )
                },
                actions = {
                    if (state.books.isNotEmpty()) {
                        IconButton(onClick = {
                            if (showSearchBar && state.searchQuery.isNotEmpty()) {
                                viewModel.onSearchQueryChange("")
                            }
                            showSearchBar = !showSearchBar
                        }) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = strings.searchBooksCd
                            )
                        }
                    }
                    if (hasStoragePermission) {
                        IconButton(onClick = { viewModel.scanDeviceEpubs(showFeedbackIfNone = true) }) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = strings.rescanEpubsCd
                            )
                        }
                    }
                    IconButton(onClick = { showStatsSheet = true }) {
                        Icon(
                            imageVector = Icons.Outlined.BarChart,
                            contentDescription = strings.readingStatsCd
                        )
                    }
                    IconButton(onClick = viewModel::cycleThemeMode) {
                        Icon(
                            imageVector = if (palette.isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                            contentDescription = strings.switchThemeCd(strings.themeName(state.themeMode))
                        )
                    }
                    Box {
                        IconButton(onClick = { sortMenuExpanded = true }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Sort,
                                contentDescription = strings.sortAndMoreCd
                            )
                        }
                        DropdownMenu(
                            expanded = sortMenuExpanded,
                            onDismissRequest = { sortMenuExpanded = false },
                            containerColor = palette.surface
                        ) {
                            LibrarySortOrder.entries.forEach { order ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = strings.sortOrderName(order),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = palette.onBackground
                                        )
                                    },
                                    trailingIcon = {
                                        if (state.sortOrder == order) {
                                            Icon(
                                                imageVector = Icons.Outlined.Check,
                                                contentDescription = null,
                                                tint = palette.accent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    },
                                    onClick = {
                                        sortMenuExpanded = false
                                        viewModel.updateSortOrder(order)
                                    }
                                )
                            }
                            HorizontalDivider(
                                color = palette.divider,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = strings.backupDataMenu,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.onBackground
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.CloudUpload,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    sortMenuExpanded = false
                                    backupExportLauncher.launch("Lumina_Backup_${LocalDate.now()}.json")
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = strings.restoreBackupMenu,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.onBackground
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.CloudDownload,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    sortMenuExpanded = false
                                    backupImportLauncher.launch(arrayOf("application/json", "*/*"))
                                }
                            )
                            HorizontalDivider(
                                color = palette.divider,
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = "${strings.languageMenu} (${strings.languageOptionName(state.appLanguage)})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.onBackground
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Language,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                onClick = {
                                    sortMenuExpanded = false
                                    showLanguageDialog = true
                                }
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    openDocumentLauncher.launch(
                        arrayOf("application/epub+zip", "application/octet-stream")
                    )
                },
                containerColor = palette.accent,
                contentColor = palette.onAccent,
                shape = RoundedCornerShape(18.dp),
                icon = {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null
                    )
                },
                text = {
                    Text(
                        text = if (state.isImporting) strings.importingLabel else strings.importEpubLabel,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                AnimatedVisibility(
                    visible = state.isImporting || state.isScanning,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                        color = palette.accent,
                        trackColor = palette.surfaceVariant
                    )
                }

                // Pencarian judul, penulis, atau seri di Perpustakaan
                AnimatedVisibility(visible = showSearchBar && state.books.isNotEmpty()) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = viewModel::onSearchQueryChange,
                        placeholder = {
                            Text(
                                text = strings.searchLibraryPlaceholder,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onSurfaceSecondary
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                tint = palette.onSurfaceSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        trailingIcon = {
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = strings.clearCd,
                                        tint = palette.onSurfaceSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.accent,
                            unfocusedBorderColor = palette.divider,
                            cursorColor = palette.accent,
                            focusedTextColor = palette.onBackground,
                            unfocusedTextColor = palette.onBackground
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .padding(top = 4.dp, bottom = 6.dp)
                    )
                }

                // Chip Filter Status Baca + Rak Kustom
                if (state.books.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LibraryFilter.entries.forEach { filter ->
                            val selected = state.selectedFilter == filter && state.selectedShelfId == null
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) palette.accent else palette.surfaceVariant)
                                    .clickable {
                                        if (state.selectedShelfId != null) viewModel.onShelfSelect(null)
                                        viewModel.onFilterChange(filter)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = strings.libraryFilterName(filter),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) palette.onAccent else palette.onBackground
                                )
                            }
                        }

                        state.shelves.forEach { shelf ->
                            val selected = state.selectedShelfId == shelf.id
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) palette.accent else palette.surfaceVariant)
                                    .border(
                                        width = if (selected) 0.dp else 1.dp,
                                        color = if (selected) palette.accent else palette.divider,
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .combinedClickable(
                                        onClick = { viewModel.onShelfSelect(shelf.id) },
                                        onLongClick = { shelfPendingDelete = shelf }
                                    )
                                    .padding(horizontal = 13.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = shelf.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) palette.onAccent else palette.onBackground
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, palette.divider, RoundedCornerShape(12.dp))
                                .clickable { showCreateShelfDialog = true }
                                .padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = strings.createShelfCd,
                                tint = palette.accent,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = strings.shelfChipAddLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.accent
                            )
                        }
                    }
                }

                if (!hasStoragePermission) {
                    AutoScanPermissionBanner(
                        onEnableClick = ::requestAutoDetectPermission,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                    )
                }

                when {
                    state.books.isEmpty() && !state.isImporting && !state.isScanning -> {
                        EmptyLibraryState(
                            hasPermission = hasStoragePermission,
                            onEnableAutoScan = ::requestAutoDetectPermission,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    state.filteredBooks.isEmpty() && state.books.isNotEmpty() -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = strings.noMatchingBooksTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.onBackground
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = strings.noMatchingBooksSubtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onSurfaceSecondary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            TextButton(onClick = viewModel::resetFilters) {
                                Text(
                                    text = strings.showAllButton,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = palette.accent
                                )
                            }
                        }
                    }

                    else -> {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 152.dp),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 20.dp,
                                end = 20.dp,
                                top = 10.dp,
                                bottom = 96.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                            verticalArrangement = Arrangement.spacedBy(24.dp)
                        ) {
                            items(
                                items = state.filteredBooks,
                                key = { it.id }
                            ) { book ->
                                BookGridCard(
                                    book = book,
                                    onClick = { onOpenBook(book.id) },
                                    onManageShelvesClick = { bookForShelfDialog = book },
                                    onDeleteClick = { viewModel.requestDeleteBook(book) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showStatsSheet) {
        ReadingStatsSheet(
            stats = state.stats,
            books = state.books,
            onDismiss = { showStatsSheet = false }
        )
    }

    if (showCreateShelfDialog) {
        var shelfName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateShelfDialog = false },
            containerColor = palette.surface,
            titleContentColor = palette.onBackground,
            title = { Text(strings.createShelfTitle, style = MaterialTheme.typography.titleLarge) },
            text = {
                OutlinedTextField(
                    value = shelfName,
                    onValueChange = { shelfName = it },
                    placeholder = { Text(strings.createShelfPlaceholder, color = palette.onSurfaceSecondary) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.divider,
                        focusedTextColor = palette.onBackground,
                        unfocusedTextColor = palette.onBackground,
                        cursorColor = palette.accent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (shelfName.isNotBlank()) {
                            viewModel.createShelf(shelfName)
                            showCreateShelfDialog = false
                        }
                    }
                ) {
                    Text(strings.createButton, color = palette.accent)
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateShelfDialog = false }) {
                    Text(strings.cancelButton, color = palette.onSurfaceSecondary)
                }
            }
        )
    }

    shelfPendingDelete?.let { shelf ->
        AlertDialog(
            onDismissRequest = { shelfPendingDelete = null },
            containerColor = palette.surface,
            titleContentColor = palette.onBackground,
            textContentColor = palette.onSurfaceSecondary,
            title = { Text(strings.deleteShelfTitle(shelf.name), style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    text = strings.deleteShelfMessage,
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteShelf(shelf)
                    shelfPendingDelete = null
                }) {
                    Text(strings.deleteButton, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { shelfPendingDelete = null }) {
                    Text(strings.cancelButton, color = palette.onSurfaceSecondary)
                }
            }
        )
    }

    bookForShelfDialog?.let { book ->
        val assigned = state.bookShelfMap[book.id].orEmpty()
        var quickShelfName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { bookForShelfDialog = null },
            containerColor = palette.surface,
            titleContentColor = palette.onBackground,
            title = {
                Text(
                    text = strings.manageShelvesTitle,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = book.title,
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.onSurfaceSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (state.shelves.isEmpty()) {
                        Text(
                            text = strings.noShelvesYet,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.onSurfaceSecondary
                        )
                    } else {
                        state.shelves.forEach { shelf ->
                            val isChecked = shelf.id in assigned
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        viewModel.setBookInShelf(book.id, shelf.id, !isChecked)
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        viewModel.setBookInShelf(book.id, shelf.id, checked)
                                    },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = palette.accent,
                                        checkmarkColor = palette.onAccent
                                    )
                                )
                                Text(
                                    text = shelf.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = palette.onBackground
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = quickShelfName,
                            onValueChange = { quickShelfName = it },
                            placeholder = { Text(strings.newShelfPlaceholder, color = palette.onSurfaceSecondary) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.accent,
                                unfocusedBorderColor = palette.divider,
                                focusedTextColor = palette.onBackground,
                                unfocusedTextColor = palette.onBackground,
                                cursorColor = palette.accent
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                if (quickShelfName.isNotBlank()) {
                                    viewModel.createShelf(quickShelfName, assignBookId = book.id)
                                    quickShelfName = ""
                                }
                            }
                        ) {
                            Text(strings.addButton, color = palette.accent)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { bookForShelfDialog = null }) {
                    Text(strings.doneButton, color = palette.accent)
                }
            }
        )
    }

    state.bookPendingDelete?.let { book ->
        AlertDialog(
            onDismissRequest = viewModel::dismissDeleteDialog,
            containerColor = palette.surface,
            titleContentColor = palette.onBackground,
            textContentColor = palette.onSurfaceSecondary,
            title = {
                Text(
                    text = strings.deleteBookTitle,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = strings.deleteBookMessage(book.title),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirmDeleteBook) {
                    Text(
                        text = strings.deleteButton,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissDeleteDialog) {
                    Text(
                        text = strings.cancelButton,
                        color = palette.onSurfaceSecondary
                    )
                }
            }
        )
    }

    if (showLanguageDialog) {
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            containerColor = palette.surface,
            titleContentColor = palette.onBackground,
            title = {
                Text(
                    text = strings.chooseLanguageTitle,
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    AppLanguage.entries.forEach { lang ->
                        val selected = state.appLanguage == lang
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    viewModel.updateAppLanguage(lang)
                                    showLanguageDialog = false
                                }
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = {
                                    viewModel.updateAppLanguage(lang)
                                    showLanguageDialog = false
                                },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = palette.accent,
                                    unselectedColor = palette.onSurfaceSecondary
                                )
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.languageOptionName(lang),
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.onBackground
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) {
                    Text(strings.closeButton, color = palette.accent)
                }
            }
        )
    }
}

@Composable
private fun AutoScanPermissionBanner(
    onEnableClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalReaderPalette.current
    val strings = LocalStrings.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = palette.surfaceVariant,
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.FolderOpen,
                contentDescription = null,
                tint = palette.accent,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.autoDetectTitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.onBackground
                )
                Text(
                    text = strings.autoDetectSubtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.onSurfaceSecondary
                )
            }
            TextButton(onClick = onEnableClick) {
                Text(
                    text = strings.enableButton,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.accent
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BookGridCard(
    book: BookEntity,
    onClick: () -> Unit,
    onManageShelvesClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val palette = LocalReaderPalette.current
    val strings = LocalStrings.current
    var menuExpanded by remember { mutableStateOf(false) }
    val progressFraction = (book.progressPercent / 100f).coerceIn(0f, 1f)
    val percentLabel = "${book.progressPercent.roundToInt()}%"
    val seriesLabel = remember(book.seriesName, book.seriesIndex) {
        val name = book.seriesName?.takeIf { it.isNotBlank() } ?: return@remember null
        val idx = book.seriesIndex?.let {
            if (it % 1f == 0f) " #${it.toInt()}" else " #$it"
        }.orEmpty()
        "$name$idx"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onManageShelvesClick
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .shadow(
                    elevation = if (palette.isDark) 2.dp else 6.dp,
                    shape = RoundedCornerShape(12.dp),
                    ambientColor = palette.pageCurlShadow,
                    spotColor = palette.pageCurlShadow
                )
                .clip(RoundedCornerShape(12.dp))
                .background(palette.surfaceVariant)
                .border(
                    width = 0.5.dp,
                    color = palette.divider,
                    shape = RoundedCornerShape(12.dp)
                )
        ) {
            val coverFile = remember(book.coverPath) {
                book.coverPath?.let { File(it) }?.takeIf { it.exists() }
            }
            if (coverFile != null) {
                AsyncImage(
                    model = coverFile,
                    contentDescription = book.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                FallbackBookCover(
                    title = book.title,
                    author = book.author
                )
            }

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = palette.surface.copy(alpha = 0.82f),
                    modifier = Modifier.size(28.dp)
                ) {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = strings.bookOptionsCd,
                            tint = palette.onBackground,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = palette.surface
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = strings.manageShelvesMenu,
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.onBackground
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.BookmarkAdd,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onManageShelvesClick()
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = strings.removeFromLibraryMenu,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDeleteClick()
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (seriesLabel != null) {
            Text(
                text = seriesLabel,
                style = MaterialTheme.typography.labelSmall,
                color = palette.accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }

        Text(
            text = book.title,
            style = MaterialTheme.typography.titleMedium,
            color = palette.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(2.dp))

        Text(
            text = book.author,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
            color = palette.onSurfaceSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            LinearProgressIndicator(
                progress = { progressFraction },
                modifier = Modifier
                    .weight(1f)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = palette.accent,
                trackColor = palette.surfaceVariant,
                strokeCap = StrokeCap.Round
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = percentLabel,
                style = MaterialTheme.typography.labelSmall,
                color = palette.onSurfaceSecondary
            )
        }
    }
}

@Composable
private fun FallbackBookCover(
    title: String,
    author: String
) {
    val palette = LocalReaderPalette.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.surfaceVariant)
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .width(24.dp)
                .height(2.dp)
                .background(palette.accent.copy(alpha = 0.6f))
        )
        Text(
            text = title,
            fontFamily = LiterataFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            color = palette.onBackground,
            maxLines = 5,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = author,
            style = MaterialTheme.typography.labelSmall,
            color = palette.onSurfaceSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EmptyLibraryState(
    hasPermission: Boolean,
    onEnableAutoScan: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalReaderPalette.current
    val strings = LocalStrings.current
    Column(
        modifier = modifier.padding(horizontal = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = CircleShape,
            color = palette.surfaceVariant,
            modifier = Modifier.size(72.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.AutoStories,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = strings.emptyLibraryTitle,
            style = MaterialTheme.typography.titleLarge,
            color = palette.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (hasPermission) {
                strings.emptyLibraryWithPerm
            } else {
                strings.emptyLibraryNoPerm
            },
            style = MaterialTheme.typography.bodyMedium,
            color = palette.onSurfaceSecondary,
            textAlign = TextAlign.Center
        )
        if (!hasPermission) {
            Spacer(modifier = Modifier.height(14.dp))
            TextButton(onClick = onEnableAutoScan) {
                Text(
                    text = strings.enableAutoDetectButton,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.accent
                )
            }
        }
    }
}
