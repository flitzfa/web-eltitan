package com.eltitan.admin.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eltitan.admin.data.Category
import com.eltitan.admin.ui.theme.PrimaryCoral
import com.eltitan.admin.ui.theme.InkBlack
import com.eltitan.admin.ui.theme.SoftInk
import com.eltitan.admin.ui.theme.CreamFieldBg
import com.eltitan.admin.ui.theme.IvoryBackground
import com.eltitan.admin.ui.theme.GlassCardShape
import com.eltitan.admin.ui.viewmodel.ProductViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryManagerDialog(
    viewModel: ProductViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    
    // Form States
    var selectedCategoryId by remember { mutableStateOf<String?>(null) }
    var categoryName by remember { mutableStateOf("") }
    var categoryIcon by remember { mutableStateOf("✨") }
    
    // Deletion states
    var categoryToDelete by remember { mutableStateOf<Category?>(null) }

    val presetEmojis = listOf("💄", "💅", "✨", "👁️", "👄", "👩‍🦰", "🧴", "🛍️", "🎨", "🌸", "☀️", "💝", "👑", "🪞")

    if (categoryToDelete != null) {
        AlertDialog(
            onDismissRequest = { categoryToDelete = null },
            title = {
                Text(
                    text = "Aviso de Eliminación",
                    fontWeight = FontWeight.Bold,
                    color = InkBlack
                )
            },
            text = {
                Text(
                    text = "¿Estás seguro de que deseas eliminar la categoría \"${categoryToDelete?.name}\"?\n\nEsto no borrará los productos asociados, pero los dejará sin categoría vinculada en el catálogo.",
                    color = SoftInk
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        categoryToDelete?.let {
                            viewModel.deleteCategory(it)
                            Toast.makeText(context, "Categoría eliminada", Toast.LENGTH_SHORT).show()
                        }
                        categoryToDelete = null
                        // Si se elimina la que se estaba editando, limpiamos el form
                        selectedCategoryId = null
                        categoryName = ""
                        categoryIcon = "✨"
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Eliminar", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { categoryToDelete = null }) {
                    Text("Cancelar", color = PrimaryCoral)
                }
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Administrar Categorías",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = InkBlack
                )
                IconButton(onClick = onDismiss) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Cerrar", tint = SoftInk)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Section 1: Expose existing categories
                Text(
                    text = "CATEGORÍAS ACTUALES",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = PrimaryCoral,
                    letterSpacing = 1.sp
                )

                if (categories.isEmpty()) {
                    Text(
                        text = "No hay categorías cargadas. Agrega tu primera categoría abajo.",
                        color = SoftInk,
                        fontSize = 14.sp
                    )
                } else {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp),
                        colors = CardDefaults.cardColors(containerColor = CreamFieldBg),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(8.dp)
                        ) {
                            categories.forEach { cat ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp, horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = cat.icon,
                                            fontSize = 20.sp,
                                            modifier = Modifier.padding(end = 8.dp)
                                        )
                                        Text(
                                            text = cat.name,
                                            fontWeight = FontWeight.Medium,
                                            color = InkBlack,
                                            fontSize = 15.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row {
                                        IconButton(
                                            onClick = {
                                                selectedCategoryId = cat.id
                                                categoryName = cat.name
                                                categoryIcon = cat.icon
                                            },
                                            modifier = Modifier.size(36.dp).testTag("edit_cat_${cat.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "Editar categoría",
                                                tint = PrimaryCoral,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { categoryToDelete = cat },
                                            modifier = Modifier.size(36.dp).testTag("delete_cat_${cat.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Eliminar categoría",
                                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = CreamFieldBg, thickness = 1.dp)

                // Section 2: Form for creating / editing categories
                Text(
                    text = if (selectedCategoryId == null) "NUEVA CATEGORÍA" else "EDITAR: ${categoryName.uppercase()}",
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp,
                    color = PrimaryCoral,
                    letterSpacing = 1.sp
                )

                OutlinedTextField(
                    value = categoryName,
                    onValueChange = { categoryName = it },
                    label = { Text("Nombre de la Categoría", fontWeight = FontWeight.Bold) },
                    placeholder = { Text("Ej: Rostro, Labios, etc.") },
                    modifier = Modifier.fillMaxWidth().testTag("category_name_input"),
                    singleLine = true,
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

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = categoryIcon,
                        onValueChange = { categoryIcon = it },
                        label = { Text("Emoji", fontWeight = FontWeight.Bold) },
                        modifier = Modifier.width(88.dp).testTag("category_icon_input"),
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = InkBlack,
                            unfocusedTextColor = InkBlack,
                            focusedBorderColor = PrimaryCoral,
                            unfocusedBorderColor = PrimaryCoral.copy(alpha = 0.4f)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    )

                    Column {
                        Text(
                            text = "Paleta sugerida de Emojis:",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SoftInk
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        // Preset Emojis quick selector
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            presetEmojis.forEach { emoji ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color.White)
                                        .clickable { categoryIcon = emoji }
                                        .padding(4.dp)
                                ) {
                                    Text(text = emoji, fontSize = 16.sp)
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Actions inside Dialogue Content
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (selectedCategoryId != null) {
                        TextButton(
                            onClick = {
                                selectedCategoryId = null
                                categoryName = ""
                                categoryIcon = "✨"
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Limpiar", color = SoftInk)
                        }
                    }

                    Button(
                        onClick = {
                            if (categoryName.isBlank()) {
                                Toast.makeText(context, "Por favor indica el nombre de la categoría", Toast.LENGTH_SHORT).show()
                                return@Button
                            }
                            
                            val isDuplicate = categories.any { 
                                it.name.trim().lowercase() == categoryName.trim().lowercase() && it.id != selectedCategoryId
                            }
                            if (isDuplicate) {
                                Toast.makeText(context, "¡Ya existe una categoría con ese nombre!", Toast.LENGTH_SHORT).show()
                                return@Button
                            }

                            val itemToSave = Category(
                                id = selectedCategoryId ?: "",
                                name = categoryName.trim(),
                                icon = categoryIcon.ifBlank { "✨" }
                            )

                            viewModel.saveCategory(itemToSave) {
                                Toast.makeText(context, "Categoría guardada exitosamente", Toast.LENGTH_SHORT).show()
                            }

                            // Limpiar formulario tras guardar
                            selectedCategoryId = null
                            categoryName = ""
                            categoryIcon = "✨"
                        },
                        modifier = Modifier
                            .weight(1.5f)
                            .testTag("save_category_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryCoral)
                    ) {
                        Icon(
                            imageVector = if (selectedCategoryId == null) Icons.Default.Add else Icons.Default.Add, // Standard add operations
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = Color.White
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (selectedCategoryId == null) "Agregar" else "Actualizar",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        },
        confirmButton = {},
        containerColor = IvoryBackground,
        shape = GlassCardShape
    )
}
