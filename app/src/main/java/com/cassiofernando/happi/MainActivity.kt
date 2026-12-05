package com.cassiofernando.happi

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.cassiofernando.happi.ui.HappiApp
import com.cassiofernando.happi.ui.HappiViewModel

class MainActivity : AppCompatActivity() {

    private val viewModel: HappiViewModel by viewModels {
        HappiViewModel.Factory((application as HappiApplication).container.repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        splashScreen.setKeepOnScreenCondition { viewModel.uiState.value.isLoading }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        setContent {
            HappiApp(viewModel)
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshToday()
    }
}
