package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.data.ConsumableItem
import com.example.data.ItemTransaction
import com.example.ui.InventoryViewModel
import com.example.ui.PredictionResult
import com.example.ui.Urgency
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun InventoryListScreen(
    viewModel: InventoryViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    // Onglet actif : 0 = Inventaire, 1 = Statistiques / Argent, 2 = Profils / Paramètres
    var currentTab by remember { mutableIntStateOf(0) }

    // Observation des flux réactifs du ViewModel
    val items by viewModel.filteredItems.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val selectedGroup by viewModel.selectedGroup.collectAsStateWithLifecycle()
    val onlyLowStock by viewModel.onlyLowStock.collectAsStateWithLifecycle()
    val showTrashOnly by viewModel.showTrashOnly.collectAsStateWithLifecycle()

    val currentSession by viewModel.currentSession.collectAsStateWithLifecycle()
    val availableSessions by viewModel.availableSessions.collectAsStateWithLifecycle()
    val allCategories by viewModel.allCategories.collectAsStateWithLifecycle()
    val availableGroups by viewModel.availableGroups.collectAsStateWithLifecycle()
    val stats by viewModel.financeStats.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val allPredefinedSpecs by viewModel.allPredefinedSpecs.collectAsStateWithLifecycle()
    val allPredefinedGroups by viewModel.allPredefinedGroups.collectAsStateWithLifecycle()

    // Dialogues d'ajout d'items
    var showItemDialog by remember { mutableStateOf(false) }
    var activeDialogItem by remember { mutableStateOf<ConsumableItem?>(null) }
    var activePrefilledBarcode by remember { mutableStateOf<String?>(null) }

    // Dialogue d'ajout de catégorie personnalisée
    var showCategoryDialog by remember { mutableStateOf(false) }
    var newCategoryName by remember { mutableStateOf("") }

    // Dialogue d'ajout de stockage/session personnalisé
    var showSessionDialog by remember { mutableStateOf(false) }
    var newSessionName by remember { mutableStateOf("") }

    // Flux Scanné de Code-Barre interactif de validation (Demande de l'utilisateur)
    var scanBarcodeBannerCode by remember { mutableStateOf<String?>(null) }
    var scannedAssociatedItem by remember { mutableStateOf<ConsumableItem?>(null) }

    // Dialogue d'achats rapides ou de ventes rapides
    var activeTransactionItem by remember { mutableStateOf<ConsumableItem?>(null) }
    var transactionDialogType by remember { mutableStateOf<String?>(null) } // "BUY" ou "SELL"
    var transactionQuantity by remember { mutableStateOf("1") }
    var transactionPrice by remember { mutableStateOf("") }

    // Lance le scanner gratuit Google Code Scanner
    fun triggerBarcodeScanner() {
        val scanner = GmsBarcodeScanning.getClient(context)
        scanner.startScan()
            .addOnSuccessListener { barcode ->
                val code = barcode.rawValue
                if (!code.isNullOrBlank()) {
                    scanBarcodeBannerCode = code
                    coroutineScope.launch {
                        scannedAssociatedItem = viewModel.findItemByBarcode(code)
                        Toast.makeText(context, "Scan réussi ! Cliquez sur le bandeau pour configurer.", Toast.LENGTH_LONG).show()
                    }
                }
            }
            .addOnFailureListener { exception ->
                Toast.makeText(context, "Échec d'ouverture du scan. Exécution locale simulée.", Toast.LENGTH_SHORT).show()
            }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "🏡",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Column {
                            Text(
                                text = "Stock Maison",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Espace : $currentSession",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                actions = {
                    // Badge ou bouton d'indicateur de la corbeille
                    IconButton(
                        onClick = {
                            viewModel.setTrashOnly(!showTrashOnly)
                            currentTab = 0 // Forcer l'onglet Inventaire
                        }
                    ) {
                        Icon(
                            imageVector = if (showTrashOnly) Icons.Default.Delete else Icons.Default.Build, // toggle trash look
                            contentDescription = "Corbeille",
                            tint = if (showTrashOnly) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onBackground
                        )
                    }

                    // Bouton scan rapide en haut à droite
                    IconButton(onClick = { triggerBarcodeScanner() }) {
                        Text("📷", style = MaterialTheme.typography.titleLarge)
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = currentTab == 0 && !showTrashOnly,
                    onClick = {
                        viewModel.setTrashOnly(false)
                        currentTab = 0
                    },
                    icon = { Icon(Icons.Default.List, contentDescription = "Stocks") },
                    label = { Text("Stocks") }
                )
                NavigationBarItem(
                    selected = currentTab == 1,
                    onClick = { currentTab = 1 },
                    icon = { Text("💰", style = MaterialTheme.typography.titleMedium) },
                    label = { Text("Finances") }
                )
                NavigationBarItem(
                    selected = currentTab == 2,
                    onClick = { currentTab = 2 },
                    icon = { Icon(Icons.Default.Settings, contentDescription = "Outils & Profils") },
                    label = { Text("Outils") }
                )
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                
                // --- Notification de Scan interactif (Validation d'une touche) ---
                scanBarcodeBannerCode?.let { code ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                            .clickable {
                                // Quand l'utilisateur clique sur le bandeau de scan pour valider
                                val registered = scannedAssociatedItem
                                if (registered != null) {
                                    // S'il existe deja, on ouvre le popup de transaction rapide / action
                                    activeTransactionItem = registered
                                    transactionDialogType = "CHOOSE" // Choix multiple
                                } else {
                                    // S'il n'existe pas, on ouvre direct l'éditeur pour l'ajouter
                                    activeDialogItem = null
                                    activePrefilledBarcode = code
                                    showItemDialog = true
                                }
                                scanBarcodeBannerCode = null
                            },
                        color = MaterialTheme.colorScheme.primaryContainer,
                        tonalElevation = 8.dp,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.0.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("⚡", style = MaterialTheme.typography.titleMedium)
                            Column(modifier = Modifier.weight(1f)) {
                                val itemFound = scannedAssociatedItem
                                if (itemFound != null) {
                                    Text(
                                        "Scanné : ${itemFound.name} (${itemFound.currentQuantity} en stock)",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        "Valider pour acheter, vendre ou modifier.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    )
                                } else {
                                    Text(
                                        "Nouveau Code détecté : $code",
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        "Cliquez pour créer la fiche produit facilement.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    )
                                }
                            }
                            IconButton(onClick = { scanBarcodeBannerCode = null }) {
                                Icon(Icons.Default.Clear, contentDescription = "Fermer")
                            }
                        }
                    }
                }

                // Affichage conditionnel de l'onglet actif
                when (currentTab) {
                    0 -> {
                        // Onglet Stock d'inventaire
                        Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                            
                            // Sélecteur rapide de Session
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "Stockage : ",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    var sessionMenuExpanded by remember { mutableStateOf(false) }
                                    Box {
                                        Text(
                                            text = "$currentSession ▾",
                                            style = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.primary),
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier
                                                .clickable { sessionMenuExpanded = true }
                                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                        )
                                        DropdownMenu(
                                            expanded = sessionMenuExpanded,
                                            onDismissRequest = { sessionMenuExpanded = false }
                                        ) {
                                            availableSessions.forEach { session ->
                                                DropdownMenuItem(
                                                    text = { Text(session) },
                                                    onClick = {
                                                        viewModel.selectSession(session)
                                                        sessionMenuExpanded = false
                                                    }
                                                )
                                            }
                                            DropdownMenuItem(
                                                text = { Text("+ Créer un espace...") },
                                                onClick = {
                                                    sessionMenuExpanded = false
                                                    showSessionDialog = true
                                                }
                                            )
                                        }
                                    }
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        "Groupe: ",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    var groupMenuExpanded by remember { mutableStateOf(false) }
                                    Box {
                                        Text(
                                            text = "${selectedGroup ?: "Tout"} ▾",
                                            style = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.secondary),
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .clickable { groupMenuExpanded = true }
                                                .padding(horizontal = 4.dp)
                                        )
                                        DropdownMenu(
                                            expanded = groupMenuExpanded,
                                            onDismissRequest = { groupMenuExpanded = false }
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Tous les groupes") },
                                                onClick = {
                                                    viewModel.setSelectedGroup(null)
                                                    groupMenuExpanded = false
                                                }
                                            )
                                            availableGroups.forEach { grp ->
                                                DropdownMenuItem(
                                                    text = { Text(grp) },
                                                    onClick = {
                                                        viewModel.setSelectedGroup(grp)
                                                        groupMenuExpanded = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Recherche
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { viewModel.setSearchQuery(it) },
                                placeholder = { Text("Rechercher un consommable ou code...") },
                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                            Icon(Icons.Default.Clear, contentDescription = null)
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .testTag("search_bar"),
                                shape = CircleShape,
                                singleLine = true
                            )

                            // Catégories horizontales avec bouton pour en ajouter une
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            ) {
                                LazyRow(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    item {
                                        FilterChip(
                                            selected = selectedCategory == null,
                                            onClick = { viewModel.setSelectedCategory(null) },
                                            label = { Text("Tous") }
                                        )
                                    }
                                    items(allCategories) { category ->
                                        FilterChip(
                                            selected = selectedCategory == category,
                                            onClick = { viewModel.setSelectedCategory(category) },
                                            label = { Text(category) }
                                        )
                                    }
                                }
                                Box(modifier = Modifier.padding(start = 4.dp)) {
                                    IconButton(
                                        onClick = { showCategoryDialog = true },
                                        modifier = Modifier
                                            .size(32.dp)
                                            .background(
                                                MaterialTheme.colorScheme.secondaryContainer,
                                                CircleShape
                                            )
                                    ) {
                                        Icon(
                                            Icons.Default.Add,
                                            contentDescription = "Ajouter Catégorie",
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                            }

                            // Alerte filtre actif
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.clickable { viewModel.toggleOnlyLowStock() }
                                ) {
                                    Checkbox(
                                        checked = onlyLowStock,
                                        onCheckedChange = { viewModel.toggleOnlyLowStock() }
                                    )
                                    Text("Stocks bas uniquement", style = MaterialTheme.typography.bodySmall)
                                }

                                if (showTrashOnly) {
                                    Text(
                                        "Mode RECYCLAGE (Corbeille)",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            // Liste principale
                            if (items.isEmpty()) {
                                Box(
                                    modifier = Modifier.fillMaxWidth().weight(1f),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text("📦", style = MaterialTheme.typography.displaySmall)
                                        Text(
                                            text = if (showTrashOnly) "La corbeille de cette session est vide." else "Aucun consommables dans cette section.",
                                            style = MaterialTheme.typography.bodyMedium,
                                            textAlign = TextAlign.Center,
                                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                                        )
                                    }
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(bottom = 80.dp)
                                ) {
                                    items(items, key = { it.id }) { item ->
                                        val prediction = viewModel.getPredictionMessage(item)
                                        
                                        // Utilise notre carte interactive
                                        ConsumableItemCard(
                                            item = item,
                                            prediction = prediction,
                                            onIncrement = {
                                                // Bouton +1 devient un achat par défaut avec prompt d'achat propre
                                                activeTransactionItem = item
                                                transactionDialogType = "BUY"
                                                transactionQuantity = "1"
                                                transactionPrice = item.buyingPrice.toString()
                                            },
                                            onDecrement = {
                                                if (item.currentQuantity > 0) {
                                                    // Vente rapide
                                                    activeTransactionItem = item
                                                    transactionDialogType = "SELL"
                                                    transactionQuantity = "1"
                                                    transactionPrice = item.sellingPrice.toString()
                                                }
                                            },
                                            onReplenish = {
                                                // Ravitaillement
                                                activeTransactionItem = item
                                                transactionDialogType = "BUY"
                                                transactionQuantity = "5"
                                                transactionPrice = item.buyingPrice.toString()
                                            },
                                            onEdit = {
                                                activeDialogItem = item
                                                showItemDialog = true
                                            },
                                            onDelete = {
                                                if (item.isInTrash) {
                                                    viewModel.deletePermanently(item)
                                                } else {
                                                    viewModel.moveToTrash(item)
                                                }
                                            },
                                            onRestore = {
                                                viewModel.restoreFromTrash(item)
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        // Onglet Statistiques Financières locales (Suivi de l'argent et statistiques d'achats/ventes en local)
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp)
                                .verticalScroll(androidx.compose.foundation.rememberScrollState())
                        ) {
                            Text(
                                "Suivi de l'argent & Analyses",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(vertical = 12.dp)
                            )

                            // Tableau de bord financier de la Session
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        "Solde Net (${currentSession})",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    )
                                    Text(
                                        String.format(Locale.getDefault(), "%.2f €", stats.netBalance),
                                        style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Black),
                                        color = if (stats.netBalance >= 0) Color(0xFF1B5E20) else Color(0xFFB71C1C)
                                    )

                                    Divider(
                                        modifier = Modifier.padding(vertical = 8.dp),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f)
                                    )

                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Achats cumulés", style = MaterialTheme.typography.labelSmall)
                                            Text(
                                                String.format(Locale.getDefault(), "- %.2f €", stats.totalSpent),
                                                style = MaterialTheme.typography.titleMedium,
                                                color = Color(0xFFB71C1C)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("Ventes cumulées", style = MaterialTheme.typography.labelSmall)
                                            Text(
                                                String.format(Locale.getDefault(), "+ %.2f €", stats.totalEarned),
                                                style = MaterialTheme.typography.titleMedium,
                                                color = Color(0xFF1B5E20)
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Périodes d'activité
                            Text(
                                "Activité sur vos périodes",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Aujourd'hui
                                Card(
                                    modifier = Modifier.weight(1f),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text("Aujourd'hui", style = MaterialTheme.typography.labelSmall)
                                        Text(
                                            "Ach: -${String.format(Locale.getDefault(), "%.2f", stats.spentToday)} €",
                                            color = Color(0xFFD32F2F),
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            "Ven: +${String.format(Locale.getDefault(), "%.2f", stats.earnedToday)} €",
                                            color = Color(0xFF388E3C),
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }

                                // Ce Mois
                                Card(
                                    modifier = Modifier.weight(1f),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text("Ce mois", style = MaterialTheme.typography.labelSmall)
                                        Text(
                                            "Ach: -${String.format(Locale.getDefault(), "%.2f", stats.spentMonth)} €",
                                            color = Color(0xFFD32F2F),
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            "Ven: +${String.format(Locale.getDefault(), "%.2f", stats.earnedMonth)} €",
                                            color = Color(0xFF388E3C),
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Titre Journaux
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Journal des transactions",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )

                                TextButton(onClick = { viewModel.clearAllTransactions() }) {
                                    Text("Effacer journal", color = MaterialTheme.colorScheme.error)
                                }
                            }

                            // Journal
                            if (transactions.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(150.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        "Aucune transaction financière n'a été exécutée.",
                                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            } else {
                                val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    transactions.filter { it.sessionId == currentSession }.take(50).forEach { tx ->
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            tonalElevation = 1.dp,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        tx.itemName,
                                                        fontWeight = FontWeight.Bold,
                                                        style = MaterialTheme.typography.bodyMedium
                                                    )
                                                    Text(
                                                        "${sdf.format(Date(tx.timestamp))} • Qté : ${tx.quantity}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                                    )
                                                }

                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    val amount = tx.quantity * tx.pricePerUnit
                                                    Text(
                                                        text = if (tx.type == "PURCHASE") {
                                                            String.format(Locale.getDefault(), "- %.2f €", amount)
                                                        } else {
                                                            String.format(Locale.getDefault(), "+ %.2f €", amount)
                                                        },
                                                        color = if (tx.type == "PURCHASE") Color(0xFFD32F2F) else Color(0xFF388E3C),
                                                        fontWeight = FontWeight.Black,
                                                        style = MaterialTheme.typography.bodyMedium
                                                    )

                                                    IconButton(onClick = { viewModel.deleteTransaction(tx) }) {
                                                        Icon(
                                                            Icons.Default.Clear,
                                                            contentDescription = "Effacer la transaction",
                                                            modifier = Modifier.size(16.dp),
                                                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(100.dp))
                        }
                    }

                    2 -> {
                        // Onglet Outils & Paramètres & Exports / Imports locaux
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 16.dp)
                                .verticalScroll(androidx.compose.foundation.rememberScrollState())
                        ) {
                            Text(
                                "Outils & Maintenance locale",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                modifier = Modifier.padding(vertical = 12.dp)
                            )

                            // Section sauvegarde JSON
                            Text(
                                "Outils de sauvegarde",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        "Sauvegarder ou importer la base locale de manière sécurisée en local.",
                                        style = MaterialTheme.typography.bodySmall
                                    )

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Button(
                                            onClick = {
                                                viewModel.exportDatabaseToJson { json ->
                                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                    val clip = ClipData.newPlainText("Stock Maison Backup", json)
                                                    clipboard.setPrimaryClip(clip)
                                                    Toast.makeText(context, "Données copiées dans le presse-papiers !", Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Exporter (Copier)", style = MaterialTheme.typography.bodySmall)
                                        }

                                        var importInputText by remember { mutableStateOf("") }
                                        var showImportTextField by remember { mutableStateOf(false) }

                                        Button(
                                            onClick = {
                                                if (!showImportTextField) {
                                                    showImportTextField = true
                                                } else {
                                                    if (importInputText.isNotBlank()) {
                                                        viewModel.importDatabaseFromJson(importInputText) { success, msg ->
                                                            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                                                            if (success) {
                                                                showImportTextField = false
                                                                importInputText = ""
                                                                currentTab = 0 // retour à l'onglet inventaire
                                                            }
                                                        }
                                                    } else {
                                                        Toast.makeText(context, "Collez votre JSON d'abord.", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            },
                                            modifier = Modifier.weight(1f),
                                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                                        ) {
                                            Text(if (showImportTextField) "Valider Import" else "Importer JSON", style = MaterialTheme.typography.bodySmall)
                                        }
                                    }

                                    var importInputText by remember { mutableStateOf("") }
                                    var showImportTextField by remember { mutableStateOf(false) }

                                    // Si activé, on propose de coller la chaîne JSON
                                    AnimatedVisibility(visible = showImportTextField) {
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            OutlinedTextField(
                                                value = importInputText,
                                                onValueChange = { importInputText = it },
                                                label = { Text("Coller le texte JSON exporté ici") },
                                                modifier = Modifier.fillMaxWidth().height(150.dp),
                                                maxLines = 10
                                            )
                                            TextButton(onClick = { showImportTextField = false }) {
                                                Text("Annuler l'importation")
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // --- GESTION DES CATÉGORIES ---
                            Text(
                                "Gestion des Catégories",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        "Ajoutez vos catégories d'articles personnalisées ou retirez-les.",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        var catNameInput by remember { mutableStateOf("") }
                                        OutlinedTextField(
                                            value = catNameInput,
                                            onValueChange = { catNameInput = it },
                                            label = { Text("Nouvelle catégorie") },
                                            modifier = Modifier.weight(1f),
                                            singleLine = true
                                        )
                                        Button(
                                            onClick = {
                                                if (catNameInput.isNotBlank()) {
                                                    viewModel.addCategory(catNameInput.trim())
                                                    catNameInput = ""
                                                }
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = "Ajouter catégorie")
                                        }
                                    }
                                    
                                    val userCustomCats by viewModel.allCustomCategories.collectAsStateWithLifecycle(emptyList())
                                    if (userCustomCats.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text("Vos catégories personnalisées (cliquez sur la croix pour supprimer) :", style = MaterialTheme.typography.labelSmall)
                                        Row(
                                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            userCustomCats.forEach { cat ->
                                                Surface(
                                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                                    shape = RoundedCornerShape(16.dp),
                                                    modifier = Modifier.heightIn(min = 32.dp)
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Text(cat.categoryName, style = MaterialTheme.typography.bodySmall)
                                                        Icon(
                                                            Icons.Default.Clear,
                                                            contentDescription = "Supprimer",
                                                            modifier = Modifier
                                                                .size(16.dp)
                                                                .clickable { viewModel.removeCategory(cat.categoryName) },
                                                            tint = MaterialTheme.colorScheme.error
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // --- GROUPES DE STOCKAGE/EMPLACEMENTS PRÉDÉFINIS ---
                            Text(
                                "Groupes & Emplacements Prédéfinis",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        "Programmez des emplacements (Cuisine, Garage, Tiroir du bas...) afin d'éviter d'avoir à les écrire à chaque création d'article.",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        var groupNameInput by remember { mutableStateOf("") }
                                        OutlinedTextField(
                                            value = groupNameInput,
                                            onValueChange = { groupNameInput = it },
                                            label = { Text("Nom de l'emplacement (Groupe)") },
                                            modifier = Modifier.weight(1f),
                                            singleLine = true
                                        )
                                        Button(
                                            onClick = {
                                                if (groupNameInput.isNotBlank()) {
                                                    viewModel.addPredefinedGroup(groupNameInput.trim())
                                                    groupNameInput = ""
                                                }
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = "Ajouter groupe")
                                        }
                                    }
                                    
                                    if (allPredefinedGroups.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text("Vos emplacements programmés (cliquez sur la croix pour supprimer) :", style = MaterialTheme.typography.labelSmall)
                                        Row(
                                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            allPredefinedGroups.forEach { grp ->
                                                Surface(
                                                    color = MaterialTheme.colorScheme.surface,
                                                    shape = RoundedCornerShape(16.dp),
                                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                                    modifier = Modifier.heightIn(min = 32.dp)
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Text(grp.groupName, style = MaterialTheme.typography.bodySmall)
                                                        Icon(
                                                            Icons.Default.Clear,
                                                            contentDescription = "Supprimer",
                                                            modifier = Modifier
                                                                .size(16.dp)
                                                                .clickable { viewModel.deletePredefinedGroup(grp) },
                                                            tint = MaterialTheme.colorScheme.error
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // --- SPÉCIFICATIONS PRÉDÉFINIES ---
                            Text(
                                "Critères & Spécifications Prédéfinis (-/+)",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        "Configurez des critères personnalisés (ex: 'Matériaux' avec choix 'Métal, Plastique') pour remplir vos fiches d'un simple toucher.",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    
                                    var specNameInput by remember { mutableStateOf("") }
                                    var specValuesInput by remember { mutableStateOf("") }
                                    
                                    OutlinedTextField(
                                        value = specNameInput,
                                        onValueChange = { specNameInput = it },
                                        label = { Text("Nom du critère (ex: Matériaux, Marque, Usage)") },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true
                                    )
                                    
                                    OutlinedTextField(
                                        value = specValuesInput,
                                        onValueChange = { specValuesInput = it },
                                        label = { Text("Valeurs prédéfinies (séparées par des virgules)") },
                                        placeholder = { Text("ex: Métal, Plastique, Bois, Carton") },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true
                                    )
                                    
                                    Button(
                                        onClick = {
                                            if (specNameInput.isNotBlank()) {
                                                viewModel.addPredefinedSpec(specNameInput.trim(), specValuesInput.trim())
                                                specNameInput = ""
                                                specValuesInput = ""
                                            }
                                        },
                                        modifier = Modifier
                                            .align(Alignment.End)
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Text("Créer la spécification")
                                    }
                                    
                                    if (allPredefinedSpecs.isNotEmpty()) {
                                        Divider(modifier = Modifier.padding(vertical = 8.dp))
                                        Text("Vos critères configurés :", style = MaterialTheme.typography.labelSmall)
                                        allPredefinedSpecs.forEach { spec ->
                                            Surface(
                                                modifier = Modifier.fillMaxWidth(),
                                                color = MaterialTheme.colorScheme.background,
                                                shape = RoundedCornerShape(8.dp),
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(spec.specName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                                        Text("Propositions : ${spec.allowedValues}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                                                    }
                                                    IconButton(onClick = { viewModel.deletePredefinedSpec(spec) }) {
                                                        Icon(Icons.Default.Delete, contentDescription = "Supprimer", tint = MaterialTheme.colorScheme.error)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(24.dp))

                            // Gestion d'éradication
                            Text(
                                "Éradication complète",
                                style = MaterialTheme.typography.titleMedium.copy(color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f))
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        "Attention : cette action supprimera tous les produits, toutes les transactions financières et toute l'histoire de la base locale de manière irréversible.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )

                                    Button(
                                        onClick = {
                                            viewModel.wipeLocalDatabase()
                                            Toast.makeText(context, "Base vidée complètement !", Toast.LENGTH_SHORT).show()
                                            currentTab = 0
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                    ) {
                                        Text("Réinitialiser l'application (DANGER)")
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(100.dp))
                        }
                    }
                }
            }

            // Boutons d'ajouts flottants en bas dépendants de l'onglet
            if (currentTab == 0 && !showTrashOnly) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(tailoringFABPaddingValues())
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    FloatingActionButton(
                        onClick = {
                            activeDialogItem = null
                            activePrefilledBarcode = null
                            showItemDialog = true
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("add_item_fab")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Ajouter manuel")
                    }
                }
            }
        }
    }

    // Dialogue d'ajout d'une Catégorie personnalisée
    if (showCategoryDialog) {
        AlertDialog(
            onDismissRequest = { showCategoryDialog = false },
            title = { Text("Nouvelle Catégorie personnalisée") },
            text = {
                OutlinedTextField(
                    value = newCategoryName,
                    onValueChange = { newCategoryName = it },
                    label = { Text("Nom de la catégorie") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (newCategoryName.isNotBlank()) {
                        viewModel.addCategory(newCategoryName)
                        newCategoryName = ""
                        showCategoryDialog = false
                    }
                }) {
                    Text("Ajouter")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCategoryDialog = false }) {
                    Text("Annuler")
                }
            }
        )
    }

    // Dialogue d'ajout de stockage/session personnalisé
    if (showSessionDialog) {
        AlertDialog(
            onDismissRequest = { showSessionDialog = false },
            title = { Text("Créer une nouvelle session d'inventaire") },
            text = {
                OutlinedTextField(
                    value = newSessionName,
                    onValueChange = { newSessionName = it },
                    label = { Text("Nom de l'espace (ex: Bureau, Garage)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (newSessionName.isNotBlank()) {
                        viewModel.selectSession(newSessionName.trim())
                        newSessionName = ""
                        showSessionDialog = false
                    }
                }) {
                    Text("Créer")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSessionDialog = false }) {
                    Text("Annuler")
                }
            }
        )
    }

    // Dialogue d'Achat/Vente confirmation rapide ou validation après scan d'une touche
    activeTransactionItem?.let { item ->
        val dialogType = transactionDialogType
        if (dialogType == "CHOOSE") {
            // Choix multiple suite à validation de scan
            AlertDialog(
                onDismissRequest = { activeTransactionItem = null },
                title = { Text(item.name) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Catégorie : ${item.category}", style = MaterialTheme.typography.bodySmall)
                        Text("Stock actuel : ${item.currentQuantity}", style = MaterialTheme.typography.bodySmall)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Choisissez l'action rapide d'inventaire :")
                    }
                },
                confirmButton = {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            transactionDialogType = "BUY"
                            transactionQuantity = "1"
                            transactionPrice = item.buyingPrice.toString()
                        }) {
                            Text("Acheter (+1)")
                        }
                        Button(
                            onClick = {
                                transactionDialogType = "SELL"
                                transactionQuantity = "1"
                                transactionPrice = item.sellingPrice.toString()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                        ) {
                            Text("Vendre (-1)")
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        activeDialogItem = item
                        showItemDialog = true
                        activeTransactionItem = null
                    }) {
                        Text("Modifier l'article")
                    }
                }
            )
        } else if (dialogType == "BUY" || dialogType == "SELL") {
            // Saisie prix/quantité
            AlertDialog(
                onDismissRequest = { activeTransactionItem = null },
                title = { Text(if (dialogType == "BUY") "Confirmer l'Achat ✔" else "Confirmer la Vente 🛒") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "${item.name} (${item.category})",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )

                        Text(
                            text = "Stock actuel : ${item.currentQuantity} unités",
                            style = MaterialTheme.typography.bodyMedium
                        )

                        OutlinedTextField(
                            value = transactionQuantity,
                            onValueChange = { transactionQuantity = it.filter { c -> c.isDigit() } },
                            label = { Text("Quantité") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = transactionPrice,
                            onValueChange = { transactionPrice = it },
                            label = { Text("Prix unitaire (€)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                            supportingText = { Text("Sert à notre algorithme financier local.") }
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val qty = transactionQuantity.toIntOrNull()?.coerceAtLeast(1) ?: 1
                            val price = transactionPrice.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

                            if (dialogType == "BUY") {
                                viewModel.replenishItemWithPrice(item, qty, price)
                                Toast.makeText(context, "Acheter avec succès !", Toast.LENGTH_SHORT).show()
                            } else {
                                if (item.currentQuantity < qty) {
                                    Toast.makeText(context, "Stock insuffisant !", Toast.LENGTH_LONG).show()
                                } else {
                                    viewModel.sellItemWithPrice(item, qty, price)
                                    Toast.makeText(context, "Vente enregistrée avec succès !", Toast.LENGTH_SHORT).show()
                                }
                            }
                            activeTransactionItem = null
                        }
                    ) {
                        Text("Valider")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { activeTransactionItem = null }) {
                        Text("Annuler")
                    }
                }
            )
        }
    }

    // Dialog d'ajout/édition
    if (showItemDialog) {
        ItemDetailDialog(
            item = activeDialogItem,
            prefilledBarcode = activePrefilledBarcode,
            categories = allCategories,
            predefinedSpecs = allPredefinedSpecs,
            predefinedGroups = allPredefinedGroups,
            onDismiss = { showItemDialog = false },
            onSave = { savedItem ->
                if (activeDialogItem != null) {
                    viewModel.updateItem(savedItem)
                } else {
                    viewModel.addItem(savedItem)
                }
                showItemDialog = false
            }
        )
    }
}

/**
 * Alignement esthétique du bouton d'ajout vertical
 */
private fun tailoringFABPaddingValues(): PaddingValues {
    return PaddingValues(bottom = 56.dp)
}

/**
 * Carte de consommable M3 enrichie pour inclure la Corbeille (Restore)
 */
@Composable
fun ConsumableItemCard(
    item: ConsumableItem,
    prediction: PredictionResult,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onReplenish: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onRestore: () -> Unit = {}
) {
    val statusColor = when (prediction.urgency) {
        Urgency.CRITICAL -> Color(0xFFD32F2F)
        Urgency.WARNING -> Color(0xFFEF6C00)
        Urgency.NORMAL -> Color(0xFF388E3C)
        else -> Color(0xFF388E3C)
    }

    val statusBackground = when (prediction.urgency) {
        Urgency.CRITICAL -> Color(0xFFFFEBEE)
        Urgency.WARNING -> Color(0xFFFFF3E0)
        Urgency.NORMAL -> Color(0xFFE8F5E9)
        else -> Color(0xFFE8F5E9)
    }

    val statusTextShort = when {
        item.isInTrash -> "CORBEILLE"
        prediction.urgency == Urgency.CRITICAL -> "RUPTURE"
        prediction.urgency == Urgency.WARNING -> "ALERTE"
        else -> "OK"
    }

    val itemColor = remember(item.color) {
        if (item.color.isNotBlank()) {
            try { Color(android.graphics.Color.parseColor(item.color)) } catch (e: Exception) { Color.Transparent }
        } else { Color.Transparent }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onEdit() }
            .testTag("item_card_${item.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = if (itemColor != Color.Transparent) BorderStroke(1.5.dp, itemColor) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Nom + Catégorie + Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (itemColor != Color.Transparent) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(itemColor)
                            )
                        }
                        Text(
                            text = item.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (item.groupName != "Aucun" && item.groupName.isNotBlank()) {
                            SuggestionChip(
                                onClick = {},
                                label = { Text(item.groupName, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.height(18.dp)
                            )
                        }
                    }
                    Text(
                        text = "Catégorie : ${item.category}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                    )

                    if (item.description.isNotBlank()) {
                        Text(
                            text = item.description,
                            style = MaterialTheme.typography.bodySmall.copy(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }

                    // Spécifications de produit sous forme de badges
                    val parsedSpecs = remember(item.customSpecs) {
                        val map = mutableMapOf<String, String>()
                        try {
                            if (!item.customSpecs.isNullOrBlank()) {
                                val json = org.json.JSONObject(item.customSpecs)
                                json.keys().forEach { key ->
                                    map[key] = json.getString(key)
                                }
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                        map
                    }

                    if (parsedSpecs.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            parsedSpecs.forEach { (specKey, specVal) ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(
                                        text = "$specKey: $specVal",
                                        style = MaterialTheme.typography.labelSmall,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Badge Tricolore
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (item.isInTrash) MaterialTheme.colorScheme.surfaceVariant else statusBackground)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (item.isInTrash) Color.Gray else statusColor)
                        )
                        Text(
                            text = statusTextShort,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (item.isInTrash) Color.Gray else statusColor
                        )
                    }
                }
            }

            // Estimation locale
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                    .padding(6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    "🔮 Prédiction :",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = prediction.statusText,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (item.isInTrash) Color.Gray else Color(android.graphics.Color.parseColor("#" + prediction.textColorHex)),
                    fontWeight = FontWeight.Medium
                )
            }

            // Prix unitaires d'achats ou de reventes enregistrés
            if (item.buyingPrice > 0 || item.sellingPrice > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (item.buyingPrice > 0) {
                        Text(
                            "Achat : ${String.format(Locale.getDefault(), "%.2f", item.buyingPrice)} €/u",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }
                    if (item.sellingPrice > 0) {
                        Text(
                            "Revente : ${String.format(Locale.getDefault(), "%.2f", item.sellingPrice)} €/u",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        )
                    }
                }
            }

            // Actions d'incrément et de vente rapide OU boutons de recyclage
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (item.isInTrash) {
                    // Si l'objet est dans la corbeille, on propose deux actions uniques : Restaurer ou Supprimer definitivement
                    TextButton(
                        onClick = onRestore,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Text("Restaurer l'article")
                    }

                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Effacer définitivement l'article",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                } else {
                    // Commandes d'achats/ventes normales
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Envoyer à la poubelle",
                            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Vente -1 (Décrémente l'inventaire)
                        IconButton(
                            onClick = onDecrement,
                            enabled = item.currentQuantity > 0,
                            modifier = Modifier
                                .size(32.dp)
                                .background(
                                    color = if (item.currentQuantity > 0) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    shape = CircleShape
                                )
                        ) {
                            Text(
                                "-",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (item.currentQuantity > 0) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                            )
                        }

                        // Quantité en valeur noire
                        Text(
                            text = item.currentQuantity.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.primary
                        )

                        // Achat rapide +1
                        IconButton(
                            onClick = onIncrement,
                            modifier = Modifier
                                .size(32.dp)
                                .background(color = MaterialTheme.colorScheme.primaryContainer, shape = CircleShape)
                        ) {
                            Text(
                                "+",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }

                        // Lot de 5 rapide
                        Button(
                            onClick = onReplenish,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("🛒 +5", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
