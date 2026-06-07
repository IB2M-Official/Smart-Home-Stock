package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entité permettant à l'utilisateur de créer ses propres catégories de consommables personnalisées.
 */
@Entity(tableName = "custom_categories")
data class CustomCategory(
    @PrimaryKey
    val categoryName: String
)
