package com.velaelina.cards

import android.os.Bundle
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import java.util.zip.ZipInputStream
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Night = VelaPalette.Night
private val Purple = VelaPalette.Purple
private val Lilac = VelaPalette.Lilac
private val Gold = VelaPalette.Gold
private val Pink = VelaPalette.Pink
private val Mint = VelaPalette.Mint

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Mint, onPrimary = Night, secondary = Mint, background = Night, surface = Purple, onSurface = Color.White), typography = VelaTypography) {
                Surface(Modifier.fillMaxSize(), color = Night) {
                    GameScreen()
                }
            }
        }
    }
}
// Local owner-provided art pack. No download or network permission.
private fun readArt(context:Context):Map<String,ByteArray> = runCatching {
    val result=mutableMapOf<String,ByteArray>()
    ZipInputStream(context.assets.open("vela_regata_assets.zip")).use{zip->
        while(true){
            val entry=zip.nextEntry?:break
            if(entry.name == "regata.webp") {
                val bytes=zip.readBytes(); require(bytes.size<=1_000_000); result[entry.name]=bytes
            }; zip.closeEntry()
        }
    }; result.toMap()
}.getOrDefault(emptyMap())

@Composable
private fun Artwork(bytes:ByteArray?,description:String,ratio:Float) {
    val bitmap=remember(bytes){bytes?.let{BitmapFactory.decodeByteArray(it,0,it.size)?.asImageBitmap()}}
    if(bitmap!=null) Image(bitmap,description,modifier=Modifier.fillMaxWidth().aspectRatio(ratio).clip(RoundedCornerShape(18.dp)),contentScale=ContentScale.Fit)
}

@Composable
internal fun GameScreen(regataContent: (@Composable (() -> Unit) -> Unit)? = null) {
    val original = LocalContext.current
    val configuration = LocalConfiguration.current
    var language by remember { mutableStateOf(AppLanguage.restore(original)) }
    val localized = remember(original, language, configuration) { language.localizedContext(original) }
    key(language) {
        CompositionLocalProvider(LocalContext provides localized, LocalConfiguration provides localized.resources.configuration) {
            GameScreenContent(original, language, { requested ->
                if (AppLanguage.select(original, requested)) language = requested
            }, regataContent)
        }
    }
}

@Composable
private fun GameScreenContent(original: Context, language: AppLanguage, onLanguage: (AppLanguage) -> Unit,
    regataContent: (@Composable (() -> Unit) -> Unit)? = null) {
    val context=LocalContext.current
    var routeName by rememberSaveable { mutableStateOf(AppRoute.HOME.name) }
    var selectedMissionId by rememberSaveable { mutableStateOf<String?>(null) }
    var restartMissionId by rememberSaveable { mutableStateOf<String?>(null) }
    val screen=AppRoute.restore(routeName)
    val trainingStore=remember(language) { GameProgressStore(original.applicationContext, language) }
    fun go(route:AppRoute) { routeName=route.name }
    fun home(){selectedMissionId=null;restartMissionId=null;go(AppRoute.HOME)}
    fun catalogue(){selectedMissionId=null;restartMissionId=null;go(AppRoute.CATALOGUE)}
    fun openMission(mission:TrainingMission<*>,fresh:Boolean=false) {
        if(trainingStore.select(mission)){selectedMissionId=mission.storageKey;restartMissionId=if(fresh)mission.storageKey else null;go(AppRoute.MISSION)}
    }
    val art=remember{readArt(context)}
    val audio=remember{AudioController(context)}
    var showAudioSettings by rememberSaveable{mutableStateOf(false)}
    var audioSettings by remember{mutableStateOf(audio.settings)}
    val activity=original as? ComponentActivity
    DisposableEffect(audio,activity){
        val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_PAUSE||event==Lifecycle.Event.ON_STOP)audio.stop()}
        activity?.lifecycle?.addObserver(observer)
        onDispose{activity?.lifecycle?.removeObserver(observer);audio.stop()}
    }
    LaunchedEffect(screen,selectedMissionId){audio.stop()}
    if(showAudioSettings) SoundSettingsDialog(audioSettings,
        onChange={audioSettings=it;audio.setSettings(it)},onClose={showAudioSettings=false})
    val scroll=rememberScrollState()
    LaunchedEffect(screen){scroll.scrollTo(0)}
    val regataReady = regataContent != null && MissionRegistry.graph.regataQualified(trainingStore.earnedTaskIds())
    BackHandler(enabled=screen!=AppRoute.HOME){
        if(screen.back()==AppRoute.CATALOGUE)catalogue()
        else home()
    }
    // A future, separately integrated module is invoked only after qualification.
    // Saved routes from the deleted prototype fall back to HOME.
    if(screen==AppRoute.REGATA) {
        if(regataReady && regataContent != null) regataContent(::home)
        else LaunchedEffect(screen){home()}
        return
    }
    if(screen==AppRoute.CATALOGUE) {
        MissionCatalogue(trainingStore,onHome=::home,onSelect={openMission(it)},onRestart={openMission(it,true)})
        return
    }
    if(screen==AppRoute.MISSION) {
        val mission=MissionRegistry.find(selectedMissionId)
        if(mission==null||!trainingStore.isUnlocked(mission)) {
            LaunchedEffect(selectedMissionId){catalogue()}
            return
        }
        // Keep old activeMission compatibility for installed preferences; explicit route wins.
        LaunchedEffect(mission){trainingStore.select(mission)}
        key(mission) {
            val next: () -> Unit = { trainingStore.nextMission(mission)?.let { openMission(it) } }
            val fresh = restartMissionId == mission.storageKey
            val clearRestart: () -> Unit = { restartMissionId = null }
            when (mission) {
                is PartsMission -> PartsLesson(mission, trainingStore, audio, ::home, ::catalogue, next, fresh, clearRestart)
                M03Mission -> CoursesLesson(trainingStore, audio, ::home, ::catalogue, next, fresh, clearRestart)
                M04Mission -> M04Lesson(trainingStore,audio,::home,::catalogue,next,fresh,clearRestart)
                M05Mission -> M05Lesson(trainingStore,audio,::home,::catalogue,next,fresh,clearRestart)
                is M06Mission -> M06Lesson(mission,trainingStore,audio,::home,::catalogue,next,fresh,clearRestart)
                is M07Mission -> M07Lesson(mission,trainingStore,audio,::home,::catalogue,next,fresh,clearRestart)
            }
        }
        return
    }
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal=14.dp,vertical=8.dp)
        .verticalScroll(scroll),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        VelaFitText(stringResource(R.string.title),fontSize=30.sp,fontWeight=FontWeight.ExtraBold,color=Gold,modifier=Modifier.fillMaxWidth().testTag("home_title"),textAlign=TextAlign.Center)
        Box(Modifier.fillMaxWidth().testTag("home_art")) {
            Artwork(art["regata.webp"],stringResource(R.string.regata_art),800f/516f)
        }
        HomeLanguageGrid(original, language, onLanguage)
        Button(onClick=::catalogue,modifier=Modifier.fillMaxWidth(.86f).align(Alignment.CenterHorizontally).heightIn(min=68.dp).testTag("home_play"),shape=RoundedCornerShape(22.dp),colors=ButtonDefaults.buttonColors(containerColor=Mint,contentColor=Night)){VelaFitText(stringResource(R.string.home_play),fontSize=30.sp,fontWeight=FontWeight.ExtraBold)}
        Button(onClick={if(regataReady)go(AppRoute.REGATA)},enabled=regataReady,modifier=Modifier.fillMaxWidth(.86f).align(Alignment.CenterHorizontally).heightIn(min=56.dp).testTag("home_regata")){VelaFitText(stringResource(if(regataReady) R.string.regata else R.string.regata_locked),fontSize=20.sp,fontWeight=FontWeight.Bold)}
        val score = runCatching { trainingStore.totalScore() }.getOrNull()
        VelaFitText(
            if (score == null) stringResource(R.string.save_error) else stringResource(R.string.progress_permanent_stars, score),
            color = Gold, fontSize = 18.sp, fontWeight = FontWeight.Bold,
            plannedLines = if (score == null) stringResource(R.string.layout_save_error) else null,
        )
        OutlinedButton(onClick={showAudioSettings=true},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).testTag("audio_settings")){VelaFitText(stringResource(R.string.audio_settings),fontSize=18.sp)}
    }
}
