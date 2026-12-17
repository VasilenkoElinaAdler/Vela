package com.velaelina.cards

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class C00FrameCaptureTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val marker = Rect(0,0,24,16)
    private val token = 0x71b4a2
    private fun fixture(generation:Int?=null, pixel:Int=Color.BLACK):Bitmap =
        Bitmap.createBitmap(64,64,Bitmap.Config.ARGB_8888).apply {
            eraseColor(pixel)
            if(generation!=null) for(y in 0 until 16) for(x in 0 until 24) {
                val bit=(generation shr ((y/4)*6+x/4)) and 1
                setPixel(x,y,if(bit==1) Color.GREEN else Color.BLUE)
            }
        }
    private fun select(vararg frames:Bitmap):Pair<Bitmap,Int> {
        var index=0; var now=0L
        val accepted=C00FrameCapture.awaitMatchingFrame(token,marker,5000,
            now={now},screenshot={frames[index++]},pause={now+=20},rejected={_,_->})
        return accepted to index
    }
    @Test fun FRAME01_rejectHomeEvenIfOraclePixelLooksCorrect() {
        val home=fixture(pixel=Color.rgb(245,210,161)); val current=fixture(token)
        val (result,count)=select(home,current)
        try { assertSame(current,result); assertEquals(2,count); assertTrue(home.isRecycled) }
        finally { result.recycle() }
    }
    @Test fun FRAME02_rejectPreviousHeaderGeneration() {
        val previous=fixture(token-1); val current=fixture(token)
        val (result,count)=select(previous,current)
        try { assertSame(current,result); assertEquals(2,count); assertTrue(previous.isRecycled) }
        finally { result.recycle() }
    }
    @Test fun FRAME03_badPixelOnMatchingFrameMustFailWithoutRetry() {
        val bad=fixture(token); val better=fixture(token,Color.rgb(245,210,161))
        val (result,count)=select(bad,better)
        try {
            val p=result.getPixel(40,40)
            assertFalse(Color.red(p)>180 && Color.green(p)>140 && Color.blue(p) in 70..215)
            assertSame(bad,result); assertEquals(1,count); assertFalse(better.isRecycled)
        } finally { result.recycle(); better.recycle() }
    }
    @Test fun FRAME04_deadlineAndLateFrameFailClosed() {
        var now=0L; var calls=0
        val failure=runCatching {
            C00FrameCapture.awaitMatchingFrame(token,marker,5000,now={now},
                screenshot={calls++;fixture()},pause={now+=1000},rejected={_,_->})
        }.exceptionOrNull()
        assertTrue(failure is AssertionError); assertEquals(5,calls)
        now=0
        val late=fixture(token)
        val lateFailure=runCatching {
            C00FrameCapture.awaitMatchingFrame(token,marker,5000,now={now},
                screenshot={now=5000;late},pause={},rejected={_,_->})
        }.exceptionOrNull()
        assertTrue(lateFailure is AssertionError); assertTrue(late.isRecycled)
    }
    @Test fun FRAME05_correctFrameAcceptedWithoutRetry() {
        val frame=fixture(token,Color.rgb(245,210,161))
        val (result,count)=select(frame)
        try { assertSame(frame,result); assertEquals(1,count) } finally { result.recycle() }
    }
    @Test fun FRAME06_markerDoesNotMoveMeasuredNodeAndChangesWithGeneration() {
        val generation=mutableStateOf<Int?>(null)
        val a=C00FrameCapture.nextToken(); val b=C00FrameCapture.nextToken()
        rule.runOnIdle {
            rule.activity.setContent {
                C00FrameCapture.MarkedContent(generation.value,bottom=true) {
                    Box(Modifier.fillMaxSize()) {
                        Box(Modifier.size(80.dp).testTag("frame_fixture_measured"))
                    }
                }
            }
        }
        val measured=rule.onNodeWithTag("frame_fixture_measured").assertIsDisplayed()
        val before=measured.fetchSemanticsNode().boundsInRoot
        for(value in listOf(a,b)) {
            rule.runOnIdle { generation.value=value }
            val node=measured.fetchSemanticsNode()
            assertEquals(before,node.boundsInRoot)
            val frame=C00FrameCapture.capture(rule,rule.activity,"frame-fixture-"+value,value,mapOf("measured" to node))
            frame.recycle()
            assertEquals(before,measured.fetchSemanticsNode().boundsInRoot)
        }
    }
}
