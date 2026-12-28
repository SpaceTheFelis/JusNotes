package com.jusdots.jusnotes.ui

data class NoteTemplate(val key: String, val label: String, val title: String, val content: String)

val noteTemplates = listOf(
    NoteTemplate("blank", "Blank note", "", ""),
    NoteTemplate("study", "Study notes", "Study Notes", "# Subject\n\n## Key concepts\n\n## Questions\n\n## Review\n"),
    NoteTemplate("journal", "Journal", "Daily Journal", "# Daily Journal\n\n## Today\n\n## Reflection\n"),
    NoteTemplate("project", "Project", "Project Brief", "# Project\n\n## Goal\n\n## Next actions\n\n## Notes\n"),
    NoteTemplate("tasks", "Tasks", "Task List", "# Tasks\n\n- [ ] First task\n- [ ] Second task\n")
)

fun noteTemplate(key: String): NoteTemplate = noteTemplates.firstOrNull { it.key == key } ?: noteTemplates.first()
