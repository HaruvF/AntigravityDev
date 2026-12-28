package com.antigravity.ironlog.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.clickable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.antigravity.ironlog.ui.components.CyberCard
import com.antigravity.ironlog.ui.components.CyberSectionHeader
import com.antigravity.ironlog.ui.theme.accentInk
import com.antigravity.ironlog.ui.theme.CyberColors
import com.antigravity.ironlog.util.AchievementCategory
import com.antigravity.ironlog.util.AchievementItem
import com.antigravity.ironlog.util.AchievementsOverview
import com.antigravity.ironlog.util.TrophyTier

@Composable
fun AchievementsScreen(
    overview: AchievementsOverview
) {
    var detail by remember { mutableStateOf<AchievementItem?>(null) }
    detail?.let { MedalDetails(it){detail=null} }
    var selectedCategory by remember { mutableStateOf<AchievementCategory?>(null) }
    var selectedTier by remember { mutableStateOf<TrophyTier?>(null) }

    var newest by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val visibleItems = remember(overview.items, selectedCategory, selectedTier, newest) {
        overview.items
            .filter { item ->
                (selectedCategory == null || item.category == selectedCategory) &&
                    (selectedTier == null || item.tier == selectedTier)
            }
            .sortedWith(
                compareByDescending<AchievementItem> { it.isUnlocked }
                    .thenByDescending { if (newest) it.acquiredAt ?: 0L else it.tier.rank.toLong() }
                    .thenByDescending { it.tier.rank }
                    .thenByDescending { it.progress }
            )
    }

    LazyColumn(
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // PlayStation-Style Trophy Cabinet Strip
        item {
            CyberCard(accentColor = accentInk(CyberColors.PlatinumTrophy)) {
                Text(
                    text = "TROPHY CASE",
                    style = MaterialTheme.typography.labelLarge,
                    color = accentInk(CyberColors.PlatinumTrophy)
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TrophyCountPill("PLATINUM", overview.platinumCount, accentInk(CyberColors.PlatinumTrophy), Modifier.weight(1f))
                    TrophyCountPill("GOLD", overview.goldCount, accentInk(CyberColors.GoldTrophy), Modifier.weight(1f))
                    TrophyCountPill("SILVER", overview.silverCount, accentInk(CyberColors.SilverTrophy), Modifier.weight(1f))
                    TrophyCountPill("BRONZE", overview.bronzeCount, accentInk(CyberColors.BronzeTrophy), Modifier.weight(1f))
                }
            }
        }

        // Category + Tier Filters
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("All", style = MaterialTheme.typography.labelSmall) }
                    )
                    AchievementCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                            label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    FilterChip(
                        selected = selectedTier == null,
                        onClick = { selectedTier = null },
                        label = { Text("All Tiers", style = MaterialTheme.typography.labelSmall) }
                    )
                    TrophyTier.entries.reversed().forEach { tier ->
                        val color = accentInk(Color(tier.accentHex))
                        FilterChip(
                            selected = selectedTier == tier,
                            onClick = { selectedTier = if (selectedTier == tier) null else tier },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                )
                            },
                            label = { Text(tier.label, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Sort by", style = MaterialTheme.typography.labelMedium)
                FilterChip(!newest, { newest = false }, { Text("Rarity") })
                FilterChip(newest, { newest = true }, { Text("Date acquired") })
            }
        }

        items(visibleItems, key = { it.id }) { item ->
            val tierColor = accentInk(Color(item.tier.accentHex))
            val cardAccent = if (item.isUnlocked) tierColor else MaterialTheme.colorScheme.outline

            CyberCard(modifier=Modifier.clickable { detail=item },accentColor = cardAccent) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        BadgeArt(item,Modifier.size(52.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (item.isUnlocked) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Text(
                                text = item.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = tierColor.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = item.tier.label.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = tierColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        if (item.isUnlocked) {
                            Spacer(Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = com.antigravity.ironlog.ui.theme.LocalRpeThemeTokens.current.positiveAccent,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(Modifier.width(2.dp))
                                Text(
                                    text = "EARNED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = com.antigravity.ironlog.ui.theme.LocalRpeThemeTokens.current.positiveAccent
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = item.category.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (item.isUnlocked) item.acquiredAt?.let {
                            java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date(it))
                        } ?: "Date unavailable" else "${item.currentValueLabel} / ${item.targetValueLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (item.isUnlocked) tierColor else MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(Modifier.height(4.dp))

                if(!item.isUnlocked) LinearProgressIndicator(
                    progress = { item.progress },
                    color = if (item.isUnlocked) tierColor else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                )
            }
        }
    }
}

@Composable
private fun TrophyCountPill(
    label: String,
    count: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = color.copy(alpha = 0.13f),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 2.dp)
        ) {
            Text(
                text = count.toString(),
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Black,
                fontSize = 18.sp,
                color = color
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
internal fun TrophyPopup(item: AchievementItem, remaining: Int, dismiss: () -> Unit) {
    val style=com.antigravity.ironlog.ui.theme.LocalRpeThemeTokens.current.mode.dataThemeId
    val burst = remember(item.id) { Animatable(0f) }
    val accent = Color(item.tier.accentHex)
    val colors = MaterialTheme.colorScheme
    LaunchedEffect(item.id) { burst.animateTo(1f, tween(1050)) }
    androidx.compose.ui.window.Dialog(onDismissRequest = dismiss) {
        Surface(shape = com.antigravity.ironlog.ui.theme.LocalRpeThemeTokens.current.cardShape,
            color = colors.surfaceContainerHigh, border = androidx.compose.foundation.BorderStroke(2.dp, accent)) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("ACHIEVEMENT UNLOCKED", style = MaterialTheme.typography.labelLarge, color = colors.primary)
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().height(135.dp)) {
                    Canvas(Modifier.fillMaxSize()) {
                        val t = burst.value
                        drawCircle(accent.copy(alpha = .14f), 51.dp.toPx())
                        repeat(if(style=="pastel-pop") 8 else 24) { i ->
                            val angle = i * Math.PI / (if(style=="pastel-pop") 4 else 12)
                            val dir = Offset(kotlin.math.cos(angle).toFloat(), kotlin.math.sin(angle).toFloat())
                            val radius = (34 + t * (32 + 11 * (i % 3))).dp.toPx()
                            drawLine((if (i % 2 == 0) accent else colors.primary).copy(alpha = 1f - .8f*t),
                                center + dir * radius, center + dir * (radius + 8.dp.toPx()), 3.dp.toPx())
                        }
                    }
                    BadgeArt(item,modifier = Modifier.size(108.dp).graphicsLayer {
                            val t = (burst.value * 2.4f).coerceAtMost(1f)
                            scaleX = t + .32f * kotlin.math.sin(t * Math.PI).toFloat()
                            scaleY = scaleX
                            rotationZ = -18f * (1f - t)
                        })
                    Canvas(Modifier.size(106.dp)) {
                        val t=burst.value
                        if(t>0f && t<1f) {
                            val ink=colors.primary.copy(alpha=.45f*kotlin.math.sin(t*Math.PI).toFloat())
                            when(style){
                                "abyssal-metal","pastel-pop" -> repeat(7){ i ->
                                    val p=Offset(size.width*(i%4)/3f,size.height*((i*.37f+1-t)%1f))
                                    drawCircle(ink,3.dp.toPx(),p)
                                    if(style=="pastel-pop") drawLine(ink,p-Offset(0f,14f),p+Offset(0f,14f),4f)
                                }
                                else -> drawLine(if(style=="forge") Color.White.copy(alpha=ink.alpha) else ink,
                                    Offset(size.width*t,0f),Offset(size.width*(t-.2f),size.height),8.dp.toPx())
                            }
                        }
                    }
                }
                Surface(shape = CircleShape, color = accent) {
                    Text(item.tier.label.uppercase(), Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        color = Color.Black, style = MaterialTheme.typography.labelLarge)
                }
                Text(item.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Text(item.description, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                androidx.compose.material3.Button(onClick = dismiss, modifier = Modifier.fillMaxWidth()) {
                    Text(if (remaining > 0) "Next trophy ($remaining)" else "Continue")
                }
            }
        }
    }
}
