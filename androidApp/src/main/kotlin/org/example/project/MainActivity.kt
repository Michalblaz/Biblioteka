package org.example.project

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import org.example.project.core.database.LibraryRepository
import org.example.project.core.database.createAndroidLibraryRepository

class MainActivity : ComponentActivity() {
    private val repository: LibraryRepository by lazy { createAndroidLibraryRepository(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            App(repository)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        repository.close()
    }
}
