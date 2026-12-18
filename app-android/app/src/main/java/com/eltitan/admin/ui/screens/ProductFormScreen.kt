package com.eltitan.admin.ui.screens

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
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
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.request.CachePolicy
import coil.size.Precision
import com.eltitan.admin.data.GitHubImageStore
import com.eltitan.admin.data.Product
import com.eltitan.admin.ui.theme.*
import com.eltitan.admin.ui.viewmodel.ProductViewModel
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductFormScreen(
    viewModel: ProductViewModel,
    productId: String?,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val products by viewModel.products.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val isUploadingImage by viewModel.isUploadingImage.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()

    val existingProduct = remember(products, productId) {
        if (!productId.isNullOrBlank()) {
            products.find { it.id == productId }
        } else null
    }

    // Estados de Formulario
    var name by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var costPrice by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("rostro") }
    var imageUrl by remember { mutableStateOf("") }
    var variants by remember { mutableStateOf<List<String>>(emptyList()) }
    var variantImages by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var uploadingVariants by remember { mutableStateOf<Set<String>>(emptySet()) }
    var activeVariantForUpload by remember { mutableStateOf<String?>(null) }
    var sku by remember { mutableStateOf("") }
    var paused by remember { mutableStateOf(false) }
    var outOfStockVariants by remember { mutableStateOf<Set<String>>(emptySet()) }
    val coroutineScope = rememberCoroutineScope()
    
    // Lazy upload states (Uris locally selected on device)
    var selectedMainImageUri by remember { mutableStateOf<Uri?>(null) }
    var selectedVariantImageUris by remember { mutableStateOf<Map<String, Uri>>(emptyMap()) }
    var uploadProgressMessage by remember { mutableStateOf<String?>(null) }
    var imagePickerTarget by remember { mutableStateOf<ImagePickerTarget?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraTarget by remember { mutableStateOf<ImagePickerTarget?>(null) }
    
    // Focus manager and navigation alerts
    val focusManager = LocalFocusManager.current
    val scrollState = rememberScrollState()
    var showUnsavedChangesDialog by remember { mutableStateOf(false) }

    // Unsaved changes computer
    val hasUnsavedChanges = remember(
        name, price, costPrice, category, selectedMainImageUri, variants, selectedVariantImageUris, variantImages, sku, paused, outOfStockVariants, existingProduct
    ) {
        val originalName = existingProduct?.name ?: ""
        val originalPrice = if (existingProduct != null) {
            if (existingProduct.price % 1 == 0.0) existingProduct.price.toInt().toString() else existingProduct.price.toString()
        } else ""
        val originalCostPrice = if (existingProduct != null && existingProduct.costPrice > 0.0) {
            if (existingProduct.costPrice % 1 == 0.0) existingProduct.costPrice.toInt().toString() else existingProduct.costPrice.toString()
        } else ""
        val originalCategory = existingProduct?.category ?: "rostro"
        val originalVariants = existingProduct?.variants ?: emptyList()
        val originalVariantImages = existingProduct?.variantImages ?: emptyMap()
        val originalSku = existingProduct?.sku ?: ""
        val originalPaused = existingProduct?.paused ?: false
        val originalOutOfStock = existingProduct?.outOfStockVariants?.toSet() ?: emptySet()

        name != originalName ||
                price != originalPrice ||
                costPrice != originalCostPrice ||
                category != originalCategory ||
                selectedMainImageUri != null ||
                variants != originalVariants ||
                selectedVariantImageUris.isNotEmpty() ||
                variantImages != originalVariantImages ||
                sku != originalSku ||
                paused != originalPaused ||
                outOfStockVariants != originalOutOfStock
    }

    // Capture system back press gestures custom AlertDialog
    BackHandler(enabled = hasUnsavedChanges) {
        showUnsavedChangesDialog = true
    }
    
    // Estado auxiliar para la variante nueva del campo de texto
    var newVariantText by remember { mutableStateOf("") }
    var variantToRename by remember { mutableStateOf<String?>(null) }
    var renameVariantText by remember { mutableStateOf("") }
    val nextSuggestedTone = remember(variants) { nextAutoToneName(variants) }
    
    // Controlador de menú desplegable de categorías
    var dropdownExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(categories) {
        if (categories.isNotEmpty() && categories.none { it.name.lowercase() == category.lowercase() }) {
            if (existingProduct == null) {
                category = categories.first().name.lowercase()
            }
        }
    }

    // Poblamos el formulario si estamos editando
    LaunchedEffect(existingProduct) {
        existingProduct?.let {
            name = it.name
            price = if (it.price % 1 == 0.0) it.price.toInt().toString() else it.price.toString()
            costPrice = when {
                it.costPrice <= 0.0 -> ""
                it.costPrice % 1 == 0.0 -> it.costPrice.toInt().toString()
                else -> it.costPrice.toString()
            }
            category = it.category
            imageUrl = it.image
            variants = it.variants
            variantImages = it.variantImages
            sku = it.sku
            paused = it.paused
            outOfStockVariants = it.outOfStockVariants.toSet()
        }
    }

    // Adaptador de Selección de Imagen desde el carrete (Lazy local loading)
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            selectedMainImageUri = it
        }
    }

    // Adaptador de Selección de Imagen para cada Variante (Lazy local loading)
    val variantImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        val v = activeVariantForUpload
        if (uri != null && v != null) {
            selectedVariantImageUris = selectedVariantImageUris + (v to uri)
        }
    }

    // Adaptador de Cámara del sistema (guarda la foto en caché temporal y la muestra al instante)
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        val target = pendingCameraTarget
        if (success && uri != null && target != null) {
            when (target) {
                ImagePickerTarget.Main -> selectedMainImageUri = uri
                is ImagePickerTarget.Variant -> {
                    selectedVariantImageUris = selectedVariantImageUris + (target.name to uri)
                }
            }
        }
        pendingCameraUri = null
        pendingCameraTarget = null
    }

    val launchCameraFor: (ImagePickerTarget) -> Unit = { target ->
        try {
            val uri = createTempCameraUri(context)
            pendingCameraUri = uri
            pendingCameraTarget = target
            cameraLauncher.launch(uri)
        } catch (_: ActivityNotFoundException) {
            pendingCameraUri = null
            pendingCameraTarget = null
            Toast.makeText(context, "No se encontró una app de cámara en este teléfono", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            pendingCameraUri = null
            pendingCameraTarget = null
            Toast.makeText(context, "No se pudo abrir la cámara: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    val isProcessing = (uploadProgressMessage != null) || isSaving
    val isBottomSaveVisible by remember {
        derivedStateOf {
            scrollState.maxValue == 0 || (scrollState.maxValue - scrollState.value) <= 180
        }
    }

    val submitProduct: () -> Unit = {
        focusManager.clearFocus()
        if (name.isBlank()) {
            Toast.makeText(context, "Por favor indica un nombre de producto", Toast.LENGTH_SHORT).show()
        } else {
            val parsedPrice = price.toDoubleOrNull() ?: 0.0
            if (parsedPrice <= 0.0) {
                Toast.makeText(context, "Por favor especifica un precio válido mayor a 0", Toast.LENGTH_SHORT).show()
            } else {
                coroutineScope.launch {
                    try {
                        var finalImageUrl = imageUrl
                        var finalVariantImages = variantImages

                        // Paso A (Imagen Principal)
                        selectedMainImageUri?.let { uri ->
                            uploadProgressMessage = "Subiendo imagen principal..."
                            val result = viewModel.uploadDirectly(uri)
                            if (result.isSuccess) {
                                finalImageUrl = result.getOrThrow()
                            } else {
                                throw result.exceptionOrNull() ?: Exception("Error subiendo la imagen principal")
                            }
                        }

                        // Paso B (Imágenes de Variantes)
                        val activeLocalVariantUris = selectedVariantImageUris.filterKeys { variants.contains(it) }
                        activeLocalVariantUris.forEach { (variant, uri) ->
                            uploadProgressMessage = "Subiendo variante $variant..."
                            val result = viewModel.uploadDirectly(uri)
                            if (result.isSuccess) {
                                finalVariantImages = finalVariantImages + (variant to result.getOrThrow())
                            } else {
                                throw result.exceptionOrNull() ?: Exception("Error subiendo imagen de variante $variant")
                            }
                        }

                        // Paso C (Guardar en Firestore)
                        uploadProgressMessage = "Guardando en base de datos..."
                        val finalVariantImagesCleaned = finalVariantImages.filterKeys { variants.contains(it) }

                        val finalProduct = Product(
                            id = existingProduct?.id ?: "",
                            name = name.trim(),
                            price = parsedPrice,
                            costPrice = costPrice.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                            category = category,
                            image = finalImageUrl,
                            variants = variants,
                            variantImages = finalVariantImagesCleaned,
                            sku = sku.trim(),
                            createdAt = existingProduct?.createdAt ?: System.currentTimeMillis(),
                            paused = paused,
                            outOfStockVariants = variants.filter { outOfStockVariants.contains(it) }
                        )

                        viewModel.saveProduct(finalProduct) {
                            uploadProgressMessage = null
                            onNavigateBack()
                        }
                    } catch (e: Exception) {
                        uploadProgressMessage = null
                        Toast.makeText(context, "Error al guardar: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    Scaffold(
        topBar = {
            Column {
                CenterAlignedTopAppBar(
                    title = {
                        Text(
                            text = if (existingProduct == null) "Nuevo Producto" else "Editar Producto",
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = InkBlack
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = {
                                if (hasUnsavedChanges) {
                                    showUnsavedChangesDialog = true
                                } else {
                                    onNavigateBack()
                                }
                            },
                            modifier = Modifier.testTag("back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Regresar al Listado",
                                tint = PrimaryCoral
                            )
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = Color.Transparent
                    )
                )
            }
        },
        floatingActionButton = {
            AnimatedVisibility(
                visible = !isBottomSaveVisible && !isProcessing,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut()
            ) {
                ExtendedFloatingActionButton(
                    onClick = submitProduct,
                    containerColor = PrimaryCoral,
                    contentColor = Color.White,
                    shape = PillShape,
                    icon = { Icon(Icons.Default.Check, contentDescription = null) },
                    text = {
                        Text(
                            text = if (existingProduct == null) "Registrar" else "Guardar",
                            fontWeight = FontWeight.Bold
                        )
                    },
                    modifier = Modifier.testTag("floating_save_button")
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // Selector de Imagen aspect-[16/9]
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(24.dp))
                    .background(CreamFieldBg)
                    .border(
                        BorderStroke(1.5.dp, PrimaryCoral.copy(alpha = 0.35f)),
                        RoundedCornerShape(24.dp)
                    )
                    .clickable(enabled = !isUploadingImage) {
                        imagePickerTarget = ImagePickerTarget.Main
                    }
                    .testTag("image_picker_area"),
                contentAlignment = Alignment.Center
            ) {
                val displayMainImageUrl = selectedMainImageUri ?: imageUrl.takeIf { it.isNotBlank() }
                if (displayMainImageUrl != null) {
                    var resolvedMainImage by remember(displayMainImageUrl) { mutableStateOf<Any>(displayMainImageUrl) }
                    AsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(resolvedMainImage)
                            .crossfade(true)
                            .diskCachePolicy(CachePolicy.ENABLED)
                            .memoryCachePolicy(CachePolicy.ENABLED)
                            .precision(Precision.INEXACT)
                            .build(),
                        contentDescription = "Imagen del producto seleccionada",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        onError = {
                            val current = resolvedMainImage as? String ?: return@AsyncImage
                            val raw = GitHubImageStore.fallbackRawUrl(current)
                            if (raw != null && raw != current) resolvedMainImage = raw
                        }
                    )
                    // Píldora oscura con buen contraste para indicar que se puede cambiar la foto
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(bottom = 12.dp),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.62f),
                            shape = PillShape
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Cambiar imagen",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .background(Color.White.copy(alpha = 0.9f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddCircle,
                                contentDescription = "Agregar Foto",
                                tint = PrimaryCoral,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Text(
                            text = "Añadir Foto del Producto",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkBlack,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Indicador de Progreso al Subir la Foto
                if (isUploadingImage) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.4f)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = PrimaryCoral
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Campo de Texto para el Nombre
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nombre del Producto", fontWeight = FontWeight.Bold) },
                placeholder = { Text("ej: Set de Globos Metalizados") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("product_name_input"),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = InkBlack,
                    unfocusedTextColor = InkBlack,
                    focusedBorderColor = PrimaryCoral,
                    unfocusedBorderColor = PrimaryCoral.copy(alpha = 0.4f),
                    focusedLabelColor = PrimaryCoral,
                    unfocusedLabelColor = SoftInk
                ),
                shape = RoundedCornerShape(12.dp)
            )

            // Campo de Texto para el SKU / Código (Opcional)
            OutlinedTextField(
                value = sku,
                onValueChange = { sku = it },
                label = { Text("Código / Artículo (Opcional)", fontWeight = FontWeight.Bold) },
                placeholder = { Text("ej: Llavero Art37") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("product_sku_input"),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = InkBlack,
                    unfocusedTextColor = InkBlack,
                    focusedBorderColor = PrimaryCoral,
                    unfocusedBorderColor = PrimaryCoral.copy(alpha = 0.4f),
                    focusedLabelColor = PrimaryCoral,
                    unfocusedLabelColor = SoftInk
                ),
                shape = RoundedCornerShape(12.dp)
            )

            // Fila de dos campos: Precio y Categoría
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Campo Numérico para el Precio
                OutlinedTextField(
                    value = price,
                    onValueChange = { input ->
                        // Permite solo números y opcionalmente un punto decimal
                        if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d*$"))) {
                            price = input
                        }
                    },
                    label = { Text("Precio", fontWeight = FontWeight.Bold) },
                    placeholder = { Text("ej: 24500") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("product_price_input"),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = InkBlack,
                        unfocusedTextColor = InkBlack,
                        focusedBorderColor = PrimaryCoral,
                        unfocusedBorderColor = PrimaryCoral.copy(alpha = 0.4f),
                        focusedLabelColor = PrimaryCoral,
                        unfocusedLabelColor = SoftInk
                    ),
                    shape = RoundedCornerShape(12.dp),
                    prefix = {
                        Text("$ ", color = InkBlack, fontWeight = FontWeight.Bold)
                    }
                )

                // Selector Exposed Dropdown de Categorías
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("category_dropdown")
                ) {
                    val matchingCategory = categories.find { it.name.lowercase() == category.lowercase() }
                    val displayText = if (matchingCategory != null) {
                        "${matchingCategory.icon} ${matchingCategory.name.uppercase()}"
                    } else {
                        category.uppercase()
                    }

                    OutlinedTextField(
                        value = displayText,
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        label = { Text("Categoría", fontWeight = FontWeight.Bold) },
                        trailingIcon = {
                            Icon(
                                imageVector = if (dropdownExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = "Desplegar Menu",
                                tint = PrimaryCoral
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = InkBlack,
                            unfocusedTextColor = InkBlack,
                            focusedBorderColor = PrimaryCoral,
                            unfocusedBorderColor = PrimaryCoral.copy(alpha = 0.4f),
                            focusedLabelColor = PrimaryCoral,
                            unfocusedLabelColor = SoftInk
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )

                    // Overlay transparente para que tocar cualquier parte del campo abra el selector
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { dropdownExpanded = !dropdownExpanded }
                    )

                    DropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false },
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                            .background(Color.White)
                    ) {
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = { 
                                    Text(
                                        "${cat.icon} ${cat.name.uppercase()}", 
                                        fontWeight = if (category.lowercase() == cat.name.lowercase()) FontWeight.Bold else FontWeight.Normal,
                                        color = InkBlack
                                    ) 
                                },
                                onClick = {
                                    category = cat.name.lowercase()
                                    dropdownExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            // Costo privado (solo visible en la app) + ganancia estimada en vivo
            val parsedSalePrice = price.toDoubleOrNull() ?: 0.0
            val parsedCostPrice = costPrice.toDoubleOrNull() ?: 0.0
            OutlinedTextField(
                value = costPrice,
                onValueChange = { input ->
                    if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d*$"))) {
                        costPrice = input
                    }
                },
                label = { Text("Mi costo (Privado · Opcional)", fontWeight = FontWeight.Bold) },
                placeholder = { Text("ej: 12000 (solo lo ves vos)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("product_cost_input"),
                singleLine = true,
                prefix = { Text("$ ", color = InkBlack, fontWeight = FontWeight.Bold) },
                supportingText = {
                    if (parsedCostPrice > 0.0 && parsedSalePrice > 0.0) {
                        val unitProfit = parsedSalePrice - parsedCostPrice
                        val marginPct = ((unitProfit / parsedCostPrice) * 100.0).toInt()
                        val profitColor = if (unitProfit >= 0.0) Color(0xFF2E7D4F) else MaterialTheme.colorScheme.error
                        Text(
                            text = "Tu ganancia por unidad: ${formatSaleCurrency(unitProfit)} (${if (marginPct >= 0) "+" else ""}$marginPct%)",
                            color = profitColor,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Text(
                            text = "No se muestra en la web. Sirve para calcular tus ganancias en Ventas.",
                            color = SoftInk.copy(alpha = 0.75f)
                        )
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = InkBlack,
                    unfocusedTextColor = InkBlack,
                    focusedBorderColor = PrimaryCoral,
                    unfocusedBorderColor = PrimaryCoral.copy(alpha = 0.4f),
                    focusedLabelColor = PrimaryCoral,
                    unfocusedLabelColor = SoftInk
                ),
                shape = RoundedCornerShape(12.dp)
            )

            // Estado de publicación en la web (Disponible / Pausado)
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = if (paused) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.45f)
                ),
                shape = GlassCardShape,
                border = BorderStroke(
                    1.dp,
                    if (paused) MaterialTheme.colorScheme.error.copy(alpha = 0.35f) else PrimaryCoral.copy(alpha = 0.15f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f).padding(end = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = if (paused) "Producto pausado" else "Visible en la web",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (paused) MaterialTheme.colorScheme.error else InkBlack
                        )
                        Text(
                            text = if (paused) "Oculto del catálogo web sin perder fotos ni datos." else "Tus clientes pueden verlo y pedirlo en la web.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftInk
                        )
                    }
                    Switch(
                        checked = !paused,
                        onCheckedChange = { visible -> paused = !visible },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = PrimaryCoral,
                            uncheckedThumbColor = Color.White,
                            uncheckedTrackColor = SoftInk.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier.testTag("product_visibility_switch")
                    )
                }
            }

            // Sección Dinámica de Variantes
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White.copy(alpha = 0.4f)
                ),
                shape = GlassCardShape,
                border = BorderStroke(1.dp, PrimaryCoral.copy(alpha = 0.15f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "VARIANTES (COLORES / MODELOS)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = InkBlack,
                            letterSpacing = 0.5.sp
                        )
                    }
                    Text(
                        text = "Tocá Agregar para crear variantes en orden ($nextSuggestedTone...) o escribí un nombre. Tocá una variante para renombrarla.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SoftInk
                    )

                    val addCurrentOrAutoVariant = {
                        val target = newVariantText.trim().ifBlank { nextSuggestedTone }
                        if (variants.none { it.equals(target, ignoreCase = true) }) {
                            variants = variants + target
                        } else {
                            Toast.makeText(context, "La variante \"$target\" ya existe", Toast.LENGTH_SHORT).show()
                        }
                        newVariantText = ""
                        focusManager.clearFocus()
                    }

                    // Campo e ícono de agregado para las variantes
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newVariantText,
                            onValueChange = { newVariantText = it },
                            placeholder = { Text("ej: $nextSuggestedTone") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("variant_input"),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { addCurrentOrAutoVariant() }),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = InkBlack,
                                unfocusedTextColor = InkBlack,
                                focusedBorderColor = PrimaryCoral,
                                unfocusedBorderColor = PrimaryCoral.copy(alpha = 0.3f),
                                focusedLabelColor = PrimaryCoral,
                                unfocusedLabelColor = SoftInk
                            ),
                            shape = RoundedCornerShape(10.dp)
                        )
                        
                        Button(
                            onClick = addCurrentOrAutoVariant,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = PrimaryCoral,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.testTag("add_variant_button")
                        ) {
                            Text("Añadir")
                        }
                    }

                    // Visualizador de Chips con variantes registradas
                    if (variants.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                        ) {
                            items(variants) { variant ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            color = ChipBg,
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = PrimaryCoral.copy(alpha = 0.2f),
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable {
                                            variantToRename = variant
                                            renameVariantText = variant
                                        }
                                        .testTag("variant_chip_$variant")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Edit,
                                            contentDescription = "Renombrar variante",
                                            tint = PrimaryCoral.copy(alpha = 0.75f),
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                         val isOutOfStock = outOfStockVariants.contains(variant)
                                         Text(
                                             text = if (isOutOfStock) "$variant · Sin stock" else variant,
                                             fontSize = 12.sp,
                                             color = if (isOutOfStock) SoftInk.copy(alpha = 0.65f) else InkBlack,
                                             fontWeight = FontWeight.Medium,
                                             textDecoration = if (isOutOfStock) TextDecoration.LineThrough else TextDecoration.None
                                         )
                                         Spacer(modifier = Modifier.width(6.dp))
                                         Icon(
                                             imageVector = Icons.Default.Close,
                                             contentDescription = "Eliminar variante",
                                             tint = PrimaryCoral,
                                             modifier = Modifier
                                                 .size(14.dp)
                                                 .clickable {
                                                     variants = variants.filterNot { it == variant }
                                                     variantImages = variantImages - variant
                                                     selectedVariantImageUris = selectedVariantImageUris - variant
                                                     outOfStockVariants = outOfStockVariants - variant
                                                 }
                                         )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Listado de carga de archivos por variante
            if (variants.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = Color.White
                    ),
                    shape = GlassCardShape,
                    border = BorderStroke(1.dp, LineDivider)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "FOTOS Y STOCK POR VARIANTE",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = InkBlack,
                            letterSpacing = 0.5.sp
                        )
                        Text(
                            text = "Subí una foto (cámara o galería) o marcá si una variante se quedó sin stock.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftInk
                        )

                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            variants.forEach { variant ->
                                val displayVariantImage = selectedVariantImageUris[variant] ?: variantImages[variant]?.takeIf { it.isNotBlank() }
                                val isOutOfStock = outOfStockVariants.contains(variant)

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(CreamFieldBg)
                                        .border(BorderStroke(1.dp, LineDivider), RoundedCornerShape(12.dp))
                                        .padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = variant,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = if (isOutOfStock) SoftInk.copy(alpha = 0.7f) else InkBlack,
                                            textDecoration = if (isOutOfStock) TextDecoration.LineThrough else TextDecoration.None
                                        )
                                        Box(
                                            modifier = Modifier
                                                .clip(PillShape)
                                                .background(
                                                    if (isOutOfStock) MaterialTheme.colorScheme.error.copy(alpha = 0.14f)
                                                    else PrimaryCoral.copy(alpha = 0.14f)
                                                )
                                                .clickable {
                                                    outOfStockVariants = if (isOutOfStock) {
                                                        outOfStockVariants - variant
                                                    } else {
                                                        outOfStockVariants + variant
                                                    }
                                                }
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                                .testTag("toggle_variant_stock_$variant")
                                        ) {
                                            Text(
                                                text = if (isOutOfStock) "Sin stock (tocar para activar)" else "Disponible",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isOutOfStock) MaterialTheme.colorScheme.error else PrimaryCoral
                                            )
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (displayVariantImage != null) {
                                            // Miniatura (Thumbnail) de la imagen; tocar para cambiar con cámara o galería
                                            Box(
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .border(BorderStroke(1.dp, LineDivider), RoundedCornerShape(8.dp))
                                                    .clickable {
                                                        imagePickerTarget = ImagePickerTarget.Variant(variant)
                                                    }
                                            ) {
                                                var resolvedVariantImage by remember(displayVariantImage) { mutableStateOf<Any>(displayVariantImage) }
                                                AsyncImage(
                                                    model = ImageRequest.Builder(LocalContext.current)
                                                        .data(resolvedVariantImage)
                                                        .crossfade(true)
                                                        .diskCachePolicy(CachePolicy.ENABLED)
                                                        .memoryCachePolicy(CachePolicy.ENABLED)
                                                        .precision(Precision.INEXACT)
                                                        .build(),
                                                    contentDescription = "Miniatura para $variant",
                                                    modifier = Modifier.fillMaxSize(),
                                                    contentScale = ContentScale.Crop,
                                                    onError = {
                                                        val current = resolvedVariantImage as? String ?: return@AsyncImage
                                                        val raw = GitHubImageStore.fallbackRawUrl(current)
                                                        if (raw != null && raw != current) resolvedVariantImage = raw
                                                    }
                                                )
                                            }

                                            // Botón X para eliminar
                                            IconButton(
                                                onClick = {
                                                    selectedVariantImageUris = selectedVariantImageUris - variant
                                                    variantImages = variantImages - variant
                                                },
                                                modifier = Modifier.size(32.dp).testTag("delete_variant_image_$variant")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "Eliminar foto variante",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        } else {
                                            // Botón Seleccionar imagen (Cámara o Galería)
                                            Button(
                                                onClick = {
                                                    imagePickerTarget = ImagePickerTarget.Variant(variant)
                                                },
                                                colors = ButtonDefaults.buttonColors(
                                                    containerColor = PrimaryCoral.copy(alpha = 0.15f),
                                                    contentColor = PrimaryCoral
                                                ),
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.height(32.dp).testTag("upload_variant_image_$variant")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.AddCircle,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Foto", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Botón de Guardar en Firestore
            Button(
                onClick = submitProduct,
                enabled = !isProcessing,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_product_button"),
                shape = PillShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryCoral,
                    contentColor = Color.White
                )
            ) {
                if (isProcessing) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = uploadProgressMessage ?: "Guardando...",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(imageVector = Icons.Default.Check, contentDescription = null)
                        Text(
                            text = if (existingProduct == null) "Registrar Producto" else "Guardar Cambios",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Text(
                text = "PANEL DE EL TITÁN · COTILLÓN & DECORACIÓN",
                style = MaterialTheme.typography.labelSmall,
                color = SoftInk.copy(alpha = 0.5f),
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp,
                modifier = Modifier.padding(bottom = 24.dp)
            )
        }
    }

    variantToRename?.let { oldName ->
        val trimmedNewName = renameVariantText.trim()
        val isDuplicate = trimmedNewName.isNotBlank() &&
            !trimmedNewName.equals(oldName, ignoreCase = true) &&
            variants.any { it.equals(trimmedNewName, ignoreCase = true) }

        val confirmRename = {
            if (trimmedNewName.isNotBlank() && !isDuplicate) {
                if (trimmedNewName != oldName) {
                    variants = variants.map { if (it == oldName) trimmedNewName else it }
                    variantImages[oldName]?.let { url ->
                        variantImages = (variantImages - oldName) + (trimmedNewName to url)
                    }
                    selectedVariantImageUris[oldName]?.let { uri ->
                        selectedVariantImageUris = (selectedVariantImageUris - oldName) + (trimmedNewName to uri)
                    }
                    if (outOfStockVariants.contains(oldName)) {
                        outOfStockVariants = (outOfStockVariants - oldName) + trimmedNewName
                    }
                    if (activeVariantForUpload == oldName) {
                        activeVariantForUpload = trimmedNewName
                    }
                }
                variantToRename = null
            }
        }

        AlertDialog(
            onDismissRequest = { variantToRename = null },
            title = {
                Text(
                    text = "Renombrar variante",
                    fontWeight = FontWeight.Bold,
                    color = InkBlack
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = renameVariantText,
                        onValueChange = { renameVariantText = it },
                        label = { Text("Nombre de la variante") },
                        singleLine = true,
                        isError = isDuplicate,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { confirmRename() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = InkBlack,
                            unfocusedTextColor = InkBlack,
                            focusedBorderColor = PrimaryCoral,
                            unfocusedBorderColor = PrimaryCoral.copy(alpha = 0.4f),
                            focusedLabelColor = PrimaryCoral,
                            unfocusedLabelColor = SoftInk
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rename_variant_input")
                    )
                    if (isDuplicate) {
                        Text(
                            text = "Ya existe una variante con ese nombre.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = confirmRename,
                    enabled = trimmedNewName.isNotBlank() && !isDuplicate
                ) {
                    Text("Guardar", color = PrimaryCoral, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { variantToRename = null }
                ) {
                    Text("Cancelar", color = SoftInk)
                }
            },
            containerColor = Color.White,
            shape = GlassCardShape
        )
    }

    imagePickerTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { imagePickerTarget = null },
            title = {
                Text(
                    text = when (target) {
                        ImagePickerTarget.Main -> "Foto del producto"
                        is ImagePickerTarget.Variant -> "Foto para ${target.name}"
                    },
                    fontWeight = FontWeight.Bold,
                    color = InkBlack
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            imagePickerTarget = null
                            launchCameraFor(target)
                        },
                        modifier = Modifier.fillMaxWidth().testTag("pick_image_camera"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrimaryCoral,
                            contentColor = Color.White
                        )
                    ) {
                        Text("Sacar foto con la cámara", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            imagePickerTarget = null
                            when (target) {
                                ImagePickerTarget.Main -> galleryLauncher.launch("image/*")
                                is ImagePickerTarget.Variant -> {
                                    activeVariantForUpload = target.name
                                    variantImageLauncher.launch("image/*")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("pick_image_gallery"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, PrimaryCoral.copy(alpha = 0.4f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = InkBlack)
                    ) {
                        Text("Elegir de la galería", fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { imagePickerTarget = null }) {
                    Text("Cancelar", color = SoftInk)
                }
            },
            containerColor = Color.White,
            shape = GlassCardShape
        )
    }

    if (showUnsavedChangesDialog) {
        AlertDialog(
            onDismissRequest = { showUnsavedChangesDialog = false },
            title = {
                Text(
                    text = "Cambios sin guardar",
                    fontWeight = FontWeight.Bold,
                    color = InkBlack
                )
            },
            text = {
                Text(
                    text = "Tienes cambios sin guardar en este producto. Si sales ahora, se perderán.",
                    color = SoftInk
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showUnsavedChangesDialog = false
                        onNavigateBack()
                    }
                ) {
                    Text("Salir", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showUnsavedChangesDialog = false }
                ) {
                    Text("Seguir editando", color = PrimaryCoral)
                }
            },
            containerColor = Color.White,
            shape = GlassCardShape
        )
    }
}

internal sealed interface ImagePickerTarget {
    data object Main : ImagePickerTarget
    data class Variant(val name: String) : ImagePickerTarget
}

private fun createTempCameraUri(context: Context): Uri {
    val dir = File(context.cacheDir, "camera_photos").apply { mkdirs() }
    val photoFile = File.createTempFile("photo_${System.currentTimeMillis()}_", ".jpg", dir)
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
}

internal fun nextAutoToneName(existingVariants: List<String>): String {
    val toneRegex = Regex("^Variante\\s+(\\d+)\\b", RegexOption.IGNORE_CASE)
    val maxNumber = existingVariants
        .mapNotNull { toneRegex.find(it.trim())?.groupValues?.get(1)?.toIntOrNull() }
        .maxOrNull() ?: 0

    var candidateNumber = maxNumber + 1
    while (true) {
        val candidate = "Variante ${candidateNumber.toString().padStart(2, '0')}"
        if (existingVariants.none { it.equals(candidate, ignoreCase = true) }) {
            return candidate
        }
        candidateNumber++
    }
}
