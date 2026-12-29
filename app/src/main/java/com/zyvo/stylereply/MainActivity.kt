package com.zyvo.stylereply

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zyvo.stylereply.data.MainViewModel
import com.zyvo.stylereply.ui.GenerateScreen
import com.zyvo.stylereply.ui.ImportScreen
import com.zyvo.stylereply.ui.colorsFor
import com.zyvo.stylereply.ui.LocalDesign
import com.zyvo.stylereply.ui.SettingsDialog
import com.zyvo.stylereply.ui.StyleReplyTheme
import com.zyvo.stylereply.ui.StyleScreen

private enum class Tab(val label: String, val icon: ImageVector) {
    IMPORT("Импорт", Icons.Rounded.UploadFile),
    GENERATE("Генерация", Icons.Rounded.AutoAwesome),
    STYLE("Стиль", Icons.Rounded.Person)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val vm: MainViewModel = viewModel(
                factory = ViewModelProvider.AndroidViewModelFactory.getInstance(application)
            )
            val settings by vm.settings.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            LaunchedEffect(settings.design, systemDark) {
                val c = colorsFor(settings.design, systemDark)
                window.statusBarColor = (c.bg.value.toInt())
                window.navigationBarColor = (c.card.value.toInt())
                androidx.core.view.WindowInsetsControllerCompat(window, window.decorView)
                    .isAppearanceLightStatusBars = !c.dark
                androidx.core.view.WindowInsetsControllerCompat(window, window.decorView)
                    .isAppearanceLightNavigationBars = !c.dark
            }
            StyleReplyTheme(settings.design) {
                AppRoot(vm)
            }
        }
    }
}

@Composable
private fun AppRoot(vm: MainViewModel) {
    val c = LocalDesign.current
    var tab by remember { mutableStateOf(Tab.GENERATE) }
    var showSettings by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val msg by vm.message.collectAsStateWithLifecycle()
    val err by vm.error.collectAsStateWithLifecycle()

    LaunchedEffect(msg) {
        if (msg != null) { snackbar.showSnackbar(msg!!); vm.consumeMessage() }
    }
    LaunchedEffect(err) {
        if (err != null) { snackbar.showSnackbar(err!!); vm.consumeError() }
    }

    Scaffold(
        containerColor = c.bg,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .background(c.card),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Tab.entries.forEach { t ->
                    val active = tab == t
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clickable { tab = t },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(t.icon, contentDescription = t.label,
                            tint = if (active) c.accent else c.text2,
                            modifier = Modifier.size(22.dp))
                        Text(t.label, color = if (active) c.accent else c.text2,
                            fontSize = 10.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(top = 2.dp))
                    }
                }
            }
        }
    ) { pad ->
        Column(modifier = Modifier.fillMaxSize().padding(pad)) {
            when (tab) {
                Tab.IMPORT -> ImportScreen(vm)
                Tab.GENERATE -> GenerateScreen(vm, onOpenSettings = { showSettings = true })
                Tab.STYLE -> StyleScreen(vm, onOpenSettings = { showSettings = true })
            }
        }
    }

    if (showSettings) SettingsDialog(vm, onDismiss = { showSettings = false })
}
