package com.example.mockup.ui.screens

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.mockup.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductDetailPage(
    productId: String,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val db = FirebaseFirestore.getInstance()
    val auth = FirebaseAuth.getInstance()
    val userId = auth.currentUser?.uid

    var product by remember { mutableStateOf<Product?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isAddingToCart by remember { mutableStateOf(false) }

    // Fetch product details
    LaunchedEffect(productId) {
        db.collection("products").document(productId).get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    product = document.toObject(Product::class.java)?.copy(id = document.id)
                }
                isLoading = false
            }
            .addOnFailureListener {
                isLoading = false
            }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(product?.title ?: "Product Details") },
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
            if (product != null) {
                BottomAppBar(containerColor = MaterialTheme.colorScheme.surface) {
                    Button(
                        enabled = !isAddingToCart,
                        onClick = {
                            if (userId == null) {
                                Toast.makeText(context, "Please log in first", Toast.LENGTH_SHORT).show()
                                return@Button
                            }

                            isAddingToCart = true
                            val cartRef = db.collection("users").document(userId)
                                .collection("cart").document(productId)

                            // Check if item exists to update quantity instead of duplicating
                            cartRef.get().addOnSuccessListener { document ->
                                if (document.exists()) {
                                    val currentQty = document.getLong("quantity") ?: 0
                                    cartRef.update("quantity", currentQty + 1)
                                        .addOnSuccessListener {
                                            isAddingToCart = false
                                            Toast.makeText(context, "Quantity updated!", Toast.LENGTH_SHORT).show()
                                        }
                                } else {
                                    val cartItem = hashMapOf(
                                        "productId" to productId,
                                        "title" to product!!.title,
                                        "price" to product!!.price,
                                        "quantity" to 1
                                    )
                                    cartRef.set(cartItem).addOnSuccessListener {
                                        isAddingToCart = false
                                        Toast.makeText(context, "Added to cart!", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }.addOnFailureListener {
                                isAddingToCart = false
                                Toast.makeText(context, "Failed to add to cart", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    ) {
                        if (isAddingToCart) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White)
                        } else {
                            Text(text = "Add to Cart - ${product?.price}")
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (product == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Product not found")
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
                item {
                    Image(
                        painter = painterResource(id = R.drawable.icon),
                        contentDescription = product?.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                    )
                }

                item {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(text = product?.title ?: "", style = MaterialTheme.typography.headlineLarge)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = product?.price ?: "",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Star, contentDescription = null, tint = Color(0xFFFFC107))
                            Text(" (1,203 Reviews)", modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }

                item {
                    Section(title = "Description") {
                        Text(
                            text = "This is a high-quality, eco-friendly ${product?.title}. Made from sustainable materials.",
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }

                item {
                    Section(title = "Eco Impact") {
                        EcoImpactComparison()
                    }
                }
            }
        }
    }
}

// ... Keep your Section, Chip, and EcoImpactComparison functions as they were ...

// ... Keep your Section, Chip, and EcoImpactComparison functions as they were ...

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 12.dp)
        )
        content()
    }
}

@Composable
private fun Chip(icon: ImageVector, text: String) {
    Card(
        shape = MaterialTheme.shapes.small,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun EcoImpactComparison() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            // This Product
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.Eco, contentDescription = "Eco", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                Spacer(modifier = Modifier.height(8.dp))
                Text("This Product", style = MaterialTheme.typography.titleMedium)
                Text("0.2 kg CO₂", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }

            // Spacer line
            Box(Modifier.width(1.dp).height(80.dp).background(MaterialTheme.colorScheme.outline))

            // Normal Product
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Default.Info, contentDescription = "Normal", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(32.dp))
                Spacer(modifier = Modifier.height(8.dp))
                Text("Normal Product", style = MaterialTheme.typography.titleMedium)
                Text("1.5 kg CO₂", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
            }
        }

        Text(
            "You save 1.3 kg of CO₂ with this choice!",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
        )
    }
}

