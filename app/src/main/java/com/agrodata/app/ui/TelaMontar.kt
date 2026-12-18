package com.agrodata.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.agrodata.app.Aba
import com.agrodata.app.AppViewModel
import com.agrodata.app.DESC_DEL
import com.agrodata.app.Experimento
import com.agrodata.app.Fator
import com.agrodata.app.NOME_DEL
import com.agrodata.app.Parcela
import com.agrodata.app.Variavel
import com.agrodata.app.adicionarCelula
import com.agrodata.app.aplicarGrade
import com.agrodata.app.definirBloco
import com.agrodata.app.emGrade
import com.agrodata.app.perdidasAoReduzir
import com.agrodata.app.porBlocos
import com.agrodata.app.posicao
import com.agrodata.app.assinatura
import com.agrodata.app.cart
import com.agrodata.app.dataBr
import com.agrodata.app.escolherData
import com.agrodata.app.colunasCroqui
import com.agrodata.app.croquiVazio
import com.agrodata.app.esvaziarCelula
import com.agrodata.app.gruposCroqui
import com.agrodata.app.novoId
import com.agrodata.app.pendencias
import com.agrodata.app.preencherCelula
import com.agrodata.app.removerCelula
import com.agrodata.app.rotuloTrat
import com.agrodata.app.temDados
import com.agrodata.app.trocarCelulas
import com.agrodata.app.unidadeRep
import com.agrodata.app.vazia
import com.agrodata.app.validar

@Composable
fun TelaMontar(vm: AppViewModel, e: Experimento) {
    val cs = MaterialTheme.colorScheme
    var erros by remember(e.id) { mutableStateOf(listOf<String>()) }
    var confirmar by remember { mutableStateOf<String?>(null) } // "sortear" ou "branco"
    var removerVar by remember { mutableStateOf<Variavel?>(null) }
    val mudou = e.plots.isNotEmpty() && e.sig != assinatura(e)
    val dados = temDados(e)
    val ctx = LocalContext.current

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Secao(1, "Identificação") {
            Campo(e.nome, "Nome do experimento") { v -> vm.update { it.copy(nome = v) } }
            Campo(e.local, "Local") { v -> vm.update { it.copy(local = v) } }
            Campo(e.data, "Data da avaliação (AAAA-MM-DD)") { v -> vm.update { it.copy(data = v) } }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = { escolherData(ctx, e.plantio) { d -> vm.update { it.copy(plantio = d) } } },
                    modifier = Modifier.weight(1f),
                ) { Text(if (e.plantio.isBlank()) "Definir data do plantio" else "Plantio: ${dataBr(e.plantio)}") }
                if (e.plantio.isNotBlank()) {
                    TextButton(onClick = { vm.update { it.copy(plantio = "") } }) { Text("Limpar") }
                }
            }
            Dica("A data do plantio vale para todas as parcelas. Se alguma parcela foi replantada, troque a data só dela na tela Coletar.")
        }

        Secao(2, "Fatores e níveis") {
            e.fatores.forEachIndexed { i, f -> key(i) { CartaoFator(vm, e, i, f) } }
            OutlinedButton(onClick = { vm.update { it.copy(fatores = it.fatores + Fator()) } }) { Text("+ Adicionar fator") }
            Dica("Com 2 ou mais fatores, os tratamentos são todas as combinações (fatorial): ${cart(e.fatores).size} tratamentos.")
        }

        Secao(3, "Delineamento") {
            listOf("DIC", "DBC", "PSUB").forEach { k ->
                Selecionavel(e.del == k, NOME_DEL[k] ?: k, DESC_DEL[k] ?: "") { vm.update { it.copy(del = k) } }
            }
            var repsTxt by remember(e.id) { mutableStateOf(e.reps.toString()) }
            LaunchedEffect(e.reps) { if ((repsTxt.toIntOrNull() ?: 0) != e.reps) repsTxt = e.reps.toString() }
            var sementeTxt by remember(e.id) { mutableStateOf(e.seed.toString()) }
            LaunchedEffect(e.seed) { if ((sementeTxt.toLongOrNull() ?: 0L) != e.seed) sementeTxt = e.seed.toString() }
            Row {
                Campo(repsTxt, "Nº de ${unidadeRep(e.del)}", Modifier.weight(1f), KeyboardType.Number) { v ->
                    repsTxt = v.filter { it.isDigit() }.take(3)
                    val n = repsTxt.toIntOrNull() ?: 0
                    vm.update { it.copy(reps = n) }
                }
                Spacer(Modifier.width(10.dp))
                Campo(sementeTxt, "Semente do sorteio", Modifier.weight(1f), KeyboardType.Number) { v ->
                    sementeTxt = v.filter { it.isDigit() }.take(9)
                    val s = sementeTxt.toLongOrNull() ?: 0L
                    vm.update { it.copy(seed = s) }
                }
            }
            Dica("A mesma semente gera sempre o mesmo sorteio.")
        }

        Secao(4, "Variáveis-resposta") {
            e.vars.forEach { v ->
                key(v.id) {
                  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Campo(v.nome, "Variável", Modifier.weight(2f)) { nv ->
                            vm.update { ex -> ex.copy(vars = ex.vars.map { if (it.id == v.id) it.copy(nome = nv) else it }) }
                        }
                        Spacer(Modifier.width(8.dp))
                        Campo(v.un, "Unidade", Modifier.weight(1f), KeyboardType.Uri) { nu ->
                            vm.update { ex -> ex.copy(vars = ex.vars.map { if (it.id == v.id) it.copy(un = nu) else it }) }
                        }
                        IconButton(onClick = {
                            val usada = e.plots.any { !e.valores[it.id.toString()]?.get(v.id).isNullOrEmpty() }
                            if (usada) removerVar = v
                            else vm.update { ex -> ex.copy(vars = ex.vars.filter { it.id != v.id }) }
                        }) { Icon(Icons.Filled.Delete, contentDescription = "Remover variável") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("numero" to "Número", "data" to "Data → dias após o plantio").forEach { (k, rotulo) ->
                            val marcado = v.tipo == k
                            Surface(
                                onClick = {
                                    vm.update { ex ->
                                        ex.copy(vars = ex.vars.map {
                                            if (it.id != v.id) it
                                            else it.copy(tipo = k, un = if (k == "data" && it.un.isBlank()) "dias" else it.un)
                                        })
                                    }
                                },
                                shape = RoundedCornerShape(50),
                                color = if (marcado) cs.primary else cs.primaryContainer,
                                contentColor = if (marcado) cs.onPrimary else cs.onPrimaryContainer,
                            ) { Text(rotulo, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) }
                        }
                    }
                  }
                }
            }
            OutlinedButton(onClick = { vm.update { it.copy(vars = it.vars + Variavel(novoId())) } }) { Text("+ Adicionar variável") }
            Dica("Variáveis podem ser incluídas depois, sem refazer o croqui. Em \"Data\", você marca no calendário o dia do evento (emergência, floração, colheita…) e o app calcula os dias após o plantio.")
        }

        Secao(5, "Croqui") {
            if (mudou) Aviso("Fatores, delineamento ou repetições mudaram. Sorteie de novo ou monte à mão outra vez.")
            erros.forEach { Text(it, color = cs.error, fontWeight = FontWeight.SemiBold) }
            Dica("Sorteie pelo app ou monte o croqui do seu campo tocando nas parcelas.")
            Row {
                Button(onClick = {
                    val er = validar(e)
                    erros = er
                    if (er.isEmpty()) { if (e.plots.isNotEmpty()) confirmar = "sortear" else vm.gerarCroqui() }
                }, modifier = Modifier.weight(1f)) { Text("Sortear") }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = {
                    val er = validar(e)
                    erros = er
                    if (er.isEmpty()) { if (e.plots.isNotEmpty()) confirmar = "branco" else vm.update { croquiVazio(it) } }
                }, modifier = Modifier.weight(1f)) { Text("Montar à mão") }
            }
            if (e.plots.isNotEmpty()) EditorCroqui(vm, e)
        }
    }

    confirmar?.let { acao ->
        val aviso = if (dados) " Os valores já digitados serão apagados." else ""
        Confirmar(
            if (acao == "sortear") "Substituir o croqui atual por um novo sorteio?$aviso"
            else "Apagar o croqui atual e começar com as parcelas em branco?$aviso",
            if (acao == "sortear") "Sortear" else "Começar em branco",
            { vm.pi = 0; if (acao == "sortear") vm.gerarCroqui() else vm.update { croquiVazio(it) } },
            { confirmar = null },
        )
    }
    removerVar?.let { v ->
        Confirmar(
            "A variável “${v.nome}” já tem dados. Remover mesmo assim?",
            "Remover",
            { vm.update { ex -> ex.copy(vars = ex.vars.filter { it.id != v.id }) } },
            { removerVar = null },
        )
    }
}

/** Editor visual: tocar numa parcela seleciona; tocar num tratamento preenche; tocar em outra parcela troca as duas. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorCroqui(vm: AppViewModel, e: Experimento) {
    val cs = MaterialTheme.colorScheme
    var sel by remember(e.id) { mutableStateOf<Int?>(null) }
    val atual = e.plots.firstOrNull { it.id == sel }
    val pend = pendencias(e)
    val grade = emGrade(e)

    FormatoCroqui(vm, e)

    Dica("Toque numa parcela para selecioná-la. Depois toque num tratamento para preenchê-la, ou em outra parcela para as duas trocarem de lugar.")

    GradeCroqui(
        e = e,
        selecionada = sel,
        cores = { p -> if (p.vazia()) cs.surface to cs.onSurfaceVariant else cs.primaryContainer to cs.onPrimaryContainer },
    ) { p ->
        val s = sel
        sel = when {
            s == null -> p.id
            s == p.id -> null
            else -> { vm.update { trocarCelulas(it, s, p.id) }; null }
        }
    }

    if (atual != null) {
        Surface(
            color = cs.surface,
            border = BorderStroke(2.dp, cs.secondary),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val lc = posicao(e, atual)
                val partes = mutableListOf("Parcela selecionada")
                if (lc != null) partes += "Linha ${lc.first} · Coluna ${lc.second}"
                if (e.del != "DIC") partes += "Bloco ${atual.b}"
                Text(partes.joinToString(" · "), fontWeight = FontWeight.Bold)

                if (grade && e.blocos == "mao" && e.del != "DIC") {
                    Dica("Bloco desta parcela:")
                    val maxB = maxOf(e.reps, e.plots.maxOfOrNull { it.b } ?: 1, 1) + 1
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        (1..maxB).forEach { b ->
                            val marcado = atual.b == b
                            Surface(
                                onClick = { vm.update { definirBloco(it, atual.id, b) } },
                                shape = RoundedCornerShape(50),
                                color = if (marcado) cs.primary else cs.primaryContainer,
                                contentColor = if (marcado) cs.onPrimary else cs.onPrimaryContainer,
                            ) { Text("$b", fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) }
                        }
                    }
                }

                Dica("Escolha o tratamento:")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    cart(e.fatores).forEach { t ->
                        val escolhido = atual.t == t
                        val usos = if (e.del == "DIC") e.plots.count { it.t == t } else e.plots.count { it.b == atual.b && it.t == t }
                        val completo = if (e.del == "DIC") usos >= e.reps else usos >= 1
                        val texto = rotuloTrat(t) + if (e.del == "DIC") "  ($usos/${e.reps})" else if (completo && !escolhido) "  ✓" else ""
                        Surface(
                            onClick = {
                                vm.update { preencherCelula(it, atual.id, t) }
                                // vai sozinho para a próxima parcela vazia, para preencher rápido
                                val lista = vm.cur?.plots.orEmpty()
                                val i = lista.indexOfFirst { it.id == atual.id }
                                sel = (lista.drop(i + 1) + lista.take(i + 1)).firstOrNull { it.vazia() }?.id
                            },
                            shape = RoundedCornerShape(50),
                            color = when {
                                escolhido -> cs.primary
                                completo -> cs.surfaceVariant
                                else -> cs.primaryContainer
                            },
                            contentColor = when {
                                escolhido -> cs.onPrimary
                                completo -> cs.onSurfaceVariant
                                else -> cs.onPrimaryContainer
                            },
                        ) {
                            Text(texto, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                        }
                    }
                }
                Row {
                    if (!atual.vazia()) TextButton(onClick = { vm.update { esvaziarCelula(it, atual.id) } }) { Text("Esvaziar") }
                    if (!grade) {
                        TextButton(
                            onClick = { vm.update { removerCelula(it, atual.id) }; sel = null },
                            colors = ButtonDefaults.textButtonColors(contentColor = cs.error),
                        ) { Text("Remover parcela") }
                    }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { sel = null }) { Text("Fechar") }
                }
            }
        }
    }

    if (!grade) {
        val blocoAlvo = atual?.b ?: e.plots.lastOrNull()?.b ?: 1
        TextButton(onClick = { vm.update { adicionarCelula(it, blocoAlvo) } }) {
            Text(if (e.del == "DIC") "+ Adicionar parcela" else "+ Adicionar parcela ao bloco $blocoAlvo")
        }
    }

    if (pend.isEmpty()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Croqui completo ✓ · ${e.plots.size} parcelas", fontWeight = FontWeight.SemiBold, color = cs.primary, modifier = Modifier.weight(1f))
            Button(
                onClick = { vm.aba = Aba.COLETAR },
                colors = ButtonDefaults.buttonColors(containerColor = cs.secondary, contentColor = cs.onSecondary),
            ) { Text("Coletar →") }
        }
    } else {
        pend.forEach { Aviso(it) }
    }
}

/** Escolha do formato: por blocos, ou linhas x colunas como no campo. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FormatoCroqui(vm: AppViewModel, e: Experimento) {
    val cs = MaterialTheme.colorScheme
    val grade = emGrade(e)
    var abrirGrade by remember(e.id) { mutableStateOf(grade) }
    val nTrat = cart(e.fatores).size.coerceAtLeast(1)
    var linhasTxt by remember(e.id) { mutableStateOf((if (grade) e.linhas else e.reps.coerceAtLeast(1)).toString()) }
    var colunasTxt by remember(e.id) { mutableStateOf((if (grade) e.colunas else nTrat).toString()) }
    var modoBloco by remember(e.id) { mutableStateOf(e.blocos) }
    var confirmarReducao by remember { mutableStateOf<Int?>(null) }

    Text("Formato do croqui", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
    Row {
        Box(Modifier.weight(1f)) {
            Selecionavel(!abrirGrade, "Por blocos", "Um bloco por linha") {
                abrirGrade = false
                if (grade) vm.update { porBlocos(it) }
            }
        }
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f)) {
            Selecionavel(abrirGrade, "Linhas × colunas", "Igual ao campo") { abrirGrade = true }
        }
    }

    if (!abrirGrade) {
        val cols = colunasCroqui(e)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Parcelas por linha", style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = { vm.update { it.copy(colunas = (cols - 1).coerceAtLeast(1)) } }) { Text("−") }
            Text("$cols", fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp))
            OutlinedButton(onClick = { vm.update { it.copy(colunas = (cols + 1).coerceAtMost(20)) } }) { Text("+") }
        }
    } else {
        val l = linhasTxt.toIntOrNull() ?: 0
        val c = colunasTxt.toIntOrNull() ?: 0
        Row {
            Campo(linhasTxt, "Linhas", Modifier.weight(1f), KeyboardType.Number) { linhasTxt = it.filter { ch -> ch.isDigit() }.take(3) }
            Spacer(Modifier.width(10.dp))
            Campo(colunasTxt, "Colunas", Modifier.weight(1f), KeyboardType.Number) { colunasTxt = it.filter { ch -> ch.isDigit() }.take(3) }
        }
        if (e.del != "DIC") {
            Text("Blocos", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("linha" to "Cada linha é um bloco", "coluna" to "Cada coluna é um bloco", "mao" to "Escolher em cada parcela").forEach { (k, rotulo) ->
                    val marcado = modoBloco == k
                    Surface(
                        onClick = { modoBloco = k },
                        shape = RoundedCornerShape(50),
                        color = if (marcado) cs.primary else cs.primaryContainer,
                        contentColor = if (marcado) cs.onPrimary else cs.onPrimaryContainer,
                    ) { Text(rotulo, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) }
                }
            }
        }
        val previstas = nTrat * e.reps.coerceAtLeast(1)
        Dica("${l * c} parcelas no campo · o experimento prevê $previstas ($nTrat tratamentos × ${e.reps} ${unidadeRep(e.del)}).")
        Button(
            onClick = {
                val perdidas = perdidasAoReduzir(e, l, c)
                if (perdidas > 0) confirmarReducao = perdidas
                else vm.update { aplicarGrade(it, l, c, modoBloco) }
            },
            enabled = l in 1..100 && c in 1..100,
        ) { Text(if (grade) "Atualizar formato" else "Aplicar formato") }
    }

    confirmarReducao?.let { n ->
        val l = linhasTxt.toIntOrNull() ?: 0
        val c = colunasTxt.toIntOrNull() ?: 0
        Confirmar(
            "Com $l × $c, $n parcela(s) já preenchida(s) ficam de fora e serão removidas. Continuar?",
            "Aplicar",
            { vm.update { aplicarGrade(it, l, c, modoBloco) } },
            { confirmarReducao = null },
        )
    }
}

/** Grade do croqui. No modo linhas x colunas desenha o campo inteiro com L/C; senão, um grupo por bloco. Usada no Montar e no Coletar. */
@Composable
fun GradeCroqui(
    e: Experimento,
    selecionada: Int?,
    cores: (Parcela) -> Pair<Color, Color>,
    onClick: (Parcela) -> Unit,
) {
    val cols = colunasCroqui(e)
    if (emGrade(e)) {
        Column(Modifier.horizontalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Spacer(Modifier.width(30.dp))
                (1..cols).forEach { c ->
                    Box(Modifier.width(84.dp), contentAlignment = Alignment.Center) {
                        Text("C$c", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
            e.plots.chunked(cols).forEachIndexed { li, linha ->
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(30.dp), contentAlignment = Alignment.Center) {
                        Text("L${li + 1}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                    linha.forEach { p -> Celula(e, p, p.id == selecionada, cores(p)) { onClick(p) } }
                }
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            gruposCroqui(e).forEach { (b, ps) ->
                if (e.del != "DIC") Text("Bloco $b", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                Column(Modifier.horizontalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ps.chunked(cols).forEach { linha ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            linha.forEach { p -> Celula(e, p, p.id == selecionada, cores(p)) { onClick(p) } }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Celula(e: Experimento, p: Parcela, marcada: Boolean, cores: Pair<Color, Color>, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val mostrarBloco = emGrade(e) && e.del != "DIC"
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = cores.first,
        contentColor = cores.second,
        border = BorderStroke(if (marcada) 3.dp else 1.dp, if (marcada) cs.secondary else cs.outlineVariant),
        modifier = Modifier.size(width = 84.dp, height = 56.dp),
    ) {
        Column(
            Modifier.padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                rotuloTrat(p.t),
                fontSize = if (p.vazia()) 22.sp else 13.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            if (mostrarBloco) Text("B${p.b}", fontSize = 10.sp)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CartaoFator(vm: AppViewModel, e: Experimento, i: Int, f: Fator) {
    var novo by remember { mutableStateOf("") }

    fun mudar(t: (Fator) -> Fator) =
        vm.update { ex -> ex.copy(fatores = ex.fatores.mapIndexed { k, ff -> if (k == i) t(ff) else ff }) }

    fun adicionar() {
        val vs = novo.split(';', '\n').map { it.trim() }.filter { it.isNotEmpty() }
        if (vs.isNotEmpty()) mudar { ff -> ff.copy(niveis = ff.niveis + vs.filter { it !in ff.niveis }.distinct()) }
        novo = ""
    }

    OutlinedCard(
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val papel = if (e.del == "PSUB") (if (i == 0) " · parcela" else " · subparcela") else ""
            Row(verticalAlignment = Alignment.CenterVertically) {
                Campo(f.nome, "Fator ${i + 1}$papel", Modifier.weight(1f)) { v -> mudar { it.copy(nome = v) } }
                IconButton(onClick = {
                    vm.update { ex -> ex.copy(fatores = ex.fatores.filterIndexed { k, _ -> k != i }) }
                }) { Icon(Icons.Filled.Delete, contentDescription = "Remover fator") }
            }
            if (f.niveis.isEmpty()) {
                Dica("Nenhum nível ainda")
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    f.niveis.forEachIndexed { j, n ->
                        ChipNivel(n) { mudar { ff -> ff.copy(niveis = ff.niveis.filterIndexed { k, _ -> k != j }) } }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = novo,
                    onValueChange = { novo = it },
                    label = { Text("Novo nível") },
                    placeholder = { Text("ex.: 60") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { adicionar() }),
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                FilledTonalButton(onClick = { adicionar() }) { Text("+ Nível") }
            }
        }
    }
}
