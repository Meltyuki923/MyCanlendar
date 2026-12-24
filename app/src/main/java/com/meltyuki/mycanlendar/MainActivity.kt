package com.meltyuki.mycanlendar

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.meltyuki.mycanlendar.ui.CalendarViewModel
import com.meltyuki.mycanlendar.ui.MyCanlendarApp
import com.meltyuki.mycanlendar.ui.theme.MyCanlendarTheme

class MainActivity : ComponentActivity() {
    private val viewModel: CalendarViewModel by viewModels {
        CalendarViewModel.factory(
            (application as MyCanlendarApplication).container.repository,
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            MyCanlendarTheme {
                MyCanlendarApp(viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshOnResume()
    }
}
