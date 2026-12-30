package com.antigravity.ironlog.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.platform.LocalDensity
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

internal fun nearest(items:List<AchievementItem>)=items.filter { !it.isUnlocked && it.progress>0f && it.progress<1f }.sortedByDescending { it.progress }.take(3)

@Composable
fun AchievementsScreen(overview:AchievementsOverview,pins:List<String> = emptyList(),update:((List<String>)->Unit)?=null) {
    var detail by remember { mutableStateOf<String?>(null) }
    var filter by remember { mutableStateOf("All") }
    var menu by remember { mutableStateOf(false) }
    var newest by remember { mutableStateOf(false) }
    val rows=overview.items
    rows.find { it.id==detail }?.let { MedalDetails(it,pins,update){detail=null} }
    val visible=remember(rows,filter,newest){
        rows.filter { when(filter){
            "All"->true
            "Locked"->!it.isUnlocked
            "Unlocked"->it.isUnlocked
            else->it.category.label==filter||it.tier.label==filter
        }}.sortedWith(compareByDescending<AchievementItem>{it.isUnlocked}.thenByDescending { if(newest) it.acquiredAt ?: 0L else it.tier.rank.toLong() }.thenByDescending { it.progress })
    }
    val accent=MaterialTheme.colorScheme.primary
    val ratio=overview.unlockedCount.toFloat()/rows.size.coerceAtLeast(1)
    LazyVerticalGrid(GridCells.Adaptive((100*LocalDensity.current.fontScale.coerceAtLeast(1f)).dp),
        contentPadding=PaddingValues(14.dp),horizontalArrangement=Arrangement.spacedBy(7.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
        item(span={GridItemSpan(maxLineSpan)}){
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("${overview.unlockedCount} / ${rows.size}  ·  ${(1000*ratio).toInt()/10.0}%",style=MaterialTheme.typography.headlineSmall,color=accent)
                LinearProgressIndicator(progress={ratio},modifier=Modifier.fillMaxWidth())
                Text(TrophyTier.entries.joinToString("   "){ tier->tier.label+" "+rows.count { it.tier==tier && it.isUnlocked } },color=MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.labelMedium)
                val closest=nearest(rows)
                if(filter=="All"&&closest.isNotEmpty()){
                    Text("CLOSEST TO UNLOCK",color=accent)
                    closest.forEach { t->
                        Row(Modifier.fillMaxWidth().clickable {detail=t.id},verticalAlignment=Alignment.CenterVertically){
                            BadgeArt(t, Modifier.size(50.dp), sizeDp = 50)
                            Column(Modifier.weight(1f).padding(start=10.dp)){
                                Text(t.title,color=achievementInk(),style=MaterialTheme.typography.titleSmall)
                                Text(t.currentValueLabel+" · "+t.remaining+" left",color=MaterialTheme.colorScheme.onSurfaceVariant,style=MaterialTheme.typography.bodySmall)
                                LinearProgressIndicator(progress={t.progress},modifier=Modifier.fillMaxWidth().height(3.dp))
                            }
                        }
                    }
                }
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)){
                        OutlinedButton({menu=true}){Text("$filter ▾")}
                        DropdownMenu(menu,{menu=false}){
                            (listOf("All","Unlocked","Locked")+TrophyTier.entries.map { it.label }+AchievementCategory.entries.map { it.label }).forEach { label->
                                DropdownMenuItem({Text(label)},{filter=label;menu=false})
                            }
                        }
                    }
                    TextButton({newest=!newest}){Text(if(newest)"Date acquired" else "Rarity")}
                }
            }
        }
        items(visible,key={it.id}){ t->
            Column(Modifier.clickable {detail=t.id},horizontalAlignment=Alignment.CenterHorizontally){
                Box {
                    BadgeArt(t,Modifier.size(100.dp))
                    if(!t.isUnlocked)Icon(Icons.Rounded.Lock,"Locked",Modifier.align(Alignment.BottomEnd).size(16.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(t.title.substringBefore(" ("),color=achievementInk(),style=MaterialTheme.typography.labelMedium,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
            }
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
                Text(item.title,color=achievementInk(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Text(item.description, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                androidx.compose.material3.Button(onClick = dismiss, modifier = Modifier.fillMaxWidth()) {
                    Text(if (remaining > 0) "Next trophy ($remaining)" else "Continue")
                }
            }
        }
    }
}
