package com.agrodata.app

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/*
 * O formato JSON é o mesmo do protótipo web (Caderno de campo),
 * então um backup feito lá pode ser importado aqui e vice-versa.
 */

@Serializable
data class Fator(
    val nome: String = "",
    val niveis: List<String> = emptyList(),
)

@Serializable
data class Variavel(
    val id: String,
    val nome: String = "",
    val un: String = "",
    val tipo: String = "numero", // "numero" ou "data" (data do evento -> dias após o plantio)
)

@Serializable
data class Parcela(
    val id: Int,
    val b: Int,              // bloco ou repetição
    val pp: Int? = null,     // parcela principal (só em parcelas subdivididas)
    val t: List<String>,     // nível de cada fator, na ordem dos fatores
)

@Serializable
data class Experimento(
    val id: String,
    val nome: String = "Novo experimento",
    val local: String = "",
    val data: String = "",
    val del: String = "DBC", // DIC, DBC ou PSUB
    val reps: Int = 4,
    val fatores: List<Fator> = emptyList(),
    val vars: List<Variavel> = emptyList(),
    val plots: List<Parcela> = emptyList(),
    @SerialName("val") val valores: Map<String, Map<String, String>> = emptyMap(), // parcela -> variável -> valor
    val obs: Map<String, String> = emptyMap(),
    val seed: Long = 0,
    val sig: String = "",
    val upd: Long = 0,
    val sample: Boolean = false,
    val origem: String = "sorteio", // "sorteio" ou "proprio" (croqui montado à mão)
    val colunas: Int = 0,           // células por linha na grade do croqui (0 = automático)
    val linhas: Int = 0,            // > 0: croqui em grade de linhas x colunas, igual ao campo
    val blocos: String = "linha",   // na grade: "linha", "coluna" ou "mao" (escolhido em cada parcela)
    val plantio: String = "",       // data do plantio (AAAA-MM-DD), vale para todas as parcelas
    val plantioParcela: Map<String, String> = emptyMap(), // replantio: parcela -> data própria
)

@Serializable
data class Backup(
    val cadcampo: Int = 1,
    val exps: List<Experimento> = emptyList(),
    val progs: List<Programa> = emptyList(),
)

/* ---------------- Controle de cruzamentos ---------------- */

/** Uma polinização (uma linha da ficha de controle). */
@Serializable
data class Polinizacao(
    val id: String,
    val data: String = "",        // AAAA-MM-DD
    val hora: String = "",        // HH:mm
    val codigo: String = "",
    val vagens: String = "",
    val sementes: String = "",
    val responsavel: String = "",
    val planta: String = "",
    val no: String = "",
    val colheita: String = "",    // AAAA-MM-DD
    val obs: String = "",
)

/** Um cruzamento (híbrido). mae/pai = código de um parental ou id de outro cruzamento. */
@Serializable
data class Cruzamento(
    val id: String,
    val ciclo: Int,
    val codigo: String,
    val mae: String,
    val pai: String,
    val obs: String = "",
    val regs: List<Polinizacao> = emptyList(),
)

/** Um programa de cruzamentos (ex.: dialelo circulante). */
@Serializable
data class Programa(
    val id: String,
    val nome: String = "Cruzamentos",
    val parentais: List<String> = emptyList(),
    val cruz: List<Cruzamento> = emptyList(),
    val ciclos: Int = 1,          // quantos ciclos (C0, C1, ...) existem
    val upd: Long = 0,
)

val J = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    coerceInputValues = true
}
