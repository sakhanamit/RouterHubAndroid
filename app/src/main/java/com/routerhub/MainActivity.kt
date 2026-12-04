package com.routerhub

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.routerhub.model.DeviceType
import com.routerhub.model.NetworkDevice
import com.routerhub.model.RouterDevice
import com.routerhub.model.SecurityAuditReport
import com.routerhub.network.NetworkScanner
import com.routerhub.network.SecurityAuditor
import com.routerhub.network.SpeedTestManager
import com.routerhub.network.SpeedTestResult
import com.routerhub.ui.*
import com.routerhub.ui.theme.RouterHubTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // Suppress Compose OEM ACTION_HOVER_EXIT framework bug
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            if (throwable is IllegalStateException && throwable.message?.contains("ACTION_HOVER_EXIT") == true) {
                return@setDefaultUncaughtExceptionHandler
            }
            defaultHandler?.uncaughtException(thread, throwable)
        }

        setContent {
            RouterHubTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    RouterHubMainScreen()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RouterHubMainScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("router_hub_prefs", Context.MODE_PRIVATE) }

    var showWelcomeScreen by remember {
        mutableStateOf(!prefs.getBoolean("has_completed_welcome", false))
    }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var showTopMenu by remember { mutableStateOf(false) }
    var isPrivacyMaskEnabled by remember { mutableStateOf(false) }

    fun maskIp(ip: String): String =
        if (isPrivacyMaskEnabled) ip.replace(Regex("\\.\\d+$"), ".***") else ip

    fun maskMac(mac: String?): String? =
        if (isPrivacyMaskEnabled && mac != null) mac.replace(Regex(":[0-9A-FA-F]{2}:[0-9A-FA-F]{2}$"), ":**:**") else mac

    // 4 Tabs: 0 = Routers, 1 = Devices, 2 = Speed Test, 3 = Security
    var selectedTab by remember { mutableIntStateOf(0) }
    var activeRouter by remember { mutableStateOf<RouterDevice?>(null) }
    var routers by remember { mutableStateOf(loadRouters(context)) }
    var editingRouter by remember { mutableStateOf<RouterDevice?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var prefillIp by remember { mutableStateOf("192.168.0.1") }
    var prefillName by remember { mutableStateOf("") }

    var routerSearchQuery by remember { mutableStateOf("") }
    var discoveredRouters by remember { mutableStateOf<List<NetworkDevice>>(emptyList()) }
    var isSearchingRouters by remember { mutableStateOf(false) }

    var gatewayIp by remember { mutableStateOf<String?>(null) }
    var ownIp by remember { mutableStateOf<String?>(null) }
    var currentSubnet by remember { mutableStateOf("192.168.0") }

    var connectionType by remember { mutableStateOf(NetworkScanner.getNetworkConnectionType(context)) }
    var isWifiConnected by remember { mutableStateOf(NetworkScanner.isWifiConnected(context)) }

    fun refreshNetworkInfo() {
        val type = NetworkScanner.getNetworkConnectionType(context)
        connectionType = type
        val wifiActive = (type == NetworkScanner.NetworkConnectionType.WIFI)
        isWifiConnected = wifiActive

        if (wifiActive) {
            val (gIp, oIp) = NetworkScanner.detectGatewayAndIp(context)
            if (gIp != gatewayIp || oIp != ownIp) {
                gatewayIp = gIp
                ownIp = oIp
                currentSubnet = (oIp ?: gIp ?: "192.168.0.1").substringBeforeLast(".", "192.168.0")
            }
        } else {
            gatewayIp = null
            ownIp = null
        }
    }

    LaunchedEffect(Unit) {
        refreshNetworkInfo()
        while (true) {
            refreshNetworkInfo()
            delay(2000)
        }
    }

    var showSubnetDialog by remember { mutableStateOf(false) }
    var scannedDevices by remember { mutableStateOf<List<NetworkDevice>>(emptyList()) }
    var isScanning by remember { mutableStateOf(false) }
    var scanProgress by remember { mutableFloatStateOf(0f) }
    var scanCountText by remember { mutableStateOf("") }
    var deviceSearchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf("All") }

    var speedTestResult by remember { mutableStateOf(SpeedTestResult()) }
    var isTestingSpeed by remember { mutableStateOf(false) }

    var isRouterOnline by remember { mutableStateOf(true) }
    var isInternetOnline by remember { mutableStateOf(false) }

    LaunchedEffect(gatewayIp) {
        scope.launch(Dispatchers.IO) {
            val currentG = gatewayIp
            val routerReachable = if (!currentG.isNullOrBlank()) {
                try {
                    val addr = InetAddress.getByName(currentG)
                    addr.isReachable(1000) || try {
                        Socket().use { s ->
                            s.connect(InetSocketAddress(currentG, 80), 600)
                            true
                        }
                    } catch (_: Exception) {
                        true
                    }
                } catch (_: Exception) {
                    true
                }
            } else {
                true
            }

            val internetReachable = try {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress("1.1.1.1", 53), 1000)
                    true
                }
            } catch (_: Exception) {
                false
            }

            withContext(Dispatchers.Main) {
                isRouterOnline = routerReachable
                isInternetOnline = internetReachable
            }
        }
    }

    var securityReport by remember { mutableStateOf<SecurityAuditReport?>(null) }
    var isAuditing by remember { mutableStateOf(false) }
    var auditProgress by remember { mutableFloatStateOf(0f) }
    var auditStatusText by remember { mutableStateOf("") }

    fun startRouterSearch() {
        if (isSearchingRouters || !isWifiConnected) return
        scope.launch {
            isSearchingRouters = true
            refreshNetworkInfo()
            val currentGateway = gatewayIp
            if (currentGateway != null && discoveredRouters.none { it.ip == currentGateway }) {
                discoveredRouters = listOf(
                    NetworkDevice(
                        ip = currentGateway,
                        isGateway = true,
                        deviceType = DeviceType.ROUTER,
                        vendor = "Default Gateway"
                    )
                )
            }
            NetworkScanner.discoverRouters(
                subnetPrefix = currentSubnet,
                gatewayIp = gatewayIp,
                ownIp = ownIp
            ) { routerDevice ->
                discoveredRouters = (discoveredRouters.filterNot { it.ip == routerDevice.ip } + routerDevice)
                    .sortedWith(
                        compareByDescending<NetworkDevice> { it.isGateway }
                            .thenByDescending { it.deviceType == DeviceType.ROUTER }
                            .thenBy { it.ip.substringAfterLast(".").toIntOrNull() ?: 0 }
                    )
            }
            isSearchingRouters = false
        }
    }

    fun startNetworkScan() {
        if (isScanning || !isWifiConnected) return
        scope.launch {
            isScanning = true
            scanProgress = 0f
            scannedDevices = emptyList()
            refreshNetworkInfo()
            scanCountText = "Scanning $currentSubnet.1 - 254..."

            val results = NetworkScanner.scanSubnet(
                subnetPrefix = currentSubnet,
                gatewayIp = gatewayIp,
                ownIp = ownIp,
                context = context
            ) { scanned, total, foundDevice ->
                scanProgress = scanned.toFloat() / total
                scanCountText = "Scanned $scanned / $total hosts (${scannedDevices.size} active)"
                if (foundDevice != null) {
                    scannedDevices = (scannedDevices.filterNot { it.ip == foundDevice.ip } + foundDevice)
                        .sortedWith(
                            compareByDescending<NetworkDevice> { it.isGateway }
                                .thenByDescending { it.isThisDevice }
                                .thenByDescending { it.deviceType == DeviceType.ROUTER }
                                .thenBy { it.ip.substringAfterLast(".").toIntOrNull() ?: 0 }
                        )
                    if (foundDevice.isGateway || foundDevice.deviceType == DeviceType.ROUTER) {
                        discoveredRouters = (discoveredRouters.filterNot { it.ip == foundDevice.ip } + foundDevice)
                    }
                }
            }
            scannedDevices = results
            isScanning = false
            scanCountText = "Found ${results.size} active device(s)"
        }
    }

    fun startSpeedTest() {
        if (isTestingSpeed || !isWifiConnected) return
        scope.launch {
            isTestingSpeed = true
            SpeedTestManager.runSpeedTest { updatedResult ->
                speedTestResult = updatedResult
            }
            isTestingSpeed = false
        }
    }

    fun startSecurityAudit() {
        if (isAuditing || !isWifiConnected) return
        scope.launch {
            isAuditing = true
            auditProgress = 0f
            auditStatusText = "Initiating vulnerability audit..."

            val report = SecurityAuditor.auditNetworkSecurity(
                context = context,
                gatewayIp = gatewayIp,
                savedRouters = routers,
                discoveredDevices = scannedDevices
            ) { progress, status ->
                auditProgress = progress
                auditStatusText = status
            }

            securityReport = report
            isAuditing = false
            auditStatusText = "Security audit complete"
        }
    }

    LaunchedEffect(Unit) {
        startRouterSearch()
    }

    LaunchedEffect(selectedTab) {
        if (selectedTab == 1 && scannedDevices.isEmpty() && !isScanning) {
            startNetworkScan()
        } else if (selectedTab == 3 && securityReport == null && !isAuditing) {
            startSecurityAudit()
        }
    }

    if (activeRouter != null) {
        RouterWebViewScreen(
            router = activeRouter!!,
            onBack = { activeRouter = null }
        )
        return
    }

    if (!isWifiConnected) {
        WifiRequiredScreen(
            connectionType = connectionType,
            onOpenWifiSettings = {
                try {
                    context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    })
                } catch (_: Exception) {
                    try {
                        context.startActivity(Intent(Settings.ACTION_SETTINGS).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        })
                    } catch (_: Exception) {}
                }
            },
            onRetry = { refreshNetworkInfo() }
        )
        return
    }

    if (showWelcomeScreen) {
        WelcomeScreen(
            gatewayIp = maskIp(gatewayIp ?: "192.168.1.1"),
            ownIp = maskIp(ownIp ?: "192.168.1.100"),
            subnet = currentSubnet,
            activeDevicesCount = scannedDevices.size,
            isRouterOnline = isRouterOnline,
            isInternetOnline = isInternetOnline,
            onDismiss = {
                prefs.edit().putBoolean("has_completed_welcome", true).apply()
                showWelcomeScreen = false
            }
        )
        return
    }

    val navItemColors = NavigationBarItemDefaults.colors(
        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
        selectedIconColor = MaterialTheme.colorScheme.primary,
        selectedTextColor = MaterialTheme.colorScheme.primary,
        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_logo),
                            contentDescription = "RouterHub Logo",
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                "RouterHub",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                softWrap = false
                            )
                            Text(
                                text = if (gatewayIp != null) "Gateway ${maskIp(gatewayIp!!)}" else "Wi-Fi Connected",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                softWrap = false
                            )
                        }
                    }
                },
                actions = {
                    val currentGateway = gatewayIp
                    if (currentGateway != null) {
                        IconButton(onClick = {
                            activeRouter = RouterDevice(
                                id = "gateway_quick",
                                name = "Primary Router",
                                ip = currentGateway
                            )
                        }) {
                            Icon(Icons.Default.Language, contentDescription = "Open Router Web", tint = MaterialTheme.colorScheme.primary)
                        }
                    } else if (selectedTab == 0) {
                        IconButton(onClick = {
                            editingRouter = null
                            prefillIp = "192.168.0.1"
                            prefillName = ""
                            showAddDialog = true
                        }) {
                            Icon(Icons.Default.Add, contentDescription = "Add Router")
                        }
                    }

                    Box {
                        IconButton(onClick = { showTopMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "More Options")
                        }
                        DropdownMenu(
                            expanded = showTopMenu,
                            onDismissRequest = { showTopMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(if (isPrivacyMaskEnabled) "Privacy Masking (On)" else "Privacy Masking (Off)") },
                                onClick = {
                                    isPrivacyMaskEnabled = !isPrivacyMaskEnabled
                                    showTopMenu = false
                                },
                                leadingIcon = {
                                    Icon(
                                        if (isPrivacyMaskEnabled) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = null,
                                        tint = if (isPrivacyMaskEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            )
                            if (selectedTab == 0) {
                                DropdownMenuItem(
                                    text = { Text("Add Router Profile") },
                                    onClick = {
                                        showTopMenu = false
                                        editingRouter = null
                                        prefillIp = gatewayIp ?: "192.168.0.1"
                                        prefillName = ""
                                        showAddDialog = true
                                    },
                                    leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) }
                                )
                                DropdownMenuItem(
                                    text = { Text("Rescan Local Routers") },
                                    onClick = {
                                        showTopMenu = false
                                        startRouterSearch()
                                    },
                                    leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text("What's New") },
                                onClick = {
                                    showTopMenu = false
                                    showUpdateDialog = true
                                },
                                leadingIcon = { Icon(Icons.Default.NewReleases, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                            )
                            DropdownMenuItem(
                                text = { Text("Welcome & Guide") },
                                onClick = {
                                    showTopMenu = false
                                    showWelcomeScreen = true
                                },
                                leadingIcon = { Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null) }
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                NavigationBarItem(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    colors = navItemColors,
                    icon = {
                        BadgedBox(
                            badge = {
                                if (routers.isNotEmpty()) {
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ) { Text("${routers.size}") }
                                }
                            }
                        ) {
                            Icon(Icons.Default.Router, contentDescription = "Routers")
                        }
                    },
                    label = { Text("Routers", maxLines = 1, softWrap = false) }
                )

                NavigationBarItem(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    colors = navItemColors,
                    icon = {
                        BadgedBox(
                            badge = {
                                if (scannedDevices.isNotEmpty()) {
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ) { Text("${scannedDevices.size}") }
                                }
                            }
                        ) {
                            Icon(Icons.Default.Devices, contentDescription = "Devices")
                        }
                    },
                    label = { Text("Devices", maxLines = 1, softWrap = false) }
                )

                NavigationBarItem(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    colors = navItemColors,
                    icon = { Icon(Icons.Default.Speed, contentDescription = "Speed Test") },
                    label = { Text("Speed", maxLines = 1, softWrap = false) }
                )

                NavigationBarItem(
                    selected = selectedTab == 3,
                    onClick = { selectedTab = 3 },
                    colors = navItemColors,
                    icon = {
                        val vulnCount = securityReport?.checks?.count { !it.isPassed } ?: 0
                        BadgedBox(
                            badge = {
                                if (vulnCount > 0) {
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.error,
                                        contentColor = MaterialTheme.colorScheme.onError
                                    ) { Text("$vulnCount") }
                                }
                            }
                        ) {
                            Icon(Icons.Default.Security, contentDescription = "Security")
                        }
                    },
                    label = { Text("Security", maxLines = 1, softWrap = false) }
                )
            }
        },
        floatingActionButton = {
            if (selectedTab == 1) {
                FloatingActionButton(
                    onClick = { startNetworkScan() },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = CircleShape,
                    modifier = Modifier.size(52.dp)
                ) {
                    if (isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.Default.Radar, contentDescription = "Scan Devices", modifier = Modifier.size(24.dp))
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Crossfade(
                targetState = selectedTab,
                animationSpec = tween(durationMillis = 200),
                label = "TabTransition"
            ) { tab ->
                when (tab) {
                    0 -> RoutersTabContent(
                        gatewayIp = gatewayIp,
                        routers = routers,
                        discoveredRouters = discoveredRouters,
                        isSearchingRouters = isSearchingRouters,
                        searchQuery = routerSearchQuery,
                        maskIp = ::maskIp,
                        onSearchQueryChange = { routerSearchQuery = it },
                        onRefreshRouters = { startRouterSearch() },
                        onOpenRouter = { router -> activeRouter = router },
                        onEditRouter = { router ->
                            editingRouter = router
                            prefillIp = router.ip
                            prefillName = router.name
                            showAddDialog = true
                        },
                        onDeleteRouter = { router ->
                            routers = routers.filterNot { it.id == router.id }
                            saveRouters(context, routers)
                        },
                        onSaveGateway = { ip ->
                            editingRouter = null
                            prefillIp = ip
                            prefillName = "Primary Gateway"
                            showAddDialog = true
                        },
                        onAddDiscoveredRouter = { device ->
                            editingRouter = null
                            prefillIp = device.ip
                            prefillName = when {
                                !device.httpTitle.isNullOrBlank() -> device.httpTitle
                                device.isGateway -> "Primary Gateway"
                                !device.vendor.isNullOrBlank() && device.vendor != "Unknown" -> "${device.vendor} Router"
                                else -> "Router (${maskIp(device.ip)})"
                            }
                            showAddDialog = true
                        },
                        onAddNewRouter = {
                            editingRouter = null
                            prefillIp = gatewayIp ?: "192.168.0.1"
                            prefillName = ""
                            showAddDialog = true
                        }
                    )

                    1 -> ScannerTabContent(
                        currentSubnet = currentSubnet,
                        gatewayIp = gatewayIp,
                        ownIp = ownIp,
                        devices = scannedDevices,
                        isScanning = isScanning,
                        scanProgress = scanProgress,
                        statusText = scanCountText,
                        searchQuery = deviceSearchQuery,
                        maskIp = ::maskIp,
                        maskMac = ::maskMac,
                        onSearchQueryChange = { deviceSearchQuery = it },
                        selectedFilter = selectedFilter,
                        onFilterSelect = { selectedFilter = it },
                        onChangeSubnetClick = { showSubnetDialog = true },
                        onOpenDeviceWeb = { ip ->
                            activeRouter = RouterDevice(
                                id = "discovered_${System.currentTimeMillis()}",
                                name = "Device Web (${maskIp(ip)})",
                                ip = ip
                            )
                        },
                        onSaveDeviceAsRouter = { device ->
                            editingRouter = null
                            prefillIp = device.ip
                            prefillName = ""
                            showAddDialog = true
                        }
                    )

                    2 -> SpeedTestScreen(
                        result = speedTestResult,
                        isRunning = isTestingSpeed,
                        onStartTest = { startSpeedTest() }
                    )

                    3 -> SecurityTabContent(
                        report = securityReport,
                        isAuditing = isAuditing,
                        progress = auditProgress,
                        statusText = auditStatusText,
                        onStartAudit = { startSecurityAudit() }
                    )
                }
            }
        }
    }

    if (showUpdateDialog) {
        UpdateReleaseNotesDialog(
            onDismiss = { showUpdateDialog = false },
            onVisitWebpage = {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://sakhanamit.github.io/RouterHubAndroid/")))
                showUpdateDialog = false
            }
        )
    }

    if (showAddDialog) {
        AddEditRouterDialog(
            initial = editingRouter,
            defaultIp = prefillIp,
            defaultName = prefillName,
            onDismiss = { showAddDialog = false },
            onSave = { updated ->
                routers = if (editingRouter == null) {
                    routers + updated
                } else {
                    routers.map { if (it.id == updated.id) updated else it }
                }
                saveRouters(context, routers)
                showAddDialog = false
            }
        )
    }

    if (showSubnetDialog) {
        ChangeSubnetDialog(
            initialSubnet = currentSubnet,
            onDismiss = { showSubnetDialog = false },
            onConfirm = { newSubnet ->
                currentSubnet = newSubnet
                showSubnetDialog = false
                startNetworkScan()
            }
        )
    }
}

private fun getSecurePrefs(context: Context) = EncryptedSharedPreferences.create(
    context,
    "secure_router_prefs",
    MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
    EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
)

private fun saveRouters(context: Context, list: List<RouterDevice>) {
    val prefs = getSecurePrefs(context)
    val array = JSONArray()
    list.forEach { r ->
        val obj = JSONObject()
        obj.put("id", r.id)
        obj.put("name", r.name)
        obj.put("ip", r.ip)
        obj.put("username", r.username)
        obj.put("password", r.password)
        array.put(obj)
    }
    prefs.edit().putString("saved_routers", array.toString()).apply()
}

private fun loadRouters(context: Context): List<RouterDevice> {
    val list = mutableListOf<RouterDevice>()
    try {
        val prefs = getSecurePrefs(context)
        val str = prefs.getString("saved_routers", null) ?: return emptyList()
        val array = JSONArray(str)
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            list.add(
                RouterDevice(
                    id = obj.optString("id", "r_$i"),
                    name = obj.optString("name", "Router"),
                    ip = obj.optString("ip", "192.168.0.1"),
                    username = obj.optString("username", "admin"),
                    password = obj.optString("password", "")
                )
            )
        }
    } catch (_: Exception) {
        // Fallback
    }
    return list
}
