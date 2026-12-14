package com.antigravity.ironlog

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.antigravity.ironlog.ui.IronLogApp
import com.antigravity.ironlog.viewmodel.IronLogViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: IronLogViewModel by viewModels {
        IronLogViewModel.factory(application as IronLogApplication)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            IronLogApp(viewModel = viewModel)
        }
    }
}
