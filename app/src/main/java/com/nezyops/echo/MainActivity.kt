package com.nezyops.echo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.nezyops.echo.core.AppSettings
import com.nezyops.echo.ui.EchoTheme
import com.nezyops.echo.ui.screens.EchoShell
class MainActivity: ComponentActivity(){
 override fun onCreate(s:Bundle?){super.onCreate(s);enableEdgeToEdge();setContent{EchoTheme{Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background){var reduced by remember{mutableStateOf(AppSettings.loadReducedAnimation(this@MainActivity))};EchoShell(reduced=reduced,onToggleReduced={reduced=!reduced;AppSettings.saveReducedAnimation(this@MainActivity,reduced)})}}}}
}
