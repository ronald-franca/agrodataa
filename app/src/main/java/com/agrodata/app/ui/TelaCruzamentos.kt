@file:OptIn(ExperimentalLayoutApi::class)

package com.agrodata.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.agrodata.app.AppViewModel
import com.agrodata.app.Cruzamento
import com.agrodata.app.GRADE_PADRAO
import com.agrodata.app.Polinizacao
import com.agrodata.app.Programa
import com.agrodata.app.agora
import com.agrodata.app.codigoMaterial
import com.agrodata.app.compartilhar
import com.agrodata.app.cruzamento
import com.agrodata.app.csvPolinizacoes
import com.agrodata.app.csvResumoCruzamentos
import com.agrodata.app.dataBr
import com.agrodata.app.escolherData
import com.agrodata.app.escolherHora
import com.agrodata.app.hoje
import com.agrodata.app.materiaisDoCiclo
import com.agrodata.app.nomeCiclo
import com.agrodata.app.nomeMaterial
import com.agrodata.app.novoCruzamento
import com.agrodata.app.novoId
import com.agrodata.app.programaDialelo4x4
import com.agrodata.app.slug
import com.agrodata.app.totais
import com.agrodata.app.totaisCiclo

@Composable
fun TelaCruzamentos(vm: AppViewModel) {
    val p = vm.prog
    if (p == null) ListaProgramas(vm) else TelaPrograma(vm, p)
}

/* ---------------- lista de programas e criação ---------------- */

@Composable
private fun ListaProgramas(vm: AppViewModel) {
    var apagar by remember { mutableStateOf<Programa?>(null) }
    var nome by remember { mutableStateOf("Dialelo circulante – soja") }
    var modelo by remember { mutableStateOf("dialelo") }
    var grade by remember { mutableStateOf(GRADE_PADRAO) }
    val codigos = grade.flatten()
    val gradeOk = codigos.all { it.isNotBlank() } && codigos.toSet().size == codigos.size

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("Cruzamentos", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Dica("Controle dos cruzamentos: genealogia de cada híbrido, polinizações, vagens, sementes e colheita.")

        vm.progs.forEach { prog ->
            key(prog.id) {
                Secao(null, prog.nome) {
                    val t = totais(prog.cruz.flatMap { it.regs })
                    Dica("${prog.parentais.size} parentais · ${prog.cruz.size} cruzamentos · ${t.polinizacoes} polinizações · ${t.sementes} sementes")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Button(onClick = { vm.progId = prog.id }) { Text("Abrir") }
                        Spacer(Modifier.weight(1f))
                        TextButton(
                            onClick = { apagar = prog },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        ) { Text("Excluir") }
                    }
                }
            }
        }

        Secao(null, "Novo programa") {
            Campo(nome, "Nome do programa") { nome = it }
            Selecionavel(modelo == "dialelo", "Dialelo circulante 4 × 4", "16 parentais; os cruzamentos C0 a C3 são gerados como no seu esquema") { modelo = "dialelo" }
            Selecionavel(modelo == "branco", "Em branco", "Você cadastra os parentais e cada cruzamento") { modelo = "branco" }
            if (modelo == "dialelo") {
                Dica("Parentais na grade. Em C0, cada um cruza com o da direita na mesma linha (em círculo). Edite os códigos se precisar:")
                grade.forEachIndexed { i, linha ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        linha.forEachIndexed { j, cod ->
                            OutlinedTextField(
                                value = cod,
                                onValueChange = { v ->
                                    grade = grade.mapIndexed { a, l -> if (a == i) l.mapIndexed { b, c -> if (b == j) v.trim() else c } else l }
                                },
                                singleLine = true,
                                textStyle = LocalTextStyle.current.copy(textAlign = TextAlign.Center, fontWeight = FontWeight.Bold),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                if (!gradeOk) Text("Preencha os 16 códigos, sem repetir.", color = MaterialTheme.colorScheme.error)
            }
            Button(
                onClick = {
                    val prog = if (modelo == "dialelo") programaDialelo4x4(nome.ifBlank { "Dialelo circulante" }, grade)
                    else Programa(id = novoId(), nome = nome.ifBlank { "Cruzamentos" }, ciclos = 1, upd = System.currentTimeMillis())
                    vm.adicionarPrograma(prog)
                },
                enabled = modelo != "dialelo" || gradeOk,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Criar programa") }
        }
    }

    apagar?.let { pr ->
        Confirmar("Excluir “${pr.nome}” e todas as polinizações registradas?", "Excluir", { vm.excluirPrograma(pr.id) }, { apagar = null })
    }
}

/* ---------------- um programa: ciclos e cruzamentos ---------------- */

@Composable
private fun TelaPrograma(vm: AppViewModel, p: Programa) {
    val ctx = LocalContext.current
    var ciclo by remember(p.id) { mutableIntStateOf(0) }
    var abertoId by remember(p.id) { mutableStateOf<String?>(null) }
    var novoCruz by remember { mutableStateOf(false) }
    val aberto = abertoId?.let { p.cruzamento(it) }

    fun voltar() {
        if (aberto != null) abertoId = null else vm.progId = null
    }
    BackHandler { voltar() }

    if (aberto != null) {
        TelaCruzamento(vm, p, aberto) { abertoId = null }
        return
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = { vm.progId = null }) { Text("← Programas") }
        Text(p.nome, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)

        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            (listOf(-1) + (0 until p.ciclos)).forEach { c ->
                val n = if (c < 0) p.parentais.size else p.cruz.count { it.ciclo == c }
                ChipSel(ciclo == c, "${nomeCiclo(c)} ($n)") { ciclo = c }
            }
            ChipSel(false, "+ Ciclo") {
                val novo = p.ciclos
                vm.updateProg { it.copy(ciclos = it.ciclos + 1) }
                ciclo = novo
            }
        }

        if (ciclo < 0) {
            Parentais(vm, p)
        } else {
            val lista = p.cruz.filter { it.ciclo == ciclo }
            val t = totaisCiclo(p, ciclo)
            Dica("${nomeCiclo(ciclo)}: ${lista.size} cruzamentos · ${t.polinizacoes} polinizações · ${t.vagens} vagens · ${t.sementes} sementes")
            if (lista.isEmpty()) Dica("Nenhum cruzamento neste ciclo ainda.")
            lista.forEach { c -> key(c.id) { CartaoCruzamento(p, c) { abertoId = c.id } } }
            OutlinedButton(onClick = { novoCruz = true }) { Text("+ Cruzamento em ${nomeCiclo(ciclo)}") }
        }

        Secao(null, "Exportar") {
            Dica("Duas planilhas: todas as polinizações (uma linha por polinização) e o resumo por cruzamento.")
            Button(
                onClick = {
                    compartilhar(
                        ctx,
                        listOf(
                            "polinizacoes-${slug(p.nome)}.csv" to csvPolinizacoes(p),
                            "resumo-cruzamentos-${slug(p.nome)}.csv" to csvResumoCruzamentos(p),
                        ),
                        "Enviar planilhas",
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Enviar planilhas (CSV)") }
        }
    }

    if (novoCruz) DialogoNovoCruzamento(vm, p, ciclo) { novoCruz = false }
}

@Composable
private fun ChipSel(selecionado: Boolean, texto: String, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = if (selecionado) cs.primary else cs.primaryContainer,
        contentColor = if (selecionado) cs.onPrimary else cs.onPrimaryContainer,
    ) { Text(texto, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) }
}

@Composable
private fun CartaoCruzamento(p: Programa, c: Cruzamento, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    val t = totais(c.regs)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = cs.surface,
        border = BorderStroke(1.dp, cs.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(c.codigo, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (t.sementes > 0) Text("${t.sementes} sementes", color = cs.primary, fontWeight = FontWeight.Bold)
            }
            if (c.ciclo > 0) Text(nomeMaterial(p, c.id), style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
            if (c.obs.isNotBlank()) Dica(c.obs)
            Dica(
                if (t.polinizacoes == 0) "Nenhuma polinização ainda"
                else "${t.polinizacoes} polinizações · ${t.vagens} vagens · ${t.colhidas} colhidas"
            )
        }
    }
}

@Composable
private fun Parentais(vm: AppViewModel, p: Programa) {
    var novo by remember { mutableStateOf("") }
    Secao(null, "Parentais") {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            p.parentais.forEach { cod -> ChipNivel(cod) { vm.updateProg { it.copy(parentais = it.parentais - cod) } } }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = novo,
                onValueChange = { novo = it },
                label = { Text("Novo parental") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            FilledTonalButton(onClick = {
                val c = novo.trim()
                if (c.isNotEmpty() && c !in p.parentais) vm.updateProg { it.copy(parentais = it.parentais + c) }
                novo = ""
            }) { Text("+ Parental") }
        }
        Dica("Remover um parental não apaga os cruzamentos já cadastrados com ele.")
    }
}

@Composable
private fun DialogoNovoCruzamento(vm: AppViewModel, p: Programa, ciclo: Int, onFechar: () -> Unit) {
    val mats = materiaisDoCiclo(p, ciclo)
    var mae by remember { mutableStateOf<String?>(null) }
    var pai by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onFechar,
        title = { Text("Novo cruzamento em ${nomeCiclo(ciclo)}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (mats.isEmpty()) {
                    Text(if (ciclo == 0) "Cadastre os parentais primeiro." else "Cadastre antes os cruzamentos de ${nomeCiclo(ciclo - 1)}.")
                } else {
                    Text("Mãe (♀)", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        mats.forEach { m -> ChipSel(mae == m, codigoMaterial(p, m)) { mae = m } }
                    }
                    Text("Pai (♂)", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        mats.forEach { m -> ChipSel(pai == m, codigoMaterial(p, m)) { pai = m } }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val a = mae
                    val b = pai
                    if (a != null && b != null) {
                        vm.updateProg { it.copy(cruz = it.cruz + novoCruzamento(it, ciclo, a, b)) }
                        onFechar()
                    }
                },
                enabled = mae != null && pai != null,
            ) { Text("Adicionar") }
        },
        dismissButton = { TextButton(onClick = onFechar) { Text("Cancelar") } },
    )
}

/* ---------------- um cruzamento: a ficha de controle ---------------- */

@Composable
private fun TelaCruzamento(vm: AppViewModel, p: Programa, c: Cruzamento, onVoltar: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    var editar by remember(c.id) { mutableStateOf<Polinizacao?>(null) }
    var excluirCruz by remember { mutableStateOf(false) }
    val t = totais(c.regs)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onVoltar) { Text("← ${nomeCiclo(c.ciclo)}") }
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = cs.surface),
            border = BorderStroke(2.dp, cs.primary),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Híbrido: ${c.codigo}", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 30.sp)
                if (c.ciclo > 0) Text(nomeMaterial(p, c.id), style = MaterialTheme.typography.bodyMedium)
                Text(
                    "♀ ${codigoMaterial(p, c.mae)}   ×   ♂ ${codigoMaterial(p, c.pai)}",
                    fontWeight = FontWeight.SemiBold,
                    color = cs.onSurfaceVariant,
                )
                if (c.obs.isNotBlank()) Dica(c.obs)
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    Numero("polinizações", t.polinizacoes)
                    Numero("vagens", t.vagens)
                    Numero("sementes", t.sementes)
                    Numero("colhidas", t.colhidas)
                }
            }
        }
        Button(
            onClick = {
                editar = Polinizacao(id = novoId(), data = hoje(), hora = agora(), responsavel = vm.ultimoResponsavel())
            },
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("+ Nova polinização", fontSize = 16.sp) }

        if (c.regs.isEmpty()) Dica("Nenhuma polinização registrada.")
        c.regs.asReversed().forEach { r -> key(r.id) { CartaoPolinizacao(r) { editar = r } } }

        TextButton(
            onClick = { excluirCruz = true },
            colors = ButtonDefaults.textButtonColors(contentColor = cs.error),
        ) { Text("Excluir este cruzamento") }
    }

    editar?.let { r -> DialogoPolinizacao(vm, c, r, c.regs.none { it.id == r.id }) { editar = null } }
    if (excluirCruz) {
        Confirmar(
            "Excluir o cruzamento ${c.codigo}" + (if (c.regs.isNotEmpty()) " e as ${c.regs.size} polinizações registradas?" else "?"),
            "Excluir",
            {
                vm.updateProg { pr -> pr.copy(cruz = pr.cruz.filter { it.id != c.id }) }
                onVoltar()
            },
            { excluirCruz = false },
        )
    }
}

@Composable
private fun Numero(rotulo: String, valor: Int) {
    Column {
        Text("$valor", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(rotulo, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CartaoPolinizacao(r: Polinizacao, onClick: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = cs.surface,
        border = BorderStroke(1.dp, cs.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val quando = listOfNotNull(
                if (r.data.isBlank()) null else dataBr(r.data),
                if (r.hora.isBlank()) null else "às ${r.hora}",
                if (r.codigo.isBlank()) null else "código ${r.codigo}",
            )
            Text(quando.joinToString(" · ").ifBlank { "Polinização" }, fontWeight = FontWeight.Bold)
            val onde = listOfNotNull(
                if (r.planta.isBlank()) null else "Planta ${r.planta}",
                if (r.no.isBlank()) null else "Nó ${r.no}",
                if (r.responsavel.isBlank()) null else "Resp. ${r.responsavel}",
            )
            if (onde.isNotEmpty()) Dica(onde.joinToString(" · "))
            val resultado = listOfNotNull(
                if (r.vagens.isBlank()) null else "${r.vagens} vagens",
                if (r.sementes.isBlank()) null else "${r.sementes} sementes",
                if (r.colheita.isBlank()) null else "colhida em ${dataBr(r.colheita)}",
            )
            if (resultado.isNotEmpty()) Text(resultado.joinToString(" · "), color = cs.primary, fontWeight = FontWeight.SemiBold)
            if (r.obs.isNotBlank()) Dica(r.obs)
        }
    }
}

@Composable
private fun DialogoPolinizacao(vm: AppViewModel, c: Cruzamento, inicial: Polinizacao, nova: Boolean, onFechar: () -> Unit) {
    val ctx = LocalContext.current
    var r by remember(inicial.id) { mutableStateOf(inicial) }
    var confirmar by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onFechar,
        title = { Text((if (nova) "Nova polinização" else "Polinização") + " · ${c.codigo}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row {
                    OutlinedButton(
                        onClick = { escolherData(ctx, r.data) { d -> r = r.copy(data = d) } },
                        modifier = Modifier.weight(1f),
                    ) { Text(if (r.data.isBlank()) "Data" else dataBr(r.data)) }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = { escolherHora(ctx, r.hora) { h -> r = r.copy(hora = h) } },
                        modifier = Modifier.weight(1f),
                    ) { Text(r.hora.ifBlank { "Horário" }) }
                }
                Campo(r.codigo, "Código") { r = r.copy(codigo = it) }
                Row {
                    Campo(r.planta, "Planta", Modifier.weight(1f)) { r = r.copy(planta = it) }
                    Spacer(Modifier.width(8.dp))
                    Campo(r.no, "Nó", Modifier.weight(1f)) { r = r.copy(no = it) }
                }
                Campo(r.responsavel, "Responsável") { r = r.copy(responsavel = it) }
                Row {
                    Campo(r.vagens, "Vagens obtidas", Modifier.weight(1f), KeyboardType.Number) { v ->
                        r = r.copy(vagens = v.filter { it.isDigit() })
                    }
                    Spacer(Modifier.width(8.dp))
                    Campo(r.sementes, "Sementes obtidas", Modifier.weight(1f), KeyboardType.Number) { v ->
                        r = r.copy(sementes = v.filter { it.isDigit() })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                        onClick = { escolherData(ctx, r.colheita.ifBlank { hoje() }) { d -> r = r.copy(colheita = d) } },
                        modifier = Modifier.weight(1f),
                    ) { Text(if (r.colheita.isBlank()) "Data da colheita" else "Colheita: ${dataBr(r.colheita)}") }
                    if (r.colheita.isNotBlank()) {
                        TextButton(onClick = { r = r.copy(colheita = "") }) { Text("Limpar") }
                    }
                }
                Campo(r.obs, "Observações") { r = r.copy(obs = it) }
                Dica("Vagens, sementes e colheita podem ser preenchidas depois: é só tocar na polinização para editar.")
            }
        },
        confirmButton = {
            TextButton(onClick = {
                vm.salvarPolinizacao(c.id, r)
                onFechar()
            }) { Text("Salvar") }
        },
        dismissButton = {
            Row {
                if (!nova) {
                    TextButton(
                        onClick = { confirmar = true },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) { Text("Excluir") }
                }
                TextButton(onClick = onFechar) { Text("Cancelar") }
            }
        },
    )

    if (confirmar) {
        Confirmar("Excluir esta polinização?", "Excluir", {
            vm.excluirPolinizacao(c.id, inicial.id)
            onFechar()
        }, { confirmar = false })
    }
}
