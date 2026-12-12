package com.velaelina.cards
import androidx.test.platform.app.InstrumentationRegistry
import android.media.MediaPlayer
import android.net.Uri
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class MissionAssetTest {
    private val context get()=InstrumentationRegistry.getInstrumentation().targetContext
    @Test fun N10_scopeMissingSideArchiveDoesNotBlockTop() {
        val missingSide:(String)->java.io.InputStream={name->
            if(name=="vela_parts_side_assets.zip")throw java.io.FileNotFoundException(name)
            context.assets.open(name)
        }
        val top=readMissionAssets(PartsMission.TOP,missingSide)
        assertEquals(setOf("boat.webp","reaction_error.webp","reaction_streak.webp","reaction_finish.webp"),top.keys)
        assertTrue(runCatching{readMissionAssets(PartsMission.SIDE,missingSide)}.isFailure)
        assertEquals(setOf("boat_side.webp","reaction_error.webp","reaction_streak.webp","reaction_finish.webp"),readMissionAssets(PartsMission.SIDE){context.assets.open(it)}.keys)
    }
    @Test fun QAV01_allFourLanguagesHaveAll29StableVoiceIds() {
        val lib=AudioLibrary.read(context)
        val terms=setOf("proa","popa","babor","estribor","timon","foque","vela_mayor","casco","orza","botavara","mastil",
            "cenida","traves","largo","empopada","m04.question","m04.target","m05.question","m05.choose","m06.question",
            "m06.virada","m06.trasluchada","m07.cazada","m07.intermedia","m07.lascada",
            "reaction.bravo","reaction.ups","reaction.streak","reaction.complete")
        val baselineTerms=setOf("proa","popa","babor","estribor","timon","foque","vela_mayor","casco","orza","botavara","mastil",
            "cenida","traves","largo","empopada")
        val qa=expectsQaVoicePack()
        assertEquals(if(qa) setOf("es","en","fr","ru") else setOf("es"),lib.languages)
        for(lang in listOf("es","en","fr","ru")) for(term in terms) {
            val clip=lib.voice(term,lang)
            if(qa || (lang=="es" && term in baselineTerms)) {
                assertEquals("voice.$lang.$term",clip?.id)
                assertEquals(AudioChannel.VOICE,clip?.channel)
            } else assertNull("$lang/$term: baseline must not contain QA speech",clip)
        }
        assertEquals(if(qa) 116 else 15,lib.clips.values.count{it.channel==AudioChannel.VOICE})
        assertEquals(3,lib.clips.values.count{it.channel==AudioChannel.EFFECTS})
        assertNull(lib.voice("proa","zz"))
        assertNull(lib.voice("unknown","fr"))
    }
    @Test fun A08_AUD02_allSelectedAudioDecodesAndTermMappingsRemainExact() {
        val lib=AudioLibrary.read(context)
        val expected=listOf(
            "proa","popa","babor","estribor","timon","foque","vela_mayor","casco","orza","botavara","mastil",
            "cenida","traves","largo","empopada"
        )
        assertTrue("es" in lib.languages)
        assertTrue(lib.languages.size<=4)
        lib.languages.forEach{language->
            expected.forEach{term->assertEquals(AudioChannel.VOICE,lib.voice(term,language)?.channel)}
        }
        assertEquals(lib.voice("proa","es"),lib.voice("proa","es-ES"))
        assertNull(lib.voice("proa","zz"))
        assertNull(lib.voice("invented","es"))
        listOf("answer.correct","answer.wrong","seagull.ups","seagull.streak","mission.complete").forEach{event->
            assertEquals(event,AudioChannel.EFFECTS,lib.effect(event)?.channel)
        }
        assertNull("Retired prototype event must not be packaged",lib.effect("legacy.race.wrong"))
        assertFalse(lib.clips.containsKey("legacy.race.wrong"))
        lib.clips.values.distinctBy{it.path}.forEach{clip->
            val data=context.assets.open(clip.path).use{it.readBytes()}
            assertEquals(clip.bytes,data.size)
            val file=File(context.cacheDir,"qa_"+clip.sha256+".ogg")
            file.writeBytes(data)
            val player=MediaPlayer.create(context,Uri.fromFile(file))
            try {assertNotNull(clip.id,player);assertTrue(clip.id,player!!.duration>0)}finally{player?.release();file.delete()}
        }
    }
}
