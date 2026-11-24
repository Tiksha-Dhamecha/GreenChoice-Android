package com.greenchoice.app.ui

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.greenchoice.app.model.ProductItem
import com.greenchoice.app.ui.navigation.NavTab
import com.greenchoice.app.ui.screens.AskScreen
import com.greenchoice.app.ui.screens.HomeScreen
import com.greenchoice.app.ui.screens.ImpactScreen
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
    var currentTab by remember { mutableStateOf(NavTab.HOME) }
    var selectedProduct by remember { mutableStateOf<ProductItem?>(null) }

    // Back handling: If viewing product detail, go back to main screen.
    // If on another tab, return to Home.
    BackHandler(enabled = selectedProduct != null || currentTab != NavTab.HOME) {
        if (selectedProduct != null) {
            selectedProduct = null
        } else if (currentTab != NavTab.HOME) {
            currentTab = NavTab.HOME
        }
    }

    if (selectedProduct != null) {
        ProductDetailScreen(
            product = selectedProduct!!,
            onBack = { selectedProduct = null }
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
                        onNavigateToAsk = { currentTab = NavTab.ASK },
                        onNavigateToImpact = { currentTab = NavTab.IMPACT },
                        onProductClick = { product -> selectedProduct = product }
                    )
                    NavTab.ASK -> AskScreen()
                    NavTab.IMPACT -> ImpactScreen(
                        onProductClick = { product -> selectedProduct = product }
                    )
                    NavTab.SETTINGS -> SettingsScreen()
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
