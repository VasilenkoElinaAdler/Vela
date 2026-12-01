package com.velaelina.cards

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.io.File
import java.util.zip.ZipInputStream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val PartsNight = VelaPalette.Night
private val PartsPurple = VelaPalette.Purple
private val PartsPink = VelaPalette.Pink
private val PartsGold = VelaPalette.Gold
private val PartsMint = VelaPalette.Mint
private val PartsMuted = VelaPalette.Muted
internal val SharedFeedbackFiles=setOf("correct.ogg","ups.ogg","finish.ogg","reaction_error.webp","reaction_streak.webp","reaction_finish.webp")
/** Pure scoped archive reader: only current mission's dependencies are opened. */
internal fun readMissionAssets(mission:PartsMission,openArchive:(String)->java.io.InputStream):Map<String,ByteArray> {
    val files=mission.parts.map{it.audio}.toSet()+SharedFeedbackFiles+mission.art
    val data=mutableMapOf<String,ByteArray>()
    for(archive in mission.archives) {
        ZipInputStream(openArchive(archive)).use { zip ->
            while(true) {
                val entry=zip.nextEntry?:break
                if(entry.name in files) {
                    val bytes=zip.readBytes()
                    require(bytes.size in 1..1_000_000)
                    require(data.put(entry.name,bytes)==null)
                }
                zip.closeEntry()
            }
        }
    }
    require(data.keys==files)
    return data
}
private class PartAssets(context:Context,mission:PartsMission) {
    private val cache=File(context.cacheDir,"vela_parts_v1").apply{mkdirs()}
    private var player:MediaPlayer?=null
    private val bitmaps=runCatching {
        val data=readMissionAssets(mission){context.assets.open(it)}
        data.filterKeys{it.endsWith(".ogg")}.forEach { (name,bytes) ->
            require(bytes.size>=4 && bytes.copyOfRange(0,4).contentEquals("OggS".toByteArray()))
            File(cache,name).writeBytes(bytes)
        }
        data.filterKeys{it.endsWith(".webp")}.mapValues{(_,bytes)->
            requireNotNull(BitmapFactory.decodeByteArray(bytes,0,bytes.size)).asImageBitmap()
        }
    }.getOrNull().orEmpty()
    fun bitmap(mission:PartsMission)=bitmaps[mission.art]
    fun reaction(kind:GameReaction):ImageBitmap?=bitmaps[when(kind){
        GameReaction.ERROR->"reaction_error.webp"
        GameReaction.STREAK->"reaction_streak.webp"
        GameReaction.COMPLETE->"reaction_finish.webp"
    }]
    private val ctx=context
    fun play(name:String) {
        release()
        player=runCatching{MediaPlayer.create(ctx,Uri.fromFile(File(cache,name)))}.getOrNull()
        runCatching{player?.start()}
    }
    fun release(){runCatching{player?.release()};player=null}
}

@Composable
internal fun PartsLesson(mission:PartsMission,store:GameProgressStore,onHome:()->Unit,onMissions:()->Unit,onNext:()->Unit,fresh:Boolean=false,onFreshStarted:()->Unit={}) {
    val context=LocalContext.current
    var reload by remember { mutableIntStateOf(0) }
    val assets=remember(mission,reload){PartAssets(context.applicationContext,mission)}
    val activity=context as? ComponentActivity
    DisposableEffect(assets,activity) {
        val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_PAUSE||event==Lifecycle.Event.ON_STOP)assets.release()}
        activity?.lifecycle?.addObserver(observer)
        onDispose { activity?.lifecycle?.removeObserver(observer);assets.release() }
    }
    val initial=remember(mission,reload,assets) {
        if(assets.bitmap(mission)==null)null else runCatching{if(fresh)store.newAttempt(mission) else store.resumeAttempt(mission)}.getOrNull()
    }
    LaunchedEffect(initial){if(initial!=null&&fresh)onFreshStarted()}
    if(initial==null) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().background(PartsNight).padding(10.dp),
            verticalArrangement=Arrangement.spacedBy(12.dp)) {
            MissionNavigation(onHome,onMissions)
            Text(stringResource(mission.titleRes),color=PartsGold,fontSize=20.sp,fontWeight=FontWeight.Bold)
            Text(stringResource(if(assets.bitmap(mission)==null)R.string.parts_asset_error else R.string.save_error))
            Button(onClick={reload++},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text(stringResource(R.string.retry_loading))}
        }
    } else key(mission,reload) {
        MissionLesson(mission,store,assets,initial,onHome,onMissions,onNext,onReload={reload++})
    }
}

@Composable
private fun MissionLesson(mission:PartsMission,store:GameProgressStore,assets:PartAssets,initial:PartsState,
                          onHome:()->Unit,onMissions:()->Unit,onNext:()->Unit,onReload:()->Unit) {
    var state by remember { mutableStateOf(initial) }
    var saveFailed by remember { mutableStateOf(false) }
    LaunchedEffect(state.feedback) {
        if(state.feedback != null) {
            delay(if(state.feedback?.reaction!=null) ReactionRules.DISPLAY_MS else if(state.feedback?.correct==true) 520L else 650L)
            state=state.advance()
        }
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding().background(PartsNight).padding(8.dp),
        verticalArrangement=Arrangement.spacedBy(7.dp)) {
        MissionNavigation(onHome,onMissions)
        Text(stringResource(mission.titleRes),fontSize=18.sp,color=PartsGold,fontWeight=FontWeight.Bold)
        val fontScale=LocalDensity.current.fontScale
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
        val minBody=(500f*maxOf(1f,fontScale)).dp
        val available=maxHeight
        Column(Modifier.fillMaxWidth().then(if(available<minBody)Modifier.verticalScroll(rememberScrollState()) else Modifier)
            .height(maxOf(available,minBody)).border(3.dp,PartsPink).padding(horizontal=12.dp,vertical=10.dp),
            horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(5.dp)) {
            ProgressHeader(state.progress,mission.required)
            val bitmap=assets.bitmap(mission)
            if(saveFailed) {
                Text(stringResource(R.string.save_error),textAlign=TextAlign.Center)
                Button(onClick=onReload){Text(stringResource(R.string.retry_loading))}
            } else if(bitmap==null) {
                Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center) {
                    Text(stringResource(R.string.parts_asset_error),textAlign=TextAlign.Center)
                }
            } else if(state.feedback?.reaction != null) {
                val kind = requireNotNull(state.feedback?.reaction)
                ReactionPanel(kind, assets.reaction(kind), Modifier.weight(1f).fillMaxWidth())
            } else if(state.done) {
                Column(Modifier.weight(1f).fillMaxWidth(),
                    horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    if(state.won) {
                        ReactionPanel(GameReaction.COMPLETE,assets.reaction(GameReaction.COMPLETE),Modifier.weight(1f).fillMaxWidth())
                        Text(stringResource(R.string.progress_new_stars,state.progress.newStars),fontSize=18.sp,color=PartsGold)
                        Text(stringResource(R.string.parts_practice_note),textAlign=TextAlign.Center,fontSize=16.sp)
                    } else {
                        Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center) {
                            Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) {
                                Text(stringResource(R.string.parts_no_lives),fontSize=34.sp,fontWeight=FontWeight.ExtraBold,color=PartsGold,textAlign=TextAlign.Center)
                                Text(stringResource(R.string.progress_new_stars,0),fontSize=22.sp,color=PartsGold)
                            }
                        }
                    }
                    if(state.won && store.nextMission(mission)!=null) {
                        Button(onClick=onNext,modifier=Modifier.fillMaxWidth().heightIn(min=54.dp).testTag("next_mission")) {
                            Text(stringResource(R.string.next_mission),fontSize=22.sp)
                        }
                    }
                    Button(onClick={assets.release();runCatching{store.newAttempt(mission)}.onSuccess{state=it}.onFailure{saveFailed=true}},modifier=Modifier.fillMaxWidth().heightIn(min=54.dp)) {Text(stringResource(if(state.won) R.string.parts_practice else R.string.parts_restart),fontSize=22.sp)}
                    OutlinedButton(onClick=onMissions,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("terminal_missions")){Text(stringResource(R.string.missions),fontSize=20.sp)}
                }
            } else {
                val word=state.current
                Text(word?.word.orEmpty(),modifier=Modifier.testTag("parts_word"),color=PartsGold,fontSize=34.sp,fontWeight=FontWeight.ExtraBold,textAlign=TextAlign.Center)
                Button(onClick={word?.let{assets.play(it.audio)}},enabled=state.feedback==null,
                    modifier=Modifier.heightIn(min=49.dp).border(2.dp,Color.White,RoundedCornerShape(18.dp)),
                    shape=RoundedCornerShape(18.dp),colors=ButtonDefaults.buttonColors(containerColor=PartsMint,contentColor=PartsNight)){
                    Text(stringResource(R.string.parts_listen),fontSize=22.sp,fontWeight=FontWeight.Bold)
                }
                val feedback=state.feedback
                Text(when(feedback?.correct){true->stringResource(R.string.bravo);false->stringResource(R.string.ups);null->stringResource(R.string.parts_instruction)},
                    color=if(feedback?.correct==true)PartsGold else Color.White,fontSize=15.sp,
                    fontWeight=FontWeight.Medium,textAlign=TextAlign.Center)
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center) {
                    val ratio=mission.aspectRatio
                    val width=minOf(maxWidth,maxHeight*ratio)
                    Box(Modifier.width(width).aspectRatio(ratio).clip(RoundedCornerShape(18.dp))
                        .then(if(mission.art!="boat.webp") Modifier.background(VelaPalette.Purple).border(2.dp,VelaPalette.Muted,RoundedCornerShape(18.dp)) else Modifier)
                        .testTag("parts_field").pointerInput(state.index,state.lives,state.feedback){
                            detectTapGestures{ p ->
                                val x=p.x/size.width; val y=p.y/size.height
                                val next=state.answer(mission.hit(x,y),x,y)
                                if(next!=state) {
                                    if(store.saveAccepted(state,next,mission)) {
                                        state=next
                                        assets.play(when { next.feedback?.reaction==GameReaction.COMPLETE -> "finish.ogg"; next.feedback?.correct==true -> "correct.ogg"; else -> "ups.ogg" })
                                    } else {assets.release();saveFailed=true}
                                }
                            }
                        }) {
                        Image(bitmap,stringResource(mission.diagramRes),Modifier.fillMaxSize(),contentScale=ContentScale.Fit)
                        if(feedback!=null) Canvas(Modifier.fillMaxSize()) {
                            val center=Offset(feedback.x*size.width,feedback.y*size.height)
                            val color=if(feedback.correct)PartsGold else PartsPink
                            drawCircle(color.copy(alpha=.28f),radius=22.dp.toPx(),center=center)
                            drawCircle(color,radius=22.dp.toPx(),center=center,style=Stroke(3.dp.toPx()))
                        }
                    }
                }
            }
        }
    }
}
}
