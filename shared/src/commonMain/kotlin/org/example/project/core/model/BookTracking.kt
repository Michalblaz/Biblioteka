package org.example.project.core.model

/** Reading progress is attached to a work, not to a specific cover or edition. */
enum class ReadingStatus {
    UNREAD,
    READING,
    FINISHED,
    ABANDONED,
}

data class BookTracking(
    val isWishlisted: Boolean = false,
    val readingStatus: ReadingStatus = ReadingStatus.UNREAD,
    val currentPage: Int = 0,
    val totalPages: Int = 0,
    /** 0 = without rating, 1..5 = stars. */
    val rating: Int = 0,
) {
    init {
        require(currentPage >= 0) { "Page cannot be negative" }
        require(totalPages >= 0) { "Total pages cannot be negative" }
        require(totalPages == 0 || currentPage <= totalPages) {
            "Current page cannot exceed total pages"
        }
        require(rating in 0..5) { "Rating must be between 0 and 5" }
    }

    val progressPercent: Int?
        get() = if (totalPages == 0) null else currentPage * 100 / totalPages
}
