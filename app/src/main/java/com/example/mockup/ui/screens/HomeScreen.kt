package com.example.mockup.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.mockup.ui.components.ProductCard
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query

@OptIn(ExperimentalComposeUiApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    contentPadding: PaddingValues,
    onProductClick: (Product) -> Unit,
    onCartClick: () -> Unit
) {
    // --- FIREBASE & CONTEXT SETUP ---
    val db = FirebaseFirestore.getInstance()
    val auth = FirebaseAuth.getInstance()
    val userId = auth.currentUser?.uid
    val context = LocalContext.current

    var products by remember { mutableStateOf<List<Product>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    // --- UI STATE ---
    var searchQuery by remember { mutableStateOf("") }
    val categories = listOf("All", "Tea", "Produce", "Homewares", "Personal Care")
    var selectedCategory by remember { mutableStateOf(categories.first()) }
    var isSearchActive by remember { mutableStateOf(false) }
    val keyboardController = LocalSoftwareKeyboardController.current

    // Real-time Database Listener
    LaunchedEffect(Unit) {
        db.collection("products")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (snapshot != null) {
                    products = snapshot.documents.mapNotNull { doc ->
                        doc.toObject(Product::class.java)?.copy(id = doc.id)
                    }
                }
                isLoading = false
            }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.primary)
                .statusBarsPadding()
        ) {
            HomeTopBar(
                searchQuery = searchQuery,
                onSearchQueryChange = { searchQuery = it },
                onFocusChange = { isFocused -> isSearchActive = isFocused },
                onCartClick = onCartClick
            )
            CategoryRow(
                categories = categories,
                selectedCategory = selectedCategory,
                onCategoryClick = { selectedCategory = it }
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(bottom = contentPadding.calculateBottomPadding())
        ) {
            if (isSearchActive) {
                SearchRecommendations(
                    suggestions = listOf("Organic Tea", "Bamboo", "Soap"),
                    onSuggestionClick = { suggestion ->
                        searchQuery = suggestion
                        isSearchActive = false
                        keyboardController?.hide()
                    }
                )
            } else if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else {
                val filteredProducts = products.filter { product ->
                    val matchesCategory = selectedCategory == "All" || product.category == selectedCategory
                    val matchesSearch = product.title.contains(searchQuery, ignoreCase = true)
                    matchesCategory && matchesSearch
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredProducts) { product ->
                        ProductCard(
                            title = product.title,
                            price = product.price,
                            onClick = { onProductClick(product) },
                            onAddToCartClick = {
                                if (userId == null) {
                                    Toast.makeText(context, "Please log in to add items", Toast.LENGTH_SHORT).show()
                                } else {
                                    // Reference to this user's unique cart entry
                                    val cartRef = db.collection("users").document(userId)
                                        .collection("cart").document(product.id)

                                    cartRef.get().addOnSuccessListener { document ->
                                        if (document.exists()) {
                                            val currentQty = document.getLong("quantity") ?: 0
                                            cartRef.update("quantity", currentQty + 1)
                                                .addOnSuccessListener {
                                                    Toast.makeText(context, "Added another ${product.title}!", Toast.LENGTH_SHORT).show()
                                                }
                                        } else {
                                            val cartItem = hashMapOf(
                                                "productId" to product.id,
                                                "title" to product.title,
                                                "price" to product.price,
                                                "quantity" to 1
                                            )
                                            cartRef.set(cartItem).addOnSuccessListener {
                                                Toast.makeText(context, "Added to cart!", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }.addOnFailureListener { e ->
                                        Toast.makeText(context, "Error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

// --- TOP BAR, CATEGORIES, SEARCH RECOMMENDATIONS, AND BOTTOM BAR STAY THE SAME ---
// (Keep your existing implementations of HomeTopBar, CategoryRow, SearchRecommendations, and HomeBottomBar below)

// --- TOP BAR ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeTopBar(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onFocusChange: (Boolean) -> Unit,
    onCartClick: () -> Unit
) {
    TopAppBar(
        title = {
            TextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Search SPEC...") },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp)
                    .clip(RoundedCornerShape(50))
                    .onFocusChanged { onFocusChange(it.isFocused) },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                singleLine = true
            )
        },
        actions = {
            IconButton(onClick = onCartClick) {
                Icon(Icons.Default.ShoppingCart, null, tint = MaterialTheme.colorScheme.onPrimary)
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.primary)
    )
}

// --- CATEGORIES ---
@Composable
fun CategoryRow(categories: List<String>, selectedCategory: String, onCategoryClick: (String) -> Unit) {
    LazyRow(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp, start = 12.dp, end = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(categories) { category ->
            val isSelected = category == selectedCategory
            Surface(
                onClick = { onCategoryClick(category) },
                shape = RoundedCornerShape(16.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
                contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onPrimary
            ) {
                Text(category, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
            }
        }
    }
}

// --- SEARCH RECOMMENDATIONS ---
@Composable
fun SearchRecommendations(suggestions: List<String>, onSuggestionClick: (String) -> Unit) {
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        item { Text("Recent Searches", modifier = Modifier.padding(16.dp), fontWeight = FontWeight.Bold) }
        items(suggestions) { suggestion ->
            Row(modifier = Modifier.fillMaxWidth().clickable { onSuggestionClick(suggestion) }.padding(16.dp)) {
                Icon(Icons.Default.History, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.width(16.dp))
                Text(suggestion)
            }
        }
    }
}

// --- THE BOTTOM BAR (RESTORED) ---
@Composable
fun HomeBottomBar(currentRoute: String?, onIconClick: (String) -> Unit) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        NavigationBarItem(
            selected = currentRoute == "home",
            onClick = { onIconClick("home") },
            icon = { Icon(Icons.Default.Home, null) },
            label = { Text("Home") }
        )
        NavigationBarItem(
            selected = currentRoute == "chats",
            onClick = { onIconClick("chats") },
            icon = { Icon(Icons.Default.ChatBubbleOutline, null) },
            label = { Text("Chats") }
        )
        NavigationBarItem(
            selected = currentRoute == "profile" || currentRoute == "login",
            onClick = { onIconClick("profile") },
            icon = { Icon(Icons.Default.Person, null) },
            label = { Text("Profile") }
        )
    }
}