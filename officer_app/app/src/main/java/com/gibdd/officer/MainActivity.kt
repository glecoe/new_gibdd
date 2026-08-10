package com.gibdd.officer

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.gibdd.officer.ui.OfficerViewModel
import com.gibdd.officer.ui.screens.AdminScreen
import com.gibdd.officer.ui.screens.ConversationScreen
import com.gibdd.officer.ui.screens.ConversationsScreen
import com.gibdd.officer.ui.screens.MapScreen
import com.gibdd.officer.ui.screens.MediaViewerScreen
import com.gibdd.officer.ui.screens.OnboardingScreen
import com.gibdd.officer.ui.screens.SettingsScreen
import com.gibdd.officer.ui.theme.GibddOfficerTheme

private fun roleLabel(role: String) = when (role) {
    "chief" -> "Начальник"; "admin" -> "Администратор"; "inspector" -> "Инспектор"; else -> role
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GibddOfficerTheme {
                val vm: OfficerViewModel = viewModel()
                val session by vm.session.collectAsState()
                val justEnrolled by vm.justEnrolled.collectAsState()
                val navController = rememberNavController()

                val notifPermission = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission(),
                ) { }
                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }

                val start = if (session.loggedIn) "conversations" else "onboarding"

                NavHost(navController = navController, startDestination = start) {
                    composable("onboarding") {
                        OnboardingScreen(vm = vm, onOpenSettings = { navController.navigate("settings") })
                        LaunchedEffect(session.loggedIn) {
                            if (session.loggedIn) {
                                navController.navigate("conversations") {
                                    popUpTo("onboarding") { inclusive = true }
                                }
                            }
                        }
                    }
                    composable("conversations") {
                        ConversationsScreen(
                            vm = vm,
                            onOpenAdmin = { navController.navigate("admin") },
                            onOpenSettings = { navController.navigate("settings") },
                            onOpenConversation = { authorId ->
                                vm.selectConversation(authorId)
                                navController.navigate("conversation")
                            },
                        )
                    }
                    composable("conversation") {
                        ConversationScreen(
                            vm = vm,
                            onBack = { navController.popBackStack() },
                            onOpenMedia = { incidentId, startIndex -> navController.navigate("media/$incidentId/$startIndex") },
                            onOpenMap = { lat, lon, id, desc ->
                                val descArg = java.net.URLEncoder.encode(desc ?: "", "UTF-8")
                                navController.navigate("map/$lat/$lon/$id/$descArg")
                            },
                        )
                    }
                    composable(
                        route = "media/{incidentId}/{startIndex}",
                        arguments = listOf(
                            navArgument("incidentId") { type = NavType.IntType },
                            navArgument("startIndex") { type = NavType.IntType },
                        ),
                    ) { entry ->
                        val incidentId = entry.arguments?.getInt("incidentId") ?: 0
                        val startIndex = entry.arguments?.getInt("startIndex") ?: 0
                        MediaViewerScreen(
                            media = vm.incidentById(incidentId)?.media ?: emptyList(),
                            startIndex = startIndex,
                            onBack = { navController.popBackStack() },
                        )
                    }
                    composable(
                        route = "map/{lat}/{lon}/{id}/{desc}",
                        arguments = listOf(
                            navArgument("lat") { type = NavType.StringType },
                            navArgument("lon") { type = NavType.StringType },
                            navArgument("id") { type = NavType.IntType },
                            navArgument("desc") { type = NavType.StringType },
                        ),
                    ) { entry ->
                        val lat = entry.arguments?.getString("lat")?.toDoubleOrNull() ?: 0.0
                        val lon = entry.arguments?.getString("lon")?.toDoubleOrNull() ?: 0.0
                        val id = entry.arguments?.getInt("id") ?: 0
                        val desc = entry.arguments?.getString("desc")
                            ?.let { java.net.URLDecoder.decode(it, "UTF-8") }?.ifBlank { null }
                        MapScreen(lat = lat, lon = lon, incidentId = id, description = desc, onBack = { navController.popBackStack() })
                    }
                    composable("admin") {
                        AdminScreen(vm = vm, onBack = { navController.popBackStack() })
                    }
                    composable("settings") {
                        SettingsScreen(
                            vm = vm,
                            onBack = { navController.popBackStack() },
                            onLoggedOut = {
                                navController.navigate("onboarding") {
                                    popUpTo(navController.graph.id) { inclusive = true }
                                }
                            },
                        )
                    }
                }

                // Окно «вы активированы» с номером и ролью
                justEnrolled?.let { user ->
                    AlertDialog(
                        onDismissRequest = { vm.consumeJustEnrolled() },
                        confirmButton = { TextButton(onClick = { vm.consumeJustEnrolled() }) { Text("Продолжить") } },
                        title = { Text("Устройство активировано") },
                        text = {
                            Text("Ваш номер: #" + String.format(java.util.Locale.US, "%06d", user.id) +
                                "\nРоль: " + roleLabel(user.role))
                        },
                    )
                }
            }
        }
    }
}
