package com.iskander.signal

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

data class WifiPoint(
    val ssid: String,
    val signalDbm: Int,
    val frequencyMhz: Int,
    val security: String
)

class MainActivity : ComponentActivity() {
    private lateinit var wifiManager: WifiManager
    private lateinit var connectivityManager: ConnectivityManager
    private var wifiPoints by mutableStateOf<List<WifiPoint>>(emptyList())
    private var status by mutableStateOf("Ready — scans are user initiated")
    private var internetStatus by mutableStateOf("Checking connectivity…")
    private var transport by mutableStateOf("Unknown")
    private var isScanning by mutableStateOf(false)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.all { it }) startWifiScan()
        else status = "Permission not granted. Wi-Fi scan unavailable."
    }

    private val scanReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != WifiManager.SCAN_RESULTS_AVAILABLE_ACTION) return
            isScanning = false
            val results = runCatching { wifiManager.scanResults }.getOrDefault(emptyList())
            wifiPoints = results
                .filter { it.SSID.isNotBlank() }
                .distinctBy { it.BSSID }
                .sortedByDescending { it.level }
                .map {
                    WifiPoint(
                        ssid = it.SSID,
                        signalDbm = it.level,
                        frequencyMhz = it.frequency,
                        security = it.capabilities.orEmpty().take(70)
                    )
                }
            status = if (intent.getBooleanExtra(WifiManager.EXTRA_RESULTS_UPDATED, false)) {
                "Scan complete: ${wifiPoints.size} visible network(s)"
            } else {
                "Showing cached scan results: ${wifiPoints.size} network(s). Android may throttle scans."
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        wifiManager = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        connectivityManager = getSystemService(ConnectivityManager::class.java)
        val scanFilter = IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(scanReceiver, scanFilter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(scanReceiver, scanFilter)
        }
        refreshConnectivity()

        setContent {
            MaterialTheme(
                colorScheme = MaterialTheme.colorScheme.copy(
                    primary = Color(0xFF16A085),
                    secondary = Color(0xFF80CBC4)
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = Color(0xFF0E171B)) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("ISKANDER SIGNAL", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                                Text("NETWORK DISCOVERY • S21 5G", color = Color(0xFF80CBC4))
                            }
                        }
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1A2A30))) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("INTERNET STATUS", color = Color(0xFF80CBC4))
                                    Text(internetStatus, color = Color.White, style = MaterialTheme.typography.titleMedium)
                                    Text("Active transport: $transport", color = Color.LightGray)
                                    OutlinedButton(onClick = ::refreshConnectivity) { Text("Refresh status") }
                                }
                            }
                        }
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1A2A30))) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("PUBLIC WI-FI DISCOVERY", color = Color(0xFF80CBC4))
                                    Text("Lists nearby broadcast networks only. It does not unlock or join secured networks.", color = Color.LightGray)
                                    Button(
                                        onClick = ::requestWifiPermissions,
                                        enabled = !isScanning,
                                        modifier = Modifier.fillMaxWidth()
                                    ) { Text(if (isScanning) "Scanning…" else "Scan nearby Wi-Fi") }
                                    Text(status, color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        item {
                            Text("VISIBLE ACCESS POINTS (${wifiPoints.size})", color = Color.White, style = MaterialTheme.typography.titleMedium)
                        }
                        if (wifiPoints.isEmpty()) {
                            item { Text("No scan results yet. Enable Wi-Fi and grant the requested permission.", color = Color.LightGray) }
                        } else {
                            items(wifiPoints) { point ->
                                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1A2A30))) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(point.ssid, color = Color.White, style = MaterialTheme.typography.titleMedium)
                                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            Text("${point.signalDbm} dBm", color = Color(0xFF80CBC4))
                                            Text("${point.frequencyMhz} MHz", color = Color.LightGray)
                                        }
                                        Text(point.security, color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                        item {
                            Text("No credentials are collected. No network authentication is bypassed. Discovery does not itself provide internet access.", color = Color(0xFFB0BEC5), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }

    private fun requestWifiPermissions() {
        val required = listOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
        val missing = required.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isEmpty()) startWifiScan() else permissionLauncher.launch(missing.toTypedArray())
    }

    @Suppress("DEPRECATION")
    private fun startWifiScan() {
        if (!wifiManager.isWifiEnabled) {
            status = "Turn on Wi-Fi in Android settings, then scan again."
            return
        }
        isScanning = true
        val started = runCatching { wifiManager.startScan() }.getOrDefault(false)
        if (!started) {
            isScanning = false
            status = "Android did not start a fresh scan. Showing the latest available results."
            val cached = runCatching { wifiManager.scanResults }.getOrDefault(emptyList())
            wifiPoints = cached.filter { it.SSID.isNotBlank() }
                .distinctBy { it.BSSID }
                .sortedByDescending { it.level }
                .map { WifiPoint(it.SSID, it.level, it.frequency, it.capabilities.orEmpty().take(70)) }
        } else {
            status = "Scan requested from Android…"
        }
    }

    private fun refreshConnectivity() {
        val network: Network? = connectivityManager.activeNetwork
        val caps = network?.let { connectivityManager.getNetworkCapabilities(it) }
        val validated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        internetStatus = if (validated) "Internet reachable" else "No validated internet connection"
        transport = when {
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true -> "Wi-Fi"
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true -> "Cellular"
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true -> "Ethernet"
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH) == true -> "Bluetooth"
            else -> "None / unknown"
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(scanReceiver) }
        super.onDestroy()
    }
}
