package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entité permettant à l'utilisateur de prédéfinir des spécifications techniques (ex: Matériaux = Métal, Plastique).
 */
@Entity(tableName = "predefined_specs")
data class PredefinedSpec(
    @PrimaryKey
    val specName: String, // ex: "Matériaux"
    val allowedValues: String // Valeurs séparées par des virgules, ex: "Métal, Plastique, Bois"
)
