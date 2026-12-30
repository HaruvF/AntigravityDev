package com.antigravity.ironlog.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.abs

// Decide ownership at pointer-down. A fling or a swipe that merely reaches
// the first item must never turn into a dismissal.
internal fun canDismissBlock(handle:Boolean,atTop:Boolean,dy:Float,dx:Float,threshold:Float)=
    (handle || atTop) && dy>=threshold && dy>abs(dx)

@Composable internal fun BlockSheet(list:LazyListState,close:()->Unit,content:@Composable ()->Unit){
    val dismiss by rememberUpdatedState(close)
    Dialog(onDismissRequest=close,properties=DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=false)){
        Box(Modifier.fillMaxSize().systemBarsPadding().imePadding(),contentAlignment=Alignment.BottomCenter){
            Surface(Modifier.widthIn(max=640.dp).fillMaxWidth().heightIn(max=780.dp),
                shape=MaterialTheme.shapes.extraLarge,color=MaterialTheme.colorScheme.surfaceContainerLow){
                Column(Modifier.pointerInput(list){
                    val handleHeight=36.dp.toPx()
                    awaitEachGesture{
                        val first=awaitFirstDown(requireUnconsumed=false,pass=PointerEventPass.Initial)
                        val handle=first.position.y<=handleHeight
                        val top=!list.canScrollBackward && !list.isScrollInProgress
                        if(!handle && !top)return@awaitEachGesture
                        val threshold=(if(handle)48.dp else 96.dp).toPx()
                        while(true){
                            val event=awaitPointerEvent(PointerEventPass.Initial)
                            val point=event.changes.singleOrNull()?.takeIf{it.id==first.id}?:break
                            val delta=point.position-first.position
                            if(delta.y < -viewConfiguration.touchSlop)break
                            if(!point.pressed){
                                if(canDismissBlock(handle,top,delta.y,delta.x,threshold))dismiss()
                                break
                            }
                        }
                    }
                }){
                    Box(Modifier.height(36.dp).fillMaxWidth(),contentAlignment=Alignment.Center){
                        Box(Modifier.size(42.dp,4.dp).background(MaterialTheme.colorScheme.onSurfaceVariant,MaterialTheme.shapes.small))
                    }
                    content()
                }
            }
        }
    }
}
