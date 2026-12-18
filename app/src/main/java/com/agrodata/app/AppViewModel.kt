package com.agrodata.app

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Aba(val rotulo: String) {
    LISTA("Experimentos"), MONTAR("Montar"), COLETAR("Coletar"), EXPORTAR("Exportar"), CRUZAMENTOS("Cruzamentos")
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = Repositorio(app.filesDir)

    val exps = mutableStateListOf<Experimento>()
    var curId by mutableStateOf<String?>(null)
    var aba by mutableStateOf(Aba.LISTA)
    var pi by mutableIntStateOf(0)
    var sep by mutableStateOf(",")

    // ---- controle de cruzamentos ----
    val progs = mutableStateListOf<Programa>()
    var progId by mutableStateOf<String?>(null)

    private var job: Job? = null

    // ---- backup automático na nuvem (Google Drive / OneDrive pelo seletor do Android) ----
    private val prefs = app.getSharedPreferences("agrodata", Context.MODE_PRIVATE)
    var nuvemUri by mutableStateOf<String?>(prefs.getString("nuvem_uri", null))
    var nuvemUltimo by mutableStateOf(prefs.getLong("nuvem_ultimo", 0L))
    var nuvemErro by mutableStateOf(false)
    private var jobNuvem: Job? = null

    init {
        val dados = repo.carregar()
        val lista = dados.exps
        progs.addAll(dados.progs)
        if (lista.isEmpty()) {
            val ex = gerar(novoExperimento(exemplo = true))
            exps.add(ex)
            curId = ex.id
            salvarAgora()
        } else {
            exps.addAll(lista)
            curId = lista.first().id
        }
    }

    val cur: Experimento? get() = exps.firstOrNull { it.id == curId }

    fun update(f: (Experimento) -> Experimento) {
        val i = exps.indexOfFirst { it.id == curId }
        if (i < 0) return
        exps[i] = f(exps[i]).copy(upd = System.currentTimeMillis())
        agendar()
    }

    private fun agendar() {
        job?.cancel()
        job = viewModelScope.launch {
            delay(400)
            val copia = exps.toList()
            val copiaProgs = progs.toList()
            launch(Dispatchers.IO) { repo.salvar(copia, copiaProgs) }
        }
        agendarNuvem()
    }

    fun salvarAgora() {
        job?.cancel()
        repo.salvar(exps.toList(), progs.toList())
        if (jobNuvem?.isActive == true) {
            jobNuvem?.cancel()
            backupNuvemAgora()
        }
    }

    private fun agendarNuvem() {
        if (nuvemUri == null) return
        jobNuvem?.cancel()
        jobNuvem = viewModelScope.launch {
            delay(5000)
            backupNuvemAgora()
        }
    }

    fun ativarNuvem(uri: Uri) {
        val app = getApplication<Application>()
        try {
            app.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        } catch (_: Exception) {
        }
        nuvemUri = uri.toString()
        prefs.edit().putString("nuvem_uri", nuvemUri).apply()
        backupNuvemAgora()
    }

    fun desativarNuvem() {
        val u = nuvemUri ?: return
        try {
            getApplication<Application>().contentResolver.releasePersistableUriPermission(
                Uri.parse(u), Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        } catch (_: Exception) {
        }
        jobNuvem?.cancel()
        nuvemUri = null
        nuvemErro = false
        prefs.edit().remove("nuvem_uri").apply()
    }

    fun backupNuvemAgora() {
        val u = nuvemUri ?: return
        val texto = backupJson()
        val app = getApplication<Application>()
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { escreverBackup(app, Uri.parse(u), texto) }
            nuvemErro = !ok
            if (ok) {
                nuvemUltimo = System.currentTimeMillis()
                prefs.edit().putLong("nuvem_ultimo", nuvemUltimo).apply()
            }
        }
    }

    /** Lê o backup da nuvem e junta com o que está no celular. Devolve quantos entraram, ou -1. */
    fun restaurarNuvem(): Int {
        val u = nuvemUri ?: return -1
        val txt = lerUri(getApplication<Application>(), Uri.parse(u)) ?: return -1
        return importar(txt)
    }

    fun abrir(id: String) {
        curId = id
        pi = 0
        aba = if (cur?.plots?.isNotEmpty() == true) Aba.COLETAR else Aba.MONTAR
    }

    fun novo() {
        val n = novoExperimento()
        exps.add(n)
        curId = n.id
        pi = 0
        aba = Aba.MONTAR
        agendar()
    }

    fun duplicar(id: String) {
        val o = exps.firstOrNull { it.id == id } ?: return
        exps.add(
            o.copy(
                id = novoId(), nome = o.nome + " (cópia)", valores = emptyMap(), obs = emptyMap(),
                sample = false, upd = System.currentTimeMillis(),
            )
        )
        agendar()
    }

    fun excluir(id: String) {
        val i = exps.indexOfFirst { it.id == id }
        if (i >= 0) exps.removeAt(i)
        if (curId == id) curId = exps.firstOrNull()?.id
        agendar()
    }

    fun gerarCroqui() {
        update { e ->
            val e2 = if (e.plots.isNotEmpty() && e.sig == assinatura(e)) e.copy(seed = novaSemente()) else e
            (if (emGrade(e2)) sortearGrade(e2) else gerar(e2)).copy(sample = false)
        }
        pi = 0
    }

    /** Troca o croqui inteiro (importado de planilha). */
    fun aplicarCroqui(novo: Experimento) {
        update { novo }
        pi = 0
    }

    /** Cria ou altera uma parcela à mão. Devolve uma mensagem de erro, ou null se deu certo. */
    fun salvarParcela(antigo: Int?, p: Parcela): String? {
        val e = cur ?: return null
        if (e.plots.any { it.id == p.id && it.id != antigo }) return "Já existe a parcela ${p.id}."
        update { ex ->
            val lista = if (antigo == null) ex.plots + p else ex.plots.map { if (it.id == antigo) p else it }
            var v = ex.valores
            var o = ex.obs
            if (antigo != null && antigo != p.id) {
                val a = antigo.toString()
                val n = p.id.toString()
                v[a]?.let { v = v - a + (n to it) }
                o[a]?.let { o = o - a + (n to it) }
            }
            fixarCroqui(ex.copy(plots = lista, valores = v, obs = o))
        }
        return null
    }

    fun excluirParcela(id: Int) {
        update { ex ->
            val k = id.toString()
            fixarCroqui(ex.copy(plots = ex.plots.filter { it.id != id }, valores = ex.valores - k, obs = ex.obs - k))
        }
        val n = cur?.plots?.size ?: 0
        if (pi >= n) pi = maxOf(0, n - 1)
    }

    /** Replantio: data de plantio própria de uma parcela (null = volta para a data geral). */
    fun setPlantioParcela(pid: Int, data: String?) = update { e ->
        val k = pid.toString()
        e.copy(plantioParcela = if (data == null) e.plantioParcela - k else e.plantioParcela + (k to data))
    }

    // ---- cruzamentos ----
    val prog: Programa? get() = progs.firstOrNull { it.id == progId }

    fun updateProg(f: (Programa) -> Programa) {
        val i = progs.indexOfFirst { it.id == progId }
        if (i < 0) return
        progs[i] = f(progs[i]).copy(upd = System.currentTimeMillis())
        agendar()
    }

    fun adicionarPrograma(p: Programa) {
        progs.add(p)
        progId = p.id
        agendar()
    }

    fun excluirPrograma(id: String) {
        val i = progs.indexOfFirst { it.id == id }
        if (i >= 0) progs.removeAt(i)
        if (progId == id) progId = null
        agendar()
    }

    /** Cria ou altera uma polinização de um cruzamento. */
    fun salvarPolinizacao(cruzId: String, r: Polinizacao) = updateProg { p ->
        p.copy(cruz = p.cruz.map { c ->
            if (c.id != cruzId) c
            else if (c.regs.any { it.id == r.id }) c.copy(regs = c.regs.map { if (it.id == r.id) r else it })
            else c.copy(regs = c.regs + r)
        })
    }

    fun excluirPolinizacao(cruzId: String, regId: String) = updateProg { p ->
        p.copy(cruz = p.cruz.map { c -> if (c.id == cruzId) c.copy(regs = c.regs.filter { it.id != regId }) else c })
    }

    /** Último responsável usado no programa, para já vir preenchido. */
    fun ultimoResponsavel(): String =
        prog?.cruz?.flatMap { it.regs }?.lastOrNull { it.responsavel.isNotBlank() }?.responsavel.orEmpty()

    fun setValor(pid: Int, vid: String, v: String) = update { e ->
        val k = pid.toString()
        e.copy(valores = e.valores + (k to ((e.valores[k] ?: emptyMap()) + (vid to v))))
    }

    fun setObs(pid: Int, v: String) = update { e -> e.copy(obs = e.obs + (pid.toString() to v)) }

    fun backupJson(): String = J.encodeToString(Backup.serializer(), Backup(1, exps.toList(), progs.toList()))

    /** Devolve quantos experimentos entraram, ou -1 se o arquivo não for um backup. */
    fun importar(txt: String): Int = try {
        val b = J.decodeFromString(Backup.serializer(), txt)
        b.exps.forEach { x ->
            val i = exps.indexOfFirst { it.id == x.id }
            if (i >= 0) exps[i] = x else exps.add(x)
        }
        b.progs.forEach { x ->
            val i = progs.indexOfFirst { it.id == x.id }
            if (i >= 0) progs[i] = x else progs.add(x)
        }
        if (curId == null) curId = exps.firstOrNull()?.id
        agendar()
        b.exps.size + b.progs.size
    } catch (e: Exception) {
        -1
    }

    override fun onCleared() {
        salvarAgora()
    }
}
