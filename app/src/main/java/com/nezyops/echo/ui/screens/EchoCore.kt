package com.nezyops.echo.ui.screens
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.nezyops.echo.ui.EchoColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
enum class CoreState{Idle,Listening,Thinking,Speaking}
@Composable fun EchoCore(state:CoreState,reduced:Boolean,modifier:Modifier=Modifier){
 val t=rememberInfiniteTransition(label="echo")
 val phase by t.animateFloat(0f,(2*PI).toFloat(),infiniteRepeatable(tween(if(reduced)2600 else if(state==CoreState.Thinking)900 else 1600,easing=FastOutSlowInEasing),RepeatMode.Reverse),label="phase")
 val pulse by t.animateFloat(0f,1f,infiniteRepeatable(tween(if(reduced)2200 else 1100),RepeatMode.Reverse),label="pulse")
 Canvas(modifier.size(148.dp)){
  val c=Offset(size.width/2,size.height/2);val base=size.minDimension/2f;val amp=if(state==CoreState.Listening)1.6f else if(state==CoreState.Thinking)1.25f else 1f
  drawCircle(color=EchoColors.Cyan.copy(alpha=0.14f),radius=base*0.92f)
  drawCircle(color=EchoColors.Cyan.copy(alpha=0.22f),radius=base*(0.72f+0.08f*pulse*amp),style=Stroke(2.2f))
  drawCircle(color=EchoColors.Cyan,radius=base*(0.42f+0.06f*pulse*amp))
  for(i in 0 until 6){val a=phase+i*(PI/3f);val r=base*0.82f;drawCircle(color=EchoColors.IceDim.copy(alpha=0.85f),radius=5.5f,center=Offset(c.x+(r*cos(a)).toFloat(),c.y+(r*sin(a)).toFloat()))}
 }
}
