package com.janushan.icecream.ui.components

import androidx.compose.runtime.getValue
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.janushan.icecream.R
import com.janushan.icecream.domain.model.Product
import com.janushan.icecream.domain.model.isPurchasable
import com.janushan.icecream.ui.theme.*

private val ProductCardBlueLine = Color(0xFFBFD4FF)

@Composable
fun JanushanPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(54.dp),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Cream,
            contentColor = Ink,
            disabledContainerColor = ElevatedNavy,
            disabledContentColor = TextSecondary
        ),
        contentPadding = PaddingValues(horizontal = 18.dp)
    ) {
        Text(
            text,
            fontWeight = FontWeight.Black,
            maxLines = 1
        )
    }
}

@Composable
fun JanushanLogo(modifier: Modifier = Modifier, logoUrl: String = "") {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        if (logoUrl.isBlank()) {
            androidx.compose.foundation.Image(
                painterResource(R.drawable.jic_logo_transparent),
                contentDescription = "Janushan Ice Cream logo",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit
            )
        } else {
            AsyncImage(
                model = logoUrl,
                contentDescription = "Janushan Ice Cream logo",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit
            )
        }
    }
}

@Composable
fun ProductImage(product: Product, modifier: Modifier = Modifier) {
    if (product.imageUrl.isBlank()) {
        Box(
            modifier.background(
                Brush.linearGradient(listOf(ElevatedNavy, Navy))
            ),
            contentAlignment = Alignment.Center
        ) {
            Text("🍦", fontSize = 48.sp)
        }
    } else {
        AsyncImage(
            model = product.imageUrl,
            contentDescription = product.name,
            modifier = modifier,
            contentScale = ContentScale.Crop
        )
        // The image itself stays stable; the motion is deliberately subtle to avoid
        // the floating/jittery effect that often makes food apps look cheap.
    }
}

@Composable
fun ProductCard(
    product: Product,
    isFavourite: Boolean,
    onFavourite: () -> Unit,
    onClick: () -> Unit,
    onAdd: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val cardScale by animateFloatAsState(
        targetValue = if (pressed) .975f else 1f,
        animationSpec = spring(stiffness = 700f),
        label = "cardScale"
    )
    val favScale by animateFloatAsState(
        targetValue = if (isFavourite) 1.15f else 1f,
        animationSpec = spring(dampingRatio = .45f, stiffness = 500f),
        label = "favScale"
    )
    val favColor by animateColorAsState(
        targetValue = if (isFavourite) BrandRed else White,
        label = "favColor"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .scale(cardScale)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            ),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = Cream),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column {
            Box(
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.10f)
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
            ) {
                ProductImage(product, Modifier.fillMaxSize())
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(listOf(Color.Transparent, Ink.copy(alpha = .18f)))
                    )
                )
                Surface(
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
                    shape = RoundedCornerShape(50.dp),
                    color = Ink.copy(alpha = .46f)
                ) {
                    Row(Modifier.padding(horizontal = 9.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (product.featured || product.popular) {
                            Icon(Icons.Default.LocalOffer, null, tint = Gold, modifier = Modifier.size(11.dp))
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            when {
                                product.featured -> "SIGNATURE"
                                product.popular -> "POPULAR"
                                product.category.isNotBlank() -> product.category.uppercase()
                                else -> "JANUSHAN"
                            },
                            color = if (product.featured || product.popular) Gold else White,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
                Surface(
                    modifier = Modifier.align(Alignment.TopEnd).padding(9.dp).clickable(onClick = onFavourite),
                    color = Ink.copy(alpha = .44f),
                    shape = CircleShape
                ) {
                    Icon(
                        if (isFavourite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = if (isFavourite) "Remove from favourites" else "Add to favourites",
                        tint = favColor,
                        modifier = Modifier.padding(8.dp).size((18 * favScale).dp)
                    )
                }
                if (!product.deliveryAvailable && product.isPurchasable) {
                    Surface(Modifier.align(Alignment.BottomEnd).padding(10.dp), color = White.copy(alpha = .94f), shape = RoundedCornerShape(50.dp)) {
                        Row(Modifier.padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Storefront, null, tint = RoyalBlue, modifier = Modifier.size(11.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("PICKUP ONLY", color = RoyalBlue, fontSize = 7.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
                androidx.compose.animation.AnimatedVisibility(!product.isPurchasable, modifier = Modifier.align(Alignment.BottomStart)) {
                    Surface(Modifier.padding(10.dp), color = BrandRed, shape = RoundedCornerShape(50.dp)) {
                        Text(
                            if (product.previewOnly) "Preview only" else if (product.stockManaged && product.stockQuantity <= 0) "Sold out" else "Unavailable",
                            color = White,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(product.name, color = Ink, fontWeight = FontWeight.Black, fontSize = 15.sp, maxLines = 1)
                Text(
                    listOf(product.flavour.takeIf { it.isNotBlank() }, product.category.takeIf { it.isNotBlank() })
                        .filterNotNull().joinToString(" • "),
                    color = Ink.copy(alpha = .56f),
                    fontSize = 10.sp,
                    maxLines = 1
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Rs. ${product.price}", color = RoyalBlue, fontWeight = FontWeight.Black, fontSize = 17.sp, modifier = Modifier.weight(1f))
                    FilledIconButton(
                        onClick = onAdd,
                        enabled = product.isPurchasable,
                        modifier = Modifier.size(38.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = RoyalBlue,
                            contentColor = White,
                            disabledContainerColor = ProductCardBlueLine.copy(alpha = .55f)
                        )
                    ) {
                        Icon(Icons.Default.AddShoppingCart, contentDescription = if (product.flavourRequired) "Choose flavour for ${product.name}" else "Add ${product.name} to cart", modifier = Modifier.size(18.dp))
                    }
                }
                androidx.compose.animation.AnimatedVisibility(product.available && !product.deliveryAvailable) {
                    Text("Pickup only", color = RoyalBlue, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
                androidx.compose.animation.AnimatedVisibility(product.available && product.stockManaged && product.stockQuantity in 1..product.lowStockThreshold) {
                    Text("Only ${product.stockQuantity} left", color = BrandRed, fontSize = 9.sp, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(7.dp)
                .background(Gold, CircleShape)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Black
        )
    }
}
