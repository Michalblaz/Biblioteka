package org.example.project.core.model

/**
 * Each row describes one lending cycle of one physical copy.
 * A returned loan remains in history, and the same copy may be loaned again.
 */
data class BookLoan(
    val id: String,
    val copyId: String,
    val borrower: String,
    val lentAtMillis: Long,
    val dueAtMillis: Long? = null,
    val returnedAtMillis: Long? = null,
    val note: String = "",
) {
    val active: Boolean get() = returnedAtMillis == null
    fun overdue(nowMillis: Long): Boolean =
        active && dueAtMillis != null && dueAtMillis < nowMillis
}
