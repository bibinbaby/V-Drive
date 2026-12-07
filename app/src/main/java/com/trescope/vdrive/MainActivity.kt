package com.trescope.vdrive

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.util.Locale

class VehicleDb(context: Context) : SQLiteOpenHelper(context, "vdrive.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE vehicles(id INTEGER PRIMARY KEY AUTOINCREMENT, reg TEXT NOT NULL UNIQUE, make TEXT, model TEXT, colour TEXT, daily_rate REAL DEFAULT 0, status TEXT DEFAULT 'Available')")
        db.execSQL("CREATE TABLE customers(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, phone TEXT NOT NULL, whatsapp TEXT, address TEXT, licence TEXT)")
        db.execSQL("CREATE TABLE bookings(id INTEGER PRIMARY KEY AUTOINCREMENT, vehicle_id INTEGER NOT NULL, customer_id INTEGER NOT NULL, pickup TEXT NOT NULL, dropoff TEXT NOT NULL, agreed_rate REAL DEFAULT 0, advance REAL DEFAULT 0, status TEXT DEFAULT 'Confirmed', notes TEXT)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    fun addVehicle(reg: String, make: String, model: String, colour: String, rate: Double): String {
        return try {
            val v = ContentValues().apply { put("reg", reg.trim().uppercase(Locale.ROOT)); put("make", make); put("model", model); put("colour", colour); put("daily_rate", rate) }
            writableDatabase.insertOrThrow("vehicles", null, v).toString()
        } catch (_: Exception) { "A vehicle with this registration may already exist." }
    }
    fun addCustomer(name: String, phone: String, whatsapp: String, address: String, licence: String): String {
        return try {
            val v = ContentValues().apply { put("name", name); put("phone", phone); put("whatsapp", whatsapp); put("address", address); put("licence", licence) }
            writableDatabase.insertOrThrow("customers", null, v).toString()
        } catch (_: Exception) { "Could not save customer." }
    }
    fun vehicleId(reg: String): Long? = oneId("SELECT id FROM vehicles WHERE upper(reg)=?", arrayOf(reg.trim().uppercase(Locale.ROOT)))
    fun customerId(phone: String): Long? = oneId("SELECT id FROM customers WHERE phone=? ORDER BY id DESC LIMIT 1", arrayOf(phone.trim()))
    private fun oneId(sql: String, args: Array<String>): Long? = readableDatabase.rawQuery(sql, args).use { if (it.moveToFirst()) it.getLong(0) else null }

    fun addBooking(reg: String, phone: String, pickup: String, dropoff: String, rate: Double, advance: Double, notes: String): String {
        if (pickup.length != 16 || dropoff.length != 16 || pickup >= dropoff) return "Enter valid dates as YYYY-MM-DD HH:MM. Return must be after pickup."
        val vid = vehicleId(reg) ?: return "Vehicle registration was not found. Add the vehicle first."
        val cid = customerId(phone) ?: return "Customer phone number was not found. Add the customer first."
        val conflict = readableDatabase.rawQuery("SELECT COUNT(*) FROM bookings WHERE vehicle_id=? AND status NOT IN ('Cancelled','Completed') AND pickup < ? AND dropoff > ?", arrayOf(vid.toString(), dropoff, pickup)).use { it.moveToFirst() && it.getInt(0) > 0 }
        if (conflict) return "Booking conflict: this vehicle already has a booking or active rental during that period. Choose another vehicle or time."
        val values = ContentValues().apply { put("vehicle_id", vid); put("customer_id", cid); put("pickup", pickup); put("dropoff", dropoff); put("agreed_rate", rate); put("advance", advance); put("notes", notes) }
        return if (writableDatabase.insert("bookings", null, values) > 0) "Booking saved." else "Could not save booking."
    }

    fun vehicles(): List<String> = readableDatabase.rawQuery("SELECT reg, make, model, colour, daily_rate, status FROM vehicles ORDER BY reg", null).use { c ->
        buildList { while (c.moveToNext()) add("${c.getString(0)}  •  ${c.getString(1) ?: ""} ${c.getString(2) ?: ""}\n${c.getString(3) ?: ""}  |  ₹${c.getDouble(4).toInt()}/day  |  ${c.getString(5)}") }
    }
    fun customers(): List<String> = readableDatabase.rawQuery("SELECT name, phone, whatsapp, address FROM customers ORDER BY name", null).use { c ->
        buildList { while (c.moveToNext()) add("${c.getString(0)}\n${c.getString(1)}  ${c.getString(2) ?: ""}\n${c.getString(3) ?: ""}") }
    }
    fun bookings(): List<String> = readableDatabase.rawQuery("SELECT v.reg, c.name, c.phone, b.pickup, b.dropoff, b.agreed_rate, b.advance, b.status FROM bookings b JOIN vehicles v ON v.id=b.vehicle_id JOIN customers c ON c.id=b.customer_id ORDER BY b.pickup DESC", null).use { c ->
        buildList { while (c.moveToNext()) add("${c.getString(0)}  •  ${c.getString(1)} (${c.getString(2)})\nPickup: ${c.getString(3)}\nReturn: ${c.getString(4)}\nRate: ₹${c.getDouble(5).toInt()}/day  |  Advance: ₹${c.getDouble(6).toInt()}  |  ${c.getString(7)}") }
    }
    fun counts(): Triple<Int, Int, Int> {
        fun count(table: String) = readableDatabase.rawQuery("SELECT COUNT(*) FROM $table", null).use { it.moveToFirst(); it.getInt(0) }
        val active = readableDatabase.rawQuery("SELECT COUNT(*) FROM bookings WHERE status='Confirmed'", null).use { it.moveToFirst(); it.getInt(0) }
        return Triple(count("vehicles"), count("customers"), active)
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = VehicleDb(this)
        setContent { VDriveApp(db) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VDriveApp(db: VehicleDb) {
    var tab by remember { mutableStateOf("Home") }
    var refresh by remember { mutableIntStateOf(0) }
    var dialog by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    val counts = remember(refresh) { db.counts() }
    MaterialTheme {
        Scaffold(topBar = { TopAppBar(title = { Text("V Drive") }) },
            bottomBar = { NavigationBar {
                listOf("Home", "Vehicles", "Customers", "Bookings").forEach { item ->
                    NavigationBarItem(selected = tab == item, onClick = { tab = item }, icon = { Text(when(item) { "Home" -> "⌂"; "Vehicles" -> "🚗"; "Customers" -> "👤"; else -> "▣" }) }, label = { Text(item) })
                }
            } }) { padding ->
            Column(Modifier.padding(padding).fillMaxSize().padding(16.dp)) {
                when (tab) {
                    "Home" -> {
                        Text("Your fleet at a glance", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SummaryCard("Vehicles", counts.first, Modifier.weight(1f))
                            SummaryCard("Customers", counts.second, Modifier.weight(1f))
                            SummaryCard("Bookings", counts.third, Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(20.dp))
                        Text("Quick actions", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { dialog = "vehicle" }, modifier = Modifier.fillMaxWidth()) { Text("+ Add vehicle") }
                        OutlinedButton(onClick = { dialog = "customer" }, modifier = Modifier.fillMaxWidth()) { Text("+ Add customer") }
                        OutlinedButton(onClick = { dialog = "booking" }, modifier = Modifier.fillMaxWidth()) { Text("+ Create booking") }
                        Spacer(Modifier.height(16.dp))
                        Text("Booking date format: YYYY-MM-DD HH:MM (24-hour time). All records stay on this phone.", style = MaterialTheme.typography.bodySmall)
                    }
                    "Vehicles" -> ListScreen("Vehicles", db.vehicles(), "No vehicles added yet.", { dialog = "vehicle" })
                    "Customers" -> ListScreen("Customers", db.customers(), "No customers added yet.", { dialog = "customer" })
                    else -> ListScreen("Bookings", db.bookings(), "No bookings created yet.", { dialog = "booking" })
                }
            }
        }
        if (dialog.isNotEmpty()) {
            when (dialog) {
                "vehicle" -> VehicleDialog({ dialog = "" }) { reg, make, model, colour, rate -> message = db.addVehicle(reg, make, model, colour, rate); dialog = ""; refresh++ }
                "customer" -> CustomerDialog({ dialog = "" }) { name, phone, whatsapp, address, licence -> message = db.addCustomer(name, phone, whatsapp, address, licence); dialog = ""; refresh++ }
                "booking" -> BookingDialog({ dialog = "" }) { reg, phone, pickup, dropoff, rate, advance, notes -> message = db.addBooking(reg, phone, pickup, dropoff, rate, advance, notes); dialog = ""; refresh++ }
            }
        }
        if (message.isNotEmpty()) AlertDialog(onDismissRequest = { message = "" }, confirmButton = { TextButton(onClick = { message = "" }) { Text("OK") } }, text = { Text(message) })
    }
}

@Composable
private fun SummaryCard(label: String, number: Int, modifier: Modifier = Modifier) {
    Card(modifier) { Column(Modifier.padding(12.dp)) { Text(number.toString(), style = MaterialTheme.typography.headlineMedium); Text(label, style = MaterialTheme.typography.bodySmall) } }
}

@Composable
private fun ListScreen(title: String, rows: List<String>, empty: String, onAdd: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Button(onClick = onAdd) { Text("+ Add") }
    }
    Spacer(Modifier.height(12.dp))
    if (rows.isEmpty()) Text(empty, style = MaterialTheme.typography.bodyMedium)
    else LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) { items(rows) { row -> Card(Modifier.fillMaxWidth()) { Text(row, Modifier.padding(14.dp)) } } }
}

@Composable
private fun FormDialog(title: String, onDismiss: () -> Unit, fields: List<Pair<String, String>>, onSave: (List<String>) -> Unit) {
    val values = remember { fields.map { it.second }.toMutableStateList() }
    AlertDialog(onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Column(Modifier.heightIn(max = 480.dp).verticalScroll(rememberScrollState())) {
            fields.forEachIndexed { i, field ->
                OutlinedTextField(value = values[i], onValueChange = { values[i] = it }, label = { Text(field.first) }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Spacer(Modifier.height(6.dp))
            }
        } },
        confirmButton = { TextButton(onClick = { onSave(values.toList()) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

@Composable
private fun VehicleDialog(onDismiss: () -> Unit, onSave: (String, String, String, String, Double) -> Unit) = FormDialog("Add vehicle", onDismiss,
    listOf("Registration number" to "", "Make" to "", "Model / variant" to "", "Colour" to "", "Daily rate (₹)" to "0")) { v ->
    if (v[0].isNotBlank()) onSave(v[0], v[1], v[2], v[3], v[4].toDoubleOrNull() ?: 0.0)
}

@Composable
private fun CustomerDialog(onDismiss: () -> Unit, onSave: (String, String, String, String, String) -> Unit) = FormDialog("Add customer", onDismiss,
    listOf("Full name" to "", "Mobile number (used to link bookings)" to "", "WhatsApp number" to "", "Address" to "", "Driving licence number" to "")) { v ->
    if (v[0].isNotBlank() && v[1].isNotBlank()) onSave(v[0], v[1], v[2], v[3], v[4])
}

@Composable
private fun BookingDialog(onDismiss: () -> Unit, onSave: (String, String, String, String, Double, Double, String) -> Unit) = FormDialog("Create booking", onDismiss,
    listOf("Vehicle registration" to "", "Customer mobile number" to "", "Pickup (YYYY-MM-DD HH:MM)" to "", "Return (YYYY-MM-DD HH:MM)" to "", "Agreed daily rate (₹)" to "0", "Advance received (₹)" to "0", "Notes" to "")) { v ->
    if (v[0].isNotBlank() && v[1].isNotBlank()) onSave(v[0], v[1], v[2], v[3], v[4].toDoubleOrNull() ?: 0.0, v[5].toDoubleOrNull() ?: 0.0, v[6])
}
