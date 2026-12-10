@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.janushan.icecream.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar
import com.janushan.icecream.core.location.LocationHelper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import kotlinx.coroutines.launch
import com.janushan.icecream.BuildConfig
import com.janushan.icecream.R
import coil3.compose.AsyncImage
import com.janushan.icecream.domain.model.*
import com.janushan.icecream.domain.pricing.CartPricing
import com.janushan.icecream.domain.pricing.PromotionPricing
import com.janushan.icecream.ui.components.*
import com.janushan.icecream.ui.theme.*
import com.janushan.icecream.domain.analytics.calculateBusinessSnapshot
import com.janushan.icecream.ui.admin.AdminBusinessDashboard
import com.janushan.icecream.ui.checkout.buildScheduleSlots

private data class Tab(
    val route: String,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

private fun isPromotionCurrentlyActive(promo: Promotion, now: Long = System.currentTimeMillis()): Boolean =
    promo.active && now >= promo.startsAt && now <= promo.endsAt

private fun promotionCountdown(endsAt: Long, now: Long = System.currentTimeMillis()): String {
    if (endsAt == Long.MAX_VALUE) return "Ongoing"
    val remaining = endsAt - now
    if (remaining <= 0L) return "Ended"
    val totalMinutes = remaining / 60_000L
    val days = totalMinutes / (60L * 24L)
    val hours = (totalMinutes % (60L * 24L)) / 60L
    val minutes = totalMinutes % 60L
    return when {
        days > 0 -> "Ends in ${days}d ${hours}h"
        hours > 0 -> "Ends in ${hours}h ${minutes}m"
        else -> "Ends in ${minutes.coerceAtLeast(1)}m"
    }
}

private fun persistPickedImage(context: android.content.Context, uri: Uri, prefix: String): String {
    return runCatching {
        val dir = File(context.filesDir, "branding_uploads").apply { mkdirs() }
        val safePrefix = prefix.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val extension = when (context.contentResolver.getType(uri)?.lowercase()) {
            "image/png" -> "png"
            "image/webp" -> "webp"
            else -> "jpg"
        }
        val file = File(dir, "${safePrefix}_${System.currentTimeMillis()}.$extension")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(file).use { output -> input.copyTo(output) }
        } ?: return uri.toString()
        Uri.fromFile(file).toString()
    }.getOrElse { uri.toString() }
}

private fun formatPromotionWindow(promo: Promotion): String {
    val fmt = java.text.SimpleDateFormat("d MMM • h:mm a", java.util.Locale.getDefault())
    val start = if (promo.startsAt > 0L) fmt.format(java.util.Date(promo.startsAt)) else "Now"
    val end = if (promo.endsAt == Long.MAX_VALUE) "No expiry" else fmt.format(java.util.Date(promo.endsAt))
    return "$start → $end"
}

@Composable
fun JanushanApp(startRoute: String? = null, vm: AppViewModel = viewModel()) {

    var showSplash by remember { mutableStateOf(true) }
    val view = LocalView.current
    SideEffect {
        (view.context as? Activity)?.window?.let { window ->
            WindowInsetsControllerCompat(window, view).isAppearanceLightStatusBars = !showSplash
        }
    }

    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(1050)
        showSplash = false
    }

    val state by vm.state.collectAsStateWithLifecycle()

    if (showSplash) {
        SplashScreen(state.settings)
        return
    }

    val nav = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(startRoute) {
        val safeRoute = startRoute?.trim()?.takeIf { route ->
            route == "home" || route == "explore" || route == "offers" || route == "rewards" || route == "orders" ||
                route == "profile" || route.startsWith("order/") || route.startsWith("product/")
        }
        if (safeRoute != null) {
            kotlinx.coroutines.delay(950)
            runCatching {
                nav.navigate(safeRoute) { launchSingleTop = true }
            }
        }
    }

    LaunchedEffect(Unit) {
        vm.events.collect { message ->
            snackbarHostState.showSnackbar(
                message = message,
                withDismissAction = true,
                duration = SnackbarDuration.Short
            )
        }
    }

    // The primary navigation now includes the retention loop: Home → Menu → Rewards → Orders → Profile.
    val tabs = listOf(
        Tab("home", "Home", Icons.Default.Home),
        Tab("explore", "Menu", Icons.Default.Icecream),
        Tab("rewards", "Rewards", Icons.Default.Stars),
        Tab("orders", "Orders", Icons.Default.ReceiptLong),
        Tab("profile", "Profile", Icons.Default.Person)
    )

    val current =
        nav.currentBackStackEntryAsState().value?.destination?.route

    // Re-evaluate the preview schedule while any screen is open, not only on Home.
    var festivalNow by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            kotlinx.coroutines.delay(60_000)
            festivalNow = System.currentTimeMillis()
        }
    }
    val activeFestival = when {
        BuildConfig.USE_ERP_API_PREVIEW && !BuildConfig.USE_FIREBASE ->
            state.festivalPublication?.takeIf { it.expiresAtMillis > festivalNow }?.theme
        !BuildConfig.USE_FIREBASE -> activeDemoFestival(state.settings, festivalNow)
        else -> null
    }
    val festival = festivalPalette(activeFestival)

    CompositionLocalProvider(LocalFestivalTheme provides activeFestival) {
    Scaffold(
        containerColor = festival?.pageBottom ?: Color(0xFFF6F8FC),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {

            if (current in tabs.map { it.route }) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    color = Color.Transparent,
                    shadowElevation = 0.dp
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = White,
                        shape = RoundedCornerShape(24.dp),
                        shadowElevation = 16.dp
                    ) {
                        NavigationBar(
                            containerColor = White,
                            tonalElevation = 0.dp
                        ) {
                            tabs.forEach { tab ->
                                val selected = current == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        nav.navigate(tab.route) {
                                            launchSingleTop = true
                                            popUpTo("home") { saveState = true }
                                            restoreState = true
                                        }
                                    },
                                    icon = { Icon(tab.icon, contentDescription = null) },
                                    label = { Text(tab.label, maxLines = 1) },
                                    alwaysShowLabel = true,
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = festival?.accent ?: RoyalBlue,
                                        selectedTextColor = festival?.accent ?: RoyalBlue,
                                        indicatorColor = festival?.indicator ?: MilkSoft,
                                        unselectedIconColor = MidnightNavy.copy(alpha = .72f),
                                        unselectedTextColor = MidnightNavy.copy(alpha = .72f)
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->

        NavHost(
            navController = nav,
            startDestination = "home",
            modifier = Modifier.padding(padding)
        ) {

            composable("home") {
                V8HomeScreen(
                    state,
                    vm,
                    { id ->
                        nav.navigate("product/$id")
                    },
                    {
                        nav.navigate("cart")
                    },
                    {
                        nav.navigate("explore") {
                            launchSingleTop = true
                        }
                    },
                    {
                        nav.navigate("offers") {
                            launchSingleTop = true
                        }
                    },
                    {
                        nav.navigate("rewards") {
                            launchSingleTop = true
                        }
                    },
                    { flavour ->
                        vm.search(flavour)
                        nav.navigate("explore") {
                            launchSingleTop = true
                        }
                    },
                    { id -> nav.navigate("order/$id") }
                )
            }

            composable("explore") {
                ExploreScreen(
                    state,
                    vm
                ) { id ->
                    nav.navigate("product/$id")
                }
            }

            composable("offers") {
                OffersScreen(
                    state = state,
                    vm = vm,
                    onBack = { nav.popBackStack() },
                    onProduct = { id -> nav.navigate("product/$id") }
                )
            }

            composable("rewards") {
                V8RewardsScreen(
                    state = state,
                    onExplore = { nav.navigate("explore") { launchSingleTop = true } }
                )
            }

            composable("orders") {
                V8OrdersScreen(
                    state = state,
                    onOrder = { id -> nav.navigate("order/$id") }
                )
            }

            composable("profile") {
                V8ProfileScreen(
                    state = state,
                    vm = vm,
                    onFavourites = { nav.navigate("favourites") },
                    onAdmin = { nav.navigate(if (state.isAdmin || !BuildConfig.USE_FIREBASE) "admin" else "admin-login") },
                    onAccount = { nav.navigate("account") }
                )
            }

            composable("account") {
                CustomerAccountScreen(
                    state = state,
                    vm = vm,
                    onBack = { nav.popBackStack() }
                )
            }

            composable("favourites") {
                FavouritesScreen(
                    state = state,
                    vm = vm,
                    onBack = { nav.popBackStack() },
                    onProduct = { id -> nav.navigate("product/$id") }
                )
            }

            composable("cart") {
                CartScreen(
                    state,
                    vm,
                    {
                        nav.popBackStack()
                    },
                    {
                        nav.navigate("checkout")
                    }
                )
            }

            composable("checkout") {
                CheckoutScreen(
                    state,
                    vm,
                    {
                        nav.popBackStack()
                    }
                ) { order ->
                    nav.navigate(
                        "success/${order.orderNumber}"
                    ) {
                        popUpTo("home")
                    }
                }
            }

            composable(
                "order/{id}",
                arguments = listOf(navArgument("id") { type = NavType.StringType })
            ) { entry ->
                val order = state.orders.firstOrNull {
                    it.id == entry.arguments?.getString("id")
                }
                OrderDetailScreen(
                    order = order,
                    language = state.language,
                    settings = state.settings,
                    onReorder = {
                        order?.items.orEmpty().forEach { item ->
                            state.products.firstOrNull { it.id == item.product.id }?.let { current ->
                                vm.add(current, item.quantity)
                            }
                        }
                    },
                    onBack = { nav.popBackStack() }
                )
            }

            composable(
                "success/{number}",
                arguments = listOf(
                    navArgument("number") {
                        type = NavType.StringType
                    }
                )
            ) { backStackEntry ->

                SuccessScreen(
                    settings = state.settings,
                    number = backStackEntry.arguments?.getString("number") ?: "JIC-ORDER",
                    onOrders = {
                        nav.navigate("orders") {
                            popUpTo("home")
                        }
                    },
                    onAccount = { nav.navigate("account") },
                    showCreateAccount = state.customerIsAnonymous
                )
            }

            composable(
                "product/{id}",
                arguments = listOf(
                    navArgument("id") {
                        type = NavType.StringType
                    }
                )
            ) { backStackEntry ->

                val product =
                    state.products.firstOrNull {
                        it.id ==
                                backStackEntry.arguments?.getString("id")
                    }

                ProductDetailsScreen(
                    product,
                    state.language,
                    state.favouriteIds.contains(product?.id),
                    vm
                ) {
                    nav.popBackStack()
                }
            }

            composable("admin-login") {
                AdminLoginScreen(
                    vm = vm,
                    onBack = { nav.popBackStack() },
                    onSuccess = {
                        nav.navigate("admin") {
                            popUpTo("admin-login") { inclusive = true }
                        }
                    }
                )
            }

            composable("admin") {
                AdminScreen(
                    state,
                    vm
                ) {
                    nav.popBackStack()
                }
            }
        }
    }
    }
}

@Composable
private fun SplashScreen(settings: AppSettings = AppSettings()) {
    val infinite = rememberInfiniteTransition(label = "jic-splash")
    val logoScale by infinite.animateFloat(
        initialValue = .96f,
        targetValue = 1.03f,
        animationSpec = infiniteRepeatable(tween(1250, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "splash-logo"
    )
    val shimmer by infinite.animateFloat(
        initialValue = .18f,
        targetValue = .34f,
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "splash-shimmer"
    )
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(MidnightNavy, Color(0xFF00134D))))) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawCircle(Brush.radialGradient(listOf(IceBlue.copy(alpha = shimmer), Color.Transparent)), w * .48f, Offset(w * .78f, h * .20f))
            drawCircle(Brush.radialGradient(listOf(White.copy(alpha = .07f), Color.Transparent)), w * .34f, Offset(w * .18f, h * .68f))
            drawCircle(White.copy(alpha = .14f), w * .012f, Offset(w * .14f, h * .29f))
            drawCircle(White.copy(alpha = .10f), w * .018f, Offset(w * .86f, h * .56f))
            drawOval(White.copy(alpha = .055f), Offset(-w * .14f, h * .78f), androidx.compose.ui.geometry.Size(w * 1.15f, h * .16f))
        }
        Column(Modifier.align(Alignment.Center).padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(250.dp), contentAlignment = Alignment.Center) {
                JanushanLogo(Modifier.size(236.dp).scale(logoScale), settings.logoImageUrl)
            }
            Text("JANUSHAN", color = White, fontSize = 29.sp, fontWeight = FontWeight.Black, letterSpacing = 2.2.sp)
            Text("ICE CREAM", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
            Text(settings.tagline.ifBlank { "A Scoop of Happiness" }, color = White.copy(alpha = .78f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Surface(color = White.copy(alpha = .09f), shape = RoundedCornerShape(50.dp)) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.AcUnit, null, tint = IceBlue, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Serving Vavuniya since 2004", color = White, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun BrandHeroBanner(settings: AppSettings, language: String, onExplore: () -> Unit) {
    val title = when (language) {
        "ta" -> settings.heroTitleTa.ifBlank { settings.heroTitle }
        "si" -> settings.heroTitleSi.ifBlank { settings.heroTitle }
        else -> settings.heroTitle
    }
    val subtitle = when (language) {
        "ta" -> settings.heroSubtitleTa.ifBlank { settings.heroSubtitle }
        "si" -> settings.heroSubtitleSi.ifBlank { settings.heroSubtitle }
        else -> settings.heroSubtitle
    }
    val announcement = when (language) {
        "ta" -> settings.announcementTa.ifBlank { settings.announcement }
        "si" -> settings.announcementSi.ifBlank { settings.announcement }
        else -> settings.announcement
    }

    val transition = rememberInfiniteTransition(label = "heroMotion")
    val heroScale by transition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.045f,
        animationSpec = infiniteRepeatable(
            tween(5200, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "heroScale"
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(224.dp)
                .clip(RoundedCornerShape(30.dp))
        ) {
            if (settings.bannerImageUrl.isBlank()) {
                Image(
                    painter = painterResource(com.janushan.icecream.R.drawable.jic_banner),
                    contentDescription = "Janushan Ice Cream promotion",
                    modifier = Modifier.fillMaxSize().scale(heroScale),
                    contentScale = ContentScale.Crop
                )
            } else {
                AsyncImage(
                    model = settings.bannerImageUrl,
                    contentDescription = "Janushan Ice Cream promotion",
                    modifier = Modifier.fillMaxSize().scale(heroScale),
                    contentScale = ContentScale.Crop
                )
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, MidnightNavy.copy(alpha = .82f))
                        )
                    )
            )
            Column(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(18.dp)
                    .fillMaxWidth(.82f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("JANUSHAN • SIGNATURE COLLECTION", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Black)
                Text(title, fontSize = 26.sp, fontWeight = FontWeight.Black, lineHeight = 29.sp)
                Text(subtitle, color = White.copy(alpha = .9f), fontSize = 12.sp, maxLines = 2)
                Spacer(Modifier.height(7.dp))
                FilledTonalButton(
                    onClick = onExplore,
                    shape = RoundedCornerShape(13.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = White, contentColor = MidnightNavy),
                    contentPadding = PaddingValues(horizontal = 13.dp, vertical = 7.dp)
                ) {
                    Icon(Icons.Default.ShoppingBag, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text("Shop now", fontWeight = FontWeight.Black, fontSize = 11.sp)
                }
            }
        }
        if (announcement.isNotBlank()) {
            Surface(
                color = Gold.copy(alpha = .12f),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Campaign, null, tint = Gold, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(announcement, color = White, fontSize = 11.sp, maxLines = 2)
                }
            }
        }
    }
}

@Composable
private fun JicMascot(
    imageUrl: String,
    fallbackRes: Int,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    if (imageUrl.isBlank()) {
        Image(
            painter = painterResource(fallbackRes),
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = ContentScale.Fit
        )
    } else {
        AsyncImage(
            model = imageUrl,
            contentDescription = contentDescription,
            modifier = modifier,
            contentScale = ContentScale.Fit
        )
    }
}

@Composable
private fun DemoBanner() {

    if (!BuildConfig.USE_FIREBASE) {

        Surface(
            color = Gold.copy(alpha = .13f),
            shape = RoundedCornerShape(14.dp)
        ) {

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {

                Icon(
                    Icons.Default.Science,
                    null,
                    tint = Gold
                )

                Spacer(
                    Modifier.width(8.dp)
                )

                Text(
                    "Demo Mode • Your changes are saved on this device",
                    color = Gold,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun MilkSplash(
    modifier: Modifier = Modifier
) {

    val transition =
        rememberInfiniteTransition(
            label = "milk"
        )

    val pulse by transition.animateFloat(
        0f,
        1f,
        infiniteRepeatable(
            tween(
                2600,
                easing = FastOutSlowInEasing
            ),
            RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Canvas(modifier) {

        val w = size.width
        val h = size.height

        drawCircle(
            color = Milk.copy(alpha = .22f * (1f - pulse)),
            radius = w * (.18f + .28f * pulse),
            center = Offset(
                w * .82f,
                h * .10f
            )
        )

        drawCircle(
            color = Milk.copy(alpha = .13f),
            radius = w * (.14f + .11f * (1f - pulse)),
            center = Offset(
                w * .15f,
                h * .80f
            )
        )

        drawCircle(
            color = Milk.copy(alpha = .14f * pulse),
            radius = w * (.25f + .24f * pulse),
            center = Offset(w * .50f, h * .52f),
            style = Stroke(width = 3f)
        )

        val droplets = listOf(
            Offset(.73f, .20f),
            Offset(.86f, .27f),
            Offset(.67f, .34f),
            Offset(.91f, .42f),
            Offset(.56f, .18f),
            Offset(.30f, .72f),
            Offset(.18f, .62f)
        )

        droplets.forEachIndexed { index, point ->

            val radius =
                (4f + index * 1.5f) *
                        (0.75f + 0.25f * pulse)

            drawCircle(
                color = Milk.copy(alpha = .75f),
                radius = radius,
                center = Offset(
                    w * (point.x + 0.018f * pulse * kotlin.math.sin(index.toFloat())),
                    h * (point.y - 0.035f * pulse * kotlin.math.cos(index.toFloat()))
                )
            )
        }

        val y =
            h * (.53f + .035f * pulse)

        drawOval(
            color = Milk.copy(alpha = .18f),
            topLeft = Offset(
                -w * .05f,
                y
            ),
            size = androidx.compose.ui.geometry.Size(
                w * .72f,
                h * .12f
            )
        )

        drawCircle(
            color = Milk.copy(alpha = .9f),
            radius = w * .018f,
            center = Offset(
                w * .64f,
                y + h * .02f
            )
        )

        drawCircle(
            color = Milk.copy(alpha = .75f),
            radius = w * .012f,
            center = Offset(
                w * .70f,
                y - h * .08f
            )
        )

        drawCircle(
            color = Milk.copy(alpha = .65f),
            radius = w * .009f,
            center = Offset(
                w * .76f,
                y + h * .10f
            )
        )
    }
}

private fun settingsHeroTitle(settings: AppSettings, language: String): String = when (language) {
    "ta" -> settings.heroTitleTa.ifBlank { settings.heroTitle }
    "si" -> settings.heroTitleSi.ifBlank { settings.heroTitle }
    else -> settings.heroTitle
}

private fun settingsHeroSubtitle(settings: AppSettings, language: String): String = when (language) {
    "ta" -> settings.heroSubtitleTa.ifBlank { settings.heroSubtitle }
    "si" -> settings.heroSubtitleSi.ifBlank { settings.heroSubtitle }
    else -> settings.heroSubtitle
}

@Composable
fun HomeScreen(
    state: AppUiState,
    vm: AppViewModel,
    onProduct: (String) -> Unit,
    onCart: () -> Unit,
    onExplore: () -> Unit,
    onRewards: () -> Unit,
    onFlavour: (String) -> Unit
) {
    val context = LocalContext.current
    val featured = (state.products.firstOrNull { it.featured } ?: state.products.firstOrNull())?.localized(state.language)
    val popularProducts = state.products.filter { it.popular && (it.isPurchasable || it.previewOnly) }.sortedBy { it.displayOrder }
    val latestOrder = state.orders.firstOrNull()
    val activePromo = state.promotions.firstOrNull(::isPromotionCurrentlyActive)
    val cartCount = state.cart.sumOf { it.quantity }

    var announcementVisible by remember(state.settings.announcement, state.settings.announcementEnabled) { mutableStateOf(state.settings.announcementEnabled && state.settings.announcement.isNotBlank()) }
    LaunchedEffect(state.settings.announcement, state.settings.announcementEnabled) {
        announcementVisible = state.settings.announcementEnabled && state.settings.announcement.isNotBlank()
    }
    Box(Modifier.fillMaxSize()) {
        PremiumBackdrop(Modifier.matchParentSize())

        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    JanushanLogo(Modifier.size(60.dp), state.settings.logoImageUrl)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Welcome to", color = TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(
                            state.settings.brandName.ifBlank { "JANUSHAN ICE CREAM" },
                            fontSize = 19.sp,
                            lineHeight = 22.sp,
                            fontWeight = FontWeight.Black,
                            maxLines = 1
                        )
                        Text(
                            state.settings.tagline.ifBlank { "A Scoop of Happiness" },
                            color = Gold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Box {
                        BadgedBox(
                            badge = { if (cartCount > 0) Badge { Text(cartCount.toString()) } }
                        ) {
                            FilledTonalIconButton(
                                onClick = onCart,
                                colors = IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor = White.copy(alpha = .10f),
                                    contentColor = White
                                )
                            ) {
                                Icon(Icons.Default.ShoppingCart, contentDescription = "Open cart")
                            }
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = vm::search,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    placeholder = { Text("Search flavours, cones, cups…", color = MidnightNavy.copy(alpha = .58f), fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = RoyalBlue) },
                    trailingIcon = {
                        if (state.query.isNotBlank()) {
                            IconButton(onClick = { vm.search("") }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Gold,
                        unfocusedBorderColor = White.copy(alpha = .30f),
                        focusedContainerColor = White,
                        unfocusedContainerColor = Cream,
                        focusedTextColor = Ink,
                        unfocusedTextColor = Ink,
                        cursorColor = RoyalBlue
                    )
                )
            }

            item {
                if (!state.isOnline) {
                    Surface(color = Gold.copy(alpha = .12f), shape = RoundedCornerShape(16.dp)) {
                        Row(Modifier.fillMaxWidth().padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CloudOff, null, tint = Gold, modifier = Modifier.size(19.dp))
                            Spacer(Modifier.width(9.dp))
                            Text("Offline mode: your saved cart and favourites are still available.", color = Gold, fontSize = 11.sp)
                        }
                    }
                }
                if (!state.settings.acceptingOrders) {
                    Spacer(Modifier.height(8.dp))
                    Surface(color = BrandRed.copy(alpha = .13f), shape = RoundedCornerShape(16.dp)) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.PauseCircle, null, tint = BrandRed, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(9.dp))
                            Column {
                                Text("Ordering is temporarily paused", color = White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Text(state.settings.temporaryClosureMessage, color = TextSecondary, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }

            item {
                BrandHeroBanner(state.settings, state.language, onExplore)
            }

            item {
                SectionTitle("Order your way")
                Spacer(Modifier.height(9.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    QuickHomeAction(Icons.Default.ShoppingBag, "Pickup", "Skip the queue", onExplore, Modifier.weight(1f))
                    QuickHomeAction(Icons.Default.DeliveryDining, "Delivery", "To your door", onExplore, Modifier.weight(1f))
                    QuickHomeAction(Icons.Default.Stars, "Rewards", "ScoopPoints", onRewards, Modifier.weight(1f))
                }
            }

            item {
                Surface(
                    color = ElevatedNavy.copy(alpha = .96f),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(Gold.copy(alpha = .15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Stars, null, tint = Gold, modifier = Modifier.size(29.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("ScoopPoints", color = Gold, fontWeight = FontWeight.Black, fontSize = 13.sp)
                            Text("${state.rewards.balance} points in your wallet", color = White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(
                                if (state.rewards.balance > 0) "Keep your favourites coming back for more." else "Complete an eligible order to start building your balance.",
                                color = TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                        Icon(Icons.Default.ChevronRight, null, tint = White.copy(alpha = .7f))
                    }
                }
            }

            if (activePromo != null) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SectionTitle("Fresh from Janushan", Modifier.weight(1f))
                        Text("VIEW ALL", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Black, modifier = Modifier.clickable { onExplore() })
                    }
                    Spacer(Modifier.height(9.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(11.dp), contentPadding = PaddingValues(end = 4.dp)) {
                        items(state.promotions.filter(::isPromotionCurrentlyActive), key = { it.id }) { promo ->
                            PromotionCard(promo = promo, onClick = onExplore)
                        }
                    }
                }
            }

            item {
                SectionTitle("Choose your vibe")
                Spacer(Modifier.height(9.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(end = 4.dp)) {
                    val flavours = listOf(
                        Triple("Strawberry", "Fresh & fruity", Color(0xFFFF7097)),
                        Triple("Mango", "Sunny & tropical", Color(0xFFFFB62F)),
                        Triple("Chocolate", "Rich & smooth", Color(0xFF9B6B4F)),
                        Triple("Vanilla", "Classic creamy", Color(0xFFFFE7AF)),
                        Triple("Mix Fruit", "A little of everything", Color(0xFF69D0A3))
                    )
                    items(flavours, key = { it.first }) { (name, subtitle, accent) ->
                        FlavourCard(name, subtitle, accent) { onFlavour(name) }
                    }
                }
            }

            if (latestOrder != null) {
                item {
                    SectionTitle("Your latest scoop run")
                    Spacer(Modifier.height(9.dp))
                    Surface(color = Navy.copy(alpha = .94f), shape = RoundedCornerShape(24.dp)) {
                        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(latestOrder.orderNumber, color = Gold, fontWeight = FontWeight.Black, fontSize = 12.sp)
                                    Text(latestOrder.items.take(2).joinToString { "${it.product.name} ×${it.quantity}" }, color = White, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text("Rs. ${latestOrder.total} • ${latestOrder.status.name.replace('_', ' ')}", color = TextSecondary, fontSize = 11.sp)
                                }
                                FilledTonalButton(
                                    onClick = {
                                        latestOrder.items.forEach { vm.add(it.product, it.quantity) }
                                        onCart()
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = Gold, contentColor = Ink)
                                ) { Text("Order again", fontWeight = FontWeight.Black, fontSize = 11.sp) }
                            }
                        }
                    }
                }
            }

            if (featured != null) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SectionTitle("Signature scoop", Modifier.weight(1f))
                        Text("MORE", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Black, modifier = Modifier.clickable { onProduct(featured.id) })
                    }
                    Spacer(Modifier.height(9.dp))
                    Card(shape = RoundedCornerShape(30.dp), colors = CardDefaults.cardColors(containerColor = Navy.copy(alpha = .97f))) {
                        Column {
                            Box {
                                ProductImage(
                                    featured,
                                    Modifier.fillMaxWidth().height(228.dp).clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                                )
                                Surface(
                                    Modifier.align(Alignment.TopStart).padding(12.dp),
                                    shape = RoundedCornerShape(50.dp),
                                    color = MidnightNavy.copy(alpha = .76f)
                                ) { Text("JANUSHAN SIGNATURE", color = Gold, fontWeight = FontWeight.Black, fontSize = 9.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) }
                            }
                            Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                Text(featured.name, fontSize = 23.sp, fontWeight = FontWeight.Black)
                                Text(featured.description, color = TextSecondary, fontSize = 12.sp, lineHeight = 18.sp, maxLines = 2)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Rs. ${featured.price}", color = GoldSoft, fontSize = 21.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                                    JanushanPrimaryButton("View scoop", { onProduct(featured.id) }, modifier = Modifier.widthIn(min = 130.dp))
                                }
                            }
                        }
                    }
                }
            }

            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle("Popular right now", Modifier.weight(1f))
                    Text("BROWSE", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Black, modifier = Modifier.clickable { onExplore() })
                }
                Spacer(Modifier.height(9.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(end = 4.dp)) {
                    items(popularProducts, key = { it.id }) { product ->
                        Box(Modifier.width(210.dp)) {
                            ProductCard(
                                product.localized(state.language),
                                state.favouriteIds.contains(product.id),
                                { vm.toggleFavourite(product.id) },
                                { onProduct(product.id) },
                                { vm.add(product) }
                            )
                        }
                    }
                }
            }

            item {
                Surface(color = Navy.copy(alpha = .92f), shape = RoundedCornerShape(24.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(45.dp).clip(RoundedCornerShape(14.dp)).background(White.copy(alpha = .08f)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Storefront, null, tint = Gold, modifier = Modifier.size(24.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Visit our store", fontWeight = FontWeight.Black, fontSize = 16.sp)
                                Text("Nelukkulam • Vavuniya", color = TextSecondary, fontSize = 11.sp)
                            }
                        }
                        Text(state.settings.storeAddress, color = TextSecondary, fontSize = 12.sp, lineHeight = 18.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { context.safeDial(state.settings.storePhone) },
                                modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Default.Call, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(6.dp)); Text("Call store")
                            }
                            FilledTonalButton(
                                onClick = {
                                    val uri = if (state.settings.storeLatitude != 0.0 || state.settings.storeLongitude != 0.0) {
                                        Uri.parse("geo:${state.settings.storeLatitude},${state.settings.storeLongitude}?q=${Uri.encode(state.settings.storeAddress)}")
                                    } else {
                                        Uri.parse("geo:0,0?q=${Uri.encode(state.settings.storeAddress)}")
                                    }
                                    context.safeLaunchIntent(Intent(Intent.ACTION_VIEW, uri), message = "Maps is not available on this phone.")
                                },
                                modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(containerColor = Gold, contentColor = Ink)
                            ) {
                                Icon(Icons.Default.Navigation, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(6.dp)); Text("Directions", fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    TrustPill(Icons.Default.Lock, "Secure checkout")
                    TrustPill(Icons.Default.LocalShipping, "Delivery options")
                    TrustPill(Icons.Default.Favorite, "Made with care")
                }
            }

            item {
                Spacer(Modifier.height(2.dp))
                Text("Janushan Ice Cream • Since 2004 • Vavuniya, Sri Lanka", color = TextSecondary.copy(alpha = .70f), fontSize = 10.sp, modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }

        if (cartCount > 0) {
            MiniCartBar(
                count = cartCount,
                total = CartPricing.total(state.cart, FulfilmentType.PICKUP, 0),
                onClick = onCart,
                modifier = Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
            )
        }
    }
}

@Composable
private fun PremiumBackdrop(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "premiumBackdrop")
    val drift by transition.animateFloat(
        initialValue = -0.03f,
        targetValue = 0.03f,
        animationSpec = infiniteRepeatable(tween(4200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "backdropDrift"
    )
    Canvas(modifier.background(MidnightNavy)) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(Color(0xFF001B5E), Color(0xFF000E3B), Color(0xFF000824))))
        drawCircle(Brush.radialGradient(listOf(RoyalBlue.copy(alpha = .30f), Color.Transparent)), w * .47f, Offset(w * .93f, h * (.10f + drift)))
        drawCircle(Brush.radialGradient(listOf(IceBlue.copy(alpha = .09f), Color.Transparent)), w * .34f, Offset(w * .05f, h * .55f))
        drawCircle(Brush.radialGradient(listOf(White.copy(alpha = .06f), Color.Transparent)), w * .30f, Offset(w * .62f, h * .83f))
        val bubbles = listOf(.12f to .18f, .90f to .31f, .20f to .72f, .78f to .64f, .53f to .46f)
        bubbles.forEachIndexed { i, (x, y) ->
            val r = w * (0.018f + i * .006f)
            drawCircle(Milk.copy(alpha = .055f), r, Offset(w * x, h * y + h * drift * (1f + i * .08f)))
        }
        drawArc(
            color = Milk.copy(alpha = .055f),
            startAngle = 202f,
            sweepAngle = 74f,
            useCenter = false,
            topLeft = Offset(-w * .20f, h * .35f),
            size = androidx.compose.ui.geometry.Size(w * .88f, h * .30f),
            style = Stroke(width = w * .008f)
        )
        drawArc(
            color = Milk.copy(alpha = .035f),
            startAngle = 196f,
            sweepAngle = 58f,
            useCenter = false,
            topLeft = Offset(w * .25f, h * .68f),
            size = androidx.compose.ui.geometry.Size(w * .92f, h * .25f),
            style = Stroke(width = w * .005f)
        )
    }
}


@Composable
fun MiniCartBar(count: Int, total: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick),
        color = White,
        shape = RoundedCornerShape(19.dp),
        shadowElevation = 12.dp,
        tonalElevation = 8.dp
    ) {
        Row(Modifier.padding(horizontal = 13.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(RoyalBlue), contentAlignment = Alignment.Center) {
                Text(count.toString(), color = White, fontWeight = FontWeight.Black, fontSize = 13.sp)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Your cart", color = Ink, fontWeight = FontWeight.Black, fontSize = 12.sp)
                Text("Rs. $total • ready when you are", color = Ink.copy(alpha = .62f), fontSize = 10.sp)
            }
            Text("VIEW CART", color = RoyalBlue, fontWeight = FontWeight.Black, fontSize = 10.sp)
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Default.ArrowForward, null, tint = RoyalBlue, modifier = Modifier.size(17.dp))
        }
    }
}

@Composable
private fun QuickHomeAction(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(modifier = modifier.clickable(onClick = onClick), color = Navy.copy(alpha = .88f), shape = RoundedCornerShape(19.dp)) {
        Column(Modifier.padding(vertical = 12.dp, horizontal = 9.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(38.dp).clip(CircleShape).background(Gold.copy(alpha = .13f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Gold, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(7.dp))
            Text(title, color = White, fontWeight = FontWeight.Black, fontSize = 12.sp)
            Text(subtitle, color = TextSecondary, fontSize = 9.sp, maxLines = 1)
        }
    }
}

@Composable
private fun PromotionCard(promo: Promotion, onClick: () -> Unit) {
    Surface(Modifier.width(285.dp).height(158.dp).clickable(onClick = onClick), color = Color(0xFF102C82).copy(alpha = .95f), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = BrandRed.copy(alpha = .16f), shape = RoundedCornerShape(12.dp)) {
                    Icon(Icons.Default.LocalOffer, null, tint = BrandRed, modifier = Modifier.padding(8.dp).size(18.dp))
                }
                Spacer(Modifier.width(9.dp))
                Text("LIMITED-TIME", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Black)
            }
            Text(promo.title, color = White, fontWeight = FontWeight.Black, fontSize = 16.sp, maxLines = 2)
            Text(promo.description.ifBlank { "A sweet saving from Janushan." }, color = White.copy(alpha = .72f), fontSize = 11.sp, lineHeight = 15.sp, maxLines = 2, modifier = Modifier.heightIn(min = 30.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (promo.percentage > 0) "${promo.percentage}% OFF" else "SPECIAL OFFER", color = GoldSoft, fontWeight = FontWeight.Black, fontSize = 12.sp)
                    Text(promotionCountdown(promo.endsAt), color = White.copy(alpha = .78f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
                Icon(Icons.Default.ArrowForward, null, tint = White.copy(alpha = .82f), modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun FlavourCard(name: String, subtitle: String, accent: Color, onClick: () -> Unit) {
    Surface(Modifier.width(156.dp).clickable(onClick = onClick), color = Navy.copy(alpha = .92f), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.fillMaxWidth().height(62.dp).clip(RoundedCornerShape(16.dp)).background(accent.copy(alpha = .15f))) {
                Canvas(Modifier.fillMaxSize()) {
                    drawCircle(accent.copy(alpha = .80f), size.minDimension * .16f, Offset(size.width * .77f, size.height * .30f))
                    drawCircle(White.copy(alpha = .30f), size.minDimension * .08f, Offset(size.width * .30f, size.height * .55f))
                    drawCircle(accent.copy(alpha = .35f), size.minDimension * .22f, Offset(size.width * .42f, size.height * .72f))
                }
                Icon(Icons.Default.Icecream, null, tint = White, modifier = Modifier.align(Alignment.Center).size(28.dp))
            }
            Text(name, color = White, fontWeight = FontWeight.Black, fontSize = 13.sp)
            Text(subtitle, color = TextSecondary, fontSize = 10.sp, maxLines = 1)
        }
    }
}

@Composable
private fun RowScope.TrustPill(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Surface(modifier = Modifier.weight(1f), color = White.copy(alpha = .055f), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(vertical = 10.dp, horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, tint = Gold, modifier = Modifier.size(18.dp))
            Spacer(Modifier.height(5.dp))
            Text(text, color = TextSecondary, fontSize = 8.sp, fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 2)
        }
    }
}

@Composable
fun RewardsScreen(
    state: AppUiState,
    onExplore: () -> Unit
) {
    val progress = (state.rewards.balance.coerceAtMost(200) / 200f).coerceIn(0f, 1f)
    Box(Modifier.fillMaxSize()) {
        PremiumBackdrop(Modifier.matchParentSize())
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text("ScoopPoints", fontSize = 30.sp, fontWeight = FontWeight.Black)
                Text("Your loyalty, turned into sweeter moments.", color = TextSecondary, fontSize = 13.sp)
            }
            item {
                Surface(
                    color = Color(0xFF0A3AA0).copy(alpha = .96f),
                    shape = RoundedCornerShape(30.dp)
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("CURRENT BALANCE", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 1.4.sp)
                                Text(state.rewards.balance.toString(), color = White, fontSize = 42.sp, fontWeight = FontWeight.Black)
                                Text("points", color = TextSecondary, fontSize = 12.sp)
                            }
                            Box(Modifier.size(72.dp).clip(CircleShape).background(White.copy(alpha = .09f)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Stars, null, tint = Gold, modifier = Modifier.size(38.dp))
                            }
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(50.dp)),
                            color = Gold,
                            trackColor = White.copy(alpha = .10f)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${200 - state.rewards.balance.coerceAtMost(200)} points to the next milestone", color = White, fontSize = 11.sp, modifier = Modifier.weight(1f))
                            Text("200", color = Gold, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    RewardMetric("Lifetime earned", state.rewards.lifetimeEarned)
                    RewardMetric("Redeemed", state.rewards.lifetimeRedeemed)
                }
            }
            item {
                SectionTitle("Make the app worth keeping")
                Spacer(Modifier.height(9.dp))
                FeatureRewardCard(Icons.Default.LocalOffer, "Members-only deals", "Promotions can be surfaced here so regular customers see reasons to return.")
                Spacer(Modifier.height(9.dp))
                FeatureRewardCard(Icons.Default.Cake, "Birthday sweetness", "Reserve this space for birthday rewards when customer profiles are connected.")
                Spacer(Modifier.height(9.dp))
                FeatureRewardCard(Icons.Default.NotificationsActive, "Smart reminders", "Bring customers back with order updates and carefully timed offers instead of spam.")
            }
            item {
                JanushanPrimaryButton("Shop & keep earning", onExplore, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun RowScope.RewardMetric(label: String, value: Int) {
    Surface(Modifier.weight(1f), color = Navy.copy(alpha = .92f), shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(14.dp)) {
            Text(value.toString(), fontSize = 24.sp, fontWeight = FontWeight.Black, color = GoldSoft)
            Text(label, color = TextSecondary, fontSize = 10.sp)
        }
    }
}

@Composable
private fun FeatureRewardCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, message: String) {
    Surface(color = Navy.copy(alpha = .90f), shape = RoundedCornerShape(20.dp)) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(Gold.copy(alpha = .13f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Gold, modifier = Modifier.size(21.dp))
            }
            Spacer(Modifier.width(11.dp))
            Column {
                Text(title, fontWeight = FontWeight.Black, fontSize = 14.sp)
                Spacer(Modifier.height(3.dp))
                Text(message, color = TextSecondary, fontSize = 11.sp, lineHeight = 16.sp)
            }
        }
    }
}

@Composable
private fun RowScope.QuickStat(
    icon: String,
    text: String
) {

    Surface(
        color = ElevatedNavy,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.weight(1f)
    ) {

        Column(
            Modifier.padding(12.dp),
            horizontalAlignment =
                Alignment.CenterHorizontally
        ) {

            Text(
                icon,
                fontSize = 18.sp
            )

            Text(
                text,
                fontSize = 9.sp,
                color = TextSecondary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun ExploreScreen(
    state: AppUiState,
    vm: AppViewModel,
    onProduct: (String) -> Unit
) {
    var selectedCategory by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(state.query) { if (state.query.isNotBlank()) selectedCategory = null }

    val categories = remember(state.products) {
        listOf("All") + state.products.map { it.category.trim() }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val filtered = remember(state.products, state.query, selectedCategory) {
        state.products.filter { p ->
            val queryMatch = p.matchesCatalogueQuery(state.query)
            val categoryMatch = selectedCategory == null || selectedCategory == "All" || p.category.equals(selectedCategory, true)
            queryMatch && categoryMatch && !p.archived
        }.sortedBy { it.displayOrder }
    }

    Box(Modifier.fillMaxSize()) {
        V8Background(Modifier.matchParentSize())
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 20.dp, end = 16.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Explore the menu", color = Color(0xFF111827), fontSize = 27.sp, fontWeight = FontWeight.Black)
                    Text("Find your next favourite scoop.", color = Color(0xFF6B7280), fontSize = 12.sp)
                }
            }
            item {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = vm::search,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    placeholder = { Text("Search ice cream, flavour or category…", color = Color(0xFF6B7280), fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, null, tint = RoyalBlue) },
                    trailingIcon = { if (state.query.isNotBlank()) IconButton(onClick = { vm.search("") }) { Icon(Icons.Default.Close, "Clear search") } },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = White,
                        unfocusedContainerColor = White,
                        focusedTextColor = Color(0xFF111827),
                        unfocusedTextColor = Color(0xFF111827),
                        focusedBorderColor = Gold,
                        unfocusedBorderColor = Color(0xFFDCE5F5),
                        cursorColor = RoyalBlue
                    )
                )
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(vertical = 2.dp)) {
                    items(categories) { category ->
                        val selected = (selectedCategory ?: "All").equals(category, true)
                        FilterChip(
                            selected = selected,
                            onClick = { selectedCategory = if (category == "All") null else category },
                            label = { Text(category, fontWeight = if (selected) FontWeight.Black else FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = RoyalBlue,
                                selectedLabelColor = White,
                                containerColor = White,
                                labelColor = Color(0xFF111827)
                            )
                        )
                    }
                }
            }
            item {
                Text("${filtered.size} ${if (filtered.size == 1) "scoop" else "scoops"}", color = Color(0xFF6B7280), fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            if (filtered.isEmpty()) {
                item {
                    Surface(color = White, shape = RoundedCornerShape(26.dp), shadowElevation = 3.dp) {
                        Column(Modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("🍨", fontSize = 56.sp)
                            Spacer(Modifier.height(8.dp))
                            Text("No scoops found", color = Color(0xFF111827), fontSize = 19.sp, fontWeight = FontWeight.Black)
                            Text("Try another flavour or category.", color = Color(0xFF6B7280), fontSize = 11.sp)
                            Spacer(Modifier.height(8.dp))
                            TextButton(onClick = { vm.search(""); selectedCategory = null }) {
                                Text("Clear filters", color = RoyalBlue, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else {
                items(filtered.chunked(2), key = { row -> row.joinToString("|") { it.id } }) { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        row.forEach { product ->
                            Box(Modifier.weight(1f)) {
                                com.janushan.icecream.ui.components.ProductCard(
                                    product.localized(state.language),
                                    state.favouriteIds.contains(product.id),
                                    { vm.toggleFavourite(product.id) },
                                    { onProduct(product.id) },
                                    { if (product.flavourRequired) onProduct(product.id) else vm.add(product) }
                                )
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            item {
                Surface(color = Color(0xFFFFF7E8), shape = RoundedCornerShape(22.dp)) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.LocalShipping, null, tint = RoyalBlue, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(9.dp))
                        Column {
                            Text("Pickup & delivery", color = Color(0xFF111827), fontSize = 12.sp, fontWeight = FontWeight.Black)
                            Text("Choose your preferred fulfilment at checkout.", color = Color(0xFF6B7280), fontSize = 9.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun OffersScreen(
    state: AppUiState,
    vm: AppViewModel,
    onBack: () -> Unit,
    onProduct: (String) -> Unit
) {
    val active = state.promotions.filter(::isPromotionCurrentlyActive)
    val offerProducts = remember(active, state.products) {
        val ids = active.flatMap { it.productIds }.toSet()
        val categories = active.flatMap { it.categories }.map { it.trim().lowercase() }.toSet()
        state.products.filter { product ->
            product.isPurchasable && (
                (ids.isNotEmpty() && product.id in ids) ||
                    (categories.isNotEmpty() && product.category.lowercase() in categories) ||
                    (ids.isEmpty() && categories.isEmpty())
                )
        }.distinctBy { it.id }.sortedBy { it.displayOrder }
    }

    Scaffold(
        containerColor = Color(0xFFF6F8FC),
        topBar = {
            TopAppBar(
                title = { Text("Sweet Offers", color = Color(0xFF111827), fontWeight = FontWeight.Black) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color(0xFF111827)) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFFF6F8FC))
            )
        }
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(color = MidnightNavy, shape = RoundedCornerShape(26.dp)) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 142.dp).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("MADE FOR THIS MOMENT", color = Gold, fontSize = 9.sp, fontWeight = FontWeight.Black)
                            Text("Save a little. Enjoy a lot.", color = White, fontSize = 23.sp, fontWeight = FontWeight.Black, lineHeight = 26.sp)
                            Text("Current Janushan offers are shown here without hiding the menu.", color = White.copy(alpha = .76f), fontSize = 10.sp, lineHeight = 14.sp)
                        }
                        JicMascot(
                            state.settings.mascotOffersImageUrl,
                            R.drawable.mascot_offer,
                            "JANU offers mascot",
                            Modifier.size(124.dp)
                        )
                    }
                }
            }
            if (active.isEmpty()) {
                item {
                    Surface(color = White, shape = RoundedCornerShape(24.dp), shadowElevation = 2.dp) {
                        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Image(painterResource(R.drawable.mascot_peek), "JANU", Modifier.size(110.dp))
                            Text("No active offers right now", color = Color(0xFF111827), fontSize = 18.sp, fontWeight = FontWeight.Black)
                            Text("The regular menu is still open. Check back later for a fresh deal.", color = TextSecondary, fontSize = 11.sp, textAlign = TextAlign.Center)
                        }
                    }
                }
            } else {
                items(active, key = { it.id }) { promo ->
                    Surface(color = White, shape = RoundedCornerShape(22.dp), shadowElevation = 3.dp, modifier = Modifier.heightIn(min = 118.dp)) {
                        Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(color = Gold.copy(alpha = .18f), shape = CircleShape) {
                                Text("${promo.percentage}%", color = Color(0xFF7A5200), fontSize = 15.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(11.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(promo.title, color = Color(0xFF111827), fontSize = 16.sp, fontWeight = FontWeight.Black)
                                Text(promo.description.ifBlank { "A sweet saving from Janushan." }, color = TextSecondary, fontSize = 10.sp, lineHeight = 14.sp)
                                if (promo.minimumSpend > 0) Text("Minimum spend: Rs. ${promo.minimumSpend}", color = RoyalBlue, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                Text(promotionCountdown(promo.endsAt), color = BrandRed, fontSize = 9.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
                if (offerProducts.isNotEmpty()) {
                    item { Text("Products eligible for current offers", color = Color(0xFF111827), fontSize = 18.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(top = 5.dp)) }
                    items(offerProducts.chunked(2), key = { row -> row.joinToString("|") { it.id } }) { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            row.forEach { product ->
                                Box(Modifier.weight(1f)) {
                                    ProductCard(product.localized(state.language), state.favouriteIds.contains(product.id), { vm.toggleFavourite(product.id) }, { onProduct(product.id) }, { vm.add(product) })
                                }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProductDetailsScreen(
    product: Product?,
    language: String,
    fav: Boolean,
    vm: AppViewModel,
    onBack: () -> Unit
) {
    if (product == null) {
        Box(Modifier.fillMaxSize().background(Color(0xFFF6F8FC)), contentAlignment = Alignment.Center) {
            Text("Product not found", color = Color(0xFF111827), fontWeight = FontWeight.Black)
        }
        return
    }
    val display = product.localized(language)
    val maxQty = if (product.stockManaged) product.stockQuantity.coerceAtLeast(0) else 99
    var qty by remember(product.id, maxQty) { mutableIntStateOf(if (maxQty > 0) 1 else 0) }
    var flavour by remember(product.id) { mutableStateOf(product.flavourOptions.firstOrNull() ?: product.flavour) }
    val flavourReady = !product.flavourRequired || (product.flavourOptions.isNotEmpty() && flavour in product.flavourOptions)
    val favouriteScale by animateFloatAsState(if (fav) 1.12f else 1f, label = "product favourite")

    Scaffold(
        containerColor = Color(0xFFF6F8FC),
        topBar = {
            TopAppBar(
                title = { Text(display.name, color = Color(0xFF111827), fontWeight = FontWeight.Black, maxLines = 1) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color(0xFF111827)) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFFF6F8FC))
            )
        },
        bottomBar = {
            Surface(color = White, shadowElevation = 4.dp) {
                Row(Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = Color(0xFFF3F6FC), shape = RoundedCornerShape(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val quantityColors = IconButtonDefaults.iconButtonColors(contentColor = RoyalBlue, disabledContentColor = Color(0xFF9AA6BA))
                            IconButton(onClick = { if (qty > 1) qty-- }, enabled = qty > 1, colors = quantityColors) { Icon(Icons.Default.Remove, "Decrease quantity") }
                            Text(qty.toString(), color = Color(0xFF111827), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { if (qty < maxQty) qty++ }, enabled = qty < maxQty && product.isPurchasable, colors = quantityColors) { Icon(Icons.Default.Add, "Increase quantity") }
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = { vm.add(product.copy(flavour = flavour), qty) },
                        enabled = product.isPurchasable && qty > 0 && flavourReady,
                        modifier = Modifier.weight(1f).height(50.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue, disabledContainerColor = Color(0xFFDCE5F5))
                    ) {
                        Text(
                            if (!product.isPurchasable) "Unavailable" else if (!flavourReady) "Flavour unavailable" else "Add • Rs. ${product.price * qty}",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    ) { pad ->
        LazyColumn(Modifier.fillMaxSize().padding(pad), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(bottom = 22.dp)) {
            item {
                Box(Modifier.fillMaxWidth().height(265.dp).clip(RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp))) {
                    ProductImage(display, Modifier.fillMaxSize())
                    Surface(Modifier.align(Alignment.TopStart).padding(14.dp), color = White.copy(alpha = .92f), shape = RoundedCornerShape(50.dp)) {
                        Text(if (product.featured) "SIGNATURE" else if (product.popular) "POPULAR" else "JANUSHAN", color = RoyalBlue, fontSize = 8.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp))
                    }
                }
            }
            item {
                Surface(color = White, shape = RoundedCornerShape(22.dp), shadowElevation = 1.dp, modifier = Modifier.padding(horizontal = 16.dp)) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(display.name, color = Color(0xFF111827), fontSize = 26.sp, fontWeight = FontWeight.Black)
                                Text(listOf(display.flavour, display.category).filter { it.isNotBlank() }.joinToString(" • "), color = Color(0xFF6B7280), fontSize = 10.sp)
                            }
                            IconButton(onClick = { vm.toggleFavourite(product.id) }) {
                                Icon(if (fav) Icons.Default.Favorite else Icons.Default.FavoriteBorder, if (fav) "Remove from favourites" else "Add to favourites", tint = if (fav) BrandRed else RoyalBlue, modifier = Modifier.scale(favouriteScale))
                            }
                        }
                        Text("Rs. ${display.price}", color = RoyalBlue, fontSize = 24.sp, fontWeight = FontWeight.Black)
                        Surface(color = if (product.isPurchasable) Color(0xFFE7F7ED) else Color(0xFFFFE8EA), shape = RoundedCornerShape(50.dp)) {
                            Text(if (product.previewOnly) "ERP preview • confirm with JIC" else if (product.isPurchasable) "Available" else if (product.stockManaged && product.stockQuantity <= 0) "Sold out" else "Currently unavailable", color = if (product.isPurchasable) Color(0xFF168A4C) else BrandRed, fontSize = 8.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp))
                        }
                        Text(display.description.ifBlank { "A Janushan favourite made for a sweet moment." }, color = Color(0xFF4B5563), fontSize = 11.sp, lineHeight = 17.sp)
                        if (product.flavourRequired && product.flavourOptions.isEmpty()) {
                            Text("Flavour choices are unavailable. Please contact the shop.", color = BrandRed, fontSize = 12.sp)
                        }
                        if (product.flavourOptions.isNotEmpty()) {
                            Text("Choose your flavour", color = Color(0xFF111827), fontSize = 12.sp, fontWeight = FontWeight.Black)
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                product.flavourOptions.forEach { option ->
                                    FilterChip(
                                        selected = flavour == option,
                                        onClick = { flavour = option },
                                        label = { Text(option, fontWeight = FontWeight.Bold) },
                                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = RoyalBlue, selectedLabelColor = White, containerColor = Color(0xFFF6F8FC), labelColor = Color(0xFF111827))
                                    )
                                }
                            }
                        }
                        if (!product.deliveryAvailable) {
                            Surface(color = Color(0xFFFFF7E8), shape = RoundedCornerShape(15.dp)) { Text("Pickup only • Delivery is not available for this product.", color = Color(0xFF111827), fontSize = 9.sp, modifier = Modifier.padding(11.dp)) }
                        }
                    }
                }
            }
            if (product.isPurchasable) {
                item {
                    Surface(
                        color = Color(0xFF061D59),
                        contentColor = White,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    ) {
                        Column(
                            Modifier.fillMaxWidth().animateContentSize().padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(color = Color(0xFF173C85), shape = RoundedCornerShape(14.dp)) {
                                    Icon(Icons.Default.Icecream, null, tint = Gold, modifier = Modifier.padding(10.dp).size(21.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("YOUR SELECTION", color = GoldSoft, fontSize = 9.sp, fontWeight = FontWeight.Black)
                                    Text("Ready when you are", color = White, fontSize = 16.sp, fontWeight = FontWeight.Black)
                                }
                            }
                            HorizontalDivider(color = White.copy(alpha = .22f))
                            androidx.compose.animation.AnimatedContent(targetState = qty, label = "selected quantity") { selectedQty ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("$selectedQty × ${display.name}", color = White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 2)
                                        if (flavour.isNotBlank()) Text(flavour, color = White.copy(alpha = .8f), fontSize = 11.sp, maxLines = 1)
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Text("Rs. ${product.price.toLong() * selectedQty}", color = White, fontSize = 17.sp, fontWeight = FontWeight.Black)
                                }
                            }
                            Text("Pickup and delivery options are confirmed at checkout.", color = White.copy(alpha = .82f), fontSize = 10.sp, lineHeight = 15.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CartScreen(
    state: AppUiState,
    vm: AppViewModel,
    onBack: () -> Unit,
    onCheckout: () -> Unit
) {
    var showClear by rememberSaveable { mutableStateOf(false) }
    val subtotal = CartPricing.subtotal(state.cart)
    if (showClear) {
        AlertDialog(
            onDismissRequest = { showClear = false },
            title = { Text("Clear your cart?", color = Color(0xFF111827), fontWeight = FontWeight.Black) },
            text = { Text("All items currently in the cart will be removed from this device.", color = Color(0xFF4B5563)) },
            confirmButton = { TextButton(onClick = { state.cart.forEach { vm.remove(it.cartKey) }; showClear = false }) { Text("Clear", color = BrandRed, fontWeight = FontWeight.Black) } },
            dismissButton = { TextButton(onClick = { showClear = false }) { Text("Keep items", color = RoyalBlue, fontWeight = FontWeight.Black) } }
        )
    }
    Scaffold(
        containerColor = Color(0xFFF6F8FC),
        topBar = {
            TopAppBar(
                title = { Column { Text("Your Cart", color = Color(0xFF111827), fontWeight = FontWeight.Black); if (state.cart.isNotEmpty()) Text("${state.cart.sumOf { it.quantity }} ${if (state.cart.sumOf { it.quantity } == 1) "item" else "items"}", color = Color(0xFF6B7280), fontSize = 10.sp) } },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null, tint = Color(0xFF111827)) } },
                actions = { if (state.cart.isNotEmpty()) TextButton(onClick = { showClear = true }) { Text("Clear", color = BrandRed, fontWeight = FontWeight.Black) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFFF6F8FC))
            )
        },
        bottomBar = {
            if (state.cart.isNotEmpty()) {
                Surface(color = White, shadowElevation = 14.dp) {
                    Column(Modifier.navigationBarsPadding().padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row { Text("Subtotal", color = Color(0xFF6B7280), modifier = Modifier.weight(1f)); Text("Rs. $subtotal", color = Color(0xFF111827), fontSize = 18.sp, fontWeight = FontWeight.Black) }
                        Text("Delivery fee, if applicable, is calculated at checkout.", color = Color(0xFF6B7280), fontSize = 9.sp)
                        Button(onClick = onCheckout, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)) { Text("Continue to checkout", fontWeight = FontWeight.Black) }
                    }
                }
            }
        }
    ) { pad ->
        if (state.cart.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(pad)) {
                Surface(color = White, shape = RoundedCornerShape(26.dp), shadowElevation = 3.dp, modifier = Modifier.align(Alignment.Center).padding(20.dp)) {
                    Column(Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Image(painterResource(R.drawable.janu_peeking), contentDescription = "JANU", modifier = Modifier.size(140.dp), contentScale = ContentScale.Fit)
                        Text("Your cart is empty", color = Color(0xFF111827), fontSize = 19.sp, fontWeight = FontWeight.Black)
                        Text("Find your next favourite scoop.", color = Color(0xFF6B7280), fontSize = 10.sp)
                        Button(onClick = onBack, shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue)) { Text("Keep shopping", fontWeight = FontWeight.Black) }
                    }
                }
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(pad), contentPadding = PaddingValues(14.dp, 8.dp, 14.dp, 130.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Surface(color = Color(0xFFFFF7E8), shape = RoundedCornerShape(20.dp)) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AcUnit, null, tint = RoyalBlue, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(7.dp)); Text("Your scoops are saved on this device until you place the order.", color = Color(0xFF111827), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                items(state.cart, key = { it.cartKey }) { item ->
                    Surface(color = White, shape = RoundedCornerShape(22.dp), shadowElevation = 3.dp) {
                        Row(Modifier.padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
                            ProductImage(item.product, Modifier.size(86.dp).clip(RoundedCornerShape(17.dp)))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(item.product.name, color = Color(0xFF111827), fontSize = 13.sp, fontWeight = FontWeight.Black, maxLines = 1)
                                Text(item.product.flavour.ifBlank { item.product.category }, color = Color(0xFF6B7280), fontSize = 9.sp, maxLines = 1)
                                Text("Rs. ${item.product.price * item.quantity}", color = RoyalBlue, fontSize = 13.sp, fontWeight = FontWeight.Black)
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = { vm.change(item.cartKey, -1) }, modifier = Modifier.size(48.dp)) { Icon(Icons.Default.Remove, "Decrease quantity of ${item.product.name}", modifier = Modifier.size(16.dp), tint = RoyalBlue) }
                                    Text(item.quantity.toString(), color = Color(0xFF111827), fontSize = 12.sp, fontWeight = FontWeight.Black)
                                    IconButton(onClick = { vm.change(item.cartKey, 1) }, modifier = Modifier.size(48.dp)) { Icon(Icons.Default.Add, "Increase quantity of ${item.product.name}", modifier = Modifier.size(16.dp), tint = RoyalBlue) }
                                }
                                IconButton(onClick = { vm.remove(item.cartKey) }, modifier = Modifier.size(48.dp)) { Icon(Icons.Default.DeleteOutline, "Remove ${item.product.name} from cart", tint = BrandRed, modifier = Modifier.size(18.dp)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CheckoutScreen(
    state: AppUiState,
    vm: AppViewModel,
    onBack: () -> Unit,
    onSuccess: (CustomerOrder) -> Unit
) {
    val context = LocalContext.current
    val checkoutMuted = Color(0xFFE2E8F5)
    val checkoutBody = Color(0xFF18233A)
    val checkoutChipColors = FilterChipDefaults.filterChipColors(
        selectedContainerColor = Color(0xFFE9EFFF),
        selectedLabelColor = RoyalBlue,
        selectedLeadingIconColor = RoyalBlue,
        containerColor = White,
        labelColor = checkoutBody,
        iconColor = RoyalBlue,
        disabledContainerColor = Color(0xFFE9EDF5),
        disabledLabelColor = Color(0xFF7A8497)
    )
    val scope = rememberCoroutineScope()
    val deliveryBlockedByProduct = state.cart.any { !it.product.deliveryAvailable }
    val deliveryAllowed = state.settings.deliveryEnabled && !deliveryBlockedByProduct
    var fulfilment by remember(deliveryAllowed, state.settings.pickupEnabled) {
        mutableStateOf(if (state.settings.pickupEnabled) FulfilmentType.PICKUP else FulfilmentType.DELIVERY)
    }
    val pickupIconScale by animateFloatAsState(if (fulfilment == FulfilmentType.PICKUP) 1.08f else 1f, label = "pickup selection")
    val deliveryIconScale by animateFloatAsState(if (fulfilment == FulfilmentType.DELIVERY) 1.08f else 1f, label = "delivery selection")
    // Only configured methods compatible with the selected fulfilment are shown.
    val paymentOptions = availablePaymentMethods(state.settings, fulfilment)
    var paymentMethod by remember(paymentOptions, fulfilment) { mutableStateOf(
        if (fulfilment == FulfilmentType.DELIVERY && paymentOptions.contains(PaymentMethod.CASH_ON_DELIVERY)) PaymentMethod.CASH_ON_DELIVERY
        else paymentOptions.firstOrNull() ?: PaymentMethod.CASH_ON_PICKUP
    ) }
    var deliveryAddress by remember { mutableStateOf("") }
    var deliveryLocation by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var timingType by remember { mutableStateOf(OrderTimingType.ASAP) }
    var scheduledStartAt by remember { mutableStateOf<Long?>(null) }
    var selectedPromotionId by remember { mutableStateOf<String?>(null) }
    var locationMessage by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var createdOrder by remember { mutableStateOf<CustomerOrder?>(null) }
    var receiptUri by remember { mutableStateOf<String?>(null) }
    var receiptBusy by remember { mutableStateOf(false) }
    var receiptMessage by remember { mutableStateOf("") }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            LocationHelper.requestSingle(context) { location ->
                if (location == null) { locationMessage = "Turn on GPS and try again."; return@requestSingle }
                val pair = location.latitude to location.longitude
                deliveryLocation = pair
                vm.calculateDeliveryQuote(pair.first, pair.second)
                deliveryAddress = runCatching {
                    android.location.Geocoder(context, java.util.Locale.getDefault()).getFromLocation(pair.first, pair.second, 1)?.firstOrNull()?.getAddressLine(0).orEmpty()
                }.getOrDefault("").ifBlank { "${String.format("%.6f", pair.first)}, ${String.format("%.6f", pair.second)}" }
                locationMessage = "Location detected automatically."
            }
        } else locationMessage = "Location permission is needed to calculate delivery distance and fee."
    }
    val scheduleSlots = remember(state.settings.scheduledOrdersEnabled, state.settings.scheduleLeadMinutes, state.settings.scheduleHorizonDays) {
        buildScheduleSlots(
            nowMillis = System.currentTimeMillis(),
            leadMinutes = state.settings.scheduleLeadMinutes,
            horizonDays = state.settings.scheduleHorizonDays,
            count = 8
        )
    }

    val receiptPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            receiptUri = uri.toString()
            receiptMessage = "Receipt selected. The shop will review the payment after submission."
        }
    }

    LaunchedEffect(state.promotions) {
        if (selectedPromotionId != null && state.promotions.none { it.id == selectedPromotionId && isPromotionCurrentlyActive(it) }) selectedPromotionId = null
    }

    LaunchedEffect(fulfilment, deliveryLocation, state.cart, state.settings) {
        deliveryLocation?.let { if (fulfilment == FulfilmentType.DELIVERY) vm.calculateDeliveryQuote(it.first, it.second) }
        if (fulfilment != FulfilmentType.DELIVERY) vm.clearDeliveryQuote()
    }

    val subtotal = CartPricing.subtotal(state.cart)
    val deliveryFee = if (fulfilment == FulfilmentType.DELIVERY) state.deliveryQuote.fee else 0
    val promotion = state.promotions.firstOrNull { it.id == selectedPromotionId && isPromotionCurrentlyActive(it) }
    val activePromotions = state.promotions.filter(::isPromotionCurrentlyActive)
    val calculatedDiscount = promotion?.let { PromotionPricing.discount(state.cart, it, System.currentTimeMillis()) }
    val promotionDiscount = calculatedDiscount ?: 0
    val selectedPromotionValid = selectedPromotionId == null || (promotion != null && calculatedDiscount != null)
    val total = (CartPricing.total(state.cart, fulfilment, deliveryFee) - promotionDiscount).coerceAtLeast(0)
    val fulfilmentAvailable = when (fulfilment) {
        FulfilmentType.PICKUP -> state.settings.pickupEnabled
        FulfilmentType.DELIVERY -> deliveryAllowed && state.deliveryQuote.available
    }
    val canPlace = !BuildConfig.USE_ERP_PREVIEW && !BuildConfig.USE_ERP_API_PREVIEW && state.isOnline && state.settings.acceptingOrders && state.cart.isNotEmpty() &&
        paymentOptions.isNotEmpty() &&
        selectedPromotionValid &&
        fulfilmentAvailable &&
        !(state.settings.minimumOrder > 0 && subtotal < state.settings.minimumOrder) &&
        (timingType == OrderTimingType.ASAP || scheduledStartAt != null)
    val awaitingReceipt = createdOrder != null && paymentMethod == PaymentMethod.BANK_TRANSFER && receiptUri == null

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Checkout") }, navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") } })
        },
        bottomBar = {
            if (createdOrder == null) Surface(color = Navy, contentColor = White) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if(BuildConfig.USE_ERP_PREVIEW || BuildConfig.USE_ERP_API_PREVIEW) Text("ERP catalogue preview is read-only. Contact Janushan to confirm stock and your order.", color = Gold, fontWeight = FontWeight.Bold)
                    if (!state.isOnline) Text("You are offline. Reconnect to place your order; your cart is saved.", color = White, fontSize = 13.sp)
                    else if (!state.settings.acceptingOrders) Text(state.settings.temporaryClosureMessage, color = White, fontSize = 13.sp)
                    else if (fulfilment == FulfilmentType.DELIVERY && !state.deliveryQuote.available) Text("Choose your location to confirm delivery availability and fee.", color = White, fontSize = 13.sp)
                    if (BuildConfig.USE_FIREBASE) {
                        Text("Prices and offer eligibility are confirmed when the order is placed.", color = White.copy(alpha = .9f), fontSize = 11.sp)
                    }
                    Row { Text(if (BuildConfig.USE_FIREBASE) "Estimated total" else "Total", Modifier.weight(1f)); Text("Rs. $total", fontSize = 22.sp, fontWeight = FontWeight.Black) }
                    JanushanPrimaryButton(
                        if (loading) "Securing your order…" else if (BuildConfig.USE_FIREBASE) "Place Order • Est. Rs. $total" else "Place Order • Rs. $total",
                        onClick = {
                            if (paymentMethod == PaymentMethod.CARD || paymentMethod == PaymentMethod.ONLINE) { error = "This payment gateway is not connected yet. Choose Cash or Bank Transfer."; return@JanushanPrimaryButton }
                            loading = true; error = null
                            vm.place(fulfilment, paymentMethod, deliveryAddress, deliveryLocation?.first, deliveryLocation?.second, timingType, scheduledStartAt, selectedPromotionId) { result ->
                                loading = false
                                result.onSuccess { order ->
                                    if (paymentMethod == PaymentMethod.BANK_TRANSFER) createdOrder = order else onSuccess(order)
                                }.onFailure { error = it.message ?: "Unable to place order." }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !loading && canPlace
                    )
                }
            }
        }
    ) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().background(JicBackground).padding(pad),
            contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            createdOrder?.let { submittedOrder ->
                item {
                    Surface(color = ElevatedNavy, contentColor = White, shape = RoundedCornerShape(24.dp)) {
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("BANK TRANSFER RECEIPT", color = Gold, fontWeight = FontWeight.Black, fontSize = 11.sp)
                            Text("Order ${submittedOrder.orderNumber}", fontSize = 24.sp, fontWeight = FontWeight.Black)
                            Text("Rs. ${submittedOrder.total}", color = Gold, fontSize = 22.sp, fontWeight = FontWeight.Black)
                            JanuPaymentSteps(receiptUri != null, receiptBusy)
                            Text("Upload an original JPEG, PNG or WebP receipt. Your image is handled as private supporting evidence. Payment is confirmed only after the Janushan team matches the actual bank credit, never from a screenshot alone.", color = checkoutMuted, fontSize = 12.sp)
                            OutlinedButton(onClick = { receiptPicker.launch(arrayOf("image/jpeg","image/png","image/webp")) }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.outlinedButtonColors(contentColor = White)) { Icon(Icons.Default.UploadFile, null); Spacer(Modifier.width(8.dp)); Text(if (receiptUri == null) "Choose Receipt" else "Replace Receipt") }
                            receiptUri?.let { uri ->
                                Text("Receipt selected", color = Gold, fontWeight = FontWeight.Bold)
                                if (receiptMessage.isNotBlank()) Text(receiptMessage, color = checkoutMuted, fontSize = 11.sp)
                                JanushanPrimaryButton(
                                    if (receiptBusy) "Checking receipt…" else "Submit Securely",
                                    onClick = {
                                        receiptBusy = true
                                        scope.launch {
                                            vm.submitBankReceipt(submittedOrder.id, uri, "") { result ->
                                                receiptBusy = false
                                                result.onSuccess { status -> receiptMessage = if (status == PaymentStatus.PENDING_REVIEW) "Receipt received. It is queued for payment verification." else "Payment status: $status"; if (status == PaymentStatus.PENDING_REVIEW) onSuccess(submittedOrder) }.onFailure { receiptMessage = it.message ?: "Receipt submission failed." }
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(), enabled = !receiptBusy
                                )
                            }
                        }
                    }
                }
            }

            if (createdOrder == null) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text("How would you like your order?", color = Ink, fontSize = 21.sp, fontWeight = FontWeight.Black)
                        Text("Choose pickup or delivery, then review your details.", color = TextSecondary, fontSize = 13.sp)
                    }
                }
            if (deliveryBlockedByProduct) item {
                Surface(color = MilkSoft, shape = RoundedCornerShape(18.dp)) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Info, null, tint = RoyalBlue); Spacer(Modifier.width(8.dp)); Text("Delivery is unavailable for one or more items. Choose pickup if available.", color = Ink, fontSize = 12.sp)
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    if (state.settings.pickupEnabled) FilterChip(selected = fulfilment == FulfilmentType.PICKUP, onClick = { fulfilment = FulfilmentType.PICKUP }, label = { Text("Store Pickup") }, leadingIcon = { Icon(Icons.Default.Storefront, null, modifier = Modifier.scale(pickupIconScale)) }, colors = checkoutChipColors)
                    if (deliveryAllowed) FilterChip(selected = fulfilment == FulfilmentType.DELIVERY, onClick = { fulfilment = FulfilmentType.DELIVERY }, label = { Text("Delivery") }, leadingIcon = { Icon(Icons.Default.LocalShipping, null, modifier = Modifier.scale(deliveryIconScale)) }, colors = checkoutChipColors)
                }
            }
            item {
                Surface(color = White, shape = RoundedCornerShape(22.dp), modifier = Modifier.animateContentSize()) {
                    Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("WHEN SHOULD WE PREPARE IT?", color = RoyalBlue, fontWeight = FontWeight.Black, fontSize = 10.sp)
                                Text("Choose now or reserve a time", fontWeight = FontWeight.Bold)
                            }
                            Icon(Icons.Default.Schedule, contentDescription = null, tint = Gold)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            FilterChip(
                                selected = timingType == OrderTimingType.ASAP,
                                onClick = { timingType = OrderTimingType.ASAP; scheduledStartAt = null },
                                label = { Text("As soon as possible") },
                                modifier = Modifier.weight(1f),
                                leadingIcon = { Icon(Icons.Default.Bolt, null) },
                                colors = checkoutChipColors
                            )
                            FilterChip(
                                selected = timingType == OrderTimingType.SCHEDULED,
                                onClick = { if (state.settings.scheduledOrdersEnabled && scheduleSlots.isNotEmpty()) { timingType = OrderTimingType.SCHEDULED; scheduledStartAt = scheduledStartAt ?: scheduleSlots.first().startAt } },
                                label = { Text("Schedule") },
                                modifier = Modifier.weight(1f),
                                leadingIcon = { Icon(Icons.Default.Event, null) },
                                colors = checkoutChipColors,
                                enabled = state.settings.scheduledOrdersEnabled && scheduleSlots.isNotEmpty()
                            )
                        }
                        if (timingType == OrderTimingType.SCHEDULED) {
                            Text("Reserve a preparation slot. Your order is still confirmed by Janushan before preparation starts.", color = checkoutBody.copy(alpha = .75f), fontSize = 11.sp)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                items(scheduleSlots, key = { it.startAt }) { slot ->
                                    FilterChip(
                                        selected = scheduledStartAt == slot.startAt,
                                        onClick = { scheduledStartAt = slot.startAt },
                                        label = { Column { Text(slot.dateLabel, fontSize = 10.sp); Text(slot.label, fontWeight = FontWeight.Bold) } },
                                        leadingIcon = { Icon(Icons.Default.Schedule, null, modifier = Modifier.size(16.dp)) },
                                        colors = checkoutChipColors
                                    )
                                }
                            }
                        } else if (!state.settings.scheduledOrdersEnabled) {
                            Text("Scheduled ordering is currently paused by the business.", color = checkoutBody.copy(alpha = .75f), fontSize = 11.sp)
                        }
                    }
                }
            }
            if (fulfilment == FulfilmentType.DELIVERY) item {
                Surface(color = White, shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Smart Delivery", color = RoyalBlue, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        Text("Your fee is calculated from the store to your current location.", fontWeight = FontWeight.Bold)
                        OutlinedButton(onClick = { permissionLauncher.launch(android.Manifest.permission.ACCESS_FINE_LOCATION) }, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.outlinedButtonColors(contentColor = RoyalBlue)) { Icon(Icons.Default.MyLocation, null); Spacer(Modifier.width(8.dp)); Text("Use My Current Location") }
                        if (deliveryAddress.isNotBlank()) Text(deliveryAddress, color = checkoutBody.copy(alpha = .75f), fontSize = 12.sp)
                        if (locationMessage.isNotBlank()) Text(locationMessage, color = checkoutBody.copy(alpha = .75f), fontSize = 11.sp)
                        if (state.deliveryQuote.available) Text("${state.deliveryQuote.message} • Rs. ${state.deliveryQuote.fee}", color = RoyalBlue, fontWeight = FontWeight.Bold)
                        else if (deliveryLocation != null) Text(state.deliveryQuote.message, color = BrandRed, fontSize = 12.sp)
                    }
                }
            }
            item {
                val activePromotions = state.promotions.filter(::isPromotionCurrentlyActive)
                if (activePromotions.isNotEmpty()) {
                    Surface(color = White, shape = RoundedCornerShape(22.dp)) {
                        Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("OFFERS FOR YOU", color = RoyalBlue, fontWeight = FontWeight.Black, fontSize = 10.sp)
                                    Text("Apply a current Janushan offer", fontWeight = FontWeight.Bold)
                                }
                                Icon(Icons.Default.LocalOffer, null, tint = Gold)
                            }
                            FilterChip(
                                selected = selectedPromotionId == null,
                                onClick = { selectedPromotionId = null },
                                label = { Text("No offer") },
                                modifier = Modifier.fillMaxWidth(),
                                colors = checkoutChipColors
                            )
                            if (!selectedPromotionValid) {
                                Text("This offer is unavailable or its minimum spend has not been reached. Choose another offer or select No offer.", color = BrandRed, fontSize = 11.sp)
                            }
                            activePromotions.forEach { promo ->
                                FilterChip(
                                    selected = selectedPromotionId == promo.id,
                                    onClick = { selectedPromotionId = if (selectedPromotionId == promo.id) null else promo.id },
                                    label = { Column { Text(promo.title, fontWeight = FontWeight.Bold); Text("${if (promo.percentage > 0) "${promo.percentage}% off" else "Special offer"} • ${promotionCountdown(promo.endsAt)}${if (promo.minimumSpend > 0) " • Min Rs. ${promo.minimumSpend}" else ""}", color = Color(0xFF556070), fontSize = 10.sp) } },
                                    modifier = Modifier.fillMaxWidth(),
                                    leadingIcon = { Icon(Icons.Default.ConfirmationNumber, null) },
                                    colors = checkoutChipColors
                                )
                            }
                        }
                    }
                }
            }

            item {
                Surface(color = White, shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Payment", color = RoyalBlue, fontWeight = FontWeight.Black, fontSize = 11.sp)
                        if (paymentOptions.isEmpty()) Text("No payment method is available for this option. Please contact the shop.", color = BrandRed)
                        paymentOptions.forEach { method ->
                            FilterChip(
                                selected = paymentMethod == method,
                                onClick = { paymentMethod = method },
                                label = { Text(methodLabel(method)) },
                                modifier = Modifier.fillMaxWidth(),
                                colors = checkoutChipColors
                            )
                        }
                        if (state.settings.cardPayment || state.settings.onlinePayment) {
                            Text(
                                "Card and online gateway payments are not connected yet. Choose an available option above.",
                                color = checkoutBody.copy(alpha = .75f),
                                fontSize = 11.sp
                            )
                        }
                        if (paymentMethod == PaymentMethod.BANK_TRANSFER) {
                            Text("Transfer to: ${state.settings.bankName.ifBlank { "Bank account configured by Janushan" }}", fontWeight = FontWeight.Bold)
                            if (state.settings.bankAccountName.isNotBlank()) Text("Account name: ${state.settings.bankAccountName}", color = checkoutBody.copy(alpha = .75f))
                            if (state.settings.bankAccountNumber.isNotBlank()) Text("Account: ${state.settings.bankAccountNumber}", color = checkoutBody.copy(alpha = .75f))
                            if (state.settings.bankBranch.isNotBlank()) Text("Branch: ${state.settings.bankBranch}", color = checkoutBody.copy(alpha = .75f))
                            if (state.settings.bankInstructions.isNotBlank()) Text(state.settings.bankInstructions, color = checkoutBody.copy(alpha = .75f), fontSize = 12.sp)
                        }
                    }
                }
            }
            item {
                val earned = ((subtotal - promotionDiscount).coerceAtLeast(0) / 100)
                Surface(color = Color(0xFF0A3AA0), shape = RoundedCornerShape(22.dp)) {
                    Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(46.dp).clip(CircleShape).background(Gold.copy(alpha = .16f)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Stars, null, tint = Gold, modifier = Modifier.size(25.dp))
                        }
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Text("SCOOPPOINTS", color = Gold, fontWeight = FontWeight.Black, fontSize = 10.sp, letterSpacing = 1.2.sp)
                            Text("You could earn $earned point${if (earned == 1) "" else "s"}", color = White, fontWeight = FontWeight.Black, fontSize = 15.sp)
                            Text("1 point for every Rs. 100 of eligible completed spend.", color = White.copy(alpha = .76f), fontSize = 10.sp)
                        }
                    }
                }
            }
            item {
                Surface(color = White, shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text("Order summary", color = checkoutBody, fontWeight = FontWeight.Bold)
                        state.cart.forEach { item -> Row { Text("${item.product.name} × ${item.quantity}", Modifier.weight(1f)); Text("Rs. ${item.product.price * item.quantity}") } }
                        HorizontalDivider(Modifier.padding(vertical = 6.dp))
                        Row { Text("Subtotal", Modifier.weight(1f), color = checkoutBody); Text("Rs. $subtotal", color = checkoutBody) }
                        if (promotionDiscount > 0) Row { Text("${promotion?.title ?: "Offer"}", Modifier.weight(1f), color = RoyalBlue, maxLines = 1); Text("- Rs. $promotionDiscount", color = RoyalBlue, fontWeight = FontWeight.Bold) }
                        if (deliveryFee > 0) Row { Text("Delivery", Modifier.weight(1f), color = checkoutBody.copy(alpha = .75f)); Text("Rs. $deliveryFee", color = checkoutBody.copy(alpha = .75f)) }
                        Row { Text("Total", Modifier.weight(1f), fontWeight = FontWeight.Bold, color = checkoutBody); Text("Rs. $total", fontWeight = FontWeight.Black, color = RoyalBlue) }
                    }
                }
            }
                if (state.settings.minimumOrder > 0 && subtotal < state.settings.minimumOrder) item { Text("Minimum order is Rs. ${state.settings.minimumOrder}.", color = Ink) }
                error?.let { message -> if (message.isNotBlank()) item { Text(message, color = BrandRed) } }
            }
        }
    }
}

private fun methodLabel(method: PaymentMethod): String = when (method) {
    PaymentMethod.CASH_ON_DELIVERY -> "Cash on Delivery"
    PaymentMethod.CASH_ON_PICKUP -> "Cash at Store"
    PaymentMethod.BANK_TRANSFER -> "Bank Transfer / Deposit"
    PaymentMethod.CARD -> "Card Payment"
    PaymentMethod.ONLINE -> "Online Payment"
}

@Composable
fun SuccessScreen(
    settings: AppSettings,
    number: String,
    onOrders: () -> Unit,
    onAccount: () -> Unit,
    showCreateAccount: Boolean
) {
    val transition = rememberInfiniteTransition(label = "success")
    val scale by transition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.02f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "success-scale"
    )
    Box(
        Modifier.fillMaxSize().background(Color(0xFFF6F8FC)).padding(22.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(color = White, shape = RoundedCornerShape(32.dp), shadowElevation = 10.dp, modifier = Modifier.fillMaxWidth()) {
            Column(
                Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                JicMascot(
                    imageUrl = settings.mascotSuccessImageUrl,
                    fallbackRes = R.drawable.mascot_wave,
                    contentDescription = "JANU",
                    modifier = Modifier.size(150.dp).scale(scale)
                )
                Surface(color = Color(0xFFE8F7EE), shape = RoundedCornerShape(50.dp)) {
                    Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF148A4A), modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("ORDER PLACED", color = Color(0xFF148A4A), fontSize = 9.sp, fontWeight = FontWeight.Black)
                    }
                }
                Text("Your order has been placed.", color = Color(0xFF111827), fontSize = 24.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                Text("Order $number is awaiting confirmation. Follow its progress in My Orders.", color = Color(0xFF667085), fontSize = 11.sp, textAlign = TextAlign.Center)
                Button(
                    onClick = onOrders,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue, contentColor = White)
                ) {
                    Icon(Icons.Default.LocationSearching, null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(7.dp))
                    Text("Track my order", fontWeight = FontWeight.Black)
                }
                if (showCreateAccount) {
                    OutlinedButton(
                        onClick = onAccount,
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, RoyalBlue)
                    ) {
                        Icon(Icons.Default.PersonAdd, null, modifier = Modifier.size(17.dp), tint = RoyalBlue)
                        Spacer(Modifier.width(7.dp))
                        Text("Save my JIC account", color = RoyalBlue, fontWeight = FontWeight.Black)
                    }
                    Text(
                        "Create your free account to keep orders, favourites and ScoopPoints on this device identity.",
                        color = Color(0xFF667085),
                        fontSize = 9.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
fun OrdersScreen(
    state: AppUiState,
    onOrder: (String) -> Unit
) {
    LazyColumn(
        Modifier
            .fillMaxSize()
            .background(MidnightNavy),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("My Orders", style = MaterialTheme.typography.displayMedium)
            Text(
                "Track every Janushan order from preparation to collection.",
                color = TextSecondary,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 3.dp)
            )
        }

        if (state.orders.isEmpty()) {
            item {
                EmptyState(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp),
                    icon = Icons.Default.ReceiptLong,
                    title = "No orders yet",
                    message = "Your first scoop is only a few taps away. Explore the menu and start an order."
                )
            }
        } else {
            items(state.orders, key = { it.id }) { order ->
                val statusLabel = order.status.name.replace('_', ' ')
                    .lowercase()
                    .replaceFirstChar { it.uppercase() }
                Card(
                    onClick = { onOrder(order.id) },
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(order.orderNumber, fontWeight = FontWeight.Black, fontSize = 17.sp)
                                Text(
                                    "${order.items.sumOf { it.quantity }} ${if (order.items.sumOf { it.quantity } == 1) "item" else "items"} • ${order.fulfilmentType.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }}",
                                    color = TextSecondary,
                                    fontSize = 12.sp
                                )
                                if (order.timingType == OrderTimingType.SCHEDULED && order.scheduledStartAt != null) {
                                    val formatted = order.scheduledStartAt?.let { java.text.SimpleDateFormat("EEE, d MMM • h:mm a", java.util.Locale.getDefault()).format(java.util.Date(it)) } ?: ""
                                    Text("Scheduled • $formatted", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Surface(
                                color = if (order.status == OrderStatus.CANCELLED) BrandRed.copy(alpha = .14f) else Gold.copy(alpha = .14f),
                                shape = RoundedCornerShape(50.dp)
                            ) {
                                Text(
                                    statusLabel,
                                    color = if (order.status == OrderStatus.CANCELLED) BrandRed else Gold,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(13.dp))
                        HorizontalDivider(color = ElevatedNavy)
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Rs. ${order.total}", fontWeight = FontWeight.Black, fontSize = 19.sp)
                            Spacer(Modifier.weight(1f))
                            Text("View details", color = Gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Gold, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileScreen(
    state: AppUiState,
    vm: AppViewModel,
    onFavourites: () -> Unit,
    onAdmin: () -> Unit
) {
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    LazyColumn(
        Modifier
            .fillMaxSize()
            .background(MidnightNavy),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 20.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                "Profile",
                style = MaterialTheme.typography.displayMedium
            )
            Text(
                "Your Janushan account and preferences",
                color = TextSecondary,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 3.dp)
            )
        }

        item {
            Surface(
                color = Navy,
                shape = RoundedCornerShape(24.dp),
                tonalElevation = 3.dp
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    JicMascot(state.settings.mascotProfileImageUrl, R.drawable.mascot_wave, "JANU profile mascot", Modifier.size(64.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Janushan Customer",
                            fontWeight = FontWeight.Black,
                            fontSize = 18.sp
                        )
                        Text(
                            if (BuildConfig.USE_FIREBASE) "Connected account" else "On-device demo account",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Surface(
                        color = Gold.copy(alpha = .14f),
                        shape = RoundedCornerShape(50.dp)
                    ) {
                        Text(
                            "Since 2004",
                            color = Gold,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        if (android.os.Build.VERSION.SDK_INT >= 33 && !androidx.core.app.NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            item {
                ProfileActionCard(
                    icon = Icons.Default.NotificationsActive,
                    title = "Turn on order notifications",
                    subtitle = "Get live updates when your order is confirmed, ready or on the way.",
                    onClick = { notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS) }
                )
            }
        }

        item { SectionTitle("Your shortcuts") }

        item {
            ProfileActionCard(
                icon = Icons.Default.Favorite,
                title = "Favourites",
                subtitle = "${state.favouriteIds.size} saved ${if (state.favouriteIds.size == 1) "scoop" else "scoops"}",
                onClick = onFavourites
            )
        }

        item {
            Surface(
                color = Navy,
                shape = RoundedCornerShape(20.dp)
            ) {
                Row(
                    Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(color = Gold.copy(alpha = .13f), shape = CircleShape) {
                        Icon(
                            Icons.Default.Stars,
                            contentDescription = null,
                            tint = Gold,
                            modifier = Modifier.padding(10.dp).size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("ScoopPoints", fontWeight = FontWeight.Black)
                        Text(
                            "Your rewards balance",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    Text(
                        state.rewards.balance.toString(),
                        color = Gold,
                        fontWeight = FontWeight.Black,
                        fontSize = 22.sp
                    )
                }
            }
        }

        item {
            Surface(
                color = Navy,
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    Modifier.padding(15.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Choose language", fontWeight = FontWeight.Black)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        listOf("en" to "English", "ta" to "தமிழ்", "si" to "සිංහල")
                            .forEachIndexed { index, pair ->
                                SegmentedButton(
                                    selected = state.language == pair.first,
                                    onClick = { vm.setLanguage(pair.first) },
                                    shape = SegmentedButtonDefaults.itemShape(index, 3),
                                    label = { Text(pair.second, fontSize = 10.sp, maxLines = 1) }
                                )
                            }
                    }
                }
            }
        }

        item { SectionTitle("Need help?") }

        item {
            ProfileActionCard(
                icon = Icons.Default.Message,
                title = "WhatsApp Janushan",
                subtitle = state.settings.storePhone.ifBlank { "077 601 5041" },
                onClick = {
                    val phone = state.settings.storePhone.ifBlank { "94776015041" }
                        .filter { it.isDigit() }
                    context.safeWhatsApp(phone)
                }
            )
        }

        item {
            ProfileActionCard(
                icon = Icons.Default.Phone,
                title = "Call the shop",
                subtitle = "024 222 6041",
                onClick = {
                    context.safeDial("0242226041")
                }
            )
        }

        item {
            ProfileActionCard(
                icon = Icons.Default.LocationOn,
                title = "Find Janushan",
                subtitle = "Nelukkulam, Vavuniya",
                onClick = {
                    context.safeMaps("No: 256/4, Kali Kovil Road, Nelukkulam, Vavuniya, Sri Lanka")
                }
            )
        }

        item { SectionTitle("Business") }
        item {
            ProfileActionCard(
                icon = Icons.Default.AdminPanelSettings,
                title = if (state.isAdmin) "Open Admin Studio" else "Staff / Admin",
                subtitle = if (state.isAdmin) "Manage products, orders and offers" else "Restricted business access",
                onClick = onAdmin
            )
        }

        item {
            Text(
                "Janushan Ice Cream • A Scoop of Happiness\nNo: 256/4, Kali Kovil Road, Nelukkulam, Vavuniya",
                color = TextSecondary,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                modifier = Modifier.fillMaxWidth(),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

@Composable
private fun ProfileActionCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    Surface(
        color = Navy,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = Gold.copy(alpha = .12f),
                shape = RoundedCornerShape(13.dp)
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = Gold,
                    modifier = Modifier
                        .padding(10.dp)
                        .size(20.dp)
                )
            }
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold)
                Text(subtitle, color = TextSecondary, fontSize = 12.sp)
            }
            trailing?.invoke() ?: Icon(
                Icons.Default.ChevronRight,
                contentDescription = null,
                tint = TextSecondary
            )
        }
    }
}

@Composable
private fun FavouritesScreen(
    state: AppUiState,
    vm: AppViewModel,
    onBack: () -> Unit,
    onProduct: (String) -> Unit
) {
    val favourites = state.products.filter { state.favouriteIds.contains(it.id) && !it.archived }
    Scaffold(
        containerColor = Color(0xFFF6F8FC),
        topBar = {
            TopAppBar(
                title = { Text("Favourites", color = Color(0xFF111827), fontWeight = FontWeight.Black) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null, tint = Color(0xFF111827)) } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFFF6F8FC))
            )
        }
    ) { padding ->
        if (favourites.isEmpty()) {
            EmptyState(
                modifier = Modifier.padding(padding),
                icon = Icons.Default.FavoriteBorder,
                title = "No favourites yet",
                message = "Tap the heart on any scoop you love and it will appear here."
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(160.dp),
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(favourites, key = { it.id }) { product ->
                    ProductCard(
                        product = product.localized(state.language),
                        isFavourite = true,
                        onFavourite = { vm.toggleFavourite(product.id) },
                        onClick = { onProduct(product.id) },
                        onAdd = { vm.add(product) }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyState(
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    message: String
) {
    Box(modifier.fillMaxSize().background(Color(0xFFF6F8FC)), contentAlignment = Alignment.Center) {
        Surface(color = White, shape = RoundedCornerShape(26.dp), shadowElevation = 4.dp, modifier = Modifier.padding(22.dp)) {
            Column(Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(color = Color(0xFFFFF7E8), shape = CircleShape) {
                    Icon(icon, null, tint = RoyalBlue, modifier = Modifier.padding(16.dp).size(38.dp))
                }
                Text(title, color = Color(0xFF111827), fontSize = 20.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center)
                Text(message, color = Color(0xFF6B7280), fontSize = 11.sp, lineHeight = 17.sp, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun OrderDetailScreen(
    order: CustomerOrder?,
    language: String,
    settings: AppSettings,
    onReorder: () -> Unit,
    onBack: () -> Unit
) {
    if (order == null) {
        EmptyState(
            icon = Icons.Default.ReceiptLong,
            title = "Order not found",
            message = "This order is no longer available on this device."
        )
        return
    }

    val statusSteps = listOf(
        OrderStatus.PENDING,
        OrderStatus.CONFIRMED,
        OrderStatus.PREPARING,
        if (order.fulfilmentType == FulfilmentType.DELIVERY) OrderStatus.OUT_FOR_DELIVERY else OrderStatus.READY,
        OrderStatus.COMPLETED
    )
    val currentIndex = statusSteps.indexOf(order.status)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(order.orderNumber) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            Modifier
                .fillMaxSize()
                .background(Color(0xFFF6F8FC))
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                val trackingPulse = rememberInfiniteTransition(label = "trackingPulse")
                val pulse by trackingPulse.animateFloat(0.96f, 1.04f, infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse")
                val fallback = when (order.status) {
                    OrderStatus.PENDING -> R.drawable.mascot_peek
                    OrderStatus.CONFIRMED -> R.drawable.mascot_thumbs
                    OrderStatus.PREPARING -> R.drawable.mascot_scoop
                    OrderStatus.READY, OrderStatus.OUT_FOR_DELIVERY -> R.drawable.mascot_wave
                    OrderStatus.COMPLETED -> R.drawable.mascot_birthday
                    OrderStatus.CANCELLED -> R.drawable.mascot_peek
                }
                val progress = if (currentIndex < 0) 0f else currentIndex.toFloat() / (statusSteps.lastIndex.coerceAtLeast(1))
                Surface(color = MidnightNavy, shape = RoundedCornerShape(28.dp)) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        JicMascot(settings.mascotSuccessImageUrl, fallback, "JANU order tracking", Modifier.size(108.dp).scale(pulse))
                        Text(
                            when (order.status) {
                                OrderStatus.PENDING -> "We received your scoop request"
                                OrderStatus.CONFIRMED -> "Your order is confirmed"
                                OrderStatus.PREPARING -> "JANU is getting your scoops ready"
                                OrderStatus.READY -> "Your scoops are ready to collect"
                                OrderStatus.OUT_FOR_DELIVERY -> "Your scoop is on the way"
                                OrderStatus.COMPLETED -> "Sweet moment complete!"
                                OrderStatus.CANCELLED -> "This order was cancelled"
                            },
                            color = White, fontSize = 19.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center
                        )
                        Text("${(progress * 100).toInt()}% journey complete", color = White.copy(alpha = .72f), fontSize = 10.sp)
                        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50.dp)), color = Gold, trackColor = White.copy(alpha = .12f))
                    }
                }
            }
            item {
                Surface(
                    color = White,
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Column(
                        Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("ORDER TOTAL", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        Text("Rs. ${order.total}", fontSize = 30.sp, fontWeight = FontWeight.Black)
                        if (order.discount > 0 && order.promotionTitle.isNotBlank()) {
                            Text("${order.promotionTitle} • saved Rs. ${order.discount}", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            "${order.fulfilmentType.name.replace('_', ' ')} • ${order.paymentMethod.name.replace('_', ' ')}",
                            color = Color(0xFF667085),
                            fontSize = 12.sp
                        )
                        if (order.timingType == OrderTimingType.SCHEDULED && order.scheduledStartAt != null) {
                            val formatted = order.scheduledStartAt?.let { java.text.SimpleDateFormat("EEE, d MMM • h:mm a", java.util.Locale.getDefault()).format(java.util.Date(it)) } ?: ""
                            Text("Scheduled: $formatted", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            item {
                Surface(color = White, shape = RoundedCornerShape(22.dp)) {
                    Column(Modifier.padding(18.dp)) {
                        Text("Order progress", fontWeight = FontWeight.Black, fontSize = 18.sp)
                        Spacer(Modifier.height(14.dp))
                        statusSteps.forEachIndexed { index, status ->
                            val active = order.status == status || (currentIndex >= 0 && index <= currentIndex)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier
                                        .size(18.dp)
                                        .background(
                                            if (active) Gold else ElevatedNavy,
                                            CircleShape
                                        )
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    status.name.replace('_', ' ').lowercase()
                                        .replaceFirstChar { it.uppercase() },
                                    fontWeight = if (order.status == status) FontWeight.Black else FontWeight.Medium,
                                    color = if (active) Color(0xFF111827) else Color(0xFF98A2B3)
                                )
                            }
                            if (index != statusSteps.lastIndex) {
                                Box(
                                    Modifier
                                        .padding(start = 8.dp)
                                        .width(2.dp)
                                        .height(20.dp)
                                        .background(if (active) Color(0xFFFFD46A) else Color(0xFFDCE5F5))
                                )
                            }
                        }
                        if (order.status == OrderStatus.CANCELLED) {
                            Text("This order was cancelled.", color = BrandRed, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            item {
                if (order.status != OrderStatus.CANCELLED && order.items.isNotEmpty()) {
                    JanushanPrimaryButton(
                        "Add this order again",
                        onReorder,
                        Modifier.fillMaxWidth()
                    )
                }
            }

            item { SectionTitle("Items") }
            items(order.items, key = { "${it.product.id}-${it.product.flavour}" }) { item ->
                val product = item.product.localized(language)
                Surface(color = White, shape = RoundedCornerShape(16.dp)) {
                    Row(
                        Modifier.padding(13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProductImage(product, Modifier.size(62.dp).clip(RoundedCornerShape(12.dp)))
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Text(product.name, fontWeight = FontWeight.Bold)
                            if (product.flavour.isNotBlank()) Text(product.flavour, color = Color(0xFF667085), fontSize = 12.sp)
                        }
                        Text("×${item.quantity}", color = RoyalBlue, fontWeight = FontWeight.Black)
                    }
                }
            }

            if (order.fulfilmentType == FulfilmentType.DELIVERY && order.deliveryAddress.isNotBlank()) {
                item { SectionTitle("Delivery") }
                item {
                    Surface(color = White, shape = RoundedCornerShape(18.dp)) {
                        Row(Modifier.padding(15.dp), verticalAlignment = Alignment.Top) {
                            Icon(Icons.Default.LocationOn, contentDescription = null, tint = Gold)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Deliver to", fontWeight = FontWeight.Bold)
                                Text(order.deliveryAddress, color = Color(0xFF667085), fontSize = 13.sp)
                                if (order.deliveryFee > 0) {
                                    Text("Delivery fee: Rs. ${order.deliveryFee}", color = Gold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminLoginScreen(
    vm: AppViewModel,
    onBack: () -> Unit,
    onSuccess: () -> Unit
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Staff access") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0xFFF6F8FC))
                .padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
            Surface(
                color = White,
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier
                    .padding(18.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        color = Gold.copy(alpha = .13f),
                        shape = CircleShape,
                        modifier = Modifier.size(58.dp)
                    ) {
                        Icon(
                            Icons.Default.AdminPanelSettings,
                            contentDescription = null,
                            tint = Gold,
                            modifier = Modifier.padding(15.dp)
                        )
                    }
                    Text("Janushan Admin", fontSize = 26.sp, fontWeight = FontWeight.Black)
                    Text(
                        if (BuildConfig.USE_FIREBASE)
                            "Sign in with an authorised staff account. Admin access is verified by Firebase claims."
                        else
                            "Demo mode opens the local business tools without a Firebase account.",
                        color = Color(0xFF667085),
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )

                    if (BuildConfig.USE_FIREBASE) {
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text("Staff email") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("Password") },
                            singleLine = true,
                            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (error != null) {
                        error?.let { message -> Text(message, color = BrandRed, fontSize = 12.sp) }
                    }

                    JanushanPrimaryButton(
                        if (busy) "Signing in…" else if (BuildConfig.USE_FIREBASE) "Sign in securely" else "Open demo admin",
                        onClick = {
                            busy = true
                            error = null
                            vm.signInAdmin(email, password) { result ->
                                busy = false
                                result.onSuccess { onSuccess() }
                                    .onFailure { error = it.message ?: "Unable to sign in." }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !busy
                    )
                }
            }
        }
    }
}

@Composable
fun AdminScreen(
    state: AppUiState,
    vm: AppViewModel,
    onBack: () -> Unit
) {

    var editor by remember {
        mutableStateOf<Product?>(null)
    }

    var creating by remember {
        mutableStateOf(false)
    }

    var promotionEditor by remember {
        mutableStateOf<Promotion?>(null)
    }

    var promotionCreating by remember {
        mutableStateOf(false)
    }

    var message by remember {
        mutableStateOf<String?>(null)
    }

    LaunchedEffect(state.isAdmin) {
        if (state.isAdmin) vm.refreshBusinessAnalytics()
    }

    Scaffold(

        topBar = {

            TopAppBar(

                title = {
                    Text("Admin Studio")
                },

                navigationIcon = {

                    IconButton(
                        onClick = onBack
                    ) {

                        Icon(
                            Icons.Default.Close,
                            null
                        )
                    }
                },

                actions = {
                    JicMascot(state.settings.mascotAdminImageUrl, R.drawable.mascot_tub, "JANU admin mascot", Modifier.size(54.dp))
                    if (BuildConfig.USE_FIREBASE && state.isAdmin) {
                        IconButton(onClick = {
                            vm.signOutAdmin()
                            onBack()
                        }) {
                            Icon(Icons.Default.Logout, contentDescription = "Sign out")
                        }
                    }

                    IconButton(
                        onClick = {

                            creating = true

                            editor =
                                Product(
                                    name = "New Scoop",
                                    description =
                                        "A delicious new Janushan creation.",
                                    price = 100,
                                    flavour = "Vanilla",
                                    category = "Cup",
                                    available = true,
                                    stockManaged = true,
                                    stockQuantity = 24,
                                    lowStockThreshold = 6
                                )
                        }
                    ) {

                        Icon(
                            Icons.Default.Add,
                            null
                        )
                    }
                }
            )
        }
    ) { padding ->

        LazyColumn(
            Modifier
                .fillMaxSize()
                .background(Color(0xFFF6F8FC))
                .padding(padding),
            contentPadding =
                PaddingValues(16.dp),
            verticalArrangement =
                Arrangement.spacedBy(12.dp)
        ) {

            item {
                DemoBanner()
            }

            item {

                Surface(
                    color =
                        BrushColor.copy(
                            alpha = .12f
                        ),
                    shape =
                        RoundedCornerShape(26.dp)
                ) {

                    Column(
                        Modifier.padding(20.dp)
                    ) {

                        Text(
                            "CONTROL ROOM",
                            color = RoyalBlue,
                            fontSize = 10.sp,
                            fontWeight =
                                FontWeight.Black
                        )

                        Text(
                            "Products, your way.",
                            fontSize = 27.sp,
                            fontWeight =
                                FontWeight.Black
                        )

                        Text(
                            "Add, edit, price, photo, availability and discovery tags without touching code.",
                            color = Color(0xFF667085)
                        )
                    }
                }
            }

            item {

                Row(
                    horizontalArrangement =
                        Arrangement.spacedBy(10.dp)
                ) {

                    AdminMetric(
                        "Orders",
                        state.orders.count {
                            it.status ==
                                    OrderStatus.PENDING
                        },
                        Modifier.weight(1f)
                    )

                    AdminMetric(
                        "Live Scoops",
                        state.products.size,
                        Modifier.weight(1f)
                    )

                    AdminMetric(
                        "Popular",
                        state.products.count {
                            it.popular
                        },
                        Modifier.weight(1f)
                    )
                }
            }

            item {
                val localSnapshot = calculateBusinessSnapshot(state.orders, state.products)
                val snapshot = state.businessSnapshot?.copy(
                    lowStockProducts = localSnapshot.lowStockProducts,
                    outOfStockProducts = localSnapshot.outOfStockProducts
                ) ?: localSnapshot
                AdminBusinessDashboard(
                    snapshot = snapshot,
                    acceptingOrders = state.settings.acceptingOrders,
                    rangeLabel = if (BuildConfig.USE_FIREBASE && state.businessSnapshot != null) "30-day" else "7-day",
                    analyticsSourceLabel = if (BuildConfig.USE_FIREBASE && state.businessSnapshot != null) "Server report; stock counts from device" else if (BuildConfig.USE_FIREBASE) "Local estimate; server report unavailable" else "Demo data",
                    loading = state.businessAnalyticsLoading,
                    onRefresh = vm::refreshBusinessAnalytics,
                    onAddProduct = {
                        creating = true
                        editor = Product(
                            name = "New Scoop",
                            description = "A delicious new Janushan creation.",
                            price = 100,
                            flavour = "Vanilla",
                            category = "Cup",
                            available = true,
                            stockManaged = true,
                            stockQuantity = 24,
                            lowStockThreshold = 6
                        )
                    },
                    onToggleOrders = {
                        val next = state.settings.copy(acceptingOrders = !state.settings.acceptingOrders)
                        vm.updateSettings(next) { result -> message = if (result.isSuccess) { if (next.acceptingOrders) "Orders resumed" else "Orders paused" } else result.exceptionOrNull()?.message }
                    }
                )
            }

            item {
                AdminSettingsCard(
                    settings = state.settings,
                    onSave = { value ->
                        message = null
                        vm.updateSettings(value) { result ->
                            message = if (result.isSuccess) {
                                "Brand settings saved"
                            } else {
                                result.exceptionOrNull()?.message
                            }
                        }
                    }
                )
            }

            item {
                val activeOrders = state.orders.count { it.status != OrderStatus.CANCELLED && it.status != OrderStatus.COMPLETED }
                val completedOrders = state.orders.count { it.status == OrderStatus.COMPLETED }
                val salesValue = state.orders.filter { it.status != OrderStatus.CANCELLED }.sumOf { it.total }
                Surface(color = V10AdminSurface, shape = RoundedCornerShape(24.dp)) {
                    Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("BUSINESS PULSE", color = RoyalBlue, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                Text("What needs attention?", fontSize = 17.sp, fontWeight = FontWeight.Black)
                            }
                            Icon(Icons.Default.Insights, null, tint = Gold, modifier = Modifier.size(24.dp))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AdminPulseMetric("Open", activeOrders, Modifier.weight(1f))
                            AdminPulseMetric("Done", completedOrders, Modifier.weight(1f))
                            AdminPulseMetric("Value", "Rs. $salesValue", Modifier.weight(1f))
                        }
                    }
                }
            }

            item {
                SectionTitle("Order Control")
            }

            if (state.orders.isEmpty()) {
                item {
                    Surface(color = Navy, shape = RoundedCornerShape(18.dp)) {
                        Text(
                            "No customer orders yet.",
                            color = White.copy(alpha = .9f),
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(state.orders.take(20), key = { it.id }) { order ->
                    AdminOrderRow(order, onStatusChange = { newStatus ->
                        vm.updateOrderStatus(order.id, newStatus) { result ->
                            message = if (result.isSuccess) "Order ${order.orderNumber} updated" else result.exceptionOrNull()?.message
                            if (result.isSuccess) vm.refreshBusinessAnalytics()
                        }
                    }, onPaymentReview = { paymentStatus, reference, amountMinor, reason ->
                        vm.reviewPayment(order.id, paymentStatus, reference, amountMinor, reason) { result ->
                            message = if (result.isSuccess) "Payment status updated" else result.exceptionOrNull()?.message
                            if (result.isSuccess) vm.refreshBusinessAnalytics()
                        }
                    })
                }
            }

            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SectionTitle("Campaigns & Offers", Modifier.weight(1f))
                    FilledTonalButton(
                        onClick = {
                            promotionCreating = true
                            promotionEditor = Promotion(
                                title = "New Offer",
                                description = "A special Janushan offer.",
                                percentage = 10,
                                active = true,
                                startsAt = System.currentTimeMillis(),
                                endsAt = System.currentTimeMillis() + 7L * 24L * 60L * 60L * 1000L
                            )
                        }
                    ) {
                        Icon(Icons.Default.Add, null)
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }
            }

            items(state.promotions, key = { it.id }) { promotion ->
                AdminPromotionRow(
                    promotion = promotion,
                    onEdit = { promotionEditor = promotion },
                    onToggle = {
                        vm.updatePromotion(promotion.copy(active = !promotion.active)) { result ->
                            message = if (result.isSuccess) {
                                "Campaign updated"
                            } else {
                                result.exceptionOrNull()?.message
                            }
                        }
                    }
                )
            }

            item {
                SectionTitle(
                    "Product Catalogue"
                )
            }

            items(
                state.products,
                key = {
                    it.id
                }
            ) { product ->

                AdminProductRow(

                    product,

                    {
                        editor = product
                    },

                    {
                        message = null

                        vm.updateProduct(
                            product.copy(
                                available =
                                    !product.available
                            )
                        ) { result ->

                            message =
                                if (result.isSuccess)
                                    "Availability updated"
                                else
                                    result.exceptionOrNull()
                                        ?.message
                        }
                    },

                    {
                        message = null

                        vm.updateProduct(
                            product.copy(
                                archived = true
                            )
                        ) { result ->

                            message =
                                if (result.isSuccess)
                                    "Product archived"
                                else
                                    result.exceptionOrNull()
                                        ?.message
                        }
                    }
                )
            }

            item {

                message?.let {

                    Text(
                        it,
                        color = RoyalBlue,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }

    editor?.let { currentEditor ->
        ProductEditorDialog(
            currentEditor,
            creating,
            {
                editor = null
                creating = false
            }
        ) { saved ->

            if (creating) {

                vm.addProduct(
                    saved
                ) { result ->

                    message =
                        if (result.isSuccess)
                            "New product added"
                        else
                            result.exceptionOrNull()
                                ?.message
                }

            } else {

                vm.updateProduct(
                    saved
                ) { result ->

                    message =
                        if (result.isSuccess)
                            "Product updated"
                        else
                            result.exceptionOrNull()
                                ?.message
                }
            }

            editor = null
            creating = false
        }
    }

    promotionEditor?.let { currentPromotion ->
        PromotionEditorDialog(
            initial = currentPromotion,
            creating = promotionCreating,
            onDismiss = {
                promotionEditor = null
                promotionCreating = false
            }
        ) { saved ->
            if (promotionCreating) {
                vm.addPromotion(saved) { result ->
                    message = if (result.isSuccess) "Campaign added" else result.exceptionOrNull()?.message
                }
            } else {
                vm.updatePromotion(saved) { result ->
                    message = if (result.isSuccess) "Campaign updated" else result.exceptionOrNull()?.message
                }
            }
            promotionEditor = null
            promotionCreating = false
        }
    }
}

private val BrushColor =
    Color(0xFF8BC6FF)
private val V10AdminSurface = Color(0xFFF8FAFE)

@Composable
private fun AdminSettingsCard(
    settings: AppSettings,
    onSave: (AppSettings) -> Unit
) {
    val context = LocalContext.current
    var draft by remember(settings) { mutableStateOf(settings) }
    var picking by remember { mutableStateOf("") }
    var feeText by remember(settings.deliveryFee) { mutableStateOf(settings.deliveryFee.toString()) }
    var minimumText by remember(settings.minimumOrder) { mutableStateOf(settings.minimumOrder.toString()) }
    var baseFeeText by remember(settings.deliveryBaseFee) { mutableStateOf(settings.deliveryBaseFee.toString()) }
    var perKmText by remember(settings.deliveryPerKm) { mutableStateOf(settings.deliveryPerKm.toString()) }
    var freeAboveText by remember(settings.deliveryFreeAbove) { mutableStateOf(settings.deliveryFreeAbove.toString()) }
    var maxKmText by remember(settings.deliveryMaxKm) { mutableStateOf(settings.deliveryMaxKm.toString()) }
    var latText by remember(settings.storeLatitude) { mutableStateOf(settings.storeLatitude.toString()) }
    var lngText by remember(settings.storeLongitude) { mutableStateOf(settings.storeLongitude.toString()) }
    var leadMinutesText by remember(settings) { mutableStateOf(settings.scheduleLeadMinutes.toString()) }
    var horizonDaysText by remember(settings) { mutableStateOf(settings.scheduleHorizonDays.toString()) }
    var ordersPerSlotText by remember(settings) { mutableStateOf(settings.maxScheduledOrdersPerSlot.toString()) }
    val scheduleLimits = parseScheduleLimits(leadMinutesText, horizonDaysText, ordersPerSlotText)


    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val savedUri = persistPickedImage(context, uri, if (picking.startsWith("mascot:")) picking else picking)
            draft = when (picking) {
                "logo" -> draft.copy(logoImageUrl = savedUri)
                "banner" -> draft.copy(bannerImageUrl = savedUri, bannerImageUrls = listOf(savedUri))
                "bannerAdd" -> draft.copy(
                    bannerImageUrl = draft.bannerImageUrl.ifBlank { savedUri },
                    bannerImageUrls = (draft.bannerImageUrls + savedUri).filter { it.isNotBlank() }.distinct().take(8)
                )
                else -> if (picking.startsWith("mascot:")) {
                    when (picking.removePrefix("mascot:")) {
                        "home" -> draft.copy(mascotHomeImageUrl = savedUri)
                        "offers" -> draft.copy(mascotOffersImageUrl = savedUri)
                        "menu" -> draft.copy(mascotMenuImageUrl = savedUri)
                        "checkout" -> draft.copy(mascotCheckoutImageUrl = savedUri)
                        "success" -> draft.copy(mascotSuccessImageUrl = savedUri)
                        "profile" -> draft.copy(mascotProfileImageUrl = savedUri)
                        "admin" -> draft.copy(mascotAdminImageUrl = savedUri)
                        else -> draft
                    }
                } else draft
            }
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = White, contentColor = Ink),
        shape = RoundedCornerShape(26.dp)
    ) {
        Column(
            Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(color = Navy, contentColor = White, shape = RoundedCornerShape(22.dp)) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("BRAND CONTROL CENTER", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Black)
                    Text("Everything customers see", fontSize = 22.sp, fontWeight = FontWeight.Black)
                        Text("Branding, banners, languages, delivery and payments.", color = White.copy(alpha = .72f), fontSize = 12.sp)
                    }
                    Icon(Icons.Default.SettingsSuggest, null, tint = Gold, modifier = Modifier.size(30.dp))
                }
            }

            Text("Brand identity", fontWeight = FontWeight.Bold)

            OutlinedTextField(
                value = draft.brandName,
                onValueChange = { draft = draft.copy(brandName = it) },
                label = { Text("Brand name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = draft.tagline,
                onValueChange = { draft = draft.copy(tagline = it) },
                label = { Text("Tagline") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    Surface(shape = RoundedCornerShape(18.dp), color = ElevatedNavy, contentColor = White) {
                        Column(Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            if (draft.logoImageUrl.isBlank()) {
                                Image(painterResource(R.drawable.jic_logo_transparent), null, Modifier.size(82.dp), contentScale = ContentScale.Fit)
                            } else {
                                AsyncImage(model = draft.logoImageUrl, contentDescription = null, modifier = Modifier.size(82.dp), contentScale = ContentScale.Fit)
                            }
                            Text("App logo", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    OutlinedButton(onClick = { picking = "logo"; picker.launch(arrayOf("image/*")) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.AddPhotoAlternate, null); Spacer(Modifier.width(6.dp)); Text("Change logo")
                    }
                }
                Column(Modifier.weight(1f)) {
                    val firstBanner = draft.bannerImageUrls.firstOrNull() ?: draft.bannerImageUrl
                    Surface(shape = RoundedCornerShape(18.dp), color = ElevatedNavy, contentColor = White) {
                        if (firstBanner.isBlank()) Image(painterResource(R.drawable.jic_banner), null, Modifier.fillMaxWidth().height(82.dp), contentScale = ContentScale.Crop)
                        else AsyncImage(model = firstBanner, contentDescription = null, modifier = Modifier.fillMaxWidth().height(82.dp), contentScale = ContentScale.Crop)
                    }
                    Text("Home banner carousel • ${draft.bannerImageUrls.size.coerceAtLeast(if (draft.bannerImageUrl.isNotBlank()) 1 else 0)}/8", fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 5.dp))
                    OutlinedButton(onClick = { picking = "bannerAdd"; picker.launch(arrayOf("image/*")) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.AddPhotoAlternate, null); Spacer(Modifier.width(6.dp)); Text("Add banner")
                    }
                }
            }

            val bannerList = draft.bannerImageUrls.ifEmpty { listOf(draft.bannerImageUrl).filter { it.isNotBlank() } }
            if (bannerList.isNotEmpty()) {
                Text("Banner slides", fontWeight = FontWeight.Bold)
                bannerList.forEachIndexed { index, url ->
                    Surface(color = ElevatedNavy.copy(alpha = .55f), contentColor = White, shape = RoundedCornerShape(14.dp)) {
                        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            AsyncImage(model = url, contentDescription = "Banner ${index + 1}", modifier = Modifier.size(70.dp).clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Crop)
                            Spacer(Modifier.width(9.dp))
                            Text("Slide ${index + 1}", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            IconButton(onClick = {
                                val updated = bannerList.filterIndexed { i, _ -> i != index }
                                draft = draft.copy(
                                    bannerImageUrls = updated,
                                    bannerImageUrl = updated.firstOrNull().orEmpty()
                                )
                            }) { Icon(Icons.Default.DeleteOutline, "Remove banner", tint = BrandRed) }
                        }
                    }
                }
                Text("Customers see these as one auto-sliding banner. No separate banner icon is created.", color = TextSecondary, fontSize = 10.sp)
            }

            Text("Mascot control", fontWeight = FontWeight.Bold)
            Text("Set a different JANU pose for each important customer/admin surface. Blank means the built-in branded pose is used.", color = TextSecondary, fontSize = 10.sp)
            val mascotSlots = listOf(
                Triple("Home", draft.mascotHomeImageUrl, "home"),
                Triple("Offers", draft.mascotOffersImageUrl, "offers"),
                Triple("Menu", draft.mascotMenuImageUrl, "menu"),
                Triple("Checkout", draft.mascotCheckoutImageUrl, "checkout"),
                Triple("Success", draft.mascotSuccessImageUrl, "success"),
                Triple("Profile", draft.mascotProfileImageUrl, "profile"),
                Triple("Admin Studio", draft.mascotAdminImageUrl, "admin")
            )
            mascotSlots.forEach { (label, url, slot) ->
                Surface(color = ElevatedNavy.copy(alpha = .55f), contentColor = White, shape = RoundedCornerShape(15.dp)) {
                    Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        JicMascot(url, when (slot) {
                            "home" -> R.drawable.mascot_peek
                            "offers" -> R.drawable.mascot_offer
                            "menu" -> R.drawable.mascot_scoop
                            "checkout" -> R.drawable.mascot_thumbs
                            "success" -> R.drawable.mascot_wave
                            "profile" -> R.drawable.mascot_wave
                            else -> R.drawable.mascot_tub
                        }, label, Modifier.size(58.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(label, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            Text(if (url.isBlank()) "Built-in pose" else "Custom pose selected", color = TextSecondary, fontSize = 9.sp)
                        }
                        OutlinedButton(onClick = { picking = "mascot:$slot"; picker.launch(arrayOf("image/*")) }) { Text("Change", fontSize = 10.sp) }
                    }
                }
            }
            Text("Home experience", fontWeight = FontWeight.Bold)

            OutlinedTextField(
                value = draft.heroTitle,
                onValueChange = { draft = draft.copy(heroTitle = it) },
                label = { Text("English hero title") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = draft.heroSubtitle,
                onValueChange = { draft = draft.copy(heroSubtitle = it) },
                label = { Text("English hero subtitle") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = draft.heroTitleTa,
                onValueChange = { draft = draft.copy(heroTitleTa = it) },
                label = { Text("Tamil hero title") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = draft.heroSubtitleTa,
                onValueChange = { draft = draft.copy(heroSubtitleTa = it) },
                label = { Text("Tamil hero subtitle") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = draft.heroTitleSi,
                onValueChange = { draft = draft.copy(heroTitleSi = it) },
                label = { Text("Sinhala hero title") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = draft.heroSubtitleSi,
                onValueChange = { draft = draft.copy(heroSubtitleSi = it) },
                label = { Text("Sinhala hero subtitle") },
                modifier = Modifier.fillMaxWidth()
            )

            Text("Default content language", fontWeight = FontWeight.Bold)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf("en" to "English", "ta" to "தமிழ்", "si" to "සිංහල").forEachIndexed { index, pair ->
                    SegmentedButton(
                        selected = draft.defaultLanguage == pair.first,
                        onClick = { draft = draft.copy(defaultLanguage = pair.first) },
                        shape = SegmentedButtonDefaults.itemShape(index, 3),
                        label = { Text(pair.second, maxLines = 1, fontSize = 11.sp) }
                    )
                }
            }

            Text("Store & fulfilment", fontWeight = FontWeight.Bold)

            Surface(color = if (draft.acceptingOrders) Gold.copy(alpha = .10f) else BrandRed.copy(alpha = .12f), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(if (draft.acceptingOrders) "Ordering is LIVE" else "Ordering is PAUSED", fontWeight = FontWeight.Black, color = if (draft.acceptingOrders) Gold else BrandRed)
                            Text("Emergency control for stock, staffing or temporary closure.", color = TextSecondary, fontSize = 11.sp)
                        }
                        Switch(checked = draft.acceptingOrders, onCheckedChange = { draft = draft.copy(acceptingOrders = it) })
                    }
                    OutlinedTextField(
                        value = draft.temporaryClosureMessage,
                        onValueChange = { draft = draft.copy(temporaryClosureMessage = it.take(180)) },
                        label = { Text("Closure message shown to customers") },
                        enabled = !draft.acceptingOrders,
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Pickup")
                    Text("Customers can collect orders.", color = TextSecondary, fontSize = 11.sp)
                }
                Switch(
                    checked = draft.pickupEnabled,
                    onCheckedChange = { draft = draft.copy(pickupEnabled = it) }
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Delivery")
                    Text("Show delivery at checkout.", color = TextSecondary, fontSize = 11.sp)
                }
                Switch(
                    checked = draft.deliveryEnabled,
                    onCheckedChange = { draft = draft.copy(deliveryEnabled = it) }
                )
            }

            Surface(color = Color(0xFFEAF1FC), contentColor = MidnightNavy, shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Scheduled orders", fontWeight = FontWeight.Bold)
                            Text("Let customers reserve a preparation slot instead of ordering immediately.", color = TextSecondary, fontSize = 10.sp)
                        }
                        Switch(checked = draft.scheduledOrdersEnabled, onCheckedChange = { draft = draft.copy(scheduledOrdersEnabled = it) })
                    }
                    if (draft.scheduledOrdersEnabled) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = leadMinutesText,
                                onValueChange = { if (it.length <= 6 && it.all { c -> c in '0'..'9' }) leadMinutesText = it },
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                                label = { Text("Lead time (min)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = horizonDaysText,
                                onValueChange = { if (it.length <= 6 && it.all { c -> c in '0'..'9' }) horizonDaysText = it },
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                                label = { Text("Booking window (days)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = ordersPerSlotText,
                                onValueChange = { if (it.length <= 6 && it.all { c -> c in '0'..'9' }) ordersPerSlotText = it },
                                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
                                label = { Text("Orders / slot") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (scheduleLimits == null) {
                                Text("Enter 30–240 minutes, 1–14 days, and 1–50 orders per slot.", color = BrandRed, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = feeText,
                onValueChange = {
                    feeText = it.filter { c -> c.isDigit() }
                    draft = draft.copy(deliveryFee = feeText.toIntOrNull() ?: 0)
                },
                label = { Text("Delivery fee (Rs.)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = minimumText,
                onValueChange = {
                    minimumText = it.filter { c -> c.isDigit() }
                    draft = draft.copy(minimumOrder = minimumText.toIntOrNull() ?: 0)
                },
                label = { Text("Minimum order (Rs.)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("Automatic distance-based delivery", fontWeight = FontWeight.Bold)
            Text("Set the store GPS point and pricing. Customers will receive a fee based on their location; pickup-only products automatically disable delivery.", color = TextSecondary, fontSize = 11.sp)
            OutlinedTextField(value = baseFeeText, onValueChange = { baseFeeText = it.filter { c -> c.isDigit() }; draft = draft.copy(deliveryBaseFee = baseFeeText.toIntOrNull() ?: 0) }, label = { Text("Base delivery fee (Rs.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = perKmText, onValueChange = { perKmText = it.filter { c -> c.isDigit() }; draft = draft.copy(deliveryPerKm = perKmText.toIntOrNull() ?: 0) }, label = { Text("Price per km (Rs.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = freeAboveText, onValueChange = { freeAboveText = it.filter { c -> c.isDigit() }; draft = draft.copy(deliveryFreeAbove = freeAboveText.toIntOrNull() ?: 0) }, label = { Text("Free delivery above (Rs., 0 = off)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = maxKmText, onValueChange = { maxKmText = it.filter { c -> c.isDigit() || c == '.' }; draft = draft.copy(deliveryMaxKm = maxKmText.toDoubleOrNull() ?: 0.0) }, label = { Text("Maximum delivery distance (km, 0 = unlimited)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = latText, onValueChange = { latText = it; draft = draft.copy(storeLatitude = latText.toDoubleOrNull() ?: 0.0) }, label = { Text("Store latitude") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = lngText, onValueChange = { lngText = it; draft = draft.copy(storeLongitude = lngText.toDoubleOrNull() ?: 0.0) }, label = { Text("Store longitude") }, singleLine = true, modifier = Modifier.weight(1f))
            }

            OutlinedTextField(
                value = draft.storePhone,
                onValueChange = { draft = draft.copy(storePhone = it) },
                label = { Text("Store phone") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = draft.storeAddress,
                onValueChange = { draft = draft.copy(storeAddress = it) },
                label = { Text("Store address") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Text("Payment methods", fontWeight = FontWeight.Bold)
            AdminToggle("Cash on delivery", draft.cashOnDelivery) { draft = draft.copy(cashOnDelivery = it) }
            AdminToggle("Cash at store", draft.cashOnPickup) { draft = draft.copy(cashOnPickup = it) }
            AdminToggle("Bank transfer / deposit", draft.bankTransfer) { draft = draft.copy(bankTransfer = it) }
            AdminToggle("Card payment", draft.cardPayment) { draft = draft.copy(cardPayment = it) }
            AdminToggle("Online payment", draft.onlinePayment) { draft = draft.copy(onlinePayment = it) }
            if (draft.bankTransfer) {
                Text("Bank transfer details", fontWeight = FontWeight.Bold)
                OutlinedTextField(value = draft.bankName, onValueChange = { draft = draft.copy(bankName = it) }, label = { Text("Bank name") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = draft.bankAccountName, onValueChange = { draft = draft.copy(bankAccountName = it) }, label = { Text("Account holder name") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = draft.bankAccountNumber, onValueChange = { draft = draft.copy(bankAccountNumber = it) }, label = { Text("Account number") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = draft.bankBranch, onValueChange = { draft = draft.copy(bankBranch = it) }, label = { Text("Branch") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = draft.bankInstructions, onValueChange = { draft = draft.copy(bankInstructions = it) }, label = { Text("Transfer instructions") }, minLines = 2, modifier = Modifier.fillMaxWidth())
            }

            Text("Customer heads-up", fontWeight = FontWeight.Bold)
            Surface(color = Gold.copy(alpha = .10f), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Non-blocking pop-up", fontWeight = FontWeight.Black)
                            Text("A small dismissible message can highlight time-sensitive products, offers or store updates without stopping checkout.", color = TextSecondary, fontSize = 10.sp)
                        }
                        Switch(checked = draft.announcementEnabled, onCheckedChange = { draft = draft.copy(announcementEnabled = it) })
                    }
                    OutlinedTextField(
                        value = draft.announcementTitle,
                        onValueChange = { draft = draft.copy(announcementTitle = it.take(70)) },
                        label = { Text("Pop-up title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draft.announcement,
                        onValueChange = { draft = draft.copy(announcement = it.take(220)) },
                        label = { Text("English message") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
            OutlinedTextField(
                value = draft.announcementTa,
                onValueChange = { draft = draft.copy(announcementTa = it) },
                label = { Text("Tamil announcement") },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = draft.announcementSi,
                onValueChange = { draft = draft.copy(announcementSi = it) },
                label = { Text("Sinhala announcement") },
                modifier = Modifier.fillMaxWidth()
            )
                }
            }

            if (!BuildConfig.USE_FIREBASE) {
                HorizontalDivider()
                Text("Festival themes · demo only", color = RoyalBlue, fontWeight = FontWeight.Black)
                Text("Saved on this device only. It does not control the website, ERP or live app.", color = TextSecondary, fontSize = 12.sp)
                AdminToggle("Schedule a festival", draft.festivalEnabled) { draft = draft.copy(festivalEnabled = it) }
                AdminToggle("Repeat Halloween and Christmas", draft.festivalAutoFixed) { draft = draft.copy(festivalAutoFixed = it) }
                if (draft.festivalEnabled) {
                    Text("Choose a festival", fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(festivalGreetings.keys.toList()) { theme ->
                            FilterChip(selected = draft.festivalTheme == theme, onClick = { draft = draft.copy(festivalTheme = theme) }, label = { Text(festivalGreetings.getValue(theme)) })
                        }
                    }
                    OutlinedTextField(value = draft.festivalStartDate, onValueChange = { draft = draft.copy(festivalStartDate = it.take(10)) }, label = { Text("Festival date · YYYY-MM-DD") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = draft.festivalEndDate, onValueChange = { draft = draft.copy(festivalEndDate = it.take(10)) }, label = { Text("End date · YYYY-MM-DD") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("The theme starts 7 days before the festival date. Dates use Sri Lanka time; confirm them each year. Scheduled festivals take priority.", color = TextSecondary, fontSize = 12.sp)
                    festivalScheduleError(draft)?.let { Text(it, color = BrandRed, fontSize = 12.sp) }
                    if (draft.festivalTheme in festivalGreetings) FestivalDemoBanner(draft.festivalTheme)
                }
            }

            Button(
                onClick = {
                    val limits = scheduleLimits
                    if (!draft.scheduledOrdersEnabled || limits != null) {
                        onSave(if (draft.scheduledOrdersEnabled && limits != null) draft.copy(
                            scheduleLeadMinutes = limits.leadMinutes,
                            scheduleHorizonDays = limits.horizonDays,
                            maxScheduledOrdersPerSlot = limits.ordersPerSlot
                        ) else draft)
                    }
                },
                enabled = (!draft.scheduledOrdersEnabled || scheduleLimits != null) &&
                    (BuildConfig.USE_FIREBASE || festivalScheduleError(draft) == null),
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = White, contentColor = MidnightNavy)
            ) {
                Icon(Icons.Default.Save, null)
                Spacer(Modifier.width(8.dp))
                Text("SAVE ALL BRAND SETTINGS", fontWeight = FontWeight.Black)
            }
        }
    }
}

@Composable
private fun AdminPulseMetric(label: String, value: Any, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, color = Navy.copy(alpha = .96f), shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(10.dp)) {
            Text(value.toString(), color = GoldSoft, fontWeight = FontWeight.Black, fontSize = 15.sp, maxLines = 1)
            Text(label, color = White.copy(alpha = .9f), fontSize = 9.sp)
        }
    }
}

@Composable
private fun AdminToggle(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun AdminOrderRow(
    order: CustomerOrder,
    onStatusChange: (OrderStatus) -> Unit,
    onPaymentReview: (PaymentStatus, String, Long?, String) -> Unit
) {
    var expanded by remember(order.status) { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = Navy, contentColor = White),
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(order.orderNumber, fontWeight = FontWeight.Black)
                    Text(
                        "${order.items.size} line items • ${order.fulfilmentType.name.replace('_', ' ')}",
                        color = TextSecondary,
                        fontSize = 11.sp
                    )
                    if (order.fulfilmentType == FulfilmentType.DELIVERY && order.deliveryAddress.isNotBlank()) Text(order.deliveryAddress, color = TextSecondary, fontSize = 11.sp, maxLines = 2)
                    if (order.fulfilmentType == FulfilmentType.DELIVERY && order.deliveryDistanceKm > 0) Text("Distance ${String.format("%.1f", order.deliveryDistanceKm)} km • Delivery Rs. ${order.deliveryFee}", color = Gold, fontSize = 10.sp)
                    order.scheduledStartAt?.let { startAt ->
                        if (order.timingType == OrderTimingType.SCHEDULED) {
                            val formatted = java.text.SimpleDateFormat("EEE, d MMM • h:mm a", java.util.Locale.getDefault()).format(java.util.Date(startAt))
                            Text("Scheduled • $formatted", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Text("Rs. ${order.total}", color = Gold, fontWeight = FontWeight.Black)
            }

            if (order.paymentMethod == PaymentMethod.BANK_TRANSFER) {
                BankEvidencePanel(order, onPaymentReview)
            }

            Box {
                OutlinedButton(onClick = { expanded = true }) {
                    Text(order.status.name.replace('_', ' '), fontSize = 11.sp)
                    Icon(Icons.Default.ExpandMore, null)
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    OrderStatus.entries.forEach { status ->
                        DropdownMenuItem(
                            text = { Text(status.name.replace('_', ' ')) },
                            onClick = {
                                expanded = false
                                onStatusChange(status)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminPromotionRow(
    promotion: Promotion,
    onEdit: () -> Unit,
    onToggle: () -> Unit
) {
    Surface(color = Color.White, shape = RoundedCornerShape(20.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.LocalOffer, null, tint = Gold)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(promotion.title, fontWeight = FontWeight.Bold)
                Text(
                    if (promotion.percentage > 0)
                        "${promotion.description} • ${promotion.percentage}% off"
                    else promotion.description,
                    color = TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 2
                )
                Text(
                    if (promotion.endsAt == Long.MAX_VALUE) "No expiry" else "${formatPromotionWindow(promotion)} • ${promotionCountdown(promotion.endsAt)}",
                    color = if (isPromotionCurrentlyActive(promotion)) RoyalBlue else BrandRed,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
            IconButton(onClick = onToggle) {
                Icon(
                    if (promotion.active) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                    null,
                    tint = if (promotion.active) Color(0xFF63E6A5) else TextSecondary
                )
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Default.Edit, null)
            }
        }
    }
}

@Composable
private fun PromotionEditorDialog(
    initial: Promotion,
    creating: Boolean,
    onDismiss: () -> Unit,
    onSave: (Promotion) -> Unit
) {
    var draft by remember(initial.id) { mutableStateOf(initial) }
    var percentageText by remember(initial.id) { mutableStateOf(initial.percentage.toString()) }
    val context = LocalContext.current

    fun chooseDateTime(initialMillis: Long, onResult: (Long) -> Unit) {
        val calendar = Calendar.getInstance().apply {
            timeInMillis = if (initialMillis > 0L && initialMillis != Long.MAX_VALUE) initialMillis else System.currentTimeMillis()
        }
        DatePickerDialog(
            context,
            { _, year, month, day ->
                TimePickerDialog(
                    context,
                    { _, hour, minute ->
                        calendar.set(year, month, day, hour, minute, 0)
                        calendar.set(Calendar.MILLISECOND, 0)
                        onResult(calendar.timeInMillis)
                    },
                    calendar.get(Calendar.HOUR_OF_DAY),
                    calendar.get(Calendar.MINUTE),
                    false
                ).show()
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH)
        ).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (creating) "Create Campaign" else "Edit Campaign") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = draft.title,
                    onValueChange = { draft = draft.copy(title = it) },
                    label = { Text("Campaign title") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draft.description,
                    onValueChange = { draft = draft.copy(description = it) },
                    label = { Text("Description") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = percentageText,
                    onValueChange = {
                        percentageText = it.filter { c -> c.isDigit() }
                        draft = draft.copy(percentage = percentageText.toIntOrNull() ?: 0)
                    },
                    label = { Text("Discount percentage") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draft.minimumSpend.toString(),
                    onValueChange = { draft = draft.copy(minimumSpend = it.filter { c -> c.isDigit() }.toIntOrNull() ?: 0) },
                    label = { Text("Minimum spend (Rs., 0 = no minimum)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Offer timing", fontWeight = FontWeight.Black, color = RoyalBlue, fontSize = 13.sp)
                Surface(color = Color(0xFFF5F7FB), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Starts", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                Text(if (draft.startsAt > 0L) formatPromotionWindow(draft).substringBefore(" → ") else "Immediately", color = TextSecondary, fontSize = 10.sp)
                            }
                            OutlinedButton(onClick = { chooseDateTime(draft.startsAt) { draft = draft.copy(startsAt = it) } }) { Text("Choose") }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Ends", fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                Text(if (draft.endsAt == Long.MAX_VALUE) "No expiry" else formatPromotionWindow(draft).substringAfter(" → "), color = TextSecondary, fontSize = 10.sp)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                OutlinedButton(onClick = { chooseDateTime(if (draft.endsAt == Long.MAX_VALUE) System.currentTimeMillis() + 7L * 24L * 60L * 60L * 1000L else draft.endsAt) { draft = draft.copy(endsAt = it) } }) { Text("Choose") }
                                IconButton(onClick = { draft = draft.copy(endsAt = Long.MAX_VALUE) }) { Icon(Icons.Default.EventBusy, "No expiry", tint = TextSecondary) }
                            }
                        }
                    }
                }
                if (draft.endsAt != Long.MAX_VALUE && draft.endsAt <= draft.startsAt) {
                    Text("End time must be after the start time.", color = BrandRed, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Active", Modifier.weight(1f))
                    Switch(
                        checked = draft.active,
                        onCheckedChange = { draft = draft.copy(active = it) }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (draft.title.isNotBlank() && (draft.endsAt == Long.MAX_VALUE || draft.endsAt > draft.startsAt)) {
                        onSave(
                            if (creating)
                                draft.copy(id = "promo-${System.currentTimeMillis()}")
                            else draft
                        )
                    }
                }
            ) {
                Text("Save Campaign")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun AdminMetric(
    label: String,
    value: Int,
    modifier: Modifier = Modifier
) {

    Card(
        modifier = modifier,
        colors =
            CardDefaults.cardColors(
                containerColor = ElevatedNavy,
                contentColor = White
            ),
        shape =
            RoundedCornerShape(18.dp)
    ) {

        Column(
            Modifier.padding(13.dp)
        ) {

            Text(
                label,
                color = White.copy(alpha = .9f),
                fontSize = 10.sp
            )

            Text(
                value.toString(),
                fontSize = 25.sp,
                fontWeight =
                    FontWeight.Black
            )
        }
    }
}

@Composable
private fun AdminProductRow(
    product: Product,
    onEdit: () -> Unit,
    onToggle: () -> Unit,
    onArchive: () -> Unit
) {

    Card(
        colors =
            CardDefaults.cardColors(
                containerColor = Color.White
            ),
        shape =
            RoundedCornerShape(22.dp)
    ) {

        Column(
            Modifier.padding(11.dp)
        ) {

            Row(
                verticalAlignment =
                    Alignment.CenterVertically
            ) {

                ProductImage(
                    product,
                    Modifier
                        .size(66.dp)
                        .clip(
                            RoundedCornerShape(15.dp)
                        )
                )

                Spacer(
                    Modifier.width(11.dp)
                )

                Column(
                    Modifier.weight(1f)
                ) {

                    Text(
                        product.name,
                        fontWeight =
                            FontWeight.Bold
                    )

                    Text(
                        "Rs. ${product.price} • ${product.flavour}",
                        color = RoyalBlue,
                        fontSize = 12.sp
                    )

                    Text(
                        when {
                            !product.available -> "PAUSED"
                            product.stockManaged && product.stockQuantity <= 0 -> "SOLD OUT"
                            product.stockManaged && product.stockQuantity <= product.lowStockThreshold -> "LOW STOCK • ${product.stockQuantity}"
                            else -> "LIVE"
                        },
                        color = when {
                            !product.available -> BrandRed
                            product.stockManaged && product.stockQuantity <= 0 -> BrandRed
                            product.stockManaged && product.stockQuantity <= product.lowStockThreshold -> Gold
                            else -> Color(0xFF63E6A5)
                        },
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black
                    )
                }

                if (product.stockManaged) {
                    AssistChip(
                        onClick = onEdit,
                        label = { Text("${product.stockQuantity} in stock", fontSize = 9.sp) },
                        leadingIcon = { Icon(Icons.Default.Inventory2, null, modifier = Modifier.size(15.dp)) }
                    )
                }

                IconButton(
                    onClick = onEdit
                ) {

                    Icon(
                        Icons.Default.Edit,
                        null
                    )
                }
            }

            Row(
                horizontalArrangement =
                    Arrangement.spacedBy(7.dp),
                modifier =
                    Modifier.horizontalScroll(
                        rememberScrollState()
                    )
            ) {

                AssistChip(

                    onClick = onToggle,

                    label = {
                        Text(
                            if (product.available)
                                "Pause"
                            else
                                "Activate",
                            fontSize = 11.sp
                        )
                    },

                    leadingIcon = {

                        Icon(
                            if (product.available)
                                Icons.Default.Pause
                            else
                                Icons.Default.PlayArrow,
                            null
                        )
                    }
                )

                AssistChip(

                    onClick = onEdit,

                    label = {
                        Text(
                            "Edit product",
                            fontSize = 11.sp
                        )
                    },

                    leadingIcon = {

                        Icon(
                            Icons.Default.Tune,
                            null
                        )
                    }
                )

                AssistChip(

                    onClick = onArchive,

                    label = {
                        Text(
                            "Archive",
                            fontSize = 11.sp
                        )
                    },

                    leadingIcon = {

                        Icon(
                            Icons.Default.Archive,
                            null
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun ProductEditorDialog(
    initial: Product,
    creating: Boolean,
    onDismiss: () -> Unit,
    onSave: (Product) -> Unit
) {
    val context = LocalContext.current
    var draft by remember(initial.id) { mutableStateOf(initial) }
    var priceText by remember(initial.id) { mutableStateOf(initial.price.toString()) }
    var stockText by remember(initial.id) { mutableStateOf(initial.stockQuantity.toString()) }
    var thresholdText by remember(initial.id) { mutableStateOf(initial.lowStockThreshold.toString()) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            draft = draft.copy(imageUrl = uri.toString())
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (creating) "Add New Scoop" else "Edit Scoop") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                if (draft.imageUrl.isNotBlank()) {
                    ProductImage(
                        draft,
                        Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(18.dp))
                    )
                } else {
                    Surface(color = ElevatedNavy, shape = RoundedCornerShape(18.dp)) {
                        Box(Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
                            Text("🍦", fontSize = 42.sp)
                        }
                    }
                }

                OutlinedButton(
                    onClick = { picker.launch(arrayOf("image/*")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.AddPhotoAlternate, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Replace product photo")
                }

                OutlinedTextField(
                    value = draft.name,
                    onValueChange = { draft = draft.copy(name = it) },
                    label = { Text("Product name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { value ->
                        priceText = value.filter(Char::isDigit)
                        draft = draft.copy(price = priceText.toIntOrNull() ?: 0)
                    },
                    label = { Text("Price (Rs.)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draft.description,
                    onValueChange = { draft = draft.copy(description = it) },
                    label = { Text("Description") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draft.flavour,
                    onValueChange = { draft = draft.copy(flavour = it) },
                    label = { Text("Flavour") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = draft.category,
                    onValueChange = { draft = draft.copy(category = it) },
                    label = { Text("Category") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Inventory", fontWeight = FontWeight.Bold, color = Gold)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Track stock for this product", fontWeight = FontWeight.Bold)
                        Text("Prevents confirmed orders from exceeding available stock.", color = TextSecondary, fontSize = 10.sp)
                    }
                    Switch(checked = draft.stockManaged, onCheckedChange = { draft = draft.copy(stockManaged = it) })
                }
                if (draft.stockManaged) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedTextField(
                            value = stockText,
                            onValueChange = { value ->
                                stockText = value.filter(Char::isDigit)
                                draft = draft.copy(stockQuantity = stockText.toIntOrNull() ?: 0)
                            },
                            label = { Text("Stock") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = thresholdText,
                            onValueChange = { value ->
                                thresholdText = value.filter(Char::isDigit)
                                draft = draft.copy(lowStockThreshold = thresholdText.toIntOrNull() ?: 0)
                            },
                            label = { Text("Low alert") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Text("Tamil content", fontWeight = FontWeight.Bold, color = Gold)
                OutlinedTextField(draft.nameTa, { draft = draft.copy(nameTa = it) }, label = { Text("Tamil product name") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(draft.descriptionTa, { draft = draft.copy(descriptionTa = it) }, label = { Text("Tamil description") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(draft.flavourTa, { draft = draft.copy(flavourTa = it) }, label = { Text("Tamil flavour") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(draft.categoryTa, { draft = draft.copy(categoryTa = it) }, label = { Text("Tamil category") }, modifier = Modifier.fillMaxWidth())

                Text("Product fulfilment & options", fontWeight = FontWeight.Bold, color = Gold)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Available for delivery", Modifier.weight(1f))
                    Switch(checked = draft.deliveryAvailable, onCheckedChange = { draft = draft.copy(deliveryAvailable = it) })
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Customer must choose a flavour", Modifier.weight(1f))
                    Switch(checked = draft.flavourRequired, onCheckedChange = { draft = draft.copy(flavourRequired = it) })
                }
                OutlinedTextField(
                    value = draft.flavourOptions.joinToString(", "),
                    onValueChange = { value -> draft = draft.copy(flavourOptions = value.split(",").map { it.trim() }.filter(String::isNotBlank)) },
                    label = { Text("Flavour choices (comma separated, optional)") },
                    placeholder = { Text("Vanilla, Chocolate, Strawberry") },
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Sinhala content", fontWeight = FontWeight.Bold, color = Gold)
                OutlinedTextField(draft.nameSi, { draft = draft.copy(nameSi = it) }, label = { Text("Sinhala product name") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(draft.descriptionSi, { draft = draft.copy(descriptionSi = it) }, label = { Text("Sinhala description") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(draft.flavourSi, { draft = draft.copy(flavourSi = it) }, label = { Text("Sinhala flavour") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(draft.categorySi, { draft = draft.copy(categorySi = it) }, label = { Text("Sinhala category") }, modifier = Modifier.fillMaxWidth())

                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Available", Modifier.weight(1f))
                    Switch(checked = draft.available, onCheckedChange = { draft = draft.copy(available = it) })
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Featured on Home", Modifier.weight(1f))
                    Switch(checked = draft.featured, onCheckedChange = { draft = draft.copy(featured = it) })
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Popular scoop", Modifier.weight(1f))
                    Switch(checked = draft.popular, onCheckedChange = { draft = draft.copy(popular = it) })
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                if (draft.name.isNotBlank() && draft.price > 0 && (!draft.flavourRequired || draft.flavourOptions.isNotEmpty())) {
                    onSave(if (creating) draft.copy(id = "product-${System.currentTimeMillis()}") else draft)
                }
            }) { Text("Save Changes") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

