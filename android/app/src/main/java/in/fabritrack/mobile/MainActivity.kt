package com.fabritrack.mobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { FabriTrackScreen() } }
    }
}

@Composable
fun FabriTrackScreen() {
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf("CUSTOMER") }
    var register by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var signedIn by remember { mutableStateOf(false) }
    var customer by remember { mutableStateOf(CustomerAccount()) }
    var dashboard by remember { mutableStateOf(Dashboard()) }
    var projects by remember { mutableStateOf(emptyList<ProjectSummary>()) }
    var quotations by remember { mutableStateOf(emptyList<QuotationSummary>()) }
    var enquiries by remember { mutableStateOf(emptyList<Enquiry>()) }
    var fullName by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var adminUser by remember { mutableStateOf("admin") }
    var workType by remember { mutableStateOf("Industrial Shed") }
    var material by remember { mutableStateOf("MS") }
    var dimensions by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("1") }
    var location by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("Sign in or create a customer account to continue.") }

    fun refreshCustomer() {
        scope.launch {
            busy = true
            try {
                customer = ApiClient.api.customerMe()
                projects = ApiClient.api.myProjects()
                quotations = ApiClient.api.myQuotations()
                enquiries = ApiClient.api.myEnquiries()
                fullName = customer.fullName
                email = customer.email
                phone = customer.phone
                signedIn = true
                message = "Your account is connected."
            } catch (e: Exception) {
                signedIn = false
                message = "Could not load your account. Please sign in again."
            } finally { busy = false }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("⚙ FabriTrack", style = MaterialTheme.typography.headlineMedium)
        Text("Fabrication Agency Management", style = MaterialTheme.typography.bodyMedium)

        if (!signedIn) {
            Text("Choose account", style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = mode == "CUSTOMER", onClick = { mode = "CUSTOMER" }, label = { Text("Customer") })
                FilterChip(selected = mode == "ADMIN", onClick = { mode = "ADMIN" }, label = { Text("Admin") })
            }
            if (mode == "CUSTOMER") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !register, onClick = { register = false }, label = { Text("Sign in") })
                    FilterChip(selected = register, onClick = { register = true }, label = { Text("Create account") })
                }
                if (register) {
                    OutlinedTextField(fullName, { fullName = it }, label = { Text("Full name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(phone, { phone = it }, label = { Text("Phone") }, modifier = Modifier.fillMaxWidth())
                }
                OutlinedTextField(email, { email = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(password, { password = it }, label = { Text("Password (minimum 8 characters)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth())
                Button(enabled = !busy && email.isNotBlank() && password.isNotBlank() &&
                    (!register || (fullName.isNotBlank() && phone.isNotBlank() && password.length >= 8)),
                    onClick = {
                        busy = true
                        scope.launch {
                            try {
                                ApiClient.prepareSession()
                                if (register) customer = ApiClient.api.registerCustomer(RegisterInput(fullName.trim(), email.trim(), phone.trim(), password))
                                else customer = ApiClient.api.customerLogin(LoginInput(email.trim(), password))
                                password = ""
                                refreshCustomer()
                            } catch (e: Exception) {
                                message = "Account request failed. Check details or try signing in."
                                busy = false
                            }
                        }
                    }) { Text(if (busy) "Please wait..." else if (register) "Create account" else "Sign in") }
            } else {
                OutlinedTextField(adminUser, { adminUser = it }, label = { Text("Admin username") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(password, { password = it }, label = { Text("Admin password") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth())
                Button(enabled = !busy && password.isNotBlank(), onClick = {
                    busy = true
                    scope.launch {
                        try {
                            dashboard = ApiClient.signInAdmin(adminUser.trim(), password)
                            password = ""
                            signedIn = true
                            message = "Admin signed in successfully."
                        } catch (e: Exception) {
                            message = "Admin login failed. Check credentials and connection."
                        } finally { busy = false }
                    }
                }) { Text(if (busy) "Signing in..." else "Admin sign in") }
            }
        } else if (mode == "ADMIN") {
            Text("Admin dashboard", style = MaterialTheme.typography.titleLarge)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Enquiries: ${dashboard.enquiries}")
                    Text("Workers: ${dashboard.workers}")
                    Text("Projects: ${dashboard.projects}")
                    Text("Quotations: ${dashboard.quotations}")
                }
            }
            OutlinedButton(onClick = { signedIn = false; password = "" }) { Text("Sign out") }
        } else {
            Text("Welcome, ${customer.fullName}", style = MaterialTheme.typography.titleLarge)
            Text(customer.email, style = MaterialTheme.typography.bodySmall)
            Text("Your profile", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(fullName, { fullName = it }, label = { Text("Full name") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(phone, { phone = it }, label = { Text("Phone") }, modifier = Modifier.fillMaxWidth())
            Button(enabled = !busy, onClick = {
                scope.launch {
                    busy = true
                    try { customer = ApiClient.api.updateProfile(ProfileInput(fullName.trim(), phone.trim())); message = "Profile updated." }
                    catch (e: Exception) { message = "Profile update failed." }
                    finally { busy = false }
                }
            }) { Text("Save profile") }

            Text("New fabrication enquiry", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(workType, { workType = it }, label = { Text("Work type") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(material, { material = it }, label = { Text("Material") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(dimensions, { dimensions = it }, label = { Text("Dimensions") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(quantity, { quantity = it }, label = { Text("Quantity") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(location, { location = it }, label = { Text("Location") }, modifier = Modifier.fillMaxWidth())
            Button(enabled = !busy && workType.isNotBlank(), onClick = {
                scope.launch {
                    busy = true
                    try {
                        ApiClient.api.addCustomerEnquiry(CustomerEnquiryInput(workType.trim(), material.trim(),
                            dimensions.trim(), quantity.toIntOrNull()?.coerceAtLeast(1) ?: 1, location.trim(), false, "Submitted from FabriTrack Android app"))
                        enquiries = ApiClient.api.myEnquiries()
                        message = "Enquiry submitted successfully."
                        dimensions = ""; location = ""
                    } catch (e: Exception) { message = "Enquiry submission failed. Please try again." }
                    finally { busy = false }
                }
            }) { Text("Submit enquiry") }

            Text("My projects", style = MaterialTheme.typography.titleMedium)
            if (projects.isEmpty()) Text("No projects linked to your account yet.")
            projects.forEach { item ->
                Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) {
                    Text(item.projectName, style = MaterialTheme.typography.titleSmall)
                    Text("Status: ${item.status.ifBlank { "PLANNING" }}")
                    Text("${item.workType} · ${item.location} · Target: ${item.targetDate}")
                } }
            }
            Text("My quotations", style = MaterialTheme.typography.titleMedium)
            if (quotations.isEmpty()) Text("No quotations linked to your account yet.")
            quotations.forEach { item ->
                Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) {
                    Text("Quotation #${item.id}: ${item.workDescription}", style = MaterialTheme.typography.titleSmall)
                    Text("Status: ${item.status}")
                    Text("Qty ${item.quantity} · Total ₹${item.totalAmount}")
                } }
            }
            Text("My enquiries", style = MaterialTheme.typography.titleMedium)
            if (enquiries.isEmpty()) Text("No enquiries submitted yet.")
            enquiries.forEach { item ->
                Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) {
                    Text(item.workType, style = MaterialTheme.typography.titleSmall)
                    Text("Status: ${item.status}")
                    Text("${item.material} · Qty ${item.quantity} · ${item.location}")
                } }
            }
            OutlinedButton(enabled = !busy, onClick = {
                scope.launch {
                    busy = true
                    try { ApiClient.api.customerLogout() } catch (_: Exception) { }
                    signedIn = false; password = ""; mode = "CUSTOMER"; message = "You have signed out."
                    busy = false
                }
            }) { Text("Sign out") }
        }
        Text(message, style = MaterialTheme.typography.bodySmall)
    }
}
