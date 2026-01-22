package com.example.mockup.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.*

enum class ThemePreference { Light, Dark, System }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfilePage(
    currentPreference: ThemePreference,
    onPreferenceChange: (ThemePreference) -> Unit,
    onLogoutClick: () -> Unit,
    onCartClick: () -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()
    val currentUser = auth.currentUser

    var userEmail by remember { mutableStateOf(currentUser?.email ?: "No Email Found") }
    var memberSince by remember { mutableStateOf("...") }

    // --- 1. FETCH THEME FROM FIRESTORE ON LOAD ---
    LaunchedEffect(currentUser?.uid) {
        currentUser?.uid?.let { uid ->
            db.collection("users").document(uid).get()
                .addOnSuccessListener { document ->
                    if (document.exists()) {
                        // Load Date Joined
                        val timestamp = document.get("createdAt") as? Timestamp
                        val sdf = SimpleDateFormat("MMM yyyy", Locale.getDefault())
                        memberSince = timestamp?.let { sdf.format(it.toDate()) } ?: "Nov 2025"

                        // Load Theme Preference
                        val savedTheme = document.getString("theme")
                        if (savedTheme != null) {
                            // Convert string back to Enum and update global state
                            val preference = try {
                                ThemePreference.valueOf(savedTheme)
                            } catch (e: Exception) {
                                ThemePreference.System
                            }
                            onPreferenceChange(preference)
                        }
                    }
                }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My Profile") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                ),
                actions = {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(Icons.Default.Settings, "Settings", tint = MaterialTheme.colorScheme.onPrimary)
                    }
                    ProfileSettingsMenu(
                        expanded = showMenu,
                        onDismiss = { showMenu = false },
                        currentPreference = currentPreference,
                        onPreferenceChange = { newPreference ->
                            // --- 2. SAVE THEME TO FIRESTORE ON CHANGE ---
                            currentUser?.uid?.let { uid ->
                                db.collection("users").document(uid)
                                    .update("theme", newPreference.name) // Save as "Light", "Dark", etc.
                            }
                            onPreferenceChange(newPreference)
                            showMenu = false
                        },
                        onLogoutClick = {
                            auth.signOut()
                            onLogoutClick()
                        }
                    )
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ProfileHeader(email = userEmail, dateJoined = memberSince)
            Spacer(modifier = Modifier.height(16.dp))
            ProfileOptionsSection(onCartClick = onCartClick)
            Spacer(modifier = Modifier.height(24.dp))
            MyPurchases()
            Spacer(modifier = Modifier.height(24.dp))
            CarbonFootprintTracker()
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ProfileHeader(email: String, dateJoined: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Welcome, User!", style = MaterialTheme.typography.headlineSmall)
            Text(email, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Member since $dateJoined", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.width(16.dp))
        Icon(Icons.Default.AccountCircle, null, modifier = Modifier.size(80.dp), tint = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun ProfileSettingsMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    currentPreference: ThemePreference,
    onPreferenceChange: (ThemePreference) -> Unit,
    onLogoutClick: () -> Unit
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(text = { Text("Theme") }, onClick = {}, enabled = false)
        ThemeDropdownItem("Light Mode", currentPreference == ThemePreference.Light) { onPreferenceChange(ThemePreference.Light) }
        ThemeDropdownItem("Dark Mode", currentPreference == ThemePreference.Dark) { onPreferenceChange(ThemePreference.Dark) }
        ThemeDropdownItem("System Setting", currentPreference == ThemePreference.System) { onPreferenceChange(ThemePreference.System) }
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        DropdownMenuItem(
            text = { Text("Log Out") },
            leadingIcon = { Icon(Icons.Default.Logout, null, tint = MaterialTheme.colorScheme.error) },
            onClick = onLogoutClick
        )
    }
}

@Composable
private fun ThemeDropdownItem(text: String, selected: Boolean, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(text) }, onClick = onClick, leadingIcon = { RadioButton(selected, null) })
}

@Composable
private fun ProfileOptionsSection(onCartClick: () -> Unit) {
    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        ProfileOptionRow(Icons.Default.FavoriteBorder, "My Wishlist") { }
        HorizontalDivider()
        ProfileOptionRow(Icons.Default.ShoppingCart, "My Cart", onCartClick)
    }
}

@Composable
private fun MyPurchases() {
    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("My Purchases", style = MaterialTheme.typography.titleLarge)
            TextButton(onClick = {}) { Text("View All >") }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround) {
            PurchaseStatusIcon(Icons.Default.Wallet, "To Pay")
            PurchaseStatusIcon(Icons.Default.Inventory2, "To Ship")
            PurchaseStatusIcon(Icons.Default.LocalShipping, "To Receive")
            PurchaseStatusIcon(Icons.Default.StarRate, "To Rate")
        }
    }
}

@Composable
private fun CarbonFootprintTracker() {
    Card(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
    ) {
        Column(modifier = Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.Eco, null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary)
            Text("Your Green Impact", style = MaterialTheme.typography.titleLarge)
            Text("12.5 kg", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
            Text("of CO₂ saved by shopping green!", style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun ProfileOptionRow(icon: ImageVector, text: String, onClick: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.width(16.dp))
        Text(text, modifier = Modifier.weight(1f))
        Icon(Icons.Default.ChevronRight, null)
    }
}

@Composable
private fun PurchaseStatusIcon(icon: ImageVector, text: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
        Text(text, style = MaterialTheme.typography.labelMedium)
    }
}