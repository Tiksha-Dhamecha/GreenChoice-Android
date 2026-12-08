package com.greenchoice.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.greenchoice.app.data.ScanHistoryEntity
import com.greenchoice.app.ui.theme.BorderColor
import com.greenchoice.app.ui.theme.DarkText
import com.greenchoice.app.ui.theme.DeepTeal
import com.greenchoice.app.ui.theme.IceBlue
import com.greenchoice.app.ui.theme.PureWhite
import com.greenchoice.app.ui.theme.RichMint
import com.greenchoice.app.ui.theme.RichMintText
import com.greenchoice.app.ui.theme.SecondaryText
import com.greenchoice.app.util.ScanFormatters

const val EMPTY_HISTORY_GUIDANCE =
    "Open a product in a supported shopping app and tap Analyse. Your scans will appear here."

@Composable
fun SavedScanRowCard(
    scan: ScanHistoryEntity,
    onClick: () -> Unit
) {
    val formattedDate = ScanFormatters.formatListTimestamp(scan.scannedAt)
    val subtitle = if (!scan.retailer.isNullOrBlank()) {
        "${scan.retailer} · $formattedDate"
    } else {
        formattedDate
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, BorderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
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
                Text(text = "🌿", fontSize = 20.sp)
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = scan.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = DarkText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = SecondaryText
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(RichMint)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = ScanFormatters.formatGradeBadge(scan.grade),
                    color = RichMintText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun EmptyHistoryCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, BorderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(IceBlue),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "🕒", fontSize = 20.sp)
            }
            Text(
                text = "No saved scans yet",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = DeepTeal
            )
            Text(
                text = EMPTY_HISTORY_GUIDANCE,
                fontSize = 12.sp,
                color = SecondaryText,
                lineHeight = 18.sp
            )
        }
    }
}
