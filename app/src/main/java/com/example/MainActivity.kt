package com.example

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.auth.AccessPendingScreen
import com.example.auth.AuthScreen
import com.example.auth.authStateFlow
import com.example.auth.signOutGoogle
import com.example.data.AccessResolution
import com.example.data.AppLanguageStore
import com.example.data.BdEntNotificationHelper
import com.example.data.BdEntRepository
import com.example.data.LocalAppLanguage
import com.example.data.LocalOnLanguageSelected
import com.example.data.NotificationNavRequest
import com.example.data.PrimaryDataStore
import com.example.data.bi
import com.example.ui.BdEntWorkspace
import com.example.ui.IosGlassBackdrop
import com.example.ui.IosGlassCard
import com.example.ui.theme.AppThemePreset
import com.example.ui.theme.BdEntTheme
import com.example.ui.theme.LocalAppThemePreset
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var pendingNotificationNav by mutableStateOf<NotificationNavRequest?>(null)

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguageStore.wrapContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.WHITE,
                android.graphics.Color.WHITE
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.WHITE,
                android.graphics.Color.WHITE
            )
        )
        PrimaryDataStore.ensureInitialized(this)
        BdEntNotificationHelper.ensureChannels(this)
        if (Firebase.auth.currentUser != null && BdEntNotificationHelper.isAlertsEnabled(this)) {
            BdEntNotificationHelper.scheduleBackgroundNotifications(this)
        }
        pendingNotificationNav = BdEntNotificationHelper.extractNavRequest(intent)
        setContent {
            var appLanguage by remember { mutableStateOf(AppLanguageStore.load(this@MainActivity)) }
            CompositionLocalProvider(
                LocalAppLanguage provides appLanguage,
                LocalOnLanguageSelected provides { nextLang ->
                    if (nextLang != appLanguage) {
                        AppLanguageStore.save(this@MainActivity, nextLang)
                        appLanguage = nextLang
                        recreate()
                    }
                },
                LocalAppThemePreset provides AppThemePreset.SOFT_PEARL
            ) {
                BdEntTheme(
                    darkTheme = false,
                    themePreset = AppThemePreset.SOFT_PEARL
                ) {
                    IosGlassBackdrop {
                        AppNavigation(
                            pendingNotificationNav = pendingNotificationNav,
                            onNotificationNavConsumed = { pendingNotificationNav = null }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        BdEntNotificationHelper.extractNavRequest(intent)?.let { req ->
            pendingNotificationNav = req
        }
    }
}

@Composable
fun AppNavigation(
    auth: FirebaseAuth = Firebase.auth,
    pendingNotificationNav: NotificationNavRequest? = null,
    onNotificationNavConsumed: () -> Unit = {}
) {
    val authFlow = remember(auth) { auth.authStateFlow() }
    val currentUser by authFlow.collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val signedInUser = currentUser
    if (signedInUser == null) {
        AuthScreen(onAuthSuccess = { /* authStateFlow updates automatically */ })
    } else {
        key(signedInUser.uid) {
            AuthorizedAccessGate(
                user = signedInUser,
                auth = auth,
                pendingNotificationNav = pendingNotificationNav,
                onNotificationNavConsumed = onNotificationNavConsumed
            )
        }
    }
}

@Composable
private fun AuthorizedAccessGate(
    user: FirebaseUser,
    auth: FirebaseAuth,
    pendingNotificationNav: NotificationNavRequest?,
    onNotificationNavConsumed: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repository = remember(user.uid) { BdEntRepository(context.applicationContext) }

    var refreshTick by remember { mutableIntStateOf(0) }
    var accessState by remember { mutableStateOf<AccessResolution>(AccessResolution.Loading) }
    var isRefreshing by remember { mutableStateOf(false) }

    LaunchedEffect(user.uid, refreshTick) {
        if (refreshTick > 0) isRefreshing = true else accessState = AccessResolution.Loading
        repository.observeCurrentUserAccess(forceServerRefresh = refreshTick > 0).collect { resolved ->
            accessState = resolved
            isRefreshing = false
        }
    }

    when (val resolution = accessState) {
        AccessResolution.Loading -> {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = androidx.compose.ui.graphics.Color.Transparent
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    IosGlassCard(strong = true) {
                        Column(
                            modifier = Modifier.padding(horizontal = 28.dp, vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(38.dp))
                            Text(
                                text = bi(
                                    "Verifying BD Enterprises access...",
                                    "BD Enterprises एक्सेस की जाँच हो रही है..."
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 14.dp)
                            )
                        }
                    }
                }
            }
        }

        is AccessResolution.Unauthorized -> {
            AccessPendingScreen(
                email = resolution.email.ifBlank { user.email.orEmpty() },
                reason = resolution.reason,
                isRefreshing = isRefreshing,
                onRetry = { refreshTick++ },
                onSignOut = {
                    scope.launch { signOutGoogle(context, auth) }
                }
            )
        }

        is AccessResolution.Error -> {
            val isQuotaError = resolution.message.contains("RESOURCE_EXHAUSTED", ignoreCase = true) ||
                resolution.message.contains("Quota", ignoreCase = true)
            AccessPendingScreen(
                email = user.email.orEmpty(),
                reason = if (isQuotaError) {
                    bi(
                        "Firebase free-tier daily read limit has been reached for today. Quota resets automatically tomorrow, or an Admin can upgrade the database in Firebase Console.",
                        "आज के लिए Firebase फ्री-टियर की दैनिक रीड लिमिट पूरी हो गई है। कोटा कल अपने आप रीसेट हो जाएगा, या एडमिन Firebase Console से डेटाबेस अपग्रेड कर सकते हैं।"
                    )
                } else {
                    bi(
                        "Could not verify access right now: ${resolution.message}",
                        "अभी एक्सेस की जाँच नहीं हो सकी: ${resolution.message}"
                    )
                },
                isRefreshing = isRefreshing,
                onRetry = { refreshTick++ },
                onSignOut = {
                    scope.launch { signOutGoogle(context, auth) }
                }
            )
        }

        is AccessResolution.Authorized -> {
            BdEntWorkspace(
                user = user,
                access = resolution,
                pendingNotificationNav = pendingNotificationNav,
                onNotificationNavConsumed = onNotificationNavConsumed,
                onRefreshAccess = { refreshTick++ },
                onSignOut = {
                    scope.launch { signOutGoogle(context, auth) }
                }
            )
        }
    }
}
