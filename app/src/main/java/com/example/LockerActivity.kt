package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.example.ui.AppViewModel
import com.example.ui.components.ApprovalFlowContent
import com.example.ui.theme.MyApplicationTheme

class LockerActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val packageName = intent.getStringExtra("PACKAGE_NAME") ?: ""
        val appName = intent.getStringExtra("APP_NAME") ?: "App"

        val appClass = application as MyApplication
        val repository = appClass.repository
        // Standard viewmodel instantiation inside temporary LockerActivity
        val viewModel = AppViewModel(application, repository)

        setContent {
            MyApplicationTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ApprovalFlowContent(
                        packageName = packageName,
                        appName = appName,
                        viewModel = viewModel,
                        onApproved = {
                            finish()
                        },
                        onDismissed = {
                            finish()
                        }
                    )
                }
            }
        }
    }
}
