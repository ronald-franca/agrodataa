package com.agrodata.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.agrodata.app.ui.AgroTema
import com.agrodata.app.ui.TelaColetar
import com.agrodata.app.ui.TelaCruzamentos
import com.agrodata.app.ui.TelaExportar
import com.agrodata.app.ui.TelaLista
import com.agrodata.app.ui.TelaMontar
import com.agrodata.app.ui.VerdeCampo
import com.agrodata.app.ui.VerdeNoite

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT))
        setContent { AgroTema { AgroApp(vm) } }
    }

    override fun onStop() {
        vm.salvarAgora() // garante que nada se perde ao sair do app
        super.onStop()
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AgroApp(vm: AppViewModel) {
    val e = vm.cur
    val aba = if (e == null && vm.aba != Aba.CRUZAMENTOS) Aba.LISTA else vm.aba
    BackHandler(enabled = aba != Aba.LISTA) { vm.aba = Aba.LISTA }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("AgroData", fontWeight = FontWeight.Bold)
                        val sub = if (aba == Aba.CRUZAMENTOS) vm.prog?.nome else if (aba != Aba.LISTA) e?.nome else null
                        if (sub != null) {
                            Text(sub, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = if (isSystemInDarkTheme()) VerdeNoite else VerdeCampo,
                    titleContentColor = Color.White,
                ),
            )
        },
        bottomBar = {
            NavigationBar {
                Aba.entries.forEach { a ->
                    NavigationBarItem(
                        selected = aba == a,
                        onClick = { vm.aba = a },
                        enabled = a == Aba.LISTA || a == Aba.CRUZAMENTOS || e != null,
                        icon = { Icon(icone(a), contentDescription = null) },
                        label = { Text(a.rotulo, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad).consumeWindowInsets(pad).imePadding().fillMaxSize()) {
            if (aba == Aba.CRUZAMENTOS) {
                TelaCruzamentos(vm)
            } else if (e == null || aba == Aba.LISTA) {
                TelaLista(vm)
            } else when (aba) {
                Aba.MONTAR -> TelaMontar(vm, e)
                Aba.COLETAR -> TelaColetar(vm, e)
                else -> TelaExportar(vm, e)
            }
        }
    }
}

private fun icone(a: Aba): ImageVector = when (a) {
    Aba.LISTA -> Icons.Filled.Home
    Aba.MONTAR -> Icons.Filled.Build
    Aba.COLETAR -> Icons.Filled.Edit
    Aba.EXPORTAR -> Icons.Filled.Share
    Aba.CRUZAMENTOS -> Icons.Filled.Favorite
}
