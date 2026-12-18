package com.agrodata.app

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.text.Normalizer

/** Nome de coluna amigável para o R: sem acento, minúsculo, com _. */
fun slug(s: String): String {
    var x = Normalizer.normalize(s, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
        .lowercase()
        .replace(Regex("[^a-z0-9]+"), "_")
        .trim('_')
    if (x.isEmpty()) x = "x"
    if (x[0].isDigit()) x = "x$x"
    return x
}

data class Colunas(val bloco: String, val fatores: List<String>, val vars: List<String>)

fun colunas(e: Experimento): Colunas {
    val usadas = mutableSetOf("parcela", "bloco", "rep", "obs", "linha", "coluna", "data_plantio")
    val fc = e.fatores.map { slug(it.nome) }
    usadas.addAll(fc)
    val vc = e.vars.map { v ->
        val base = slug(v.nome) + (if (v.un.isNotBlank()) "_" + slug(v.un) else "")
        var c = base
        var k = 2
        while (c in usadas) c = base + "_" + k++
        usadas.add(c)
        c
    }
    return Colunas(if (e.del == "DIC") "rep" else "bloco", fc, vc)
}

private val PRECISA_ASPAS = Regex("[\",;\\n\\r]")
private fun aspas(s: String) = if (PRECISA_ASPAS.containsMatchIn(s)) "\"" + s.replace("\"", "\"\"") + "\"" else s

fun gerarCsv(e: Experimento, sep: String): String {
    val c = colunas(e)
    val dec = if (sep == ";") "," else "."
    fun num(s0: String?): String {
        val s = s0?.trim().orEmpty()
        if (s.isEmpty()) return "NA"
        return if (numeroValido(s)) s.replaceFirst(',', '.').replace(".", dec) else aspas(s)
    }
    val sb = StringBuilder()
    val grade = emGrade(e)
    val pos = if (grade) listOf("linha", "coluna") else emptyList()
    val temDatas = e.vars.any { it.tipo == "data" }
    val colPlantio = if (temDatas) listOf("data_plantio") else emptyList()
    sb.append((listOf(c.bloco) + pos + colPlantio + c.fatores + c.vars + "obs").joinToString(sep)).append('\n')
    e.plots.forEachIndexed { i, p ->
        if (p.t.isEmpty()) return@forEachIndexed
        val m = e.valores[p.id.toString()]
        val lc = if (grade) listOf((i / e.colunas + 1).toString(), (i % e.colunas + 1).toString()) else emptyList()
        val plantio = plantioDe(e, p)
        val lp = if (temDatas) listOf(plantio.ifBlank { "NA" }) else emptyList()
        val linha = listOf(p.b.toString()) + lc + lp +
            p.t.map { aspas(it) } +
            e.vars.map { v ->
                val bruto = m?.get(v.id)
                if (v.tipo == "data") (if (bruto.isNullOrBlank()) null else diasApos(plantio, bruto))?.toString() ?: "NA"
                else num(bruto)
            } +
            aspas(e.obs[p.id.toString()].orEmpty())
        sb.append(linha.joinToString(sep)).append('\n')
    }
    return sb.toString()
}

fun gerarScriptR(e: Experimento, sep: String, arquivo: String): String {
    val c = colunas(e)
    val fc = c.fatores
    val nf = fc.size
    if (nf == 0) return "# Defina os fatores do experimento.\n"
    val l = mutableListOf<String>()
    l += "# ${e.nome}${if (e.local.isNotBlank()) " — " + e.local else ""} (${e.data})"
    l += "# Delineamento: ${NOME_DEL[e.del]}, ${e.reps} ${unidadeRep(e.del)}; semente do croqui ${e.seed}"
    l += "# Fatores: " + e.fatores.mapIndexed { i, f -> "${fc[i]} = ${f.nome} [${f.niveis.joinToString(", ")}]" }.joinToString("; ")
    l += "# Variáveis: " + e.vars.mapIndexed { i, v -> "${c.vars[i]} = ${v.nome}" + (if (v.un.isNotBlank()) " (${v.un})" else "") }.joinToString("; ")
    l += ""
    l += "dados <- " + (if (sep == ";") "read.csv2" else "read.csv") + "(\"$arquivo\", fileEncoding = \"UTF-8\")"
    (listOf(c.bloco) + fc).forEach { l += "dados\$$it <- factor(dados\$$it)" }
    l += "str(dados)"
    l += ""
    l += "respostas <- c(" + c.vars.joinToString(", ") { "\"$it\"" } + ")"

    val trat = fc.joinToString(" * ")
    val rhs = when (e.del) {
        "DIC" -> trat
        "DBC" -> "bloco + $trat"
        else -> "bloco + $trat + Error(bloco/${fc[0]})"
    }
    l += ""
    l += "# ANOVA com aov()"
    l += "for (v in respostas) {"
    l += "  cat(\"\\n=====\", v, \"=====\\n\")"
    l += "  m <- aov(as.formula(paste(v, \"~ $rhs\")), data = dados)"
    l += "  print(summary(m))"
    l += "}"

    val fn = e.fatores.joinToString(", ") { "\"" + it.nome.replace("\"", "\\\"") + "\"" }
    val ed: String? = when {
        e.del == "DIC" && nf == 1 -> "dic(${fc[0]}, dados[[v]])"
        e.del == "DBC" && nf == 1 -> "dbc(${fc[0]}, bloco, dados[[v]])"
        e.del == "DIC" && nf == 2 -> "fat2.dic(${fc[0]}, ${fc[1]}, dados[[v]], fac.names = c($fn))"
        e.del == "DBC" && nf == 2 -> "fat2.dbc(${fc[0]}, ${fc[1]}, bloco, dados[[v]], fac.names = c($fn))"
        e.del == "DIC" && nf == 3 -> "fat3.dic(${fc.joinToString(", ")}, dados[[v]], fac.names = c($fn))"
        e.del == "DBC" && nf == 3 -> "fat3.dbc(${fc.joinToString(", ")}, bloco, dados[[v]], fac.names = c($fn))"
        e.del == "PSUB" && nf == 2 -> "psub2.dbc(${fc[0]}, ${fc[1]}, bloco, dados[[v]], fac.names = c($fn))"
        else -> null
    }
    if (ed != null) {
        l += ""
        l += "# Alternativa com ExpDes.pt (testes de médias e regressão)"
        l += "# install.packages(\"ExpDes.pt\")"
        l += "library(ExpDes.pt)"
        l += "for (v in respostas) {"
        l += "  cat(\"\\n=====\", v, \"=====\\n\")"
        l += "  with(dados, $ed)"
        l += "}"
    }
    return l.joinToString("\n") + "\n"
}

fun aviso(ctx: Context, msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()

fun escreverUri(ctx: Context, uri: Uri, texto: String): Boolean = try {
    ctx.contentResolver.openOutputStream(uri)?.use { it.write(texto.toByteArray(Charsets.UTF_8)) }
    true
} catch (e: Exception) {
    false
}

/** Lê texto em UTF-8; se não for (CSV salvo pelo Excel no Windows), lê como Windows-1252. */
fun lerUri(ctx: Context, uri: Uri): String? = try {
    val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
    if (bytes == null) null else try {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes)).toString()
    } catch (e: CharacterCodingException) {
        String(bytes, Charset.forName("windows-1252"))
    }
} catch (e: Exception) {
    null
}

/** Grava os arquivos no cache e abre o menu de compartilhar do Android. */
fun compartilhar(ctx: Context, arquivos: List<Pair<String, String>>, titulo: String) {
    try {
        val dir = File(ctx.cacheDir, "export").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val uris = ArrayList<Uri>()
        arquivos.forEach { (nome, texto) ->
            val f = File(dir, nome)
            f.writeText(texto, Charsets.UTF_8)
            uris.add(FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f))
        }
        val intent = Intent(if (uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE).apply {
            type = "text/*"
            if (uris.size == 1) putExtra(Intent.EXTRA_STREAM, uris[0])
            else putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            val clip = ClipData.newRawUri(arquivos[0].first, uris[0])
            uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
            clipData = clip
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(intent, titulo))
    } catch (e: Exception) {
        aviso(ctx, "Não foi possível compartilhar.")
    }
}
