package com.example.ui.screens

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.NoteItem
import com.example.data.model.NotebookItem
import com.example.ui.UiState
import com.example.ui.components.NotebookEditorDialog
import com.example.ui.components.notebookIconForKey
import com.example.ui.theme.MidadTheme

@Composable
fun NotebooksScreen(
    notebooksState: UiState<List<NotebookItem>>,
    notesState: UiState<List<NoteItem>>,
    isWideScreen: Boolean,
    onOpenNotebook: (String) -> Unit,
    onCreateNotebook: (name: String, iconKey: String, colorKey: String) -> Unit,
    onUpdateNotebook: (id: String, name: String, iconKey: String, colorKey: String) -> Unit,
    onDeleteNotebook: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = MidadTheme.extendedColors
    val notes = (notesState as? UiState.Success)?.data.orEmpty().filter { !it.trashed }
    val countByNotebook = remember(notes) {
        notes.groupingBy { it.notebookId }.eachCount()
    }

    var dialogVisible by remember { mutableStateOf(false) }
    var editingNotebook by remember { mutableStateOf<NotebookItem?>(null) }
    var deletingNotebook by remember { mutableStateOf<NotebookItem?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = stringResource(R.string.notebooks_title),
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(R.string.notebooks_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            when (notebooksState) {
                is UiState.Loading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = notebooksState.message,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }
                is UiState.Success -> {
                    if (notebooksState.data.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Book,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = stringResource(R.string.notebook_empty_title),
                                style = MaterialTheme.typography.headlineSmall
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.notebook_empty_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(if (isWideScreen) 3 else 2),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 6.dp,
                                bottom = 96.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(notebooksState.data, key = { it.id }) { nb ->
                                val accent = ext.notebookAccentColor(nb.colorKey)
                                val count = countByNotebook[nb.id] ?: 0
                                var menuExpanded by remember { mutableStateOf(false) }

                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(148.dp)
                                        .testTag("notebook_card_${nb.id}")
                                        .clip(RoundedCornerShape(22.dp))
                                        .clickable { onOpenNotebook(nb.id) },
                                    shape = RoundedCornerShape(22.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                                    border = BorderStroke(1.dp, ext.cardBorder)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(start = 16.dp, end = 6.dp, top = 14.dp, bottom = 14.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(46.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(accent.copy(alpha = 0.14f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = notebookIconForKey(nb.iconKey),
                                                    contentDescription = null,
                                                    tint = accent,
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                            Box {
                                                IconButton(onClick = { menuExpanded = true }) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.MoreVert,
                                                        contentDescription = stringResource(R.string.cd_more_options)
                                                    )
                                                }
                                                DropdownMenu(
                                                    expanded = menuExpanded,
                                                    onDismissRequest = { menuExpanded = false }
                                                ) {
                                                    DropdownMenuItem(
                                                        text = { Text(stringResource(R.string.notebook_edit)) },
                                                        leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                                                        onClick = {
                                                            menuExpanded = false
                                                            editingNotebook = nb
                                                            dialogVisible = true
                                                        }
                                                    )
                                                    DropdownMenuItem(
                                                        text = { Text(stringResource(R.string.action_delete)) },
                                                        leadingIcon = {
                                                            Icon(
                                                                Icons.Outlined.DeleteOutline,
                                                                null,
                                                                tint = MaterialTheme.colorScheme.error
                                                            )
                                                        },
                                                        onClick = {
                                                            menuExpanded = false
                                                            deletingNotebook = nb
                                                        }
                                                    )
                                                }
                                            }
                                        }

                                        Column(
                                            modifier = Modifier.padding(end = 10.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = nb.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = stringResource(R.string.notebook_notes_count, count),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = {
                editingNotebook = null
                dialogVisible = true
            },
            icon = { Icon(Icons.Rounded.Add, null) },
            text = { Text(stringResource(R.string.notebook_new)) },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("fab_new_notebook")
        )
    }

    if (dialogVisible) {
        NotebookEditorDialog(
            existingNotebook = editingNotebook,
            onDismiss = { dialogVisible = false },
            onSave = { name, iconKey, colorKey ->
                val target = editingNotebook
                if (target == null) {
                    onCreateNotebook(name, iconKey, colorKey)
                } else {
                    onUpdateNotebook(target.id, name, iconKey, colorKey)
                }
                dialogVisible = false
            }
        )
    }

    val toDelete = deletingNotebook
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { deletingNotebook = null },
            title = { Text(toDelete.name) },
            text = { Text(stringResource(R.string.notebook_delete_confirm)) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteNotebook(toDelete.id)
                        deletingNotebook = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingNotebook = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
