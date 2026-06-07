package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Représente un article consommable stocké en local dans l'application.
 */
@Entity(tableName = "consumable_items")
data class ConsumableItem(
    @PrimaryKey
    val id: String, // Code-barres ou identifiant unique généré (ex: MANUAL_timestamp)
    val name: String,
    val category: String,
    val currentQuantity: Int,
    val minThreshold: Int,
    val purchaseFrequencyDays: Int = 30, // Estimation du nombre de jours de durée de vie après achat
    val lastPurchasedDate: Long = System.currentTimeMillis(), // Horodatage du dernier approvisionnement
    val buyingPrice: Double = 0.0, // Prix d'achat de l'article (Optionnel, valeur par défaut)
    val sellingPrice: Double = 0.0, // Prix de vente estimé ou réel
    val groupName: String = "Aucun", // Groupe ou emplacement (ex: Cuisine, Garage)
    val sessionId: String = "Perso", // Session de stockage (ex: Perso, Travail, Bureau)
    val isInTrash: Boolean = false, // Indique si l'objet est dans la corbeille (soft delete)
    val color: String = "", // Couleur personnalisée de l'article
    val description: String = "", // Description détaillée de l'article
    val customSpecs: String = "" // Spécifications techniques au format JSON (ex: {"Matériaux": "Métal"})
)
