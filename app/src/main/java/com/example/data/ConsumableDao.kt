package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface ConsumableDao {
    @Query("SELECT * FROM consumable_items ORDER BY name ASC")
    fun getAllItems(): Flow<List<ConsumableItem>>

    @Query("SELECT * FROM consumable_items WHERE id = :id LIMIT 1")
    suspend fun getItemById(id: String): ConsumableItem?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: ConsumableItem)

    @Update
    suspend fun updateItem(item: ConsumableItem)

    @Delete
    suspend fun deleteItem(item: ConsumableItem)

    @Query("DELETE FROM consumable_items")
    suspend fun clearAll()

    // --- Dynamic Custom Categories ---
    @Query("SELECT * FROM custom_categories ORDER BY categoryName ASC")
    fun getAllCustomCategories(): Flow<List<CustomCategory>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCustomCategory(category: CustomCategory)

    @Delete
    suspend fun deleteCustomCategory(category: CustomCategory)

    // --- Item Transactions / Money Tracking ---
    @Query("SELECT * FROM item_transactions ORDER BY timestamp DESC")
    fun getAllTransactions(): Flow<List<ItemTransaction>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: ItemTransaction)

    @Delete
    suspend fun deleteTransaction(transaction: ItemTransaction)

    @Query("DELETE FROM item_transactions")
    suspend fun clearAllTransactions()

    // --- Predefined Specifications ---
    @Query("SELECT * FROM predefined_specs ORDER BY specName ASC")
    fun getAllPredefinedSpecs(): Flow<List<PredefinedSpec>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPredefinedSpec(spec: PredefinedSpec)

    @Delete
    suspend fun deletePredefinedSpec(spec: PredefinedSpec)

    // --- Predefined Groups ---
    @Query("SELECT * FROM predefined_groups ORDER BY groupName ASC")
    fun getAllPredefinedGroups(): Flow<List<PredefinedGroup>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPredefinedGroup(group: PredefinedGroup)

    @Delete
    suspend fun deletePredefinedGroup(group: PredefinedGroup)
}
