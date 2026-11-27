package com.example.chargecurrent

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs

data class BatteryReading(
    val currentMa: Int = 0,
    val voltageMv: Int = 0,
    val powerW: Double = 0.0,
    val temperatureC: Double = 0.0,
    val levelPercent: Int = 0,
    val status: String = "-",
    val source: String = "-",
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Obrazovka ostane zapnutá, kým je aplikácia otvorená
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ChargeScreen()
                }
            }
        }
    }
}

fun readBattery(context: Context): BatteryReading {
    val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    val intent: Intent? =
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))

    // --- Prúd ---
    val raw = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
    // Väčšina zariadení vracia µA, niektoré mA. Jednoduchá heuristika.
    val magnitudeMa = if (abs(raw) > 10_000) abs(raw) / 1000 else abs(raw)

    val statusCode = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
    val charging = statusCode == BatteryManager.BATTERY_STATUS_CHARGING ||
        statusCode == BatteryManager.BATTERY_STATUS_FULL
    // Znamienko podľa stavu, lebo výrobcovia ho hlásia rôzne
    val currentMa = if (charging) magnitudeMa else -magnitudeMa

    // --- Napätie ---
    var voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
    if (voltageMv in 1..99) voltageMv *= 1000 // niektoré zariadenia hlásia vo V

    val powerW = abs(currentMa) / 1000.0 * voltageMv / 1000.0

    // --- Teplota, úroveň ---
    val temp = (intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10.0
    val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0
    val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
    val percent = if (scale > 0) level * 100 / scale else level

    val statusText = when (statusCode) {
        BatteryManager.BATTERY_STATUS_CHARGING -> "Nabíja sa"
        BatteryManager.BATTERY_STATUS_DISCHARGING -> "Vybíja sa"
        BatteryManager.BATTERY_STATUS_FULL -> "Plná"
        BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Nenabíja sa"
        else -> "Neznámy"
    }

    val plugged = intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
    val sourceText = when (plugged) {
        BatteryManager.BATTERY_PLUGGED_AC -> "Sieťová nabíjačka"
        BatteryManager.BATTERY_PLUGGED_USB -> "USB"
        BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Bezdrôtové"
        else -> "Nepripojené"
    }

    return BatteryReading(currentMa, voltageMv, powerW, temp, percent, statusText, sourceText)
}

@Composable
fun ChargeScreen() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var reading by remember { mutableStateOf(BatteryReading()) }

    LaunchedEffect(Unit) {
        while (true) {
            reading = readBattery(context)
            delay(1000)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "${reading.currentMa} mA",
            fontSize = 64.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = "prúd do batérie",
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(32.dp))

        InfoRow("Napätie", "${reading.voltageMv} mV")
        InfoRow("Výkon", String.format(Locale.US, "%.2f W", reading.powerW))
        InfoRow("Teplota", String.format(Locale.US, "%.1f °C", reading.temperatureC))
        InfoRow("Úroveň", "${reading.levelPercent} %")
        InfoRow("Stav", reading.status)
        InfoRow("Zdroj", reading.source)
    }
}

@Composable
fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, fontSize = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
    }
}
