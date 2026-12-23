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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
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
    var dashboard by remember { mutableStateOf(Dashboard()) }
    var username by remember { mutableStateOf("admin") }
    var password by remember { mutableStateOf("") }
    var loggedIn by remember { mutableStateOf(false) }
    var customer by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var work by remember { mutableStateOf("Industrial Shed") }
    var material by remember { mutableStateOf("MS") }
    var dimensions by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("1") }
    var location by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("Sign in to connect to your FabriTrack account.") }
    var busy by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("⚙ FabriTrack", style = MaterialTheme.typography.headlineMedium)
        Text("Fabrication Agency Management", style = MaterialTheme.typography.bodyMedium)
        if (!loggedIn) {
            Text("Admin Login", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(username, { username = it }, label = { Text("Username") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(password, { password = it }, label = { Text("Password") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth())
            Button(enabled = !busy && username.isNotBlank() && password.isNotBlank(), onClick = {
                busy = true
                scope.launch {
                    try {
                        dashboard = ApiClient.signIn(username.trim(), password)
                        loggedIn = true
                        password = ""
                        message = "Login successful. Connected to FabriTrack."
                    } catch (e: Exception) {
                        message = "Login or connection failed. Check credentials and try again."
                    } finally { busy = false }
                }
            }) { Text(if (busy) "Signing in..." else "Sign in") }
        } else {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Business Overview", style = MaterialTheme.typography.titleLarge)
                    Text("Enquiries: ${dashboard.enquiries}   Workers: ${dashboard.workers}")
                    Text("Projects: ${dashboard.projects}   Quotations: ${dashboard.quotations}")
                    OutlinedButton(enabled = !busy, onClick = {
                        scope.launch { try { dashboard = ApiClient.api.dashboard(); message = "Dashboard refreshed." }
                            catch (e: Exception) { message = "Session expired. Sign in again."; loggedIn = false } }
                    }) { Text("Refresh dashboard") }
                }
            }
            Text("New Customer Enquiry", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(customer, { customer = it }, label = { Text("Customer name *") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(phone, { phone = it }, label = { Text("Phone *") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(work, { work = it }, label = { Text("Work type") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(material, { material = it }, label = { Text("Material (MS / SS / GI / Aluminium)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(dimensions, { dimensions = it }, label = { Text("Dimensions") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(quantity, { quantity = it }, label = { Text("Quantity") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(location, { location = it }, label = { Text("Project location") }, modifier = Modifier.fillMaxWidth())
            Button(enabled = !busy, onClick = {
                if (customer.isBlank() || phone.isBlank()) message = "Customer name and phone are required."
                else {
                    busy = true
                    scope.launch {
                        try {
                            ApiClient.api.addEnquiry(Enquiry(customer, phone, work, material, dimensions,
                                quantity.toIntOrNull() ?: 1, location, true, "Submitted from Android app"),
                                ApiClient.csrfHeader())
                            message = "Enquiry saved successfully."
                            customer = ""; phone = ""; dimensions = ""; location = ""
                            dashboard = ApiClient.api.dashboard()
                        } catch (e: Exception) { message = "Save failed. Check your session and connection." }
                        finally { busy = false }
                    }
                }
            }) { Text(if (busy) "Saving..." else "Submit Enquiry") }
            OutlinedButton(onClick = { loggedIn = false; password = ""; message = "Signed out on this screen." }) {
                Text("Sign out")
            }
        }
        Text(message, style = MaterialTheme.typography.bodySmall)
    }
}
