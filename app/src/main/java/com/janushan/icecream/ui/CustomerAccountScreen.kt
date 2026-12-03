@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.janushan.icecream.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.janushan.icecream.BuildConfig
import com.janushan.icecream.R
import com.janushan.icecream.ui.theme.Cream
import com.janushan.icecream.ui.theme.Gold
import com.janushan.icecream.ui.theme.Ink
import com.janushan.icecream.ui.theme.MilkSoft
import com.janushan.icecream.ui.theme.MidnightNavy
import com.janushan.icecream.ui.theme.RoyalBlue
import com.janushan.icecream.ui.theme.TextSecondary
import com.janushan.icecream.ui.theme.White
import com.janushan.icecream.ui.components.JanushanLogo

private enum class AccountMode { SIGN_IN, CREATE }

@Composable
fun CustomerAccountScreen(
    state: AppUiState,
    vm: AppViewModel,
    onBack: () -> Unit
) {
    var mode by rememberSaveable { mutableStateOf(AccountMode.SIGN_IN) }
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf(state.customerEmail) }
    var password by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var success by remember { mutableStateOf<String?>(null) }

    if (!state.customerIsAnonymous && state.customerUid != null) {
        AccountSignedInView(state, vm, onBack)
        return
    }

    val transition = rememberInfiniteTransition(label = "account-mascot")
    val mascotOffset by transition.animateFloat(
        initialValue = 0f,
        targetValue = -5f,
        animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "mascot-offset"
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Your JIC account", fontWeight = FontWeight.Black) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") } }
            )
        },
        containerColor = Color(0xFFF6F8FC)
    ) { pad ->
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(pad).padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(30.dp))
                    .background(Brush.linearGradient(listOf(MidnightNavy, RoyalBlue)))
            ) {
                Column(Modifier.align(Alignment.CenterStart).padding(start = 18.dp, end = 135.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("KEEP YOUR JIC WORLD", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 1.4.sp)
                    Text("Your favourites. Your orders. Your ScoopPoints.", color = White, fontSize = 19.sp, fontWeight = FontWeight.Black, lineHeight = 23.sp)
                    Text("Sign in once and keep everything together.", color = White.copy(alpha = .78f), fontSize = 10.sp, lineHeight = 14.sp)
                }
                Image(
                    painter = painterResource(R.drawable.janu_peeking),
                    contentDescription = "JANU mascot",
                    modifier = Modifier.align(Alignment.BottomEnd).offset(y = mascotOffset.dp).size(145.dp),
                    contentScale = ContentScale.Fit
                )
            }

            Surface(color = Cream, shape = RoundedCornerShape(18.dp)) {
                Row(Modifier.fillMaxWidth().padding(5.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    FilterChip(
                        selected = mode == AccountMode.SIGN_IN,
                        onClick = { mode = AccountMode.SIGN_IN; message = null; success = null },
                        label = { Text("Sign in", fontWeight = FontWeight.Black) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = mode == AccountMode.CREATE,
                        onClick = { mode = AccountMode.CREATE; message = null; success = null },
                        label = { Text("Create account", fontWeight = FontWeight.Black) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (!BuildConfig.USE_FIREBASE) {
                Surface(color = Color(0xFFFFF4D7), shape = RoundedCornerShape(18.dp)) {
                    Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Info, null, tint = Ink)
                        Spacer(Modifier.width(8.dp))
                        Text("Demo mode is active. Customer accounts become available after Firebase is connected.", color = Ink, fontSize = 10.sp, lineHeight = 14.sp)
                    }
                }
            }

            Surface(color = White, shape = RoundedCornerShape(26.dp), shadowElevation = 5.dp) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    Text(
                        if (mode == AccountMode.SIGN_IN) "Welcome back" else "Make your guest account permanent",
                        color = Ink,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        if (mode == AccountMode.SIGN_IN) "Use your email and password to continue where you left off." else "Your current guest session can be upgraded without losing the same account ID, orders or rewards.",
                        color = TextSecondary,
                        fontSize = 10.sp,
                        lineHeight = 15.sp
                    )

                    AnimatedVisibility(mode == AccountMode.CREATE, enter = fadeIn() + scaleIn()) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it.take(60) },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Your name") },
                            leadingIcon = { Icon(Icons.Default.PersonOutline, null) },
                            singleLine = true
                        )
                    }
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it.take(120) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Email address") },
                        leadingIcon = { Icon(Icons.Default.Email, null) },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Email),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it.take(128) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Password") },
                        leadingIcon = { Icon(Icons.Default.Lock, null) },
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility, contentDescription = if (showPassword) "Hide password" else "Show password")
                            }
                        },
                        singleLine = true
                    )

                    if (mode == AccountMode.SIGN_IN) {
                        TextButton(
                            onClick = {
                                message = null
                                success = null
                                busy = true
                                vm.sendCustomerPasswordReset(email) { result ->
                                    busy = false
                                    result.onSuccess { success = "If an account exists for this email, reset instructions have been sent." }
                                        .onFailure { message = it.message ?: "Unable to send reset instructions." }
                                }
                            },
                            enabled = !busy && BuildConfig.USE_FIREBASE && email.isNotBlank(),
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("Forgot password?", color = RoyalBlue, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                        }
                    }

                    message?.let { Text(it, color = Color(0xFFD92842), fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    success?.let { Text(it, color = Color(0xFF168A4C), fontSize = 11.sp, fontWeight = FontWeight.Bold) }

                    Button(
                        onClick = {
                            busy = true
                            message = null
                            success = null
                            val callback: (Result<Unit>) -> Unit = { result ->
                                busy = false
                                result.onSuccess {
                                    success = if (mode == AccountMode.CREATE) "Account created. Your JIC history stays with you." else "Welcome back to JIC."
                                }.onFailure { message = it.message ?: "Authentication failed." }
                            }
                            if (mode == AccountMode.CREATE) vm.createCustomerAccount(name, email, password, callback)
                            else vm.signInCustomer(email, password, callback)
                        },
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        enabled = !busy && BuildConfig.USE_FIREBASE,
                        shape = RoundedCornerShape(17.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue, contentColor = White)
                    ) {
                        Icon(if (mode == AccountMode.CREATE) Icons.Default.PersonAdd else Icons.Default.Login, null)
                        Spacer(Modifier.width(7.dp))
                        Text(if (busy) "Securing your account…" else if (mode == AccountMode.CREATE) "Create securely" else "Sign in securely", fontWeight = FontWeight.Black)
                    }
                }
            }

            Surface(color = MilkSoft, shape = RoundedCornerShape(20.dp)) {
                Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Default.VerifiedUser, null, tint = RoyalBlue, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(9.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Why create an account?", color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Black)
                        Spacer(Modifier.height(4.dp))
                        Text("Keep orders and rewards tied to one identity, switch devices more safely, and make reordering faster.", color = TextSecondary, fontSize = 10.sp, lineHeight = 15.sp)
                    }
                }
            }

            TextButton(onClick = onBack, enabled = !busy) {
                Icon(Icons.Default.ArrowBack, null, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(5.dp)); Text("Continue as guest")
            }
            Text(
                "JIC • Janushan Ice Cream • A Scoop of Happiness",
                color = TextSecondary.copy(alpha = .78f),
                fontSize = 8.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun AccountSignedInView(state: AppUiState, vm: AppViewModel, onBack: () -> Unit) {
    var name by rememberSaveable(state.customerDisplayName) { mutableStateOf(state.customerDisplayName) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Account", fontWeight = FontWeight.Black) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") } }
            )
        },
        containerColor = Color(0xFFF6F8FC)
    ) { pad ->
        Column(Modifier.fillMaxSize().padding(pad).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Surface(color = White, shape = RoundedCornerShape(28.dp), shadowElevation = 5.dp) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        JanushanLogo(Modifier.size(100.dp), "")
                    }
                    Surface(color = Color(0xFFE7F7ED), shape = RoundedCornerShape(50.dp), modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF168A4C), modifier = Modifier.size(14.dp)); Spacer(Modifier.width(5.dp)); Text("ACCOUNT CONNECTED", color = Color(0xFF168A4C), fontSize = 8.sp, fontWeight = FontWeight.Black)
                        }
                    }
                    Text(state.customerEmail, color = TextSecondary, fontSize = 11.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                    OutlinedTextField(name, { name = it.take(60) }, modifier = Modifier.fillMaxWidth(), label = { Text("Name") }, leadingIcon = { Icon(Icons.Default.Person, null) }, singleLine = true)
                    message?.let { Text(it, color = RoyalBlue, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    Button(
                        onClick = { busy = true; message = null; vm.updateCustomerName(name) { result -> busy = false; message = result.fold({ "Profile updated." }, { it.message ?: "Unable to update profile." }) } },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue, contentColor = White)
                    ) { Text(if (busy) "Saving…" else "Save changes", fontWeight = FontWeight.Black) }
                }
            }
            Surface(color = Color(0xFFFFF4D7), shape = RoundedCornerShape(20.dp)) {
                Row(Modifier.padding(13.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Default.Lightbulb, null, tint = Ink); Spacer(Modifier.width(8.dp)); Text("Your guest session was upgraded rather than replaced, so your existing JIC identity remains connected.", color = Ink, fontSize = 10.sp, lineHeight = 14.sp)
                }
            }
            Spacer(Modifier.weight(1f))
            OutlinedButton(onClick = { vm.signOutCustomer { onBack() } }, enabled = !busy, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Icon(Icons.Default.Logout, null); Spacer(Modifier.width(6.dp)); Text("Sign out", fontWeight = FontWeight.Black)
            }
        }
    }
}
