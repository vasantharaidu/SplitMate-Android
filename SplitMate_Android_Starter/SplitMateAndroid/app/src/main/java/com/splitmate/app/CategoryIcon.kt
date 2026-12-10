package com.splitmate.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.HomeWork
import androidx.compose.material.icons.filled.LocalActivity
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun CategoryIcon(category: String, size: androidx.compose.ui.unit.Dp = 42.dp) {
    val key = category.lowercase()
    val (glyph, tint, background) = when {
        "food" in key || "drink" in key -> Triple(Icons.Default.Restaurant, Color(0xFFE45F78), Color(0xFFFFE8EE))
        "grocer" in key || "shop" in key -> Triple(Icons.Default.ShoppingCart, Color(0xFF2563EB), Color(0xFFE8F0FF))
        "travel" in key || "transport" in key -> Triple(Icons.Default.DirectionsCar, Color(0xFF0B8F70), Color(0xFFE1F7ED))
        "accommodation" in key || "rent" in key -> Triple(Icons.Default.HomeWork, Color(0xFF7C3AED), Color(0xFFF1EAFE))
        "medical" in key -> Triple(Icons.Default.MedicalServices, Color(0xFFDC2626), Color(0xFFFFE8E8))
        "entertainment" in key -> Triple(Icons.Default.LocalActivity, Color(0xFFD97706), Color(0xFFFFF2D8))
        "utilities" in key -> Triple(Icons.Default.AccountBalanceWallet, Color(0xFF0891B2), Color(0xFFE0F7FA))
        else -> Triple(Icons.Default.MoreHoriz, Color(0xFF64748B), Color(0xFFF1F5F9))
    }
    val darkTheme = MaterialTheme.colorScheme.background.red < 0.2f
    Surface(
        modifier = Modifier.size(size),
        color = if (darkTheme) tint.copy(alpha = 0.20f) else background,
        shape = RoundedCornerShape(14.dp)
    ) {
        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
            Icon(glyph, contentDescription = category, tint = tint, modifier = Modifier.size(size * 0.48f))
        }
    }
}

