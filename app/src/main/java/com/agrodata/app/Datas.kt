package com.agrodata.app

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** Data de plantio de uma parcela: a própria (replantio) ou a geral do experimento. */
fun plantioDe(e: Experimento, p: Parcela): String = e.plantioParcela[p.id.toString()] ?: e.plantio

/** Dias entre o plantio e a data do evento, ou null se faltar alguma das datas. */
fun diasApos(plantio: String, data: String): Long? = try {
    ChronoUnit.DAYS.between(LocalDate.parse(plantio), LocalDate.parse(data))
} catch (e: Exception) {
    null
}

/** AAAA-MM-DD -> DD/MM/AAAA. */
fun dataBr(iso: String): String = try {
    val d = LocalDate.parse(iso)
    "%02d/%02d/%04d".format(d.dayOfMonth, d.monthValue, d.year)
} catch (e: Exception) {
    iso
}

fun hoje(): String = LocalDate.now().toString()

fun agora(): String {
    val t = LocalTime.now()
    return "%02d:%02d".format(t.hour, t.minute)
}

/** Abre o calendário do Android. */
fun escolherData(ctx: Context, atual: String, onData: (String) -> Unit) {
    val d = try { LocalDate.parse(atual) } catch (e: Exception) { LocalDate.now() }
    DatePickerDialog(
        ctx,
        { _, ano, mes, dia -> onData(LocalDate.of(ano, mes + 1, dia).toString()) },
        d.year, d.monthValue - 1, d.dayOfMonth,
    ).show()
}

/** Abre o relógio do Android (24 h). */
fun escolherHora(ctx: Context, atual: String, onHora: (String) -> Unit) {
    val partes = atual.split(":")
    val h = partes.getOrNull(0)?.toIntOrNull() ?: LocalTime.now().hour
    val m = partes.getOrNull(1)?.toIntOrNull() ?: LocalTime.now().minute
    TimePickerDialog(ctx, { _, hh, mm -> onHora("%02d:%02d".format(hh, mm)) }, h, m, true).show()
}
