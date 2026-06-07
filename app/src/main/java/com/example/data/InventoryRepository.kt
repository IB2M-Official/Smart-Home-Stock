package com.example.data

import kotlinx.coroutines.flow.Flow

class InventoryRepository(private val consumableDao: ConsumableDao) {
    
    val allItems: Flow<List<ConsumableItem>> = consumableDao.getAllItems()

    suspend fun getItemById(id: String): ConsumableItem? {
        return consumableDao.getItemById(id)
    }

    suspend fun insertItem(item: ConsumableItem) {
        consumableDao.insertItem(item)
    }

    suspend fun updateItem(item: ConsumableItem) {
        consumableDao.updateItem(item)
    }

    suspend fun deleteItem(item: ConsumableItem) {
        consumableDao.deleteItem(item)
    }

    suspend fun clearAll() {
        consumableDao.clearAll()
    }

    // --- Custom Categories ---
    val allCustomCategories: Flow<List<CustomCategory>> = consumableDao.getAllCustomCategories()

    suspend fun insertCustomCategory(category: CustomCategory) {
        consumableDao.insertCustomCategory(category)
    }

    suspend fun deleteCustomCategory(category: CustomCategory) {
        consumableDao.deleteCustomCategory(category)
    }

    // --- Item Transactions ---
    val allTransactions: Flow<List<ItemTransaction>> = consumableDao.getAllTransactions()

    suspend fun insertTransaction(transaction: ItemTransaction) {
        consumableDao.insertTransaction(transaction)
    }

    suspend fun deleteTransaction(transaction: ItemTransaction) {
        consumableDao.deleteTransaction(transaction)
    }

    suspend fun clearAllTransactions() {
        consumableDao.clearAllTransactions()
    }

    // --- Predefined Specifications ---
    val allPredefinedSpecs: Flow<List<PredefinedSpec>> = consumableDao.getAllPredefinedSpecs()

    suspend fun insertPredefinedSpec(spec: PredefinedSpec) {
        consumableDao.insertPredefinedSpec(spec)
    }

    suspend fun deletePredefinedSpec(spec: PredefinedSpec) {
        consumableDao.deletePredefinedSpec(spec)
    }

    // --- Predefined Groups ---
    val allPredefinedGroups: Flow<List<PredefinedGroup>> = consumableDao.getAllPredefinedGroups()

    suspend fun insertPredefinedGroup(group: PredefinedGroup) {
        consumableDao.insertPredefinedGroup(group)
    }

    suspend fun deletePredefinedGroup(group: PredefinedGroup) {
        consumableDao.deletePredefinedGroup(group)
    }
}
