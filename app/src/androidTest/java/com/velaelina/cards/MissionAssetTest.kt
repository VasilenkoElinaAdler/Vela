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
    @Test fun A08_AUD02_allSelectedAudioDecodesAndTermMappingsRemainExact() {
        val lib=AudioLibrary.read(context)
        val expected=listOf("proa","popa","babor","estribor","timon","foque","vela_mayor","casco","orza","botavara","mastil")
        assertEquals(setOf("es"),lib.languages)
        expected.forEach{term->assertEquals("voice.es."+term,lib.voice(term,"es-ES")?.id)}
        assertNull(lib.voice("proa","en"))
        assertNull(lib.voice("invented","es"))
        assertEquals(lib.effect("answer.wrong")?.sha256,lib.effect("legacy.race.wrong")?.sha256)
        assertEquals(14,lib.clips.values.map{it.path}.distinct().size)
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
