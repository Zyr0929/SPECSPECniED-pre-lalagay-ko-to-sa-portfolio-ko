package com.example.mockup

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.core.view.WindowCompat
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.mockup.ui.screens.*
import com.example.mockup.ui.theme.MockupTheme
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        setContent {
            val auth = FirebaseAuth.getInstance()
            val db = FirebaseFirestore.getInstance()

            var isLoggedIn by remember { mutableStateOf(auth.currentUser != null) }
            // --- 1. NEW: State to track the user's role ---
            var userRole by rememberSaveable { mutableStateOf("user") }
            var themePreference by rememberSaveable { mutableStateOf(ThemePreference.System) }

            // --- 2. NEW: Effect to fetch the role whenever the user changes ---
            LaunchedEffect(isLoggedIn) {
                val uid = auth.currentUser?.uid
                if (uid != null) {
                    db.collection("users").document(uid).get()
                        .addOnSuccessListener { doc ->
                            userRole = doc.getString("role") ?: "user"
                        }
                }
            }

            val isDark = when (themePreference) {
                ThemePreference.Light -> false
                ThemePreference.Dark -> true
                ThemePreference.System -> isSystemInDarkTheme()
            }

            val navController = rememberNavController()
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = navBackStackEntry?.destination?.route

            val showBottomBar = currentRoute in listOf("home", "profile", "chats", "admin")

            MockupTheme(darkTheme = isDark) {
                Scaffold(
                    bottomBar = {
                        if (showBottomBar) {
                            HomeBottomBar(
                                currentRoute = currentRoute,
                                onIconClick = { route ->
                                    if (route == "profile") {
                                        // --- 3. FIXED: Navigate based on Role ---
                                        if (isLoggedIn) {
                                            val target = if (userRole == "admin") "admin" else "profile"
                                            navController.navigate(target) { launchSingleTop = true }
                                        } else {
                                            navController.navigate("login") { launchSingleTop = true }
                                        }
                                    } else {
                                        navController.navigate(route) { launchSingleTop = true }
                                    }
                                }
                            )
                        }
                    }
                ) { innerPadding ->
                    NavHost(navController = navController, startDestination = "home") {
                        composable("home") {
                            HomeScreen(
                                contentPadding = innerPadding,
                                onProductClick = { product ->
                                    navController.navigate("productDetail/${product.id}")
                                },
                                onCartClick = { navController.navigate("cart") }
                            )
                        }

                        composable("login") {
                            LoginPage(
                                onUserLogin = {
                                    isLoggedIn = true
                                    navController.navigate("home") { popUpTo("login") { inclusive = true } }
                                },
                                onAdminLogin = {
                                    isLoggedIn = true
                                    userRole = "admin" // Set role immediately on login
                                    navController.navigate("admin") { popUpTo("login") { inclusive = true } }
                                },
                                onMerchantLogin = {
                                    navController.navigate("merchant") {
                                        popUpTo("login") { inclusive = true }
                                    }
                                },
                                onBackClick = { navController.navigateUp() }
                            )
                        }
                        composable("merchant") {
                            MerchantPage(
                                contentPadding = innerPadding, // Pass the padding from the main Scaffold
                                onBackClick = { navController.navigate("home") },
                                onLogout = {
                                    // Simple navigation back to home
                                    navController.navigate("home") { popUpTo(0) }
                                }
                            )
                        }

                        composable("profile") {
                            ProfilePage(
                                currentPreference = themePreference,
                                onPreferenceChange = { themePreference = it },
                                onLogoutClick = {
                                    auth.signOut()
                                    isLoggedIn = false
                                    userRole = "user"
                                    navController.navigate("home") {
                                        popUpTo(navController.graph.id) { inclusive = true }
                                    }
                                },
                                onCartClick = { navController.navigate("cart") }
                            )
                        }

                        composable("chats") { ChatsPage() }

                        composable(
                            route = "productDetail/{productId}",
                            arguments = listOf(navArgument("productId") { type = NavType.StringType })
                        ) { backStackEntry ->
                            val productId = backStackEntry.arguments?.getString("productId") ?: ""
                            ProductDetailPage(productId = productId, onBackClick = { navController.navigateUp() })
                        }

                        composable("cart") {
                            CartPage(onBackClick = { navController.navigateUp() }, onCheckoutClick = { navController.navigate("checkout") })
                        }

                        composable("checkout") {
                            CheckoutPage(onBackClick = { navController.navigateUp() }, onPlaceOrderClick = {
                                navController.navigate("home") { popUpTo(navController.graph.id) { inclusive = true } }
                            })
                        }

                        // Inside MainActivity.kt NavHost
                        composable("admin") {
                            AdminPage(
                                contentPadding = innerPadding, // Pass the padding from MainActivity's Scaffold
                                onBackClick = { navController.navigate("home") },
                                onLogout = {
                                    auth.signOut()
                                    isLoggedIn = false
                                    navController.navigate("home") { popUpTo(0) }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}