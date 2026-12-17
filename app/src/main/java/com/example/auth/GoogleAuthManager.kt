package com.example.auth

import android.content.Context
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.data.StaffRole
import com.example.data.bi
import com.example.ui.LanguageSwitcherPill
import com.example.data.CompanyDetailsStore
import com.example.ui.FirmLogoAvatar
import com.example.ui.theme.LocalBdEntColors
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "GoogleAuthManager"

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    trySend(currentUser)
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

suspend fun attemptAutoSignIn(
    context: Context,
    auth: FirebaseAuth = Firebase.auth
): FirebaseUser? {
    val webClientId = context.getString(R.string.default_web_client_id)
    if (webClientId.isBlank()) return null

    val credentialManager = CredentialManager.create(context)
    val googleIdOption = GetGoogleIdOption.Builder()
        .setServerClientId(webClientId)
        .setFilterByAuthorizedAccounts(true)
        .setAutoSelectEnabled(true)
        .build()

    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    return try {
        val result = credentialManager.getCredential(context = context, request = request)
        val credential = result.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
            auth.signInWithCredential(firebaseCred).await().user
        } else {
            null
        }
    } catch (e: NoCredentialException) {
        Log.d(TAG, "No previously authorized Google credential for silent sign-in.")
        null
    } catch (e: GetCredentialCancellationException) {
        Log.d(TAG, "Silent auto sign-in dismissed by user.")
        null
    } catch (e: GetCredentialException) {
        Log.w(TAG, "Silent auto sign-in failed: ${e.message}")
        null
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Unexpected silent auto sign-in error", e)
        null
    }
}

sealed interface SignInOutcome {
    data class Success(val user: FirebaseUser) : SignInOutcome
    data object Cancelled : SignInOutcome
    data class Failure(val message: String) : SignInOutcome
}

suspend fun onGoogleSignInClicked(
    context: Context,
    auth: FirebaseAuth = Firebase.auth
): SignInOutcome {
    val webClientId = context.getString(R.string.default_web_client_id)
    if (webClientId.isBlank()) {
        return SignInOutcome.Failure("Google Sign-In client ID is missing in app configuration.")
    }

    val credentialManager = CredentialManager.create(context)
    val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(webClientId)
        .build()

    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInWithGoogleOption)
        .build()

    return try {
        val result = credentialManager.getCredential(context = context, request = request)
        val credential = result.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
            val user = auth.signInWithCredential(firebaseCred).await().user
            if (user != null) {
                SignInOutcome.Success(user)
            } else {
                SignInOutcome.Failure("Google sign-in completed without a user profile.")
            }
        } else {
            SignInOutcome.Failure("Unsupported credential returned by Google Sign-In.")
        }
    } catch (e: GetCredentialCancellationException) {
        Log.w(TAG, "Google Sign-In cancelled by user")
        SignInOutcome.Cancelled
    } catch (e: GetCredentialException) {
        Log.e(TAG, "Google Sign-In credential error", e)
        SignInOutcome.Failure(e.errorMessage?.toString() ?: e.message ?: "Google Sign-In failed. Please try again.")
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Google Sign-In Firebase auth error", e)
        SignInOutcome.Failure(e.message ?: "Unable to sign in with Google right now.")
    }
}

suspend fun signOutGoogle(
    context: Context,
    auth: FirebaseAuth = Firebase.auth
) {
    withContext(NonCancellable) {
        auth.signOut()
        try {
            val credentialManager = CredentialManager.create(context)
            credentialManager.clearCredentialState(ClearCredentialStateRequest())
        } catch (e: Exception) {
            Log.w(TAG, "Failed to clear CredentialManager state on sign-out", e)
        }
    }
}

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val semantic = LocalBdEntColors.current

    var selectedPortal by remember { mutableStateOf(StaffRole.ADMIN) }
    var isSigningIn by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    // Attempt silent auto sign-in once when screen opens
    LaunchedEffect(Unit) {
        val autoUser = attemptAutoSignIn(context)
        if (autoUser != null) {
            onAuthSuccess()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        semantic.heroStart.copy(alpha = 0.92f),
                        semantic.heroEnd.copy(alpha = 0.78f),
                        Color.Transparent
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Language Switcher (EN | हिं) at top-end
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                LanguageSwitcherPill(onDarkBackground = true)
            }

            // Clean BD Ent brand header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val activeCompany = remember(context) { CompanyDetailsStore.load(context) }
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.White.copy(alpha = 0.95f),
                    border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.90f)),
                    shadowElevation = 8.dp,
                    modifier = Modifier.size(88.dp)
                ) {
                    FirmLogoAvatar(
                        firm = activeCompany.resolvedFirm(),
                        logoBase64 = activeCompany.logoBase64,
                        size = 88.dp
                    )
                }
                Text(
                    text = "B D ENTERPRISES",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.auth_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.90f),
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(18.dp))

            // Frosted Liquid Glass Login Card with Admin / Employee Portal Selector
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = semantic.glassFillStrong,
                shadowElevation = 12.dp,
                border = BorderStroke(
                    width = 1.2.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            semantic.glassBorderTop,
                            semantic.glassBorderTop.copy(alpha = 0.45f),
                            semantic.glassBorderBottom
                        )
                    )
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = stringResource(R.string.auth_card_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = bi(
                                "Choose your login portal and sign in securely with your Gmail account.",
                                "अपना लॉगिन पोर्टल चुनें और अपने Gmail खाते से सुरक्षित साइन इन करें।"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Admin / Employee / Delivery Boy Role Selector Toggle
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        RoleTabButton(
                            selected = selectedPortal == StaffRole.ADMIN,
                            icon = Icons.Filled.AdminPanelSettings,
                            label = bi("Admin", "एडमिन"),
                            onClick = {
                                selectedPortal = StaffRole.ADMIN
                                errorMessage = null
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("portal_admin_tab")
                        )
                        RoleTabButton(
                            selected = selectedPortal == StaffRole.EMPLOYEE,
                            icon = Icons.Filled.Badge,
                            label = bi("Employee", "कर्मचारी"),
                            onClick = {
                                selectedPortal = StaffRole.EMPLOYEE
                                errorMessage = null
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("portal_employee_tab")
                        )
                        RoleTabButton(
                            selected = selectedPortal == StaffRole.DELIVERY_BOY,
                            icon = Icons.Filled.LocalShipping,
                            label = bi("Delivery", "डिलीवरी"),
                            onClick = {
                                selectedPortal = StaffRole.DELIVERY_BOY
                                errorMessage = null
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("portal_delivery_boy_tab")
                        )
                    }

                    // Selected Portal Permissions Info Box
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = when (selectedPortal) {
                                        StaffRole.ADMIN -> Icons.Filled.VerifiedUser
                                        StaffRole.DELIVERY_BOY -> Icons.Filled.LocalShipping
                                        StaffRole.EMPLOYEE -> Icons.Filled.CloudDone
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = when (selectedPortal) {
                                        StaffRole.ADMIN -> bi("Admin Portal Capabilities", "एडमिन पोर्टल सुविधाएँ")
                                        StaffRole.DELIVERY_BOY -> bi("Delivery Boy Portal", "डिलीवरी बॉय पोर्टल")
                                        StaffRole.EMPLOYEE -> bi("Employee Portal Capabilities", "कर्मचारी पोर्टल सुविधाएँ")
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            val bullets = when (selectedPortal) {
                                StaffRole.ADMIN -> listOf(
                                    bi(
                                        "Add / suspend Admin, Employee & Delivery Boy Gmail accounts",
                                        "एडमिन, कर्मचारी और डिलीवरी बॉय के Gmail खाते जोड़ें"
                                    ),
                                    bi(
                                        "Manage Orders, Assign Delivery Boys & Rates",
                                        "ऑर्डर, डिलीवरी बॉय असाइनमेंट और रेट मैनेज करें"
                                    ),
                                    bi(
                                        "Full Cloud Sync, Reports, CSV & JSON Backup",
                                        "क्लाउड सिंक, मासिक/दैनिक रिपोर्ट, CSV और JSON बैकअप"
                                    )
                                )
                                StaffRole.DELIVERY_BOY -> listOf(
                                    bi(
                                        "View ONLY assigned deliveries (Party Name, Items & Quantity — No Prices)",
                                        "केवल असाइन की गई डिलीवरी देखें (पार्टी नाम, आइटम व मात्रा — कोई रेट नहीं)"
                                    ),
                                    bi(
                                        "Mark Item-wise Delivered or Return with Cash / Bill Sign + GPS Location",
                                        "आइटम अनुसार डिलीवर या रिटर्न करें (कैश / बिल साइन + GPS लोकेशन अनिवार्य)"
                                    ),
                                    bi(
                                        "Final Delivery automatically locks order as View-Only",
                                        "फाइनल डिलीवरी के बाद ऑर्डर स्वतः View-Only लॉक हो जाता है"
                                    )
                                )
                                StaffRole.EMPLOYEE -> listOf(
                                    bi(
                                        "Create Orders, Estimates & Download / Share PDFs",
                                        "ऑर्डर, एस्टीमेट बनाएँ और PDF डाउनलोड / शेयर करें"
                                    ),
                                    bi(
                                        "Add Parties, Items & update Delivery status",
                                        "पार्टी और आइटम जोड़ें व डिलीवरी स्थिति अपडेट करें"
                                    ),
                                    bi(
                                        "Track Pending Items & Day / Month Reports",
                                        "पेंडिंग आइटम और दैनिक / मासिक रिपोर्ट देखें"
                                    )
                                )
                            }
                            bullets.forEach { item ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = semantic.success,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = item,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    if (errorMessage != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Button(
                        enabled = !isSigningIn,
                        onClick = {
                            isSigningIn = true
                            errorMessage = null
                            scope.launch {
                                when (val outcome = onGoogleSignInClicked(context)) {
                                    is SignInOutcome.Success -> {
                                        isSigningIn = false
                                        onAuthSuccess()
                                    }
                                    SignInOutcome.Cancelled -> {
                                        isSigningIn = false
                                    }
                                    is SignInOutcome.Failure -> {
                                        isSigningIn = false
                                        errorMessage = outcome.message
                                    }
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(vertical = 14.dp, horizontal = 16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("google_sign_in_button")
                    ) {
                        if (isSigningIn) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = bi("Signing in with Google...", "Google से साइन इन हो रहा है..."),
                                style = MaterialTheme.typography.titleSmall
                            )
                        } else {
                            Surface(
                                shape = CircleShape,
                                color = Color.White,
                                modifier = Modifier.size(24.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "G",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF0F3D91)
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = when (selectedPortal) {
                                    StaffRole.ADMIN -> bi("Sign in with Gmail (Admin)", "Gmail से साइन इन (एडमिन)")
                                    StaffRole.DELIVERY_BOY -> bi("Sign in with Gmail (Delivery Boy)", "Gmail से साइन इन (डिलीवरी बॉय)")
                                    StaffRole.EMPLOYEE -> bi("Sign in with Gmail (Employee)", "Gmail से साइन इन (कर्मचारी)")
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Text(
                        text = bi(
                            "Your Admin, Employee, or Delivery Boy role is automatically verified from BD Enterprises Indore's secure staff directory.",
                            "आपकी एडमिन, कर्मचारी या डिलीवरी बॉय भूमिका BD Enterprises इंदौर की सुरक्षित स्टाफ डायरेक्टरी से स्वतः सत्यापित होती है।"
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun RoleTabButton(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(11.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(vertical = 11.dp, horizontal = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
fun AccessPendingScreen(
    email: String,
    reason: String,
    isRefreshing: Boolean,
    onRetry: () -> Unit,
    onSignOut: () -> Unit
) {
    val semantic = LocalBdEntColors.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                LanguageSwitcherPill(onDarkBackground = false)
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(semantic.warningContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LockClock,
                            contentDescription = null,
                            tint = semantic.warning,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Text(
                        text = bi("Staff Access Required", "स्टाफ एक्सेस आवश्यक है"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    if (email.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            Text(
                                text = email,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Text(
                        text = reason,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    Button(
                        enabled = !isRefreshing,
                        onClick = onRetry,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("refresh_access_button")
                    ) {
                        if (isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(bi("Checking Access...", "एक्सेस जाँच रहे हैं..."))
                        } else {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(bi("Refresh Access", "एक्सेस रिफ्रेश करें"))
                        }
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pending_sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(bi("Switch Gmail / Sign Out", "Gmail बदलें / साइन आउट"))
                    }
                }
            }
        }
    }
}
