package com.agrodata.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.agrodata.app.Aba
import com.agrodata.app.AppViewModel
import com.agrodata.app.DESC_DEL
import com.agrodata.app.Experimento
import com.agrodata.app.Fator
import com.agrodata.app.NOME_DEL
import com.agrodata.app.Parcela
import com.agrodata.app.aviso
import com.agrodata.app.compartilhar
import com.agrodata.app.importarCroqui
import com.agrodata.app.lerUri
import com.agrodata.app.modeloCroqui
import com.agrodata.app.slug
import com.agrodata.app.Variavel
import com.agrodata.app.assinatura
import com.agrodata.app.cart
import com.agrodata.app.novoId
import com.agrodata.app.temDados
import com.agrodata.app.unidadeRep
import com.agrodata.app.validar

@Composable
fun TelaMontar(vm: AppViewModel, e: Experimento) {
    val cs = MaterialTheme.colorScheme
    var erros by remember(e.id) { mutableStateOf(listOf<String>()) }
    var confirmarSorteio by remember { mutableStateOf(false) }
    var removerVar by remember { mutableStateOf<Variavel?>(null) }
    val mudou = e.plots.isNotEmpty() && e.sig != assinatura(e)
    val dados = temDados(e)
    val proprio = e.origem == "proprio" && e.plots.isNotEmpty()
    val ctx = LocalContext.current
    var avisosCroqui by remember(e.id) { mutableStateOf(listOf<String>()) }
    var pendente by remember { mutableStateOf<Experimento?>(null) }
    var colar by remember { mutableStateOf(false) }
    var editar by remember { mutableStateOf<Parcela?>(null) }
    var novaParcela by remember { mutableStateOf(false) }

    fun processar(texto: String) {
        val r = importarCroqui(e, texto)
        val novo = r.exp
        if (novo == null) {
            erros = r.erros
            avisosCroqui = emptyList()
        } else {
            erros = emptyList()
            avisosCroqui = r.avisos
            if (dados) pendente = novo else {
                vm.aplicarCroqui(novo)
                aviso(ctx, "Croqui importado: ${novo.plots.size} parcelas.")
            }
        }
    }

    val abrirArquivo = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val txt = lerUri(ctx, uri)
            if (txt == null) aviso(ctx, "Não foi possível ler o arquivo.") else processar(txt)
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Secao(1, "Identificação") {
            Campo(e.nome, "Nome do experimento") { v -> vm.update { it.copy(nome = v) } }
            Campo(e.local, "Local") { v -> vm.update { it.copy(local = v) } }
            Campo(e.data, "Data da avaliação (AAAA-MM-DD)") { v -> vm.update { it.copy(data = v) } }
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
            Dica("A mesma semente gera sempre o mesmo croqui — anote-a no caderno do experimento.")
        }

        Secao(4, "Variáveis-resposta") {
            e.vars.forEach { v ->
                key(v.id) {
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
                }
            }
            OutlinedButton(onClick = { vm.update { it.copy(vars = it.vars + Variavel(novoId())) } }) { Text("+ Adicionar variável") }
            Dica("Variáveis podem ser incluídas depois, sem refazer o croqui.")
        }

        Secao(5, "Croqui") {
            if (mudou) Aviso(
                if (e.origem == "proprio") "Fatores, delineamento ou repetições mudaram depois do seu croqui. Importe de novo ou ajuste as parcelas."
                else "Fatores, delineamento ou repetições mudaram. Gere o croqui de novo para valer."
            )
            erros.forEach { Text(it, color = cs.error, fontWeight = FontWeight.SemiBold) }

            Text("Sortear pelo app", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Row {
                Button(onClick = {
                    val er = validar(e)
                    erros = er
                    avisosCroqui = emptyList()
                    if (er.isEmpty()) {
                        if (dados || proprio) confirmarSorteio = true else vm.gerarCroqui()
                    }
                }) { Text(if (e.plots.isEmpty()) "Gerar croqui" else "Sortear novamente") }
                if (e.plots.isNotEmpty() && !mudou) {
                    Spacer(Modifier.width(10.dp))
                    Button(
                        onClick = { vm.aba = Aba.COLETAR },
                        colors = ButtonDefaults.buttonColors(containerColor = cs.secondary, contentColor = cs.onSecondary),
                    ) { Text("Coletar →") }
                }
            }

            Text("Ou use o croqui do seu campo", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Dica("Planilha com as colunas parcela, ${if (e.del == "DIC") "rep (opcional)" else "bloco"} e uma coluna por fator. A ordem das linhas vira a ordem de coleta.")
            Row {
                OutlinedButton(onClick = { abrirArquivo.launch(arrayOf("*/*")) }, modifier = Modifier.weight(1f)) { Text("Importar CSV") }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { colar = true }, modifier = Modifier.weight(1f)) { Text("Colar da planilha") }
            }
            TextButton(onClick = {
                compartilhar(ctx, listOf("croqui-${slug(e.nome)}.csv" to modeloCroqui(e)), "Enviar planilha do croqui")
            }) { Text(if (e.plots.isEmpty()) "Baixar modelo para preencher" else "Exportar este croqui para editar no Excel") }
            avisosCroqui.forEach { Aviso(it) }

            if (e.plots.isNotEmpty()) {
                val tipo = if (e.origem == "proprio") "croqui próprio" else "sorteado com semente ${e.seed}"
                Dica("${e.plots.size} parcelas · $tipo. Toque numa parcela para editar." +
                    (if (dados) " Sortear ou importar de novo apaga os dados já coletados." else ""))
                Croqui(e) { editar = it }
                OutlinedButton(onClick = { novaParcela = true }) { Text("+ Adicionar parcela") }
            }
        }
    }

    if (confirmarSorteio) {
        Confirmar(
            if (dados) "Sortear de novo apaga todos os valores já digitados neste experimento. Continuar?"
            else "Substituir o seu croqui por um sorteado pelo app?",
            if (dados) "Sortear e apagar" else "Sortear",
            { vm.gerarCroqui() },
            { confirmarSorteio = false },
        )
    }
    pendente?.let { novo ->
        Confirmar(
            "Usar este croqui apaga os valores já digitados neste experimento. Continuar?",
            "Substituir",
            { vm.aplicarCroqui(novo); aviso(ctx, "Croqui importado: ${novo.plots.size} parcelas.") },
            { pendente = null },
        )
    }
    if (colar) {
        var txt by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { colar = false },
            title = { Text("Colar croqui") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Dica("Na planilha, selecione as células com o cabeçalho (parcela, bloco e os fatores), copie e cole aqui.")
                    OutlinedTextField(
                        value = txt,
                        onValueChange = { txt = it },
                        placeholder = { Text("parcela;bloco;Dose N;Cultivar\n101;1;120;A\n102;1;0;B") },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp),
                    )
                }
            },
            confirmButton = { TextButton(onClick = { colar = false; processar(txt) }) { Text("Importar") } },
            dismissButton = { TextButton(onClick = { colar = false }) { Text("Cancelar") } },
        )
    }
    editar?.let { p -> DialogoParcela(vm, e, p) { editar = null } }
    if (novaParcela) DialogoParcela(vm, e, null) { novaParcela = false }

    removerVar?.let { v ->
        Confirmar(
            "A variável “${v.nome}” já tem dados. Remover mesmo assim?",
            "Remover",
            { vm.update { ex -> ex.copy(vars = ex.vars.filter { it.id != v.id }) } },
            { removerVar = null },
        )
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

@Composable
private fun Croqui(e: Experimento, onClick: (Parcela) -> Unit) {
    val cs = MaterialTheme.colorScheme
    val grupos: Map<Int, List<Parcela>> =
        if (e.del == "DIC") mapOf(0 to e.plots) else e.plots.groupBy { it.b }
    grupos.forEach { (b, ps) ->
        if (e.del != "DIC") Text("Bloco $b", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ps.forEach { p ->
                Surface(onClick = { onClick(p) }, color = cs.primaryContainer, shape = RoundedCornerShape(8.dp)) {
                    Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp).widthIn(min = 72.dp)) {
                        Text("${p.id}", fontWeight = FontWeight.Bold)
                        Text(p.t.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DialogoParcela(vm: AppViewModel, e: Experimento, original: Parcela?, onFechar: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val proxima = (e.plots.maxOfOrNull { it.id } ?: 100) + 1
    var idTxt by remember { mutableStateOf((original?.id ?: proxima).toString()) }
    var blocoTxt by remember { mutableStateOf((original?.b ?: e.plots.lastOrNull()?.b ?: 1).toString()) }
    var niveis by remember { mutableStateOf(original?.t ?: e.fatores.map { it.niveis.firstOrNull().orEmpty() }) }
    var erro by remember { mutableStateOf<String?>(null) }
    var confirmarExclusao by remember { mutableStateOf(false) }
    val temValores = original != null && !e.valores[original.id.toString()].isNullOrEmpty()

    AlertDialog(
        onDismissRequest = onFechar,
        title = { Text(if (original == null) "Nova parcela" else "Parcela ${original.id}") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row {
                    Campo(idTxt, "Nº da parcela", Modifier.weight(1f), KeyboardType.Number) { idTxt = it.filter { c -> c.isDigit() }.take(7) }
                    Spacer(Modifier.width(8.dp))
                    Campo(blocoTxt, if (e.del == "DIC") "Repetição" else "Bloco", Modifier.weight(1f), KeyboardType.Number) {
                        blocoTxt = it.filter { c -> c.isDigit() }.take(4)
                    }
                }
                e.fatores.forEachIndexed { i, f ->
                    Text(f.nome.ifBlank { "Fator ${i + 1}" }, style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        f.niveis.forEach { n ->
                            val sel = niveis.getOrNull(i) == n
                            Surface(
                                onClick = {
                                    val l = niveis.toMutableList()
                                    while (l.size <= i) l.add("")
                                    l[i] = n
                                    niveis = l
                                },
                                shape = RoundedCornerShape(50),
                                color = if (sel) cs.primary else cs.primaryContainer,
                                contentColor = if (sel) cs.onPrimary else cs.onPrimaryContainer,
                            ) {
                                Text(n, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
                            }
                        }
                    }
                }
                if (temValores) Dica("Os valores já coletados nesta parcela são mantidos.")
                erro?.let { Text(it, color = cs.error, fontWeight = FontWeight.SemiBold) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val id = idTxt.toIntOrNull()
                val b = blocoTxt.toIntOrNull()
                val n = e.fatores.size
                erro = when {
                    id == null -> "Informe o número da parcela."
                    b == null -> "Informe o ${if (e.del == "DIC") "número da repetição" else "bloco"}."
                    niveis.size < n || niveis.take(n).any { it.isEmpty() } -> "Escolha um nível para cada fator."
                    else -> vm.salvarParcela(original?.id, Parcela(id, b, null, niveis.take(n)))
                }
                if (erro == null) onFechar()
            }) { Text("Salvar") }
        },
        dismissButton = {
            Row {
                if (original != null) {
                    TextButton(
                        onClick = { confirmarExclusao = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = cs.error),
                    ) { Text("Excluir") }
                }
                TextButton(onClick = onFechar) { Text("Cancelar") }
            }
        },
    )

    if (confirmarExclusao && original != null) {
        Confirmar(
            "Excluir a parcela ${original.id}" + (if (temValores) " e os dados coletados nela?" else "?"),
            "Excluir",
            { vm.excluirParcela(original.id); onFechar() },
            { confirmarExclusao = false },
        )
    }
}
