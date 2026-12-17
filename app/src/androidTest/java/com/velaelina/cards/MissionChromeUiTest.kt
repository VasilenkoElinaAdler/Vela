package com.velaelina.cards

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class MissionChromeUiTest {
    @get:Rule val rule=createAndroidComposeRule<MainActivity>()
    private val context get()=rule.activity.applicationContext
    private val ids=listOf("top","side","courses","m04","m05","m06","m07")
    private val counts=listOf(7,6,8,4,8,4,6)
    private val expected=mapOf(
        AppLanguage.ES to listOf("Partes del velero","Partes del velero","Rumbos","Manejo del timón","Orzar y arribar","Virada y trasluchada","Posición de la vela"),
        AppLanguage.EN to listOf("Parts of a sailboat","Parts of a sailboat","Points of sail","Steering","Heading up and bearing away","Tacking and gybing","Sail position"),
        AppLanguage.FR to listOf("Parties du voilier","Parties du voilier","Allures","Barrer","Lofer et abattre","Virement de bord et empannage","Position de la voile"),
        AppLanguage.RU to listOf("Части яхты","Части яхты","Курсы к ветру","Управление рулём","Приведение и уваливание","Повороты оверштаг и фордевинд","Положение паруса")
    )

    @org.junit.After fun restoreLocale() {
        rule.mainClock.autoAdvance=true
        check(AppLanguage.select(context,AppLanguage.ES))
    }

    private fun reset(language:AppLanguage=AppLanguage.ES,unlock:Boolean=true) {
        rule.mainClock.autoAdvance=true
        if(rule.onAllNodesWithTag("mission_home").fetchSemanticsNodes().isNotEmpty())
            rule.onNodeWithTag("mission_home").performClick()
        rule.runOnIdle {
            val p=context.getSharedPreferences("vela_progress",Context.MODE_PRIVATE)
            check(p.edit().clear().putBoolean("training_migrated_v2",true)
                .putStringSet("training_earned_tasks_v2",if(unlock)MissionRegistry.taskIds else emptySet()).commit())
            check(AppLanguage.select(context,language))
        }
        rule.activityRule.scenario.recreate()
        rule.onNodeWithTag("home_play").performScrollTo().performClick()
    }
    private fun enter(index:Int) {
        rule.onNodeWithTag("mission_"+ids[index]).performScrollTo().assertIsEnabled().performClick()
        rule.onNodeWithTag("mission_header_title").assertIsDisplayed()
    }
    private fun back() {
        rule.onNodeWithTag("missions_back").assertIsDisplayed().performClick()
    }

    private fun checkTitle(language:AppLanguage,i:Int,stars:Int=0,lives:Int=3) {
        val label=(i+1).toString().padStart(2,'0')+" · "+expected.getValue(language)[i]
        val local=language.localizedContext(context)
        val title=rule.onNodeWithTag("mission_header_title").assertIsDisplayed()
        val actual=title.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].single().text
        assertEquals(label,actual.replace(Regex("\\s+")," "))
        rule.onNodeWithTag("progress_stars").assertContentDescriptionEquals(local.getString(R.string.progress_tasks,stars,counts[i]))
        rule.onNodeWithTag("progress_hearts").assertContentDescriptionEquals(local.getString(R.string.progress_lives,lives,3))
        rule.onNodeWithText(local.getString(R.string.progress_attempt_stars,stars,counts[i])).assertDoesNotExist()
    }

    @Test fun activeMissionTitleAndRealAccessibleScoreInAllLocales() {
        for(language in AppLanguage.entries) {
            reset(language)
            for(i in ids.indices) {
                enter(i)
                checkTitle(language,i)
                back()
            }
        }
    }

    private fun near(pixel:Int,r:Int,g:Int,b:Int)=
        kotlin.math.abs(android.graphics.Color.red(pixel)-r)<=3 &&
        kotlin.math.abs(android.graphics.Color.green(pixel)-g)<=3 &&
        kotlin.math.abs(android.graphics.Color.blue(pixel)-b)<=3

    // Inspect the actual rendered screen, not palette constants or modifier equality.
    @Test fun actualOuterInnerFramesAndCorners() {
        reset()
        for(i in ids.indices) {
            enter(i)
            val inner=when(i) {
                1 -> rule.onNodeWithTag("parts_field").performScrollTo().assertIsDisplayed().fetchSemanticsNode()
                3 -> rule.onNodeWithTag("m04_steering_field").assertIsDisplayed().fetchSemanticsNode()
                5 -> rule.onNodeWithTag("m06_trajectory_field").assertIsDisplayed().fetchSemanticsNode()
                6 -> rule.onNodeWithTag("m07_field").assertIsDisplayed().fetchSemanticsNode()
                else -> null
            }
            val title=rule.onNodeWithTag("mission_header_title").fetchSemanticsNode()
            val root=rule.onRoot(useUnmergedTree=true).fetchSemanticsNode()
            val bitmap=requireNotNull(androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
            try {
                val y0=(title.positionInWindow.y+title.size.height).toInt().coerceIn(0,bitmap.height-1)
                val bottom=(root.positionInWindow.y+root.size.height).toInt().coerceIn(y0+1,bitmap.height)
                val width=bitmap.width
                val height=bottom-y0
                var longestPink=0
                var longestLilac=0
                // Detect uninterrupted frame segments; isolated text/symbol pixels cannot satisfy this.
                for(x in 0 until width) {
                    var pink=0;var lilac=0
                    for(y in y0 until bottom) {
                        val p=bitmap.getPixel(x,y)
                        pink=if(near(p,255,32,166))pink+1 else 0
                        lilac=if(near(p,226,201,255))lilac+1 else 0
                        longestPink=maxOf(longestPink,pink)
                        longestLilac=maxOf(longestLilac,lilac)
                    }
                }
                assertTrue("M"+(i+1)+" missing outer pink frame",longestPink>height/3)
                if(i!=0)assertTrue("M"+(i+1)+" missing lilac inner frame",longestLilac>height/10)
                if(inner!=null) {
                    val left=inner.positionInWindow.x.toInt()
                    val top=inner.positionInWindow.y.toInt()
                    val dp=rule.activity.resources.displayMetrics.density
                    val mid=left+inner.size.width/2
                    // An actual rounded upper-left corner is not solid lilac;
                    // a straight top-edge segment must be lilac across the centre.
                    assertTrue(left in 0 until width && top in y0 until bottom)
                    assertTrue(mid in 0 until width && top+(dp*3).toInt()<bottom)
                    val edge=(0..(dp*3).toInt()).any{dy->near(bitmap.getPixel(mid,top+dy),226,201,255)}
                    assertTrue("missing inner top edge M"+(i+1),edge)
                    assertFalse("square inner corner M"+(i+1),near(bitmap.getPixel(left+(dp*2).toInt(),top+(dp*2).toInt()),226,201,255))
                }
                C00PixelEvidence.record(rule.activity,"c01-frame-"+ids[i],bitmap,
                    if(inner==null)mapOf("title" to title) else mapOf("title" to title,"field" to inner))
            } finally {bitmap.recycle()}
            back()
        }
    }

    @Test fun fullTitleBoundsAcrossProfilesAndFontScales() {
        // Both independently configured Android CI profiles execute this test.
        // On this profile visit every mission in every locale; observe the actual text layout.
        for(language in AppLanguage.entries) {
            reset(language)
            for(i in ids.indices) {
                enter(i)
                checkTitle(language,i)
                val title=rule.onNodeWithTag("mission_header_title",useUnmergedTree=true)
                val t=title.fetchSemanticsNode()
                val stars=rule.onNodeWithTag("progress_stars",useUnmergedTree=true).fetchSemanticsNode()
                val header=rule.onNodeWithTag("mission_header",useUnmergedTree=true).fetchSemanticsNode()
                val b=t.boundsInRoot
                assertTrue("title must be below stars",b.top>=stars.boundsInRoot.bottom-1)
                assertTrue("title must fit header",b.left>=header.boundsInRoot.left-1 && b.right<=header.boundsInRoot.right+1 && b.bottom<=header.boundsInRoot.bottom+1)
                assertTrue(b.width>0 && b.height>0)
                val fit=rule.onAllNodes(SemanticsMatcher.keyIsDefined(VelaTextFits),useUnmergedTree=true)
                    .fetchSemanticsNodes().filter{it.boundsInRoot.left<b.right && it.boundsInRoot.right>b.left && it.boundsInRoot.top<b.bottom && it.boundsInRoot.bottom>b.top}
                assertTrue("title layout measurement absent",fit.isNotEmpty())
                fit.forEach{assertTrue("clipped title "+expected.getValue(language)[i],it.config[VelaTextFits])}
                back()
            }
        }
    }

    private fun word()=rule.onNodeWithTag("parts_word").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].first().text
    private fun answer(term:String) {
        rule.onNodeWithTag("parts_field").tapDiagramPoint(partPoint(term,false))
        rule.mainClock.advanceTimeBy(1800)
        rule.waitForIdle()
    }

    @Test fun realTouchTargetsAndNavigationRemainUnchanged() {
        reset(unlock=false)
        rule.onNodeWithTag("mission_side").performScrollTo().assertIsNotEnabled()
        enter(0)
        val home=rule.onNodeWithTag("mission_home").getUnclippedBoundsInRoot()
        val backButton=rule.onNodeWithTag("missions_back").getUnclippedBoundsInRoot()
        val listen=rule.onNodeWithTag("mission_listen").getUnclippedBoundsInRoot()
        for(bounds in listOf(home,backButton,listen)) {
            assertTrue((bounds.bottom-bounds.top).value>=47.5f)
            assertTrue((bounds.right-bounds.left).value>=47.5f)
        }
        val store=GameProgressStore(context)
        val before=store.resumeAttempt(PartsMission.TOP)
        answer(word())
        val after=store.resumeAttempt(PartsMission.TOP)
        assertEquals(before.revision+1,after.revision)
        assertEquals(1,after.stars)
        back()
        enter(0)
        checkTitle(AppLanguage.ES,0,1)
        rule.onNodeWithTag("mission_home").performTouchInput{click(center)}
        rule.onNodeWithTag("home_play").performScrollTo().assertIsDisplayed().performClick()
        enter(0)
        assertEquals(after.attemptId,store.resumeAttempt(PartsMission.TOP).attemptId)
        checkTitle(AppLanguage.ES,0,1)
    }

    @Test fun scoreFeedbackResultAndRecoveryStates() {
        reset(unlock=false)
        enter(0)
        val terms=listOf("PROA","POPA","BABOR","ESTRIBOR","TIMÓN","FOQUE","VELA MAYOR")
        answer(terms.first{it!=word()})
        checkTitle(AppLanguage.ES,0,0,2)
        answer(word())
        checkTitle(AppLanguage.ES,0,0,2)
        answer(word())
        checkTitle(AppLanguage.ES,0,1,3)
        repeat(3){answer(terms.first{it!=word()})}
        rule.onNodeWithText("¡Inténtalo de nuevo!").revealOnScreen().assertIsDisplayed()
        checkTitle(AppLanguage.ES,0,1,0)
        rule.activityRule.scenario.recreate()
        checkTitle(AppLanguage.ES,0,1,0)
        rule.onNodeWithText("Jugar otra vez").revealOnScreen().performClick()
        checkTitle(AppLanguage.ES,0)
    }

    @Test fun m01OriginalOutsideMaskAndAssetGeometry() {
        // Literal independent oracle from the original CI75 boat.webp, decoded
        // in row order before editing. The fixed radius-50 perimeter mask is
        // outside [16,16]..[862,882]; all 731993 unmasked RGB pixels must match.
        val bytes=readMissionAssets(PartsMission.TOP,context.assets::open).getValue("boat.webp")
        val image=requireNotNull(android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.size))
        try {
            assertEquals(879,image.width);assertEquals(899,image.height)
            val digest=java.security.MessageDigest.getInstance("SHA-256")
            val pixels=IntArray(image.width)
            var retained=0
            for(y in 0 until image.height) {
                image.getPixels(pixels,0,image.width,0,y,image.width,1)
                for(x in pixels.indices) {
                    val dx=maxOf(66-x,x-812,0)
                    val dy=maxOf(66-y,y-832,0)
                    if(dx*dx+dy*dy<=2500) {
                        val p=pixels[x]
                        digest.update(byteArrayOf((p shr 16).toByte(),(p shr 8).toByte(),p.toByte()))
                        retained++
                    }
                }
            }
            assertEquals(731993,retained)
            assertEquals("8e71f92cc4f2b794247b66b95b32bc459a229045851fae822cf888730247d7e0",digest.digest().joinToString(""){"%02x".format(it.toInt() and 255)})
        } finally {image.recycle()}
        reset(unlock=false);enter(0)
        val field=rule.onNodeWithTag("parts_field").performScrollTo().assertIsDisplayed()
        val size=field.fetchSemanticsNode().size
        assertEquals(879f/899f,size.width.toFloat()/size.height,0.008f)
        val bitmap=requireNotNull(androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot())
        try {C00PixelEvidence.record(rule.activity,"c01-m01-mask",bitmap,mapOf("field" to field.fetchSemanticsNode()))}
        finally {bitmap.recycle()}
        answer(word())
        checkTitle(AppLanguage.ES,0,1)
    }
}
