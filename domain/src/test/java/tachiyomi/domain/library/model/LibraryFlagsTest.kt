package tachiyomi.domain.library.model

import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.parallel.Execution
import org.junit.jupiter.api.parallel.ExecutionMode

@Execution(ExecutionMode.CONCURRENT)
class LibraryFlagsTest {

    @Test
    fun `Check the amount of flags`() {
        LibraryDisplayMode.values.size shouldBe /* TNK --> */ 5 /* TNK <-- */
        /* SY --> */LibrarySort.types.size shouldBe /* TNK --> */ 13 /* TNK <-- *//* SY <-- */
        LibrarySort.directions.size shouldBe 2
    }

    // TNK -->
    @Test
    fun `Download count sort round-trips through its flag and its serialized form`() {
        val sort = LibrarySort(LibrarySort.Type.DownloadCount, LibrarySort.Direction.Descending)

        sort.flag shouldBe 0b00111000
        LibrarySort.valueOf(sort.flag) shouldBe sort
        LibrarySort.Serializer.serialize(sort) shouldBe "DOWNLOAD_COUNT,DESCENDING"
        LibrarySort.Serializer.deserialize("DOWNLOAD_COUNT,DESCENDING") shouldBe sort
    }

    @Test
    fun `Manual sort round-trips through its flag and its serialized form`() {
        val sort = LibrarySort(LibrarySort.Type.Manual, LibrarySort.Direction.Ascending)

        LibrarySort.valueOf(sort.flag) shouldBe sort
        LibrarySort.Serializer.deserialize(LibrarySort.Serializer.serialize(sort)) shouldBe sort
    }

    @Test
    fun `Unknown sort values fall back to the default type`() {
        LibrarySort.valueOf(0b00101000).type shouldBe LibrarySort.default.type
        LibrarySort.Serializer.deserialize("NOT_A_SORT,ASCENDING").type shouldBe LibrarySort.default.type
    }
    // TNK <--

    @Test
    fun `Test Flag plus operator (LibrarySort)`() {
        val current = LibrarySort(LibrarySort.Type.LastRead, LibrarySort.Direction.Ascending)
        val new = LibrarySort(LibrarySort.Type.DateAdded, LibrarySort.Direction.Ascending)
        val flag = current + new

        flag shouldBe 0b01011100
    }

    @Test
    fun `Test Flag plus operator`() {
        val sort = LibrarySort(LibrarySort.Type.DateAdded, LibrarySort.Direction.Ascending)

        sort.flag shouldBe 0b01011100
    }

    @Test
    fun `Test Flag plus operator with old flag as base`() {
        val currentSort = LibrarySort(
            LibrarySort.Type.UnreadCount,
            LibrarySort.Direction.Descending,
        )
        currentSort.flag shouldBe 0b00001100

        val sort = LibrarySort(LibrarySort.Type.DateAdded, LibrarySort.Direction.Ascending)
        val flag = currentSort.flag + sort

        flag shouldBe 0b01011100
        flag shouldNotBe currentSort.flag
    }

    @Test
    fun `Test default flags`() {
        val sort = LibrarySort.default
        val flag = sort.type + sort.direction

        flag shouldBe 0b01000000
    }
}
