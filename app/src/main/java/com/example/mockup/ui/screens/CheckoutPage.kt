package com.example.mockup.ui.screens

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.mockup.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

// --- Models ---
// Re-defining this here to ensure no "Unresolved reference" errors
data class CartItem2(
    val id: String = "",
    val productId: String = "",
    val title: String = "",
    val price: String = "0",
    val quantity: Int = 0
)

data class ShippingOption(val name: String, val price: Double)

val dummyAddress = "Juan dela Cruz\n(+63) 912 345 6789\n123 Eco St., Quezon City, Metro Manila, 1101"
val dummyShippingOptions = listOf(
    ShippingOption("Standard (5-7 days)", 50.00),
    ShippingOption("Express (2-3 days)", 120.00)
)
val dummyPaymentMethods = listOf("Cash on Delivery", "Credit/Debit Card", "E-Wallet")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckoutPage(
    onBackClick: () -> Unit,
    onPlaceOrderClick: () -> Unit
) {
    val context = LocalContext.current
    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()
    val userId = auth.currentUser?.uid

    // Firebase States
    var cartItems by remember { mutableStateOf<List<CartItem>>(emptyList()) }
    var selectedShipping by remember { mutableStateOf(dummyShippingOptions.first()) }
    var selectedPayment by remember { mutableStateOf(dummyPaymentMethods.first()) }
    var message by remember { mutableStateOf("") }
    var eReceipt by remember { mutableStateOf(true) }
    var isLoading by remember { mutableStateOf(true) }

    // 1. Fetch the unique user's cart items from Firestore
    LaunchedEffect(userId) {
        if (userId != null) {
            db.collection("users").document(userId).collection("cart")
                .get()
                .addOnSuccessListener { snapshot ->
                    cartItems = snapshot.documents.mapNotNull { it.toObject(CartItem::class.java) }
                    isLoading = false
                }
                .addOnFailureListener {
                    isLoading = false
                    Toast.makeText(context, "Failed to load cart", Toast.LENGTH_SHORT).show()
                }
        }
    }

    // 2. Calculation logic (Parses String price to Double)
    val subtotal = cartItems.sumOf { item ->
        val numericPrice = item.price.replace("₱", "").replace(",", "").toDoubleOrNull() ?: 0.0
        numericPrice * item.quantity
    }
    val shippingFee = if (cartItems.isEmpty()) 0.0 else selectedShipping.price
    val voucherDiscount = 30.00
    val total = (subtotal + shippingFee - voucherDiscount).coerceAtLeast(0.0)
    val totalItems = cartItems.sumOf { it.quantity }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Checkout") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                ),
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                }
            )
        },
        bottomBar = {
            PlaceOrderBar(
                totalPrice = total,
                onPlaceOrderClick = {
                    if (cartItems.isNotEmpty()) {
                        onPlaceOrderClick()
                    } else {
                        Toast.makeText(context, "No items to order", Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }
    ) { paddingValues ->
        if (isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
                item { AddressSection(address = dummyAddress) }

                items(cartItems) { item ->
                    CheckoutItemRow(item = item)
                }

                item {
                    EcoSavingsSection(co2Savings = 2.5)
                    OrderOptionsSection(
                        message = message,
                        onMessageChange = { message = it },
                        eReceipt = eReceipt,
                        onEReceiptChange = { eReceipt = it }
                    )
                    ShippingOptionsSection(
                        options = dummyShippingOptions,
                        selected = selectedShipping,
                        onOptionSelected = { selectedShipping = it }
                    )
                    SectionRow(title = "Total Items", value = "$totalItems")
                    SectionRow(
                        title = "Voucher",
                        value = "- ₱${"%.2f".format(voucherDiscount)}",
                        valueColor = MaterialTheme.colorScheme.primary
                    )
                    PaymentMethodsSection(
                        options = dummyPaymentMethods,
                        selected = selectedPayment,
                        onOptionSelected = { selectedPayment = it }
                    )
                    PaymentDetailsSection(
                        subtotal = subtotal,
                        shippingFee = shippingFee,
                        voucherDiscount = voucherDiscount,
                        total = total
                    )
                }
            }
        }
    }
}

// --- Sub-Composables ---

@Composable
private fun AddressSection(address: String) {
    Card(
        modifier = Modifier.padding(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Delivery Address", style = MaterialTheme.typography.labelMedium)
                Text(address, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun CheckoutItemRow(item: CartItem) {
    val numericPrice = item.price.replace("₱", "").replace(",", "").toDoubleOrNull() ?: 0.0
    Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalAlignment = Alignment.Top
    ) {
        Image(
            painter = painterResource(id = R.drawable.icon),
            contentDescription = item.title,
            modifier = Modifier.size(64.dp).clip(RoundedCornerShape(4.dp)),
            contentScale = ContentScale.Crop
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(item.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Text("Qty: ${item.quantity}", style = MaterialTheme.typography.bodySmall)
        }
        Text("₱${"%.2f".format(numericPrice * item.quantity)}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
    }
    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
}

@Composable
private fun EcoSavingsSection(co2Savings: Double) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(8.dp)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Eco, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.width(12.dp))
        Text("You're saving ${co2Savings}kg of CO₂!", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun OrderOptionsSection(message: String, onMessageChange: (String) -> Unit, eReceipt: Boolean, onEReceiptChange: (Boolean) -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        OutlinedTextField(value = message, onValueChange = onMessageChange, label = { Text("Message for seller") }, modifier = Modifier.fillMaxWidth())
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Receive E-Receipt", style = MaterialTheme.typography.bodyLarge)
            Switch(checked = eReceipt, onCheckedChange = onEReceiptChange)
        }
    }
    HorizontalDivider(Modifier.padding(16.dp))
}

@Composable
private fun ShippingOptionsSection(options: List<ShippingOption>, selected: ShippingOption, onOptionSelected: (ShippingOption) -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        Text("Shipping Option", style = MaterialTheme.typography.titleMedium)
        options.forEach { option ->
            Row(Modifier.fillMaxWidth().selectable(selected = (option == selected), onClick = { onOptionSelected(option) }).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = (option == selected), onClick = { onOptionSelected(option) })
                Text(option.name, modifier = Modifier.weight(1f))
                Text("₱${"%.2f".format(option.price)}")
            }
        }
    }
    HorizontalDivider(Modifier.padding(16.dp))
}

@Composable
private fun SectionRow(title: String, value: String, valueColor: Color = MaterialTheme.colorScheme.onSurface, onClick: (() -> Unit)? = null) {
    Row(modifier = Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(value, fontWeight = FontWeight.Bold, color = valueColor)
    }
    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
}

@Composable
private fun PaymentMethodsSection(options: List<String>, selected: String, onOptionSelected: (String) -> Unit) {
    Column(modifier = Modifier.padding(16.dp)) {
        Text("Payment Method", style = MaterialTheme.typography.titleMedium)
        options.forEach { option ->
            Row(Modifier.fillMaxWidth().selectable(selected = (option == selected), onClick = { onOptionSelected(option) }).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = (option == selected), onClick = { onOptionSelected(option) })
                Text(option)
            }
        }
    }
    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
}

@Composable
private fun PaymentDetailsSection(subtotal: Double, shippingFee: Double, voucherDiscount: Double, total: Double) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Payment Details", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Subtotal"); Text("₱${"%.2f".format(subtotal)}") }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Shipping Fee"); Text("₱${"%.2f".format(shippingFee)}") }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Voucher"); Text("- ₱${"%.2f".format(voucherDiscount)}") }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Total", fontWeight = FontWeight.Bold); Text("₱${"%.2f".format(total)}", fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun PlaceOrderBar(totalPrice: Double, onPlaceOrderClick: () -> Unit) {
    BottomAppBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 8.dp) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("Total Price:", style = MaterialTheme.typography.bodySmall)
                Text("₱${"%.2f".format(totalPrice)}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Button(onClick = onPlaceOrderClick, modifier = Modifier.height(48.dp)) { Text("Place Order") }
        }
    }
}