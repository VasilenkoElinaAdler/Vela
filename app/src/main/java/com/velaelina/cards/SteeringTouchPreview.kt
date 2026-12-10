package com.velaelina.cards

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.cos
import kotlin.math.sin

/** Technical trial based on the last M04 proposed parameters, not a released
 * assessment. Only the approved caña -> opposite bow relation is normative.
 * No reward, penalty, production route, new art, or task ID is introduced.
 */
internal object SteeringTrial {
    const val MAX_TILLER = 35f
    const val MAX_SPEED = 40f
    private val centre = Offset(382f,608f)
    private fun rotate(p:Offset,degrees:Float):Offset {
        val a=Math.toRadians(degrees.toDouble())
        val c=cos(a).toFloat();val s=sin(a).toFloat()
        return Offset(c*p.x-s*p.y,s*p.x+c*p.y)
    }
    fun pivot(heading:Float)=centre+rotate(Offset(0f,144f),heading)
    fun handlePoint(heading:Float,rudder:Float)=pivot(heading)+rotate(Offset(0f,-70f),heading+rudder)
    fun canGrab(point:Offset,heading:Float,rudder:Float):Boolean {
        // Trial hit corridor around the internal caña, not the hull or background.
        val local=rotate(point-pivot(heading),-heading-rudder)
        return local.x in -40f..40f && local.y in -132f..-24f
    }
    fun tiller(point:Offset,heading:Float):Float {
        val p=point-pivot(heading)
        return (SteeringGeometry.tillerAngle(p.x,p.y,heading)?:0f).coerceIn(-MAX_TILLER,MAX_TILLER)
    }
    fun advance(heading:Float,rudder:Float,seconds:Float):Float =
        heading-rudder.coerceIn(-MAX_TILLER,MAX_TILLER)/MAX_TILLER*MAX_SPEED*seconds.coerceAtLeast(0f)
}

/** Reuses the existing SteeringScreen and four original layers. Can be
 * exercised in isolated Android tests; no automatic grading yet. */
@Composable
internal fun SteeringTouchPreview(
    initialHeading:Float,targetHeading:Float,onHome:()->Unit,onMissions:()->Unit,
    onPose:(Float,Float)->Unit={_,_->},
) {
    SteeringInteraction(initialHeading,targetHeading,onPose=onPose) { heading,rudder,input ->
        SteeringScreen(heading,rudder,targetHeading,onHome,onMissions,input)
    }
}

@Composable
internal fun SteeringInteraction(
    initialHeading:Float,targetHeading:Float,blocked:Boolean=false,resetKey:Any?=null,
    onPose:(Float,Float)->Unit={_,_->},onRelease:(Float)->Unit={},
    content:@Composable (Float,Float,Modifier)->Unit,
) {
    var heading by remember(initialHeading,targetHeading,resetKey){mutableFloatStateOf(initialHeading)}
    var rudder by remember(initialHeading,targetHeading,resetKey){mutableFloatStateOf(0f)}
    var finger by remember(initialHeading,targetHeading,resetKey){mutableStateOf<Offset?>(null)}
    val latestHeading by rememberUpdatedState(heading)
    val latestRudder by rememberUpdatedState(rudder)
    val report by rememberUpdatedState(onPose)
    val release by rememberUpdatedState(onRelease)
    val dragging=finger!=null && !blocked
    LaunchedEffect(dragging,initialHeading,targetHeading,resetKey) {
        if(dragging) {
            var previous=withFrameNanos{it}
            while(true) {
                val point=finger?:break
                val now=withFrameNanos{it}
                if(finger==null)break
                rudder=SteeringTrial.tiller(point,heading)
                heading=SteeringTrial.advance(heading,rudder,((now-previous)/1_000_000_000f).coerceIn(0f,.05f))
                previous=now
            }
        }
        rudder=0f
    }
    SideEffect{report(heading,rudder)}
    val input=Modifier.pointerInput(initialHeading,targetHeading,blocked,resetKey) {
        awaitEachGesture {
            val down=awaitFirstDown(requireUnconsumed=false)
            val ratio=size.width/767f
            if(blocked || ratio<=0f || !SteeringTrial.canGrab(down.position/ratio,latestHeading,latestRudder))return@awaitEachGesture
            down.consume()
            var acceptedRelease=false
            try {
                while(true) {
                    val event=awaitPointerEvent()
                    val change=event.changes.firstOrNull{it.id==down.id}?:break
                    if(change.isConsumed || event.changes.any{it.id!=down.id&&it.pressed})break
                    if(!change.pressed) {
                        acceptedRelease=finger!=null
                        change.consume()
                        break
                    }
                    // A touch alone does not rotate. Only actual displacement starts the trial.
                    if(finger!=null || (change.position-down.position).getDistance()>3f*ratio)
                        finger=change.position/ratio
                    change.consume()
                }
            } finally { finger=null;rudder=0f }
            if(acceptedRelease)release(latestHeading)
        }
    }
    content(heading,rudder,input)
}
