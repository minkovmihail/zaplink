package com.zaplink.transfer

/**
 * Merges multiple [FileRepository] sources (MediaStore media and
 * user-picked files) behind the single [FileRepository] abstraction
 * the HTTP layer consumes.
 *
 * Listing merges and re-sorts by name; opening delegates to each
 * source in order, treating [FileNotAvailableException] as "not this
 * source's id" and letting permission failures propagate.
 */
class CompositeFileRepository(
    private vararg val sources: FileRepository,
) : FileRepository {

    constructor(sources: List<FileRepository>) : this(*sources.toTypedArray())

    override suspend fun listFiles(): List<SharedFile> =
        sources.flatMap { it.listFiles() }
            .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })

    override suspend fun open(id: String): OpenedFile {
        var notAvailable: Exception? = null
        for (source in sources) {
            try {
                return source.open(id)
            } catch (e: FileNotAvailableException) {
                notAvailable = e
            }
        }
        throw notAvailable ?: FileNotAvailableException(id)
    }
}
