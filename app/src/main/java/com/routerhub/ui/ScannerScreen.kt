package com.routerhub.ui

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.routerhub.model.DeviceType
import com.routerhub.model.NetworkDevice
import com.routerhub.ui.theme.RouterHubColors

@Composable
fun ScannerTabContent(
    currentSubnet: String,
    gatewayIp: String?,
    ownIp: String?,
    devices: List<NetworkDevice>,
    isScanning: Boolean,
    scanProgress: Float,
    statusText: String,
    searchQuery: String,
    maskIp: (String) -> String,
    maskMac: (String?) -> String?,
    onSearchQueryChange: (String) -> Unit,
    selectedFilter: String,
    onFilterSelect: (String) -> Unit,
    onChangeSubnetClick: () -> Unit,
    onOpenDeviceWeb: (String) -> Unit,
    onSaveDeviceAsRouter: (NetworkDevice) -> Unit
) {
    val context = LocalContext.current

    val filteredDevices = remember(devices, searchQuery, selectedFilter) {
        devices.filter { device ->
            val matchesSearch = searchQuery.isBlank() ||
                device.ip.contains(searchQuery, ignoreCase = true) ||
                (device.brand != null && device.brand.contains(searchQuery, ignoreCase = true)) ||
                (device.model != null && device.model.contains(searchQuery, ignoreCase = true)) ||
                (device.mac != null && device.mac.contains(searchQuery, ignoreCase = true)) ||
                (device.hostname != null && device.hostname.contains(searchQuery, ignoreCase = true)) ||
                (device.vendor != null && device.vendor.contains(searchQuery, ignoreCase = true)) ||
                (device.httpTitle != null && device.httpTitle.contains(searchQuery, ignoreCase = true))

            val matchesFilter = when (selectedFilter) {
                "Routers" -> device.deviceType == DeviceType.ROUTER || device.isGateway
                "Phones" -> device.deviceType == DeviceType.PHONE || device.isThisDevice
                "Computers" -> device.deviceType == DeviceType.COMPUTER
                "IoT/TV" -> device.deviceType == DeviceType.IOT || device.deviceType == DeviceType.TV || device.deviceType == DeviceType.PRINTER || device.deviceType == DeviceType.CAMERA || device.deviceType == DeviceType.STORAGE
                else -> true
            }

            matchesSearch && matchesFilter
        }
    }

    val categorizedMap = remember(filteredDevices) {
        filteredDevices.groupBy { device ->
            when {
                device.isGateway || device.deviceType == DeviceType.ROUTER -> "Gateways & Routers"
                device.isThisDevice || device.deviceType == DeviceType.PHONE -> "Smartphones & Tablets"
                device.deviceType == DeviceType.COMPUTER -> "Computers & Laptops"
                device.deviceType == DeviceType.TV -> "Smart TVs & Media"
                device.deviceType == DeviceType.IOT -> "Smart Home & IoT"
                device.deviceType == DeviceType.PRINTER || device.deviceType == DeviceType.CAMERA -> "Printers & Cameras"
                device.deviceType == DeviceType.STORAGE -> "Network Storage"
                else -> "Other Devices"
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 96.dp)
    ) {
        // Subnet Overview Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Hub,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Subnet $currentSubnet.0/24",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "GW: ${if (gatewayIp != null) maskIp(gatewayIp) else "N/A"}  •  IP: ${if (ownIp != null) maskIp(ownIp) else "N/A"}",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = onChangeSubnetClick,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("Edit", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                        }
                    }

                    if (isScanning) {
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { scanProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }

                    if (statusText.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        // Search Bar
        item {
            CompactSearchBar(
                query = searchQuery,
                placeholder = "Search by brand, model, IP, or MAC...",
                onQueryChange = onSearchQueryChange
            )
        }

        // Segmented Category Filter Pills
        item {
            val filterOptions = listOf("All", "Routers", "Phones", "Computers", "IoT/TV")
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    filterOptions.forEach { filter ->
                        val isSelected = (selectedFilter == filter)
                        Surface(
                            shape = RoundedCornerShape(11.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                            shadowElevation = if (isSelected) 2.dp else 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onFilterSelect(filter) }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 8.dp)
                            ) {
                                Text(
                                    filter,
                                    maxLines = 1,
                                    softWrap = false,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        if (filteredDevices.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp)
                    ) {
                        if (isScanning) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.height(14.dp))
                            Text("Scanning subnet hosts...", fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                        } else {
                            Icon(
                                Icons.Default.DevicesOther,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                tint = MaterialTheme.colorScheme.outline
                            )
                            Spacer(Modifier.height(12.dp))
                            Text("No Devices Found", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Ensure you are connected to Wi-Fi and tap the scan button below.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        } else {
            categorizedMap.forEach { (categoryName, groupDevices) ->
                item(key = "header_$categoryName") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            categoryName.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Badge(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ) {
                            Text("${groupDevices.size}")
                        }
                    }
                }

                items(groupDevices, key = { it.ip }) { device ->
                    DeviceCardItem(
                        device = device,
                        maskIp = maskIp,
                        maskMac = maskMac,
                        onCopy = { label, text -> copyText(context, label, text) },
                        onOpenWeb = { onOpenDeviceWeb(device.ip) },
                        onSave = { onSaveDeviceAsRouter(device) }
                    )
                }
            }
        }
    }
}

@Composable
fun DeviceCardItem(
    device: NetworkDevice,
    maskIp: (String) -> String,
    maskMac: (String?) -> String?,
    onCopy: (String, String) -> Unit,
    onOpenWeb: () -> Unit,
    onSave: () -> Unit
) {
    val hasWeb = device.openPorts.contains(80) || device.openPorts.contains(443) || device.openPorts.contains(8080) || device.isGateway

    val pingMs = device.pingMs
    val (pingBgColor, pingTextColor, pingLabel) = when {
        pingMs == null -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, "-- ms")
        pingMs <= 25 -> Triple(RouterHubColors.Emerald.copy(alpha = 0.14f), RouterHubColors.Emerald, "${pingMs}ms")
        pingMs <= 100 -> Triple(RouterHubColors.Amber.copy(alpha = 0.14f), RouterHubColors.Amber, "${pingMs}ms")
        else -> Triple(RouterHubColors.Rose.copy(alpha = 0.14f), RouterHubColors.Rose, "${pingMs}ms")
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (device.isGateway) 1.dp else 0.5.dp,
                color = if (device.isGateway) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(enabled = hasWeb) { onOpenWeb() }
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val icon: ImageVector = when (device.deviceType) {
                    DeviceType.ROUTER -> Icons.Default.Router
                    DeviceType.PHONE -> Icons.Default.PhoneIphone
                    DeviceType.COMPUTER -> Icons.Default.Laptop
                    DeviceType.TV -> Icons.Default.Tv
                    DeviceType.IOT -> Icons.Default.Sensors
                    DeviceType.PRINTER -> Icons.Default.Print
                    DeviceType.CAMERA -> Icons.Default.Videocam
                    DeviceType.STORAGE -> Icons.Default.Storage
                    DeviceType.UNKNOWN -> Icons.Default.Devices
                }

                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .background(
                            if (device.isGateway) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant,
                            RoundedCornerShape(12.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = if (device.isGateway) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    val modelName = when {
                        device.isGateway -> device.model ?: device.httpTitle ?: "Primary Gateway Router"
                        device.isThisDevice -> "This Device (${Build.MODEL})"
                        device.model != null -> device.model
                        device.httpTitle != null -> device.httpTitle
                        device.hostname != null -> device.hostname
                        device.vendor != null && device.vendor != "Network Client" -> device.vendor
                        else -> "Network Device"
                    }
                    val brandName = if (device.isGateway && (
                        device.brand?.contains("Private MAC", ignoreCase = true) == true ||
                        device.vendor?.contains("Private MAC", ignoreCase = true) == true ||
                        device.brand?.contains("Smartphone", ignoreCase = true) == true ||
                        device.vendor?.contains("Smartphone", ignoreCase = true) == true
                    )) {
                        null
                    } else {
                        device.brand ?: device.vendor
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = modelName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (device.isGateway) {
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primary
                            ) {
                                Text(
                                    "GATEWAY",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (brandName != null && brandName != "Network Client" && brandName != modelName && !(device.isGateway && (brandName.contains("Smartphone", ignoreCase = true) || brandName.contains("PC", ignoreCase = true)))) {
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Text(
                                    brandName,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = maskIp(device.ip),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Spacer(Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = pingBgColor
                ) {
                    Text(
                        pingLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = pingTextColor,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (device.mac != null || device.openPorts.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(10.dp))
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (device.mac != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "MAC  ${maskMac(device.mac)}",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = { onCopy("MAC Address", device.mac) },
                            modifier = Modifier.size(26.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy MAC", modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                if (device.openPorts.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            device.openPorts.take(6).forEach { port ->
                                ProtocolBadgeItem(port = port)
                            }
                        }
                    }
                }
            }

            if (hasWeb) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onSave,
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "Save Profile",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = onOpenWeb,
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "Web Admin",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ProtocolBadgeItem(port: Int) {
    val (label, icon, color) = when (port) {
        80 -> Triple("HTTP", Icons.Default.Language, RouterHubColors.Sky)
        443 -> Triple("HTTPS", Icons.Default.Lock, RouterHubColors.Emerald)
        22 -> Triple("SSH", Icons.Default.Code, RouterHubColors.Indigo)
        23 -> Triple("TELNET", Icons.Default.Warning, RouterHubColors.Rose)
        445, 139 -> Triple("SMB", Icons.Default.Folder, RouterHubColors.Violet)
        554 -> Triple("RTSP", Icons.Default.Videocam, RouterHubColors.Amber)
        8080, 8443 -> Triple("WEB", Icons.Default.AdminPanelSettings, RouterHubColors.Cyan)
        else -> Triple("P:$port", Icons.Default.Settings, MaterialTheme.colorScheme.secondary)
    }

    Surface(
        shape = RoundedCornerShape(6.dp),
        color = color.copy(alpha = 0.14f)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(11.dp))
            Spacer(Modifier.width(3.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = color,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
