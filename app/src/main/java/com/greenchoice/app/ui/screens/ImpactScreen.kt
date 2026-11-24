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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.greenchoice.app.model.MockData
import com.greenchoice.app.model.MonthProgress
import com.greenchoice.app.model.ProductItem
import com.greenchoice.app.model.PurchaseHistoryItem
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

@Composable
fun ImpactScreen(
    onProductClick: (ProductItem) -> Unit
) {
    val history = remember { MockData.purchaseHistory }
    val achievements = remember { MockData.achievements }
    val progress = remember { MockData.monthlyProgress }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(IceBlue)
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 28.dp)
    ) {
        // 1. Header
        item {
            ImpactHeader()
        }

        // 2. Demo Disclaimer Banner
        item {
            DemoNoticeBanner()
        }

        // 3. Overall Impact Hero Card
        item {
            OverallImpactHeroCard()
        }

        // 4. Three Individual Environmental Metric Cards
        item {
            ThreeMetricCards()
        }

        // 5. Monthly Progress Chart
        item {
            MonthlyProgressSection(progress = progress)
        }

        // 6. Purchase History Header & List
        item {
            Text(
                text = "Purchase History & Analysed Swaps",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = DarkText
            )
        }

        items(history, key = { it.id }) { item ->
            PurchaseHistoryRow(
                item = item,
                onClick = {
                    // Find corresponding product or first sample product
                    val product = MockData.sampleProducts.find { it.name.contains(item.productName.take(10), ignoreCase = true) }
                        ?: MockData.sampleProducts.first()
                    onProductClick(product)
                }
            )
        }

        // 7. Achievements Section
        item {
            Text(
                text = "Eco Milestones & Badges",
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = DarkText,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        items(achievements, key = { it.id }) { achievement ->
            AchievementCard(achievement = achievement)
        }
    }
}

@Composable
fun ImpactHeader() {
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
            Text(text = "📊", fontSize = 17.sp)
        }
        Column {
            Text(
                text = "My Impact",
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold,
                color = DeepTeal,
                letterSpacing = (-0.5).sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Your choices make a measurable difference",
                fontSize = 13.sp,
                color = SecondaryText
            )
        }
    }
}

@Composable
fun DemoNoticeBanner() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(DustyBlueTint)
            .border(BorderStroke(1.dp, BorderColor), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(text = "ℹ️", fontSize = 14.sp)
            Text(
                text = "Sample demonstration metrics. Real-time accounting connects to your backend purchases.",
                fontSize = 11.sp,
                color = DeepTeal,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
fun OverallImpactHeroCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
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
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "TOTAL ESTIMATED FOOTPRINT SAVED",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = RichMint,
                        letterSpacing = 1.sp
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(RichMint)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "All-Time",
                            color = RichMintText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Stat 1: CO2
                    Column {
                        Text(
                            text = "48.6 kg",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = PureWhite
                        )
                        Text(
                            text = "CO₂ Sequestered",
                            fontSize = 11.sp,
                            color = RichMint
                        )
                    }

                    // Stat 2: Water
                    Column {
                        Text(
                            text = "340 L",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = PureWhite
                        )
                        Text(
                            text = "Water Conserved",
                            fontSize = 11.sp,
                            color = RichMint
                        )
                    }

                    // Stat 3: Plastic
                    Column {
                        Text(
                            text = "3.8 kg",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = PureWhite
                        )
                        Text(
                            text = "Plastic Averted",
                            fontSize = 11.sp,
                            color = RichMint
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ThreeMetricCards() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Metric 1: CO2
        MetricTile(
            modifier = Modifier.weight(1f),
            title = "CO₂ Saved",
            value = "14.2 kg",
            period = "This Month",
            iconEmoji = "☁️",
            tint = RichMintTint
        )

        // Metric 2: Water
        MetricTile(
            modifier = Modifier.weight(1f),
            title = "Water Saved",
            value = "96 L",
            period = "This Month",
            iconEmoji = "💧",
            tint = DustyBlueTint
        )

        // Metric 3: Plastic
        MetricTile(
            modifier = Modifier.weight(1f),
            title = "Plastic Reduced",
            value = "1,120 g",
            period = "This Month",
            iconEmoji = "♻️",
            tint = RichMintTint
        )
    }
}

@Composable
fun MetricTile(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    period: String,
    iconEmoji: String,
    tint: Color
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, BorderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(tint),
                contentAlignment = Alignment.Center
            ) {
                Text(text = iconEmoji, fontSize = 16.sp)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = DarkText
            )
            Text(
                text = title,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = SecondaryText
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = period,
                fontSize = 9.sp,
                color = DeepTeal,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun MonthlyProgressSection(progress: List<MonthProgress>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, BorderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Monthly CO₂ Progress (kg)",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = DarkText
                )
                Text(
                    text = "+28% vs last month",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = DeepTeal
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Bar chart visual
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                val maxVal = progress.maxOfOrNull { it.co2Kg } ?: 15f
                progress.forEach { item ->
                    val fraction = (item.co2Kg / maxVal).coerceIn(0.1f, 1f)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(36.dp)
                    ) {
                        Text(
                            text = "${item.co2Kg}",
                            fontSize = 9.sp,
                            color = if (item.isCurrent) DeepTeal else SecondaryText,
                            fontWeight = if (item.isCurrent) FontWeight.Bold else FontWeight.Normal
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .width(22.dp)
                                .height((70 * fraction).dp)
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                .background(if (item.isCurrent) DeepTeal else DustyBlue)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = item.month,
                            fontSize = 11.sp,
                            fontWeight = if (item.isCurrent) FontWeight.Bold else FontWeight.Medium,
                            color = if (item.isCurrent) DeepTeal else DarkText
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PurchaseHistoryRow(
    item: PurchaseHistoryItem,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, BorderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(IceBlue),
                contentAlignment = Alignment.Center
            ) {
                Text(text = item.iconEmoji, fontSize = 22.sp)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.productName,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = DarkText
                )
                Text(
                    text = "${item.date} • ${item.benefit}",
                    fontSize = 11.sp,
                    color = SecondaryText
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(RichMint)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = item.grade,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = RichMintText
                )
            }
        }
    }
}

@Composable
fun AchievementCard(achievement: com.greenchoice.app.model.AchievementItem) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (achievement.isUnlocked) PureWhite else PureWhite.copy(alpha = 0.6f)
        ),
        border = BorderStroke(1.dp, BorderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (achievement.isUnlocked) RichMintTint else DustyBlueTint),
                contentAlignment = Alignment.Center
            ) {
                Text(text = achievement.iconEmoji, fontSize = 20.sp)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = achievement.title,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (achievement.isUnlocked) DarkText else SecondaryText
                )
                Text(
                    text = achievement.description,
                    fontSize = 11.sp,
                    color = SecondaryText
                )
            }
            if (achievement.isUnlocked) {
                Text(
                    text = "Unlocked ✨",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = DeepTeal
                )
            } else {
                Text(
                    text = "Locked 🔒",
                    fontSize = 11.sp,
                    color = SecondaryText
                )
            }
        }
    }
}
