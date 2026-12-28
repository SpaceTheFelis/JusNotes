package com.jusdots.jusnotes.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.jusdots.jusnotes.data.AppDatabase
import com.jusdots.jusnotes.data.Note
import com.jusdots.jusnotes.data.NoteRepository
import com.jusdots.jusnotes.data.SettingsManager
import com.jusdots.jusnotes.data.VaultFolder
import com.jusdots.jusnotes.data.VaultRepository
import com.jusdots.jusnotes.network.ChatRequest
import com.jusdots.jusnotes.network.Message
import com.jusdots.jusnotes.network.NetworkModule
import com.jusdots.jusnotes.utils.BackupUtils
import com.jusdots.jusnotes.utils.MarkdownVaultStore
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class NoteTab {
    NOTES, CHECKLISTS, MAPS, SEARCH
}

enum class SortOrder(val label: String) {
    DATE_DESC("Newest First"),
    DATE_ASC("Oldest First"),
    TITLE_ASC("Title A→Z"),
    TITLE_DESC("Title Z→A"),
    MODIFIED("Last Modified")
}

class NoteViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getDatabase(application)
    private val repository = NoteRepository(db.noteDao())
    private val vaultRepository = VaultRepository(db.folderDao())
    private val settingsManager = SettingsManager(application)
    private val markdownVaultStore = MarkdownVaultStore(application)

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    // Debounced search query for performance
    private val debouncedSearchQuery = _searchQuery
        .debounce(300L)
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    private val _selectedMapId = MutableStateFlow<Int?>(null)
    val selectedMapId: StateFlow<Int?> = _selectedMapId

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _selectedTab = MutableStateFlow(NoteTab.NOTES)
    val selectedTab: StateFlow<NoteTab> = _selectedTab

    private val _sortOrder = MutableStateFlow(SortOrder.DATE_DESC)
    val sortOrder: StateFlow<SortOrder> = _sortOrder

    private val _selectedTag = MutableStateFlow<String?>(null)
    val selectedTag: StateFlow<String?> = _selectedTag

    private val _isSecretAuthenticated = MutableStateFlow(false)
    val isSecretAuthenticated: StateFlow<Boolean> = _isSecretAuthenticated

    val viewMode: StateFlow<String> = settingsManager.viewMode.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "list")

    val apiKey = settingsManager.apiKey.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val modelId = settingsManager.modelId.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "google/gemini-flash-1.5")
    val theme = settingsManager.themePref.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "Dark")
    val accentColor = settingsManager.accentColor.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0xFFD7FF3F.toInt())
    val isAnimationsEnabled = settingsManager.isAnimationsEnabled.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)
    val storageUri = settingsManager.storageUri.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val vaultUri = settingsManager.vaultUri.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val hasShownGestureHints = settingsManager.hasShownGestureHints.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
    val hasCompletedOnboarding = settingsManager.hasCompletedOnboarding
        .map { it as Boolean? }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    
    val allNonDeletedNotes: StateFlow<List<Note>> = repository.getAllNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vaultFolders: StateFlow<List<VaultFolder>> = vaultRepository.observeFolders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // ponytail: derive from single source — old code ran 3 identical SELECT * queries in parallel
    val mapNotes: StateFlow<List<Note>> = allNonDeletedNotes
        .map { notes -> notes.filter { it.isMap } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val filterCombiner = combine(
        debouncedSearchQuery,
        _selectedMapId,
        _selectedTab
    ) { query, mapId, tab ->
        Triple(query, mapId, tab)
    }

    private val sortCombiner = combine(
        _sortOrder,
        _selectedTag
    ) { sort, tag ->
        sort to tag
    }

    val notes: StateFlow<List<Note>> = combine(
        allNonDeletedNotes,
        filterCombiner,
        sortCombiner
    ) { notes, filters, sorting ->
        val (query, mapId, tab) = filters
        val (sort, tag) = sorting

        var filteredNotes = notes

        // Filter by Tab — homescreen (NOTES) shows all notes + checklists; MAPS separate
        filteredNotes = filteredNotes.filter { note ->
            when (tab) {
                NoteTab.NOTES -> !note.isMap
                NoteTab.CHECKLISTS -> note.isChecklist && !note.isMap
                NoteTab.MAPS -> note.isMap
                NoteTab.SEARCH -> true
            }
        }

        // Filter by search query
        if (query.isNotBlank()) {
            filteredNotes = filteredNotes.filter { note ->
                note.title.contains(query, ignoreCase = true) || 
                note.content.contains(query, ignoreCase = true) ||
                note.tags.any { t -> t.contains(query, ignoreCase = true) }
            }
        }

        // Filter by mapId (Replacement for Folders)
        if (mapId != null) {
            val selectedMapNote = notes.find { it.id == mapId }
            if (selectedMapNote != null) {
                filteredNotes = filteredNotes.filter { note -> 
                    note.id in selectedMapNote.linkedNoteIds || note.id == mapId
                }
            }
        }

        // Filter by tag
        if (tag != null) {
            filteredNotes = filteredNotes.filter { note -> tag in note.tags }
        }

        // Exclude secret notes
        filteredNotes = filteredNotes.filter { note -> !note.isSecret }

        // Apply sort — pinned always on top (ponytail: stable partition, no extra query)
        val baseSorted = when (sort) {
            SortOrder.DATE_DESC -> filteredNotes.sortedByDescending { it.timestamp }
            SortOrder.DATE_ASC -> filteredNotes.sortedBy { it.timestamp }
            SortOrder.TITLE_ASC -> filteredNotes.sortedBy { it.title.lowercase() }
            SortOrder.TITLE_DESC -> filteredNotes.sortedByDescending { it.title.lowercase() }
            SortOrder.MODIFIED -> filteredNotes.sortedByDescending { it.lastModified }
        }
        filteredNotes = baseSorted.sortedWith(compareByDescending<Note> { it.isPinned })

        filteredNotes
    }.flowOn(kotlinx.coroutines.Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val secretNotes: StateFlow<List<Note>> = combine(
        allNonDeletedNotes,
        debouncedSearchQuery
    ) { notes, query ->
        var filteredNotes = notes.filter { it.isSecret }
        if (query.isNotBlank()) {
            filteredNotes = filteredNotes.filter { 
                it.title.contains(query, ignoreCase = true) || 
                it.content.contains(query, ignoreCase = true) 
            }
        }
        filteredNotes
    }.flowOn(kotlinx.coroutines.Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pinnedNotes: StateFlow<List<Note>> = allNonDeletedNotes
        .map { notes -> notes.filter { it.isPinned } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val deletedNotes: StateFlow<List<Note>> = repository.getDeletedNotes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // All unique tags across all notes — derived from single source, flows on Default to avoid main thread work
    val allTags: StateFlow<List<String>> = allNonDeletedNotes
        .map { notes -> notes.flatMap { it.tags }.distinct().sorted() }
        .flowOn(kotlinx.coroutines.Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Lightweight preview list (Phase 3) — available for future list UI; keeps full Note path intact for now
    // Filtering still uses allNonDeletedNotes to preserve search correctness on full content.
    val noteListItems: StateFlow<List<com.jusdots.jusnotes.data.NoteListItem>> =
        repository.getNoteListItems().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Auto-cleanup policy: permanently delete trash typically older than 30 days
    init {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val thirtyDaysAgo = System.currentTimeMillis() - (30L * 24 * 60 * 60 * 1000)
            val markdownUri = settingsManager.vaultUri.first()
            if (markdownUri != null) {
                repository.getDeletedNotesSnapshot()
                    .filter { (it.deletedTimestamp ?: Long.MAX_VALUE) < thirtyDaysAgo }
                    .forEach { note -> note.vaultFilePath?.let { markdownVaultStore.delete(it, markdownUri) } }
            }
            repository.permanentlyDeleteOldTrash(thirtyDaysAgo)
            markdownUri?.let { syncAllMarkdown(it) }
        }
    }

    fun setLoaded() {
        _isLoading.value = false
    }

    fun setSelectedMap(id: Int?) {
        _selectedMapId.value = id
    }

    fun setSortOrder(order: SortOrder) {
        _sortOrder.value = order
    }

    fun setSelectedTag(tag: String?) {
        _selectedTag.value = tag
    }

    fun setSecretAuthenticated(authenticated: Boolean) {
        _isSecretAuthenticated.value = authenticated
    }

    // Folders removed, Map replacement logic in place.

    fun saveSettings(key: String, model: String, theme: String, animationsEnabled: Boolean) {
        viewModelScope.launch { settingsManager.saveSettings(key, model, theme, animationsEnabled) }
    }

    fun setStorageUri(uri: String?) {
        viewModelScope.launch { settingsManager.saveStorageUri(uri) }
    }

    fun setVaultUri(uri: String?) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            settingsManager.saveVaultUri(uri)
            if (uri != null) syncAllMarkdown(uri)
        }
    }

    fun refreshMarkdownVault() {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            settingsManager.vaultUri.first()?.let { syncAllMarkdown(it) }
        }
    }

    private suspend fun syncMarkdown(note: Note) {
        val uri = settingsManager.vaultUri.first() ?: return
        withContext(kotlinx.coroutines.Dispatchers.IO) {
            val path = markdownVaultStore.sync(note, uri, vaultRepository.getFoldersSnapshot())
            if (path != null && path != note.vaultFilePath) repository.updateVaultFilePath(note.id, path)
        }
    }

    private suspend fun removeMarkdown(note: Note) {
        val path = note.vaultFilePath ?: return
        settingsManager.vaultUri.first()?.let { markdownVaultStore.delete(path, it) }
        repository.updateVaultFilePath(note.id, null)
    }

    private suspend fun syncAllMarkdown(uri: String) {
        val folders = vaultRepository.getFoldersSnapshot()
        withContext(kotlinx.coroutines.Dispatchers.IO) {
            markdownVaultStore.ensureDirectories(uri, folders)
            repository.getAllNotesSnapshot().filterNot { it.isSecret || it.isMap }.forEach { note ->
                val external = markdownVaultStore.readExternalEdit(note, uri)
                val current = if (external?.isEdited == true) {
                    note.copy(content = external.content, lastModified = maxOf(System.currentTimeMillis(), external.modifiedAt)).also { repository.insertNote(it) }
                } else note
                val path = markdownVaultStore.sync(current, uri, folders)
                if (path != null && path != current.vaultFilePath) repository.updateVaultFilePath(current.id, path)
            }
        }
    }

    fun setHasShownGestureHints(shown: Boolean) {
        viewModelScope.launch { settingsManager.saveHasShownGestureHints(shown) }
    }

    fun completeOnboarding() {
        viewModelScope.launch { settingsManager.saveOnboardingCompleted(true) }
    }

    fun setViewMode(mode: String) {
        viewModelScope.launch { settingsManager.saveViewMode(mode) }
    }

    fun createVaultFolder(name: String, parentId: Int?) {
        if (name.isBlank()) return
        viewModelScope.launch {
            vaultRepository.createFolder(name, parentId)
            settingsManager.vaultUri.first()?.let { syncAllMarkdown(it) }
        }
    }

    fun moveNoteToFolder(noteId: Int, folderId: Int?) {
        viewModelScope.launch {
            vaultRepository.moveNote(noteId, folderId)
            repository.getNoteById(noteId)?.let { syncMarkdown(it) }
        }
    }

    fun moveFolder(folderId: Int, parentId: Int?) {
        if (folderId == parentId) return
        viewModelScope.launch {
            val folders = vaultRepository.getFoldersSnapshot().associateBy { it.id }
            var ancestor = parentId
            while (ancestor != null) {
                if (ancestor == folderId) return@launch
                ancestor = folders[ancestor]?.parentId
            }
            vaultRepository.moveFolder(folderId, parentId)
            settingsManager.vaultUri.first()?.let { syncAllMarkdown(it) }
        }
    }

    fun updateVaultFolder(folder: VaultFolder) {
        if (folder.name.isBlank()) return
        viewModelScope.launch { vaultRepository.updateFolder(folder); settingsManager.vaultUri.first()?.let { syncAllMarkdown(it) } }
    }

    fun deleteVaultFolder(folder: VaultFolder) {
        viewModelScope.launch { vaultRepository.deleteFolder(folder); settingsManager.vaultUri.first()?.let { syncAllMarkdown(it) } }
    }

    fun exportNoteAsMarkdown(note: Note, uri: Uri, onResult: (Boolean) -> Unit = {}) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val safeTitle = note.title.ifBlank { "Untitled" }
            val tagsBlock = if (note.tags.isEmpty()) "" else note.tags.joinToString(" ") { "#$it" } + "\n\n"
            val markdown = "# $safeTitle\n\n$tagsBlock${note.content}"
            val success = runCatching {
                getApplication<Application>().contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(markdown) }
                    ?: error("Could not open file")
            }.isSuccess
            withContext(kotlinx.coroutines.Dispatchers.Main) { onResult(success) }
        }
    }

    fun setAccentColor(color: Int) {
        viewModelScope.launch { settingsManager.saveAccentColor(color) }
    }

    fun backupNotes(onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            val uri = storageUri.value
            if (uri == null) {
                withContext(kotlinx.coroutines.Dispatchers.Main) {
                    onError("Please set a backup directory in settings first.")
                }
                return@launch
            }

            val allNotes = repository.getAllNotesSnapshot()
            val allFolders = vaultRepository.getFoldersSnapshot()

            val success = BackupUtils.exportNotesToDirectory(
                getApplication(), uri, allNotes, allFolders
            )

            withContext(kotlinx.coroutines.Dispatchers.Main) {
                if (success) onSuccess() else onError("Failed to create backup.")
            }
        }
    }

    fun processAiAction(action: String, content: String, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            val key = apiKey.value?.takeIf { it.isNotBlank() }
            if (key == null) {
                withContext(kotlinx.coroutines.Dispatchers.Main) {
                    onResult("Error: API Key not set in Settings → Intelligence")
                }
                return@launch
            }
            if (content.isBlank()) {
                withContext(kotlinx.coroutines.Dispatchers.Main) { onResult("Error: Note is empty") }
                return@launch
            }
            val model = modelId.value
            val systemPrompt = when (action) {
                "Grammar & Clarity" -> "You are a writing assistant. Fix grammar, punctuation and clarity. Keep meaning, return only the improved text."
                "Formal Tone" -> "Rewrite the following text in a formal, professional tone. Return only the rewritten text."
                "Casual Tone" -> "Rewrite the following text in a casual, friendly tone. Return only the rewritten text."
                "Bullets to Prose" -> "Convert the following bullet points into coherent prose paragraphs. Return only prose."
                "Prose to Bullets" -> "Convert the following prose into a concise bulleted list. Use • for bullets. Return only the list."
                "Q&A" -> "Answer strictly from the provided context. If the answer isn't in the context, say so. Be concise."
                else -> "Summarize the following note in 3-5 concise bullets. Return only the summary."
            }

            try {
                val response = NetworkModule.api.getCompletion(
                    apiKey = "Bearer $key",
                    request = ChatRequest(
                        model = model,
                        messages = listOf(
                            Message("system", systemPrompt),
                            Message("user", content)
                        )
                    )
                )
                val result = response.choices.firstOrNull()?.message?.content?.trim()?.takeIf { it.isNotBlank() }
                    ?: "Error: Empty response"
                withContext(kotlinx.coroutines.Dispatchers.Main) { onResult(result) }
            } catch (e: Exception) {
                val msg = when {
                    e is java.net.UnknownHostException -> "No internet"
                    e.message?.contains("401") == true -> "Invalid API key (401)"
                    e.message?.contains("429") == true -> "Rate limited (429) — try later"
                    else -> e.localizedMessage ?: "Unknown error"
                }
                withContext(kotlinx.coroutines.Dispatchers.Main) { onResult("Error: $msg") }
            }
        }
    }

    fun onSearchQueryChange(newQuery: String) {
        _searchQuery.value = newQuery
    }

    fun setSelectedTab(tab: NoteTab) {
        _selectedTab.value = tab
    }

    /**
     * Unified method for adding or updating a note.
     * 
     * @param id The ID of the note to update, or null for a new note.
     * @param color The new color to set. If null, the existing color is maintained for updates.
     *              For new notes, null results in no color.
     */
    suspend fun saveNote(
        id: Int?,
        title: String,
        content: String,
        images: List<String> = emptyList(),
        isChecklist: Boolean = false,
        checklist: List<com.jusdots.jusnotes.data.ChecklistItem> = emptyList(),
        isSecret: Boolean? = null,
        isPinned: Boolean? = null,
        linkedNoteIds: List<Int>? = null,
        tags: List<String>? = null,
        color: Int? = null,
        clearColor: Boolean = false,
        isMap: Boolean? = null,
        mapItems: List<com.jusdots.jusnotes.data.MapItem>? = null,
        folderId: Int? = null
    ): Int {
        val now = System.currentTimeMillis()
        val note = if (id != null && id != -1) {
            val existing = repository.getNoteById(id) ?: return -1
            existing.copy(
                title = title,
                content = content,
                images = images,
                isChecklist = isChecklist,
                checklist = checklist,
                isSecret = isSecret ?: existing.isSecret,
                isPinned = isPinned ?: existing.isPinned,
                lastModified = now,
                linkedNoteIds = linkedNoteIds ?: existing.linkedNoteIds,
                tags = tags ?: existing.tags,
                color = if (clearColor) null else (color ?: existing.color),
                isMap = isMap ?: existing.isMap,
                mapItems = mapItems ?: existing.mapItems
            )
        } else {
            Note(
                title = title,
                content = content,
                images = images,
                isChecklist = isChecklist,
                checklist = checklist,
                isSecret = isSecret ?: false,
                isPinned = isPinned ?: false,
                timestamp = now,
                lastModified = now,
                linkedNoteIds = linkedNoteIds ?: emptyList(),
                tags = tags ?: emptyList(),
                color = color,
                isMap = isMap ?: false,
                mapItems = mapItems ?: emptyList(),
                folderId = folderId
            )
        }
        val insertedId = repository.insertNote(note)
        if (note.isSecret || note.isMap) removeMarkdown(note)
        else syncMarkdown(note.copy(id = insertedId.toInt()))
        return if (id != null && id != -1) id else insertedId.toInt()
    }

    /**
     * Helper to launch a note save from the UI without managing coroutines.
     * Consolidates add/save logic.
     */
    fun addNote(
        title: String,
        content: String,
        images: List<String> = emptyList(),
        isChecklist: Boolean = false,
        checklist: List<com.jusdots.jusnotes.data.ChecklistItem> = emptyList(),
        isSecret: Boolean = false,
        isPinned: Boolean = false,
        isMap: Boolean = false,
        mapItems: List<com.jusdots.jusnotes.data.MapItem> = emptyList()
    ) {
        viewModelScope.launch {
            saveNote(
                id = null,
                title = title,
                content = content,
                images = images,
                isChecklist = isChecklist,
                checklist = checklist,
                isSecret = isSecret,
                isPinned = isPinned,
                isMap = isMap,
                mapItems = mapItems
            )
        }
    }

    fun createMapNote(title: String) {
        addNote(
            title = title,
            content = "",
            isMap = true
        )
    }

    fun updateMapItems(noteId: Int, items: List<com.jusdots.jusnotes.data.MapItem>) {
        viewModelScope.launch {
            val note = repository.getNoteById(noteId)
            if (note != null) {
                repository.insertNote(note.copy(mapItems = items, lastModified = System.currentTimeMillis()))
            }
        }
    }

    fun updateNoteTitle(id: Int, newTitle: String) {
        viewModelScope.launch {
            val note = repository.getNoteById(id)
            if (note != null) {
                repository.insertNote(note.copy(title = newTitle, lastModified = System.currentTimeMillis()))
            }
        }
    }

    fun toggleNotePinnedStatus(note: Note) {
        viewModelScope.launch {
            repository.insertNote(note.copy(isPinned = !note.isPinned))
        }
    }


    fun toggleNoteSecretStatus(note: Note) {
        viewModelScope.launch {
            val updated = note.copy(isSecret = !note.isSecret, vaultFilePath = if (!note.isSecret) null else note.vaultFilePath)
            repository.insertNote(updated)
            if (updated.isSecret) removeMarkdown(note) else syncMarkdown(updated)
        }
    }

    // ─── Trash (Soft Delete) ────────────────────────────────────

    /**
     * Moves a note to the trash (soft delete).
     */
    fun trashNote(note: Note) {
        viewModelScope.launch {
            repository.softDeleteNote(note.id, System.currentTimeMillis())
        }
    }

    /**
     * Moves a note to the trash by its ID. Useful when the full Note object isn't available.
     */
    fun trashNoteById(id: Int) {
        viewModelScope.launch {
            repository.softDeleteNote(id, System.currentTimeMillis())
        }
    }

    fun restoreNote(note: Note) {
        viewModelScope.launch {
            repository.restoreNote(note.id)
        }
    }

    fun permanentlyDeleteNote(note: Note) {
        viewModelScope.launch {
            val uri = settingsManager.vaultUri.first()
            if (uri != null && note.vaultFilePath != null) markdownVaultStore.delete(note.vaultFilePath, uri)
            repository.deleteNote(note)
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            val uri = settingsManager.vaultUri.first()
            if (uri != null) repository.getDeletedNotesSnapshot().forEach { note ->
                note.vaultFilePath?.let { markdownVaultStore.delete(it, uri) }
            }
            repository.emptyTrash()
        }
    }

    // ─── Duplicate Note ─────────────────────────────────────────

    fun duplicateNote(note: Note) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val id = repository.insertNote(
                note.copy(
                    id = 0,
                    title = "${note.title} (Copy)",
                    timestamp = now,
                    lastModified = now,
                    vaultFilePath = null
                )
            )
            repository.getNoteById(id.toInt())?.let { syncMarkdown(it) }
        }
    }

    // ─── Import Notes ───────────────────────────────────────────

    fun importNotes(uris: List<Uri>, onResult: (Int) -> Unit) {
        viewModelScope.launch {
            val imported = BackupUtils.importNotesFromUris(getApplication(), uris)
            val folderIdMap = mutableMapOf<Int, Int>()
            val foldersById = imported.folders.associateBy { it.id }
            fun depth(folder: VaultFolder): Int {
                var depth = 0
                var parentId = folder.parentId
                val seen = mutableSetOf(folder.id)
                while (parentId != null && seen.add(parentId)) {
                    val parent = foldersById[parentId] ?: break
                    depth++
                    parentId = parent.parentId
                }
                return depth
            }
            imported.folders.sortedBy(::depth).forEach { folder ->
                val mappedParent = folder.parentId?.let(folderIdMap::get)
                folderIdMap[folder.id] = vaultRepository.importFolder(folder, mappedParent)
            }
            if (imported.notes.isNotEmpty()) {
                val firstPass = imported.notes.map { note ->
                    note.copy(id = 0, folderId = note.folderId?.let(folderIdMap::get), linkedNoteIds = emptyList(), vaultFilePath = null)
                }
                val insertedIds = repository.insertNotes(firstPass).map { it.toInt() }
                val noteIdMap = imported.notes.zip(insertedIds)
                    .filter { (source, _) -> source.id != 0 }
                    .associate { (source, newId) -> source.id to newId }
                val linkedNotes = imported.notes.zip(insertedIds).map { (source, newId) ->
                    source.copy(
                        id = newId,
                        folderId = source.folderId?.let(folderIdMap::get),
                        linkedNoteIds = source.linkedNoteIds.mapNotNull(noteIdMap::get),
                        vaultFilePath = null
                    )
                }
                if (linkedNotes.any { it.linkedNoteIds.isNotEmpty() }) repository.insertNotes(linkedNotes)
                settingsManager.vaultUri.first()?.let { syncAllMarkdown(it) }
            } else if (imported.folders.isNotEmpty()) {
                settingsManager.vaultUri.first()?.let { syncAllMarkdown(it) }
            }
            withContext(kotlinx.coroutines.Dispatchers.Main) {
                onResult(imported.notes.size)
            }
        }
    }

    // ─── Notes Connect (Linking) ────────────────────────────────

    suspend fun getNoteById(id: Int): Note? {
        return repository.getNoteById(id)
    }

    suspend fun getNoteByTitle(title: String): Note? {
        return repository.getNoteByTitle(title)
    }

    suspend fun getLinkedNotes(noteId: Int): List<Note> {
        val note = repository.getNoteById(noteId) ?: return emptyList()
        if (note.linkedNoteIds.isEmpty()) return emptyList()
        return repository.getNotesByIds(note.linkedNoteIds)
    }

    suspend fun getBacklinks(noteId: Int): List<Note> {
        // Query database directly to ensure fresh snapshot
        return repository.getAllNotesSnapshot()
            .filter { noteId in it.linkedNoteIds && it.id != noteId }
    }
}
