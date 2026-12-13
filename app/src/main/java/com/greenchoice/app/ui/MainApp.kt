package com.greenchoice.app.ui

import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import com.greenchoice.app.data.ScanHistoryRepository
import com.greenchoice.app.ui.navigation.NavTab
import com.greenchoice.app.ui.screens.AskChatViewModel
import com.greenchoice.app.ui.screens.AskScreen
import com.greenchoice.app.ui.screens.HistoryScreen
import com.greenchoice.app.ui.screens.HomeScreen
import com.greenchoice.app.ui.screens.ProductDetailScreen
import com.greenchoice.app.ui.screens.SettingsScreen
import com.greenchoice.app.ui.theme.BorderColor
import com.greenchoice.app.ui.theme.DeepTeal
import com.greenchoice.app.ui.theme.DustyBlue
import com.greenchoice.app.ui.theme.IceBlue
import com.greenchoice.app.ui.theme.PureWhite
import com.greenchoice.app.ui.theme.RichMintTint

@Composable
fun MainApp() {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    val repository = remember { ScanHistoryRepository.getInstance(context) }
    val askViewModel = remember(activity, repository) {
        ViewModelProvider(activity, AskChatViewModel.factory(repository))[AskChatViewModel::class.java]
    }
    val allScans by repository.observeAllScans().collectAsState(initial = emptyList())

    var currentTab by rememberSaveable { mutableStateOf(NavTab.HOME) }
    var selectedScanId by rememberSaveable { mutableStateOf<Long?>(null) }

    // Back handling: If viewing saved scan detail, go back to previous tab.
    // If on another tab, return to Home.
    BackHandler(enabled = selectedScanId != null || currentTab != NavTab.HOME) {
        if (selectedScanId != null) {
            selectedScanId = null
        } else if (currentTab != NavTab.HOME) {
            currentTab = NavTab.HOME
        }
    }

    if (selectedScanId != null) {
        ProductDetailScreen(
            scanId = selectedScanId!!,
            repository = repository,
            onAskAboutProduct = { scanId ->
                selectedScanId = null
                askViewModel.selectSavedProduct(scanId)
                currentTab = NavTab.ASK
            },
            onBack = { selectedScanId = null }
        )
    } else {
        Scaffold(
            containerColor = IceBlue,
            bottomBar = {
                EcoTechBottomNavigation(
                    currentTab = currentTab,
                    onTabSelected = { currentTab = it }
                )
            }
        ) { paddingValues ->
            Surface(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                color = IceBlue
            ) {
                when (currentTab) {
                    NavTab.HOME -> HomeScreen(
                        recentScans = allScans.take(3),
                        onNavigateToAsk = { currentTab = NavTab.ASK },
                        onNavigateToHistory = { currentTab = NavTab.HISTORY },
                        onScanClick = { scanId -> selectedScanId = scanId }
                    )
                    NavTab.ASK -> AskScreen(viewModel = askViewModel)
                    NavTab.HISTORY -> HistoryScreen(
                        scans = allScans,
                        onScanClick = { scanId -> selectedScanId = scanId }
                    )
                    NavTab.SETTINGS -> SettingsScreen(savedScanCount = allScans.size)
                }
            }
        }
    }
}

@Composable
fun EcoTechBottomNavigation(
    currentTab: NavTab,
    onTabSelected: (NavTab) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = PureWhite,
        border = BorderStroke(1.dp, BorderColor)
    ) {
        NavigationBar(
            containerColor = PureWhite,
            modifier = Modifier.height(64.dp),
            tonalElevation = 0.dp
        ) {
            NavTab.entries.forEach { tab ->
                val isSelected = currentTab == tab
                NavigationBarItem(
                    selected = isSelected,
                    onClick = { onTabSelected(tab) },
                    icon = {
                        Text(
                            text = tab.icon,
                            fontSize = 19.sp
                        )
                    },
                    label = {
                        Text(
                            text = tab.title,
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = DeepTeal,
                        selectedTextColor = DeepTeal,
                        unselectedIconColor = DustyBlue,
                        unselectedTextColor = DustyBlue,
                        indicatorColor = RichMintTint
                    )
                )
            }
        }
    }
}
