package com.agrodata.app

import android.content.Context
import android.net.Uri

/*
 * Backup automático na nuvem sem login dentro do app:
 * o usuário escolhe UMA VEZ um arquivo no Google Drive ou no OneDrive
 * (pelo seletor de arquivos do Android) e o AgroData passa a regravar
 * esse arquivo sempre que os dados mudam.
 */

/** Regrava o arquivo de backup. Tenta "wt" (apaga o conteúdo antes) e, se o provedor não aceitar, "w". */
fun escreverBackup(ctx: Context, uri: Uri, texto: String): Boolean {
    val bytes = texto.toByteArray(Charsets.UTF_8)
    for (modo in listOf("wt", "w")) {
        try {
            val out = ctx.contentResolver.openOutputStream(uri, modo) ?: continue
            out.use { it.write(bytes) }
            return true
        } catch (e: Exception) {
            // tenta o próximo modo
        }
    }
    return false
}
