package com.jusdots.jusnotes.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jusdots.jusnotes.data.Note
import com.jusdots.jusnotes.data.VaultFolder

@Composable
fun VaultScreen(
    viewModel: NoteViewModel,
    onBack: () -> Unit,
    onOpenNote: (Int) -> Unit,
    onCreateNote: (Int?, String) -> Unit,
    onOpenGraph: () -> Unit
) {
    LaunchedEffect(Unit) { viewModel.refreshMarkdownVault() }
    val notes by viewModel.allNonDeletedNotes.collectAsState()
    val folders by viewModel.vaultFolders.collectAsState()
    var selectedFolderId by remember { mutableStateOf<Int?>(null) }
    var expandedFolders by remember { mutableStateOf(setOf<Int>()) }
    var showNewFolder by remember { mutableStateOf(false) }
    var showTemplates by remember { mutableStateOf(false) }
    var showQuickSwitcher by remember { mutableStateOf(false) }
    var folderParent by remember { mutableStateOf<Int?>(null) }
    var folderName by remember { mutableStateOf("") }
    var noteToMove by remember { mutableStateOf<Note?>(null) }
    var menuNoteId by remember { mutableStateOf<Int?>(null) }
    var exportNote by remember { mutableStateOf<Note?>(null) }
    var folderToEdit by remember { mutableStateOf<VaultFolder?>(null) }
    var editedFolderName by remember { mutableStateOf("") }
    var editedFolderIcon by remember { mutableStateOf("folder") }
    val folderBounds = remember { androidx.compose.runtime.mutableStateMapOf<Int, Rect>() }
    var draggingFolderId by remember { mutableStateOf<Int?>(null) }
    var dragTargetId by remember { mutableStateOf<Int?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { uri ->
        val note = exportNote
        if (uri != null && note != null) viewModel.exportNoteAsMarkdown(note, uri)
        exportNote = null
    }

    val selectedFolder = folders.firstOrNull { it.id == selectedFolderId }
    val visibleNotes = notes.filter { it.folderId == selectedFolderId && !it.isMap && !it.isSecret }
        .sortedWith(compareByDescending<Note> { it.isPinned }.thenByDescending { it.lastModified })

    Scaffold(containerColor = MaterialTheme.colorScheme.background) { insets ->
        Column(Modifier.fillMaxSize().padding(insets).padding(horizontal = 16.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") }
                Column(Modifier.weight(1f)) {
                    Text("Vault", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
                    Text("LOCAL KNOWLEDGE BASE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { showQuickSwitcher = true }) { Icon(Icons.Default.Search, "Quick switcher") }
                IconButton(onClick = onOpenGraph) { Icon(Icons.Default.Hub, "Knowledge graph") }
                IconButton(onClick = { folderParent = selectedFolderId; folderName = ""; showNewFolder = true }) {
                    Icon(Icons.Default.FolderOpen, "Create subfolder")
                }
                IconButton(onClick = { showTemplates = true }) { Icon(Icons.Default.Add, "New note") }
            }
            Spacer(Modifier.height(10.dp))

            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth().weight(0.42f)
            ) {
                Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("FILE EXPLORER", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp), modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton(onClick = { folderParent = null; folderName = ""; showNewFolder = true }) { Text("+ Folder") }
                    }
                    Text("Hold and drag folders to nest or reorganize", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f), modifier = Modifier.padding(start = 8.dp, bottom = 5.dp))
                    LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                        item(key = "root") {
                            FolderRow(
                                "JusNotes", null, selectedFolderId == null, 0, true,
                                notes.count { it.folderId == null && !it.isDeleted },
                                onClick = { selectedFolderId = null },
                                dragTarget = dragTargetId == -1,
                                onPosition = { id, rect -> folderBounds[id] = rect },
                                onDragStart = { draggingFolderId = it },
                                onDragMove = { sourceId, point ->
                                    dragTargetId = folderBounds.entries.firstOrNull { (targetId, rect) -> targetId != sourceId && rect.contains(point) }?.key
                                },
                                onDragEnd = {
                                    val source = draggingFolderId
                                    val target = dragTargetId
                                    if (source != null && target != null) viewModel.moveFolder(source, target.takeIf { it != -1 })
                                    draggingFolderId = null
                                    dragTargetId = null
                                }
                            )
                        }
                        items(folders.filter { it.parentId == null }, key = { it.id }) { folder ->
                            FolderTreeNode(
                                folder = folder,
                                folders = folders,
                                notes = notes,
                                depth = 1,
                                selectedFolderId = selectedFolderId,
                                expandedFolders = expandedFolders,
                                onSelect = { selectedFolderId = it },
                                onToggle = { id -> expandedFolders = if (id in expandedFolders) expandedFolders - id else expandedFolders + id },
                                onManage = { folder -> folderToEdit = folder; editedFolderName = folder.name; editedFolderIcon = folder.iconKey },
                                dragTargetId = dragTargetId,
                                onFolderPosition = { id, rect -> folderBounds[id] = rect },
                                onFolderDragStart = { draggingFolderId = it },
                                onFolderDragMove = { sourceId, point ->
                                    dragTargetId = folderBounds.entries.firstOrNull { (targetId, rect) -> targetId != sourceId && rect.contains(point) }?.key
                                },
                                onFolderDragEnd = {
                                    val source = draggingFolderId
                                    val target = dragTargetId
                                    if (source != null && target != null) viewModel.moveFolder(source, target.takeIf { it != -1 })
                                    draggingFolderId = null
                                    dragTargetId = null
                                }
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                Text("JusNotes", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                folders.ancestorsOf(selectedFolderId).forEach { folder ->
                    Icon(Icons.Default.ChevronRight, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(folder.name, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 7.dp)) {
                Text(selectedFolder?.name ?: "Vault root", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                Text("${visibleNotes.size} files", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.weight(0.58f).fillMaxWidth()) {
                if (visibleNotes.isEmpty()) {
                    item {
                        Text("This folder is empty. Add a note or create a subfolder.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(18.dp))
                    }
                }
                items(visibleNotes, key = { it.id }) { note ->
                    VaultNoteRow(
                        note = note,
                        menuExpanded = menuNoteId == note.id,
                        onOpen = { onOpenNote(note.id) },
                        onMenu = { menuNoteId = if (menuNoteId == note.id) null else note.id },
                        onMove = { noteToMove = note; menuNoteId = null },
                        onDuplicate = { viewModel.duplicateNote(note); menuNoteId = null },
                        onExport = { exportNote = note; exportLauncher.launch("${note.title.ifBlank { "Untitled" }}.md"); menuNoteId = null }
                    )
                }
            }
        }
    }

    if (showNewFolder) {
        AlertDialog(
            onDismissRequest = { showNewFolder = false },
            title = { Text(if (folderParent == null) "New folder" else "New subfolder") },
            text = { OutlinedTextField(value = folderName, onValueChange = { folderName = it }, label = { Text("Folder name") }, singleLine = true) },
            confirmButton = { TextButton(onClick = { viewModel.createVaultFolder(folderName, folderParent); showNewFolder = false }) { Text("Create") } },
            dismissButton = { TextButton(onClick = { showNewFolder = false }) { Text("Cancel") } }
        )
    }
    if (showTemplates) {
        AlertDialog(
            onDismissRequest = { showTemplates = false },
            title = { Text("Create from template") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    noteTemplates.forEach { template ->
                        TextButton(
                            onClick = { onCreateNote(selectedFolderId, template.key); showTemplates = false },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.fillMaxWidth()) {
                                Text(template.label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                                if (template.title.isNotBlank()) Text(template.title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showTemplates = false }) { Text("Cancel") } }
        )
    }
    if (showQuickSwitcher) {
        com.jusdots.jusnotes.ui.components.QuickSwitcherDialog(
            notes = notes,
            onOpen = onOpenNote,
            onDismiss = { showQuickSwitcher = false }
        )
    }
    noteToMove?.let { note ->
        AlertDialog(
            onDismissRequest = { noteToMove = null },
            title = { Text("Move note") },
            text = {
                LazyColumn {
                    item { TextButton(onClick = { viewModel.moveNoteToFolder(note.id, null); noteToMove = null }) { Text("JusNotes / Vault root") } }
                    items(folders, key = { it.id }) { folder ->
                        TextButton(onClick = { viewModel.moveNoteToFolder(note.id, folder.id); noteToMove = null }) {
                            Text("JusNotes / ${folders.ancestorsOf(folder.id).joinToString(" / ") { it.name }}")
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { noteToMove = null }) { Text("Done") } }
        )
    }
    folderToEdit?.let { folder ->
        AlertDialog(
            onDismissRequest = { folderToEdit = null },
            title = { Text("Folder settings") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = editedFolderName, onValueChange = { editedFolderName = it }, label = { Text("Name") }, singleLine = true)
                    Text("Folder icon", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("folder", "book", "code", "star").forEach { key ->
                            IconButton(onClick = { editedFolderIcon = key }) {
                                Icon(folderIcon(key), key, tint = if (editedFolderIcon == key) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updateVaultFolder(folder.copy(name = editedFolderName, iconKey = editedFolderIcon))
                    folderToEdit = null
                }) { Text("Save") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        viewModel.deleteVaultFolder(folder)
                        if (selectedFolderId == folder.id) selectedFolderId = null
                        folderToEdit = null
                    }) { Text("Delete") }
                    TextButton(onClick = { folderToEdit = null }) { Text("Cancel") }
                }
            }
        )
    }
}

@Composable
private fun FolderTreeNode(
    folder: VaultFolder,
    folders: List<VaultFolder>,
    notes: List<Note>,
    depth: Int,
    selectedFolderId: Int?,
    expandedFolders: Set<Int>,
    onSelect: (Int?) -> Unit,
    onToggle: (Int) -> Unit,
    onManage: (VaultFolder) -> Unit,
    dragTargetId: Int?,
    onFolderPosition: (Int, Rect) -> Unit,
    onFolderDragStart: (Int) -> Unit,
    onFolderDragMove: (Int, Offset) -> Unit,
    onFolderDragEnd: () -> Unit
) {
    val children = folders.filter { it.parentId == folder.id }
    val expanded = folder.id in expandedFolders
    FolderRow(
        folder.name, folder.id, selectedFolderId == folder.id, depth, expanded,
        notes.count { it.folderId == folder.id && !it.isDeleted },
        { onSelect(folder.id) }, { onToggle(folder.id) }, folder.iconKey, { onManage(folder) },
        dragTarget = dragTargetId == folder.id,
        onPosition = onFolderPosition,
        onDragStart = onFolderDragStart,
        onDragMove = onFolderDragMove,
        onDragEnd = onFolderDragEnd
    )
    if (expanded) children.forEach { child ->
        FolderTreeNode(child, folders, notes, depth + 1, selectedFolderId, expandedFolders, onSelect, onToggle, onManage, dragTargetId, onFolderPosition, onFolderDragStart, onFolderDragMove, onFolderDragEnd)
    }
}

@Composable
private fun FolderRow(
    name: String,
    id: Int?,
    selected: Boolean,
    depth: Int,
    expanded: Boolean,
    count: Int,
    onClick: () -> Unit,
    onExpand: () -> Unit = {},
    iconKey: String = "folder",
    onManage: () -> Unit = {},
    dragTarget: Boolean = false,
    onPosition: (Int, Rect) -> Unit = { _, _ -> },
    onDragStart: (Int) -> Unit = {},
    onDragMove: (Int, Offset) -> Unit = { _, _ -> },
    onDragEnd: () -> Unit = {}
) {
    var rowBounds by remember(id) { mutableStateOf<Rect?>(null) }
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(if (dragTarget) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f) else if (selected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f) else Color.Transparent)
            .onGloballyPositioned { coordinates ->
                rowBounds = coordinates.boundsInWindow()
                onPosition(id ?: -1, coordinates.boundsInWindow())
            }
            .then(if (id != null) Modifier.pointerInput(id) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { onDragStart(id) },
                    onDrag = { change, _ ->
                        change.consume()
                        val sourcePoint = rowBounds?.topLeft ?: Offset.Zero
                        onDragMove(id, sourcePoint + change.position)
                    },
                    onDragEnd = onDragEnd,
                    onDragCancel = onDragEnd
                )
            } else Modifier)
            .clickable(onClick = onClick).padding(start = (8 + depth * 16).dp, end = 9.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (id != null) {
            Icon(Icons.Default.ChevronRight, "Expand folder", modifier = Modifier.size(16.dp).clickable { onExpand() }, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (expanded) 0.95f else 0.45f))
            Spacer(Modifier.width(2.dp))
        }
        Icon(if (expanded || selected) Icons.Default.FolderOpen else folderIcon(iconKey), null, modifier = Modifier.size(17.dp), tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(9.dp))
        Text(name, style = MaterialTheme.typography.bodySmall.copy(fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(count.toString(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (id != null) Icon(Icons.Default.MoreHoriz, "Folder settings", modifier = Modifier.size(18.dp).clickable(onClick = onManage).padding(start = 2.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun folderIcon(key: String): ImageVector = when (key) {
    "book" -> Icons.Default.Bookmarks
    "code" -> Icons.Default.Code
    "star" -> Icons.Default.Star
    else -> Icons.Default.Folder
}

@Composable
private fun VaultNoteRow(note: Note, menuExpanded: Boolean, onOpen: () -> Unit, onMenu: () -> Unit, onMove: () -> Unit, onDuplicate: () -> Unit, onExport: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(start = 13.dp, top = 11.dp, bottom = 11.dp)) {
            Icon(Icons.Default.Description, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(note.title.ifBlank { "Untitled" }, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (note.isPinned) Icon(Icons.Default.Star, "Favorite", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 4.dp).size(14.dp))
                }
                Text(note.content.lineSequence().firstOrNull().orEmpty().ifBlank { "No preview" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onMenu) { Icon(Icons.Default.MoreHoriz, "File actions") }
            if (menuExpanded) {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = onMove) { Icon(Icons.Default.DriveFileMove, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(5.dp)); Text("Move") }
                    TextButton(onClick = onDuplicate) { Icon(Icons.Default.Description, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(5.dp)); Text("Duplicate") }
                    TextButton(onClick = onExport) { Icon(Icons.Default.FileDownload, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(5.dp)); Text("Export .md") }
                }
            }
        }
    }
}

private fun List<VaultFolder>.ancestorsOf(folderId: Int?): List<VaultFolder> {
    if (folderId == null) return emptyList()
    val byId = associateBy { it.id }
    val result = mutableListOf<VaultFolder>()
    var current = byId[folderId]
    while (current != null) {
        result.add(current)
        current = current.parentId?.let(byId::get)
    }
    return result.asReversed()
}
