package com.janushan.icecream.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.janushan.icecream.domain.analytics.BusinessSnapshot
import com.janushan.icecream.ui.theme.ElevatedNavy
import com.janushan.icecream.ui.theme.Gold
import com.janushan.icecream.ui.theme.Ink
import com.janushan.icecream.ui.theme.MidnightNavy
import com.janushan.icecream.ui.theme.MilkSoft
import com.janushan.icecream.ui.theme.TextSecondary
import com.janushan.icecream.ui.theme.White

private val AdminCard = Color(0xFFF7FAFF)
private val AdminBlue = Color(0xFF073A9C)
private val AdminBlueSoft = Color(0xFFEAF3FF)
private val AdminLine = Color(0xFFC7D9F6)

@Composable
fun AdminBusinessDashboard(
    snapshot: BusinessSnapshot,
    acceptingOrders: Boolean,
    onAddProduct: () -> Unit,
    onToggleOrders: () -> Unit,
    rangeLabel: String = "7-day",
    analyticsSourceLabel: String = "Device estimate",
    loading: Boolean = false,
    onRefresh: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = AdminCard,
        shape = RoundedCornerShape(28.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("BUSINESS COMMAND CENTRE", color = AdminBlue, fontSize = 9.sp, fontWeight = FontWeight.Black)
                    Text("Run Janushan at a glance", color = Ink, fontSize = 21.sp, fontWeight = FontWeight.Black)
                    Text(if (loading) "Refreshing business data…" else "$analyticsSourceLabel • $rangeLabel window", color = Ink.copy(alpha = .70f), fontSize = 12.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = AdminBlueSoft, shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Default.Analytics, contentDescription = null, tint = AdminBlue, modifier = Modifier.padding(9.dp).size(20.dp))
                    }
                    IconButton(onClick = onRefresh, enabled = !loading) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh analytics", tint = AdminBlue)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DashboardMetric("Today", "Rs. ${snapshot.todaySales}", "${snapshot.todayOrders} orders", Modifier.weight(1f))
                DashboardMetric("Open", snapshot.openOrders.toString(), "needs action", Modifier.weight(1f), attention = snapshot.openOrders > 0)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DashboardMetric(rangeLabel, "Rs. ${snapshot.rangeSales}", "order value", Modifier.weight(1f))
                DashboardMetric("Avg order", "Rs. ${snapshot.averageOrderValue}", "recent avg", Modifier.weight(1f))
            }
            Text("Order values can include unpaid or unfulfilled orders. They are not cash collected or profit.", color = Ink.copy(alpha = .75f), fontSize = 12.sp, lineHeight = 17.sp)
            Surface(color = MilkSoft, shape = RoundedCornerShape(20.dp)) {
                Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AttentionRow(Icons.Default.Payment, "Payments pending", snapshot.pendingPayments, snapshot.pendingPayments > 0)
                    AttentionRow(Icons.Default.Inventory2, "Low stock", snapshot.lowStockProducts, snapshot.lowStockProducts > 0)
                    AttentionRow(Icons.Default.Inventory2, "Out of stock", snapshot.outOfStockProducts, snapshot.outOfStockProducts > 0)
                    AttentionRow(Icons.Default.Schedule, "Scheduled in period", snapshot.scheduledOrders, snapshot.scheduledOrders > 0)
                }
            }
            Surface(color = AdminBlueSoft, shape = RoundedCornerShape(16.dp)) {
                Row(Modifier.fillMaxWidth().padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.TrendingUp, contentDescription = null, tint = AdminBlue, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(7.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Top product", color = Ink.copy(alpha = .52f), fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        Text("${snapshot.topProductName} • ${snapshot.topProductUnits} units", color = Ink, fontSize = 11.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = onAddProduct,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = AdminBlue, contentColor = White),
                    shape = RoundedCornerShape(15.dp)
                ) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.size(5.dp))
                    Text("Add product", maxLines = 1, fontWeight = FontWeight.Black)
                }
                FilledTonalButton(
                    onClick = onToggleOrders,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.filledTonalButtonColors(containerColor = if (acceptingOrders) Color(0xFFFFE8E8) else Color(0xFFE4F8EC), contentColor = if (acceptingOrders) Color(0xFFB82132) else Color(0xFF138A4A)),
                    shape = RoundedCornerShape(15.dp)
                ) {
                    Icon(if (acceptingOrders) Icons.Default.PauseCircle else Icons.Default.PlayCircle, null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.size(5.dp))
                    Text(if (acceptingOrders) "Pause orders" else "Resume orders", maxLines = 1, fontWeight = FontWeight.Black)
                }
            }
        }
    }
}

@Composable
private fun DashboardMetric(title: String, value: String, subtitle: String, modifier: Modifier = Modifier, attention: Boolean = false) {
    Surface(modifier = modifier, color = if (attention) Color(0xFFFFF6DD) else AdminBlueSoft, shape = RoundedCornerShape(19.dp)) {
        Column(Modifier.padding(13.dp)) {
            Text(title.uppercase(), color = if (attention) Color(0xFF9B6A00) else AdminBlue, fontSize = 8.sp, fontWeight = FontWeight.Black)
            Text(value, color = Ink, fontSize = 19.sp, fontWeight = FontWeight.Black)
            Text(subtitle, color = Ink.copy(alpha = .52f), fontSize = 9.sp)
        }
    }
}

@Composable
private fun AttentionRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: Int, attention: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Surface(color = if (attention) Color(0xFFFFF0D0) else White, shape = RoundedCornerShape(10.dp)) {
            Icon(icon, contentDescription = null, tint = if (attention) Color(0xFF9B6A00) else AdminBlue, modifier = Modifier.padding(7.dp).size(16.dp))
        }
        Spacer(Modifier.size(8.dp))
        Text(label, color = Ink.copy(alpha = .65f), modifier = Modifier.weight(1f), fontSize = 10.sp)
        Text(value.toString(), color = if (attention) Color(0xFF9B6A00) else Ink, fontWeight = FontWeight.Black, fontSize = 12.sp)
    }
}
