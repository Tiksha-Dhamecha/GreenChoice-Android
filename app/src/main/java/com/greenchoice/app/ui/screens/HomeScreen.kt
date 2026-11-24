package com.greenchoice.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.greenchoice.app.model.MockData
import com.greenchoice.app.model.ProductItem
import com.greenchoice.app.service.FloatingAssistantService
import com.greenchoice.app.ui.theme.BorderColor
import com.greenchoice.app.ui.theme.DarkText
import com.greenchoice.app.ui.theme.DeepTeal
import com.greenchoice.app.ui.theme.DeepTealDark
import com.greenchoice.app.ui.theme.DustyBlue
import com.greenchoice.app.ui.theme.DustyBlueTint
import com.greenchoice.app.ui.theme.IceBlue
import com.greenchoice.app.ui.theme.PureWhite
import com.greenchoice.app.ui.theme.RichMint
import com.greenchoice.app.ui.theme.RichMintText
import com.greenchoice.app.ui.theme.RichMintTint
import com.greenchoice.app.ui.theme.SecondaryText
import com.greenchoice.app.util.OverlayPermissionHelper
import com.greenchoice.app.util.ServiceStateManager

@Composable
fun HomeScreen(
    onNavigateToAsk: () -> Unit,
    onNavigateToImpact: () -> Unit,
    onProductClick: (ProductItem) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val allSwaps = remember { MockData.sampleProducts }
    val context = LocalContext.current

    // Recheck permission state each recomposition (refreshed via onResume in MainActivity)
    var hasOverlay by remember { mutableStateOf(OverlayPermissionHelper.hasOverlayPermission(context)) }
    var isServiceRunning by remember { mutableStateOf(ServiceStateManager.isRunning(context)) }

    val filteredSwaps = remember(searchQuery) {
        if (searchQuery.isBlank()) {
            allSwaps
        } else {
            allSwaps.filter {
                it.name.contains(searchQuery, ignoreCase = true) ||
                it.originalProduct.contains(searchQuery, ignoreCase = true) ||
                it.benefit.contains(searchQuery, ignoreCase = true) ||
                it.category.contains(searchQuery, ignoreCase = true)
            }
        }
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

        // 2. Crisp White Search Bar (No barcode scanning)
        item {
            EcoTechSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it }
            )
        }

        // 3. Rich Deep-Teal Monthly Impact Hero Card
        item {
            MonthlyImpactHeroCard(onClick = onNavigateToImpact)
        }

        // 4. Quick Actions (Ask GreenChoice & View My Impact)
        item {
            QuickActionsSection(
                onAskClick = onNavigateToAsk,
                onImpactClick = onNavigateToImpact
            )
        }

        // 5. Your Shopping Assistant Card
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

        // 6. AI Recommended Swaps Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "AI Recommended Swaps",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = DarkText
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(DustyBlueTint)
                        .padding(horizontal = 9.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "${filteredSwaps.size} recommendations",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = DeepTeal
                    )
                }
            }
        }

        // 7. Clickable Product Recommendation Cards
        items(filteredSwaps, key = { it.id }) { swap ->
            ProductSwapCard(
                item = swap,
                onClick = { onProductClick(swap) }
            )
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
                // Refined geometric leaf logo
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
fun EcoTechSearchBar(
    query: String,
    onQueryChange: (String) -> Unit
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = {
            Text(
                text = "Search products and brands",
                fontSize = 13.sp,
                color = SecondaryText
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = "Search",
                tint = DeepTeal,
                modifier = Modifier.size(20.dp)
            )
        },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        singleLine = true,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = PureWhite,
            unfocusedContainerColor = PureWhite,
            disabledContainerColor = PureWhite,
            focusedBorderColor = DeepTeal,
            unfocusedBorderColor = BorderColor
        )
    )
}

@Composable
fun MonthlyImpactHeroCard(onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.linearGradient(
                        colors = listOf(DeepTeal, DeepTealDark)
                    )
                )
                .padding(20.dp)
        ) {
            // Subtle abstract environmental circles in the background
            Box(
                modifier = Modifier
                    .size(110.dp)
                    .align(Alignment.TopEnd)
                    .clip(CircleShape)
                    .background(RichMint.copy(alpha = 0.08f))
            )
            Box(
                modifier = Modifier
                    .size(70.dp)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(DustyBlue.copy(alpha = 0.10f))
            )

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "YOUR MONTHLY IMPACT",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = RichMint,
                        letterSpacing = 1.sp
                    )

                    // Grade A badge with Rich Mint background
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(RichMint)
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = "Grade A",
                            color = RichMintText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // High-contrast primary metric in large white typography
                Text(
                    text = "14.2 kg CO₂ saved",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = PureWhite,
                    letterSpacing = (-0.5).sp
                )

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(RichMint)
                    )
                    Text(
                        text = "Top 8% in your community",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = IceBlue.copy(alpha = 0.9f)
                    )
                }
            }
        }
    }
}

@Composable
fun QuickActionsSection(
    onAskClick: () -> Unit,
    onImpactClick: () -> Unit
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

            // Action 2: View My Impact
            Card(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onImpactClick() },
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
                        Text(text = "📊", fontSize = 18.sp)
                    }
                    Column {
                        Text(
                            text = "View My Impact",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkText
                        )
                        Text(
                            text = "Track Your Savings",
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
fun ProductSwapCard(
    item: ProductItem,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, BorderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Product image placeholder with Ice Blue surface
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(IceBlue)
                    .border(BorderStroke(1.dp, BorderColor), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(text = item.iconEmoji, fontSize = 28.sp)
            }

            // Details column
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.name,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = DarkText,
                        modifier = Modifier.weight(1f)
                    )

                    // Rich Mint Sustainability Badge
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(RichMint)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = item.grade,
                            color = RichMintText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = "Replaces: ${item.originalProduct}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = SecondaryText
                )

                Spacer(modifier = Modifier.height(6.dp))

                // Highlighted Environmental Benefit in Deep Teal
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(text = "🌿", fontSize = 11.sp)
                    Text(
                        text = item.benefit,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = DeepTeal
                    )
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Shopping Assistant Card — injected between Quick Actions and AI Swaps
// ─────────────────────────────────────────────────────────────────────────────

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
            // Header row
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

            // Description
            Text(
                text = "Get instant sustainability insights while shopping across your favourite apps.",
                fontSize = 12.sp,
                color = Color(0xCCFFFFFF),
                lineHeight = 17.sp
            )

            // Permission status row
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

            // Active status row (shown only when service is running)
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

            // Action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!hasOverlayPermission) {
                    // Show grant-permission button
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
                    // Show enable button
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
                    // Service running: show enable (disabled) + disable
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

            // Supported apps note
            Text(
                text = "Works over: Amazon • Flipkart • Myntra (requires testing on physical device)",
                fontSize = 10.sp,
                color = Color(0x99FFFFFF)
            )
        }
    }
}
