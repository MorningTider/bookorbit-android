package com.bookorbit.feature.bookdetail

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Headset
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.bookorbit.R
import com.bookorbit.core.model.BookAnnotation
import com.bookorbit.core.model.BookDetail
import com.bookorbit.core.model.BookFiles
import com.bookorbit.core.model.followVisible
import com.bookorbit.feature.reader.highlightColor
import com.bookorbit.ui.LocalImageUrls
import com.bookorbit.ui.components.RecommendationScroller
import com.bookorbit.ui.components.StarRating
import com.bookorbit.ui.components.htmlToAnnotatedString

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BookDetailScreen(
    onBack: () -> Unit,
    onRead: (Int) -> Unit,
    onReadPdf: (Int) -> Unit,
    onReadComic: (Int) -> Unit,
    onListen: (Int) -> Unit,
    onBookClick: (Int) -> Unit,
    onAuthorClick: (id: Int, name: String) -> Unit,
    onSeriesClick: (id: Int, name: String) -> Unit,
    vm: BookDetailViewModel = hiltViewModel(),
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val collections by vm.collections.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(ui.follow?.job?.status) {
        if (ui.follow?.job?.status in listOf("queued", "running")) {
            while (true) {
                kotlinx.coroutines.delay(2_000)
                vm.refreshFollow()
            }
        }
    }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        if (!ui.loading) vm.refreshReadingState()
    }
    var deletingBook by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(ui.deleted) { if (ui.deleted) onBack() }
    var emailingBook by remember { mutableStateOf(false) }
    var editingMetadata by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(ui.metadataSaved) {
        if (ui.metadataSaved) editingMetadata = false
    }
    var refreshConfirmation by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var statusSheet by remember { mutableStateOf(false) }
    var collectionSheet by remember { mutableStateOf(false) }
    val context = LocalContext.current
    var downloadOptions by rememberSaveable { mutableStateOf(false) }
    var pendingDownloadFiles by rememberSaveable { mutableStateOf<List<Int>>(emptyList()) }
    val notificationPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            vm.startDownload(pendingDownloadFiles)
        }
    val startSelectedDownload: (List<Int>) -> Unit = { ids ->
        pendingDownloadFiles = ids
        downloadOptions = false
        if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS,
                ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            vm.startDownload(ids)
        }
    }
    val startDownload = { downloadOptions = true }
    if (downloadOptions)
        ui.book?.let { book ->
            com.bookorbit.feature.downloads.DownloadOptionsSheet(
                book,
                startSelectedDownload,
                { downloadOptions = false },
            )
        }

    if (deletingBook)
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { if (!ui.deleting) deletingBook = false },
            title = { Text(stringResource(R.string.detail_delete_book)) },
            text = {
                Column {
                    Text(
                        stringResource(
                            if (ui.book?.libraryReadOnly == true)
                                R.string.detail_delete_readonly_confirm
                            else R.string.detail_delete_book_confirm,
                            ui.book?.title.orEmpty(),
                        )
                    )
                    if (ui.deleting) androidx.compose.material3.LinearProgressIndicator()
                    if (ui.deleteError)
                        Text(
                            stringResource(R.string.detail_delete_book_failed),
                            color = MaterialTheme.colorScheme.error,
                        )
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = vm::deleteLibraryBook,
                    enabled = !ui.deleting,
                ) {
                    Text(
                        stringResource(R.string.detail_delete_book),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(
                    onClick = { deletingBook = false },
                    enabled = !ui.deleting,
                ) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )

    if (emailingBook) ui.book?.let { BookEmailSheet(it, { emailingBook = false }) }
    if (editingMetadata)
        ui.book?.let {
            BookMetadataEditor(
                it,
                ui.metadataRefreshing,
                ui.metadataError,
                { editingMetadata = false },
                vm::saveMetadata,
            )
        }
    if (refreshConfirmation)
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { refreshConfirmation = false },
            title = { Text(stringResource(R.string.detail_refresh_metadata)) },
            text = { Text(stringResource(R.string.detail_refresh_metadata_confirm)) },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        refreshConfirmation = false
                        vm.refreshMetadata()
                    },
                    enabled = !ui.metadataRefreshing && !ui.deleting,
                ) {
                    Text(stringResource(R.string.detail_refresh_metadata))
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { refreshConfirmation = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )

    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("", maxLines = 1) },
                colors =
                    androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                        containerColor = androidx.compose.ui.graphics.Color.Transparent
                    ),
                actions = {
                    ui.book?.let { book ->
                        val url = LocalImageUrls.current.bookWebUrl(book.id)
                        Box {
                            IconButton(onClick = { menu = true }) {
                                Icon(
                                    androidx.compose.material.icons.Icons.Default.MoreVert,
                                    contentDescription =
                                        stringResource(R.string.detail_more_actions),
                                )
                            }
                            androidx.compose.material3.DropdownMenu(
                                expanded = menu,
                                onDismissRequest = { menu = false },
                            ) {
                                androidx.compose.material3.DropdownMenuItem(
                                    text = { Text(stringResource(R.string.reading_status)) },
                                    onClick = {
                                        menu = false
                                        statusSheet = true
                                    },
                                )
                                androidx.compose.material3.DropdownMenuItem(
                                    text = { Text(stringResource(R.string.download)) },
                                    onClick = {
                                        menu = false
                                        downloadOptions = true
                                    },
                                )
                                androidx.compose.material3.DropdownMenuItem(
                                    text = { Text(stringResource(R.string.lib_chip_collections)) },
                                    onClick = {
                                        menu = false
                                        collectionSheet = true
                                    },
                                )
                                if (vm.canEditMetadata)
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = {
                                            Text(stringResource(R.string.detail_edit_metadata))
                                        },
                                        onClick = {
                                            menu = false
                                            vm.beginMetadataEdit()
                                            editingMetadata = true
                                        },
                                        enabled = !ui.metadataRefreshing && !ui.deleting,
                                    )
                                if (vm.canEditMetadata)
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = {
                                            Text(stringResource(R.string.detail_refresh_metadata))
                                        },
                                        onClick = {
                                            menu = false
                                            refreshConfirmation = true
                                        },
                                        enabled = !ui.metadataRefreshing && !ui.deleting,
                                    )
                                if (vm.canEmail && emailBookFiles(book).isNotEmpty())
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = { Text(stringResource(R.string.detail_email_book)) },
                                        onClick = {
                                            menu = false
                                            emailingBook = true
                                        },
                                    )
                                if (vm.canDelete)
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = {
                                            Text(
                                                stringResource(R.string.detail_delete_book),
                                                color = MaterialTheme.colorScheme.error,
                                            )
                                        },
                                        enabled = !ui.deleting && !ui.metadataRefreshing,
                                        onClick = {
                                            menu = false
                                            deletingBook = true
                                        },
                                    )
                                if (url != null) {
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = { Text(stringResource(R.string.detail_share_link)) },
                                        onClick = {
                                            menu = false
                                            context.startActivity(
                                                android.content.Intent.createChooser(
                                                    android.content
                                                        .Intent(android.content.Intent.ACTION_SEND)
                                                        .apply {
                                                            type = "text/plain"
                                                            putExtra(
                                                                android.content.Intent.EXTRA_TEXT,
                                                                url,
                                                            )
                                                            putExtra(
                                                                android.content.Intent
                                                                    .EXTRA_SUBJECT,
                                                                book.title,
                                                            )
                                                        },
                                                    null,
                                                )
                                            )
                                        },
                                    )
                                    androidx.compose.material3.DropdownMenuItem(
                                        text = { Text(stringResource(R.string.detail_open_web)) },
                                        onClick = {
                                            menu = false
                                            try {
                                                context.startActivity(
                                                    android.content.Intent(
                                                        android.content.Intent.ACTION_VIEW,
                                                        android.net.Uri.parse(url),
                                                    )
                                                )
                                            } catch (_: android.content.ActivityNotFoundException) {
                                                android.widget.Toast.makeText(
                                                        context,
                                                        context.getString(
                                                            R.string.detail_no_browser
                                                        ),
                                                        android.widget.Toast.LENGTH_LONG,
                                                    )
                                                    .show()
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                ui.loading ->
                    Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
                ui.error || ui.book == null ->
                    Box(Modifier.fillMaxSize(), Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                stringResource(R.string.failed_to_load_book_details),
                                color = MaterialTheme.colorScheme.error,
                            )
                            Button(onClick = vm::load, modifier = Modifier.padding(top = 12.dp)) {
                                Text(stringResource(R.string.retry))
                            }
                        }
                    }
                else ->
                    BookDetailContent(
                        book = ui.book!!,
                        vm = vm,
                        ui = ui,
                        onBookClick = onBookClick,
                        onAuthorClick = onAuthorClick,
                        onSeriesClick = onSeriesClick,
                        primaryAction = {
                            DetailReadingBar(
                                ui.book!!,
                                ui.fileProgress,
                                onRead,
                                onReadPdf,
                                onReadComic,
                                onListen,
                            )
                        },
                        onStartDownload = startDownload,
                        onOpenStatusSheet = { statusSheet = true },
                        onOpenCollectionSheet = { collectionSheet = true },
                    )
            }
        }
    }

    val book = ui.book
    if (book != null && statusSheet) {
        ReadStatusSheet(
            current = book.readStatus?.status,
            onSelect = {
                vm.setStatus(it)
                statusSheet = false
            },
            onDismiss = { statusSheet = false },
        )
    }
    if (book != null && collectionSheet) {
        CollectionPickerSheet(
            state = collections,
            onLoad = vm::loadCollections,
            onToggle = vm::toggleCollection,
            onDismiss = { collectionSheet = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BookDetailContent(
    book: BookDetail,
    vm: BookDetailViewModel,
    ui: BookDetailViewModel.UiState,
    onBookClick: (Int) -> Unit,
    onAuthorClick: (id: Int, name: String) -> Unit,
    onSeriesClick: (id: Int, name: String) -> Unit,
    primaryAction: @Composable () -> Unit,
    onStartDownload: () -> Unit,
    onOpenStatusSheet: () -> Unit,
    onOpenCollectionSheet: () -> Unit,
) {
    val uriHandler = LocalUriHandler.current
    var reviews by remember { mutableStateOf(false) }
    if (reviews)
        com.bookorbit.feature.comments.BookCommentsSheet(book.id, onDismiss = { reviews = false })
    val goodreadsId = book.providerIds["goodreads"]

    var tab by rememberSaveable { mutableIntStateOf(0) }
    val download by vm.downloadState.collectAsStateWithLifecycle()

    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
        if (ui.ratingError)
            Text(
                stringResource(R.string.personal_rating_failed),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(16.dp),
            )
        if (ui.metadataRefreshing) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (ui.metadataError)
            Text(
                stringResource(R.string.detail_metadata_failed),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(16.dp),
            )
        DetailHero(
            book,
            onAuthorClick = onAuthorClick,
            onSeriesClick = onSeriesClick,
            badge = ui.serializationBadge,
        )

        primaryAction()
        Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DetailActionTile(
                    Modifier.weight(1f),
                    Icons.Filled.Book,
                    stringResource(R.string.reading_status),
                    onOpenStatusSheet,
                )
                DetailActionTile(
                    Modifier.weight(1f),
                    Icons.Filled.Download,
                    stringResource(R.string.download),
                    onStartDownload,
                    download?.status != "DOWNLOADING",
                )
                DetailActionTile(
                    Modifier.weight(1f),
                    Icons.Filled.Folder,
                    stringResource(R.string.lib_chip_collections),
                    onOpenCollectionSheet,
                )
            }
            if (ui.downloadError)
                Text(
                    stringResource(R.string.download_start_failed),
                    color = MaterialTheme.colorScheme.error,
                )
            if (download != null) DownloadControl(download, onStartDownload, vm::removeDownload)
            if (BookFiles.comicFile(book) != null)
                Text(
                    stringResource(R.string.comic_offline_hint),
                    style = MaterialTheme.typography.bodySmall,
                )
            if (ui.queueError)
                Text(
                    stringResource(R.string.up_next_add_error),
                    color = MaterialTheme.colorScheme.error,
                )
            if (BookFiles.isAudiobook(book))
                androidx.compose.material3.OutlinedButton(
                    onClick = vm::addToUpNext,
                    enabled = !ui.queued,
                ) {
                    Text(
                        stringResource(
                            if (ui.queued) R.string.up_next_added else R.string.up_next_add
                        )
                    )
                }
        }

        DetailSummary(
            book,
            vm.canRate,
            ui.ratingUpdating,
            vm::setRating,
            ui.personalRatings,
            ui.halfStarRatings,
            vm::setPersonalRating,
        )

        if (book.linkedBooks.isNotEmpty()) {
            Column(
                Modifier.padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    stringResource(R.string.detail_other_editions),
                    style = MaterialTheme.typography.titleMedium,
                )
                book.linkedBooks.forEach { edition ->
                    androidx.compose.material3.TextButton(
                        onClick = { onBookClick(edition.bookId) }
                    ) {
                        Text(edition.label())
                    }
                }
            }
        }
        FormatChips(book, ui.fileProgress)
        com.bookorbit.feature.comments.CommentEntry(
            bookId = book.id,
            onClick = { reviews = true },
            modifier = Modifier.padding(horizontal = 12.dp),
        )

        val showFollow = ui.follow?.followVisible == true
        if (!showFollow && tab == 4) tab = 0
        val tabs =
            listOf(
                stringResource(R.string.detail_tab_details),
                stringResource(R.string.detail_tab_files),
                if (ui.highlights.isNotEmpty())
                    stringResource(R.string.detail_tab_highlights_n, ui.highlights.size)
                else stringResource(R.string.detail_tab_highlights),
                stringResource(R.string.detail_tab_reading_log),
            ) + if (showFollow) listOf(stringResource(R.string.follow_title)) else emptyList()
        androidx.compose.material3.ScrollableTabRow(
            selectedTabIndex = tab,
            edgePadding = 12.dp,
            modifier = Modifier.padding(top = 8.dp),
        ) {
            tabs.forEachIndexed { i, label ->
                Tab(
                    selected = tab == i,
                    onClick = { tab = i },
                    text = { Text(label, maxLines = 1) },
                )
            }
        }

        when (tab) {
            0 ->
                DetailsTab(
                    book = book,
                    vm = vm,
                    ui = ui,
                    goodreadsId = goodreadsId,
                    onBookClick = onBookClick,
                    onOpenStatusSheet = onOpenStatusSheet,
                    onOpenCollectionSheet = onOpenCollectionSheet,
                    onOpenUri = { uriHandler.openUri(it) },
                )
            1 -> FilesTab(book)
            2 -> HighlightsTab(ui.highlights)
            4 -> FollowPanel(ui, vm)
            else ->
                ReadingLogPanel(
                    ui.readingLog,
                    ui.logLoading,
                    ui.logError,
                    onLoadMore = { vm.loadReadingLog(append = true) },
                    onRetry = { vm.loadReadingLog(append = ui.readingLog != null) },
                )
        }

        Box(Modifier.height(24.dp))
    }
}

/** Compact cover-led overview keeps metadata and primary reading controls in view. */
@Composable
internal fun DetailHero(
    book: BookDetail,
    onAuthorClick: (Int, String) -> Unit,
    onSeriesClick: (Int, String) -> Unit,
    badge: com.bookorbit.core.model.SerializationBadge? = null,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val width = minOf(192.dp, maxWidth * .46f)
        var coverRatio by
            remember(book.id) { androidx.compose.runtime.mutableFloatStateOf(4f / 3f) }
        Column(
            Modifier.fillMaxWidth()
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = .1f),
                            androidx.compose.ui.graphics.Color.Transparent,
                        )
                    )
                )
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box {
                AsyncImage(
                    LocalImageUrls.current.cover(book.id),
                    contentDescription = book.title,
                    contentScale = ContentScale.Fit,
                    onSuccess = { result ->
                        val size = result.painter.intrinsicSize
                        if (size.width > 0 && size.height > 0)
                            coverRatio = (size.height / size.width).coerceIn(.66f, 2f)
                    },
                    modifier =
                        Modifier.width(width)
                            .height(
                                if (
                                    BookFiles.isAudiobook(book) &&
                                        BookFiles.readingTarget(book) ==
                                            BookFiles.ReadingTarget.None
                                )
                                    width
                                else width * coverRatio
                            )
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                )
                if (badge?.unreadUpdate == true || badge?.status == "ongoing") {
                    Surface(
                        Modifier.align(Alignment.TopStart).padding(8.dp),
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            stringResource(
                                if (badge.unreadUpdate) R.string.card_updated
                                else R.string.follow_ongoing
                            ),
                            Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
            Text(
                book.title ?: stringResource(R.string.card_unknown_title),
                style = MaterialTheme.typography.headlineLarge,
                fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                fontWeight = FontWeight.Normal,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 12.dp),
            )
            book.subtitle
                ?.takeIf { it.isNotBlank() }
                ?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            book.authors.forEach { author ->
                androidx.compose.material3.TextButton(
                    onClick = { onAuthorClick(author.id, author.name) }
                ) {
                    Text(author.name)
                    Text("›", Modifier.padding(start = 6.dp))
                }
            }
            book.seriesName?.let { name ->
                androidx.compose.material3.TextButton(
                    onClick = { book.seriesId?.let { onSeriesClick(it, name) } },
                    enabled = book.seriesId != null,
                ) {
                    Text(
                        name + (book.seriesIndex?.let { " · $it" } ?: "") + "  ›",
                        textAlign = TextAlign.Center,
                    )
                }
            }
            book.audioMetadata
                ?.narrators
                ?.takeIf { it.isNotEmpty() }
                ?.let { narrators ->
                    Text(
                        stringResource(
                            R.string.detail_narrated_by,
                            narrators.joinToString(", ") { it.name },
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center,
                    )
                }
        }
    }
}

private fun openPrimaryBook(
    book: BookDetail,
    onRead: (Int) -> Unit,
    onPdf: (Int) -> Unit,
    onComic: (Int) -> Unit,
    onListen: (Int) -> Unit,
) {
    when (BookFiles.readingTarget(book)) {
        is BookFiles.ReadingTarget.Foliate -> onRead(book.id)
        is BookFiles.ReadingTarget.Pdf -> onPdf(book.id)
        is BookFiles.ReadingTarget.Comic -> onComic(book.id)
        else -> if (BookFiles.isAudiobook(book)) onListen(book.id)
    }
}

@Composable
private fun DetailActionTile(
    modifier: Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    androidx.compose.material3.OutlinedCard(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = RoundedCornerShape(22.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, null, Modifier.size(24.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
        }
    }
}

@Composable
internal fun DetailReadingBar(
    book: BookDetail,
    progress: Map<Int, Double>,
    onRead: (Int) -> Unit,
    onReadPdf: (Int) -> Unit,
    onReadComic: (Int) -> Unit,
    onListen: (Int) -> Unit,
) {
    val target = BookFiles.readingTarget(book)
    val file =
        when (target) {
            is BookFiles.ReadingTarget.Foliate -> target.file
            is BookFiles.ReadingTarget.Pdf -> target.file
            is BookFiles.ReadingTarget.Comic -> target.file
            else -> null
        }
    val percentage = file?.let { progress[it.id] } ?: 0.0
    Surface(color = androidx.compose.ui.graphics.Color.Transparent) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (file != null)
                Button(
                    modifier = Modifier.weight(1f).height(56.dp),
                    onClick = {
                        when (target) {
                            is BookFiles.ReadingTarget.Pdf -> onReadPdf(book.id)
                            is BookFiles.ReadingTarget.Comic -> onReadComic(book.id)
                            else -> onRead(book.id)
                        }
                    },
                ) {
                    Icon(Icons.Filled.Book, null, Modifier.size(28.dp))
                    Column(Modifier.padding(start = 12.dp), horizontalAlignment = Alignment.Start) {
                        Text(
                            if (percentage > 0)
                                stringResource(
                                    R.string.detail_continue_progress,
                                    com.bookorbit.core.model.readingPercentage(percentage),
                                )
                            else stringResource(R.string.read),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            file.format.orEmpty().uppercase(java.util.Locale.ROOT),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            if (BookFiles.isAudiobook(book))
                androidx.compose.material3.OutlinedButton(
                    onClick = { onListen(book.id) },
                    modifier = Modifier.weight(1f).height(56.dp),
                ) {
                    Icon(Icons.Filled.Headset, null)
                    Text(stringResource(R.string.listen))
                }
        }
    }
}

@Composable
private fun DownloadControl(
    download: com.bookorbit.core.db.DownloadEntity?,
    onStartDownload: () -> Unit,
    onRemove: () -> Unit,
) {
    when (download?.status) {
        "COMPLETE" ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = com.bookorbit.ui.theme.SuccessGreen,
                )
                Text(
                    stringResource(R.string.downloaded),
                    color = com.bookorbit.ui.theme.SuccessGreen,
                    modifier = Modifier.weight(1f),
                )
                androidx.compose.material3.TextButton(onClick = onRemove) {
                    Text(stringResource(R.string.remove))
                }
            }
        "DOWNLOADING" ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(stringResource(R.string.downloading, ((download.progress) * 100).toInt()))
            }
        "FAILED" ->
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    download.lastError ?: stringResource(R.string.download_failed),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
                androidx.compose.material3.OutlinedButton(
                    onClick = onStartDownload,
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                ) {
                    Icon(Icons.Filled.Download, contentDescription = null)
                    Text(
                        stringResource(R.string.retry_download),
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        else ->
            androidx.compose.material3.OutlinedButton(
                onClick = onStartDownload,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.Download, contentDescription = null)
                Text(stringResource(R.string.download), modifier = Modifier.padding(start = 8.dp))
            }
    }
}

/** One chip per format the book comes in, with your reading position in it when there is one. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FormatChips(book: BookDetail, fileProgress: Map<Int, Double>) {
    val formats = book.files.filter { it.format != null }
    if (formats.isEmpty()) return
    FlowRow(
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        formats
            .distinctBy { it.format!!.lowercase() }
            .forEach { file ->
                val pct = fileProgress[file.id]
                Chip(
                    file.format!!.uppercase() +
                        (pct?.let { " ${com.bookorbit.core.model.readingPercentage(it)}%" } ?: ""),
                    emphasized = pct != null,
                )
            }
    }
}

@Composable
private fun DetailsTab(
    book: BookDetail,
    vm: BookDetailViewModel,
    ui: BookDetailViewModel.UiState,
    goodreadsId: String?,
    onBookClick: (Int) -> Unit,
    onOpenStatusSheet: () -> Unit,
    onOpenCollectionSheet: () -> Unit,
    onOpenUri: (String) -> Unit,
) {
    Column {
        ShelfCards(book, vm, ui, onOpenStatusSheet, onOpenCollectionSheet)

        book.description?.let { description ->
            Section(stringResource(R.string.synopsis)) {
                val annotated = remember(description) { htmlToAnnotatedString(description) }
                Text(annotated, style = MaterialTheme.typography.bodyMedium)
            }
        }

        DetailsSection(book)

        if (goodreadsId != null) {
            Section(stringResource(R.string.links)) {
                Row(
                    modifier =
                        Modifier.fillMaxWidth()
                            .clickable {
                                onOpenUri("https://www.goodreads.com/book/show/$goodreadsId")
                            }
                            .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.OpenInNew,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        stringResource(R.string.view_on_goodreads),
                        modifier = Modifier.padding(start = 10.dp),
                    )
                }
            }
        }

        if (book.genres.isNotEmpty()) {
            Section(stringResource(R.string.genres)) { FlowRowChips(book.genres) }
        }
        if (book.tags.isNotEmpty()) {
            Section(stringResource(R.string.tags)) { FlowRowChips(book.tags) }
        }

        if (ui.authorBooks.isNotEmpty()) {
            RecommendationScroller(
                stringResource(R.string.more_by_this_author),
                ui.authorBooks,
                onBookClick = onBookClick,
            )
        }
        if (ui.recommendations.isNotEmpty()) {
            RecommendationScroller(
                stringResource(R.string.similar_books),
                ui.recommendations,
                onBookClick = onBookClick,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRowChips(items: List<String>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.forEach { Chip(it) }
    }
}

/** Reading status, rating and collections. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShelfCards(
    book: BookDetail,
    vm: BookDetailViewModel,
    ui: BookDetailViewModel.UiState,
    onOpenStatusSheet: () -> Unit,
    onOpenCollectionSheet: () -> Unit,
) {
    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenStatusSheet),
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val meta = book.readStatus?.let { readStatusMeta(it.status) }
                Icon(
                    meta?.icon ?: Icons.Filled.Book,
                    contentDescription = null,
                    tint = meta?.color ?: MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(meta?.label ?: R.string.status_set),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f).padding(start = 10.dp),
                )
                if (ui.statusUpdating) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(
                        Icons.Filled.KeyboardArrowDown,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        if (vm.canRate || book.ratingExact != null || book.rating != null) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        stringResource(R.string.rating),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    StarRating(
                        value = book.ratingExact ?: book.rating,
                        onChange = if (vm.canRate) vm::setRating else null,
                        enabled = !ui.ratingUpdating,
                    )
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenCollectionSheet),
        ) {
            Text(
                if (book.collections.isNotEmpty()) {
                    pluralStringResource(
                        R.plurals.detail_in_collections,
                        book.collections.size,
                        book.collections.size,
                    )
                } else {
                    stringResource(R.string.detail_add_to_collection)
                },
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(14.dp),
            )
        }
        if (book.collections.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                book.collections.forEach { Chip(it.name) }
            }
        }
    }
}

@Composable
private fun FilesTab(book: BookDetail) {
    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
        if (book.files.isEmpty()) {
            Text(
                stringResource(R.string.no_files),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        book.files.forEach { f ->
            Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        (f.format ?: "file").uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (f.role == "primary") {
                        Text(
                            " · " + stringResource(R.string.primary),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Box(Modifier.weight(1f))
                    val detail =
                        listOfNotNull(
                                f.sizeBytes?.let { formatBytes(it) },
                                f.durationSeconds?.let { formatDuration(it) },
                            )
                            .joinToString(" · ")
                    if (detail.isNotEmpty()) {
                        Text(
                            detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                f.filename?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            HorizontalDivider()
        }
    }
}

@Composable
private fun HighlightsTab(highlights: List<BookAnnotation>) {
    Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
        if (highlights.isEmpty()) {
            Text(
                stringResource(R.string.no_highlights_yet_press_and),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        highlights.forEach { a ->
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                Box(
                    Modifier.padding(top = 2.dp)
                        .width(4.dp)
                        .height(44.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(highlightColor(a.color))
                )
                Column(Modifier.padding(start = 12.dp)) {
                    Text(
                        a.text,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                    a.note
                        ?.takeIf { it.isNotBlank() }
                        ?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.bodySmall,
                                fontStyle = FontStyle.Italic,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                    a.chapterTitle
                        ?.takeIf { it.isNotBlank() }
                        ?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        }
                }
            }
            HorizontalDivider()
        }
    }
}

private fun formatBytes(bytes: Long): String =
    when {
        bytes >= 1_000_000_000 -> "%.1f GB".format(bytes / 1_000_000_000.0)
        bytes >= 1_000_000 -> "%.1f MB".format(bytes / 1_000_000.0)
        else -> "%d KB".format(bytes / 1_000)
    }

private fun formatDuration(seconds: Double): String {
    val total = seconds.toLong()
    val h = total / 3600
    val m = (total % 3600) / 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}

@Composable
private fun DetailsSection(book: BookDetail) {
    val rows = buildList {
        book.pageCount?.let { add(stringResource(R.string.detail_row_pages) to it.toString()) }
        book.language?.let { add(stringResource(R.string.detail_row_language) to it.uppercase()) }
        book.publisher?.let { add(stringResource(R.string.detail_row_publisher) to it) }
        book.publishedYear?.let {
            add(stringResource(R.string.detail_row_published) to it.toString())
        }
        book.isbn13?.let { add(stringResource(R.string.detail_row_isbn13) to it) }
        book.isbn10?.let { add(stringResource(R.string.detail_row_isbn10) to it) }
        add(stringResource(R.string.detail_row_library) to book.libraryName)
    }
    if (rows.isEmpty()) return
    Section(stringResource(R.string.details)) {
        rows.forEach { (label, value) ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(value, style = MaterialTheme.typography.bodyMedium)
            }
            HorizontalDivider()
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 20.dp).padding(top = 24.dp)) {
        Text(
            title.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        content()
    }
}

@Composable
private fun Chip(text: String, modifier: Modifier = Modifier, emphasized: Boolean = false) {
    Surface(
        color =
            if (emphasized) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier,
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}
