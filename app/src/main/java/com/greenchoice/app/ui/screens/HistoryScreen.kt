package com.greenchoice.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.greenchoice.app.data.ScanHistoryEntity
import com.greenchoice.app.ui.components.EmptyHistoryCard
import com.greenchoice.app.ui.components.SavedScanRowCard
import com.greenchoice.app.ui.theme.DeepTeal
import com.greenchoice.app.ui.theme.DustyBlueTint
import com.greenchoice.app.ui.theme.IceBlue
import com.greenchoice.app.ui.theme.SecondaryText

@Composable
fun HistoryScreen(
    scans: List<ScanHistoryEntity>,
    onScanClick: (Long) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(IceBlue)
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 28.dp)
    ) {
        item {
            HistoryHeader(totalCount = scans.size)
        }

        if (scans.isEmpty()) {
            item {
                EmptyHistoryCard()
            }
        } else {
            items(scans, key = { it.id }) { scan ->
                SavedScanRowCard(
                    scan = scan,
                    onClick = { onScanClick(scan.id) }
                )
            }
        }
    }
}

@Composable
private fun HistoryHeader(totalCount: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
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
                Text(text = "🕒", fontSize = 17.sp)
            }
            Column {
                Text(
                    text = "History",
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold,
                    color = DeepTeal,
                    letterSpacing = (-0.5).sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Saved product sustainability scans",
                    fontSize = 13.sp,
                    color = SecondaryText
                )
            }
        }

        if (totalCount > 0) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(DustyBlueTint)
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "$totalCount saved",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = DeepTeal
                )
            }
        }
    }
}
