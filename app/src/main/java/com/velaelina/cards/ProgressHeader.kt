package com.velaelina.cards

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
private fun ProgressSymbols(count:Int, maximum:Int, isHeart:Boolean, rowDensity:Int) {
    val label = stringResource(if(isHeart) R.string.progress_lives else R.string.progress_tasks, count, maximum)
    Canvas(Modifier.fillMaxWidth().testTag(if(isHeart)"progress_hearts" else "progress_stars").height(29.dp).clip(RoundedCornerShape(20.dp))
        .background(VelaPalette.Purple).semantics { contentDescription = label }) {
        // Both rows share radius and outer visual span, not just Canvas width.
        // Horizontal extrema of the existing symmetric paths: the heart cubic
        // reaches 1.0116518*r (t=0.9340575); the star reaches sin(72°)*r.
        val r = minOf(size.width / rowDensity * .36f, size.height*.40f)
        val halfWidth = r * if (isHeart) 1.0116518f else .95105654f
        val edgeInset = maxOf(1f, r*.06f)
        val firstCenter = halfWidth + edgeInset
        val step = if(maximum>1) (size.width-2*firstCenter)/(maximum-1) else 0f
        for(i in 0 until maximum) {
            val x = if(maximum==1) size.width*.5f else firstCenter+step*i; val y = size.height*.5f
            val color = if(i<count) { if(isHeart) VelaPalette.Pink else VelaPalette.Gold } else VelaPalette.Muted
            val path = Path()
            if(isHeart) {
                path.moveTo(x,y+r*.98f)
                path.cubicTo(x-r*.28f,y+r*.48f,x-r*1.12f,y+r*.04f,x-r,y-r*.38f)
                path.cubicTo(x-r*.92f,y-r*1.02f,x-r*.20f,y-r*1.05f,x,y-r*.48f)
                path.cubicTo(x+r*.20f,y-r*1.05f,x+r*.92f,y-r*1.02f,x+r,y-r*.38f)
                path.cubicTo(x+r*1.12f,y+r*.04f,x+r*.28f,y+r*.48f,x,y+r*.98f)
            } else {
                for(j in 0..9) {
                    val a = -PI/2 + j*PI/5
                    val radius = if(j%2==0)r else r*.46f
                    val px=x+radius*cos(a).toFloat();val py=y+radius*sin(a).toFloat()
                    if(j==0)path.moveTo(px,py) else path.lineTo(px,py)
                }
            }
            path.close();drawPath(path,color)
        }
    }
}



@Composable
internal fun ProgressHeader(progress: GameProgress, total: Int, mission: TrainingMission<*>? = null) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(3.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        val rowDensity = maxOf(total,7)
        ProgressSymbols(progress.lives,GameRules.INITIAL_HEARTS,true,rowDensity)
        // These slots show the actual lesson catalogue, not a global star cap.
        if (total in 2..10) {
            ProgressSymbols(progress.stars,total,false,rowDensity)
        }
        if(mission==null) {
            // Standalone pixel fixtures have no mission identity.
            VelaFitText(stringResource(R.string.progress_attempt_stars,progress.stars,total),color=VelaPalette.Gold,fontSize=15.sp)
        } else {
            val index=MissionRegistry.missions.indexOfFirst { it.storageKey==mission.storageKey }
            require(index>=0)
            val number=(index+1).toString().padStart(2,'0')
            VelaFitText("$number · ${stringResource(mission.titleRes)}",
                modifier=Modifier.testTag("mission_header_title"),color=VelaPalette.Gold,fontSize=15.sp,
                plannedLines=plannedMissionTitle(mission.titleRes)?.let { "$number · $it" })
        }
    }
}
