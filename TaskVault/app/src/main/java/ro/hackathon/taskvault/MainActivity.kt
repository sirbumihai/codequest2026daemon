package ro.hackathon.taskvault

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ro.hackathon.taskvault.ui.AdminScreen
import ro.hackathon.taskvault.ui.AppViewModel
import ro.hackathon.taskvault.ui.AuthScreen
import ro.hackathon.taskvault.ui.CreateTaskScreen
import ro.hackathon.taskvault.ui.GroupsScreen
import ro.hackathon.taskvault.ui.LogsScreen
import ro.hackathon.taskvault.ui.Screen
import ro.hackathon.taskvault.ui.TaskDetailScreen
import ro.hackathon.taskvault.ui.TaskVaultTheme
import ro.hackathon.taskvault.ui.TasksScreen
import ro.hackathon.taskvault.ui.navItems

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    private val notifPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        vm.refreshNotificationPermission()
    }

    override fun onResume() {
        super.onResume()
        vm.refreshNotificationPermission()   // userul poate reveni din Setări după ce a permis notificările
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // fără screenshot-uri / previzualizare în task switcher (date sensibile)
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)

        setContent {
            TaskVaultTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val state by vm.state.collectAsStateWithLifecycle()
                    val tabs = navItems(state)
                    val showNav = tabs.any { it.screen == state.screen }

                    // cerem permisiunea de notificări imediat după login (Android 13+)
                    LaunchedEffect(state.me?.id) {
                        if (state.me != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            !Notifier.hasPermission(this@MainActivity)
                        ) {
                            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }

                    BackHandler(enabled = state.screen != Screen.Auth && state.screen != Screen.Tasks) { vm.back() }

                    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                        Column(Modifier.fillMaxSize()) {
                            // bara de progres ocupă mereu același loc, ca ecranul să nu „sară”
                            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                            else Spacer(Modifier.height(4.dp))

                            Box(Modifier.weight(1f)) {
                                when (val s = state.screen) {
                                    Screen.Auth -> AuthScreen(state, vm)
                                    Screen.Tasks -> TasksScreen(state, vm)
                                    Screen.CreateTask -> CreateTaskScreen(state, vm)
                                    is Screen.TaskDetail -> TaskDetailScreen(state, vm, s.taskId)
                                    Screen.Groups -> GroupsScreen(state, vm)
                                    Screen.Logs -> LogsScreen(state, vm)
                                    Screen.Admin -> AdminScreen(state, vm)
                                }
                            }

                            if (showNav) {
                                NavigationBar {
                                    tabs.forEach { item ->
                                        NavigationBarItem(
                                            selected = state.screen == item.screen,
                                            onClick = { vm.navigate(item.screen) },
                                            icon = { Icon(item.icon, contentDescription = item.label) },
                                            label = { Text(item.label) },
                                        )
                                    }
                                }
                            }
                        }

                        state.message?.let { msg ->
                            Snackbar(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(start = 12.dp, end = 12.dp, bottom = if (showNav) 92.dp else 12.dp),
                                action = { TextButton(onClick = { vm.clearMessage() }) { Text("OK") } },
                            ) { Text(msg) }
                        }
                    }
                }
            }
        }
    }
}
