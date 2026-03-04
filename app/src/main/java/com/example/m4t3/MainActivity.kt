package com.example.m4t3

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import com.example.m4t3.ui.theme.M4t3Theme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            M4t3Theme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    GithubRepoSearchScreen(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}
