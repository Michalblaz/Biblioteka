package org.example.project.core.model

/**
 * Book = utwór, Edition = konkretne wydanie (może mieć inną okładkę),
 * Copy = fizyczny egzemplarz konkretnego wydania.
 *
 * Identyfikatory są stabilne i będą używane przy synchronizacji offline-first.
 */
data class LibraryBook(
    val id: String,
    val title: String,
    val authors: List<String>,
    val description: String = "",
    val seriesName: String? = null,
    val seriesOrder: Int? = null,
    val genres: Set<String> = emptySet(),
    val tags: Set<String> = emptySet(),
    val collectionIds: Set<String> = emptySet(),
    val editions: List<BookEdition> = emptyList(),
    val copies: List<BookCopy> = emptyList(),
    val primaryEditionId: String? = null,
    val tracking: BookTracking = BookTracking(),
    val loans: List<BookLoan> = emptyList(),
) {
    init {
        require(editions.map { it.id }.distinct().size == editions.size) {
            "Edition IDs must be unique within a book"
        }
        require(copies.map { it.id }.distinct().size == copies.size) {
            "Copy IDs must be unique within a book"
        }
        require(loans.all { loan -> copies.any { it.id == loan.copyId } }) {
            "Loans must refer to copies of this book"
        }
        require(copies.all { copy -> editions.any { it.id == copy.editionId } }) {
            "Every copy must reference an edition of this book"
        }
        require(primaryEditionId == null || editions.any { it.id == primaryEditionId }) {
            "Primary cover must reference an edition of this book"
        }
    }

    val primaryEdition: BookEdition?
        get() = editions.firstOrNull { it.id == primaryEditionId } ?: editions.firstOrNull()

    val activeLoans: List<BookLoan> get() = loans.filter { it.active }

    val ownedCopyCount: Int
        get() = copies.count { it.ownership == CopyOwnership.OWNED }

    fun copiesForEdition(editionId: String): Int =
        copies.count { it.editionId == editionId }

    fun withPrimaryEdition(editionId: String): LibraryBook {
        require(editions.any { it.id == editionId }) {
            "Unknown edition: " + editionId
        }
        return copy(primaryEditionId = editionId)
    }
}

data class BookEdition(
    val id: String,
    val isbn13: String? = null,
    val publisher: String? = null,
    val publicationYear: Int? = null,
    val binding: BookBinding = BookBinding.UNKNOWN,
    val coverUrl: String? = null,
    // Kolor zastępczy wyłącznie do prezentacji, zanim dodamy prawdziwe zdjęcia okładek.
    val placeholderStyle: CoverStyle = CoverStyle.NAVY,
)

data class BookCopy(
    val id: String,
    val editionId: String,
    val ownership: CopyOwnership = CopyOwnership.OWNED,
    val location: String? = null,
    val lentOut: Boolean = false,
)

enum class BookBinding { HARD, SOFT, EBOOK, UNKNOWN }
enum class CopyOwnership { OWNED, BORROWED }
enum class CoverStyle { NAVY, PLUM, MOSS, AMBER }
