package com.eltitan.admin.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eltitan.admin.data.PaymentMethods
import com.eltitan.admin.data.Product
import com.eltitan.admin.data.Sale
import com.eltitan.admin.data.SaleItem
import com.eltitan.admin.data.SaleStatus
import com.eltitan.admin.data.WhatsAppOrderParser
import com.eltitan.admin.ui.theme.*
import com.eltitan.admin.ui.viewmodel.ProductViewModel
import com.eltitan.admin.ui.viewmodel.SaleViewModel
import java.text.Normalizer

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SaleFormScreen(
    saleViewModel: SaleViewModel,
    productViewModel: ProductViewModel,
    saleId: String?,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val clipboardManager = LocalClipboardManager.current

    val sales by saleViewModel.sales.collectAsStateWithLifecycle()
    val products by productViewModel.products.collectAsStateWithLifecycle()
    val isSaving by saleViewModel.isSaving.collectAsStateWithLifecycle()

    val existingSale = remember(sales, saleId) {
        if (!saleId.isNullOrBlank()) sales.find { it.id == saleId } else null
    }

    var customerName by remember { mutableStateOf("") }
    var customerContact by remember { mutableStateOf("") }
    var items by remember { mutableStateOf<List<SaleItem>>(emptyList()) }
    var discountText by remember { mutableStateOf("") }
    var shippingText by remember { mutableStateOf("") }
    var paidAmountText by remember { mutableStateOf("") }
    var paymentMethod by remember { mutableStateOf("Transferencia") }
    var deliveryMethod by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(SaleStatus.PENDING) }
    var notes by remember { mutableStateOf("") }

    var showWhatsAppPasteDialog by remember { mutableStateOf(false) }
    var whatsAppPasteText by remember { mutableStateOf("") }
    var showCatalogPicker by remember { mutableStateOf(false) }
    var showManualItemDialog by remember { mutableStateOf(false) }
    var editingItemIndex by remember { mutableStateOf<Int?>(null) }
    var showUnsavedDialog by remember { mutableStateOf(false) }

    LaunchedEffect(existingSale) {
        existingSale?.let { s ->
            customerName = s.customerName
            customerContact = s.customerContact
            items = s.items
            discountText = formatNumericInput(s.discount)
            shippingText = formatNumericInput(s.shipping)
            paidAmountText = formatNumericInput(s.paidAmount)
            paymentMethod = s.paymentMethod
            deliveryMethod = s.deliveryMethod
            status = s.status
            notes = s.notes
        }
    }

    // Sugerencias de clientas anteriores (nombre -> último contacto)
    val knownCustomers = remember(sales) {
        val map = linkedMapOf<String, String>()
        sales.forEach { sale ->
            val name = sale.customerName.trim()
            if (name.isNotBlank() && !map.containsKey(name)) {
                map[name] = sale.customerContact.trim()
            }
        }
        map
    }

    val customerSuggestions = remember(customerName, knownCustomers) {
        val query = customerName.trim().normalizeForFormSearch()
        if (query.isBlank()) {
            knownCustomers.keys.take(5).toList()
        } else {
            knownCustomers.keys
                .filter { it.normalizeForFormSearch().contains(query) && !it.equals(customerName.trim(), ignoreCase = true) }
                .take(5)
        }
    }

    val discount = discountText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val shipping = shippingText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val itemsSubtotal = items.sumOf { it.subtotal }
    val total = (itemsSubtotal - discount + shipping).coerceAtLeast(0.0)
    val paidAmount = when (status) {
        SaleStatus.PENDING -> (paidAmountText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, total)
        SaleStatus.PAID, SaleStatus.DELIVERED -> total
    }
    val remaining = (total - paidAmount).coerceAtLeast(0.0)

    val hasUnsavedChanges = remember(
        customerName, customerContact, items, discountText, shippingText, paidAmountText, paymentMethod, deliveryMethod, status, notes, existingSale
    ) {
        if (existingSale == null) {
            customerName.isNotBlank() || items.isNotEmpty() || notes.isNotBlank()
        } else {
            customerName != existingSale.customerName ||
                customerContact != existingSale.customerContact ||
                items != existingSale.items ||
                discountText != formatNumericInput(existingSale.discount) ||
                shippingText != formatNumericInput(existingSale.shipping) ||
                paidAmountText != formatNumericInput(existingSale.paidAmount) ||
                paymentMethod != existingSale.paymentMethod ||
                deliveryMethod != existingSale.deliveryMethod ||
                status != existingSale.status ||
                notes != existingSale.notes
        }
    }

    BackHandler(enabled = hasUnsavedChanges) {
        showUnsavedDialog = true
    }

    val scrollState = rememberScrollState()
    val isBottomSaveVisible by remember {
        derivedStateOf {
            scrollState.maxValue == 0 || (scrollState.maxValue - scrollState.value) <= 180
        }
    }

    val submitSale: () -> Unit = {
        focusManager.clearFocus()
        if (customerName.isBlank()) {
            Toast.makeText(context, "Indicá el nombre de la clienta", Toast.LENGTH_SHORT).show()
        } else if (items.isEmpty()) {
            Toast.makeText(context, "Agregá al menos un producto a la venta", Toast.LENGTH_SHORT).show()
        } else {
            val finalSale = Sale(
                id = existingSale?.id ?: "",
                customerName = customerName.trim(),
                customerContact = customerContact.trim(),
                items = items,
                discount = discount,
                shipping = shipping,
                paidAmount = paidAmount,
                paymentMethod = paymentMethod,
                deliveryMethod = deliveryMethod.trim(),
                status = status,
                notes = notes.trim(),
                createdAt = existingSale?.createdAt ?: System.currentTimeMillis()
            )
            saleViewModel.saveSale(finalSale) {
                onNavigateBack()
            }
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Text(
                        text = if (existingSale == null) "Nueva Venta" else "Editar Venta",
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = InkBlack
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (hasUnsavedChanges) showUnsavedDialog = true else onNavigateBack()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Volver",
                            tint = PrimaryCoral
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = Color.Transparent)
            )
        },
        floatingActionButton = {
            AnimatedVisibility(
                visible = !isBottomSaveVisible && !isSaving,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut()
            ) {
                ExtendedFloatingActionButton(
                    onClick = submitSale,
                    containerColor = PrimaryCoral,
                    contentColor = Color.White,
                    shape = PillShape,
                    icon = { Icon(Icons.Default.Check, contentDescription = null) },
                    text = {
                        Text(
                            text = if (existingSale == null) "Registrar" else "Guardar",
                            fontWeight = FontWeight.Bold
                        )
                    }
                )
            }
        },
        containerColor = Color.Transparent,
        modifier = modifier
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Botón destacado para pegar pedido de WhatsApp
            OutlinedButton(
                onClick = {
                    whatsAppPasteText = clipboardManager.getText()?.text.orEmpty()
                    showWhatsAppPasteDialog = true
                },
                modifier = Modifier.fillMaxWidth().testTag("paste_whatsapp_order_button"),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, PrimaryCoral.copy(alpha = 0.5f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.White.copy(alpha = 0.75f),
                    contentColor = InkBlack
                )
            ) {
                Icon(Icons.Default.Send, contentDescription = null, tint = Color(0xFF25D366), modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Pegar pedido de WhatsApp", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }

            // Sección Clienta
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.65f)),
                shape = GlassCardShape,
                border = BorderStroke(1.dp, LineDivider)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "CLIENTA",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = InkBlack,
                        letterSpacing = 0.5.sp
                    )
                    OutlinedTextField(
                        value = customerName,
                        onValueChange = { customerName = it },
                        label = { Text("Nombre de la clienta", fontWeight = FontWeight.Bold) },
                        placeholder = { Text("ej: Sofía Pérez") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("sale_customer_name"),
                        colors = saleFieldColors(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    if (customerSuggestions.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(customerSuggestions, key = { it }) { suggestedName ->
                                Surface(
                                    onClick = {
                                        customerName = suggestedName
                                        knownCustomers[suggestedName]?.takeIf { it.isNotBlank() }?.let {
                                            customerContact = it
                                        }
                                    },
                                    color = ChipBg,
                                    shape = PillShape
                                ) {
                                    Text(
                                        text = suggestedName,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = InkBlack,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = customerContact,
                        onValueChange = { customerContact = it },
                        label = { Text("WhatsApp o Instagram (Opcional)", fontWeight = FontWeight.Bold) },
                        placeholder = { Text("ej: 54911... o @sofia") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = saleFieldColors(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            // Sección Productos vendidos
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.65f)),
                shape = GlassCardShape,
                border = BorderStroke(1.dp, LineDivider)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "PRODUCTOS (${items.sumOf { it.quantity }})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = InkBlack,
                        letterSpacing = 0.5.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showCatalogPicker = true },
                            modifier = Modifier.weight(1f).testTag("add_catalog_item_button"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryCoral, contentColor = Color.White)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Del catálogo", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { showManualItemDialog = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, PrimaryCoral.copy(alpha = 0.45f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = InkBlack)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp), tint = PrimaryCoral)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Ítem manual", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }

                    if (items.isEmpty()) {
                        Text(
                            text = "Agregá productos del catálogo o pegá el pedido de WhatsApp arriba.",
                            fontSize = 12.sp,
                            color = SoftInk
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items.forEachIndexed { index, item ->
                                Surface(
                                    color = CreamFieldBg,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, LineDivider),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp).fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                            Text(
                                                text = item.productName,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = InkBlack,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (item.variant.isNotBlank()) {
                                                Text(
                                                    text = item.variant,
                                                    fontSize = 11.sp,
                                                    color = PrimaryCoral,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                            Text(
                                                text = "${formatSaleCurrency(item.unitPrice)} c/u · Subtotal ${formatSaleCurrency(item.subtotal)}",
                                                fontSize = 11.sp,
                                                color = SoftInk,
                                                modifier = Modifier.clickable { editingItemIndex = index }
                                            )
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Surface(
                                                onClick = {
                                                    if (item.quantity > 1) {
                                                        items = items.toMutableList().apply {
                                                            this[index] = item.copy(quantity = item.quantity - 1)
                                                        }
                                                    } else {
                                                        items = items.filterIndexed { i, _ -> i != index }
                                                    }
                                                },
                                                shape = PillShape,
                                                color = Color.White
                                            ) {
                                                Text("−", fontWeight = FontWeight.Bold, color = InkBlack, modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp))
                                            }
                                            Text(
                                                text = "${item.quantity}",
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                color = InkBlack,
                                                modifier = Modifier.padding(horizontal = 4.dp)
                                            )
                                            Surface(
                                                onClick = {
                                                    items = items.toMutableList().apply {
                                                        this[index] = item.copy(quantity = item.quantity + 1)
                                                    }
                                                },
                                                shape = PillShape,
                                                color = PrimaryCoral
                                            ) {
                                                Text("+", fontWeight = FontWeight.Bold, color = Color.White, modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Descuento y envío
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = discountText,
                            onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d*$"))) discountText = it },
                            label = { Text("Descuento", fontSize = 12.sp) },
                            prefix = { Text("$ ", fontWeight = FontWeight.Bold, color = InkBlack) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            colors = saleFieldColors(),
                            shape = RoundedCornerShape(10.dp)
                        )
                        OutlinedTextField(
                            value = shippingText,
                            onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d*$"))) shippingText = it },
                            label = { Text("Envío", fontSize = 12.sp) },
                            prefix = { Text("$ ", fontWeight = FontWeight.Bold, color = InkBlack) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            colors = saleFieldColors(),
                            shape = RoundedCornerShape(10.dp)
                        )
                    }

                    Surface(
                        color = PrimaryCoral.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val totalCost = items.sumOf { it.totalCost }
                        val hasCost = items.any { it.unitCost > 0.0 }
                        val saleProfit = itemsSubtotal - discount - totalCost
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("TOTAL DE LA VENTA", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = SoftInk)
                                Text(
                                    text = formatSaleCurrency(total),
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = InkBlack
                                )
                            }
                            if (hasCost) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Costo: ${formatSaleCurrency(totalCost)}",
                                        fontSize = 11.sp,
                                        color = SoftInk
                                    )
                                    Text(
                                        text = "Tu ganancia: ${formatSaleCurrency(saleProfit)}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (saleProfit >= 0.0) Color(0xFF2E7D4F) else MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Sección Pago y Estado
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = 0.65f)),
                shape = GlassCardShape,
                border = BorderStroke(1.dp, LineDivider)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "PAGO Y ESTADO",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = InkBlack,
                        letterSpacing = 0.5.sp
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PaymentMethods.ALL.forEach { method ->
                            val selected = paymentMethod == method
                            FilterChip(
                                selected = selected,
                                onClick = { paymentMethod = method },
                                label = { Text(method, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PrimaryCoral,
                                    selectedLabelColor = Color.White,
                                    containerColor = Color.White,
                                    labelColor = InkBlack
                                ),
                                shape = PillShape
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SaleStatus.entries.forEach { option ->
                            val selected = status == option
                            FilterChip(
                                selected = selected,
                                onClick = { status = option },
                                label = { Text(option.label, fontSize = 12.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PrimaryCoral,
                                    selectedLabelColor = Color.White,
                                    containerColor = Color.White,
                                    labelColor = InkBlack
                                ),
                                shape = PillShape,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    if (status == SaleStatus.PENDING) {
                        OutlinedTextField(
                            value = paidAmountText,
                            onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d*$"))) paidAmountText = it },
                            label = { Text("Seña / Pago parcial (Opcional)", fontWeight = FontWeight.Bold) },
                            placeholder = { Text("0") },
                            prefix = { Text("$ ", fontWeight = FontWeight.Bold, color = InkBlack) },
                            supportingText = {
                                if (total > 0.0) {
                                    Text(
                                        text = "Resta cobrar: ${formatSaleCurrency(remaining)}",
                                        color = AccentCoral,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                            colors = saleFieldColors(),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }

                    OutlinedTextField(
                        value = deliveryMethod,
                        onValueChange = { deliveryMethod = it },
                        label = { Text("Entrega (Opcional)", fontWeight = FontWeight.Bold) },
                        placeholder = { Text("ej: Retira viernes, Envío por moto") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = saleFieldColors(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notas (Opcional)", fontWeight = FontWeight.Bold) },
                        placeholder = { Text("ej: Pidió bolsita de regalo") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                        colors = saleFieldColors(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            }

            Button(
                onClick = submitSale,
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_sale_button"),
                shape = PillShape,
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryCoral, contentColor = Color.White)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Guardando...", fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Default.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (existingSale == null) "Registrar Venta" else "Guardar Cambios",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    // Diálogo: Pegar pedido de WhatsApp
    if (showWhatsAppPasteDialog) {
        AlertDialog(
            onDismissRequest = { showWhatsAppPasteDialog = false },
            title = { Text("Pegar pedido de WhatsApp", fontWeight = FontWeight.Bold, color = InkBlack) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Pegá el mensaje que te mandó la clienta desde la web y la app carga los productos sola.",
                        fontSize = 12.sp,
                        color = SoftInk
                    )
                    OutlinedTextField(
                        value = whatsAppPasteText,
                        onValueChange = { whatsAppPasteText = it },
                        placeholder = { Text("- *Set de Globos Metalizados* (Dorado) x2: $ 25.000") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth(),
                        colors = saleFieldColors(),
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = WhatsAppOrderParser.parse(whatsAppPasteText, products)
                        if (parsed.items.isEmpty()) {
                            Toast.makeText(context, "No se detectaron productos en ese texto", Toast.LENGTH_SHORT).show()
                        } else {
                            items = items + parsed.items
                            parsed.paymentMethod?.let { paymentMethod = it }
                            parsed.deliveryMethod?.let { deliveryMethod = it }
                            showWhatsAppPasteDialog = false
                            Toast.makeText(context, "Se cargaron ${parsed.items.size} productos", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryCoral, contentColor = Color.White)
                ) { Text("Cargar pedido", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showWhatsAppPasteDialog = false }) {
                    Text("Cancelar", color = SoftInk)
                }
            },
            containerColor = Color.White,
            shape = GlassCardShape
        )
    }

    // Diálogo: Elegir producto del catálogo
    if (showCatalogPicker) {
        CatalogProductPickerDialog(
            products = products,
            onDismiss = { showCatalogPicker = false },
            onProductSelected = { product, variant ->
                val existingIndex = items.indexOfFirst {
                    it.productId == product.id && it.variant.equals(variant, ignoreCase = true)
                }
                items = if (existingIndex >= 0) {
                    items.toMutableList().apply {
                        val current = this[existingIndex]
                        this[existingIndex] = current.copy(quantity = current.quantity + 1)
                    }
                } else {
                    items + SaleItem(
                        productId = product.id,
                        productName = product.name,
                        variant = variant,
                        quantity = 1,
                        unitPrice = product.price,
                        unitCost = product.costPrice
                    )
                }
                showCatalogPicker = false
            }
        )
    }

    // Diálogo: Agregar ítem manual
    if (showManualItemDialog) {
        var manualName by remember { mutableStateOf("") }
        var manualVariant by remember { mutableStateOf("") }
        var manualPrice by remember { mutableStateOf("") }
        var manualCost by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showManualItemDialog = false },
            title = { Text("Agregar ítem manual", fontWeight = FontWeight.Bold, color = InkBlack) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = manualName,
                        onValueChange = { manualName = it },
                        label = { Text("Producto") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = saleFieldColors(),
                        shape = RoundedCornerShape(10.dp)
                    )
                    OutlinedTextField(
                        value = manualVariant,
                        onValueChange = { manualVariant = it },
                        label = { Text("Color / variante (Opcional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = saleFieldColors(),
                        shape = RoundedCornerShape(10.dp)
                    )
                    OutlinedTextField(
                        value = manualPrice,
                        onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d*$"))) manualPrice = it },
                        label = { Text("Precio de venta") },
                        prefix = { Text("$ ", fontWeight = FontWeight.Bold) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth(),
                        colors = saleFieldColors(),
                        shape = RoundedCornerShape(10.dp)
                    )
                    OutlinedTextField(
                        value = manualCost,
                        onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d*$"))) manualCost = it },
                        label = { Text("Mi costo (Opcional)") },
                        prefix = { Text("$ ", fontWeight = FontWeight.Bold) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                        modifier = Modifier.fillMaxWidth(),
                        colors = saleFieldColors(),
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            },
            confirmButton = {
                val parsedPrice = manualPrice.toDoubleOrNull() ?: 0.0
                val parsedCost = manualCost.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                Button(
                    onClick = {
                        items = items + SaleItem(
                            productName = manualName.trim(),
                            variant = manualVariant.trim(),
                            quantity = 1,
                            unitPrice = parsedPrice,
                            unitCost = parsedCost
                        )
                        showManualItemDialog = false
                    },
                    enabled = manualName.isNotBlank() && parsedPrice > 0.0,
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryCoral, contentColor = Color.White)
                ) { Text("Agregar", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showManualItemDialog = false }) {
                    Text("Cancelar", color = SoftInk)
                }
            },
            containerColor = Color.White,
            shape = GlassCardShape
        )
    }

    // Diálogo: Editar precio y costo unitario de un ítem
    editingItemIndex?.let { index ->
        val item = items.getOrNull(index)
        if (item != null) {
            var priceEdit by remember(index) { mutableStateOf(formatNumericInput(item.unitPrice)) }
            var costEdit by remember(index) { mutableStateOf(formatNumericInput(item.unitCost)) }
            AlertDialog(
                onDismissRequest = { editingItemIndex = null },
                title = { Text("Precio y costo", fontWeight = FontWeight.Bold, color = InkBlack) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(item.productName, fontSize = 13.sp, color = SoftInk)
                        OutlinedTextField(
                            value = priceEdit,
                            onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d*$"))) priceEdit = it },
                            label = { Text("Precio de venta") },
                            prefix = { Text("$ ", fontWeight = FontWeight.Bold) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                            colors = saleFieldColors(),
                            shape = RoundedCornerShape(10.dp)
                        )
                        OutlinedTextField(
                            value = costEdit,
                            onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d*$"))) costEdit = it },
                            label = { Text("Mi costo (Privado)") },
                            prefix = { Text("$ ", fontWeight = FontWeight.Bold) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth(),
                            colors = saleFieldColors(),
                            shape = RoundedCornerShape(10.dp)
                        )
                    }
                },
                confirmButton = {
                    val parsedPrice = priceEdit.toDoubleOrNull()
                    val parsedCost = costEdit.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                    Button(
                        onClick = {
                            if (parsedPrice != null && parsedPrice >= 0.0) {
                                items = items.toMutableList().apply {
                                    this[index] = item.copy(unitPrice = parsedPrice, unitCost = parsedCost)
                                }
                                editingItemIndex = null
                            }
                        },
                        enabled = parsedPrice != null && parsedPrice >= 0.0,
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryCoral, contentColor = Color.White)
                    ) { Text("Aplicar", fontWeight = FontWeight.Bold) }
                },
                dismissButton = {
                    TextButton(onClick = { editingItemIndex = null }) {
                        Text("Cancelar", color = SoftInk)
                    }
                },
                containerColor = Color.White,
                shape = GlassCardShape
            )
        }
    }

    if (showUnsavedDialog) {
        AlertDialog(
            onDismissRequest = { showUnsavedDialog = false },
            title = { Text("Cambios sin guardar", fontWeight = FontWeight.Bold, color = InkBlack) },
            text = { Text("Si salís ahora se perderán los datos de esta venta.", color = SoftInk) },
            confirmButton = {
                TextButton(onClick = { showUnsavedDialog = false; onNavigateBack() }) {
                    Text("Salir", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showUnsavedDialog = false }) {
                    Text("Seguir editando", color = PrimaryCoral)
                }
            },
            containerColor = Color.White,
            shape = GlassCardShape
        )
    }
}

@Composable
private fun CatalogProductPickerDialog(
    products: List<Product>,
    onDismiss: () -> Unit,
    onProductSelected: (Product, String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var productNeedingVariant by remember { mutableStateOf<Product?>(null) }

    val filtered = remember(products, query) {
        val norm = query.normalizeForFormSearch()
        if (norm.isBlank()) {
            products.sortedByDescending { it.createdAt }
        } else {
            products.filter { p ->
                p.name.normalizeForFormSearch().contains(norm) ||
                    p.sku.normalizeForFormSearch().contains(norm) ||
                    p.variants.any { it.normalizeForFormSearch().contains(norm) }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (productNeedingVariant == null) "Elegir del catálogo" else "Elegir variante",
                fontWeight = FontWeight.Bold,
                color = InkBlack
            )
        },
        text = {
            val pendingProduct = productNeedingVariant
            if (pendingProduct != null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(pendingProduct.name, fontWeight = FontWeight.SemiBold, color = SoftInk)
                    Column(
                        modifier = Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        pendingProduct.variants.forEach { variant ->
                            val isOutOfStock = pendingProduct.outOfStockVariants.contains(variant)
                            Surface(
                                onClick = { onProductSelected(pendingProduct, variant) },
                                color = CreamFieldBg,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = variant,
                                        fontWeight = FontWeight.Medium,
                                        color = if (isOutOfStock) SoftInk.copy(alpha = 0.6f) else InkBlack,
                                        textDecoration = if (isOutOfStock) TextDecoration.LineThrough else TextDecoration.None
                                    )
                                    if (isOutOfStock) {
                                        Text("Sin stock", fontSize = 11.sp, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Buscar producto o código...", fontSize = 13.sp) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = PrimaryCoral) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = saleFieldColors(),
                        shape = PillShape
                    )
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filtered, key = { it.id }) { product ->
                            Surface(
                                onClick = {
                                    if (product.variants.size > 1) {
                                        productNeedingVariant = product
                                    } else {
                                        onProductSelected(product, product.variants.firstOrNull().orEmpty())
                                    }
                                },
                                color = CreamFieldBg,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp).fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(
                                            text = product.name,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = InkBlack,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (product.variants.isNotEmpty()) {
                                            Text(
                                                text = "${product.variants.size} variante${if (product.variants.size == 1) "" else "s"}",
                                                fontSize = 11.sp,
                                                color = SoftInk
                                            )
                                        }
                                    }
                                    Text(
                                        text = formatSaleCurrency(product.price),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = PrimaryCoral
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            if (productNeedingVariant != null) {
                TextButton(onClick = { productNeedingVariant = null }) {
                    Text("Volver", color = PrimaryCoral)
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text("Cerrar", color = SoftInk)
                }
            }
        },
        containerColor = Color.White,
        shape = GlassCardShape
    )
}

@Composable
private fun saleFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = InkBlack,
    unfocusedTextColor = InkBlack,
    focusedBorderColor = PrimaryCoral,
    unfocusedBorderColor = PrimaryCoral.copy(alpha = 0.4f),
    focusedLabelColor = PrimaryCoral,
    unfocusedLabelColor = SoftInk
)

private fun formatNumericInput(value: Double): String = when {
    value <= 0.0 -> ""
    value % 1.0 == 0.0 -> value.toInt().toString()
    else -> value.toString()
}

private fun String.normalizeForFormSearch(): String {
    val normalized = Normalizer.normalize(this, Normalizer.Form.NFD)
    return normalized.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "").lowercase().trim()
}
