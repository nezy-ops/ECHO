package com.nezyops.echo.ui.screens
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.nezyops.echo.ui.EchoColors
@Composable fun HomeScreen(reduced:Boolean,onOpenSettings:()->Unit,onOpenExplore:()->Unit,onOpenTasks:()->Unit,onOpenMemory:()->Unit){
 var coreState by remember{mutableStateOf(CoreState.Idle)}
 var text by remember{mutableStateOf("")}
 var voiceMode by remember{mutableStateOf(false)}
 var note by remember{mutableStateOf<String?>(null)}
 val stateLabel=when(coreState){CoreState.Idle->"Idle";CoreState.Listening->"Listening";CoreState.Thinking->"Thinking";CoreState.Speaking->"Speaking"}
 Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=16.dp,vertical=12.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
  Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween,modifier=Modifier.fillMaxWidth()){
   Column{Text("ECHO",style=MaterialTheme.typography.headlineSmall,color=MaterialTheme.colorScheme.onBackground);Text("Personal AI assistant - Stage 1",style=MaterialTheme.typography.labelMedium,color=EchoColors.Muted)}
   Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp),modifier=Modifier.clip(CircleShape).background(androidx.compose.ui.graphics.Color(0xFF1E2A36)).border(1.dp,EchoColors.Border,CircleShape).padding(horizontal=10.dp,vertical=6.dp)){Box(Modifier.size(8.dp).clip(CircleShape).background(EchoColors.Cyan));Text(stateLabel,style=MaterialTheme.typography.labelMedium)}
    IconButton(onClick=onOpenSettings){Icon(Icons.Filled.Settings,"Settings",tint=MaterialTheme.colorScheme.onBackground)}
   }
  }
  Card(colors=CardDefaults.cardColors(containerColor=EchoColors.Glass),shape=RoundedCornerShape(22.dp),modifier=Modifier.border(1.dp,EchoColors.Border,RoundedCornerShape(22.dp))){Column(Modifier.fillMaxWidth().padding(16.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)){
   EchoCore(state=coreState,reduced=reduced)
   Text("Good evening, Nezy. I am ECHO - ready when you are.",style=MaterialTheme.typography.titleMedium)
   Text("Stage 1 shows the real shell - Voice, AI and automation arrive in later stages.",style=MaterialTheme.typography.bodyMedium,color=EchoColors.Muted)
   Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){CoreState.entries.forEach{s->FilterChip(selected=coreState==s,onClick={coreState=s},label={Text(s.name)})}}
  }}
  OutlinedTextField(value=text,onValueChange={text=it},placeholder={Text("Ask ECHO... (Stage 2 connects AI)")},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(18.dp),keyboardOptions=KeyboardOptions(imeAction=ImeAction.Send),keyboardActions=KeyboardActions(onSend={note="AI arrives in Stage 2 - this Stage 1 build is UI only.";text=""}),trailingIcon={IconButton(onClick={if(text.isNotBlank()){note="AI arrives in Stage 2 - this Stage 1 build is UI only.";text=""}}){Icon(Icons.Filled.Send,"Send")}})
  Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){Button(onClick={note="Voice arrives in Stage 3. Microphone requires permission + the Voice engine (not in Stage 1)."},modifier=Modifier.weight(1f)){Icon(Icons.Filled.Mic,"Mic");Spacer(Modifier.size(8.dp));Text("Voice (Stage 3)")};Row(verticalAlignment=Alignment.CenterVertically){Text("Voice mode");Spacer(Modifier.size(8.dp));Switch(checked=voiceMode,onCheckedChange={if(it)note="Voice mode arrives in Stage 3." else voiceMode=false})}}
  Text("Quick actions",style=MaterialTheme.typography.titleMedium)
  val actions=listOf("Research" to onOpenExplore,"Manage tasks" to onOpenTasks,"Open apps" to onOpenExplore,"Create reminder" to onOpenTasks,"Analyze image" to onOpenExplore)
  actions.chunked(2).forEach{row->Row(horizontalArrangement=Arrangement.spacedBy(10.dp),modifier=Modifier.fillMaxWidth()){row.forEach{(label,action)->Card(onClick=action,colors=CardDefaults.cardColors(containerColor=EchoColors.Glass),shape=RoundedCornerShape(18.dp),modifier=Modifier.weight(1f).border(1.dp,EchoColors.Border,RoundedCornerShape(18.dp))){Box(Modifier.fillMaxWidth().padding(14.dp)){Text(label,style=MaterialTheme.typography.bodyMedium)}}};if(row.size==1)Spacer(Modifier.weight(1f))}}
  if(note!=null)Text(note!!,color=EchoColors.IceDim,modifier=Modifier.fillMaxWidth().padding(8.dp))
 }
}
