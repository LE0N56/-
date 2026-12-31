package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.NoteFilter
import com.example.data.model.NoteItem
import com.example.data.model.NotebookItem
import com.example.data.model.NotesViewMode
import com.example.ui.UiState
import com.example.ui.components.MidadNoteCard
import com.example.ui.components.notebookIconForKey
import com.example.ui.theme.MidadTheme

@Composable
fun NotesScreen(
    notesState: UiState<List<NoteItem>>,
    notebooksState: UiState<List<NotebookItem>>,
    searchQuery: String,
    selectedFilter: NoteFilter,
    selectedNotebookId: String,
    viewMode: NotesViewMode,
    isWideScreen: Boolean,
    onSearchChange: (String) -> Unit,
    onSelectFilter: (NoteFilter) -> Unit,
    onClearNotebookFilter: () -> Unit,
    onClearAllFilters: () -> Unit,
    onToggleViewMode: () -> Unit,
    onOpenNote: (String) -> Unit,
    onTogglePin: (NoteItem) -> Unit,
    onCreateTextNote: () -> Unit,
    onCreateChecklistNote: () -> Unit,
    onCreateScanNote: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = MidadTheme.extendedColors
    val notebooks = (notebooksState as? UiState.Success)?.data.orEmpty()
    val notebookMap = remember(notebooks) { notebooks.associateBy { it.id } }
    val selectedNotebook = notebookMap[selectedNotebookId]
    var fabExpanded by remember { mutableStateOf(false) }

    val allNotes = (notesState as? UiState.Success)?.data.orEmpty()
    val filteredNotes = remember(allNotes, searchQuery, selectedFilter, selectedNotebookId) {
        val q = searchQuery.trim().lowercase()
        allNotes.filter { note ->
            val matchesFilter = when (selectedFilter) {
                NoteFilter.ALL -> !note.archived && !note.trashed
                NoteFilter.PINNED -> note.pinned && !note.archived && !note.trashed
                NoteFilter.CHECKLISTS -> (note.checklist.isNotEmpty() || note.noteType == "checklist") && !note.trashed
                NoteFilter.REMINDERS -> note.reminderAtMillis > 0L && !note.trashed
                NoteFilter.ARCHIVE -> note.archived && !note.trashed
                NoteFilter.TRASH -> note.trashed
            }
            val matchesNotebook = selectedNotebookId.isEmpty() || note.notebookId == selectedNotebookId
            val matchesQuery = q.isEmpty() ||
                note.title.lowercase().contains(q) ||
                note.content.lowercase().contains(q) ||
                note.tags.any { it.lowercase().contains(q) } ||
                note.checklist.any { it.text.lowercase().contains(q) }
            matchesFilter && matchesNotebook && matchesQuery
        }
    }

    val showPinnedSplit = selectedFilter == NoteFilter.ALL && searchQuery.isBlank()
    val pinnedNotes = remember(filteredNotes, showPinnedSplit) {
        if (showPinnedSplit) filteredNotes.filter { it.pinned } else emptyList()
    }
    val otherNotes = remember(filteredNotes, showPinnedSplit) {
        if (showPinnedSplit) filteredNotes.filter { !it.pinned } else filteredNotes
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Editorial Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(ext.aiAccent)
                        )
                    }
                    val activeCount = allNotes.count { !it.trashed && !it.archived }
                    Text(
                        text = "$activeCount ملاحظة نشطة",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = onToggleViewMode,
                    modifier = Modifier.testTag("toggle_view_mode_button")
                ) {
                    Icon(
                        imageVector = if (viewMode == NotesViewMode.GRID) Icons.Outlined.ViewAgenda
                        else Icons.Outlined.GridView,
                        contentDescription = stringResource(R.string.cd_toggle_view),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Sleek Search Bar
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, ext.cardBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = stringResource(R.string.cd_search),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = stringResource(R.string.search_notes_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                maxLines = 1
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = onSearchChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_notes_input")
                        )
                    }
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchChange("") },
                            modifier = Modifier.testTag("clear_search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.cd_clear),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // Filter Chips
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (selectedNotebook != null) {
                    item(key = "selected_nb") {
                        val accent = ext.notebookAccentColor(selectedNotebook.colorKey)
                        FilterChip(
                            selected = true,
                            onClick = onClearNotebookFilter,
                            label = { Text(selectedNotebook.name) },
                            leadingIcon = {
                                Icon(
                                    imageVector = notebookIconForKey(selectedNotebook.iconKey),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.cd_clear),
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accent.copy(alpha = 0.16f),
                                selectedLabelColor = accent,
                                selectedLeadingIconColor = accent,
                                selectedTrailingIconColor = accent
                            )
                        )
                    }
                }

                val filters = listOf(
                    Triple(NoteFilter.ALL, R.string.filter_all, null),
                    Triple(NoteFilter.PINNED, R.string.filter_pinned, Icons.Outlined.PushPin),
                    Triple(NoteFilter.CHECKLISTS, R.string.filter_checklists, Icons.Outlined.CheckBox),
                    Triple(NoteFilter.REMINDERS, R.string.filter_reminders, Icons.Outlined.NotificationsActive),
                    Triple(NoteFilter.ARCHIVE, R.string.filter_archive, Icons.Outlined.Archive),
                    Triple(NoteFilter.TRASH, R.string.filter_trash, Icons.Outlined.DeleteOutline),
                )
                items(filters, key = { it.first.name }) { (filter, labelRes, icon) ->
                    val isSelected = selectedFilter == filter
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectFilter(filter) },
                        label = {
                            Text(
                                text = stringResource(labelRes),
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        leadingIcon = if (icon != null) {
                            {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null,
                        modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
                    )
                }
            }

            // Main Content
            when (notesState) {
                is UiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
                is UiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ) {
                            Text(
                                text = notesState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(20.dp),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                is UiState.Success -> {
                    if (filteredNotes.isEmpty()) {
                        EmptyNotesState(
                            selectedFilter = selectedFilter,
                            hasActiveQuery = searchQuery.isNotBlank() || selectedNotebookId.isNotEmpty(),
                            onClearFilters = onClearAllFilters,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        val columns = when {
                            viewMode == NotesViewMode.LIST -> 1
                            isWideScreen -> 3
                            else -> 2
                        }
                        LazyVerticalStaggeredGrid(
                            columns = StaggeredGridCells.Fixed(columns),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 4.dp,
                                bottom = 104.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalItemSpacing = 10.dp
                        ) {
                            if (pinnedNotes.isNotEmpty()) {
                                item(
                                    key = "header_pinned",
                                    span = StaggeredGridItemSpan.FullLine
                                ) {
                                    Text(
                                        text = stringResource(R.string.section_pinned),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                                    )
                                }
                                items(pinnedNotes, key = { it.id }) { note ->
                                    MidadNoteCard(
                                        note = note,
                                        notebook = notebookMap[note.notebookId],
                                        compactGrid = columns > 1,
                                        onClick = { onOpenNote(note.id) },
                                        onTogglePin = { onTogglePin(note) }
                                    )
                                }
                                if (otherNotes.isNotEmpty()) {
                                    item(
                                        key = "header_others",
                                        span = StaggeredGridItemSpan.FullLine
                                    ) {
                                        Text(
                                            text = stringResource(R.string.section_others),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(
                                                start = 4.dp,
                                                end = 4.dp,
                                                top = 12.dp,
                                                bottom = 4.dp
                                            )
                                        )
                                    }
                                }
                            }

                            items(otherNotes, key = { it.id }) { note ->
                                MidadNoteCard(
                                    note = note,
                                    notebook = notebookMap[note.notebookId],
                                    compactGrid = columns > 1,
                                    onClick = { onOpenNote(note.id) },
                                    onTogglePin = { onTogglePin(note) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Scrim when speed-dial FAB is expanded
        AnimatedVisibility(
            visible = fabExpanded,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.28f))
                    .clickable { fabExpanded = false }
            )
        }

        // Speed-dial FAB menu
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AnimatedVisibility(
                visible = fabExpanded,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 }
            ) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SpeedDialAction(
                        label = stringResource(R.string.fab_scan_note),
                        icon = Icons.Outlined.DocumentScanner,
                        containerColor = ext.aiContainer,
                        contentColor = ext.onAiContainer,
                        tag = "fab_scan_note",
                        onClick = {
                            fabExpanded = false
                            onCreateScanNote()
                        }
                    )
                    SpeedDialAction(
                        label = stringResource(R.string.fab_checklist_note),
                        icon = Icons.Outlined.CheckBox,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        tag = "fab_checklist_note",
                        onClick = {
                            fabExpanded = false
                            onCreateChecklistNote()
                        }
                    )
                    SpeedDialAction(
                        label = stringResource(R.string.fab_text_note),
                        icon = Icons.Outlined.Description,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        tag = "fab_text_note",
                        onClick = {
                            fabExpanded = false
                            onCreateTextNote()
                        }
                    )
                }
            }

            ExtendedFloatingActionButton(
                onClick = { fabExpanded = !fabExpanded },
                icon = {
                    Icon(
                        imageVector = if (fabExpanded) Icons.Rounded.Close else Icons.Rounded.Add,
                        contentDescription = null
                    )
                },
                text = {
                    Text(
                        text = stringResource(
                            if (fabExpanded) R.string.action_close else R.string.fab_new_note
                        ),
                        style = MaterialTheme.typography.labelLarge
                    )
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("fab_new_note")
            )
        }
    }
}

@Composable
private fun SpeedDialAction(
    label: String,
    icon: ImageVector,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            shadowElevation = 2.dp
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
            )
        }
        SmallFloatingActionButton(
            onClick = onClick,
            containerColor = containerColor,
            contentColor = contentColor,
            shape = CircleShape,
            modifier = Modifier
                .size(48.dp)
                .testTag(tag)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun EmptyNotesState(
    selectedFilter: NoteFilter,
    hasActiveQuery: Boolean,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        val previewPainter = if (LocalInspectionMode.current) {
            painterResource(R.drawable.img_empty_notes_1798734266959)
        } else {
            null
        }
        AsyncImage(
            model = R.drawable.img_empty_notes_1798734266959,
            contentDescription = stringResource(R.string.cd_empty_notes),
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(180.dp)
                .clip(RoundedCornerShape(24.dp))
        )
        Spacer(Modifier.height(16.dp))
        val titleRes = when {
            hasActiveQuery -> R.string.empty_search_title
            selectedFilter == NoteFilter.ARCHIVE -> R.string.empty_archive_title
            selectedFilter == NoteFilter.TRASH -> R.string.empty_trash_title
            else -> R.string.empty_notes_title
        }
        Text(
            text = stringResource(titleRes),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(
                if (hasActiveQuery) R.string.empty_search_subtitle else R.string.empty_notes_subtitle
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (hasActiveQuery || selectedFilter != NoteFilter.ALL) {
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = onClearFilters) {
                Text(stringResource(R.string.clear_filters))
            }
        }
    }
}
