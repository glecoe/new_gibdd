package com.gibdd.eyewitness

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.gibdd.eyewitness.ui.MainViewModel
import com.gibdd.eyewitness.ui.screens.ChatScreen
import com.gibdd.eyewitness.ui.screens.GeoScreen
import com.gibdd.eyewitness.ui.screens.PhotoPreviewScreen
import com.gibdd.eyewitness.ui.screens.SettingsScreen
import com.gibdd.eyewitness.ui.theme.GibddEyewitnessTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GibddEyewitnessTheme {
                val navController = rememberNavController()
                val vm: MainViewModel = viewModel()
                val context = LocalContext.current

                val error by vm.error.collectAsState()
                LaunchedEffect(error) {
                    error?.let {
                        Toast.makeText(context, it, Toast.LENGTH_LONG).show()
                        vm.clearError()
                    }
                }

                NavHost(navController = navController, startDestination = "chat") {
                    composable("chat") {
                        ChatScreen(
                            vm = vm,
                            onOpenPhoto = { navController.navigate("photo") },
                            onOpenGeo = { navController.navigate("geo") },
                            onOpenSettings = { navController.navigate("settings") },
                        )
                    }
                    composable("photo") {
                        PhotoPreviewScreen(vm = vm, onDone = { navController.popBackStack() })
                    }
                    composable("geo") {
                        GeoScreen(vm = vm, onBack = { navController.popBackStack() })
                    }
                    composable("settings") {
                        SettingsScreen(vm = vm, onBack = { navController.popBackStack() })
                    }
                }
            }
        }
    }
}
