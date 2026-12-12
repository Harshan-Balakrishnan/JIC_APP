@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.janushan.icecream.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import coil3.compose.AsyncImage
import com.janushan.icecream.BuildConfig
import com.janushan.icecream.R
import com.janushan.icecream.domain.model.*
import com.janushan.icecream.domain.model.isPurchasable
import com.janushan.icecream.domain.pricing.CartPricing
import com.janushan.icecream.ui.components.JanushanLogo
import com.janushan.icecream.ui.components.ProductImage
import com.janushan.icecream.ui.theme.*
import java.util.Calendar
import kotlinx.coroutines.delay

// ============================================================
// JANUSHAN V10 — STOREFRONT DESIGN SYSTEM
// Purpose: warm, photographic, premium, easy to scan.
// Royal blue is reserved for brand moments and primary actions;
// cream/white carries most of the information.
// ============================================================

private val V10Page = Color(0xFFF7F9FC)
private val V10Card = Color(0xFFFFFFFF)
private val V10Cream = Color(0xFFF0F4FA)
private val V10Blue = Color(0xFF0B2F6B)
private val V10BlueDeep = Color(0xFF071B49)
private val V10BlueSoft = Color(0xFFE7EDF7)
private val V10Ink = Color(0xFF111C31)
private val V10Muted = Color(0xFF657187)
private val V10Line = Color(0xFFD5DEEA)
private val V10Green = Color(0xFF168A4C)
private val V10Red = Color(0xFFD92842)
private val V10Gold = Color(0xFFC99535)

// Local storefront helper. The app-level helper in JanushanApp.kt is private
// to that file, so V9Design must not reference it directly.
private fun isPromotionCurrentlyActive(
    promo: Promotion,
    now: Long = System.currentTimeMillis()
): Boolean =
    promo.active && now >= promo.startsAt && now <= promo.endsAt

private fun v10PromotionCountdown(endsAt: Long, now: Long = System.currentTimeMillis()): String {
    val remaining = (endsAt - now).coerceAtLeast(0L)
    val minutes = remaining / 60_000L
    val days = minutes / (60L * 24L)
    val hours = (minutes / 60L) % 24L
    val mins = minutes % 60L
    return when {
        remaining == 0L -> "Offer ended"
        days > 0 -> "Ends in ${days}d ${hours}h"
        hours > 0 -> "Ends in ${hours}h ${mins}m"
        else -> "Ends in ${mins.coerceAtLeast(1)}m"
    }
}

@Composable
fun V8Background(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "v10-page-motion")
    val drift by transition.animateFloat(
        initialValue = -0.025f,
        targetValue = 0.025f,
        animationSpec = infiniteRepeatable(
            tween(6500, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "drift"
    )

    Canvas(modifier.background(V10Page)) {
        val w = size.width
        val h = size.height
        drawRect(Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFF2F5FA))))
        drawCircle(
            brush = Brush.radialGradient(listOf(Color(0xFFB7D4FF).copy(alpha = 0.22f), Color.Transparent)),
            radius = w * 0.46f,
            center = Offset(w * 1.0f, h * (0.08f + drift))
        )
        drawCircle(
            brush = Brush.radialGradient(listOf(Color(0xFFFFE3A7).copy(alpha = 0.16f), Color.Transparent)),
            radius = w * 0.34f,
            center = Offset(w * 0.02f, h * (0.58f - drift))
        )
        drawOval(
            brush = Brush.radialGradient(listOf(Color.White.copy(alpha = 0.82f), Color.Transparent)),
            topLeft = Offset(-w * 0.08f, h * 0.26f),
            size = androidx.compose.ui.geometry.Size(w * 1.12f, h * 0.22f)
        )
        val bubbles = listOf(.10f to .18f, .90f to .31f, .22f to .72f, .78f to .60f, .58f to .84f)
        bubbles.forEachIndexed { i, p ->
            drawCircle(
                color = Color.White.copy(alpha = 0.26f),
                radius = w * (0.008f + i * 0.003f),
                center = Offset(w * p.first, h * (p.second + drift * (i + 1) * 0.55f))
            )
        }
    }
}

@Composable
private fun V10Greeting(): String {
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    return when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Late-night craving?"
    }
}

@Composable
private fun V10TopBar(state: AppUiState, onCart: () -> Unit) {
    val cartCount = state.cart.sumOf { it.quantity }
    val scale by animateFloatAsState(
        targetValue = if (cartCount > 0) 1.06f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 600f),
        label = "cart-scale"
    )
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // The in-app home brand mark uses the transparent local logo so the full artwork
        // sits naturally on the page instead of looking trapped inside another card.
        Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
            JanushanLogo(Modifier.fillMaxSize(), "")
        }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
            Text(
                if (!state.customerIsAnonymous && state.customerDisplayName.isNotBlank() && state.customerDisplayName != "Guest")
                    "Hi, ${state.customerDisplayName.take(18)}"
                else V10Greeting(),
                color = V10Muted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                "JANUSHAN ICE CREAM",
                color = V10Ink,
                fontSize = 17.sp,
                fontWeight = FontWeight.Black,
                maxLines = 1
            )
            Text("A scoop of happiness • Since 2004", color = V10Blue, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
        BadgedBox(
            badge = { if (cartCount > 0) Badge(containerColor = V10Red) { Text(cartCount.toString()) } }
        ) {
            FilledTonalIconButton(
                onClick = onCart,
                modifier = Modifier.size(48.dp).scale(scale),
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = V10Blue,
                    contentColor = White
                )
            ) {
                Icon(Icons.Default.ShoppingBag, contentDescription = "Open cart")
            }
        }
    }
}

@Composable
private fun V10Search(query: String, onQuery: (String) -> Unit, onBrowse: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQuery,
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            placeholder = { Text("What are you craving?", color = V10Muted, fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Default.Search, null, tint = V10Blue) },
            trailingIcon = {
                if (query.isNotBlank()) {
                    IconButton(onClick = { onQuery("") }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear", tint = V10Muted)
                    }
                }
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = White,
                unfocusedContainerColor = White,
                focusedTextColor = V10Ink,
                unfocusedTextColor = V10Ink,
                focusedBorderColor = V10Gold,
                unfocusedBorderColor = V10Line,
                cursorColor = V10Blue
            )
        )
        androidx.compose.animation.AnimatedVisibility(
            visible = query.isNotBlank(),
            enter = fadeIn() + scaleIn(),
            exit = fadeOut()
        ) {
            AssistChip(
                onClick = onBrowse,
                label = { Text("See matching products", fontWeight = FontWeight.Black, fontSize = 10.sp) },
                leadingIcon = { Icon(Icons.Default.ArrowForward, null, modifier = Modifier.size(15.dp)) },
                colors = AssistChipDefaults.assistChipColors(containerColor = V10Gold, labelColor = V10Ink, leadingIconContentColor = V10Ink),
                border = null
            )
        }
    }
}

@Composable
private fun V10MilkWave(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(34.dp)) {
        val path = Path()
        val h = size.height
        val w = size.width
        path.moveTo(0f, h)
        for (i in 0..40) {
            val x = w * i / 40f
            val y = h * (0.58f + 0.11f * kotlin.math.sin(i / 40f * kotlin.math.PI.toFloat() * 2.4f))
            path.lineTo(x, y)
        }
        path.lineTo(w, h)
        path.close()
        drawPath(path, V10Cream)
        drawCircle(Color.White.copy(alpha = 0.9f), 5.dp.toPx(), Offset(w * .28f, h * .32f))
        drawCircle(Color.White.copy(alpha = 0.8f), 3.5.dp.toPx(), Offset(w * .72f, h * .18f))
    }
}

@Composable
private fun V10Hero(
    settings: AppSettings,
    promotion: Promotion?,
    featured: Product?,
    language: String,
    onExplore: () -> Unit,
    onOffers: () -> Unit
) {
    val banners = remember(settings.bannerImageUrls, settings.bannerImageUrl, featured?.imageUrl) {
        val configured = (settings.bannerImageUrls + settings.bannerImageUrl)
            .filter { it.isNotBlank() }
            .distinct()
            .take(8)
        configured.ifEmpty {
            listOf(featured?.imageUrl?.takeIf { it.isNotBlank() } ?: "")
        }
    }
    val heroTitle = when (language.lowercase()) {
        "ta" -> settings.heroTitleTa.ifBlank { settings.heroTitle }
        "si" -> settings.heroTitleSi.ifBlank { settings.heroTitle }
        else -> settings.heroTitle
    }.ifBlank { "A Scoop of Happiness." }
    val heroSubtitle = when (language.lowercase()) {
        "ta" -> settings.heroSubtitleTa.ifBlank { settings.heroSubtitle }
        "si" -> settings.heroSubtitleSi.ifBlank { settings.heroSubtitle }
        else -> settings.heroSubtitle
    }.ifBlank { "Premium ice cream • Since 2004 • Made in Sri Lanka" }

    val listState = rememberLazyListState()
    val transition = rememberInfiniteTransition(label = "v10-hero")
    val mascotOffset by transition.animateFloat(
        initialValue = 0f,
        targetValue = -4f,
        animationSpec = infiniteRepeatable(
            tween(2600, easing = FastOutSlowInEasing),
            RepeatMode.Reverse
        ),
        label = "mascot-float"
    )

    LaunchedEffect(banners.size) {
        if (banners.size > 1) {
            var next = 0
            while (true) {
                delay(5200)
                next = (next + 1) % banners.size
                listState.animateScrollToItem(next)
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(306.dp)
                .clip(RoundedCornerShape(28.dp))
                .shadow(12.dp, RoundedCornerShape(28.dp))
        ) {
            LazyRow(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                userScrollEnabled = banners.size > 1,
                horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                itemsIndexed(banners, key = { index, value -> "$index-$value" }) { _, imageUrl ->
                    Box(Modifier.width(maxWidth).fillMaxHeight()) {
                        if (imageUrl.isBlank()) {
                            Image(
                                painter = painterResource(R.drawable.jic_banner),
                                contentDescription = "Janushan Ice Cream hero",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            AsyncImage(
                                model = imageUrl,
                                contentDescription = "Janushan Ice Cream hero",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }
                        Box(
                            Modifier.fillMaxSize().background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color(0xFF071B49).copy(alpha = .97f),
                                        Color(0xFF0B2F6B).copy(alpha = .78f),
                                        Color(0xFF071B49).copy(alpha = .12f)
                                    )
                                )
                            )
                        )
                    }
                }
            }

            Column(
                Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 19.dp, end = 138.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Surface(color = V10Gold, shape = RoundedCornerShape(50.dp)) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.AutoAwesome, null, tint = V10Ink, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(
                            if ((promotion?.percentage ?: 0) > 0) "${promotion?.percentage ?: 0}% OFF TODAY" else "A LITTLE JOY, EVERY DAY",
                            color = V10Ink,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = .4.sp
                        )
                    }
                }
                Text(
                    heroTitle,
                    color = White,
                    fontSize = 29.sp,
                    lineHeight = 34.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 3
                )
                Text(
                    heroSubtitle,
                    color = White.copy(alpha = .92f),
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    maxLines = 3
                )
                Text(
                    "VAVUNIYA • SINCE 2004",
                    color = White.copy(alpha = .78f),
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onExplore,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = White,
                            contentColor = V10BlueDeep
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp)
                    ) {
                        Icon(Icons.Default.Icecream, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Explore menu", fontSize = 10.sp, fontWeight = FontWeight.Black)
                    }
                    if (promotion != null) {
                        OutlinedButton(
                            onClick = onOffers,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, White.copy(alpha = .76f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = White),
                            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 9.dp)
                        ) {
                            Text("Offers", fontSize = 10.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }

            if (settings.mascotHomeImageUrl.isBlank()) {
                Image(
                    painter = painterResource(R.drawable.mascot_peek),
                    contentDescription = "JANU mascot",
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 6.dp, y = mascotOffset.dp)
                        .size(132.dp),
                    contentScale = ContentScale.Fit
                )
            } else {
                AsyncImage(
                    model = settings.mascotHomeImageUrl,
                    contentDescription = "JANU mascot",
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 6.dp, y = mascotOffset.dp)
                        .size(132.dp),
                    contentScale = ContentScale.Fit
                )
            }
            V10MilkWave(Modifier.align(Alignment.BottomCenter))
        }

        if (banners.size > 1) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(banners.size) { index ->
                    val selected = listState.firstVisibleItemIndex == index
                    Box(
                        Modifier
                            .padding(horizontal = 3.dp)
                            .size(if (selected) 18.dp else 6.dp, 6.dp)
                            .clip(CircleShape)
                            .background(if (selected) V10Blue else V10Blue.copy(alpha = .22f))
                    )
                }
            }
        }
    }
}

@Composable
private fun V10CategoryRail(tags: List<String>, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        V10Section("Find your next favourite")
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(end = 4.dp)
        ) {
            items(tags, key = { it }) { tag ->
                Surface(
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .clickable { onSelect(tag) },
                    color = White,
                    shape = RoundedCornerShape(50.dp),
                    border = BorderStroke(1.dp, V10Line)
                ) {
                    Row(
                        Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Icecream,
                            contentDescription = null,
                            tint = V10Blue,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            tag,
                            color = V10BlueDeep,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun V10SignatureCard(product: Product, onView: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = V10BlueDeep,
        shape = RoundedCornerShape(26.dp),
        shadowElevation = 5.dp
    ) {
        Row(Modifier.fillMaxWidth().height(178.dp)) {
            Box(Modifier.width(142.dp).fillMaxHeight()) {
                ProductImage(product, Modifier.fillMaxSize())
                Surface(
                    Modifier.align(Alignment.TopStart).padding(9.dp),
                    color = White.copy(alpha = .94f),
                    shape = RoundedCornerShape(50.dp)
                ) {
                    Text(
                        "SIGNATURE",
                        color = V10BlueDeep,
                        fontSize = 7.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = .6.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(
                        Brush.horizontalGradient(
                            listOf(V10Blue, V10BlueDeep)
                        )
                    )
                    .padding(horizontal = 13.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    "A JANUSHAN FAVOURITE",
                    color = V10Gold,
                    fontSize = 7.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = .8.sp
                )
                Text(
                    product.name,
                    color = White,
                    fontSize = 17.sp,
                    lineHeight = 20.sp,
                    fontWeight = FontWeight.Black,
                    maxLines = 2
                )
                Text(
                    product.description.ifBlank { "A little moment of happiness in every scoop." },
                    color = White.copy(alpha = .78f),
                    fontSize = 9.sp,
                    lineHeight = 13.sp,
                    maxLines = 2
                )
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Rs. ${product.price}",
                        color = White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = onView,
                        shape = RoundedCornerShape(11.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = White,
                            contentColor = V10BlueDeep
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Text("Discover", fontSize = 9.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        }
    }
}
@Composable
private fun V10QuickChoice(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed) .96f else 1f,
        animationSpec = spring(stiffness = 800f),
        label = "quick-scale"
    )
    Surface(
        modifier = modifier.scale(scale).clickable {
            pressed = true
            onClick()
        },
        color = V10Card,
        shape = RoundedCornerShape(20.dp),
        shadowElevation = 4.dp
    ) {
        Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(color = V10BlueSoft, shape = CircleShape) {
                Icon(icon, null, tint = V10Blue, modifier = Modifier.padding(9.dp).size(20.dp))
            }
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = V10Ink, fontSize = 12.sp, fontWeight = FontWeight.Black)
                Text(subtitle, color = V10Muted, fontSize = 9.sp, maxLines = 1)
            }
            Icon(Icons.Default.ChevronRight, null, tint = V10Blue.copy(alpha = .65f), modifier = Modifier.size(18.dp))
        }
    }
    LaunchedEffect(pressed) {
        if (pressed) {
            delay(110)
            pressed = false
        }
    }
}

@Composable
private fun V10Section(title: String, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = V10Ink, fontSize = 19.sp, fontWeight = FontWeight.Black)
            Box(Modifier.padding(top = 5.dp).width(28.dp).height(3.dp).clip(CircleShape).background(V10Gold))
        }
        if (action != null && onAction != null) {
            Text(action, color = V10Blue, fontSize = 9.sp, fontWeight = FontWeight.Black, modifier = Modifier.clickable(onClick = onAction))
        }
    }
}

@Composable
private fun V10ProductCard(product: Product, isFavourite: Boolean, onFavourite: () -> Unit, onClick: () -> Unit, onAdd: () -> Unit, modifier: Modifier = Modifier) {
    val favColor by animateColorAsState(if (isFavourite) V10Red else White, label = "fav")
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed) .975f else 1f, spring(stiffness = 800f), label = "product")

    Card(
        modifier = modifier.scale(scale).clickable {
            pressed = true
            onClick()
        },
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = V10Card),
        elevation = CardDefaults.cardElevation(defaultElevation = 5.dp)
    ) {
        Column {
            Box(Modifier.fillMaxWidth().height(148.dp).clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))) {
                ProductImage(product, Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, V10Ink.copy(alpha = .16f)))))
                val badge = when {
                    product.featured -> "SIGNATURE"
                    product.popular -> "POPULAR"
                    product.stockManaged && product.stockQuantity in 1..product.lowStockThreshold -> "LOW STOCK"
                    else -> null
                }
                if (badge != null) {
                    Surface(Modifier.align(Alignment.TopStart).padding(9.dp), color = if (badge == "LOW STOCK") V10Gold else White.copy(alpha = .92f), shape = RoundedCornerShape(50.dp)) {
                        Text(badge, color = V10Ink, fontSize = 7.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                    }
                }
                Surface(
                    Modifier.align(Alignment.TopEnd).padding(8.dp).clickable(onClick = onFavourite),
                    color = V10Ink.copy(alpha = .36f),
                    shape = CircleShape
                ) {
                    Icon(
                        if (isFavourite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = if (isFavourite) "Remove favourite" else "Add favourite",
                        tint = favColor,
                        modifier = Modifier.padding(8.dp).size(18.dp)
                    )
                }
                if (!product.isPurchasable) {
                    Surface(Modifier.align(Alignment.BottomStart).padding(9.dp), color = V10Red, shape = RoundedCornerShape(50.dp)) {
                        Text(if (product.stockManaged && product.stockQuantity <= 0) "Sold out" else "Unavailable", color = White, fontSize = 7.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                    }
                }
            }
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(product.name, color = V10BlueDeep, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(
                    listOf(product.flavour, product.category).filter { it.isNotBlank() }.joinToString(" • "),
                    color = V10Muted,
                    fontSize = 9.sp,
                    maxLines = 1
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Rs. ${product.price}", color = V10Blue, fontSize = 16.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                    FilledIconButton(
                        onClick = onAdd,
                        enabled = product.isPurchasable,
                        modifier = Modifier.size(36.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(containerColor = V10Blue, contentColor = White, disabledContainerColor = V10Line)
                    ) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
    LaunchedEffect(pressed) {
        if (pressed) {
            delay(100)
            pressed = false
        }
    }
}

@Composable
private fun V10Promo(promo: Promotion, onExplore: () -> Unit) {
    Surface(Modifier.width(290.dp).height(118.dp).clickable(onClick = onExplore), color = V10Card, shape = RoundedCornerShape(24.dp), shadowElevation = 4.dp) {
        Row(Modifier.fillMaxSize().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(color = V10Cream, shape = RoundedCornerShape(16.dp)) {
                Icon(Icons.Default.LocalOffer, null, tint = V10Blue, modifier = Modifier.padding(11.dp).size(22.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("LIMITED-TIME", color = V10Red, fontSize = 7.sp, fontWeight = FontWeight.Black)
                Text(promo.title.ifBlank { "A sweeter reason to visit" }, color = V10Ink, fontSize = 14.sp, fontWeight = FontWeight.Black, maxLines = 1)
                Text(promo.description.ifBlank { "Special pricing from Janushan." }, color = V10Muted, fontSize = 9.sp, lineHeight = 13.sp, maxLines = 2, modifier = Modifier.heightIn(min = 26.dp))
                Text(v10PromotionCountdown(promo.endsAt), color = V10Red, fontSize = 8.sp, fontWeight = FontWeight.Black)
            }
            if (promo.percentage > 0) {
                Surface(color = V10Gold, shape = RoundedCornerShape(12.dp)) {
                    Text("${promo.percentage}%", color = V10Ink, fontSize = 17.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp))
                }
            } else {
                Icon(Icons.Default.ChevronRight, null, tint = V10Blue)
            }
        }
    }
}

@Composable
private fun V10RewardsCard(state: AppUiState, onRewards: () -> Unit) {
    val next = ((state.rewards.balance / 200) + 1) * 200
    val progress = (state.rewards.balance.toFloat() / next.toFloat()).coerceIn(0f, 1f)
    val animated by animateFloatAsState(progress, tween(900, easing = FastOutSlowInEasing), label = "reward")
    Surface(Modifier.fillMaxWidth().clickable(onClick = onRewards), color = V10BlueDeep, shape = RoundedCornerShape(26.dp)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(68.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    drawArc(White.copy(alpha = .13f), -90f, 360f, false, style = Stroke(8.dp.toPx(), cap = StrokeCap.Round))
                    drawArc(V10Gold, -90f, 360f * animated, false, style = Stroke(8.dp.toPx(), cap = StrokeCap.Round))
                }
                Icon(Icons.Default.Star, null, tint = V10Gold, modifier = Modifier.size(25.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("SCOOPPOINTS", color = V10Gold, fontSize = 9.sp, fontWeight = FontWeight.Black)
                Text("${state.rewards.balance} points", color = White, fontSize = 19.sp, fontWeight = FontWeight.Black)
                Text(if (state.rewards.balance > 0) "${(next - state.rewards.balance).coerceAtLeast(0)} more to your next reward" else "Place an order and start earning", color = White.copy(alpha = .82f), fontSize = 9.sp)
                LinearProgressIndicator(progress = { animated }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape), color = V10Gold, trackColor = White.copy(alpha = .10f))
            }
            Icon(Icons.Default.ChevronRight, null, tint = White.copy(alpha = .7f))
        }
    }
}

@Composable
private fun V10LatestOrderCard(order: CustomerOrder, vm: AppViewModel, onCart: () -> Unit, onTrack: () -> Unit) {
    Surface(Modifier.fillMaxWidth(), color = V10Card, shape = RoundedCornerShape(24.dp), shadowElevation = 4.dp) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = V10BlueSoft, shape = CircleShape) {
                    Icon(Icons.Default.ReceiptLong, null, tint = V10Blue, modifier = Modifier.padding(9.dp).size(19.dp))
                }
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text("Your latest order", color = V10Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                    Text(order.orderNumber, color = V10Ink, fontSize = 13.sp, fontWeight = FontWeight.Black)
                }
                V10StatusPill(order.status)
            }
            Text(order.items.take(2).joinToString(" • ") { "${it.product.name} ×${it.quantity}" }, color = V10Muted, fontSize = 9.sp, maxLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Rs. ${order.total}", color = V10Blue, fontSize = 18.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = onTrack, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, V10Line), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp)) {
                    Text("Track", color = V10Blue, fontSize = 9.sp, fontWeight = FontWeight.Black)
                }
                Spacer(Modifier.width(7.dp))
                Button(onClick = { order.items.forEach { vm.add(it.product, it.quantity) }; onCart() }, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = V10Blue), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp)) {
                    Text("Again", color = White, fontSize = 9.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

@Composable
private fun V10Story() {
    Surface(color = V10Cream, shape = RoundedCornerShape(24.dp)) {
        Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(color = White, shape = CircleShape) {
                Icon(Icons.Default.HistoryEdu, null, tint = V10Blue, modifier = Modifier.padding(10.dp).size(21.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Serving Vavuniya since 2004", color = V10BlueDeep, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("Local roots. Better scoops. A reason to come back.", color = V10Muted, fontSize = 9.sp, lineHeight = 13.sp)
            }
            Text("♥", color = V10Red, fontSize = 20.sp, fontWeight = FontWeight.Black)
        }
    }
}

@Composable
private fun V10StoreCard(settings: AppSettings) {
    val context = LocalContext.current
    Surface(color = V10Card, shape = RoundedCornerShape(24.dp), shadowElevation = 4.dp) {
        Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(color = V10BlueSoft, shape = CircleShape) {
                    Icon(Icons.Default.Storefront, null, tint = V10Blue, modifier = Modifier.padding(10.dp).size(20.dp))
                }
                Spacer(Modifier.width(9.dp))
                Column(Modifier.weight(1f)) {
                    Text("Visit Janushan", color = V10Ink, fontSize = 14.sp, fontWeight = FontWeight.Black)
                    Text("Nelukkulam • Vavuniya", color = V10Muted, fontSize = 9.sp)
                }
                Surface(color = if (settings.acceptingOrders) Color(0xFFE7F7ED) else Color(0xFFFFE8EA), shape = RoundedCornerShape(50.dp)) {
                    Text(if (settings.acceptingOrders) "OPEN" else "PAUSED", color = if (settings.acceptingOrders) V10Green else V10Red, fontSize = 7.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                }
            }
            Text(settings.storeAddress, color = V10Muted, fontSize = 9.sp, lineHeight = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { contextStartDial(context, settings.storePhone) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(13.dp), border = BorderStroke(1.dp, V10Line), contentPadding = PaddingValues(vertical = 7.dp)) {
                    Icon(Icons.Default.Call, null, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(4.dp)); Text("Call", color = V10Blue, fontSize = 9.sp, fontWeight = FontWeight.Black)
                }
                Button(onClick = { contextStartMaps(context, settings.storeAddress, settings.storeLatitude, settings.storeLongitude) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(13.dp), colors = ButtonDefaults.buttonColors(containerColor = V10Blue), contentPadding = PaddingValues(vertical = 7.dp)) {
                    Icon(Icons.Default.Navigation, null, modifier = Modifier.size(15.dp)); Spacer(Modifier.width(4.dp)); Text("Directions", color = White, fontSize = 9.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

@Composable
private fun V10TrustRow() {
    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        V10Trust(Icons.Default.Lock, "Secure", Modifier.weight(1f))
        V10Trust(Icons.Default.LocalShipping, "Pickup & delivery", Modifier.weight(1f))
        V10Trust(Icons.Default.Verified, "Made with care", Modifier.weight(1f))
    }
}

@Composable
private fun RowScope.V10Trust(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, color = V10Card, shape = RoundedCornerShape(16.dp)) {
        Column(Modifier.padding(vertical = 9.dp, horizontal = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, tint = V10Blue, modifier = Modifier.size(16.dp))
            Spacer(Modifier.height(4.dp))
            Text(text, color = V10Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2)
        }
    }
}

@Composable
fun V8HomeScreen(
    state: AppUiState,
    vm: AppViewModel,
    onProduct: (String) -> Unit,
    onCart: () -> Unit,
    onExplore: () -> Unit,
    onOffers: () -> Unit,
    onRewards: () -> Unit,
    onFlavour: (String) -> Unit,
    onOrder: (String) -> Unit
) {
    val featured = state.products.firstOrNull { it.featured && it.isPurchasable } ?: state.products.firstOrNull { it.isPurchasable }
    val popular = state.products.filter { it.popular && it.isPurchasable }.sortedBy { it.displayOrder }.ifEmpty {
        state.products.filter { it.isPurchasable }.sortedBy { it.displayOrder }.take(6)
    }
    val promos = state.promotions.filter(::isPromotionCurrentlyActive).take(5)
    val latest = state.orders.firstOrNull()
    val cartCount = state.cart.sumOf { it.quantity }
    var announcementDismissed by rememberSaveable(state.settings.announcement) { mutableStateOf(false) }
    val announcementText = when (state.language) {
        "ta" -> state.settings.announcementTa.ifBlank { state.settings.announcement }
        "si" -> state.settings.announcementSi.ifBlank { state.settings.announcement }
        else -> state.settings.announcement
    }

    Box(Modifier.fillMaxSize()) {
        V8Background(Modifier.matchParentSize())
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = if (cartCount > 0) 106.dp else 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { V10TopBar(state, onCart) }
            item { V10Search(state.query, vm::search, onExplore) }

            if (!state.isOnline) {
                item {
                    Surface(color = V10Gold.copy(alpha = .16f), shape = RoundedCornerShape(14.dp)) {
                        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CloudOff, null, tint = V10Ink, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Offline mode • saved cart and favourites are still available", color = V10Ink, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (!state.settings.acceptingOrders) {
                item {
                    Surface(color = Color(0xFFFFEEF0), shape = RoundedCornerShape(14.dp)) {
                        Row(Modifier.fillMaxWidth().padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.PauseCircle, null, tint = V10Red, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Ordering is temporarily paused", color = V10Red, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                Text(state.settings.temporaryClosureMessage, color = V10Muted, fontSize = 9.sp)
                            }
                        }
                    }
                }
            }

            item { V10Hero(state.settings, promos.firstOrNull(), onExplore, onOffers) }

            item {
                V10Section("Order in seconds")
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    V10QuickChoice(Icons.Default.ShoppingBag, "Pickup", "Ready when you arrive", onExplore)
                    V10QuickChoice(Icons.Default.DeliveryDining, "Delivery", "Fresh to your door", onExplore)
                }
            }

            if (popular.isNotEmpty()) {
                item {
                    V10Section("Popular right now", "SEE MENU", onExplore)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(end = 4.dp)) {
                        items(popular.take(6), key = { it.id }) { p ->
                            V10ProductCard(p.localized(state.language), state.favouriteIds.contains(p.id), { vm.toggleFavourite(p.id) }, { onProduct(p.id) }, { vm.add(p) }, Modifier.width(190.dp))
                        }
                    }
                }
            }

            if (promos.isNotEmpty()) {
                item {
                    V10Section("Sweet offers", "VIEW OFFERS", onOffers)
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(end = 4.dp)) {
                        items(promos, key = { it.id }) { promo -> V10Promo(promo, onExplore) }
                    }
                }
            }

            item { V10RewardsCard(state, onRewards) }

            if (latest != null) {
                item {
                    V10Section("Your latest order")
                    Spacer(Modifier.height(8.dp))
                    V10LatestOrderCard(latest, vm, onCart, { onOrder(latest.id) })
                }
            }

            if (featured != null) {
                item {
                    V10Section("Signature scoop", "VIEW", { onProduct(featured.id) })
                    Spacer(Modifier.height(8.dp))
                    Card(colors = CardDefaults.cardColors(containerColor = V10Card), shape = RoundedCornerShape(26.dp), elevation = CardDefaults.cardElevation(6.dp)) {
                        Row(Modifier.fillMaxWidth().height(152.dp)) {
                            ProductImage(featured.localized(state.language), Modifier.width(150.dp).fillMaxHeight())
                            Column(Modifier.padding(13.dp).weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text("JANUSHAN SIGNATURE", color = V10Blue, fontSize = 9.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                                Text(featured.localized(state.language).name, color = V10Ink, fontSize = 18.sp, fontWeight = FontWeight.Black, maxLines = 1)
                                Text(featured.localized(state.language).description, color = V10Muted, fontSize = 9.sp, maxLines = 3)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Rs. ${featured.price}", color = V10Blue, fontSize = 16.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                                    Button(onClick = { onProduct(featured.id) }, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = V10Blue), contentPadding = PaddingValues(horizontal = 9.dp, vertical = 7.dp)) {
                                        Text("View", fontSize = 9.sp, fontWeight = FontWeight.Black)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { V10Story() }
            item { V10StoreCard(state.settings) }
            item { V10TrustRow() }
            item { Text("JANUSHAN ICE CREAM • VAVUNIYA • SINCE 2004", color = V10Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
        }
        if (cartCount > 0) {
            MiniCartBar(
                count = cartCount,
                total = CartPricing.total(state.cart, FulfilmentType.PICKUP, 0),
                onClick = onCart,
                modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp, vertical = 8.dp)
            )
        }
        AnimatedVisibility(
            visible = state.settings.announcementEnabled && announcementText.isNotBlank() && !announcementDismissed,
            enter = fadeIn(tween(240)) + slideInVertically(initialOffsetY = { -it / 2 }, animationSpec = tween(300)) + scaleIn(initialScale = .96f),
            exit = fadeOut(tween(160)) + slideOutVertically(targetOffsetY = { -it / 2 }, animationSpec = tween(180)),
            modifier = Modifier.align(Alignment.TopCenter).padding(horizontal = 14.dp, vertical = 9.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth().shadow(14.dp, RoundedCornerShape(22.dp)),
                color = White,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, Gold.copy(alpha = .38f))
            ) {
                Row(Modifier.padding(start = 9.dp, end = 5.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    AsyncImage(
                        model = state.settings.mascotHomeImageUrl.takeIf { it.isNotBlank() } ?: R.drawable.mascot_peek,
                        contentDescription = "JANU announcement mascot",
                        modifier = Modifier.size(58.dp),
                        contentScale = ContentScale.Fit,
                        placeholder = painterResource(R.drawable.mascot_peek),
                        error = painterResource(R.drawable.mascot_peek)
                    )
                    Spacer(Modifier.width(7.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Campaign, null, tint = RoyalBlue, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(state.settings.announcementTitle.ifBlank { "Sweet news from Janushan" }, color = RoyalBlue, fontSize = 11.sp, fontWeight = FontWeight.Black, maxLines = 1)
                        }
                        Text(announcementText, color = Ink, fontSize = 9.5.sp, lineHeight = 13.sp, maxLines = 3)
                    }
                    IconButton(onClick = { announcementDismissed = true }) {
                        Icon(Icons.Default.Close, contentDescription = "Dismiss announcement", tint = TextSecondary, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

private fun contextStartDial(context: Context, phone: String) {
    context.safeDial(phone)
}

private fun contextStartMaps(context: Context, address: String, latitude: Double, longitude: Double) {
    context.safeMaps(address, latitude, longitude)
}

@Composable
private fun V10StatusPill(status: OrderStatus) {
    val (label, color) = when (status) {
        OrderStatus.PENDING -> "Pending" to V10Gold
        OrderStatus.CONFIRMED -> "Confirmed" to V10Blue
        OrderStatus.PREPARING -> "Preparing" to V10Gold
        OrderStatus.READY -> "Ready" to V10Green
        OrderStatus.OUT_FOR_DELIVERY -> "On the way" to V10Blue
        OrderStatus.COMPLETED -> "Completed" to V10Green
        OrderStatus.CANCELLED -> "Cancelled" to V10Red
    }
    Surface(color = color.copy(alpha = .12f), shape = RoundedCornerShape(50.dp)) {
        Text(label, color = color, fontSize = 8.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
    }
}

@Composable
private fun V10OrderTimeline(order: CustomerOrder) {
    val steps = listOf(
        OrderStatus.CONFIRMED to "Confirmed",
        OrderStatus.PREPARING to "Preparing",
        OrderStatus.READY to if (order.fulfilmentType == FulfilmentType.PICKUP) "Ready for pickup" else "Ready",
        OrderStatus.OUT_FOR_DELIVERY to "On the way",
        OrderStatus.COMPLETED to "Completed"
    )
    val index = when (order.status) {
        OrderStatus.PENDING -> -1
        OrderStatus.CONFIRMED -> 0
        OrderStatus.PREPARING -> 1
        OrderStatus.READY -> 2
        OrderStatus.OUT_FOR_DELIVERY -> 3
        OrderStatus.COMPLETED -> 4
        OrderStatus.CANCELLED -> -2
    }
    Column {
        steps.forEachIndexed { i, step ->
            val done = i <= index
            val active = i == index
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(color = if (done) V10Gold else V10BlueSoft, shape = CircleShape, modifier = Modifier.size(28.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            if (active) {
                                val pulse = rememberInfiniteTransition(label = "timeline")
                                val a by pulse.animateFloat(.35f, 1f, infiniteRepeatable(tween(850), RepeatMode.Reverse), label = "timeline-pulse")
                                Icon(Icons.Default.RadioButtonChecked, null, tint = V10Ink.copy(alpha = a), modifier = Modifier.size(14.dp))
                            } else {
                                Icon(if (done) Icons.Default.Check else Icons.Default.Circle, null, tint = if (done) V10Ink else V10Blue.copy(alpha = .40f), modifier = Modifier.size(13.dp))
                            }
                        }
                    }
                    if (i < steps.lastIndex) Box(Modifier.width(2.dp).height(28.dp).background(if (i < index) V10Gold else V10Line))
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.padding(bottom = if (i < steps.lastIndex) 9.dp else 0.dp)) {
                    Text(step.second, color = if (done) V10Ink else V10Muted, fontSize = 11.sp, fontWeight = if (active) FontWeight.Black else FontWeight.Bold)
                    if (active) Text("We're on it.", color = V10Blue, fontSize = 8.sp)
                }
            }
        }
    }
}

@Composable
fun V8RewardsScreen(state: AppUiState, onExplore: () -> Unit) {
    val next = ((state.rewards.balance / 200) + 1) * 200
    val left = (next - state.rewards.balance).coerceAtLeast(0)
    val progress = (state.rewards.balance.toFloat() / next.toFloat()).coerceIn(0f, 1f)
    val animated by animateFloatAsState(progress, tween(900, easing = FastOutSlowInEasing), label = "rewards")
    val promos = state.promotions.filter(::isPromotionCurrentlyActive).take(6)
    Box(Modifier.fillMaxSize()) {
        V8Background(Modifier.matchParentSize())
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 20.dp, 16.dp, 30.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Text("ScoopPoints", color = V10Ink, fontSize = 32.sp, fontWeight = FontWeight.Black)
                Text("Rewards that make your next visit feel closer.", color = V10Muted, fontSize = 12.sp)
            }
            item {
                Surface(color = V10Card, shape = RoundedCornerShape(28.dp), shadowElevation = 5.dp) {
                    Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("CURRENT BALANCE", color = V10Muted, fontSize = 8.sp, fontWeight = FontWeight.Black)
                                Text("${state.rewards.balance}", color = V10Blue, fontSize = 40.sp, fontWeight = FontWeight.Black)
                                Text("ScoopPoints", color = V10Muted, fontSize = 10.sp)
                            }
                            Surface(color = V10Cream, shape = CircleShape) {
                                Icon(Icons.Default.Stars, null, tint = V10Gold, modifier = Modifier.padding(14.dp).size(32.dp))
                            }
                        }
                        LinearProgressIndicator(progress = { animated }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape), color = V10Gold, trackColor = V10BlueSoft)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(if (left == 0) "Reward unlocked!" else "$left points to your next reward", color = V10Ink, fontSize = 11.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                            Text(next.toString(), color = V10Blue, fontSize = 10.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
            item {
                Surface(color = V10BlueDeep, shape = RoundedCornerShape(22.dp)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(44.dp).clip(CircleShape).background(V10Gold.copy(alpha = .14f)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.AutoAwesome, null, tint = V10Gold, modifier = Modifier.size(23.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("HOW SCOOPPOINTS WORK", color = V10Gold, fontSize = 8.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
                            Text("Earn 1 point for every Rs. 100 of eligible completed spend.", color = White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text("Points are added when Janushan marks your order completed.", color = White.copy(alpha = .72f), fontSize = 9.sp)
                        }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    V10RewardStat(state.rewards.lifetimeEarned.toString(), "Lifetime earned", Modifier.weight(1f))
                    V10RewardStat(state.rewards.lifetimeRedeemed.toString(), "Redeemed", Modifier.weight(1f))
                }
            }
            item {
                V10Section("Make JIC worth keeping")
                Spacer(Modifier.height(8.dp))
                V10RewardRule(Icons.Default.LocalOffer, "Members-first offers", "See active promotions in one place before you order.")
                Spacer(Modifier.height(8.dp))
                V10RewardRule(Icons.Default.Cake, "Birthday sweetness", "A future-ready spot for birthday rewards once profiles support birthdays.")
                Spacer(Modifier.height(8.dp))
                V10RewardRule(Icons.Default.NotificationsActive, "Useful notifications", "Order updates and selected offers without notification overload.")
            }
            if (promos.isNotEmpty()) {
                item {
                    V10Section("Current offers")
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) { items(promos, key = { it.id }) { V10Promo(it, onExplore) } }
                }
            }
            item {
                Button(onClick = onExplore, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = V10Blue), contentPadding = PaddingValues(vertical = 13.dp)) {
                    Icon(Icons.Default.Icecream, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(6.dp)); Text("Shop & keep earning", fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

@Composable
private fun V10RewardStat(value: String, label: String, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, color = V10BlueSoft, shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(13.dp)) {
            Text(value, color = V10Blue, fontSize = 22.sp, fontWeight = FontWeight.Black)
            Text(label, color = V10Muted, fontSize = 9.sp)
        }
    }
}

@Composable
private fun V10RewardRule(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String) {
    Surface(color = V10Card, shape = RoundedCornerShape(20.dp), shadowElevation = 2.dp) {
        Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(color = V10Cream, shape = CircleShape) { Icon(icon, null, tint = V10Blue, modifier = Modifier.padding(9.dp).size(19.dp)) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = V10Ink, fontSize = 12.sp, fontWeight = FontWeight.Black)
                Text(subtitle, color = V10Muted, fontSize = 9.sp, lineHeight = 13.sp)
            }
        }
    }
}

@Composable
fun V8OrdersScreen(state: AppUiState, onOrder: (String) -> Unit) {
    val active = state.orders.firstOrNull { it.status != OrderStatus.COMPLETED && it.status != OrderStatus.CANCELLED }
    val history = state.orders.filter { it != active }
    Box(Modifier.fillMaxSize()) {
        V8Background(Modifier.matchParentSize())
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 20.dp, 16.dp, 30.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Text("My Orders", color = V10Ink, fontSize = 32.sp, fontWeight = FontWeight.Black)
                Text("Every order stays easy to follow.", color = V10Muted, fontSize = 12.sp)
            }
            if (active != null) {
                item {
                    V10Section("Happening now")
                    Spacer(Modifier.height(8.dp))
                    Surface(color = V10Card, shape = RoundedCornerShape(28.dp), shadowElevation = 6.dp) {
                        Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(active.orderNumber, color = V10Muted, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                    Text("Rs. ${active.total}", color = V10Blue, fontSize = 21.sp, fontWeight = FontWeight.Black)
                                }
                                V10StatusPill(active.status)
                            }
                            V10OrderTimeline(active)
                            Button(onClick = { onOrder(active.id) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(15.dp), colors = ButtonDefaults.buttonColors(containerColor = V10Blue)) {
                                Icon(Icons.Default.LocationSearching, null, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(6.dp)); Text("Track this order", fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
            }
            item { V10Section("Order history") }
            if (history.isEmpty()) {
                item {
                    Surface(color = V10Card, shape = RoundedCornerShape(26.dp), shadowElevation = 3.dp) {
                        Box(Modifier.fillMaxWidth().height(240.dp)) {
                            Image(painterResource(R.drawable.janu_peeking), contentDescription = "JANU", modifier = Modifier.align(Alignment.BottomCenter).size(150.dp), contentScale = ContentScale.Fit)
                            Column(Modifier.align(Alignment.TopCenter).padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Your first scoop is waiting", color = V10Ink, fontSize = 17.sp, fontWeight = FontWeight.Black)
                                Text("Your order history will appear here with live updates.", color = V10Muted, fontSize = 10.sp, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
            } else {
                items(history, key = { it.id }) { order ->
                    Surface(color = V10Card, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth().clickable { onOrder(order.id) }, shadowElevation = 2.dp) {
                        Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                            Surface(color = V10BlueSoft, shape = CircleShape) { Icon(if (order.status == OrderStatus.COMPLETED) Icons.Default.CheckCircle else Icons.Default.ReceiptLong, null, tint = V10Blue, modifier = Modifier.padding(9.dp).size(19.dp)) }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(order.orderNumber, color = V10Ink, fontSize = 12.sp, fontWeight = FontWeight.Black)
                                Text(order.items.take(2).joinToString(" • ") { "${it.product.name} ×${it.quantity}" }, color = V10Muted, fontSize = 9.sp, maxLines = 1)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Rs. ${order.total}", color = V10Blue, fontSize = 13.sp, fontWeight = FontWeight.Black)
                                Text("View →", color = V10Blue, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun V8ProfileScreen(state: AppUiState, vm: AppViewModel, onFavourites: () -> Unit, onAdmin: () -> Unit, onAccount: () -> Unit) {
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    var showLanguage by rememberSaveable { mutableStateOf(false) }
    var showShare by rememberSaveable { mutableStateOf(false) }

    if (showLanguage) {
        AlertDialog(
            onDismissRequest = { showLanguage = false },
            title = { Text("Choose language", color = V10Ink, fontWeight = FontWeight.Black) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("en" to "English", "ta" to "தமிழ்", "si" to "සිංහල").forEach { (code, label) ->
                        OutlinedButton(
                            onClick = { vm.setLanguage(code); showLanguage = false },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(13.dp),
                            border = BorderStroke(1.dp, if (state.language == code) V10Blue else V10Line)
                        ) { Text(if (state.language == code) "✓ $label" else label, color = V10Ink, fontWeight = FontWeight.Black) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showLanguage = false }) { Text("Done", color = V10Blue, fontWeight = FontWeight.Black) } }
        )
    }

    if (showShare) {
        LaunchedEffect(Unit) {
            context.safeShareText("Order Janushan Ice Cream on JIC 🍦\nhttps://janushanicecream.lk/", "Share JIC")
            showShare = false
        }
    }

    Box(Modifier.fillMaxSize()) {
        V8Background(Modifier.matchParentSize())
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp, 20.dp, 16.dp, 30.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
            item {
                Text("Profile", color = V10Ink, fontSize = 32.sp, fontWeight = FontWeight.Black)
                Text("Your preferences, support and JIC access.", color = V10Muted, fontSize = 12.sp)
            }
            item {
                Surface(color = V10Card, shape = RoundedCornerShape(28.dp), shadowElevation = 5.dp) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        JanushanLogo(Modifier.size(62.dp), state.settings.logoImageUrl)
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Text(state.customerDisplayName.ifBlank { "JIC Customer" }, color = V10Ink, fontSize = 17.sp, fontWeight = FontWeight.Black)
                            Text(if (BuildConfig.USE_FIREBASE) "Connected account" else "Demo / on-device mode", color = V10Muted, fontSize = 9.sp)
                            Spacer(Modifier.height(5.dp))
                            Surface(color = V10Cream, shape = RoundedCornerShape(50.dp)) { Text("Since 2004", color = V10Ink, fontSize = 8.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) }
                        }
                    }
                }
            }
            item {
                V10ProfileAction(
                    Icons.Default.Person,
                    if (state.customerIsAnonymous) "Create your JIC account" else state.customerDisplayName.ifBlank { "Your JIC account" },
                    if (state.customerIsAnonymous) "Save your orders, favourites and ScoopPoints safely" else state.customerEmail.ifBlank { "Your connected customer account" },
                    onAccount,
                    highlight = state.customerIsAnonymous
                )
            }
            item {
                Surface(color = V10BlueDeep, shape = RoundedCornerShape(22.dp), modifier = Modifier.clickable { }) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(color = V10Gold.copy(alpha = .16f), shape = CircleShape) { Icon(Icons.Default.Stars, null, tint = V10Gold, modifier = Modifier.padding(10.dp).size(20.dp)) }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("ScoopPoints", color = V10Gold, fontSize = 11.sp, fontWeight = FontWeight.Black)
                            Text("Your rewards balance", color = White.copy(alpha = .75f), fontSize = 9.sp)
                        }
                        Text(state.rewards.balance.toString(), color = White, fontSize = 21.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
            if (android.os.Build.VERSION.SDK_INT >= 33 && !NotificationManagerCompat.from(context).areNotificationsEnabled()) {
                item {
                    V10ProfileAction(Icons.Default.NotificationsActive, "Turn on order notifications", "Get live updates when your order changes.", { permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS) }, true)
                }
            }
            item { Text("Shortcuts", color = V10Ink, fontSize = 18.sp, fontWeight = FontWeight.Black) }
            item { V10ProfileAction(Icons.Default.Favorite, "Favourites", "${state.favouriteIds.size} saved scoops", onFavourites) }
            item { V10ProfileAction(Icons.Default.Language, "Language", when (state.language) { "ta" -> "தமிழ்"; "si" -> "සිංහල"; else -> "English" }, { showLanguage = true }) }
            item { V10ProfileAction(Icons.Default.Share, "Share JIC", "Send the Janushan app to a friend", { showShare = true }) }
            item { Text("Talk to Janushan", color = V10Ink, fontSize = 18.sp, fontWeight = FontWeight.Black) }
            item {
                V10ProfileAction(Icons.Default.Message, "WhatsApp Janushan", state.settings.storePhone.ifBlank { "024 222 6041" }, {
                    val phone = state.settings.storePhone.filter { it.isDigit() }.ifBlank { "94242226041" }
                    context.safeWhatsApp(phone)
                })
            }
            item { V10ProfileAction(Icons.Default.Phone, "Call the shop", state.settings.storePhone.ifBlank { "024 222 6041" }, { contextStartDial(context, state.settings.storePhone) }) }
            item { V10ProfileAction(Icons.Default.LocationOn, "Find Janushan", "Nelukkulam, Vavuniya", { contextStartMaps(context, state.settings.storeAddress, state.settings.storeLatitude, state.settings.storeLongitude) }) }
            item { Text("Business access", color = V10Ink, fontSize = 18.sp, fontWeight = FontWeight.Black) }
            item {
                V10ProfileAction(Icons.Default.AdminPanelSettings, if (state.isAdmin) "Open Admin Studio" else "Staff / Admin", if (state.isAdmin) "Manage the business from one secure area" else "Restricted business access", onAdmin, state.isAdmin)
            }
            item { V10Story() }
            item { Text("Janushan Ice Cream • No: 256/4, Kali Kovil Road, Nelukkulam, Vavuniya", color = V10Muted, fontSize = 8.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
        }
    }
}

@Composable
private fun V10ProfileAction(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: () -> Unit, highlight: Boolean = false) {
    Surface(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        color = if (highlight) V10Cream else V10Card,
        shape = RoundedCornerShape(19.dp),
        shadowElevation = 2.dp
    ) {
        Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(color = if (highlight) V10Gold.copy(alpha = .18f) else V10BlueSoft, shape = CircleShape) {
                Icon(icon, null, tint = V10Blue, modifier = Modifier.padding(9.dp).size(19.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = V10Ink, fontSize = 12.sp, fontWeight = FontWeight.Black)
                Text(subtitle, color = V10Muted, fontSize = 9.sp, maxLines = 2)
            }
            Icon(Icons.Default.ChevronRight, null, tint = V10Blue.copy(alpha = .56f), modifier = Modifier.size(18.dp))
        }
    }
}
