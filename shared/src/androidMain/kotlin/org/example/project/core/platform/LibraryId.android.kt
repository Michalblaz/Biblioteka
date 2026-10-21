package org.example.project.core.platform

actual fun newLibraryId(): String = java.util.UUID.randomUUID().toString()
