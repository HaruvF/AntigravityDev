package com.antigravity.ironlog.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.alpha
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.antigravity.ironlog.R
import com.antigravity.ironlog.ui.theme.LocalRpeThemeTokens
import com.antigravity.ironlog.util.AchievementItem

@Composable internal fun achievementInk()=when(LocalRpeThemeTokens.current.mode){
    com.antigravity.ironlog.data.model.ThemeMode.ABYSSAL_METAL,
    com.antigravity.ironlog.data.model.ThemeMode.FORGE -> androidx.compose.ui.graphics.Color.White
    else -> MaterialTheme.colorScheme.onSurface
}

internal val specialMedals=listOf("wk_streak_12","cnt_250","vol_1m")
internal fun emblemPath(theme:String,id:String)="achievements/$theme/$id.png"

// Keep decoded pixels bounded even when switching themes or opening large details.
private val badges = object : android.util.LruCache<String, ImageBitmap>(8 * 1024 * 1024) {
    override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
}
private val decoders = Dispatchers.IO.limitedParallelism(2)

@Composable
internal fun BadgeArt(
    t: AchievementItem, modifier: Modifier, slot: Int = Math.floorMod(t.id.hashCode(), 3),
    sizeDp: Int = 108
) {
    val assets = LocalContext.current.assets
    val path = emblemPath(LocalRpeThemeTokens.current.mode.dataThemeId, t.id)
    val pixels = with(LocalDensity.current) { sizeDp.dp.roundToPx() }
    val source = if (t.id in specialMedals) 350 else 512
    val sample = when {
        pixels <= source / 4 -> 4
        pixels <= source / 2 -> 2
        else -> 1
    }
    val key = "$path@$sample"
    var bitmap by remember(key) { mutableStateOf(badges.get(key)) }
    var missing by remember(key) { mutableStateOf(false) }
    LaunchedEffect(key) {
        if (bitmap == null) {
            bitmap = withContext(decoders) {
                badges.get(key) ?: try {
                    assets.open(path).use { stream ->
                        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                        BitmapFactory.decodeStream(stream, null, opts)?.asImageBitmap()
                            ?.also { badges.put(key, it) }
                    }
                } catch (_: java.io.IOException) { null }
            }
            missing = bitmap == null
        }
    }
    Box(modifier.alpha(if (t.isUnlocked) 1f else .58f), contentAlignment = Alignment.Center) {
        bitmap?.let { Image(it, t.tier.label, Modifier.fillMaxSize()) }
        if (missing) Image(painterResource(medalAsset(t, slot)), t.tier.label, Modifier.fillMaxSize())
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MedalDetails(t:AchievementItem,pins:List<String> = emptyList(),update:((List<String>)->Unit)?=null,close:()->Unit) {
    val (title,equip)=viewPreference("title")
    ModalBottomSheet(onDismissRequest=close) {
        Column(Modifier.fillMaxWidth().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(18.dp),
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
            BadgeArt(t, Modifier.size(152.dp), sizeDp = 152)
            Text(t.title,color=achievementInk(),style=MaterialTheme.typography.titleLarge)
            Text(t.tier.label+" · "+t.category.label,color=MaterialTheme.colorScheme.primary)
            Text(t.description)
            Text(t.currentValueLabel+" / "+t.targetValueLabel)
            if(!t.isUnlocked) Text(t.remaining+" remaining")
            else {
                Text(t.acquiredAt?.let { "Earned "+java.text.DateFormat.getDateInstance().format(java.util.Date(it)) } ?: "Earned · date unavailable")
                TextButton({equip(if(title==t.id) "" else t.id);close()}){Text(if(title==t.id)"Remove title" else "Equip title")}
                if(update!=null){
                    var replacing by remember { mutableStateOf(false) }
                    TextButton({
                        if(t.id !in pins && pins.size>=3)replacing=true
                        else { update(if(t.id in pins)pins-t.id else pins+t.id);close() }
                    }){Text(if(t.id in pins)"Unfeature" else "Feature on profile")}
                    if(replacing) pins.forEachIndexed { i,id-> TextButton({update(pins.map { if(it==id)t.id else it });close()}){Text("Replace trophy ${i+1}")} }
                }
            }
            TextButton(close){Text("Close")}
        }
    }
}

private fun medalAsset(t: AchievementItem, slot: Int): Int = when (t.tier.label) {
    "Bronze" -> intArrayOf(R.drawable.medal_bronze_0, R.drawable.medal_bronze_1, R.drawable.medal_bronze_2)[slot]
    "Silver" -> intArrayOf(R.drawable.medal_silver_0, R.drawable.medal_silver_1, R.drawable.medal_silver_2)[slot]
    "Gold" -> intArrayOf(R.drawable.medal_gold_0, R.drawable.medal_gold_1, R.drawable.medal_gold_2)[slot]
    else -> intArrayOf(R.drawable.medal_platinum_0, R.drawable.medal_platinum_1, R.drawable.medal_platinum_2)[slot]
}
