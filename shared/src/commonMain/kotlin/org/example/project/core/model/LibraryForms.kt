package org.example.project.core.model

/**
 * Dane formularza książki. Wydawnictwo i ISBN opisują wydanie główne,
 * a nie wszystkie wydania danego utworu.
 *
 * Oddzielny typ formularza zapobiega przypadkowej utracie innych wydań,
 * egzemplarzy i ich indywidualnych statusów przy edycji.
 */
data class BookFormData(
    val title: String,
    val author: String,
    val description: String = "",
    val seriesName: String = "",
    val seriesOrder: Int? = null,
    val genres: Set<String> = emptySet(),
    val tags: Set<String> = emptySet(),
    val publisher: String = "",
    val isbn: String = "",
    val publicationYear: Int? = null,
    val binding: BookBinding = BookBinding.UNKNOWN,
    val coverUrl: String? = null,
    val wishlistOnly: Boolean = false,
) {
    fun authors(): List<String> =
        author.split(";").map { it.trim() }.filter { it.isNotEmpty() }

    fun isValid(): Boolean = title.isNotBlank() && isValidIsbn(isbn)
}

data class EditionFormData(
    val publisher: String = "",
    val isbn: String = "",
    val publicationYear: Int? = null,
    val binding: BookBinding = BookBinding.UNKNOWN,
    val coverUrl: String? = null,
) {
    fun isValid(): Boolean = isValidIsbn(isbn)
}

/** Przechowujemy niezmienioną wartość ISBN (10 lub 13 znaków), bez wymuszania cyfry kontrolnej. */
fun isValidIsbn(value: String): Boolean {
    if (value.isBlank()) return true
    val stripped = value.uppercase().filterNot { it == '-' || it.isWhitespace() }
    return (stripped.length == 13 && stripped.all(Char::isDigit)) ||
        (stripped.length == 10 && stripped.take(9).all(Char::isDigit) &&
            (stripped.last().isDigit() || stripped.last() == 'X'))
}

/**
 * Strong checksum check for scanned ISBNs, kept separate from the permissive
 * legacy form validator. Old imported ISBN strings remain editable.
 */
fun hasValidIsbnChecksum(raw: String): Boolean {
    val value = raw.uppercase().filterNot { it == '-' || it.isWhitespace() }
    if (!isValidIsbn(value) || value.isBlank()) return false
    return if (value.length == 13) {
        value.mapIndexed { index, char ->
            (char - '0') * if (index % 2 == 0) 1 else 3
        }.sum() % 10 == 0
    } else {
        value.mapIndexed { index, char ->
            val digit = if (char == 'X') 10 else char - '0'
            digit * (10 - index)
        }.sum() % 11 == 0
    }
}
