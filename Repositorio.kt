package com.agrodata.app

import java.io.File

/** Guarda todos os experimentos num arquivo JSON dentro do app (funciona 100% offline). */
class Repositorio(private val dir: File) {
    private val arq = File(dir, "agrodata.json")

    @Synchronized
    fun carregar(): List<Experimento> {
        if (!arq.exists()) return emptyList()
        return try {
            J.decodeFromString(Backup.serializer(), arq.readText()).exps
        } catch (e: Exception) {
            // nunca sobrescreve um arquivo que não conseguiu ler
            arq.copyTo(File(dir, "agrodata-ilegivel-${System.currentTimeMillis()}.json"), overwrite = true)
            emptyList()
        }
    }

    @Synchronized
    fun salvar(exps: List<Experimento>) {
        try {
            val tmp = File(dir, "agrodata.json.tmp")
            tmp.writeText(J.encodeToString(Backup.serializer(), Backup(1, exps)))
            if (!tmp.renameTo(arq)) {
                arq.writeText(tmp.readText())
                tmp.delete()
            }
        } catch (_: Exception) {
        }
    }
}
