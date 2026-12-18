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
)

@Serializable
data class Backup(
    val cadcampo: Int = 1,
    val exps: List<Experimento> = emptyList(),
)

val J = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    coerceInputValues = true
}
