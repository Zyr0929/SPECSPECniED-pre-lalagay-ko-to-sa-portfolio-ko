package com.example.mockup.ui.screens

import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query

// --- 1. DATA MODELS ---
data class Product(
    val id: String = "",
    val title: String = "",
    val price: String = "",
    val category: String = ""
)

data class ProductRequest(val id: Int, val productName: String, val merchantName: String)
data class RefundRequest(val id: Int, val orderId: String, val amount: Double)
data class UserReport(val id: Int, val reportedUser: String, val reason: String)

// --- 2. DUMMY DATA ---
val dummyProductRequests = listOf(
    ProductRequest(1, "Handmade Woven Basket", "Merchant A"),
    ProductRequest(2, "Recycled Glass Tumblers", "Merchant C")
)
val dummyRefundRequests = listOf(
    RefundRequest(1, "#1234", 159.00),
    RefundRequest(2, "#1235", 9.00)
)
val dummyUserReports = listOf(
    UserReport(1, "User_Spammer", "Spamming chat messages"),
    UserReport(2, "Merchant_XYZ", "Item not as described")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPage(onBackClick: () -> Unit, onLogout: () -> Unit, contentPadding: PaddingValues) {
    val db = FirebaseFirestore.getInstance()
    val context = LocalContext.current

    var products by remember { mutableStateOf<List<Product>>(emptyList()) }
    var showAddDialog by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(true) }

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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Admin Dashboard") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onLogout) {
                        // High-contrast Dark Logout Icon
                        Icon(
                            imageVector = Icons.Default.Logout,
                            contentDescription = "Log Out",
                            tint = Color(0xFF1A1C1E)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { paddingValues ->
        // --- FIXED: paddingValues handles the Bottom Bar height ---
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            item { AdminDashboardSummary() }

            // --- DUMMY SECTIONS ---
            item { SectionTitle(title = "Pending Product Approvals") }
            items(dummyProductRequests) { request ->
                ProductRequestItem(request = request, onViewClick = { })
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            }

            item { SectionTitle(title = "Pending Refund Requests") }
            items(dummyRefundRequests) { request ->
                RefundRequestItem(request = request, onApprove = { }, onDeny = { })
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            }

            item { SectionTitle(title = "New User Reports") }
            items(dummyUserReports) { report ->
                UserReportItem(report = report, onViewClick = { })
                HorizontalDivider(Modifier.padding(horizontal = 16.dp))
            }

            // --- LIVE INVENTORY SECTION WITH ADD BUTTON ---
            item {
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Live Inventory Management",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Button(
                        onClick = { showAddDialog = true },
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Default.Add, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add New")
                    }
                }
            }

            if (isLoading) {
                item { Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) { CircularProgressIndicator() } }
            } else {
                items(products) { product ->
                    PaddingWrapper {
                        AdminProductItem(
                            product = product,
                            onDelete = {
                                db.collection("products").document(product.id).delete()
                                    .addOnSuccessListener { Toast.makeText(context, "Deleted ${product.title}", Toast.LENGTH_SHORT).show() }
                            }
                        )
                    }
                }
            }

            // Extra bottom spacer so the last item isn't touching the bottom bar
            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    if (showAddDialog) {
        AddProductDialog(
            onDismiss = { showAddDialog = false },
            onProductAdded = { newProduct ->
                val productMap = hashMapOf(
                    "title" to newProduct.title,
                    "price" to newProduct.price,
                    "category" to newProduct.category,
                    "timestamp" to Timestamp.now()
                )
                db.collection("products").add(productMap).addOnSuccessListener {
                    showAddDialog = false
                    Toast.makeText(context, "Product Added!", Toast.LENGTH_SHORT).show()
                }
            }
        )
    }
}

// --- SUB-COMPOSABLES ---

@Composable
private fun AdminDashboardSummary() {
    Column(modifier = Modifier.padding(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            SummaryCard("Product Requests", dummyProductRequests.size, Icons.Default.Inventory, Modifier.weight(1f))
            SummaryCard("Refund Requests", dummyRefundRequests.size, Icons.Default.RequestQuote, Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            SummaryCard("User Reports", dummyUserReports.size, Icons.Default.ReportProblem, Modifier.weight(1f))
            SummaryCard("Total Users", 120, Icons.Default.People, Modifier.weight(1f))
        }
    }
}

@Composable
private fun SummaryCard(title: String, count: Int, icon: ImageVector, modifier: Modifier = Modifier) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Icon(icon, contentDescription = title, tint = MaterialTheme.colorScheme.primary)
            Spacer(modifier = Modifier.height(8.dp))
            Text("$count", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(title, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun AdminProductItem(product: Product, onDelete: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth(), elevation = CardDefaults.cardElevation(2.dp)) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(product.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(product.price, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                Text(product.category, style = MaterialTheme.typography.labelSmall)
            }
            IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddProductDialog(onDismiss: () -> Unit, onProductAdded: (Product) -> Unit) {
    var title by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Tea") }
    val categories = listOf("Tea", "Produce", "Homewares", "Personal Care")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add New Product") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Product Name") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text("Price (e.g. ₱50)") }, modifier = Modifier.fillMaxWidth())
                Text("Category", style = MaterialTheme.typography.labelMedium)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) },
                            modifier = Modifier.padding(end = 4.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { if (title.isNotBlank() && price.isNotBlank()) onProductAdded(Product(title = title, price = price, category = category)) }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun SectionTitle(title: String) {
    Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.fillMaxWidth().padding(16.dp, 16.dp, 16.dp, 8.dp))
}

@Composable
private fun ProductRequestItem(request: ProductRequest, onViewClick: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(16.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(request.productName, style = MaterialTheme.typography.titleMedium)
            Text("From: ${request.merchantName}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        OutlinedButton(onClick = onViewClick) { Text("View") }
    }
}

@Composable
private fun RefundRequestItem(request: RefundRequest, onApprove: () -> Unit, onDeny: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(16.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Order #${request.orderId}", style = MaterialTheme.typography.titleMedium)
            Text("Amount: ₱${"%.2f".format(request.amount)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row {
            IconButton(onClick = onDeny) { Icon(Icons.Default.Close, null, tint = MaterialTheme.colorScheme.error) }
            IconButton(onClick = onApprove) { Icon(Icons.Default.CheckCircle, null, tint = MaterialTheme.colorScheme.primary) }
        }
    }
}

@Composable
private fun UserReportItem(report: UserReport, onViewClick: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(16.dp, 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text("Reported: ${report.reportedUser}", style = MaterialTheme.typography.titleMedium)
            Text("Reason: ${report.reason}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        OutlinedButton(onClick = onViewClick) { Text("View") }
    }
}

@Composable
private fun PaddingWrapper(content: @Composable () -> Unit) {
    Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) { content() }
}