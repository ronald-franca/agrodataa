package com.agrodata.app

/*
 * Croqui próprio: importar de uma planilha (CSV), gerar um modelo para preencher
 * e ajustar parcelas à mão.
 *
 * Formato aceito (separador ; , ou tab, detectado sozinho):
 *   parcela;bloco;Dose N;Cultivar
 *   101;1;120;A
 *   102;1;0;B
 * A ordem das linhas vira a ordem de coleta no campo.
 * Em DIC a coluna "bloco"/"rep" é opcional.
 */

data class ResultadoCroqui(
    val exp: Experimento?,
    val erros: List<String>,
    val avisos: List<String>,
)

private val COL_PARCELA = setOf("parcela", "parcelas", "plot", "parc", "n_parcela", "numero", "num", "id")
private val COL_BLOCO = setOf("bloco", "blocos", "rep", "repeticao", "repeticoes", "block", "bl")
private val COL_IGNORAR = setOf("obs", "observacao", "observacoes", "pp", "parcela_principal")

fun dividirLinha(l: String, sep: Char): List<String> {
    val out = mutableListOf<String>()
    val sb = StringBuilder()
    var aspas = false
    var i = 0
    while (i < l.length) {
        val c = l[i]
        if (aspas) {
            if (c == '"') {
                if (i + 1 < l.length && l[i + 1] == '"') { sb.append('"'); i++ } else aspas = false
            } else sb.append(c)
        } else if (c == '"') {
            aspas = true
        } else if (c == sep) {
            out.add(sb.toString().trim()); sb.clear()
        } else sb.append(c)
        i++
    }
    out.add(sb.toString().trim())
    return out
}

fun lerTabela(texto: String): List<List<String>> {
    val linhas = texto.replace("\uFEFF", "").lines().filter { it.isNotBlank() }
    if (linhas.isEmpty()) return emptyList()
    val cab = linhas[0]
    val sep = listOf('\t', ';', ',').maxBy { c -> cab.count { it == c } }
    return linhas.map { dividirLinha(it, sep) }
}

/** Parcela principal de cada parcela (parcelas subdivididas): ordem do 1º fator dentro do bloco. */
fun recalcularPP(del: String, ps: List<Parcela>): List<Parcela> {
    if (del != "PSUB") return ps.map { it.copy(pp = null) }
    val mapa = mutableMapOf<Int, MutableList<String>>()
    return ps.map { p ->
        val l = mapa.getOrPut(p.b) { mutableListOf() }
        val m = p.t.firstOrNull().orEmpty()
        if (m !in l) l += m
        p.copy(pp = l.indexOf(m) + 1)
    }
}

/** Ajusta repetições, parcela principal e assinatura depois de mexer no croqui à mão. */
fun fixarCroqui(e: Experimento): Experimento {
    val ps = recalcularPP(e.del, e.plots)
    val reps = when {
        ps.isEmpty() -> e.reps
        e.del == "DIC" -> ps.maxOf { it.b }
        else -> ps.map { it.b }.distinct().size
    }
    val ex = e.copy(plots = ps, reps = reps, origem = "proprio")
    return ex.copy(sig = assinatura(ex))
}

fun importarCroqui(e: Experimento, texto: String): ResultadoCroqui {
    fun falha(msg: String) = ResultadoCroqui(null, listOf(msg), emptyList())

    val t = lerTabela(texto)
    if (t.size < 2) return falha("O arquivo precisa de uma linha de cabeçalho e pelo menos uma parcela.")
    val cab = t[0].map { slug(it) }
    val iP = cab.indexOfFirst { it in COL_PARCELA }
    if (iP < 0) return falha("Falta a coluna “parcela” no cabeçalho.")
    val iB = cab.indexOfFirst { it in COL_BLOCO }
    if (iB < 0 && e.del != "DIC") return falha("Falta a coluna “bloco” (obrigatória em ${NOME_DEL[e.del]}).")
    val iFs = cab.indices.filter { it != iP && it != iB && cab[it] !in COL_IGNORAR && t[0][it].isNotBlank() }
    if (iFs.isEmpty()) return falha("Inclua ao menos uma coluna de fator (ex.: Dose N, Cultivar).")
    if (e.del == "PSUB" && iFs.size < 2) return falha("Parcelas subdivididas precisam de 2 ou mais colunas de fator.")

    val erros = mutableListOf<String>()
    val avisos = mutableListOf<String>()
    val ids = mutableSetOf<Int>()
    val brutas = mutableListOf<Parcela>()
    val ocorrencias = mutableMapOf<List<String>, Int>()

    t.drop(1).forEachIndexed { k, row ->
        val n = k + 2
        fun cel(i: Int) = row.getOrElse(i) { "" }
        val id = cel(iP).toIntOrNull()
        if (id == null) { erros += "Linha $n: parcela “${cel(iP)}” não é um número inteiro."; return@forEachIndexed }
        if (!ids.add(id)) { erros += "Linha $n: a parcela $id aparece mais de uma vez."; return@forEachIndexed }
        val niveis = iFs.map { cel(it) }
        if (niveis.any { it.isEmpty() }) { erros += "Linha $n: falta o nível de algum fator."; return@forEachIndexed }
        val b = if (iB >= 0) cel(iB).toIntOrNull() else {
            val r = (ocorrencias[niveis] ?: 0) + 1
            ocorrencias[niveis] = r
            r
        }
        if (b == null) { erros += "Linha $n: bloco “${cel(iB)}” não é um número inteiro."; return@forEachIndexed }
        brutas += Parcela(id, b, null, niveis)
    }
    if (erros.isNotEmpty()) {
        val lista = if (erros.size > 8) erros.take(8) + "… e mais ${erros.size - 8} problema(s)." else erros
        return ResultadoCroqui(null, lista, emptyList())
    }

    // Se as colunas batem com os fatores já cadastrados, usa eles (e inclui níveis novos).
    // Senão, cria os fatores a partir do arquivo.
    val existentes = e.fatores.map { slug(it.nome) }
    val usaExistentes = iFs.size == e.fatores.size && iFs.all { cab[it] in existentes }
    val ordem: List<Int>
    val fatores: List<Fator>
    if (usaExistentes) {
        ordem = e.fatores.map { f -> iFs.indexOfFirst { cab[it] == slug(f.nome) } }
        fatores = e.fatores.mapIndexed { j, f ->
            val novos = brutas.map { it.t[ordem[j]] }.distinct().filter { it !in f.niveis }
            if (novos.isNotEmpty()) avisos += "Níveis novos incluídos em “${f.nome}”: ${novos.joinToString(", ")}."
            f.copy(niveis = f.niveis + novos)
        }
    } else {
        ordem = iFs.indices.toList()
        fatores = iFs.indices.map { j -> Fator(t[0][iFs[j]], brutas.map { it.t[j] }.distinct()) }
        avisos += "Fatores e níveis foram criados a partir do arquivo: " +
            fatores.joinToString("; ") { "${it.nome} (${it.niveis.size} níveis)" } + "."
    }
    val parcelas = brutas.map { p -> p.copy(t = ordem.map { p.t[it] }) }

    val contagem = parcelas.groupingBy { it.t }.eachCount()
    if (contagem.values.distinct().size > 1) avisos += "Atenção: nem todos os tratamentos aparecem o mesmo número de vezes."
    val esperados = cart(fatores).size
    if (contagem.size < esperados) avisos += "Atenção: ${esperados - contagem.size} combinação(ões) de níveis não aparecem no croqui."

    val novo = fixarCroqui(e.copy(fatores = fatores, plots = parcelas, valores = emptyMap(), obs = emptyMap(), sample = false))
    return ResultadoCroqui(novo, emptyList(), avisos)
}

/** Planilha para preencher: o croqui atual, ou um exemplo com os fatores cadastrados. */
fun modeloCroqui(e: Experimento): String {
    val bc = if (e.del == "DIC") "rep" else "bloco"
    fun q(s: String) = if (s.contains(';') || s.contains('"')) "\"" + s.replace("\"", "\"\"") + "\"" else s
    val linhas = mutableListOf((listOf("parcela", bc) + e.fatores.map { q(it.nome) }).joinToString(";"))
    if (e.plots.isNotEmpty()) {
        e.plots.forEach { p -> linhas += (listOf(p.id.toString(), p.b.toString()) + p.t.map { q(it) }).joinToString(";") }
    } else {
        cart(e.fatores).forEachIndexed { k, t -> linhas += (listOf((101 + k).toString(), "1") + t.map { q(it) }).joinToString(";") }
    }
    return linhas.joinToString("\n") + "\n"
}
