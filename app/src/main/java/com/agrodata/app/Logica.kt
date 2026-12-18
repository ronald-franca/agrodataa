package com.agrodata.app

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.LocalDate
import java.util.UUID
import kotlin.math.floor
import kotlin.random.Random

val NOME_DEL = mapOf("DIC" to "DIC", "DBC" to "DBC", "PSUB" to "Parcelas subdivididas")
val DESC_DEL = mapOf(
    "DIC" to "Inteiramente casualizado",
    "DBC" to "Blocos casualizados",
    "PSUB" to "Em blocos (DBC); 1º fator na parcela",
)

fun unidadeRep(del: String) = if (del == "DIC") "repetições" else "blocos"
fun novoId() = UUID.randomUUID().toString().replace("-", "").take(8)
fun novaSemente() = Random.nextLong(1_000_000)

private val NUMERO = Regex("^[-+]?(\\d+\\.?\\d*|\\.\\d+)([eE][-+]?\\d+)?$")
fun numeroValido(s: String) = NUMERO.matches(s.trim().replaceFirst(',', '.'))

/** Gerador mulberry32: o mesmo do protótipo web, então a mesma semente dá o mesmo croqui. */
class Mulberry(seed: Long) {
    private var a: Int = seed.toInt()
    fun next(): Double {
        a += 0x6D2B79F5
        var t = (a xor (a ushr 15)) * (1 or a)
        t = (t + ((t xor (t ushr 7)) * (61 or t))) xor t
        return (t xor (t ushr 14)).toUInt().toDouble() / 4294967296.0
    }
}

fun <T> List<T>.embaralhar(r: Mulberry): List<T> {
    val a = toMutableList()
    for (i in a.size - 1 downTo 1) {
        val j = floor(r.next() * (i + 1)).toInt()
        val tmp = a[i]; a[i] = a[j]; a[j] = tmp
    }
    return a
}

/** Todas as combinações de níveis (tratamentos do fatorial). */
fun cart(fs: List<Fator>): List<List<String>> =
    fs.fold(listOf(emptyList<String>())) { acc, f -> acc.flatMap { a -> f.niveis.map { n -> a + n } } }

/** Resumo do que define o croqui; se mudar, o croqui precisa ser refeito. */
fun assinatura(e: Experimento): String = JsonArray(
    listOf(
        JsonArray(e.fatores.map {
            JsonObject(mapOf("nome" to JsonPrimitive(it.nome), "niveis" to JsonArray(it.niveis.map { n -> JsonPrimitive(n) })))
        }),
        JsonPrimitive(e.del),
        JsonPrimitive(e.reps),
    )
).toString()

fun validar(e: Experimento): List<String> {
    val er = mutableListOf<String>()
    if (e.fatores.isEmpty()) er += "Inclua ao menos um fator."
    e.fatores.forEachIndexed { i, f ->
        if (f.nome.isBlank()) er += "Fator ${i + 1} está sem nome."
        if (f.niveis.size < 2) er += "O fator “${f.nome.ifBlank { (i + 1).toString() }}” precisa de pelo menos 2 níveis."
    }
    val ns = e.fatores.map { slug(it.nome) }
    if (ns.toSet().size < ns.size) er += "Há fatores com nomes iguais."
    if (ns.any { it in listOf("parcela", "bloco", "rep", "obs") }) er += "Não use “parcela”, “bloco”, “rep” ou “obs” como nome de fator."
    if (e.reps < 2) er += "Use pelo menos 2 repetições/blocos."
    if (e.del == "PSUB" && e.fatores.size < 2) er += "Parcelas subdivididas precisam de 2 ou mais fatores."
    if (er.isEmpty() && cart(e.fatores).size * e.reps > 3000) er += "Experimento grande demais (mais de 3000 parcelas)."
    return er
}

fun gerar(e: Experimento): Experimento {
    val r = Mulberry(e.seed)
    val trats = cart(e.fatores)
    val p = mutableListOf<Parcela>()
    val mult = if (trats.size > 99) 1000 else 100
    when (e.del) {
        "DIC" -> {
            val todas = mutableListOf<Pair<Int, List<String>>>()
            for (k in 1..e.reps) trats.forEach { todas.add(k to it) }
            todas.embaralhar(r).forEachIndexed { i, x -> p.add(Parcela(i + 1, x.first, null, x.second)) }
        }
        "DBC" -> for (b in 1..e.reps) {
            trats.embaralhar(r).forEachIndexed { k, t -> p.add(Parcela(b * mult + k + 1, b, null, t)) }
        }
        else -> {
            val sub = cart(e.fatores.drop(1))
            for (b in 1..e.reps) {
                var k = 0
                e.fatores[0].niveis.embaralhar(r).forEachIndexed { j, m ->
                    sub.embaralhar(r).forEach { s ->
                        k++
                        p.add(Parcela(b * mult + k, b, j + 1, listOf(m) + s))
                    }
                }
            }
        }
    }
    return e.copy(plots = p, valores = emptyMap(), obs = emptyMap(), sig = assinatura(e), origem = "sorteio")
}

fun preenchidas(e: Experimento, p: Parcela): Int {
    val m = e.valores[p.id.toString()] ?: return 0
    return e.vars.count { !m[it.id].isNullOrEmpty() }
}

fun progresso(e: Experimento): Float {
    val n = e.plots.size * e.vars.size
    if (n == 0) return 0f
    return e.plots.sumOf { preenchidas(e, it) }.toFloat() / n
}

fun temDados(e: Experimento) = e.valores.values.any { m -> m.values.any { it.isNotEmpty() } }

fun novoExperimento(exemplo: Boolean = false): Experimento {
    val hoje = LocalDate.now().toString()
    val agora = System.currentTimeMillis()
    return if (exemplo) Experimento(
        id = novoId(), nome = "Milho – doses de N × cultivar", local = "Área experimental", data = hoje,
        del = "DBC", reps = 4,
        fatores = listOf(Fator("Dose N", listOf("0", "60", "120", "180")), Fator("Cultivar", listOf("A", "B"))),
        vars = listOf(
            Variavel(novoId(), "Altura de planta", "cm"),
            Variavel(novoId(), "Diâmetro do colmo", "mm"),
            Variavel(novoId(), "Produtividade", "kg/ha"),
        ),
        seed = novaSemente(), upd = agora, sample = true,
    ) else Experimento(
        id = novoId(), nome = "Novo experimento", data = hoje, del = "DBC", reps = 4,
        fatores = listOf(Fator("Tratamento", listOf("T1", "T2", "T3"))),
        vars = listOf(Variavel(novoId(), "Produtividade", "kg/ha")),
        seed = novaSemente(), upd = agora,
    )
}
