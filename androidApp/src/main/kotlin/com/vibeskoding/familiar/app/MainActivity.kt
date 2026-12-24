package com.vibeskoding.familiar.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.vibeskoding.familiar.ui.system.theme.FamiliarTheme

/** The single activity. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val features = (application as FamiliarApplication).graph.features
        setContent {
            FamiliarTheme { AppShell(features) }
        }
    }
}
