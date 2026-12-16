package com.eltitan.admin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.eltitan.admin.BuildConfig
import com.eltitan.admin.ui.screens.ProductFormScreen
import com.eltitan.admin.ui.screens.ProductListScreen
import com.eltitan.admin.ui.screens.SaleFormScreen
import com.eltitan.admin.ui.screens.SalesScreen
import com.eltitan.admin.ui.theme.InkBlack
import com.eltitan.admin.ui.theme.SoftInk
import com.eltitan.admin.ui.theme.ElTitanTheme
import com.eltitan.admin.ui.theme.PrimaryCoral
import com.eltitan.admin.ui.viewmodel.ProductViewModel
import com.eltitan.admin.ui.viewmodel.SaleViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Soporte completo de borde a borde para pantallas modernas y muescas (notch)
        enableEdgeToEdge()

        // Inicializar Firebase con las credenciales fijas de FirebaseConfigManager
        com.eltitan.admin.data.FirebaseConfigManager.initializeFirebase(this)

        // Inicio de sesión silencioso en segundo plano para habilitar escrituras en Firestore
        try {
            val auth = com.google.firebase.auth.FirebaseAuth.getInstance()
            // Las credenciales salen de .env (vía BuildConfig): nunca quedan escritas en el código.
            if (BuildConfig.ADMIN_EMAIL.isBlank() || BuildConfig.ADMIN_PASSWORD.isBlank()) {
                android.util.Log.w(
                    "MainActivity",
                    "Faltan ELTITAN_ADMIN_EMAIL / ELTITAN_ADMIN_PASSWORD en .env: no hay sesión silenciosa."
                )
            } else {
                auth.signInWithEmailAndPassword(
                    BuildConfig.ADMIN_EMAIL,
                    BuildConfig.ADMIN_PASSWORD
                )
                    .addOnSuccessListener {
                        android.util.Log.d("MainActivity", "Autenticación silenciosa exitosa")
                    }
                    .addOnFailureListener { e ->
                        android.util.Log.e("MainActivity", "Fallo de autenticación silenciosa", e)
                    }
            }
        } catch (e: Exception) {
            android.util.Log.e("MainActivity", "Error al iniciar sesión en Firebase", e)
        }

        setContent {
            // Las pantallas usan colores claros fijos, así que el tema oscuro del sistema dejaba textos invisibles
            ElTitanTheme(darkTheme = false) {
                // Instanciamos los ViewModels globales de MVVM
                val productViewModel: ProductViewModel = viewModel()
                val saleViewModel: SaleViewModel = viewModel()
                val navController = rememberNavController()

                val navigateRootTab: (String) -> Unit = { route ->
                    navController.navigate(route) {
                        popUpTo("product_list") { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    // Fondo animado compartido; las pantallas usan Scaffold transparente encima
                    com.eltitan.admin.ui.theme.FloatingCirclesBackground()
                    com.eltitan.admin.ui.screens.UpdateChecker()
                    NavHost(
                        navController = navController,
                        startDestination = "product_list",
                        enterTransition = {
                            slideInHorizontally(initialOffsetX = { it }) + fadeIn()
                        },
                        exitTransition = {
                            slideOutHorizontally(targetOffsetX = { -it }) + fadeOut()
                        },
                        popEnterTransition = {
                            slideInHorizontally(initialOffsetX = { -it }) + fadeIn()
                        },
                        popExitTransition = {
                            slideOutHorizontally(targetOffsetX = { it }) + fadeOut()
                        }
                    ) {
                        // Pestaña 1: Catálogo de Productos
                        composable(
                            route = "product_list",
                            enterTransition = { fadeIn() },
                            exitTransition = { fadeOut() }
                        ) {
                            ProductListScreen(
                                viewModel = productViewModel,
                                onAddProduct = {
                                    navController.navigate("product_form") {
                                        launchSingleTop = true
                                    }
                                },
                                onEditProduct = { id ->
                                    navController.navigate("product_form?productId=$id") {
                                        launchSingleTop = true
                                    }
                                },
                                bottomBar = {
                                    TitanBottomBar(
                                        currentRoute = "product_list",
                                        onSelectRoute = navigateRootTab
                                    )
                                }
                            )
                        }

                        // Pestaña 2: Ventas y Seguimiento
                        composable(
                            route = "sales_list",
                            enterTransition = { fadeIn() },
                            exitTransition = { fadeOut() }
                        ) {
                            SalesScreen(
                                saleViewModel = saleViewModel,
                                onAddSale = {
                                    navController.navigate("sale_form") {
                                        launchSingleTop = true
                                    }
                                },
                                onEditSale = { id ->
                                    navController.navigate("sale_form?saleId=$id") {
                                        launchSingleTop = true
                                    }
                                },
                                bottomBar = {
                                    TitanBottomBar(
                                        currentRoute = "sales_list",
                                        onSelectRoute = navigateRootTab
                                    )
                                }
                            )
                        }

                        // Formulario de Producto (Agregar nuevo o Editar existente)
                        composable(
                            route = "product_form?productId={productId}",
                            arguments = listOf(
                                navArgument("productId") {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                }
                            )
                        ) { backStackEntry ->
                            val productId = backStackEntry.arguments?.getString("productId")
                            ProductFormScreen(
                                viewModel = productViewModel,
                                productId = productId,
                                onNavigateBack = {
                                    navController.popBackStack()
                                }
                            )
                        }

                        // Formulario de Venta (Nueva venta o Editar existente)
                        composable(
                            route = "sale_form?saleId={saleId}",
                            arguments = listOf(
                                navArgument("saleId") {
                                    type = NavType.StringType
                                    nullable = true
                                    defaultValue = null
                                }
                            )
                        ) { backStackEntry ->
                            val saleId = backStackEntry.arguments?.getString("saleId")
                            SaleFormScreen(
                                saleViewModel = saleViewModel,
                                productViewModel = productViewModel,
                                saleId = saleId,
                                onNavigateBack = {
                                    navController.popBackStack()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TitanBottomBar(
    currentRoute: String,
    onSelectRoute: (String) -> Unit
) {
    NavigationBar(
        containerColor = Color.White.copy(alpha = 0.94f),
        contentColor = InkBlack
    ) {
        NavigationBarItem(
            selected = currentRoute == "product_list",
            onClick = { onSelectRoute("product_list") },
            icon = { Icon(Icons.Default.Home, contentDescription = "Catálogo") },
            label = {
                Text(
                    text = "Catálogo",
                    fontWeight = if (currentRoute == "product_list") FontWeight.Bold else FontWeight.Medium
                )
            },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = PrimaryCoral,
                selectedTextColor = InkBlack,
                indicatorColor = PrimaryCoral.copy(alpha = 0.16f),
                unselectedIconColor = SoftInk.copy(alpha = 0.6f),
                unselectedTextColor = SoftInk.copy(alpha = 0.6f)
            )
        )
        NavigationBarItem(
            selected = currentRoute == "sales_list",
            onClick = { onSelectRoute("sales_list") },
            icon = { Icon(Icons.Default.ShoppingCart, contentDescription = "Ventas") },
            label = {
                Text(
                    text = "Ventas",
                    fontWeight = if (currentRoute == "sales_list") FontWeight.Bold else FontWeight.Medium
                )
            },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = PrimaryCoral,
                selectedTextColor = InkBlack,
                indicatorColor = PrimaryCoral.copy(alpha = 0.16f),
                unselectedIconColor = SoftInk.copy(alpha = 0.6f),
                unselectedTextColor = SoftInk.copy(alpha = 0.6f)
            )
        )
    }
}
