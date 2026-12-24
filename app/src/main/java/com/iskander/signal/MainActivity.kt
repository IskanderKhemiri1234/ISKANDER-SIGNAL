package com.iskander.signal

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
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
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

data class WifiPoint(
    val ssid: String,
    val signalDbm: Int,
    val frequencyMhz: Int,
    val security: String,
    val isOpen: Boolean
)

data class PublicGateway(
    val name: String,
    val location: String,
    val networkName: String,
    val access: String,
    val source: String
)

private fun normalizeNetworkName(value: String): String =
    value.trim().removeSurrounding("\"").trim().lowercase()

private val offlinePublicGateways = listOf(
    PublicGateway(
        name = "Tanger Med Passenger Port",
        location = "All passenger port areas — Tanger Med",
        networkName = "TANGER MED FREE WIFI",
        access = "Official port information says Wi-Fi is free in all port areas. Availability and sign-in requirements can change; connect only while on site and follow the portal terms.",
        source = "https://www.tangermed-passagers.com/en/services/public-wifi"
    )
)

data class ConnectionInfo(
    val hasInternet: Boolean,
    val transport: String,
    val downstreamKbps: Int,
    val upstreamKbps: Int,
    val captivePortal: Boolean,
    val hasInternetCapability: Boolean,
    val isMetered: Boolean,
    val isVpn: Boolean
)

class MainActivity : ComponentActivity() {
    private lateinit var wifiManager: WifiManager
    private lateinit var connectivityManager: ConnectivityManager

    private var wifiPoints by mutableStateOf<List<WifiPoint>>(emptyList())
    private var status by mutableStateOf("Ready — scans are user initiated")
    private var connection by mutableStateOf(
        ConnectionInfo(false, "Unknown", 0, 0, false, false, true, false)
    )
    private var isScanning by mutableStateOf(false)
    private var isProbing by mutableStateOf(false)
    private var reachabilityStatus by mutableStateOf("Not tested yet — run a test only when you choose.")
    private val probeExecutor = Executors.newSingleThreadExecutor()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startWifiScan()
        else status = "Location permission denied. Android requires it to reveal nearby Wi-Fi scan results."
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
                .map { result ->
                    val capabilities = result.capabilities.orEmpty()
                    val secured = listOf("WEP", "WPA", "RSN", "SAE", "OWE", "EAP").any { capabilities.contains(it) }
                    WifiPoint(
                        ssid = result.SSID,
                        signalDbm = result.level,
                        frequencyMhz = result.frequency,
                        security = capabilities.ifBlank { "No security details reported" }.take(90),
                        isOpen = !secured
                    )
                }
            status = if (intent.getBooleanExtra(WifiManager.EXTRA_RESULTS_UPDATED, false)) {
                "Fresh scan received: ${wifiPoints.size} visible network(s)"
            } else {
                "Android returned cached results: ${wifiPoints.size} network(s). Scan frequency is system controlled."
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        wifiManager = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        connectivityManager = getSystemService(ConnectivityManager::class.java)

        val filter = IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(scanReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(scanReceiver, filter)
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
                    val matchedGateways = offlinePublicGateways.filter { gateway ->
                        wifiPoints.any { point ->
                            normalizeNetworkName(point.ssid) == normalizeNetworkName(gateway.networkName)
                        }
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("ISKANDER SIGNAL", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                                Text("PERSONAL NETWORK EDITION • S21 5G", color = Color(0xFF80CBC4))
                                Text("Find and evaluate public access. This app never bypasses network authentication.", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1A2A30))) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("CURRENT INTERNET", color = Color(0xFF80CBC4))
                                    Text(
                                        if (connection.hasInternet) "Internet validated by Android" else "No validated internet connection",
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text("Transport: ${connection.transport}", color = Color.LightGray)
                                    Text(
                                        "Android network classification: ${if (connection.isMetered) "Metered" else "Reported unmetered"}",
                                        color = if (connection.isMetered) Color(0xFFFFCC80) else Color(0xFF80E0B0)
                                    )
                                    Text(
                                        "Internet capability: ${if (connection.hasInternetCapability) "Available" else "Not reported"} • VPN: ${if (connection.isVpn) "Active" else "Not detected"}",
                                        color = Color.LightGray
                                    )
                                    Text(
                                        "Estimated link capacity: ↓ ${formatKbps(connection.downstreamKbps)}  ↑ ${formatKbps(connection.upstreamKbps)}",
                                        color = Color.LightGray
                                    )
                                    Text(
                                        "Important: “unmetered” is an Android billing classification, not proof that access is free.",
                                        color = Color(0xFFFFD180),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    if (connection.captivePortal) {
                                        Text("This network may require a sign-in page. Complete it through Android's network sign-in screen.", color = Color(0xFFFFD180))
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = ::refreshConnectivity) { Text("Refresh") }
                                        Button(onClick = ::openInternetSettings) { Text("Choose network") }
                                    }
                                    OutlinedButton(onClick = ::testInternetReachability, enabled = !isProbing, modifier = Modifier.fillMaxWidth()) {
                                        Text(if (isProbing) "Testing…" else "Test internet reachability")
                                    }
                                    OutlinedButton(onClick = ::openDataUsageSettings, modifier = Modifier.fillMaxWidth()) {
                                        Text("Open Android data-usage settings")
                                    }
                                    Text(reachabilityStatus, color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                                    Text("Privacy: this optional test contacts Google’s connectivity-check endpoint once; it does not send your Wi-Fi name or password.", color = Color(0xFFB0BEC5), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1A2A30))) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("PUBLIC WI-FI FINDER", color = Color(0xFF80CBC4))
                                    Text("Nearby networks are listed with signal and security information. Android opens its own connection panel so you choose and authorize the network.", color = Color.LightGray)
                                    Button(
                                        onClick = ::requestWifiPermissionAndScan,
                                        enabled = !isScanning,
                                        modifier = Modifier.fillMaxWidth()
                                    ) { Text(if (isScanning) "Scanning…" else "Scan nearby Wi-Fi") }
                                    Text(status, color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1A2A30))) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("OFFLINE PUBLIC GATEWAY DIRECTORY", color = Color(0xFF80CBC4))
                                    Text("Saved access information — available even when your SIM has no data. It is a lead, not a live availability check.", color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                                    offlinePublicGateways.forEach { gateway ->
                                        Text(gateway.name, color = Color.White, style = MaterialTheme.typography.titleMedium)
                                        Text(gateway.location, color = Color.LightGray)
                                        Text("Wi-Fi name: ${gateway.networkName}", color = Color(0xFF80E0B0))
                                        Text(gateway.access, color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                                        OutlinedButton(onClick = ::openInternetSettings, modifier = Modifier.fillMaxWidth()) {
                                            Text("Open Android Wi-Fi settings")
                                        }
                                        Text("Official information: Tanger Med Passagers website", color = Color(0xFFB0BEC5), style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                        if (matchedGateways.isNotEmpty()) {
                            item {
                                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF17352F))) {
                                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("OFFICIAL DIRECTORY MATCH", color = Color(0xFF80E0B0), style = MaterialTheme.typography.titleMedium)
                                        matchedGateways.forEach { gateway ->
                                            Text(gateway.name, color = Color.White)
                                            Text("The visible Wi-Fi name matches the saved official directory entry: ${gateway.networkName}.", color = Color.LightGray)
                                            Text("The operator lists this service as free at the stated venue. A matching name alone does not prove that this access point is genuine, that you are at the venue, or that internet access currently works. Verify the venue and any sign-in terms before connecting.", color = Color(0xFFFFD180), style = MaterialTheme.typography.bodySmall)
                                            OutlinedButton(onClick = ::openInternetSettings, modifier = Modifier.fillMaxWidth()) {
                                                Text("Review this network in Android")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            Text("DISCOVERED ACCESS POINTS (${wifiPoints.size})", color = Color.White, style = MaterialTheme.typography.titleMedium)
                        }
                        if (wifiPoints.isEmpty()) {
                            item {
                                Text("No results yet. Turn on Wi-Fi and location services, then scan.", color = Color.LightGray)
                            }
                        } else {
                            items(wifiPoints, key = { it.ssid + it.frequencyMhz + it.signalDbm }) { point ->
                                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF1A2A30))) {
                                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(point.ssid, color = Color.White, style = MaterialTheme.typography.titleMedium)
                                            Text(if (point.isOpen) "OPEN" else "SECURED", color = if (point.isOpen) Color(0xFF80E0B0) else Color(0xFFFFCC80))
                                        }
                                        Text("${point.signalDbm} dBm (${signalQuality(point.signalDbm)})  •  ${point.frequencyMhz} MHz", color = Color(0xFF80CBC4))
                                        Text(point.security, color = Color.LightGray, style = MaterialTheme.typography.bodySmall)
                                        OutlinedButton(onClick = ::openInternetSettings) {
                                            Text(if (point.isOpen) "Review and connect in Android" else "Open Android Wi-Fi settings")
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            Text(
                                "Personal-device design: no hotspot sharing, no traffic interception, no password collection, and no automatic joining of unknown networks. Open hotspots may still have terms or a captive portal.",
                                color = Color(0xFFB0BEC5),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        }
    }

    private fun requestWifiPermissionAndScan() {
        val permission = Manifest.permission.ACCESS_FINE_LOCATION
        if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) {
            startWifiScan()
        } else {
            permissionLauncher.launch(permission)
        }
    }

    @Suppress("DEPRECATION")
    private fun startWifiScan() {
        if (!wifiManager.isWifiEnabled) {
            status = "Wi-Fi is off. Turn it on in Android settings first."
            return
        }
        isScanning = true
        val started = runCatching { wifiManager.startScan() }.getOrDefault(false)
        if (!started) {
            isScanning = false
            status = "Android did not start a fresh scan. Showing latest cached results where available."
            val cached = runCatching { wifiManager.scanResults }.getOrDefault(emptyList())
            wifiPoints = cached
                .filter { it.SSID.isNotBlank() }
                .distinctBy { it.BSSID }
                .sortedByDescending { it.level }
                .map { result ->
                    val caps = result.capabilities.orEmpty()
                    val secured = listOf("WEP", "WPA", "RSN", "SAE", "OWE", "EAP").any { caps.contains(it) }
                    WifiPoint(result.SSID, result.level, result.frequency, caps, !secured)
                }
        } else {
            status = "Scan requested. Waiting for Android's Wi-Fi scan result."
        }
    }

    private fun signalQuality(dbm: Int): String = when {
        dbm >= -55 -> "Excellent"
        dbm >= -67 -> "Good"
        dbm >= -75 -> "Fair"
        else -> "Weak"
    }

    private fun testInternetReachability() {
        if (isProbing) return
        isProbing = true
        reachabilityStatus = "Checking a small HTTPS response (no speed test or bulk download)…"
        probeExecutor.execute {
            val result = runCatching {
                val http = (URL("https://connectivitycheck.gstatic.com/generate_204").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 5000
                    readTimeout = 5000
                    instanceFollowRedirects = false
                    useCaches = false
                }
                try {
                    val code = http.responseCode
                    when (code) {
                        204 -> "Reachability check passed: HTTPS endpoint returned 204. This confirms this test endpoint was reachable, not overall speed or unrestricted access."
                        in 300..399 -> "The test endpoint redirected (HTTP $code). A sign-in portal or network policy may be involved."
                        else -> "Endpoint responded with HTTP $code. Android validation remains the primary connection indicator."
                    }
                } finally {
                    http.disconnect()
                }
            }.getOrElse { "Reachability test failed: ${it.javaClass.simpleName}. Check the active connection and try again." }
            runOnUiThread {
                reachabilityStatus = result
                isProbing = false
            }
        }
    }

    private fun refreshConnectivity() {
        val network = connectivityManager.activeNetwork
        val caps = network?.let { connectivityManager.getNetworkCapabilities(it) }
        val validated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        val captive = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL) == true
        val transport = when {
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true -> "Wi-Fi"
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true -> "Cellular"
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true -> "Ethernet"
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH) == true -> "Bluetooth"
            else -> "None / unknown"
        }
        connection = ConnectionInfo(
            hasInternet = validated,
            transport = transport,
            downstreamKbps = caps?.linkDownstreamBandwidthKbps ?: 0,
            upstreamKbps = caps?.linkUpstreamBandwidthKbps ?: 0,
            captivePortal = captive,
            hasInternetCapability = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true,
            isMetered = runCatching { connectivityManager.isActiveNetworkMetered }.getOrDefault(true),
            isVpn = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
        )
    }

    private fun openDataUsageSettings() {
        runCatching { startActivity(Intent(Settings.ACTION_DATA_USAGE_SETTINGS)) }
            .onFailure { status = "Open Android Settings and search for Data Saver / Data usage." }
    }

    private fun openInternetSettings() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }
        runCatching { startActivity(intent) }.onFailure {
            startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
        }
    }

    private fun formatKbps(value: Int): String = when {
        value <= 0 -> "unavailable"
        value >= 1000 -> "${"%.1f".format(value / 1000.0)} Mbps"
        else -> "$value Kbps"
    }

    override fun onResume() {
        super.onResume()
        if (::connectivityManager.isInitialized) refreshConnectivity()
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(scanReceiver) }
        probeExecutor.shutdownNow()
        super.onDestroy()
    }
}
