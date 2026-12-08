package com.greenchoice.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.greenchoice.app.data.ScanHistoryRepository
import com.greenchoice.app.service.FloatingAssistantService
import com.greenchoice.app.ui.theme.BorderColor
import com.greenchoice.app.ui.theme.DarkText
import com.greenchoice.app.ui.theme.DeepTeal
import com.greenchoice.app.ui.theme.DustyBlue
import com.greenchoice.app.ui.theme.DustyBlueTint
import com.greenchoice.app.ui.theme.IceBlue
import com.greenchoice.app.ui.theme.PureWhite
import com.greenchoice.app.ui.theme.RichMint
import com.greenchoice.app.ui.theme.RichMintTint
import com.greenchoice.app.ui.theme.SecondaryText
import com.greenchoice.app.util.OverlayPermissionHelper
import com.greenchoice.app.util.ServiceStateManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    savedScanCount: Int = 0
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val repository = remember { ScanHistoryRepository.getInstance(context) }

    var recommendToggle by remember { mutableStateOf(true) }
    var tipsToggle by remember { mutableStateOf(true) }
    var monthlyReportToggle by remember { mutableStateOf(false) }

    var showAboutDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showProfileDialog by remember { mutableStateOf(false) }
    var showOverlayDialog by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    var hasOverlay by remember { mutableStateOf(OverlayPermissionHelper.hasOverlayPermission(context)) }
    var isAssistantRunning by remember { mutableStateOf(ServiceStateManager.isRunning(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlay = OverlayPermissionHelper.hasOverlayPermission(context)
                isAssistantRunning = ServiceStateManager.isRunning(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(IceBlue)
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 28.dp)
    ) {
        // 1. Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(DeepTeal),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "⚙️", fontSize = 17.sp)
                }
                Column {
                    Text(
                        text = "Settings",
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        color = DeepTeal,
                        letterSpacing = (-0.5).sp
                    )
                    Text(
                        text = "Preferences and application controls",
                        fontSize = 13.sp,
                        color = SecondaryText
                    )
                }
            }
        }

        // 2. Profile Section
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, BorderColor),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(DeepTeal),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "AM",
                            color = PureWhite,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Alex Morgan",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkText
                        )
                        Text(
                            text = "alex.morgan@greenchoice.demo",
                            fontSize = 12.sp,
                            color = SecondaryText
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "🌱 Eco Pioneer Member",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = DeepTeal
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(DustyBlueTint)
                            .clickable { showProfileDialog = true }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Edit",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = DeepTeal
                        )
                    }
                }
            }
        }

        // 3. Shopping Preferences
        item {
            Text(
                text = "Shopping Preferences",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = DarkText
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, BorderColor)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    PreferenceRow(title = "Preferred Categories", value = "Personal Care, Household, Pantry")
                    PreferenceRow(title = "Sustainability Priorities", value = "Plastic-Free, Zero-Waste, Low-CO₂")
                    PreferenceRow(title = "Preferred Materials", value = "Bamboo, Recycled Glass, Kraft Paper")
                    PreferenceRow(title = "Budget Target", value = "Balanced & Eco-Conscious")
                }
            }
        }

        // 4. Notifications Section with Interactive Toggles
        item {
            Text(
                text = "Notifications & Alerts",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = DarkText
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, BorderColor)
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    ToggleRow(
                        title = "Sustainable Product Swaps",
                        subtitle = "Notify when greener alternatives are found",
                        checked = recommendToggle,
                        onCheckedChange = { recommendToggle = it }
                    )
                    ToggleRow(
                        title = "Weekly Eco Shopping Tips",
                        subtitle = "Curated advice on reducing home waste",
                        checked = tipsToggle,
                        onCheckedChange = { tipsToggle = it }
                    )
                    ToggleRow(
                        title = "Monthly Impact Summaries",
                        subtitle = "Receive monthly report of CO₂ saved",
                        checked = monthlyReportToggle,
                        onCheckedChange = { monthlyReportToggle = it }
                    )
                }
            }
        }

        // 5. App Preferences
        item {
            Text(
                text = "App Preferences",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = DarkText
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, BorderColor)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    PreferenceRow(title = "Theme", value = "Eco Tech – Rich (Active)")
                    PreferenceRow(title = "Language", value = "English (US)")
                    PreferenceRow(title = "Carbon Unit", value = "Kilograms (kg CO₂e)")
                }
            }
        }

        // 6. Floating Assistant Section
        item {
            Text(
                text = "Floating Assistant",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = DarkText
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, BorderColor),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Enable / Disable toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Enable Floating Assistant",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = DarkText
                            )
                            Text(
                                text = if (isAssistantRunning) "Assistant is active" else "Tap to launch the floating button",
                                fontSize = 11.sp,
                                color = if (isAssistantRunning) DeepTeal else SecondaryText
                            )
                        }
                        Switch(
                            checked = isAssistantRunning,
                            onCheckedChange = { enabled ->
                                if (enabled) {
                                    if (hasOverlay) {
                                        FloatingAssistantService.start(context)
                                        isAssistantRunning = true
                                    } else {
                                        showOverlayDialog = true
                                    }
                                } else {
                                    FloatingAssistantService.stop(context)
                                    isAssistantRunning = false
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = PureWhite,
                                checkedTrackColor = DeepTeal,
                                uncheckedThumbColor = DustyBlue,
                                uncheckedTrackColor = IceBlue
                            )
                        )
                    }

                    // Overlay permission row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { OverlayPermissionHelper.openOverlaySettings(context) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (hasOverlay) RichMint else Color(0xFFFFB74D))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Draw Over Other Apps",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = DarkText
                            )
                            Text(
                                text = if (hasOverlay) "Permission granted — assistant can overlay apps"
                                       else "Permission required — tap to open system settings",
                                fontSize = 11.sp,
                                color = if (hasOverlay) DeepTeal else Color(0xFFE65100)
                            )
                        }
                        Text(text = "›", fontSize = 16.sp, color = SecondaryText, fontWeight = FontWeight.Bold)
                    }

                    // Supported apps info
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Supported Shopping Apps",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = DarkText
                        )
                        Text(
                            text = "Amazon  •  Flipkart  •  Myntra",
                            fontSize = 11.sp,
                            color = SecondaryText
                        )
                        Text(
                            text = "⚠\uFE0F Requires testing on your physical Android device.",
                            fontSize = 10.sp,
                            color = Color(0xFFE65100)
                        )
                    }

                    // Privacy note
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(IceBlue)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "\uD83D\uDD12 GreenChoice never captures your screen automatically. Screen analysis only happens when you explicitly tap the Analyse button.",
                            fontSize = 11.sp,
                            color = SecondaryText,
                            lineHeight = 15.sp
                        )
                    }
                }
            }
        }

        // 7. Scan History Management
        item {
            Text(
                text = "Scan History",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = DarkText
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, BorderColor)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showClearHistoryDialog = true }
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Clear scan history",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFB91C1C)
                        )
                        Text(
                            text = if (savedScanCount == 0) "No saved scans on this phone"
                            else "$savedScanCount saved scan${if (savedScanCount == 1) "" else "s"} on this phone",
                            fontSize = 11.sp,
                            color = SecondaryText
                        )
                    }
                    Text(text = "›", fontSize = 16.sp, color = SecondaryText, fontWeight = FontWeight.Bold)
                }
            }
        }

        // 8. Privacy and Information
        item {
            Text(
                text = "Privacy & Legal",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = DarkText
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, BorderColor)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    ActionRow(title = "Privacy Policy", icon = "🔒", onClick = { showPrivacyDialog = true })
                    ActionRow(title = "About GreenChoice", icon = "🌱", onClick = { showAboutDialog = true })
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "App Version", fontSize = 13.sp, color = DarkText)
                        Text(text = "v1.0.0 (Production)", fontSize = 12.sp, color = SecondaryText, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
    }

    // Dialogs
    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text(text = "About GreenChoice", fontWeight = FontWeight.Bold, color = DeepTeal) },
            text = {
                Text(
                    text = "GreenChoice is an AI-powered sustainability shopping assistant. It evaluates packaging materials, carbon footprints, and supply chain transparency to empower conscious consumer choices.\n\nBuilt with Kotlin, Jetpack Compose, and Material 3.",
                    fontSize = 13.sp,
                    color = DarkText,
                    lineHeight = 18.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) {
                    Text(text = "Close", color = DeepTeal, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text(text = "Privacy Commitment", fontWeight = FontWeight.Bold, color = DeepTeal) },
            text = {
                Text(
                    text = "GreenChoice respects your privacy. All environmental impact analysis is performed with minimal telemetry. Your purchase history and product searches are never sold or shared with third-party advertisers.",
                    fontSize = 13.sp,
                    color = DarkText,
                    lineHeight = 18.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) {
                    Text(text = "I Understand", color = DeepTeal, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showProfileDialog) {
        AlertDialog(
            onDismissRequest = { showProfileDialog = false },
            title = { Text(text = "Edit Profile", fontWeight = FontWeight.Bold, color = DeepTeal) },
            text = {
                Text(
                    text = "Profile management is enabled in demo mode. In the full release, accounts sync with your GreenChoice web profile.",
                    fontSize = 13.sp,
                    color = DarkText
                )
            },
            confirmButton = {
                TextButton(onClick = { showProfileDialog = false }) {
                    Text(text = "Done", color = DeepTeal, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showOverlayDialog) {
        OverlayPermissionDialog(
            onDismiss = { showOverlayDialog = false },
            onOpenSettings = { OverlayPermissionHelper.openOverlaySettings(context) }
        )
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text(text = "Clear scan history", fontWeight = FontWeight.Bold, color = DeepTeal) },
            text = {
                Text(
                    text = "Delete all saved scans from this phone?",
                    fontSize = 13.sp,
                    color = DarkText
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearHistoryDialog = false
                        coroutineScope.launch {
                            withContext(Dispatchers.IO) {
                                repository.clearAll()
                            }
                        }
                    }
                ) {
                    Text(text = "Delete", color = Color(0xFFB91C1C), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text(text = "Cancel", color = DeepTeal)
                }
            }
        )
    }
}

// Overlay permission explanation dialog — shown when user tries to enable assistant without permission
@Composable
private fun OverlayPermissionDialog(
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Permission Required", fontWeight = FontWeight.Bold, color = DeepTeal) },
        text = {
            Text(
                text = "GreenChoice needs the \"Draw over other apps\" permission to display its floating assistant button while you shop.\n\nTap \"Open Settings\" to grant this permission, then return to the app.",
                fontSize = 13.sp,
                color = DarkText,
                lineHeight = 18.sp
            )
        },
        confirmButton = {
            TextButton(onClick = { onOpenSettings(); onDismiss() }) {
                Text(text = "Open Settings", color = DeepTeal, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = "Not Now", color = SecondaryText)
            }
        }
    )
}

@Composable
fun PreferenceRow(title: String, value: String) {
    Column {
        Text(text = title, fontSize = 12.sp, color = SecondaryText, fontWeight = FontWeight.Medium)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = value, fontSize = 13.sp, color = DarkText, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = DarkText)
            Text(text = subtitle, fontSize = 11.sp, color = SecondaryText)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = PureWhite,
                checkedTrackColor = DeepTeal,
                uncheckedThumbColor = DustyBlue,
                uncheckedTrackColor = IceBlue
            )
        )
    }
}

@Composable
fun ActionRow(title: String, icon: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(text = icon, fontSize = 14.sp)
            Text(text = title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = DarkText)
        }
        Text(text = "›", fontSize = 16.sp, color = SecondaryText, fontWeight = FontWeight.Bold)
    }
}
