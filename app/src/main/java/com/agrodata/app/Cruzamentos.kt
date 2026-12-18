package com.agrodata.app

/*
 * Controle de cruzamentos (ex.: dialelo circulante).
 * Cada cruzamento guarda mãe e pai (um parental ou outro cruzamento) e a lista de polinizações,
 * com os mesmos campos da ficha de controle: data, horário, código, vagens, sementes,
 * responsável, planta, nó, data da colheita e observações.
 */

fun Programa.cruzamento(key: String): Cruzamento? = cruz.firstOrNull { it.id == key }

fun nomeCiclo(ciclo: Int) = if (ciclo < 0) "Parentais" else "C$ciclo"

/** Genealogia escrita como no esquema: (01×06), [(01×06) × (10×14)], {...}. */
fun nomeMaterial(prog: Programa, key: String, topo: Boolean = true): String {
    val c = prog.cruzamento(key) ?: return key
    val sep = if (c.ciclo == 0) "×" else " × "
    val s = nomeMaterial(prog, c.mae, false) + sep + nomeMaterial(prog, c.pai, false)
    if (topo) return s
    return when (c.ciclo) {
        0 -> "($s)"
        1 -> "[$s]"
        2 -> "{$s}"
        else -> "<$s>"
    }
}

/** Código curto de um material: o do parental ou o do cruzamento. */
fun codigoMaterial(prog: Programa, key: String): String = prog.cruzamento(key)?.codigo ?: key

private fun inteiro(s: String) = s.trim().toIntOrNull() ?: 0

data class Totais(val polinizacoes: Int, val vagens: Int, val sementes: Int, val colhidas: Int)

fun totais(regs: List<Polinizacao>) = Totais(
    regs.size,
    regs.sumOf { inteiro(it.vagens) },
    regs.sumOf { inteiro(it.sementes) },
    regs.count { it.colheita.isNotBlank() },
)

fun totaisCiclo(prog: Programa, ciclo: Int) = totais(prog.cruz.filter { it.ciclo == ciclo }.flatMap { it.regs })

/** Materiais que podem ser mãe ou pai de um cruzamento do ciclo: parentais (C0) ou cruzamentos do ciclo anterior. */
fun materiaisDoCiclo(prog: Programa, ciclo: Int): List<String> =
    if (ciclo <= 0) prog.parentais else prog.cruz.filter { it.ciclo == ciclo - 1 }.map { it.id }

fun novoCruzamento(prog: Programa, ciclo: Int, mae: String, pai: String): Cruzamento {
    val codigo = if (ciclo == 0) "$mae×$pai" else "C$ciclo-${prog.cruz.count { it.ciclo == ciclo } + 1}"
    return Cruzamento("x_" + novoId(), ciclo, codigo, mae, pai)
}

/**
 * Dialelo circulante com 16 parentais numa grade 4 x 4 (esquema do PDF):
 *  C0: cada parental × o vizinho da direita na mesma linha (circular)
 *  C1: cada híbrido C0 × o híbrido duas posições à frente na mesma linha
 *  C2: cada C1 × o C1 da mesma coluna na linha de baixo (circular)
 *  C3: 16 cruzamentos entre C2 (geram as populações C4 nº 1 a 16)
 */
fun programaDialelo4x4(nome: String, grade: List<List<String>>): Programa {
    val cruz = mutableListOf<Cruzamento>()
    fun add(ciclo: Int, codigo: String, mae: String, pai: String, obs: String = ""): String {
        val c = Cruzamento("x_" + novoId(), ciclo, codigo, mae, pai, obs)
        cruz += c
        return c.id
    }
    val c0 = List(4) { i -> List(4) { j -> add(0, "${grade[i][j]}×${grade[i][(j + 1) % 4]}", grade[i][j], grade[i][(j + 1) % 4]) } }
    val c1 = List(4) { i -> List(4) { j -> add(1, "C1-${i * 4 + j + 1}", c0[i][j], c0[i][(j + 2) % 4]) } }
    val c2 = mutableMapOf<Pair<Int, Int>, String>()
    var n = 0
    for (j in 0..3) for (i in 0..3) {
        n++
        c2[i to j] = add(2, "C2-$n", c1[i][j], c1[(i + 1) % 4][j])
    }
    val t = listOf(0 to 0, 0 to 1, 0 to 2, 0 to 3, 1 to 0, 1 to 1, 1 to 2, 1 to 3)
    val u = listOf(2 to 0, 2 to 1, 2 to 2, 2 to 3, 3 to 0, 3 to 1, 3 to 2, 3 to 3)
    var k = 0
    for (m in 0..7) {
        for (alvo in listOf(u[m], u[(m + 1) % 8])) {
            k++
            add(3, "C3-$k", c2.getValue(t[m]), c2.getValue(alvo), "Gera a população C4 nº $k")
        }
    }
    return Programa(
        id = novoId(), nome = nome, parentais = grade.flatten(), cruz = cruz, ciclos = 4,
        upd = System.currentTimeMillis(),
    )
}

val GRADE_PADRAO = listOf(
    listOf("01", "06", "10", "14"),
    listOf("02", "07", "11", "15"),
    listOf("03", "08", "12", "16"),
    listOf("05", "09", "13", "17"),
)

private fun q(s: String) = if (s.contains(',') || s.contains('"') || s.contains('\n')) "\"" + s.replace("\"", "\"\"") + "\"" else s

/** Uma linha por polinização, pronta para o R ou para o Excel. */
fun csvPolinizacoes(prog: Programa): String {
    val l = mutableListOf("ciclo,cruzamento,genealogia,mae,pai,data,horario,codigo,vagens,sementes,responsavel,planta,no,data_colheita,obs")
    prog.cruz.forEach { c ->
        c.regs.forEach { r ->
            l += listOf(
                nomeCiclo(c.ciclo), c.codigo, nomeMaterial(prog, c.id), codigoMaterial(prog, c.mae), codigoMaterial(prog, c.pai),
                r.data, r.hora, r.codigo, r.vagens, r.sementes, r.responsavel, r.planta, r.no, r.colheita, r.obs,
            ).joinToString(",") { q(it) }
        }
    }
    return l.joinToString("\n") + "\n"
}

/** Uma linha por cruzamento, com os totais. */
fun csvResumoCruzamentos(prog: Programa): String {
    val l = mutableListOf("ciclo,cruzamento,genealogia,mae,pai,polinizacoes,vagens,sementes,colhidas,obs")
    prog.cruz.forEach { c ->
        val t = totais(c.regs)
        l += listOf(
            nomeCiclo(c.ciclo), c.codigo, nomeMaterial(prog, c.id), codigoMaterial(prog, c.mae), codigoMaterial(prog, c.pai),
            t.polinizacoes.toString(), t.vagens.toString(), t.sementes.toString(), t.colhidas.toString(), c.obs,
        ).joinToString(",") { q(it) }
    }
    return l.joinToString("\n") + "\n"
}
