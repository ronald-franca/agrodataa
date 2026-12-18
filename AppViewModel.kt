package com.agrodata.app

import android.app.Application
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

enum class Aba(val rotulo: String) {
    LISTA("Experimentos"), MONTAR("Montar"), COLETAR("Coletar"), EXPORTAR("Exportar")
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = Repositorio(app.filesDir)

    val exps = mutableStateListOf<Experimento>()
    var curId by mutableStateOf<String?>(null)
    var aba by mutableStateOf(Aba.LISTA)
    var pi by mutableIntStateOf(0)
    var sep by mutableStateOf(",")

    private var job: Job? = null

    init {
        val lista = repo.carregar()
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
            launch(Dispatchers.IO) { repo.salvar(copia) }
        }
    }

    fun salvarAgora() {
        job?.cancel()
        repo.salvar(exps.toList())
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
            gerar(e2).copy(sample = false)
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

    fun setValor(pid: Int, vid: String, v: String) = update { e ->
        val k = pid.toString()
        e.copy(valores = e.valores + (k to ((e.valores[k] ?: emptyMap()) + (vid to v))))
    }

    fun setObs(pid: Int, v: String) = update { e -> e.copy(obs = e.obs + (pid.toString() to v)) }

    fun backupJson(): String = J.encodeToString(Backup.serializer(), Backup(1, exps.toList()))

    /** Devolve quantos experimentos entraram, ou -1 se o arquivo não for um backup. */
    fun importar(txt: String): Int = try {
        val b = J.decodeFromString(Backup.serializer(), txt)
        b.exps.forEach { x ->
            val i = exps.indexOfFirst { it.id == x.id }
            if (i >= 0) exps[i] = x else exps.add(x)
        }
        if (curId == null) curId = exps.firstOrNull()?.id
        agendar()
        b.exps.size
    } catch (e: Exception) {
        -1
    }

    override fun onCleared() {
        salvarAgora()
    }
}
