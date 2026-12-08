package com.nezyops.echo.ui.screens
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.compose.*
sealed class Dest(val route:String,val label:String,val icon:ImageVector){data object Home:Dest("home","Home",Icons.Filled.Home);data object Explore:Dest("explore","Explore",Icons.Filled.Search);data object Tasks:Dest("tasks","Tasks",Icons.Filled.CheckCircle);data object Memory:Dest("memory","Memory",Icons.Filled.Star);data object Settings:Dest("settings","Settings",Icons.Filled.Settings)}
@Composable fun EchoShell(reduced:Boolean,onToggleReduced:()->Unit){
 val nav=rememberNavController();val tabs=listOf(Dest.Home,Dest.Explore,Dest.Tasks,Dest.Memory,Dest.Settings)
 Scaffold(bottomBar={NavigationBar{val backStack by nav.currentBackStackEntryAsState();val cur=backStack?.destination;tabs.forEach{t->NavigationBarItem(selected=cur?.route==t.route,onClick={nav.navigate(t.route){popUpTo(Dest.Home.route){saveState=true};launchSingleTop=true;restoreState=true}},icon={Icon(t.icon,t.label)},label={Text(t.label)})}}}){inner->NavHost(nav,startDestination=Dest.Home.route,modifier=Modifier.padding(inner)){
  composable(Dest.Home.route){HomeScreen(reduced=reduced,onOpenSettings={nav.navigate(Dest.Settings.route)},onOpenExplore={nav.navigate(Dest.Explore.route)},onOpenTasks={nav.navigate(Dest.Tasks.route)},onOpenMemory={nav.navigate(Dest.Memory.route)})}
  composable(Dest.Explore.route){PlannedScreen("Explore - Research","Planned - Stage 2 & 6",listOf("Internet search with sources (Stage 2)","Research history + saved sources","Summaries and monitors"))}
  composable(Dest.Tasks.route){PlannedScreen("Tasks","Planned - Stage 5",listOf("Active / completed / scheduled tasks","Planning + execution engine","Approvals before sensitive actions"))}
  composable(Dest.Memory.route){PlannedScreen("Memory","Planned - Stage 2",listOf("Save / retrieve / edit / delete memories","Import / export + clear history","Never stores passwords or tokens"))}
  composable(Dest.Settings.route){SettingsScreen(reduced=reduced,onToggleReduced=onToggleReduced)}
 }}
}
