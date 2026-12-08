package com.nezyops.echo.ui.screens
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nezyops.echo.ui.EchoColors
@Composable fun PlannedScreen(title:String,stageLabel:String,bullets:List<String>){Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){Text(title,style=MaterialTheme.typography.headlineSmall);Card(colors=CardDefaults.cardColors(containerColor=EchoColors.Glass),shape=RoundedCornerShape(20.dp),modifier=Modifier.fillMaxWidth()){Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){Text(stageLabel,style=MaterialTheme.typography.titleMedium,color=EchoColors.Cyan);bullets.forEach{Text("- $it")}}}}}
