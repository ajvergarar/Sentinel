package com.sanmateo.sentinel.cierre

/**
 * Modelo de dominio del Taller de Cierre (Unidad 3).
 * Representa un evento de Sentinel sin saber si los datos vinieron de JSON o de XML.
 */
data class RegistroDominio(
    val id: Int,
    val nombre: String,
    val severidad: String,
    val estado: String,
    val fecha: String,
    val riesgo: Int
)

/** Métrica de una lectura: tamaño del archivo en bytes y tiempo de lectura + parseo en milisegundos. */
data class Medicion(
    val archivo: String,
    val bytes: Int,
    val ms: Double,
    val leidos: Int,
    val mostrados: Int
)
