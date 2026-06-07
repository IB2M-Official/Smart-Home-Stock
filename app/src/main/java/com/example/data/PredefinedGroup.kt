package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entité représentant un groupe ou emplacement prédéfini pour faciliter la sélection lors de la création d'articles.
 */
@Entity(tableName = "predefined_groups")
data class PredefinedGroup(
    @PrimaryKey
    val groupName: String // ex: "Cuisine", "Garage"
)
