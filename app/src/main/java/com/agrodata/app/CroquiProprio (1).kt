package com.agrodata.app

/*
 * Croqui desenhado à mão: o campo é uma grade de células (uma linha por bloco).
 * Cada célula recebe um tratamento; duas células podem trocar de lugar.
 * Uma célula vazia tem a lista de níveis (t) vazia.
 * O "id" da parcela é só interno (liga a célula aos valores coletados) e não aparece para o usuário.
 */

fun Parcela.vazia() = t.isEmpty()

fun rotuloTrat(t: List<String>) = if (t.isEmpty()) "+" else t.joinToString(" · ")

/** Croqui organizado em linhas x colunas (a lista de parcelas segue a grade, linha por linha). */
fun emGrade(e: Experimento) = e.linhas > 0 && e.colunas > 0

/** Linha e coluna de uma parcela na grade (começando em 1), ou null fora do modo grade. */
fun posicao(e: Experimento, p: Parcela): Pair<Int, Int>? {
    if (!emGrade(e)) return null
    val i = e.plots.indexOfFirst { it.id == p.id }
    if (i < 0) return null
    return (i / e.colunas + 1) to (i % e.colunas + 1)
}

private fun blocoDaPosicao(e: Experimento, i: Int): Int =
    if (e.blocos == "coluna") i % e.colunas + 1 else i / e.colunas + 1

/** Organiza o croqui em linhas x colunas, mantendo os tratamentos já colocados (na ordem). */
fun aplicarGrade(e: Experimento, linhas: Int, colunas: Int, blocos: String): Experimento {
    val n = linhas * colunas
    var prox = e.plots.maxOfOrNull { it.id } ?: 0
    val celulas = (0 until n).map { i -> e.plots.getOrNull(i) ?: Parcela(++prox, 1, null, emptyList()) }
    val fora = e.plots.drop(n).map { it.id.toString() }.toSet()
    return fixarCroqui(
        e.copy(
            linhas = linhas, colunas = colunas, blocos = blocos, plots = celulas,
            valores = e.valores - fora, obs = e.obs - fora,
        )
    )
}

/** Volta para o formato "por blocos" (uma ou mais linhas por bloco). */
fun porBlocos(e: Experimento): Experimento =
    fixarCroqui(e.copy(linhas = 0, colunas = 0, plots = if (e.del == "DIC") e.plots else e.plots.sortedBy { it.b }))

/** Quantas parcelas da grade seriam perdidas (com tratamento) ao reduzir para linhas x colunas. */
fun perdidasAoReduzir(e: Experimento, linhas: Int, colunas: Int): Int =
    e.plots.drop(linhas * colunas).count { !it.vazia() }

/** Sorteio dentro da grade: sorteia os tratamentos em cada bloco (ou na área toda, em DIC). */
fun sortearGrade(e: Experimento): Experimento {
    val base = aplicarGrade(e.copy(valores = emptyMap(), obs = emptyMap()), e.linhas, e.colunas, e.blocos)
    val trats = cart(e.fatores)
    if (trats.isEmpty()) return base
    val r = Mulberry(e.seed)
    val novo = base.plots.toMutableList()
    val grupos: List<List<Int>> =
        if (e.del == "DIC") listOf(novo.indices.toList()) else novo.indices.groupBy { novo[it].b }.values.toList()
    grupos.forEach { idx ->
        val lista = List(idx.size) { trats[it % trats.size] }.embaralhar(r)
        idx.forEachIndexed { k, i -> novo[i] = novo[i].copy(t = lista[k]) }
    }
    return fixarCroqui(base.copy(plots = novo)).copy(origem = "sorteio")
}

/** Define à mão o bloco de uma parcela (modo grade com blocos "escolher em cada parcela"). */
fun definirBloco(e: Experimento, id: Int, b: Int): Experimento =
    fixarCroqui(e.copy(plots = e.plots.map { if (it.id == id) it.copy(b = b) else it }))

/** Grupos do croqui na ordem do campo: (bloco, células). Em DIC é uma área só. */
fun gruposCroqui(e: Experimento): List<Pair<Int, List<Parcela>>> =
    if (e.del == "DIC") listOf(0 to e.plots) else e.plots.groupBy { it.b }.toList()

/** Quantas células por linha na grade. */
fun colunasCroqui(e: Experimento): Int {
    if (e.colunas > 0) return e.colunas
    val n = if (e.del == "DIC") cart(e.fatores).size else (gruposCroqui(e).firstOrNull()?.second?.size ?: 1)
    return n.coerceIn(1, 12)
}

/** Parcela principal (parcelas subdivididas): ordem do 1º fator dentro do bloco. */
fun recalcularPP(del: String, ps: List<Parcela>): List<Parcela> {
    if (del != "PSUB") return ps.map { it.copy(pp = null) }
    val mapa = mutableMapOf<Int, MutableList<String>>()
    return ps.map { p ->
        if (p.vazia()) p.copy(pp = null) else {
            val l = mapa.getOrPut(p.b) { mutableListOf() }
            val m = p.t.first()
            if (m !in l) l += m
            p.copy(pp = l.indexOf(m) + 1)
        }
    }
}

/** Depois de mexer no croqui: em DIC numera as repetições de cada tratamento; acerta a parcela principal. */
fun fixarCroqui(e: Experimento): Experimento {
    var ps = e.plots
    if (emGrade(e) && e.del != "DIC" && e.blocos != "mao") {
        ps = ps.mapIndexed { i, p -> p.copy(b = blocoDaPosicao(e, i)) }
    }
    if (e.del == "DIC") {
        val cont = mutableMapOf<List<String>, Int>()
        ps = ps.map { p ->
            if (p.vazia()) p.copy(b = 0) else {
                val r = (cont[p.t] ?: 0) + 1
                cont[p.t] = r
                p.copy(b = r)
            }
        }
    }
    var ex = e.copy(plots = recalcularPP(e.del, ps), origem = "proprio")
    if (emGrade(e) && e.del != "DIC") ex = ex.copy(reps = ps.map { it.b }.distinct().size.coerceAtLeast(1))
    return ex.copy(sig = assinatura(ex))
}

/** Croqui com todas as células vazias, para preencher à mão. */
fun croquiVazio(e: Experimento): Experimento {
    if (emGrade(e)) {
        return aplicarGrade(
            e.copy(plots = emptyList(), valores = emptyMap(), obs = emptyMap(), sample = false),
            e.linhas, e.colunas, e.blocos,
        )
    }
    val n = cart(e.fatores).size.coerceAtLeast(1)
    val mult = if (n > 99) 1000 else 100
    val ps = mutableListOf<Parcela>()
    if (e.del == "DIC") {
        for (k in 1..(n * e.reps.coerceAtLeast(1))) ps.add(Parcela(k, 0, null, emptyList()))
    } else {
        for (b in 1..e.reps.coerceAtLeast(1)) for (k in 1..n) ps.add(Parcela(b * mult + k, b, null, emptyList()))
    }
    val ex = e.copy(plots = ps, valores = emptyMap(), obs = emptyMap(), sample = false, origem = "proprio")
    return ex.copy(sig = assinatura(ex))
}

/** Troca os tratamentos de duas células (os valores já coletados ficam na posição do campo). */
fun trocarCelulas(e: Experimento, a: Int, b: Int): Experimento {
    val pa = e.plots.firstOrNull { it.id == a } ?: return e
    val pb = e.plots.firstOrNull { it.id == b } ?: return e
    return fixarCroqui(e.copy(plots = e.plots.map {
        when (it.id) {
            a -> it.copy(t = pb.t)
            b -> it.copy(t = pa.t)
            else -> it
        }
    }))
}

/** Coloca um tratamento numa célula. Em blocos, se o tratamento já estava em outra célula do bloco, as duas trocam. */
fun preencherCelula(e: Experimento, id: Int, t: List<String>): Experimento {
    val alvo = e.plots.firstOrNull { it.id == id } ?: return e
    val outra = if (e.del == "DIC") null else e.plots.firstOrNull { it.id != id && it.b == alvo.b && it.t == t }
    return fixarCroqui(e.copy(plots = e.plots.map {
        when {
            it.id == id -> it.copy(t = t)
            outra != null && it.id == outra.id -> it.copy(t = alvo.t)
            else -> it
        }
    }))
}

fun esvaziarCelula(e: Experimento, id: Int): Experimento =
    fixarCroqui(e.copy(plots = e.plots.map { if (it.id == id) it.copy(t = emptyList()) else it }))

fun removerCelula(e: Experimento, id: Int): Experimento {
    val k = id.toString()
    return fixarCroqui(e.copy(plots = e.plots.filter { it.id != id }, valores = e.valores - k, obs = e.obs - k))
}

/** Acrescenta uma célula vazia no fim do bloco indicado (em DIC, no fim da área). */
fun adicionarCelula(e: Experimento, bloco: Int): Experimento {
    val novoId = (e.plots.maxOfOrNull { it.id } ?: 0) + 1
    val b = if (e.del == "DIC") 0 else bloco
    val ultimo = if (e.del == "DIC") e.plots.size - 1 else e.plots.indexOfLast { it.b == bloco }
    val l = e.plots.toMutableList()
    l.add(if (ultimo < 0) l.size else ultimo + 1, Parcela(novoId, b, null, emptyList()))
    return fixarCroqui(e.copy(plots = l))
}

/** O que falta ou está estranho no croqui (lista vazia = croqui completo). */
fun pendencias(e: Experimento): List<String> {
    if (e.plots.isEmpty()) return emptyList()
    val p = mutableListOf<String>()
    val vazias = e.plots.count { it.vazia() }
    if (vazias > 0) p += "Faltam $vazias parcela(s) para preencher."
    val trats = cart(e.fatores)
    if (e.plots.any { !it.vazia() && it.t !in trats }) p += "Há parcelas com tratamentos que não existem mais. Toque nelas para trocar."
    if (e.del == "DIC") {
        val cont = e.plots.filter { !it.vazia() }.groupingBy { it.t }.eachCount()
        trats.forEach { t ->
            val c = cont[t] ?: 0
            if (c != e.reps && vazias == 0) p += "“${rotuloTrat(t)}” aparece $c vez(es); o esperado é ${e.reps}."
        }
    } else {
        gruposCroqui(e).forEach { (b, ps) ->
            val cont = ps.filter { !it.vazia() }.groupingBy { it.t }.eachCount()
            cont.filter { it.value > 1 }.forEach { (t, c) -> p += "Bloco $b: “${rotuloTrat(t)}” aparece $c vezes." }
            if (ps.none { it.vazia() }) trats.filter { it !in cont }.forEach { t -> p += "Bloco $b: falta “${rotuloTrat(t)}”." }
        }
    }
    return if (p.size > 6) p.take(6) + "… e mais ${p.size - 6}." else p
}
