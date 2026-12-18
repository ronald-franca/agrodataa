package com.agrodata.app

import java.io.File

/** Guarda experimentos e programas de cruzamento num arquivo JSON dentro do app (funciona 100% offline). */
class Repositorio(private val dir: File) {
    private val arq = File(dir, "agrodata.json")

    @Synchronized
    fun carregar(): Backup {
        if (!arq.exists()) return Backup()
        return try {
            J.decodeFromString(Backup.serializer(), arq.readText())
        } catch (e: Exception) {
            // nunca sobrescreve um arquivo que não conseguiu ler
            arq.copyTo(File(dir, "agrodata-ilegivel-${System.currentTimeMillis()}.json"), overwrite = true)
            Backup()
        }
    }

    @Synchronized
    fun salvar(exps: List<Experimento>, progs: List<Programa>) {
        try {
            val tmp = File(dir, "agrodata.json.tmp")
            tmp.writeText(J.encodeToString(Backup.serializer(), Backup(1, exps, progs)))
            if (!tmp.renameTo(arq)) {
                arq.writeText(tmp.readText())
                tmp.delete()
            }
        } catch (_: Exception) {
        }
    }
}
