package com.velaelina.cards

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.util.Log
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.Locale

/** Stable game event IDs; asset names and providers never enter the game rules. */
internal object AudioEvents {
    const val CORRECT="answer.correct"
    const val WRONG="answer.wrong"
    const val UPS="seagull.ups"
    const val STREAK="seagull.streak"
    const val COMPLETE="mission.complete"
    fun feedbackVoice(correct:Boolean,reaction:GameReaction?):String=when(reaction){
        GameReaction.COMPLETE->"reaction.complete"
        GameReaction.STREAK->"reaction.streak"
        GameReaction.ERROR->"reaction.ups"
        null->if(correct)"reaction.bravo" else "reaction.ups"
    }
    fun feedback(correct:Boolean,reaction:GameReaction?):String=when(reaction){
        GameReaction.COMPLETE->COMPLETE
        GameReaction.STREAK->STREAK
        GameReaction.ERROR->UPS
        null->if(correct)CORRECT else WRONG
    }
}
internal enum class AudioChannel { VOICE, EFFECTS }
internal data class SoundPreferences(val voice:Boolean=true,val effects:Boolean=true) {
    fun permits(channel:AudioChannel)=if(channel==AudioChannel.VOICE)voice else effects
}
internal data class AudioClip(val id:String,val path:String,val channel:AudioChannel,val volume:Float,val sha256:String,val bytes:Int)
internal class AudioLibrary(
    val languages:Set<String>,
    private val voices:Map<String,Map<String,String>>,
    private val events:Map<String,String>,
    val clips:Map<String,AudioClip>
) {
    // Voice follows the language of displayed learning content, not the device language.
    // No silent cross-language fallback.
    fun voice(termId:String,language:String):AudioClip? {
        val locale=languages.firstOrNull{it.equals(language,true)}
            ?:languages.firstOrNull{it.equals(language.substringBefore("-"),true)}
            ?:return null
        return voices[locale]?.get(termId)?.let(clips::get)
    }
    fun effect(eventId:String):AudioClip?=events[eventId]?.let(clips::get)
    companion object {
        fun read(context:Context):AudioLibrary {
            val obj=JSONObject(context.assets.open("audio/audio_manifest.json").bufferedReader().use{it.readText()})
            require(obj.getInt("schema")==1)
            val langs=obj.getJSONArray("active_languages")
            val languages=(0 until langs.length()).map{langs.getString(it)}.toSet()
            val voices=obj.getJSONObject("voices")
            val events=obj.getJSONObject("events")
            val clips=obj.getJSONObject("clips")
            val library=clips.keys().asSequence().associateWith{id->
                val c=clips.getJSONObject(id)
                val sha=c.getString("sha256")
                val path=c.getString("path")
                val size=c.getInt("bytes")
                val volume=c.getDouble("volume").toFloat()
                require(sha.matches(Regex("[a-f0-9]{64}"))&&path=="audio/clips/"+sha+".ogg"&&size in 1..1_000_000&&volume in 0f..1f)
                AudioClip(id,path,if(c.getString("category")=="voice")AudioChannel.VOICE else AudioChannel.EFFECTS,volume,sha,size)
            }
            return AudioLibrary(languages,voices.keys().asSequence().associateWith{lang->
                val terms=voices.getJSONObject(lang)
                terms.keys().asSequence().associateWith{terms.getString(it)}
            },events.keys().asSequence().filterNot{events.isNull(it)}.associateWith{events.getString(it)},library)
        }
    }
}

/** Priority: completion > accepted feedback > user-requested speech. Equal priority
 * replaces previous clip; never mix, queue or replay a sound after leaving a screen.
 */
internal object AudioPolicy {
    const val SPEECH=10
    const val FEEDBACK=20
    const val COMPLETE=30
    fun priority(event:String)=if(event==AudioEvents.COMPLETE)COMPLETE else FEEDBACK
    fun mayPlay(settings:SoundPreferences,channel:AudioChannel,requested:Int,current:Int?) =
        settings.permits(channel)&&(current==null||requested>=current)
}

/** A single lifecycle-owned local player; missing audio cannot block an image or attempt. */
internal class AudioController(context:Context) {
    private val ctx=context.applicationContext
    private val prefs=ctx.getSharedPreferences("vela_audio",Context.MODE_PRIVATE)
    val library=runCatching{AudioLibrary.read(ctx)}.onFailure{Log.w("VelaAudio","Audio catalogue unavailable",it)}.getOrNull()
    private var player:MediaPlayer?=null
    private var channel:AudioChannel?=null
    private var priority:Int?=null
    private var onFinished: ((Boolean) -> Unit)? = null
    val settings get()=SoundPreferences(prefs.getBoolean("voice_enabled",true),prefs.getBoolean("effects_enabled",true))
    fun setSettings(value:SoundPreferences) {
        prefs.edit().putBoolean("voice_enabled",value.voice).putBoolean("effects_enabled",value.effects).apply()
        if(channel?.let{!value.permits(it)}==true)stop()
    }
    private val bundledClips by lazy {
        runCatching { ctx.assets.list("audio/clips").orEmpty().toSet() }.getOrDefault(emptySet())
    }

    fun canPlayVoice(termId: String, language: String): Boolean =
        settings.voice && library?.voice(termId, language)?.path?.substringAfterLast('/')
            ?.let(bundledClips::contains) == true

    fun playVoice(termId:String,language:String):Boolean=play(library?.voice(termId,language),AudioPolicy.SPEECH)
    fun playEffect(event:String):Boolean=play(library?.effect(event),AudioPolicy.priority(event))
    /** Only the explicitly displayed terms. Real completion starts the next
     * clip; stop/error/replacement clears the highlight and cancels the rest.
     * All calls are on the UI thread, as with the existing controller.
     */
    fun playVoiceSequence(terms: List<String>, language: String, onPlaying: (String?) -> Unit): Boolean {
        if (terms.isEmpty() || terms.any { !canPlayVoice(it,language) }) return false
        if (!AudioPolicy.mayPlay(settings,AudioChannel.VOICE,AudioPolicy.SPEECH,priority)) return false
        fun next(index: Int): Boolean {
            if (index >= terms.size) { onPlaying(null); return true }
            val term = terms[index]
            val started = play(library?.voice(term,language),AudioPolicy.SPEECH) { completed ->
                if (completed) next(index+1) else onPlaying(null)
            }
            if (started) onPlaying(term) else onPlaying(null)
            return started
        }
        return next(0)
    }
    /** Correct-answer feedback and speech use one player. Stop/replacement
     * cancels the rest of the sequence; unavailable audio is non-blocking.
     */
    fun playFeedbackThenVoice(event:String,termId:String,language:String,
        onSpeaking:(String?)->Unit={},onDone:()->Unit) =
        playFeedbackThenVoices(event,listOf(termId),language,onSpeaking,onDone)

    fun playFeedbackThenVoices(event:String,terms:List<String>,language:String,
        onSpeaking:(String?)->Unit={},onDone:()->Unit) {
        stop()
        var settled=false
        fun done() { if (!settled) { settled=true; onSpeaking(null);onDone() } }
        fun speak(index:Int) {
            if (settled) return
            if (index >= terms.size) { done();return }
            val term=terms[index]
            if (!canPlayVoice(term,language)) { speak(index+1);return }
            val started=play(library?.voice(term,language),AudioPolicy.SPEECH) { completed ->
                if (completed) speak(index+1) else done()
            }
            if (started && !settled) onSpeaking(term) else done()
        }
        val started=play(library?.effect(event),AudioPolicy.priority(event)) { completed ->
            if (completed) speak(0) else done()
        }
        if (!started && !settled) speak(0)
    }

    private fun localFile(clip:AudioClip):File {
        val cache=File(ctx.cacheDir,"vela_audio_v1").apply{mkdirs()}
        val file=File(cache,clip.sha256+".ogg")
        if(file.isFile&&file.length()==clip.bytes.toLong())return file
        val bytes=ctx.assets.open(clip.path).use{it.readBytes()}
        val digest=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){b->"%02x".format(Locale.ROOT,b.toInt() and 255)}
        require(bytes.size==clip.bytes&&digest==clip.sha256)
        file.writeBytes(bytes)
        return file
    }
    private fun play(clip:AudioClip?,requested:Int, finished: ((Boolean) -> Unit)? = null):Boolean {
        if(clip==null||!AudioPolicy.mayPlay(settings,clip.channel,requested,priority))return false
        stop()
        var pending:MediaPlayer?=null
        return try {
            val file=localFile(clip)
            val p=MediaPlayer()
            pending=p
            p.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(if(clip.channel==AudioChannel.VOICE)AudioAttributes.CONTENT_TYPE_SPEECH else AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            p.setDataSource(ctx,Uri.fromFile(file))
            p.setVolume(clip.volume,clip.volume)
            p.setOnCompletionListener{if(player===it)finish(true)}
            p.setOnErrorListener{mp,_,_->if(player===mp)finish(false);true}
            p.prepare()
            player=p;channel=clip.channel;priority=requested;onFinished=finished
            p.start()
            true
        } catch(e:Exception) {
            if(player===pending)stop() else runCatching{pending?.release()}
            Log.w("VelaAudio","Local clip unavailable: "+clip.id,e)
            false
        }
    }
    private fun finish(completed: Boolean) {
        val old=player
        val callback=onFinished
        player=null;channel=null;priority=null;onFinished=null
        runCatching{old?.release()}
        callback?.invoke(completed)
    }
    fun stop() = finish(false)
}
