package eu.kanade.tachiyomi.ui.reader.loader

import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import tachiyomi.source.local.io.CstrArchive
import java.io.FileInputStream

/**
 * Tanukiyomi-specific file
 * Reads a CSTR archive from [input], which it closes when recycled. A page split into several image strips is
 * shown as one reader page per strip, which reads seamlessly in webtoon mode and needs no stitching.
 */
internal class CstrPageLoader(private val input: FileInputStream) : PageLoader() {

    override var isLocal: Boolean = true

    override suspend fun getPages(): List<ReaderPage> {
        val archive = CstrArchive.open(input.channel)
        return archive.strips.mapIndexed { index, strip ->
            ReaderPage(index).apply {
                stream = { archive.bytes(strip).inputStream() }
                status = Page.State.Ready
            }
        }
    }

    override fun recycle() {
        super.recycle()
        input.close()
    }
}
