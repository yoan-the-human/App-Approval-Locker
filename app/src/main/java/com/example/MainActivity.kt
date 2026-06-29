package com.example

import android.app.ActivityManager
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.MyApplication
import com.example.data.AppItem
import com.example.data.ApprovalRequest
import com.example.service.LockerBackgroundService
import com.example.ui.AppViewModel
import com.example.ui.components.ApprovalFlowContent
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.slateBgColor

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appClass = application as MyApplication
        val repository = appClass.repository
        val viewModel = AppViewModel(application, repository)

        setContent {
            MyApplicationTheme {
                MainDashboardScreen(viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun MainDashboardScreen(viewModel: AppViewModel) {
    val context = LocalContext.current
    val filteredApps by viewModel.filteredApps.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val loadingApps by viewModel.loading.collectAsStateWithLifecycle()
    val approvalRequests by viewModel.approvalRequests.collectAsStateWithLifecycle()
    val selectedSimulationApp by viewModel.selectedSimulationApp.collectAsStateWithLifecycle()

    var isUsageGranted by remember { mutableStateOf(false) }
    var isOverlayGranted by remember { mutableStateOf(false) }
    var isServiceActive by remember { mutableStateOf(false) }

    // Periodically update permission statuses when resumed
    DisposableEffect(Unit) {
        isUsageGranted = checkUsageStatsPermission(context)
        isOverlayGranted = Settings.canDrawOverlays(context)
        isServiceActive = isServiceRunning(context, LockerBackgroundService::class.java)

        val prefs = context.getSharedPreferences("locker_prefs", Context.MODE_PRIVATE)
        val shouldBeRunning = prefs.getBoolean("service_enabled", false)
        if (shouldBeRunning && !isServiceActive && isUsageGranted && isOverlayGranted) {
            val startIntent = Intent(context, LockerBackgroundService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(startIntent)
            } else {
                context.startService(startIntent)
            }
            isServiceActive = true
        }
        onDispose {}
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Gavel,
                            contentDescription = "Gavel Logo",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "SEGO LOCK PANEL",
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            fontSize = 18.sp,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(top = 16.dp, bottom = 80.dp)
            ) {
                // Section 1: Introduction Card
                item {
                    IntroductionCard()
                }

                // Section 2: Professional System configuration
                item {
                    SystemPermissionsCard(
                        isUsageGranted = isUsageGranted,
                        isOverlayGranted = isOverlayGranted,
                        isServiceActive = isServiceActive,
                        onRefreshPermissions = {
                            isUsageGranted = checkUsageStatsPermission(context)
                            isOverlayGranted = Settings.canDrawOverlays(context)
                            isServiceActive = isServiceRunning(context, LockerBackgroundService::class.java)
                        },
                        onToggleService = {
                            val targetState = !isServiceActive
                            val prefs = context.getSharedPreferences("locker_prefs", Context.MODE_PRIVATE)
                            prefs.edit().putBoolean("service_enabled", targetState).apply()

                            if (isServiceActive) {
                                val stopIntent = Intent(context, LockerBackgroundService::class.java)
                                context.stopService(stopIntent)
                            } else {
                                if (isUsageGranted && isOverlayGranted) {
                                    val startIntent = Intent(context, LockerBackgroundService::class.java)
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                        context.startForegroundService(startIntent)
                                    } else {
                                        context.startService(startIntent)
                                    }
                                } else {
                                    // Soft failure, guide user to first enable permissions
                                }
                            }
                            // Small delay or direct check
                            isServiceActive = !isServiceActive
                        }
                    )
                }

                // Section 3: History Dispatch Archive logs
                if (approvalRequests.isNotEmpty()) {
                    item {
                        Text(
                            text = "Approval Letter Archives",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.padding(start = 4.dp, bottom = 4.dp, top = 8.dp)
                        )
                    }
                    items(approvalRequests.take(6), key = { it.id }) { request ->
                        ArchiveLetterRow(request, onDelete = { viewModel.deleteRequest(request.id) })
                    }
                }

                // Section 4: Search and Selection
                item {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "App Directory",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                        )

                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { viewModel.setSearchQuery(it) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_apps_input"),
                            placeholder = { Text("Search package or app name...") },
                            leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = "Search Icon") },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                        Icon(imageVector = Icons.Default.Clear, contentDescription = "Clear Search")
                                    }
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true
                        )
                    }
                }

                if (loadingApps) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                } else if (filteredApps.isEmpty()) {
                    item {
                        EmptyStateCard()
                    }
                } else {
                    items(filteredApps, key = { it.packageName }) { appItem ->
                        AppListingRow(
                            appItem = appItem,
                            onToggleLock = { viewModel.toggleAppLock(appItem) },
                            onLaunchSimulation = { viewModel.startSimulation(appItem) }
                        )
                    }
                }
            }

            // High-fidelity active Fullscreen sandbox lock simulator Layer
            AnimatedVisibility(
                visible = selectedSimulationApp != null,
                enter = fadeIn() + expandIn(),
                exit = fadeOut() + shrinkOut()
            ) {
                selectedSimulationApp?.let { app ->
                    Box(modifier = Modifier.fillMaxSize()) {
                        ApprovalFlowContent(
                            packageName = app.packageName,
                            appName = app.appName,
                            viewModel = viewModel,
                            onApproved = {
                                viewModel.stopSimulation()
                            },
                            onDismissed = {
                                viewModel.stopSimulation()
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun IntroductionCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(18.dp)
        ) {
            Text(
                text = "Yoan & Sego Self-Governance Engine",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "To encourage self-regulation, selected apps are encrypted and locked. To open them, Yoan must draft a formal petition, and Sego will approve or deny access.",
                fontSize = 13.sp,
                lineHeight = 18.sp,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
fun SystemPermissionsCard(
    isUsageGranted: Boolean,
    isOverlayGranted: Boolean,
    isServiceActive: Boolean,
    onRefreshPermissions: () -> Unit,
    onToggleService: () -> Unit
) {
    val context = LocalContext.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.slateBgColor
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Background Protection",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onRefreshPermissions) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh state of permissions"
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Usage Stats setting row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        try {
                            val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isUsageGranted) Icons.Default.CheckCircle else Icons.Default.Warning,
                    contentDescription = "",
                    tint = if (isUsageGranted) Color(0xFF2E7D32) else Color(0xFFE53935),
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "1. Usage Access Permission",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Required to scan active packages in real time.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(imageVector = Icons.Default.ChevronRight, contentDescription = "Open Settings")
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Draw Over Apps Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        try {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            ).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            // Secondary fallback generic settings intent
                            val fallbackIntent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                            context.startActivity(fallbackIntent)
                        }
                    }
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isOverlayGranted) Icons.Default.CheckCircle else Icons.Default.Warning,
                    contentDescription = "",
                    tint = if (isOverlayGranted) Color(0xFF2E7D32) else Color(0xFFE53935),
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "2. Draw Over Other Apps",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Required to display Request Letter overlay system.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(imageVector = Icons.Default.ChevronRight, contentDescription = "Open Settings")
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Target Toggle Switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (isServiceActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                        else MaterialTheme.colorScheme.surfaceVariant,
                        RoundedCornerShape(12.dp)
                    )
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Active Protection Engine",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isServiceActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isServiceActive) "Running and monitoring" else "Stopped",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = isServiceActive,
                    onCheckedChange = { onToggleService() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("service_active_switch")
                )
            }
        }
    }
}

@Composable
fun AppListingRow(
    appItem: AppItem,
    onToggleLock: () -> Unit,
    onLaunchSimulation: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onLaunchSimulation() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (appItem.isLocked) MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp)
            else MaterialTheme.colorScheme.surface
        ),
        border = if (appItem.isLocked) CardDefaults.outlinedCardBorder().copy(
            brush = Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, Color.Transparent))
        ) else null
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Self-made custom painter app icon box
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(
                        if (appItem.isLocked) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                        else MaterialTheme.colorScheme.surfaceVariant,
                        RoundedCornerShape(10.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                AppIconImage(packageName = appItem.packageName, modifier = Modifier.size(28.dp))
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = appItem.appName,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = appItem.packageName,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Simulator trigger
            IconButton(
                onClick = onLaunchSimulation,
                modifier = Modifier.padding(end = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Simulate Request",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            // Real Toggle Lock Switch
            Switch(
                checked = appItem.isLocked,
                onCheckedChange = { onToggleLock() },
                modifier = Modifier.testTag("app_toggle_switch_${appItem.packageName}")
            )
        }
    }
}

@Composable
fun ArchiveLetterRow(request: ApprovalRequest, onDelete: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Drafts,
                contentDescription = "Letter Arch Log",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "To: ${request.appName}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .background(
                                when (request.status) {
                                    "APPROVED" -> Color(0xFFE8F5E9)
                                    "DENIED" -> Color(0xFFFFEBEE)
                                    else -> Color(0xFFFFF3E0)
                                },
                                RoundedCornerShape(4.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = request.status,
                            color = when (request.status) {
                                "APPROVED" -> Color(0xFF2E7D32)
                                "DENIED" -> Color(0xFFC62828)
                                else -> Color(0xFFEF6C00)
                            },
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Text(
                    text = request.requestReason,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Delete log history",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun AppIconImage(packageName: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val imageBitmap = remember(packageName) {
        try {
            val drawable = context.packageManager.getApplicationIcon(packageName)
            val bitmap = android.graphics.Bitmap.createBitmap(
                drawable.intrinsicWidth.coerceAtLeast(1),
                drawable.intrinsicHeight.coerceAtLeast(1),
                android.graphics.Bitmap.Config.ARGB_8888
            )
            val canvas = android.graphics.Canvas(bitmap)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bitmap.asImageBitmap()
        } catch (e: Exception) {
            null
        }
    }
    if (imageBitmap != null) {
        androidx.compose.foundation.Image(
            bitmap = imageBitmap,
            contentDescription = "App Icon",
            modifier = modifier
        )
    } else {
        Icon(
            imageVector = Icons.Default.Android,
            contentDescription = "Default Icon",
            modifier = modifier,
            tint = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
fun EmptyStateCard() {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
            .height(130.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.Dns,
                contentDescription = "Empty",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                modifier = Modifier.size(36.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "No Launchable User Applications.",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// Check usage stats permission
fun checkUsageStatsPermission(context: Context): Boolean {
    val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
    val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        appOps.unsafeCheckOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            context.packageName
        )
    } else {
        appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            android.os.Process.myUid(),
            context.packageName
        )
    }
    return mode == AppOpsManager.MODE_ALLOWED
}

fun isServiceRunning(context: Context, serviceClass: Class<*>): Boolean {
    val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    @Suppress("DEPRECATION")
    for (service in manager.getRunningServices(Int.MAX_VALUE)) {
        if (serviceClass.name == service.service.className) {
            return true
        }
    }
    return false
}
