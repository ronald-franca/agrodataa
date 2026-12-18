package com.agrodata.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.agrodata.app.Aba
import com.agrodata.app.AppViewModel
import com.agrodata.app.Experimento
import com.agrodata.app.dataBr
import com.agrodata.app.diasApos
import com.agrodata.app.escolherData
import com.agrodata.app.hoje
import com.agrodata.app.numeroValido
import com.agrodata.app.plantioDe
import com.agrodata.app.preenchidas
import com.agrodata.app.posicao
import com.agrodata.app.progresso
import com.agrodata.app.vazia
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TelaColetar(vm: AppViewModel, e: Experimento) {
    if (e.plots.isEmpty()) {
        Vazio("Ainda não há croqui", "Monte o experimento e gere o croqui para começar a coleta.", "Montar experimento") { vm.aba = Aba.MONTAR }
        return
    }
    if (e.plots.any { it.vazia() }) {
        Vazio("Croqui incompleto", "Ainda há parcelas sem tratamento no croqui. Preencha todas antes de coletar.", "Completar croqui") { vm.aba = Aba.MONTAR }
        return
    }
    if (e.vars.isEmpty()) {
        Vazio("Sem variáveis", "Inclua ao menos uma variável-resposta.", "Incluir variáveis") { vm.aba = Aba.MONTAR }
        return
    }

    // tela não apaga enquanto você coleta
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    val cs = MaterialTheme.colorScheme
    val n = e.plots.size
    val pi = vm.pi.coerceIn(0, n - 1)
    val p = e.plots[pi]
    val foco = LocalFocusManager.current
    val ctx = LocalContext.current
    val primeiro = remember { FocusRequester() }
    var focarAoTrocar by remember { mutableStateOf(false) }
    val rolagem = rememberScrollState()

    LaunchedEffect(pi) {
        rolagem.scrollTo(0)
        if (focarAoTrocar) {
            focarAoTrocar = false
            try { primeiro.requestFocus() } catch (_: Exception) {}
        }
    }

    fun avancar(focar: Boolean) {
        if (pi >= n - 1) {
            foco.clearFocus()
            vm.aba = Aba.EXPORTAR
        } else {
            focarAoTrocar = focar
            vm.pi = pi + 1
        }
    }

    val rotuloRep = if (e.del == "DIC") "Repetição" else "Bloco"

    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rolagem).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = cs.surface),
                border = BorderStroke(2.dp, cs.primary),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(color = cs.primary, contentColor = cs.onPrimary, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                "$rotuloRep ${p.b}",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                        val lc = posicao(e, p)
                        if (lc != null) {
                            Spacer(Modifier.width(10.dp))
                            Text("Linha ${lc.first} · Coluna ${lc.second}", fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.weight(1f))
                        Text("${pi + 1} de $n", color = cs.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        e.fatores.forEachIndexed { i, f ->
                            Column {
                                Text(f.nome, style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                                Text(p.t.getOrElse(i) { "" }, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 36.sp)
                            }
                        }
                    }
                    val valores = e.valores[p.id.toString()]
                    val temDatas = e.vars.any { it.tipo == "data" }
                    val plantio = plantioDe(e, p)
                    val replantio = e.plantioParcela.containsKey(p.id.toString())
                    if (temDatas) {
                        if (e.plantio.isBlank() && !replantio) {
                            Aviso("Defina a data do plantio na tela Montar para o app calcular os dias.")
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Plantio: ${dataBr(plantio)}" + (if (replantio) " (replantio)" else ""),
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (replantio) cs.error else cs.onSurfaceVariant,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { escolherData(ctx, plantio) { d -> vm.setPlantioParcela(p.id, d) } }) {
                                    Text(if (replantio) "Alterar" else "Replantio")
                                }
                                if (replantio) {
                                    TextButton(onClick = { vm.setPlantioParcela(p.id, null) }) { Text("Usar data geral") }
                                }
                            }
                        }
                    }
                    val numericas = e.vars.filter { it.tipo != "data" }
                    e.vars.forEach { v ->
                        val txt = valores?.get(v.id).orEmpty()
                        if (v.tipo == "data") {
                            val dias = if (txt.isBlank()) null else diasApos(plantio, txt)
                            Column {
                                Text(v.nome, style = MaterialTheme.typography.labelLarge, color = cs.onSurfaceVariant)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedButton(
                                        onClick = { escolherData(ctx, txt) { d -> vm.setValor(p.id, v.id, d) } },
                                        modifier = Modifier.weight(1f).height(52.dp),
                                    ) { Text(if (txt.isBlank()) "Escolher data" else dataBr(txt), fontSize = 17.sp, fontWeight = FontWeight.Bold) }
                                    Spacer(Modifier.width(8.dp))
                                    FilledTonalButton(onClick = { vm.setValor(p.id, v.id, hoje()) }, modifier = Modifier.height(52.dp)) { Text("Hoje") }
                                    if (txt.isNotBlank()) {
                                        TextButton(onClick = { vm.setValor(p.id, v.id, "") }) { Text("Limpar") }
                                    }
                                }
                                if (dias != null) {
                                    Text(
                                        "= $dias dias após o plantio",
                                        color = if (dias < 0) cs.error else cs.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        } else {
                            val k = numericas.indexOf(v)
                            val ultimo = k == numericas.size - 1
                            OutlinedTextField(
                                value = txt,
                                onValueChange = { nv -> vm.setValor(p.id, v.id, nv.trim()) },
                                label = { Text(v.nome + if (v.un.isNotBlank()) " (${v.un})" else "") },
                                placeholder = { Text("—") },
                                isError = txt.isNotEmpty() && !numeroValido(txt),
                                singleLine = true,
                                textStyle = LocalTextStyle.current.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Decimal,
                                    imeAction = if (ultimo) ImeAction.Done else ImeAction.Next,
                                ),
                                keyboardActions = KeyboardActions(
                                    onNext = { foco.moveFocus(FocusDirection.Down) },
                                    onDone = { avancar(true) },
                                ),
                                modifier = Modifier.fillMaxWidth().then(if (k == 0) Modifier.focusRequester(primeiro) else Modifier),
                            )
                        }
                    }
                    OutlinedTextField(
                        value = e.obs[p.id.toString()].orEmpty(),
                        onValueChange = { vm.setObs(p.id, it) },
                        label = { Text("Observação") },
                        placeholder = { Text("ex.: parcela tombada") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { avancar(true) }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            Secao(null, "Ir para parcela") {
                Dica("${(progresso(e) * 100).roundToInt()}% coletado · verde = completa, claro = em andamento")
                GradeCroqui(
                    e = e,
                    selecionada = p.id,
                    cores = { q ->
                        val c = preenchidas(e, q)
                        when {
                            c == e.vars.size -> cs.primary to cs.onPrimary
                            c > 0 -> cs.primaryContainer to cs.onPrimaryContainer
                            else -> cs.surface to cs.onSurface
                        }
                    },
                ) { q ->
                    foco.clearFocus()
                    vm.pi = e.plots.indexOfFirst { it.id == q.id }.coerceAtLeast(0)
                }
            }
        }

        Surface(color = cs.surface, shadowElevation = 6.dp) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                OutlinedButton(
                    onClick = { foco.clearFocus(); vm.pi = pi - 1 },
                    enabled = pi > 0,
                    modifier = Modifier.weight(1f).height(52.dp),
                ) { Text("← Anterior", fontSize = 16.sp) }
                Spacer(Modifier.width(10.dp))
                Button(
                    onClick = { foco.clearFocus(); avancar(false) },
                    modifier = Modifier.weight(1f).height(52.dp),
                ) { Text(if (pi < n - 1) "Próxima →" else "Concluir", fontSize = 16.sp) }
            }
        }
    }
}
