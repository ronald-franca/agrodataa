package com.agrodata.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.agrodata.app.AppViewModel
import com.agrodata.app.DESC_DEL
import com.agrodata.app.Experimento
import com.agrodata.app.aviso
import com.agrodata.app.compartilhar
import com.agrodata.app.escreverUri
import com.agrodata.app.lerUri
import com.agrodata.app.progresso
import com.agrodata.app.unidadeRep
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun TelaLista(vm: AppViewModel) {
    val ctx = LocalContext.current
    var apagar by remember { mutableStateOf<Experimento?>(null) }
    var confirmarRestaurar by remember { mutableStateOf(false) }

    val ativarNuvem = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            vm.ativarNuvem(uri)
            aviso(ctx, "Backup automático ativado.")
        }
    }

    val salvarBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) aviso(ctx, if (escreverUri(ctx, uri, vm.backupJson())) "Backup salvo." else "Não foi possível salvar.")
    }
    val importarBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val n = vm.importar(lerUri(ctx, uri).orEmpty())
            aviso(ctx, if (n >= 0) "$n experimento(s) importado(s)." else "Esse arquivo não é um backup do AgroData.")
        }
    }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Seus experimentos",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                Button(onClick = { vm.novo() }) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Novo")
                }
            }
        }
        items(vm.exps, key = { it.id }) { e -> CartaoExperimento(vm, e) { apagar = e } }
        item {
            Secao(null, "Backup automático na nuvem") {
                val cs = MaterialTheme.colorScheme
                if (vm.nuvemUri == null) {
                    Dica("Escolha uma pasta no Google Drive ou no OneDrive. Depois disso, o AgroData atualiza o backup sozinho sempre que você mexer nos dados.")
                    Dica("Na tela que abrir, toque no menu ☰ e escolha Drive ou OneDrive (o app deles precisa estar instalado e com sua conta).")
                    Button(onClick = { ativarNuvem.launch("agrodata-backup.json") }, modifier = Modifier.fillMaxWidth()) {
                        Text("Ativar backup automático")
                    }
                } else {
                    val quando = if (vm.nuvemUltimo > 0L) {
                        SimpleDateFormat("dd/MM 'às' HH:mm", Locale.getDefault()).format(Date(vm.nuvemUltimo))
                    } else "ainda não feito"
                    Text(
                        if (vm.nuvemErro) "⚠ O último envio falhou (sem internet?). O app tenta de novo na próxima alteração."
                        else "✓ Ativo · último backup: $quando",
                        color = if (vm.nuvemErro) cs.error else cs.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row {
                        OutlinedButton(onClick = { vm.backupNuvemAgora(); aviso(ctx, "Enviando backup…") }, modifier = Modifier.weight(1f)) {
                            Text("Fazer agora")
                        }
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = { confirmarRestaurar = true }, modifier = Modifier.weight(1f)) {
                            Text("Restaurar")
                        }
                    }
                    TextButton(
                        onClick = { vm.desativarNuvem() },
                        colors = ButtonDefaults.textButtonColors(contentColor = cs.error),
                    ) { Text("Desativar") }
                }
            }
        }
        item {
            Secao(null, "Backup") {
                Dica("Guarde uma cópia dos seus experimentos ou leve-os para outro celular. Também lê backups do protótipo web.")
                Row {
                    OutlinedButton(
                        onClick = { salvarBackup.launch("agrodata-backup-${LocalDate.now()}.json") },
                        modifier = Modifier.weight(1f),
                    ) { Text("Salvar") }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = { compartilhar(ctx, listOf("agrodata-backup-${LocalDate.now()}.json" to vm.backupJson()), "Enviar backup") },
                        modifier = Modifier.weight(1f),
                    ) { Text("Enviar") }
                }
                Button(onClick = { importarBackup.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Importar backup")
                }
            }
        }
    }

    if (confirmarRestaurar) {
        Confirmar(
            "Os experimentos do backup na nuvem vão substituir as versões deste celular (os que só existem aqui são mantidos). Continuar?",
            "Restaurar",
            {
                val n = vm.restaurarNuvem()
                aviso(ctx, if (n >= 0) "$n experimento(s) restaurado(s)." else "Não foi possível ler o backup na nuvem.")
            },
            { confirmarRestaurar = false },
        )
    }

    apagar?.let { e ->
        Confirmar("Excluir “${e.nome}” e todos os dados coletados?", "Excluir", { vm.excluir(e.id) }, { apagar = null })
    }
}

@Composable
private fun CartaoExperimento(vm: AppViewModel, e: Experimento, onExcluir: () -> Unit) {
    val p = progresso(e)
    Secao(null, e.nome) {
        Dica("${DESC_DEL[e.del]} · ${e.reps} ${unidadeRep(e.del)} · ${e.plots.size} parcelas · ${e.vars.size} variáveis")
        if (e.sample) Dica("Experimento de exemplo para testar")
        LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth())
        Dica("${(p * 100).roundToInt()}% coletado")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { vm.abrir(e.id) }) { Text("Abrir") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = { vm.duplicar(e.id) }) { Text("Duplicar") }
            Spacer(Modifier.weight(1f))
            TextButton(
                onClick = onExcluir,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text("Excluir") }
        }
    }
}
