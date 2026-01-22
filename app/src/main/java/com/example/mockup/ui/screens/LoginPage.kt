package com.example.mockup.ui.screens

import android.content.Context
import android.widget.Toast
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.mockup.R
import com.example.mockup.ui.theme.MockupTheme
import com.facebook.CallbackManager
import com.facebook.FacebookCallback
import com.facebook.FacebookException
import com.facebook.login.LoginManager
import com.facebook.login.LoginResult
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FacebookAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore

// 1. Added CompleteSocialProfile to handle missing data after Google Login
private enum class LoginMode { User, Admin, Register, CompleteSocialProfile }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginPage(
    onUserLogin: () -> Unit,
    onAdminLogin: () -> Unit,
    onMerchantLogin: () -> Unit,
    onBackClick: () -> Unit
) {
    var loginMode by rememberSaveable { mutableStateOf(LoginMode.User) }
    var isLoading by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()
    val callbackManager = remember { CallbackManager.Factory.create() }

    // --- GOOGLE LOGIN LAUNCHER ---
    val googleSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
        try {
            val account = task.getResult(ApiException::class.java)!!
            val credential = GoogleAuthProvider.getCredential(account.idToken, null)
            isLoading = true
            auth.signInWithCredential(credential).addOnCompleteListener { taskResult ->
                if (taskResult.isSuccessful) {
                    val uid = auth.currentUser?.uid ?: ""

                    // 2. CHECK IF USER DATA EXISTS IN FIRESTORE
                    db.collection("users").document(uid).get()
                        .addOnSuccessListener { document ->
                            isLoading = false
                            if (document.exists()) {
                                onUserLogin() // Profile is complete, proceed to home
                            } else {
                                loginMode = LoginMode.CompleteSocialProfile // Missing details, show form
                            }
                        }
                        .addOnFailureListener {
                            isLoading = false
                            Toast.makeText(context, "Database Error", Toast.LENGTH_SHORT).show()
                        }
                } else {
                    isLoading = false
                    Toast.makeText(context, "Error: ${taskResult.exception?.localizedMessage}", Toast.LENGTH_LONG).show()
                }
            }
        } catch (e: ApiException) {
            isLoading = false
            Toast.makeText(context, "Google Sign In Failed", Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                ),
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
                    .imePadding(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = when (loginMode) {
                                LoginMode.User -> "Log In"
                                LoginMode.Admin -> "Admin Log In"
                                LoginMode.Register -> "Register"
                                LoginMode.CompleteSocialProfile -> "Complete Profile"
                            },
                            style = MaterialTheme.typography.headlineLarge
                        )
                    }
                    Image(painter = painterResource(id = R.drawable.icon), contentDescription = null, modifier = Modifier.size(64.dp))
                }

                Spacer(modifier = Modifier.height(32.dp))

                when (loginMode) {
                    LoginMode.User -> UserLoginForm(
                        onLoginSuccess = onUserLogin,
                        onRegisterClick = { loginMode = LoginMode.Register },
                        onAdminClick = { loginMode = LoginMode.Admin },
                        onMerchantSimulate = onMerchantLogin,
                        onGoogleClick = {
                            val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                                .requestIdToken(context.getString(R.string.default_web_client_id))
                                .requestEmail().build()
                            val client = GoogleSignIn.getClient(context, gso)
                            googleSignInLauncher.launch(client.signInIntent)
                        },
                        onFacebookClick = {
                            isLoading = true
                            handleFacebookLogin(context, callbackManager) {
                                // 3. FACEBOOK CHECK (Same logic as Google)
                                val uid = auth.currentUser?.uid ?: ""
                                db.collection("users").document(uid).get().addOnSuccessListener { doc ->
                                    isLoading = false
                                    if (doc.exists()) onUserLogin() else loginMode = LoginMode.CompleteSocialProfile
                                }
                            }
                        }
                    )
                    LoginMode.Admin -> AdminLoginForm(
                        onAdminLoginSuccess = onAdminLogin,
                        onUserClick = { loginMode = LoginMode.User }
                    )
                    LoginMode.Register -> RegisterForm(
                        onRegisterSuccess = { loginMode = LoginMode.User },
                        onLoginClick = { loginMode = LoginMode.User }
                    )
                    // 4. NEW FORM FOR SOCIAL USERS
                    LoginMode.CompleteSocialProfile -> CompleteSocialProfileForm(
                        onSuccess = onUserLogin
                    )
                }
            }

            if (isLoading) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)) {
                    Box(contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                }
            }
        }
    }
}

// 5. THE COMPLETION FORM COMPOSABLE
@Composable
private fun CompleteSocialProfileForm(onSuccess: () -> Unit) {
    var birthdate by rememberSaveable { mutableStateOf("") }
    var address by rememberSaveable { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "Welcome! We just need a few more details to finish your account.",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        // Birthdate Field with 8-character limit and auto-slashes
        OutlinedTextField(
            value = birthdate,
            onValueChange = {
                // Checks if input is digit and length <= 8 to stop more inputs after MMDDYYYY
                if (it.all { char -> char.isDigit() } && it.length <= 8) birthdate = it
            },
            label = { Text("Birthdate (MM/DD/YYYY)") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            visualTransformation = DateTransformation(),
            leadingIcon = { Icon(Icons.Default.CalendarToday, null) }
        )
        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = address,
            onValueChange = { address = it },
            label = { Text("Address") },
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = { Icon(Icons.Default.Home, null) }
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = {
                if (birthdate.length < 8 || address.isBlank()) {
                    Toast.makeText(context, "Please complete all fields", Toast.LENGTH_SHORT).show()
                    return@Button
                }

                isLoading = true
                val uid = auth.currentUser?.uid ?: ""
                val formattedDate = "${birthdate.substring(0, 2)}/${birthdate.substring(2, 4)}/${birthdate.substring(4)}"

                // Collect Social Data + Local Inputs
                val userProfile = hashMapOf(
                    // Gets name from Google/FB or uses "New User" as fallback
                    "name" to (auth.currentUser?.displayName ?: "New User"),
                    "email" to (auth.currentUser?.email ?: ""),
                    "birthdate" to formattedDate,
                    "address" to address,
                    "role" to "user",
                    "theme" to "System",
                    "createdAt" to com.google.firebase.Timestamp.now()
                )

                db.collection("users").document(uid).set(userProfile)
                    .addOnSuccessListener {
                        isLoading = false
                        onSuccess()
                    }
                    .addOnFailureListener { e ->
                        isLoading = false
                        // ERROR POP-UP
                        Toast.makeText(context, "Error: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                    }
            },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            enabled = !isLoading
        ) {
            if (isLoading) CircularProgressIndicator(modifier = Modifier.size(24.dp))
            else Text("Finish Registration")
        }
    }
}
@Composable
private fun UserLoginForm(
    onLoginSuccess: () -> Unit,
    onRegisterClick: () -> Unit,
    onAdminClick: () -> Unit,
    onMerchantSimulate: () -> Unit,
    onGoogleClick: () -> Unit,
    onFacebookClick: () -> Unit
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    var isVerifying by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val auth = FirebaseAuth.getInstance()

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        OutlinedTextField(
            value = email, onValueChange = { email = it },
            label = { Text("Email") }, modifier = Modifier.fillMaxWidth(),
            leadingIcon = { Icon(Icons.Default.Person, null) }
        )
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(
            value = password, onValueChange = { password = it },
            label = { Text("Password") }, modifier = Modifier.fillMaxWidth(),
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                val image = if (passwordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff
                IconButton(onClick = { passwordVisible = !passwordVisible }) { Icon(imageVector = image, null) }
            }
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = {
                if (email.isNotBlank() && password.isNotBlank()) {
                    isVerifying = true
                    auth.signInWithEmailAndPassword(email.trim(), password)
                        .addOnCompleteListener { isVerifying = false; if (it.isSuccessful) onLoginSuccess() else Toast.makeText(context, "Error: ${it.exception?.localizedMessage}", Toast.LENGTH_LONG).show() }
                }
            },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            enabled = !isVerifying
        ) {
            if (isVerifying) CircularProgressIndicator(modifier = Modifier.size(24.dp)) else Text("Log In")
        }

        Spacer(modifier = Modifier.height(32.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            HorizontalDivider(modifier = Modifier.weight(1f))
            Text("or log in with", modifier = Modifier.padding(horizontal = 8.dp))
            HorizontalDivider(modifier = Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.height(24.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            OutlinedButton(onClick = onGoogleClick, modifier = Modifier.weight(1f)) { Text("Google") }
            OutlinedButton(onClick = onFacebookClick, modifier = Modifier.weight(1f)) { Text("Facebook") }
        }
        Spacer(modifier = Modifier.height(32.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = onRegisterClick) { Text("No account? Register") }
            TextButton(onClick = onAdminClick) { Text("Log in as Admin") }
        }
        TextButton(onClick = onMerchantSimulate) { Text("Simulate Merchant Account") }
    }
}

@Composable
private fun AdminLoginForm(onAdminLoginSuccess: () -> Unit, onUserClick: () -> Unit) {
    var adminEmail by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()
    val context = LocalContext.current

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        OutlinedTextField(value = adminEmail, onValueChange = { adminEmail = it }, label = { Text("Admin Email") }, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Password") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(32.dp))
        Button(
            onClick = {
                isLoading = true
                auth.signInWithEmailAndPassword(adminEmail.trim(), password).addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        val uid = auth.currentUser?.uid ?: ""
                        db.collection("users").document(uid).get().addOnSuccessListener { doc ->
                            isLoading = false
                            if (doc.getString("role") == "admin") onAdminLoginSuccess()
                            else { auth.signOut(); Toast.makeText(context, "Access Denied: Not Admin", Toast.LENGTH_LONG).show() }
                        }
                    } else { isLoading = false; Toast.makeText(context, "Login Failed", Toast.LENGTH_SHORT).show() }
                }
            },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            enabled = !isLoading
        ) { Text(if (isLoading) "Verifying..." else "Admin Log In") }
        TextButton(onClick = onUserClick) { Text("Log in as User") }
    }
}

@Composable
private fun RegisterForm(
    onRegisterSuccess: () -> Unit,
    onLoginClick: () -> Unit
) {
    // State variables for form fields
    var name by rememberSaveable { mutableStateOf("") } // NEW: Full Name state
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var birthdate by rememberSaveable { mutableStateOf("") } // Stores raw digits only
    var address by rememberSaveable { mutableStateOf("") }
    var retypePassword by rememberSaveable { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()
    val context = LocalContext.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // --- NEW: Full Name Field ---
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Full Name") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) }
        )
        Spacer(modifier = Modifier.height(8.dp))

        // Email Field
        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            leadingIcon = { Icon(Icons.Default.Email, contentDescription = null) }
        )
        Spacer(modifier = Modifier.height(8.dp))

        // Birthdate Field with Auto-Slashes
        OutlinedTextField(
            value = birthdate,
            onValueChange = { input ->
                // Only allow digits and max 8 characters (MMDDYYYY)
                if (input.all { it.isDigit() } && input.length <= 8) {
                    birthdate = input
                }
            },
            label = { Text("Birthdate (MM/DD/YYYY)") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            visualTransformation = DateTransformation(),
            leadingIcon = { Icon(Icons.Default.CalendarToday, contentDescription = null) }
        )
        Spacer(modifier = Modifier.height(8.dp))

        // Address Field
        OutlinedTextField(
            value = address,
            onValueChange = { address = it },
            label = { Text("Address") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            leadingIcon = { Icon(Icons.Default.Home, contentDescription = null) }
        )
        Spacer(modifier = Modifier.height(8.dp))

        // Password Field
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            modifier = Modifier.fillMaxWidth(),
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) }
        )
        Spacer(modifier = Modifier.height(8.dp))

        // Retype Password Field
        OutlinedTextField(
            value = retypePassword,
            onValueChange = { retypePassword = it },
            label = { Text("Retype Password") },
            modifier = Modifier.fillMaxWidth(),
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null) }
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Register Button
        Button(
            onClick = {
                // 1. Validation Logic
                if (name.isBlank() || email.isBlank() || birthdate.length < 8 || address.isBlank() || password.isBlank()) {
                    Toast.makeText(context, "Please complete all fields correctly", Toast.LENGTH_SHORT).show()
                    return@Button
                }

                if (password != retypePassword) {
                    Toast.makeText(context, "Passwords do not match", Toast.LENGTH_SHORT).show()
                    return@Button
                }

                if (password.length < 6) {
                    Toast.makeText(context, "Password must be at least 6 characters", Toast.LENGTH_SHORT).show()
                    return@Button
                }

                isLoading = true

                // 2. Create Firebase Auth Account
                auth.createUserWithEmailAndPassword(email.trim(), password)
                    .addOnCompleteListener { task ->
                        if (task.isSuccessful) {
                            val uid = auth.currentUser?.uid ?: ""

                            // Format birthdate with slashes before saving to Firestore
                            val formattedDate = "${birthdate.substring(0, 2)}/${birthdate.substring(2, 4)}/${birthdate.substring(4)}"

                            // 3. Create User Profile in Firestore
                            val userProfile = hashMapOf(
                                "name" to name,              // SAVED: Full Name
                                "email" to email.trim(),
                                "birthdate" to formattedDate,
                                "address" to address,
                                "role" to "user",
                                "theme" to "System",         // SAVED: Default Theme
                                "createdAt" to com.google.firebase.Timestamp.now()
                            )

                            db.collection("users").document(uid).set(userProfile)
                                .addOnSuccessListener {
                                    isLoading = false
                                    Toast.makeText(context, "Registration Successful!", Toast.LENGTH_SHORT).show()
                                    onRegisterSuccess()
                                }
                                .addOnFailureListener { e ->
                                    isLoading = false
                                    Toast.makeText(context, "Database Error: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                                }
                        } else {
                            isLoading = false
                            Toast.makeText(context, "Auth Error: ${task.exception?.localizedMessage}", Toast.LENGTH_LONG).show()
                        }
                    }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            enabled = !isLoading
        ) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            } else {
                Text("Register")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        TextButton(onClick = onLoginClick) {
            Text("Already have an account? Log in")
        }
    }
}


/**
 * VisualTransformation to automatically add '/' as the user types
 */
class DateTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val rawText = text.text
        var out = ""
        for (i in rawText.indices) {
            out += rawText[i]
            if (i == 1 || i == 3) out += "/"
        }

        val dateOffsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                if (offset <= 1) return offset
                if (offset <= 3) return offset + 1
                if (offset <= 8) return offset + 2
                return 10
            }

            override fun transformedToOriginal(offset: Int): Int {
                if (offset <= 2) return offset
                if (offset <= 5) return offset - 1
                if (offset <= 10) return offset - 2
                return 8
            }
        }

        return TransformedText(AnnotatedString(out), dateOffsetMapping)
    }
}

private fun handleFacebookLogin(context: Context, callbackManager: CallbackManager, onLoginSuccess: () -> Unit) {
    val auth = FirebaseAuth.getInstance()
    LoginManager.getInstance().registerCallback(callbackManager, object : FacebookCallback<LoginResult> {
        override fun onSuccess(result: LoginResult) {
            val credential = FacebookAuthProvider.getCredential(result.accessToken.token)
            auth.signInWithCredential(credential).addOnCompleteListener { if (it.isSuccessful) onLoginSuccess() }
        }
        override fun onCancel() {}
        override fun onError(error: FacebookException) { Toast.makeText(context, "FB Error", Toast.LENGTH_SHORT).show() }
    })
    LoginManager.getInstance().logInWithReadPermissions(context as ComponentActivity, listOf("email", "public_profile"))
}