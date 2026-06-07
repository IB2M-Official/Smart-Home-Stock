package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entité représentant une transaction financière (achat ou vente) d'un consommable.
 */
@Entity(tableName = "item_transactions")
data class ItemTransaction(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val itemId: String,
    val itemName: String,
    val type: String, // "PURCHASE" ou "SALE"
    val quantity: Int,
    val pricePerUnit: Double,
    val timestamp: Long = System.currentTimeMillis(),
    val sessionId: String = "Perso" // Permet d'isoler les finances par stockage (perso, boulot)
)
