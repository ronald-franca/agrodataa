package com.agrodata.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.agrodata.app.AppViewModel
import com.agrodata.app.Experimento
import com.agrodata.app.aviso
import com.agrodata.app.colunas
import com.agrodata.app.compartilhar
import com.agrodata.app.escreverUri
import com.agrodata.app.gerarCsv
import com.agrodata.app.gerarScriptR
import com.agrodata.app.progresso
import com.agrodata.app.slug
import kotlin.math.roundToInt

@Composable
fun TelaExportar(vm: AppViewModel, e: Experimento) {
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    val sep = vm.sep
    val base = slug(e.nome)
    val arqCsv = "$base.csv"
    val arqR = "$base.R"
    val csv = remember(e, sep) { gerarCsv(e, sep) }
    val script = remember(e, sep) { gerarScriptR(e, sep, arqCsv) }
    val total = e.plots.size * e.vars.size
    val faltam = total - (progresso(e) * total).roundToInt()

    val salvarCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) aviso(ctx, if (escreverUri(ctx, uri, csv)) "CSV salvo." else "Não foi possível salvar.")
    }
    val salvarR = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) aviso(ctx, if (escreverUri(ctx, uri, script)) "Script salvo." else "Não foi possível salvar.")
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Secao(null, "Exportar para o R") {
            if (e.plots.isEmpty()) Aviso("Gere o croqui antes de exportar.")
            else if (faltam > 0) Aviso("$faltam valores ainda vazios — sairão como NA.")

            Text("Formato do CSV", style = MaterialTheme.typography.labelLarge)
            Selecionavel(sep == ",", "Vírgula, ponto decimal", "read.csv() — padrão do R") { vm.sep = "," }
            Selecionavel(sep == ";", "Ponto e vírgula, vírgula decimal", "read.csv2() — Excel em português") { vm.sep = ";" }

            Button(
                onClick = { compartilhar(ctx, listOf(arqCsv to csv, arqR to script), "Enviar dados") },
                enabled = e.plots.isNotEmpty(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Filled.Share, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Enviar CSV + script (WhatsApp, e-mail, Drive…)")
            }
            Row {
                OutlinedButton(onClick = { salvarCsv.launch(arqCsv) }, enabled = e.plots.isNotEmpty(), modifier = Modifier.weight(1f)) {
                    Text("Salvar CSV")
                }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { salvarR.launch(arqR) }, enabled = e.plots.isNotEmpty(), modifier = Modifier.weight(1f)) {
                    Text("Salvar script R")
                }
            }
            Dica("Uma linha por parcela: parcela, ${colunas(e).bloco}, fatores, variáveis (nome_unidade) e obs. Vazios viram NA.")
            Previa(csv)
            TextButton(onClick = { clip.setText(AnnotatedString(csv)); aviso(ctx, "CSV copiado.") }) { Text("Copiar CSV") }
        }

        Secao(null, "Script R pronto") {
            Dica("Lê o CSV, transforma os fatores e roda a ANOVA de cada variável conforme o delineamento.")
            Previa(script)
            TextButton(onClick = { clip.setText(AnnotatedString(script)); aviso(ctx, "Script copiado.") }) { Text("Copiar script") }
        }
    }
}

@Composable
private fun Previa(texto: String) {
    val linhas = texto.lines()
    val mostra = linhas.take(40).joinToString("\n") + (if (linhas.size > 40) "\n…" else "")
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
        Text(
            mostra,
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            softWrap = false,
            modifier = Modifier.horizontalScroll(rememberScrollState()).padding(10.dp),
        )
    }
}
