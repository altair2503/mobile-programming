package kbtu.hw2.bookshelf

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kbtu.hw2.bookshelf.ui.common.AppSnackbar
import kbtu.hw2.bookshelf.ui.common.LocalAppSnackbar
import kbtu.hw2.bookshelf.ui.navigation.BookshelfNavHost
import kbtu.hw2.bookshelf.ui.theme.BookshelfTheme

class MainActivity : ComponentActivity() {

    /** Android 13+ needs a runtime grant before the app can post notifications. */
    private val notificationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { /* checked before each notify */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestNotificationPermissionIfNeeded()

        setContent {
            BookshelfTheme {
                val hostState = remember { SnackbarHostState() }
                val scope = rememberCoroutineScope()
                val appSnackbar = remember(hostState, scope) { AppSnackbar(hostState, scope) }

                CompositionLocalProvider(LocalAppSnackbar provides appSnackbar) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        BookshelfNavHost()
                        SnackbarHost(
                            hostState = hostState,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(16.dp),
                        )
                    }
                }
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !granted) {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
