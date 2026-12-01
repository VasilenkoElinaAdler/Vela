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
        assertEquals(14,top.size)
        assertTrue(runCatching{readMissionAssets(PartsMission.SIDE,missingSide)}.isFailure)
        assertEquals(13,readMissionAssets(PartsMission.SIDE){context.assets.open(it)}.size)
    }
    @Test fun A08_allFourteenAudioFilesDecode() {
        val files=(readMissionAssets(PartsMission.TOP){context.assets.open(it)}+readMissionAssets(PartsMission.SIDE){context.assets.open(it)}).filterKeys{it.endsWith(".ogg")}
        assertEquals(14,files.size)
        files.forEach{(name,bytes)->
            val file=File(context.cacheDir,"qa_"+name)
            file.writeBytes(bytes)
            val player=MediaPlayer.create(context,Uri.fromFile(file))
            try {assertNotNull(name,player);assertTrue(name,player!!.duration>0)}finally{player?.release();file.delete()}
        }
    }
}
