package com.example

import android.app.Application
import androidx.room.Room
import com.example.data.AppDatabase
import com.example.data.InventoryRepository

class InventoryApplication : Application() {

    // Base de données locale construite paresseusement pour économiser de la mémoire au démarrage
    val database: AppDatabase by lazy {
        Room.databaseBuilder(
            applicationContext,
            AppDatabase::class.java,
            "consumable_inventory_db"
        )
        .fallbackToDestructiveMigration() // Évite les crashs en dev lors des modifications d'entités
        .build()
    }

    // Le repository est exposé de manière centrale pour le ViewModel par injection manuelle
    val repository: InventoryRepository by lazy {
        InventoryRepository(database.consumableDao)
    }
}
