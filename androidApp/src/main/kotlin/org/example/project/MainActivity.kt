package org.example.project

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.remember
import org.example.project.core.database.AndroidDatabaseDriverFactory
import org.example.project.core.database.createBookRepository

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            val repository = remember {
                createBookRepository(AndroidDatabaseDriverFactory(applicationContext))
            }
            App(repository)
        }
    }
}
