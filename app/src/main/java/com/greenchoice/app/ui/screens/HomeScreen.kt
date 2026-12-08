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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.greenchoice.app.data.ScanHistoryEntity
import com.greenchoice.app.service.FloatingAssistantService
import com.greenchoice.app.ui.components.EmptyHistoryCard
import com.greenchoice.app.ui.components.SavedScanRowCard
import com.greenchoice.app.ui.theme.BorderColor
import com.greenchoice.app.ui.theme.DarkText
import com.greenchoice.app.ui.theme.DeepTeal
import com.greenchoice.app.ui.theme.DustyBlueTint
import com.greenchoice.app.ui.theme.IceBlue
import com.greenchoice.app.ui.theme.PureWhite
import com.greenchoice.app.ui.theme.RichMint
import com.greenchoice.app.ui.theme.RichMintTint
import com.greenchoice.app.ui.theme.SecondaryText
import com.greenchoice.app.util.OverlayPermissionHelper
import com.greenchoice.app.util.ServiceStateManager

@Composable
fun HomeScreen(
    recentScans: List<ScanHistoryEntity>,
    onNavigateToAsk: () -> Unit,
    onNavigateToHistory: () -> Unit,
    onScanClick: (Long) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasOverlay by remember { mutableStateOf(OverlayPermissionHelper.hasOverlayPermission(context)) }
    var isServiceRunning by remember { mutableStateOf(ServiceStateManager.isRunning(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasOverlay = OverlayPermissionHelper.hasOverlayPermission(context)
                isServiceRunning = ServiceStateManager.isRunning(context)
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
        verticalArrangement = Arrangement.spacedBy(18.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 28.dp)
    ) {
        // 1. Premium Eco-Tech Header
        item {
            EcoTechHeader()
        }

        // 2. Quick Actions (Ask GreenChoice & Scan History)
        item {
            QuickActionsSection(
                onAskClick = onNavigateToAsk,
                onHistoryClick = onNavigateToHistory
            )
        }

        // 3. Your Shopping Assistant Card
        item {
            ShoppingAssistantCard(
                hasOverlayPermission = hasOverlay,
                isServiceRunning = isServiceRunning,
                onEnableClick = {
                    if (!hasOverlay) {
                        OverlayPermissionHelper.openOverlaySettings(context)
                    } else {
                        FloatingAssistantService.start(context)
                        isServiceRunning = true
                    }
                },
                onDisableClick = {
                    FloatingAssistantService.stop(context)
                    isServiceRunning = false
                },
                onGrantPermissionClick = {
                    OverlayPermissionHelper.openOverlaySettings(context)
                }
            )
        }

        // 4. Recent Scans Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent scans",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = DarkText
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(DustyBlueTint)
                        .clickable { onNavigateToHistory() }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "View all",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = DeepTeal
                    )
                }
            }
        }

        // 5. Latest 3 Scans or Empty State
        if (recentScans.isEmpty()) {
            item {
                EmptyHistoryCard()
            }
        } else {
            items(recentScans, key = { it.id }) { scan ->
                SavedScanRowCard(
                    scan = scan,
                    onClick = { onScanClick(scan.id) }
                )
            }
        }
    }
}

@Composable
fun EcoTechHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Row(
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
                    Text(text = "🌱", fontSize = 17.sp)
                }
                Text(
                    text = "GreenChoice",
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    color = DeepTeal,
                    letterSpacing = (-0.5).sp
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "AI-powered sustainable shopping",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = SecondaryText
            )
        }
    }
}

@Composable
fun QuickActionsSection(
    onAskClick: () -> Unit,
    onHistoryClick: () -> Unit
) {
    Column {
        Text(
            text = "Quick Actions",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = DarkText
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Action 1: Ask GreenChoice
            Card(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onAskClick() },
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = RichMintTint),
                border = BorderStroke(1.dp, BorderColor),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(PureWhite),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = "✨", fontSize = 18.sp)
                    }
                    Column {
                        Text(
                            text = "Ask GreenChoice",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkText
                        )
                        Text(
                            text = "AI Shopping Advisor",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = SecondaryText
                        )
                    }
                }
            }

            // Action 2: Scan History
            Card(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onHistoryClick() },
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = DustyBlueTint),
                border = BorderStroke(1.dp, BorderColor),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(PureWhite),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = "🕒", fontSize = 18.sp)
                    }
                    Column {
                        Text(
                            text = "Scan History",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkText
                        )
                        Text(
                            text = "Saved Products",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = SecondaryText
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ShoppingAssistantCard(
    hasOverlayPermission: Boolean,
    isServiceRunning: Boolean,
    onEnableClick: () -> Unit,
    onDisableClick: () -> Unit,
    onGrantPermissionClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = DeepTeal),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x33FFFFFF)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = "\uD83C\uDF3F", fontSize = 22.sp)
                }
                Column {
                    Text(
                        text = "Your Shopping Assistant",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite
                    )
                    Text(
                        text = "Floating GreenChoice Assistant",
                        fontSize = 11.sp,
                        color = Color(0xCCFFFFFF)
                    )
                }
            }

            Text(
                text = "Get instant sustainability insights while shopping across your favourite apps.",
                fontSize = 12.sp,
                color = Color(0xCCFFFFFF),
                lineHeight = 17.sp
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (hasOverlayPermission) RichMint else Color(0xFFFFB74D))
                )
                Text(
                    text = if (hasOverlayPermission) "Overlay permission granted"
                    else "Overlay permission required",
                    fontSize = 11.sp,
                    color = if (hasOverlayPermission) RichMint else Color(0xFFFFB74D),
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (isServiceRunning) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(RichMint)
                    )
                    Text(
                        text = "Assistant is active",
                        fontSize = 11.sp,
                        color = RichMint,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!hasOverlayPermission) {
                    Button(
                        onClick = onGrantPermissionClick,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PureWhite,
                            contentColor = DeepTeal
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(text = "Grant Permission", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                } else if (!isServiceRunning) {
                    Button(
                        onClick = onEnableClick,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PureWhite,
                            contentColor = DeepTeal
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(text = "Enable Floating Assistant", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = {},
                        enabled = false,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0x44FFFFFF),
                            contentColor = Color(0x88FFFFFF)
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(text = "Active ✓", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onDisableClick,
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, Color(0xCCFFFFFF)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(text = "Disable", fontSize = 12.sp)
                    }
                }
            }

            Text(
                text = "Works over: Amazon • Flipkart • Myntra (requires testing on physical device)",
                fontSize = 10.sp,
                color = Color(0x99FFFFFF)
            )
        }
    }
}
