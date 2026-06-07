package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.ConsumableItem
import com.example.data.PredefinedGroup
import com.example.data.PredefinedSpec
import org.json.JSONObject
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ItemDetailDialog(
    item: ConsumableItem?, // Nul si ajout d'un nouvel article sans code-barres de départ
    prefilledBarcode: String? = null,
    categories: List<String>,
    predefinedSpecs: List<PredefinedSpec> = emptyList(),
    predefinedGroups: List<PredefinedGroup> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (ConsumableItem) -> Unit
) {
    var name by remember { mutableStateOf(item?.name ?: "") }
    var currentQuantity by remember { mutableStateOf(item?.currentQuantity?.toString() ?: "1") }
    
    // Attributs avancés (piliers du bouton + dépliant)
    var isDetailsExpanded by remember { mutableStateOf(false) }
    
    var selectedCategory by remember { mutableStateOf(item?.category ?: categories.firstOrNull() ?: "Autre") }
    var minThreshold by remember { mutableStateOf(item?.minThreshold?.toString() ?: "2") }
    var purchaseFrequencyDays by remember { mutableStateOf(item?.purchaseFrequencyDays?.toString() ?: "30") }
    var buyingPrice by remember { mutableStateOf(item?.buyingPrice?.toString() ?: "0.0") }
    var sellingPrice by remember { mutableStateOf(item?.sellingPrice?.toString() ?: "0.0") }
    var groupName by remember { mutableStateOf(item?.groupName ?: "Aucun") }
    var colorHex by remember { mutableStateOf(item?.color ?: "") }
    var description by remember { mutableStateOf(item?.description ?: "") }

    // Spécifications dynamiques : Charger les anciennes valeurs depuis JSON
    val initialSpecsMap = remember(item) {
        val map = mutableMapOf<String, String>()
        try {
            if (!item?.customSpecs.isNullOrBlank()) {
                val json = JSONObject(item!!.customSpecs)
                json.keys().forEach { key ->
                    map[key] = json.getString(key)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        map
    }
    
    val customSpecsStateBySpecName = remember { mutableStateMapOf<String, String>().apply { putAll(initialSpecsMap) } }

    var categoryDropdownExpanded by remember { mutableStateOf(false) }
    var groupDropdownExpanded by remember { mutableStateOf(false) }
    var nameError by remember { mutableStateOf(false) }

    val isEditMode = item != null

    // Palette de couleurs de badges
    val colorBadges = listOf(
        "Aucun" to "",
        "Rouge" to "#FF8A80",
        "Orange" to "#FFD180",
        "Jaune" to "#FFE082",
        "Vert" to "#A7FFEB",
        "Bleu" to "#80D8FF",
        "Violet" to "#EA80FC",
        "Rose" to "#FF80AB",
        "Ardoise" to "#CFD8DC"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                onClick = {
                    if (name.isBlank()) {
                        nameError = true
                        return@Button
                    }
                    val qty = currentQuantity.toIntOrNull()?.coerceAtLeast(0) ?: 1
                    val threshold = minThreshold.toIntOrNull()?.coerceAtLeast(0) ?: 2
                    val freq = purchaseFrequencyDays.toIntOrNull()?.coerceAtLeast(1) ?: 30
                    val bPrice = buyingPrice.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    val sPrice = sellingPrice.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0

                    val finalId = item?.id ?: prefilledBarcode ?: "MANUAL_${UUID.randomUUID()}"
                    
                    // Sérialisation des specifications dynamiques en JSON
                    val specsJson = JSONObject()
                    customSpecsStateBySpecName.forEach { (key, valString) ->
                        if (valString.isNotBlank()) {
                            specsJson.put(key, valString.trim())
                        }
                    }

                    val savedItem = ConsumableItem(
                        id = finalId,
                        name = name.trim(),
                        category = selectedCategory,
                        currentQuantity = qty,
                        minThreshold = threshold,
                        purchaseFrequencyDays = freq,
                        lastPurchasedDate = item?.lastPurchasedDate ?: System.currentTimeMillis(),
                        buyingPrice = bPrice,
                        sellingPrice = sPrice,
                        groupName = if (groupName.isBlank()) "Aucun" else groupName.trim(),
                        sessionId = item?.sessionId ?: "Perso",
                        isInTrash = item?.isInTrash ?: false,
                        color = colorHex,
                        description = description.trim(),
                        customSpecs = specsJson.toString()
                    )
                    onSave(savedItem)
                },
                modifier = Modifier
                    .testTag("save_item_button")
                    .heightIn(min = 48.dp) // Accessibility touch target
            ) {
                Text(if (isEditMode) "Enregistrer" else "Ajouter")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .testTag("cancel_item_button")
                    .heightIn(min = 48.dp) // Accessibility touch target
            ) {
                Text("Annuler")
            }
        },
        title = {
            Text(
                text = if (isEditMode) "Modifier l'article" else "Nouvel Article",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()) // Empêche l'overflow d'affichage sur les petits écrans
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Info Code-barres s'il y en a un
                val displayedBarcode = item?.id ?: prefilledBarcode
                if (displayedBarcode != null && !displayedBarcode.startsWith("MANUAL_")) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info, 
                                contentDescription = "Scanné", 
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Code : $displayedBarcode",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                // 1. Nom de l'article (Toujours visible)
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (it.isNotBlank()) nameError = false
                    },
                    label = { Text("Nom de l'article *") },
                    isError = nameError,
                    supportingText = { if (nameError) Text("Le nom est obligatoire") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("item_name_input"),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    )
                )

                // 2. Quantité de départ (Toujours visible)
                OutlinedTextField(
                    value = currentQuantity,
                    onValueChange = { currentQuantity = it.filter { char -> char.isDigit() } },
                    label = { Text("Quantité") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("item_quantity_input"),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Bouton Dépliant / Accordéon de Détails (+)
                Card(
                    onClick = { isDetailsExpanded = !isDetailsExpanded },
                    colors = CardDefaults.cardColors(
                        containerColor = if (isDetailsExpanded) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp) // Accessibility touch target
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isDetailsExpanded) "Spécifications & Détails (Masquer)" else "Spécifications & Détails (+)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isDetailsExpanded) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Icon(
                            imageVector = if (isDetailsExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = "Basculer les détails",
                            tint = if (isDetailsExpanded) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Section dépliante (+)
                AnimatedVisibility(
                    visible = isDetailsExpanded,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Divider(modifier = Modifier.padding(vertical = 4.dp))

                        // A. Sélection de couleur de badge personnalisé
                        Text(
                            text = "Couleur de badge",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            colorBadges.forEach { (name, hex) ->
                                val badgeColor = if (hex.isNotEmpty()) Color(android.graphics.Color.parseColor(hex)) else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                val isSelected = colorHex == hex
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(badgeColor)
                                        .border(
                                            border = BorderStroke(
                                                width = if (isSelected) 3.dp else 1.dp,
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent
                                            ),
                                            shape = CircleShape
                                        )
                                        .clickable(
                                            onClickLabel = "Choisir la couleur $name"
                                        ) { colorHex = hex }
                                ) {
                                    if (hex.isEmpty()) {
                                        Text("/", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }

                        // B. Description de l'article
                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it },
                            label = { Text("Description") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2,
                            maxLines = 4,
                            placeholder = { Text("Ex: Description, saveur, parfum...") }
                        )

                        // C. Sélecteur de Catégorie (Dropdown)
                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = selectedCategory,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Catégorie") },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { categoryDropdownExpanded = !categoryDropdownExpanded },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Default.ArrowDropDown, contentDescription = "Sélecteur de catégorie")
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { categoryDropdownExpanded = true }
                                    .testTag("item_category_input")
                            )
                            DropdownMenu(
                                expanded = categoryDropdownExpanded,
                                onDismissRequest = { categoryDropdownExpanded = false }
                            ) {
                                categories.forEach { category ->
                                    DropdownMenuItem(
                                        text = { Text(category) },
                                        onClick = {
                                            selectedCategory = category
                                            categoryDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        // D. Groupe / Emplacement (avec dropdown de suggestions si des groupes existent)
                        Box(modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = groupName,
                                onValueChange = { groupName = it },
                                label = { Text("Groupe / Emplacement") },
                                trailingIcon = {
                                    if (predefinedGroups.isNotEmpty()) {
                                        IconButton(
                                            onClick = { groupDropdownExpanded = !groupDropdownExpanded },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(Icons.Default.ArrowDropDown, contentDescription = "Sélecteur d'emplacement")
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("item_group_input"),
                                singleLine = true,
                                placeholder = { Text("Ex: Cuisine, Garage, Cellier...") }
                            )
                            
                            if (predefinedGroups.isNotEmpty()) {
                                DropdownMenu(
                                    expanded = groupDropdownExpanded,
                                    onDismissRequest = { groupDropdownExpanded = false }
                                ) {
                                    predefinedGroups.forEach { grp ->
                                        DropdownMenuItem(
                                            text = { Text(grp.groupName) },
                                            onClick = {
                                                groupName = grp.groupName
                                                groupDropdownExpanded = false
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { Text("Aucun") },
                                        onClick = {
                                            groupName = "Aucun"
                                            groupDropdownExpanded = false
                                        }
                                    )
                                }
                            }
                        }

                        // E. Ligne Stock critique (Threshold) + Fréquence
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = minThreshold,
                                onValueChange = { minThreshold = it.filter { char -> char.isDigit() } },
                                label = { Text("Alerte Stock ≤") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1.5f)
                                    .testTag("item_threshold_input"),
                                singleLine = true
                            )

                            OutlinedTextField(
                                value = purchaseFrequencyDays,
                                onValueChange = { purchaseFrequencyDays = it.filter { char -> char.isDigit() } },
                                label = { Text("Fréquence (Jours)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .weight(1.5f)
                                    .testTag("item_frequency_input"),
                                singleLine = true
                            )
                        }

                        // F. Prix d'Achat + Prix de Vente
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = buyingPrice,
                                onValueChange = { buyingPrice = it },
                                label = { Text("Prix Achat (€)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("item_buying_price_input"),
                                singleLine = true
                            )

                            OutlinedTextField(
                                value = sellingPrice,
                                onValueChange = { sellingPrice = it },
                                label = { Text("Prix Vente (€)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("item_selling_price_input"),
                                singleLine = true
                            )
                        }

                        // G. Spécifications dynamiques prédéfinies configurées en Paramètres !
                        if (predefinedSpecs.isNotEmpty()) {
                            Text(
                                text = "Spécifications Prédéfinies",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 4.dp)
                            )

                            predefinedSpecs.forEach { spec ->
                                var specValue by remember {
                                    mutableStateOf(customSpecsStateBySpecName[spec.specName] ?: "")
                                }
                                
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .padding(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    OutlinedTextField(
                                        value = specValue,
                                        onValueChange = {
                                            specValue = it
                                            customSpecsStateBySpecName[spec.specName] = it
                                        },
                                        label = { Text(spec.specName) },
                                        modifier = Modifier.fillMaxWidth(),
                                        singleLine = true
                                    )

                                    // Liste à puces de valeurs prédéfinies cliquables ! ("éviter d'écrire")
                                    val valuesList = remember(spec.allowedValues) {
                                        spec.allowedValues.split(",")
                                            .map { it.trim() }
                                            .filter { it.isNotBlank() }
                                    }

                                    if (valuesList.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState())
                                                .padding(vertical = 2.dp),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            valuesList.forEach { valChoice ->
                                                val chipSelected = specValue.trim() == valChoice
                                                Surface(
                                                    onClick = {
                                                        specValue = valChoice
                                                        customSpecsStateBySpecName[spec.specName] = valChoice
                                                    },
                                                    color = if (chipSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                                    contentColor = if (chipSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                                    shape = RoundedCornerShape(16.dp),
                                                    border = BorderStroke(
                                                        width = 1.dp,
                                                        color = if (chipSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                                    ),
                                                    modifier = Modifier.heightIn(min = 32.dp) // Touch helper
                                                ) {
                                                    Box(
                                                        contentAlignment = Alignment.Center,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                                    ) {
                                                        Text(valChoice, style = MaterialTheme.typography.bodySmall)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    )
}
