# Current State - JusNotes

## Project Summary
JusNotes has undergone a comprehensive structural and UX overhaul based on a deep audit. The application now follows a consistent "Pill-centric" design identity across all primary and secondary screens. Architecture has been modernized with a clean Repository pattern and decoupled network module. UX has been refined with expressive `spring` motion and full Material You theme compliance. The build is fully verified and stable.

## System Architecture
- **Data Layer**: Room DB (v12) with an explicit v10→v11→v12 migration for nested vault folders and Markdown path metadata. Notes remain in the Room database and sync to a user-selected SAF directory as Markdown.
- **Infrastructure**: `NetworkModule.kt` provides singleton access to the AI service client.
- **UI Architecture**: Pill-centric navigation is universal (`NoteList`, `NoteEditor`, `NoteMap`, `Settings`, `Trash`, `SecretNotes`). Editor actions (Share, Image, Checklist, Color, Tags, Lock, Pin) are unified in the pill menu.
- **Organization**: Nested Vault folders and spatial NoteMaps coexist. The Vault supports folder moves, note move/duplicate, templates, quick switching, Markdown sync, and a linked-note graph. The editor already displays backlinks.
- **Design System**: M3 compliant. Hardcoded shapes and colors have been replaced with `MaterialTheme` tokens.

## Next Priorities
1. **Editor State to ViewModel**: Move ~40 `remember` state variables to ViewModel with `SavedStateHandle` to survive config changes and improve testability.
2. **Shared Transitions**: Implement Material 3 shared element transitions between note list and editor for a seamless "growing" motion.
3. **Advanced Search**: Implement in-content highlighting and fuzzy search capabilities within the `NoteListScreen`.
