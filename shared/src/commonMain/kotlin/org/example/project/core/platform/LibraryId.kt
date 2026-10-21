package org.example.project.core.platform

/** UUID on both JVM and Android. IDs are safe to persist and sync later. */
expect fun newLibraryId(): String
