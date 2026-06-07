package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ConsumableItem
import com.example.data.CustomCategory
import com.example.data.InventoryRepository
import com.example.data.ItemTransaction
import com.example.data.PredefinedSpec
import com.example.data.PredefinedGroup
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * ViewModel d'inventaire enrichi de statistiques financières, gestion des corbeilles,
 * multi-sessions, et catégories dynamiques avec une persistance locale Room.
 */
class InventoryViewModel(private val repository: InventoryRepository) : ViewModel() {

    val allCustomCategories = repository.allCustomCategories

    // --- Sessions / Multi-Stockages ---
    private val _currentSession = MutableStateFlow("Perso")
    val currentSession = _currentSession.asStateFlow()

    // Liste des sessions connues, extraites dynamiquement de la DB et agrémentées de valeurs par défaut
    val availableSessions: StateFlow<List<String>> = repository.allItems.map { items ->
        val dBset = items.map { it.sessionId }.toSet()
        val defaultSet = setOf("Perso", "Travail")
        (defaultSet + dBset).toList().sorted()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), listOf("Perso", "Travail"))

    // --- Filtres de recherche ---
    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<String?>(null)
    val selectedCategory = _selectedCategory.asStateFlow()

    private val _selectedGroup = MutableStateFlow<String?>(null)
    val selectedGroup = _selectedGroup.asStateFlow()

    private val _onlyLowStock = MutableStateFlow(false)
    val onlyLowStock = _onlyLowStock.asStateFlow()

    private val _showTrashOnly = MutableStateFlow(false)
    val showTrashOnly = _showTrashOnly.asStateFlow()

    // --- Catégories ---
    val defaultCategories = listOf(
        "Alimentation",
        "Hygiène & Beauté",
        "Entretien & Ménage",
        "Pharmacie",
        "Animaux",
        "Loisirs & Culture",
        "Bébé & Enfant",
        "Bricolage & Outils",
        "Jardinage & Extérieur",
        "Vêtements & Textiles",
        "Électronique & High-tech",
        "Bureau & Papeterie",
        "Cuisine & Vaisselle",
        "Sécurité & Domotique",
        "Autre"
    )

    // Fusionne les catégories par défaut avec les catégories personnalisées de la base de données
    val allCategories: StateFlow<List<String>> = repository.allCustomCategories.map { customCats ->
        val list = defaultCategories.toMutableList()
        customCats.forEach {
            if (!list.contains(it.categoryName)) {
                list.add(it.categoryName)
            }
        }
        list.toList()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), defaultCategories)

    // --- Groupes d'organisation ---
    val availableGroups: StateFlow<List<String>> = combine(
        repository.allItems,
        repository.allPredefinedGroups
    ) { items, predefined ->
        val itemGroups = items.map { it.groupName }.filter { it.isNotBlank() && it != "Aucun" }
        val preGroups = predefined.map { it.groupName }
        (itemGroups + preGroups).toSet().toList().sorted()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Predefined Specifications & Groups ---
    val allPredefinedSpecs: StateFlow<List<PredefinedSpec>> = repository.allPredefinedSpecs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allPredefinedGroups: StateFlow<List<PredefinedGroup>> = repository.allPredefinedGroups
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Liste filtrée réactive ---
    val filteredItems: StateFlow<List<ConsumableItem>> = combine(
        repository.allItems,
        _currentSession,
        _searchQuery,
        _selectedCategory,
        combine(_selectedGroup, _onlyLowStock, _showTrashOnly) { group, low, trash -> Triple(group, low, trash) }
    ) { items, session, query, category, triple ->
        val (group, lowStock, trashOnly) = triple
        items.filter { item ->
            val matchesSession = item.sessionId == session
            val matchesQuery = item.name.contains(query, ignoreCase = true) || item.id.contains(query, ignoreCase = true)
            val matchesCategory = category == null || item.category == category
            val matchesGroup = group == null || item.groupName == group
            val matchesLowStock = !lowStock || item.currentQuantity <= item.minThreshold
            val matchesTrash = item.isInTrash == trashOnly

            matchesSession && matchesQuery && matchesCategory && matchesGroup && matchesLowStock && matchesTrash
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    // --- Finances & Historique ---
    val transactions: StateFlow<List<ItemTransaction>> = repository.allTransactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Statistiques financières filtrées par session courante
    val financeStats: StateFlow<FinanceStatsResult> = combine(
        repository.allTransactions,
        _currentSession
    ) { allTx, session ->
        val sessionTx = allTx.filter { it.sessionId == session }
        val now = System.currentTimeMillis()
        val oneDayMs = 24 * 60 * 60 * 1000L
        val thirtyDaysMs = 30 * oneDayMs

        var totalSpentAllTime = 0.0
        var totalEarnedAllTime = 0.0
        var spentToday = 0.0
        var earnedToday = 0.0
        var spentThisMonth = 0.0
        var earnedThisMonth = 0.0

        sessionTx.forEach { tx ->
            val txAmount = tx.quantity * tx.pricePerUnit
            val ageMs = now - tx.timestamp

            if (tx.type == "PURCHASE") {
                totalSpentAllTime += txAmount
                if (ageMs <= oneDayMs) spentToday += txAmount
                if (ageMs <= thirtyDaysMs) spentThisMonth += txAmount
            } else if (tx.type == "SALE") {
                totalEarnedAllTime += txAmount
                if (ageMs <= oneDayMs) earnedToday += txAmount
                if (ageMs <= thirtyDaysMs) earnedThisMonth += txAmount
            }
        }

        FinanceStatsResult(
            totalSpent = totalSpentAllTime,
            totalEarned = totalEarnedAllTime,
            netBalance = totalEarnedAllTime - totalSpentAllTime,
            spentToday = spentToday,
            earnedToday = earnedToday,
            spentMonth = spentThisMonth,
            earnedMonth = earnedThisMonth
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = FinanceStatsResult()
    )

    // --- Méthodes de Navigation de Session ---
    fun selectSession(sessionName: String) {
        _currentSession.value = sessionName
    }

    // --- Méthodes de Filtres ---
    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setSelectedCategory(category: String?) {
        _selectedCategory.value = category
    }

    fun setSelectedGroup(group: String?) {
        _selectedGroup.value = group
    }

    fun toggleOnlyLowStock() {
        _onlyLowStock.value = !_onlyLowStock.value
    }

    fun setTrashOnly(trashOnly: Boolean) {
        _showTrashOnly.value = trashOnly
    }

    // --- Gestion des catégories ---
    fun addCategory(categoryName: String) {
        if (categoryName.isBlank()) return
        viewModelScope.launch {
            repository.insertCustomCategory(CustomCategory(categoryName.trim()))
        }
    }

    fun removeCategory(categoryName: String) {
        viewModelScope.launch {
            repository.deleteCustomCategory(CustomCategory(categoryName))
        }
    }

    // --- Gestion des Spécifications et Groupes prédéfinis ---
    fun addPredefinedSpec(specName: String, allowedValues: String) {
        if (specName.isBlank()) return
        viewModelScope.launch {
            repository.insertPredefinedSpec(PredefinedSpec(specName.trim(), allowedValues.trim()))
        }
    }

    fun deletePredefinedSpec(spec: PredefinedSpec) {
        viewModelScope.launch {
            repository.deletePredefinedSpec(spec)
        }
    }

    fun addPredefinedGroup(groupName: String) {
        if (groupName.isBlank()) return
        viewModelScope.launch {
            repository.insertPredefinedGroup(PredefinedGroup(groupName.trim()))
        }
    }

    fun deletePredefinedGroup(group: PredefinedGroup) {
        viewModelScope.launch {
            repository.deletePredefinedGroup(group)
        }
    }

    // --- Actions sur les objets de la DB ---
    fun addItem(item: ConsumableItem) {
        viewModelScope.launch {
            repository.insertItem(item.copy(sessionId = _currentSession.value))
        }
    }

    fun updateItem(item: ConsumableItem) {
        viewModelScope.launch {
            repository.updateItem(item)
        }
    }

    // Corbeille (Déplacer)
    fun moveToTrash(item: ConsumableItem) {
        viewModelScope.launch {
            repository.updateItem(item.copy(isInTrash = true))
        }
    }

    // Restaurer de la corbeille
    fun restoreFromTrash(item: ConsumableItem) {
        viewModelScope.launch {
            repository.updateItem(item.copy(isInTrash = false))
        }
    }

    // Suppression définitive
    fun deletePermanently(item: ConsumableItem) {
        viewModelScope.launch {
            repository.deleteItem(item)
        }
    }

    // --- Opérations Financières (Achats / Ventes) ---

    /**
     * Achat (Réapprovisionnement rapide) : +1 quantité
     * Enregistre un prix d'achat facultatif et génère une transaction de type PURCHASE.
     */
    fun replenishItemWithPrice(item: ConsumableItem, qty: Int, purchasePrice: Double) {
        viewModelScope.launch {
            val updatedItem = item.copy(
                currentQuantity = item.currentQuantity + qty,
                lastPurchasedDate = System.currentTimeMillis(),
                buyingPrice = if (purchasePrice > 0) purchasePrice else item.buyingPrice
            )
            repository.updateItem(updatedItem)

            // Enregistrer la transaction
            val tx = ItemTransaction(
                itemId = item.id,
                itemName = item.name,
                type = "PURCHASE",
                quantity = qty,
                pricePerUnit = purchasePrice,
                timestamp = System.currentTimeMillis(),
                sessionId = _currentSession.value
            )
            repository.insertTransaction(tx)
        }
    }

    /**
     * Vente rapide d'un article : décrémente l'inventaire
     * Enregistre une transaction financière de type SALE.
     */
    fun sellItemWithPrice(item: ConsumableItem, qty: Int, salePrice: Double) {
        val qtyToSubtract = qty.coerceAtLeast(1)
        if (item.currentQuantity < qtyToSubtract) return

        viewModelScope.launch {
            val updatedItem = item.copy(
                currentQuantity = item.currentQuantity - qtyToSubtract,
                sellingPrice = if (salePrice > 0) salePrice else item.sellingPrice
            )
            repository.updateItem(updatedItem)

            // Enregistrer la transaction
            val tx = ItemTransaction(
                itemId = item.id,
                itemName = item.name,
                type = "SALE",
                quantity = qtyToSubtract,
                pricePerUnit = salePrice,
                timestamp = System.currentTimeMillis(),
                sessionId = _currentSession.value
            )
            repository.insertTransaction(tx)
        }
    }

    fun deleteTransaction(tx: ItemTransaction) {
        viewModelScope.launch {
            repository.deleteTransaction(tx)
        }
    }

    fun clearAllTransactions() {
        viewModelScope.launch {
            repository.clearAllTransactions()
        }
    }

    suspend fun findItemByBarcode(barcode: String): ConsumableItem? {
        return repository.getItemById(barcode)
    }

    // --- Sauvegarde & Session Administration (Export / Import / Wipe) ---

    // Réinitialise tout à zéro
    fun wipeLocalDatabase() {
        viewModelScope.launch {
            repository.clearAll()
            repository.clearAllTransactions()
        }
    }

    /**
     * Exporte la base de données actuelle au format de chaîne JSON.
     */
    fun exportDatabaseToJson(onComplete: (String) -> Unit) {
        viewModelScope.launch {
            val job = JSONObject()
            
            // Collecter tous les articles de la base de données
            // (on utilise la première émission disponible pour ne pas bloquer)
            val allItemsList = repository.allItems.first()
            val itemsArray = JSONArray()
            allItemsList.forEach { i ->
                val obj = JSONObject()
                obj.put("id", i.id)
                obj.put("name", i.name)
                obj.put("category", i.category)
                obj.put("currentQuantity", i.currentQuantity)
                obj.put("minThreshold", i.minThreshold)
                obj.put("purchaseFrequencyDays", i.purchaseFrequencyDays)
                obj.put("lastPurchasedDate", i.lastPurchasedDate)
                obj.put("buyingPrice", i.buyingPrice)
                obj.put("sellingPrice", i.sellingPrice)
                obj.put("groupName", i.groupName)
                obj.put("sessionId", i.sessionId)
                obj.put("isInTrash", i.isInTrash)
                obj.put("color", i.color)
                obj.put("description", i.description)
                obj.put("customSpecs", i.customSpecs)
                itemsArray.put(obj)
            }
            job.put("items", itemsArray)

            // Collecter toutes les transactions
            val allTxList = repository.allTransactions.first()
            val txArray = JSONArray()
            allTxList.forEach { t ->
                val obj = JSONObject()
                obj.put("itemId", t.itemId)
                obj.put("itemName", t.itemName)
                obj.put("type", t.type)
                obj.put("quantity", t.quantity)
                obj.put("pricePerUnit", t.pricePerUnit)
                obj.put("timestamp", t.timestamp)
                obj.put("sessionId", t.sessionId)
                txArray.put(obj)
            }
            job.put("transactions", txArray)

            // Collecter les catégories customisées
            val allCatsList = repository.allCustomCategories.first()
            val catArray = JSONArray()
            allCatsList.forEach { c ->
                catArray.put(c.categoryName)
            }
            job.put("categories", catArray)

            onComplete(job.toString(2))
        }
    }

    /**
     * Restaure les données à partir d'une chaîne exportée.
     */
    fun importDatabaseFromJson(jsonString: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            try {
                val root = JSONObject(jsonString)
                
                // On efface d'abord l'ancienne base
                repository.clearAll()
                repository.clearAllTransactions()

                // Importer les articles
                if (root.has("items")) {
                    val arr = root.getJSONArray("items")
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val item = ConsumableItem(
                            id = obj.getString("id"),
                            name = obj.getString("name"),
                            category = obj.getString("category"),
                            currentQuantity = obj.getInt("currentQuantity"),
                            minThreshold = obj.getInt("minThreshold"),
                            purchaseFrequencyDays = obj.optInt("purchaseFrequencyDays", 30),
                            lastPurchasedDate = obj.optLong("lastPurchasedDate", System.currentTimeMillis()),
                            buyingPrice = obj.optDouble("buyingPrice", 0.0),
                            sellingPrice = obj.optDouble("sellingPrice", 0.0),
                            groupName = obj.optString("groupName", "Aucun"),
                            sessionId = obj.optString("sessionId", "Perso"),
                            isInTrash = obj.optBoolean("isInTrash", false),
                            color = obj.optString("color", ""),
                            description = obj.optString("description", ""),
                            customSpecs = obj.optString("customSpecs", "")
                        )
                        repository.insertItem(item)
                    }
                }

                // Importer les transactions
                if (root.has("transactions")) {
                    val arr = root.getJSONArray("transactions")
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val tx = ItemTransaction(
                            itemId = obj.getString("itemId"),
                            itemName = obj.getString("itemName"),
                            type = obj.getString("type"),
                            quantity = obj.getInt("quantity"),
                            pricePerUnit = obj.getDouble("pricePerUnit"),
                            timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                            sessionId = obj.optString("sessionId", "Perso")
                        )
                        repository.insertTransaction(tx)
                    }
                }

                // Importer les catégories
                if (root.has("categories")) {
                    val arr = root.getJSONArray("categories")
                    for (i in 0 until arr.length()) {
                        val catName = arr.getString(i)
                        repository.insertCustomCategory(CustomCategory(catName))
                    }
                }

                onResult(true, "Restauration locale effectuée avec succès !")
            } catch (e: Exception) {
                onResult(false, "Problème lors du décodage du fichier : ${e.localizedMessage}")
            }
        }
    }

    // --- Algorithme de prédiction local ---
    fun getPredictionMessage(item: ConsumableItem): PredictionResult {
        if (item.isInTrash) {
            return PredictionResult(
                statusText = "Dans la corbeille. Cliquez pour restaurer/effacer.",
                textColorHex = "757575",
                urgency = Urgency.NORMAL
            )
        }

        if (item.currentQuantity <= 0) {
            return PredictionResult(
                statusText = "Rupture de stock complète !",
                textColorHex = "D32F2F", // Rouge foncé
                urgency = Urgency.CRITICAL
            )
        }

        if (item.currentQuantity <= item.minThreshold) {
            return PredictionResult(
                statusText = "Alerte : Seuil critique atteint (${item.currentQuantity}/${item.minThreshold}). À acheter !",
                textColorHex = "EF6C00", // Orange
                urgency = Urgency.WARNING
            )
        }

        // Standard de jours de consommation basé sur seuil d'alerte
        val typicalStandardQuantity = maxOf(1, item.minThreshold * 2)
        val totalAutonomyDays = (item.currentQuantity.toDouble() / typicalStandardQuantity.toDouble() * item.purchaseFrequencyDays).toInt().coerceAtLeast(1)
        
        val timeElapsedMs = System.currentTimeMillis() - item.lastPurchasedDate
        val daysElapsed = (timeElapsedMs / (1000 * 60 * 60 * 24)).toInt().coerceAtLeast(0)

        val daysRemaining = (totalAutonomyDays - daysElapsed).coerceAtLeast(1)

        return when {
            daysRemaining <= 3 -> PredictionResult(
                statusText = "Épuisement estimé dans moins de $daysRemaining jours. Préparez l'achat !",
                textColorHex = "EF6C00",
                urgency = Urgency.WARNING
            )
            daysRemaining <= 7 -> PredictionResult(
                statusText = "Épuisement prévu cette semaine (environ $daysRemaining jours restants).",
                textColorHex = "F57C00",
                urgency = Urgency.WARNING
            )
            else -> PredictionResult(
                statusText = "Stock suffisant. Estimé valide encore environ $daysRemaining jours.",
                textColorHex = "388E3C",
                urgency = Urgency.NORMAL
            )
        }
    }
}

/**
 * Structure contenant les statistiques financières combinées.
 */
data class FinanceStatsResult(
    val totalSpent: Double = 0.0,
    val totalEarned: Double = 0.0,
    val netBalance: Double = 0.0,
    val spentToday: Double = 0.0,
    val earnedToday: Double = 0.0,
    val spentMonth: Double = 0.0,
    val earnedMonth: Double = 0.0
)

class InventoryViewModelFactory(private val repository: InventoryRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(InventoryViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return InventoryViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}

/**
 * Représente le résultat de notre algorithme de prédiction de consommation.
 */
data class PredictionResult(
    val statusText: String,
    val textColorHex: String,
    val urgency: Urgency
)

/**
 * Niveau d'urgence ou de criticité du stock.
 */
enum class Urgency {
    CRITICAL,
    WARNING,
    NORMAL
}
