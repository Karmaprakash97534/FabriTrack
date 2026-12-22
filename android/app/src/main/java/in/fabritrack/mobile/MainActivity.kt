package in.fabritrack.mobile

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
    var customer by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var work by remember { mutableStateOf("Industrial Shed") }
    var material by remember { mutableStateOf("MS") }
    var dimensions by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("1") }
    var location by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("Connect backend to load live data.") }
    var busy by remember { mutableStateOf(false) }
    fun load() {
        scope.launch { try { dashboard = ApiClient.api.dashboard(); message = "Connected to FabriTrack backend." }
            catch (e: Exception) { message = "Cannot connect. Start backend on port 8080. ${e.localizedMessage ?: ""}" } }
    }
    LaunchedEffect(Unit) { load() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("⚙ FabriTrack", style = MaterialTheme.typography.headlineMedium)
        Text("Fabrication Agency Management", style = MaterialTheme.typography.bodyMedium)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Business Overview", style = MaterialTheme.typography.titleLarge)
                Text("Enquiries: ${dashboard.enquiries}   Workers: ${dashboard.workers}")
                Text("Projects: ${dashboard.projects}   Quotations: ${dashboard.quotations}")
                OutlinedButton(onClick = { load() }) { Text("Refresh dashboard") }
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
            if (customer.isBlank() || phone.isBlank()) { message = "Customer name and phone are required." }
            else {
                busy = true
                scope.launch {
                    try {
                        ApiClient.api.addEnquiry(Enquiry(customer, phone, work, material, dimensions,
                            quantity.toIntOrNull() ?: 1, location, true, "Submitted from Android app"))
                        message = "Enquiry saved successfully."
                        customer = ""; phone = ""; dimensions = ""; location = ""
                        load()
                    } catch (e: Exception) { message = "Save failed. Check backend connection." }
                    finally { busy = false }
                }
            }
        }) { Text(if (busy) "Saving..." else "Submit Enquiry") }
        Text(message, style = MaterialTheme.typography.bodySmall)
        Text("MVP note: Worker, project and quotation management are available in the website dashboard.", style = MaterialTheme.typography.bodySmall)
    }
}
