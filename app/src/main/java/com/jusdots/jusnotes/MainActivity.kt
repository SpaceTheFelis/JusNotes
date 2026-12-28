package com.jusdots.jusnotes

import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.isSystemInDarkTheme

import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.jusdots.jusnotes.ui.NoteEditorScreen
import com.jusdots.jusnotes.ui.NoteListScreen
import com.jusdots.jusnotes.ui.NoteViewModel
import com.jusdots.jusnotes.ui.theme.JusNotesTheme
import com.jusdots.jusnotes.ui.NoteMapScreen
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.slideIntoContainer
import androidx.compose.animation.slideOutOfContainer
import androidx.compose.runtime.remember

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: NoteViewModel = viewModel()
            val theme by viewModel.theme.collectAsState()
            val accentColor by viewModel.accentColor.collectAsState()
            val onboardingComplete by viewModel.hasCompletedOnboarding.collectAsState()
            val isDarkTheme = when (theme) {
                "Light" -> false
                "Dark" -> true
                else -> androidx.compose.foundation.isSystemInDarkTheme()
            }

            JusNotesTheme(theme = theme, darkTheme = isDarkTheme, accentColor = accentColor) {
                if (onboardingComplete == null) {
                    com.jusdots.jusnotes.ui.OnboardingLoadingScreen()
                } else {
                    val navController = rememberNavController()
                    val startDestination = remember { if (onboardingComplete == true) "list" else "onboarding" }

                NavHost(
                    navController = navController,
                    startDestination = startDestination,
                    modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
                    enterTransition = {
                        slideIntoContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.Left,
                            animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)
                        )
                    },
                    exitTransition = {
                        slideOutOfContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.Left,
                            animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)
                        )
                    },
                    popEnterTransition = {
                        slideIntoContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.Right,
                            animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)
                        )
                    },
                    popExitTransition = {
                        slideOutOfContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.Right,
                            animationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)
                        )
                    }
                ) {
                    composable("onboarding") {
                        com.jusdots.jusnotes.ui.OnboardingScreen(
                            onComplete = {
                                viewModel.completeOnboarding()
                                navController.navigate("list") {
                                    popUpTo("onboarding") { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                        )
                    }
                    composable("list") {
                        NoteListScreen(
                            viewModel = viewModel,
                            onNoteClick = { id -> navController.navigate("editor/$id") { launchSingleTop = true } },
                            onMapNoteClick = { id -> navController.navigate("map/$id") { launchSingleTop = true } },
                            onAddNoteClick = { tab -> navController.navigate("editor/-1?initialTab=${tab.name}") { launchSingleTop = true } },
                            onSettingsClick = { navController.navigate("settings") { launchSingleTop = true } },
                            onVaultClick = { navController.navigate("vault") { launchSingleTop = true } }
                        )
                    }
                    composable("vault") {
                        com.jusdots.jusnotes.ui.VaultScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                            onOpenNote = { id -> navController.navigate("editor/$id") { launchSingleTop = true } },
                            onCreateNote = { folderId, templateKey ->
                                navController.navigate("editor/-1?initialTab=NOTES&folderId=${folderId ?: -1}&templateKey=$templateKey") { launchSingleTop = true }
                            },
                            onOpenGraph = { navController.navigate("graph") { launchSingleTop = true } }
                        )
                    }
                    composable("graph") {
                        com.jusdots.jusnotes.ui.KnowledgeGraphScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                            onOpenNote = { id -> navController.navigate("editor/$id") { launchSingleTop = true } }
                        )
                    }
                    composable("settings") {
                        com.jusdots.jusnotes.ui.SettingsScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                            onSecretNotesClick = { navController.navigate("secret_notes") },
                            onTrashClick = { navController.navigate("trash") },
                            onTutorialClick = {
                                navController.navigate("tutorial") { launchSingleTop = true }
                            }
                        )
                    }
                    composable("tutorial") {
                        com.jusdots.jusnotes.ui.TutorialScreen(onBack = { navController.popBackStack() })
                    }
                    composable("trash") {
                        com.jusdots.jusnotes.ui.TrashScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() }
                        )
                    }
                    composable("secret_notes") {
                        com.jusdots.jusnotes.ui.SecretNotesScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                            onNoteClick = { id -> navController.navigate("editor/$id") }
                        )
                    }
                    composable(
                        route = "editor/{noteId}?initialTab={initialTab}&folderId={folderId}&templateKey={templateKey}",
                        arguments = listOf(
                            navArgument("noteId") { type = NavType.IntType },
                            navArgument("initialTab") { type = NavType.StringType; defaultValue = "NOTES" },
                            navArgument("folderId") { type = NavType.IntType; defaultValue = -1 },
                            navArgument("templateKey") { type = NavType.StringType; defaultValue = "blank" }
                        )
                    ) { backStackEntry ->
                        val noteId = backStackEntry.arguments?.getInt("noteId")
                        val initialTab = backStackEntry.arguments?.getString("initialTab") ?: "NOTES"
                        val folderId = backStackEntry.arguments?.getInt("folderId")?.takeIf { it >= 0 }
                        val templateKey = backStackEntry.arguments?.getString("templateKey") ?: "blank"
                        NoteEditorScreen(
                            viewModel = viewModel,
                            noteId = noteId,
                            initialTab = initialTab,
                            folderId = folderId,
                            initialTemplate = templateKey,
                            onBack = { navController.popBackStack() },
                            onImageClick = { uri ->
                                val encodedUri = java.net.URLEncoder.encode(uri, "UTF-8")
                                navController.navigate("image_viewer/$encodedUri")
                            },
                            onNavigateToNote = { linkedNoteId ->
                                navController.navigate("editor/$linkedNoteId") { launchSingleTop = true }
                            }
                        )
                    }
                    composable(
                        route = "image_viewer/{imageUri}",
                        arguments = listOf(navArgument("imageUri") { type = NavType.StringType })
                    ) { backStackEntry ->
                        val imageUri = backStackEntry.arguments?.getString("imageUri")
                        if (imageUri != null) {
                            com.jusdots.jusnotes.ui.ImageViewerScreen(
                                imageUri = imageUri,
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                    composable(
                        route = "map/{noteId}",
                        arguments = listOf(navArgument("noteId") { type = NavType.IntType })
                    ) { backStackEntry ->
                        val noteId = backStackEntry.arguments?.getInt("noteId") ?: -1
                        val allNotes by viewModel.allNonDeletedNotes.collectAsState(initial = emptyList())
                        val note = allNotes.find { it.id == noteId }

                        NoteMapScreen(
                            noteId = noteId,
                            viewModel = viewModel,
                            mapItems = note?.mapItems ?: emptyList(),
                            onMapItemsChange = { items ->
                                viewModel.updateMapItems(noteId, items)
                            },
                            onNavigateToNote = { linkedNoteId ->
                                navController.navigate("editor/$linkedNoteId")
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
                }
            }
        }
    }
}