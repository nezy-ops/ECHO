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
@Composable fun SettingsScreen(reduced:Boolean,onToggleReduced:()->Unit){Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){Text("Settings",style=MaterialTheme.typography.headlineSmall);ListItem(headlineContent={Text("Low-resource / reduced animation")},supportingContent={Text("Keeps ECHO smooth on the Redmi A3 (3GB RAM).")},trailingContent={Switch(checked=reduced,onCheckedChange={onToggleReduced()})});PlannedCard("AI providers","Planned - Stage 2","Model choice, provider config, fallback and usage - no keys in code.");PlannedCard("Voice + wake phrase","Planned - Stage 3","Speech, voice selection, speed and Hey Echo with honest background limits.");PlannedCard("Android control","Planned - Stage 4","App launching, intents, Shizuku/Accessibility/Notification access - each permission explained.");PlannedCard("Privacy + appearance","Stage 1 partial","Theme is dark charcoal, animation is reduced-mode aware. Export/import + data controls arrive with Memory (Stage 2).")}}
@Composable fun PlannedCard(title:String,badge:String,body:String){Card(colors=CardDefaults.cardColors(containerColor=EchoColors.Glass),shape=RoundedCornerShape(18.dp)){Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){Text(title,style=MaterialTheme.typography.titleMedium);Text(badge,color=EchoColors.Cyan,style=MaterialTheme.typography.labelMedium);Text(body)}}}
