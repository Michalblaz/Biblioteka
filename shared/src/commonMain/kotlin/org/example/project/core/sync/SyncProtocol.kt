package org.example.project.core.sync

import kotlinx.serialization.json.*
import org.example.project.core.model.*

/**
 * Versioned, non-destructive LAN exchange. Only previously unknown book IDs are
 * imported; edits, deletes, file-backed covers and conflicted IDs are deliberately
 * NOT overwritten. Full conflict resolution follows in a later milestone.
 */
data class SyncSnapshot(
    val books: List<LibraryBook>,
    val collections: List<BookCollection>,
)

data class SyncImportResult(
    val importedBooks: Int,
    val importedCollections: Int,
    val skippedExistingBooks: Int,
    val updatedBooks: Int = 0,
    val conflictingTitles: List<String> = emptyList(),
)

private val json = Json { ignoreUnknownKeys = true }
private fun obj(vararg fields: Pair<String, JsonElement>): JsonObject = JsonObject(fields.toMap())
private fun st(v: String?): JsonElement = v?.let(::JsonPrimitive) ?: JsonNull
private fun num(v: Number?): JsonElement = v?.let(::JsonPrimitive) ?: JsonNull
private fun bool(v: Boolean) = JsonPrimitive(v)
private fun JsonObject.str(key: String) = this[key]?.jsonPrimitive?.contentOrNull
private fun JsonObject.long(key: String) = this[key]?.jsonPrimitive?.longOrNull
private fun JsonObject.int(key: String) = this[key]?.jsonPrimitive?.intOrNull
private fun JsonObject.yes(key: String) = this[key]?.jsonPrimitive?.booleanOrNull == true
private fun JsonObject.arr(key: String) = this[key] as? JsonArray ?: JsonArray(emptyList())
private fun JsonArray.objects(): List<JsonObject> = mapNotNull { it as? JsonObject }

fun encodeSyncSnapshot(snapshot: SyncSnapshot): String = obj(
    "version" to num(1),
    "collections" to JsonArray(snapshot.collections.map { c ->
        obj("id" to st(c.id), "name" to st(c.name),
            "description" to st(c.description), "createdAt" to num(c.createdAtMillis))
    }),
    "books" to JsonArray(snapshot.books.map { b ->
        obj(
            "id" to st(b.id), "title" to st(b.title),
            "authors" to JsonArray(b.authors.map(::JsonPrimitive)),
            "description" to st(b.description),
            "seriesName" to st(b.seriesName),
            "seriesOrder" to num(b.seriesOrder),
            "collectionIds" to JsonArray(b.collectionIds.map(::JsonPrimitive)),
            "primaryEditionId" to st(b.primaryEditionId),
            "tracking" to obj(
                "wishlisted" to bool(b.tracking.isWishlisted),
                "status" to st(b.tracking.readingStatus.name),
                "currentPage" to num(b.tracking.currentPage),
                "totalPages" to num(b.tracking.totalPages),
                "rating" to num(b.tracking.rating),
            ),
            "editions" to JsonArray(b.editions.map { e ->
                obj("id" to st(e.id), "isbn" to st(e.isbn13),
                    "publisher" to st(e.publisher), "year" to num(e.publicationYear),
                    "binding" to st(e.binding.name), "cover" to st(e.coverUrl),
                    "placeholder" to st(e.placeholderStyle.name))
            }),
            "copies" to JsonArray(b.copies.map { c ->
                obj("id" to st(c.id), "editionId" to st(c.editionId),
                    "ownership" to st(c.ownership.name), "location" to st(c.location),
                    "lentOut" to bool(c.lentOut))
            }),
            "loans" to JsonArray(b.loans.map { loan ->
                obj("id" to st(loan.id), "copyId" to st(loan.copyId),
                    "borrower" to st(loan.borrower), "lentAt" to num(loan.lentAtMillis),
                    "dueAt" to num(loan.dueAtMillis), "returnedAt" to num(loan.returnedAtMillis),
                    "note" to st(loan.note))
            }),
        )
    }),
).toString()

fun decodeSyncSnapshot(source: String): SyncSnapshot {
    require(source.length <= 3_000_000) { "Zbyt duży pakiet synchronizacji" }
    val root = json.parseToJsonElement(source) as? JsonObject
        ?: error("Niepoprawny format synchronizacji")
    require(root.int("version") == 1) { "Nieobsługiwana wersja protokołu" }
    val shelves = root.arr("collections").objects().map { c ->
        BookCollection(
            id = c.str("id").orEmpty(), name = c.str("name").orEmpty(),
            description = c.str("description").orEmpty(),
            createdAtMillis = c.long("createdAt") ?: 0,
        )
    }
    val books = root.arr("books").objects().map { b ->
        val tracking = b["tracking"] as? JsonObject ?: JsonObject(emptyMap())
        LibraryBook(
            id = b.str("id").orEmpty(),
            title = b.str("title").orEmpty(),
            authors = b.arr("authors").mapNotNull { it.jsonPrimitive.contentOrNull },
            description = b.str("description").orEmpty(),
            seriesName = b.str("seriesName"),
            seriesOrder = b.int("seriesOrder"),
            collectionIds = b.arr("collectionIds").mapNotNull { it.jsonPrimitive.contentOrNull }.toSet(),
            primaryEditionId = b.str("primaryEditionId"),
            tracking = BookTracking(
                isWishlisted = tracking.yes("wishlisted"),
                readingStatus = ReadingStatus.valueOf(tracking.str("status") ?: "UNREAD"),
                currentPage = tracking.int("currentPage") ?: 0,
                totalPages = tracking.int("totalPages") ?: 0,
                rating = tracking.int("rating") ?: 0,
            ),
            editions = b.arr("editions").objects().map { e ->
                BookEdition(
                    id = e.str("id").orEmpty(), isbn13 = e.str("isbn"),
                    publisher = e.str("publisher"), publicationYear = e.int("year"),
                    binding = BookBinding.valueOf(e.str("binding") ?: "UNKNOWN"),
                    coverUrl = e.str("cover"), placeholderStyle = CoverStyle.valueOf(
                        e.str("placeholder") ?: "NAVY"),
                )
            },
            copies = b.arr("copies").objects().map { c ->
                BookCopy(
                    id = c.str("id").orEmpty(), editionId = c.str("editionId").orEmpty(),
                    ownership = CopyOwnership.valueOf(c.str("ownership") ?: "OWNED"),
                    location = c.str("location"), lentOut = c.yes("lentOut"),
                )
            },
            loans = b.arr("loans").objects().map { l ->
                BookLoan(
                    id = l.str("id").orEmpty(), copyId = l.str("copyId").orEmpty(),
                    borrower = l.str("borrower").orEmpty(),
                    lentAtMillis = l.long("lentAt") ?: 0,
                    dueAtMillis = l.long("dueAt"),
                    returnedAtMillis = l.long("returnedAt"),
                    note = l.str("note").orEmpty(),
                )
            },
        )
    }
    require(books.size <= 4000 && shelves.size <= 1000) { "Za dużo danych" }
    require(books.all { it.id.isNotBlank() && it.title.isNotBlank() } &&
        shelves.all { it.id.isNotBlank() && it.name.isNotBlank() }) {
        "Niekompletny pakiet synchronizacji"
    }
    return SyncSnapshot(books, shelves)
}

fun encodeSyncReply(snapshot: SyncSnapshot, imported: SyncImportResult): String = obj(
    "snapshot" to json.parseToJsonElement(encodeSyncSnapshot(snapshot)),
    "receivedBooks" to num(imported.importedBooks),
    "receivedCollections" to num(imported.importedCollections),
    "updatedBooks" to num(imported.updatedBooks),
    "conflicts" to JsonArray(imported.conflictingTitles.map(::JsonPrimitive)),
).toString()

data class SyncReply(
    val snapshot: SyncSnapshot,
    val serverImportedBooks: Int,
    val serverImportedCollections: Int,
    val serverUpdatedBooks: Int = 0,
    val serverConflicts: List<String> = emptyList(),
)

fun decodeSyncReply(source: String): SyncReply {
    val root = json.parseToJsonElement(source) as? JsonObject ?: error("Nieprawidłowa odpowiedź")
    val nested = root["snapshot"] ?: error("Brak biblioteki w odpowiedzi")
    return SyncReply(
        snapshot = decodeSyncSnapshot(nested.toString()),
        serverImportedBooks = root.int("receivedBooks") ?: 0,
        serverImportedCollections = root.int("receivedCollections") ?: 0,
        serverUpdatedBooks = root.int("updatedBooks") ?: 0,
        serverConflicts = root.arr("conflicts").mapNotNull { it.jsonPrimitive.contentOrNull },
    )
}

/** Password is generated by the Windows host and is never sent as HTTP text. */
expect fun newLanSecret(): String
expect fun encryptLanPayload(plain: String, secret: String): String
expect fun decryptLanPayload(encoded: String, secret: String): String

interface LocalLanServer {
    val secret: String
    val addresses: List<String>
    fun start()
    fun stop()
}

expect fun createLanServer(repository: org.example.project.core.database.LibraryRepository): LocalLanServer?
expect suspend fun requestLanExchange(ip: String, secret: String, plain: String): String
