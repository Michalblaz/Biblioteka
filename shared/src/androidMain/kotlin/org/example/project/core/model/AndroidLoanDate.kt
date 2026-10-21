package org.example.project.core.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

actual fun formatLoanDate(timestampMillis: Long): String =
    SimpleDateFormat("dd.MM.yyyy", Locale("pl", "PL")).format(Date(timestampMillis))
