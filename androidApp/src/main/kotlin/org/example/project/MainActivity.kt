package org.example.project

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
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
        if (isFinishing) repository.close()
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    // Podgląd Compose nie tworzy rzeczywistej bazy — używaj podglądu z repozytorium demonstracyjnym.
}