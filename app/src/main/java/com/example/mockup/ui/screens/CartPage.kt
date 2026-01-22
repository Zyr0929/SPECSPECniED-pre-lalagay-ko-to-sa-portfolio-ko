package com.example.mockup.ui.screens

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.mockup.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

// Model defined here to ensure it's available for this file
data class CartItem(
    val id: String = "",
    val productId: String = "",
    val title: String = "",
    val price: String = "0",
    val quantity: Int = 0
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartPage(
    onBackClick: () -> Unit,
    onCheckoutClick: () -> Unit
) {
    val context = LocalContext.current
    val db = FirebaseFirestore.getInstance()
    val auth = FirebaseAuth.getInstance()
    val userId = auth.currentUser?.uid

    var cartItems by remember { mutableStateOf<List<CartItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    // Real-time Database Listener
    LaunchedEffect(userId) {
        if (userId != null) {
            db.collection("users").document(userId).collection("cart")
                .addSnapshotListener { snapshot, error ->
                    if (snapshot != null) {
                        cartItems = snapshot.documents.mapNotNull { doc ->
                            doc.toObject(CartItem::class.java)?.copy(id = doc.id)
                        }
                    }
                    isLoading = false
                }
        } else {
            // FIX: If no user is logged in, stop loading immediately
            isLoading = false
        }
    }

    // Dynamic Calculations
    val subtotal = cartItems.sumOf {
        (it.price.replace("₱", "").replace(",", "").toDoubleOrNull() ?: 0.0) * it.quantity
    }
    val shippingFee = if (cartItems.isEmpty()) 0.0 else 50.0
    val total = subtotal + shippingFee

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My Cart") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                ),
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        bottomBar = {
            // Only show the checkout bar if there are items
            if (cartItems.isNotEmpty()) {
                CheckoutBar(
                    totalPrice = total,
                    onCheckoutClick = onCheckoutClick
                )
            }
        }
    ) { paddingValues ->
        Box(modifier = Modifier.padding(paddingValues).fillMaxSize()) {
            when {
                isLoading -> {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                }
                userId == null -> {
                    // UI for guests
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Please log in to view your cart", style = MaterialTheme.typography.bodyLarge)
                    }
                }
                cartItems.isEmpty() -> {
                    Text("Your cart is empty", modifier = Modifier.align(Alignment.Center))
                }
                else -> {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(cartItems) { item ->
                            CartItemRow(
                                item = item,
                                onQuantityChange = { newQty ->
                                    val docRef = db.collection("users").document(userId!!)
                                        .collection("cart").document(item.id)
                                    if (newQty > 0) {
                                        docRef.update("quantity", newQty)
                                    } else {
                                        docRef.delete()
                                    }
                                }
                            )
                            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.surfaceVariant)
                        }

                        item {
                            OrderSummarySection(
                                subtotal = subtotal,
                                shippingFee = shippingFee,
                                co2Savings = cartItems.size * 1.2
                            )
                        }

                        // Spacer for bottom bar clearance
                        item { Spacer(modifier = Modifier.height(100.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun CartItemRow(item: CartItem, onQuantityChange: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(id = R.drawable.icon),
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(80.dp).clip(RoundedCornerShape(8.dp))
        )
        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(text = item.title, style = MaterialTheme.typography.titleMedium, maxLines = 2)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = item.price, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { onQuantityChange(item.quantity - 1) }, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.Remove, contentDescription = "Decrease")
            }
            Text(text = "${item.quantity}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
            IconButton(onClick = { onQuantityChange(item.quantity + 1) }, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.Add, contentDescription = "Increase")
            }
        }
    }
}

@Composable
private fun OrderSummarySection(subtotal: Double, shippingFee: Double, co2Savings: Double) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Eco, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Saving ${"%.1f".format(co2Savings)}kg of CO₂!", color = MaterialTheme.colorScheme.primary)
            }
            Spacer(modifier = Modifier.height(16.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Subtotal")
                Text("₱${"%.2f".format(subtotal)}")
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Shipping Fee")
                Text("₱${"%.2f".format(shippingFee)}")
            }
        }
    }
}

@Composable
private fun CheckoutBar(totalPrice: Double, onCheckoutClick: () -> Unit) {
    BottomAppBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 8.dp) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("Total Price:", style = MaterialTheme.typography.bodySmall)
                Text("₱${"%.2f".format(totalPrice)}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Button(onClick = onCheckoutClick, modifier = Modifier.height(48.dp)) {
                Text("Checkout")
            }
        }
    }
}