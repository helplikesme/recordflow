package com.vivek.recordflow

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import com.vivek.recordflow.security.BiometricHelper
import com.vivek.recordflow.ui.LockScreen
import com.vivek.recordflow.ui.RecordFlowApp
import com.vivek.recordflow.ui.RecordFlowViewModel
import com.vivek.recordflow.ui.theme.RecordFlowTheme

class MainActivity : FragmentActivity() {

    private val viewModel: RecordFlowViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Prevent screenshots and recents-menu previews of financial records
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )

        triggerBiometricUnlock()

        setContent {
            RecordFlowTheme {
                val state by viewModel.uiState.collectAsState()
                if (state.isUnlocked) {
                    RecordFlowApp(viewModel = viewModel)
                } else {
                    LockScreen(onUnlockClick = { triggerBiometricUnlock() })
                }
            }
        }
    }

    private fun triggerBiometricUnlock() {
        BiometricHelper.authenticate(
            activity = this,
            onSuccess = { viewModel.setUnlocked(true) },
            onFailure = { viewModel.setUnlocked(false) }
        )
    }
}
