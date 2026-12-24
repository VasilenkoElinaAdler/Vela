package com.velaelina.cards
import androidx.test.platform.app.InstrumentationRegistry
import android.media.MediaPlayer
import android.net.Uri
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject
import java.security.MessageDigest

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
    // Generated from registered requirements and trusted producer evidence,
    // never from the runtime manifest under test. AndroidTest assets only.
    private fun oracle():JSONObject = JSONObject(InstrumentationRegistry.getInstrumentation()
        .context.assets.open("audio-expected.json").bufferedReader().use{it.readText()})
    private fun keys(obj:JSONObject)=obj.keys().asSequence().toSet()
    private fun assertInventory():AudioLibrary {
        val expected=oracle()
        assertEquals(1,expected.getInt("schema"))
        assertEquals(if(expectsQaVoicePack()) "qa" else "preview",expected.getString("profile"))
        val raw=JSONObject(context.assets.open("audio/audio_manifest.json").bufferedReader().use{it.readText()})
        assertEquals(1,raw.getInt("schema"))
        val lib=AudioLibrary.read(context)
        val locales=expected.getJSONArray("active_languages")
        val languages=(0 until locales.length()).map{locales.getString(it)}.toSet()
        assertEquals(languages,lib.languages)
        val actualLocales=raw.getJSONArray("active_languages")
        assertEquals(languages.size,actualLocales.length())
        assertEquals(languages,(0 until actualLocales.length()).map{actualLocales.getString(it)}.toSet())
        val voices=expected.getJSONObject("voices"); val actual=raw.getJSONObject("voices")
        assertEquals(languages,keys(voices)); assertEquals(keys(voices),keys(actual))
        for (lang in languages) {
            val terms=voices.getJSONObject(lang);val got=actual.getJSONObject(lang)
            assertEquals(keys(terms),keys(got))
            for (term in keys(terms)) {
                val id=terms.getString(term);assertEquals(id,got.getString(term))
                assertEquals(id,lib.voice(term,lang)?.id)
                assertEquals(AudioChannel.VOICE,lib.voice(term,lang)?.channel)
                assertEquals(lib.voice(term,lang),lib.voice(term,"$lang-XA"))
                assertNull(lib.voice(term,"zz"))
            }
        }
        val events=expected.getJSONObject("events");val gotEvents=raw.getJSONObject("events")
        assertEquals(keys(events),keys(gotEvents))
        for (event in keys(events)) {
            if(events.isNull(event)) {assertTrue(gotEvents.isNull(event));assertNull(lib.effect(event))}
            else {assertEquals(events.getString(event),gotEvents.getString(event));assertEquals(events.getString(event),lib.effect(event)?.id);assertEquals(AudioChannel.EFFECTS,lib.effect(event)?.channel)}
        }
        val clips=expected.getJSONObject("clips");val rawClips=raw.getJSONObject("clips")
        assertEquals(keys(clips),keys(rawClips));assertEquals(keys(clips),lib.clips.keys)
        for (id in keys(clips)) {
            val e=clips.getJSONObject(id);val r=rawClips.getJSONObject(id);val clip=lib.clips.getValue(id)
            assertEquals(e.getString("category"),r.getString("category"))
            assertEquals(e.getString("sha256"),clip.sha256);assertEquals(e.getInt("bytes"),clip.bytes)
            assertEquals("audio/clips/${clip.sha256}.ogg",clip.path)
        }
        assertNull(lib.voice("unknown","fr"));assertNull(lib.effect("legacy.race.wrong"));assertFalse(lib.clips.containsKey("legacy.race.wrong"))
        assertEquals(lib.clips.values.map{it.path.substringAfterLast('/')}.toSet(),context.assets.list("audio/clips")!!.toSet())
        return lib
    }
    // Historical name retained for mandatory D039/D041/C00 test identity.
    @Test fun QAV01_allFourLanguagesHaveAll29StableVoiceIds() { assertInventory() }
    @Test fun A08_AUD02_allSelectedAudioDecodesAndTermMappingsRemainExact() {
        val lib=assertInventory()
        lib.clips.values.distinctBy{it.path}.forEach{clip->
            val data=context.assets.open(clip.path).use{it.readBytes()}
            assertEquals(clip.bytes,data.size)
            assertEquals(clip.sha256,MessageDigest.getInstance("SHA-256").digest(data).joinToString(""){"%02x".format(it.toInt() and 0xff)})
            val file=File(context.cacheDir,"qa_"+clip.sha256+".ogg")
            file.writeBytes(data)
            val player=MediaPlayer.create(context,Uri.fromFile(file))
            try {assertNotNull(clip.id,player);assertTrue(clip.id,player!!.duration>0)}finally{player?.release();file.delete()}
        }
    }
}
