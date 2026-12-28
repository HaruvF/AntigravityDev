package com.antigravity.ironlog.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.antigravity.ironlog.R
import com.antigravity.ironlog.ui.theme.LocalRpeThemeTokens
import com.antigravity.ironlog.util.AchievementItem

internal val specialMedals=listOf("wk_streak_12","cnt_250","vol_1m")
internal fun emblemPath(theme:String,id:String)="achievements/$theme/$id.png"

private val badges=android.util.LruCache<String,androidx.compose.ui.graphics.ImageBitmap>(12)
private val missing=mutableSetOf<String>()

@Composable
internal fun BadgeArt(t:AchievementItem,modifier:Modifier,slot:Int=Math.floorMod(t.id.hashCode(),3)) {
    val assets=LocalContext.current.assets
    val path=emblemPath(LocalRpeThemeTokens.current.mode.dataThemeId,t.id)
    val bitmap by rememberResult(badges.get(path),path) {
        badges.get(path) ?: synchronized(missing) {
            if(path in missing)null else runCatching {
                assets.open(path).use { stream -> android.graphics.BitmapFactory.decodeStream(stream)?.asImageBitmap() }
            }.getOrNull()?.also { badges.put(path,it) } ?: run { missing.add(path);null }
        }
    }
    Box(modifier.alpha(if(t.isUnlocked) 1f else .48f),contentAlignment=Alignment.Center) {
        if(bitmap!=null) Image(bitmap,t.tier.label,Modifier.fillMaxSize())
        else Image(painterResource(medalAsset(t,slot)),t.tier.label,Modifier.fillMaxSize())
    }
}

@Composable
internal fun MedalDetails(t:AchievementItem,close:()->Unit) {
    val (title,equip)=viewPreference("title")
    AlertDialog(onDismissRequest=close,title={Text(t.title)},text={
        Column(horizontalAlignment=Alignment.CenterHorizontally) {
            BadgeArt(t,Modifier.size(104.dp))
            Text(listOfNotNull(t.tier.label,t.description,t.currentValueLabel+" / "+t.targetValueLabel,
                t.acquiredAt?.takeIf { it>0 }?.let { java.text.DateFormat.getDateInstance().format(java.util.Date(it)) }).joinToString("\n"))
        }
    },dismissButton={if(t.isUnlocked) TextButton({equip(if(title==t.id) "" else t.id);close()}) {
        Text(if(title==t.id) "Remove title" else "Equip title")
    }},confirmButton={TextButton(close){Text("Close")}})
}

private fun medalAsset(t: AchievementItem, slot: Int): Int = when (t.tier.label) {
    "Bronze" -> intArrayOf(R.drawable.medal_bronze_0, R.drawable.medal_bronze_1, R.drawable.medal_bronze_2)[slot]
    "Silver" -> intArrayOf(R.drawable.medal_silver_0, R.drawable.medal_silver_1, R.drawable.medal_silver_2)[slot]
    "Gold" -> intArrayOf(R.drawable.medal_gold_0, R.drawable.medal_gold_1, R.drawable.medal_gold_2)[slot]
    else -> intArrayOf(R.drawable.medal_platinum_0, R.drawable.medal_platinum_1, R.drawable.medal_platinum_2)[slot]
}
