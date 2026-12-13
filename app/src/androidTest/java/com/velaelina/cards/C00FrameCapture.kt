package com.velaelina.cards

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.roundToInt

/** Test-only frame identity; selection cannot inspect the assertion or its result. */
internal object C00FrameCapture {
    private const val TAG="c00_test_frame_identity"
    private const val LOG="VelaC00Frame"
    private const val BUDGET_MS=5000L
    private val sequence=AtomicInteger(java.security.SecureRandom().nextInt(0x700000)+1)
    fun nextToken():Int=sequence.incrementAndGet() and 0xffffff

    @Composable
    fun MarkedContent(token:Int?,bottom:Boolean=false,content:@Composable ()->Unit) {
        Box(Modifier.fillMaxSize(),propagateMinConstraints=true) {
            content()
            if(token!=null) {
                val view=LocalView.current
                val registered=remember(token){AtomicBoolean(false)}
                SideEffect {
                    if(registered.compareAndSet(false,true)) {
                        Log.i(LOG,"generation=$token composed at="+SystemClock.elapsedRealtimeNanos())
                        if(Build.VERSION.SDK_INT>=29 && view.isHardwareAccelerated) {
                            view.viewTreeObserver.registerFrameCommitCallback {
                                // Submission is evidence only, not a display-readiness guarantee.
                                Log.i(LOG,"generation=$token frameCommit="+SystemClock.elapsedRealtimeNanos())
                            }
                        }
                    }
                }
                // Measured after content, no change to content constraints.
                Box(Modifier.matchParentSize().safeDrawingPadding()) {
                    Canvas(Modifier.align(if(bottom) Alignment.BottomEnd else Alignment.TopEnd)
                        .size(width=18.dp,height=12.dp).testTag(TAG)) {
                        val cw=size.width/6f; val ch=size.height/4f
                        for(row in 0 until 4) for(col in 0 until 6) {
                            val bit=(token ushr (row*6+col)) and 1
                            drawRect(if(bit==1) androidx.compose.ui.graphics.Color.Green else androidx.compose.ui.graphics.Color.Blue,
                                topLeft=Offset(col*cw,row*ch),size=Size(cw,ch))
                        }
                    }
                }
            }
        }
    }
    private fun rect(node:SemanticsNode):Rect {
        val p=node.positionInWindow
        val x=p.x.roundToInt(); val y=p.y.roundToInt()
        return Rect(x,y,x+node.size.width,y+node.size.height)
    }
    internal fun matches(bitmap:Bitmap,marker:Rect,token:Int):Boolean {
        if(marker.width()<6 || marker.height()<4 || marker.left<0 || marker.top<0 ||
            marker.right>bitmap.width || marker.bottom>bitmap.height) return false
        for(row in 0 until 4) for(col in 0 until 6) {
            val x=marker.left+((col+0.5)*marker.width()/6).toInt()
            val y=marker.top+((row+0.5)*marker.height()/4).toInt()
            val p=bitmap.getPixel(x,y)
            val expected=if(((token ushr (row*6+col)) and 1)==1) Color.GREEN else Color.BLUE
            if(abs(Color.red(p)-Color.red(expected))>8 ||
                abs(Color.green(p)-Color.green(expected))>8 ||
                abs(Color.blue(p)-Color.blue(expected))>8) return false
        }
        return true
    }
    // One bounded selection loop. A matched bitmap is handed to the caller exactly once.
    internal fun awaitMatchingFrame(token:Int,marker:Rect,deadline:Long,
        now:()->Long,screenshot:()->Bitmap?,pause:()->Unit,
        rejected:(Bitmap,Int)->Unit):Bitmap {
        var attempt=0
        while(now()<deadline) {
            val frame=screenshot(); attempt++
            if(frame!=null) {
                var accepted=false
                try {
                    if(now()<deadline && matches(frame,marker,token)) {
                        accepted=true
                        return frame
                    }
                    rejected(frame,attempt)
                } finally { if(!accepted) frame.recycle() }
            }
            if(now()<deadline) pause()
        }
        throw AssertionError("C00 frame generation $token not displayed within original 5000ms budget; attempts=$attempt")
    }
    fun capture(rule:ComposeTestRule,activity:MainActivity,name:String,token:Int,
        nodes:Map<String,SemanticsNode>):Bitmap {
        rule.waitForIdle()
        val markerInteraction=rule.onNodeWithTag(TAG).assertIsDisplayed()
        val markerNode=markerInteraction.fetchSemanticsNode()
        val area=rect(markerNode)
        for((key,node) in nodes) {
            check(!Rect.intersects(area,rect(node))) { "C00 marker overlaps measured region $key" }
        }
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val decor=activity.window.decorView
            val window=IntArray(2); val screen=IntArray(2)
            decor.getLocationInWindow(window); decor.getLocationOnScreen(screen)
            check(window.contentEquals(screen)) { "C00 window/display offset changed; original oracle cannot be applied" }
        }
        val automation=instrumentation.uiAutomation
        val started=SystemClock.elapsedRealtime()
        val deadline=started+BUDGET_MS
        var firstRejected:Bitmap?=null
        var rejectedCount=0
        var accepted:Bitmap?=null
        try {
            // Accessibility-idle and frame readiness share the original 5000ms budget.
            automation.waitForIdle(300,BUDGET_MS)
            accepted=awaitMatchingFrame(token,area,deadline,
                now={SystemClock.elapsedRealtime()},screenshot={automation.takeScreenshot()},
                pause={SystemClock.sleep(16)},rejected={frame,index->
                    rejectedCount++
                    Log.i(LOG,"$name generation=$token rejected=$index elapsed="+(SystemClock.elapsedRealtime()-started))
                    if(firstRejected==null) firstRejected=frame.copy(Bitmap.Config.ARGB_8888,false)
                })
            val elapsed=SystemClock.elapsedRealtime()-started
            check(rect(markerInteraction.fetchSemanticsNode())==area) { "Marker bounds changed during capture" }
            val captured=requireNotNull(accepted)
            Log.i(LOG,"$name generation=$token accepted rejected=$rejectedCount elapsed=$elapsed marker=$area")
            C00PixelEvidence.record(activity,"$name-frame",captured,nodes+("frameMarker" to markerNode),
                frame=org.json.JSONObject().put("generation",token).put("rejectedCount",rejectedCount)
                    .put("elapsedMs",elapsed).put("matched",true))
            accepted=null
            return captured
        } finally {
            accepted?.recycle()
            firstRejected?.let { frame ->
                try {
                    C00PixelEvidence.record(activity,"$name-rejected-first",frame,nodes+("frameMarker" to markerNode),
                        frame=org.json.JSONObject().put("generation",token).put("rejectedCount",rejectedCount)
                            .put("matched",false))
                } finally { frame.recycle() }
            }
        }
    }
}
