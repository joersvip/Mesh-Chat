package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.ui.chat.PersonalChatScreen
import com.example.ui.group.GroupChatScreen
import com.example.ui.home.HomeScreen
import com.example.ui.navigation.GroupChat
import com.example.ui.navigation.Home
import com.example.ui.navigation.Nearby
import com.example.ui.navigation.PersonalChat
import com.example.ui.navigation.Profile
import com.example.ui.navigation.Settings
import com.example.ui.navigation.Splash
import com.example.ui.nearby.NearbyDevicesScreen
import com.example.ui.profile.ProfileScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.splash.SplashScreen
import com.example.ui.theme.MeshTheme
import com.example.ui.viewmodel.MeshViewModel
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      MeshTheme {
        // Dynamic permission request flow for Bluetooth and Location
        val permissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions()
        ) { results ->
            // Logging permission grant status
        }

        LaunchedEffect(Unit) {
            val permissions = mutableListOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                permissions.add(Manifest.permission.BLUETOOTH_SCAN)
                permissions.add(Manifest.permission.BLUETOOTH_ADVERTISE)
                permissions.add(Manifest.permission.BLUETOOTH_CONNECT)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                permissions.add(Manifest.permission.NEARBY_WIFI_DEVICES)
            }
            permissionLauncher.launch(permissions.toTypedArray())
        }

        val navController = rememberNavController()
        val viewModel: MeshViewModel = hiltViewModel()

        NavHost(
            navController = navController,
            startDestination = Splash,
            modifier = Modifier.fillMaxSize()
        ) {
            composable<Splash> {
                SplashScreen(
                    onNavigateToHome = {
                        navController.navigate(Home) {
                            popUpTo(Splash) { inclusive = true }
                        }
                    }
                )
            }

            composable<Home> {
                HomeScreen(
                    viewModel = viewModel,
                    onNavigateToNearby = { navController.navigate(Nearby) },
                    onNavigateToPersonalChat = { uuid, name ->
                        navController.navigate(PersonalChat(peerUuid = uuid, peerName = name))
                    },
                    onNavigateToGroupChat = { groupId, groupName ->
                        navController.navigate(GroupChat(groupId = groupId, groupName = groupName))
                    },
                    onNavigateToSettings = { navController.navigate(Settings) },
                    onNavigateToProfile = { navController.navigate(Profile) }
                )
            }

            composable<Nearby> {
                NearbyDevicesScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onNavigateToPersonalChat = { uuid, name ->
                        navController.navigate(PersonalChat(peerUuid = uuid, peerName = name))
                    }
                )
            }

            composable<PersonalChat> { backStackEntry ->
                val route: PersonalChat = backStackEntry.toRoute()
                PersonalChatScreen(
                    viewModel = viewModel,
                    peerUuid = route.peerUuid,
                    peerName = route.peerName,
                    onBack = { navController.popBackStack() }
                )
            }

            composable<GroupChat> { backStackEntry ->
                val route: GroupChat = backStackEntry.toRoute()
                GroupChatScreen(
                    viewModel = viewModel,
                    groupId = route.groupId,
                    groupName = route.groupName,
                    onBack = { navController.popBackStack() }
                )
            }

            composable<Settings> {
                SettingsScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }

            composable<Profile> {
                ProfileScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
        }
      }
    }
  }
}
