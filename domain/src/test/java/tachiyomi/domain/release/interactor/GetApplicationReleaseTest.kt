package tachiyomi.domain.release.interactor

import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tachiyomi.domain.release.model.Release
import tachiyomi.domain.release.service.ReleaseService

class GetApplicationReleaseTest {

    private lateinit var getApplicationRelease: GetApplicationRelease
    private lateinit var releaseService: ReleaseService

    @BeforeEach
    fun beforeEach() {
        releaseService = mockk()

        getApplicationRelease = GetApplicationRelease(releaseService)
    }

    // SY -->
    @Test
    fun `When has update but is preview expect new update`() = runTest {
        val release = Release(
            "200",
            "info",
            "http://example.com/release_link",
            listOf("http://example.com/assets"),
        )

        coEvery { releaseService.latest(any()) } returns release

        val result = getApplicationRelease.await(
            GetApplicationRelease.Arguments(
                isPreview = true,
                commitCount = 1000,
                versionName = "",
                repository = "test",
                syDebugVersion = "100",
            ),
        )

        (result as GetApplicationRelease.Result.NewUpdate).release shouldBe GetApplicationRelease.Result.NewUpdate(
            release,
        ).release
    }

    @Test
    fun `When has update expect new update`() = runTest {
        val release = Release(
            "v2.0.0",
            "info",
            "http://example.com/release_link",
            listOf("http://example.com/assets"),
        )

        coEvery { releaseService.latest(any()) } returns release

        val result = getApplicationRelease.await(
            GetApplicationRelease.Arguments(
                isPreview = false,
                commitCount = 0,
                versionName = "v1.0.0",
                syDebugVersion = "0",
                repository = "test",
            ),
        )

        (result as GetApplicationRelease.Result.NewUpdate).release shouldBe GetApplicationRelease.Result.NewUpdate(
            release,
        ).release
    }

    @Test
    fun `When has no update expect no new update`() = runTest {
        val release = Release(
            "v1.0.0",
            "info",
            "http://example.com/release_link",
            listOf("http://example.com/assets"),
        )

        coEvery { releaseService.latest(any()) } returns release

        val result = getApplicationRelease.await(
            GetApplicationRelease.Arguments(
                isPreview = false,
                commitCount = 0,
                versionName = "v2.0.0",
                syDebugVersion = "0",
                repository = "test",
            ),
        )

        result shouldBe GetApplicationRelease.Result.NoNewUpdate
    }

    @Test
    fun `When now is before three days expect no new update`() = runTest {
        val release = Release(
            "v1.0.0",
            "info",
            "http://example.com/release_link",
            listOf("http://example.com/assets"),
        )

        coEvery { releaseService.latest(any()) } returns release

        val result = getApplicationRelease.await(
            GetApplicationRelease.Arguments(
                isPreview = false,
                commitCount = 0,
                versionName = "v2.0.0",
                syDebugVersion = "0",
                repository = "test",
            ),
        )

        result shouldBe GetApplicationRelease.Result.NoNewUpdate
    }
    // SY <--

    // TNK -->
    private suspend fun checkStable(tag: String, versionName: String): GetApplicationRelease.Result {
        val release = Release(tag, "info", "http://example.com/release_link", listOf("http://example.com/assets"))
        coEvery { releaseService.latest(any()) } returns release

        return getApplicationRelease.await(
            GetApplicationRelease.Arguments(
                isPreview = false,
                commitCount = 0,
                versionName = versionName,
                syDebugVersion = "0",
                repository = "test",
            ),
        )
    }

    @Test
    fun `When a later part is higher but an earlier one lower expect no new update`() = runTest {
        checkStable(tag = "v1.12.5", versionName = "1.13.2") shouldBe GetApplicationRelease.Result.NoNewUpdate
    }

    @Test
    fun `When a part has more digits expect it to compare as a number`() = runTest {
        (checkStable(tag = "v1.10.0", versionName = "1.9.5") is GetApplicationRelease.Result.NewUpdate) shouldBe true
    }

    @Test
    fun `When versions differ only by a trailing zero expect no new update`() = runTest {
        checkStable(tag = "v1.1", versionName = "1.1.0") shouldBe GetApplicationRelease.Result.NoNewUpdate
        (checkStable(tag = "v1.1.1", versionName = "1.1") is GetApplicationRelease.Result.NewUpdate) shouldBe true
    }

    @Test
    fun `When installed is a pre-release and the matching stable ships expect new update`() = runTest {
        (checkStable(tag = "v1.1.0", versionName = "1.1.0-beta1") is GetApplicationRelease.Result.NewUpdate) shouldBe true
        (checkStable(tag = "v1.1.0-beta2", versionName = "1.1.0-beta1") is GetApplicationRelease.Result.NewUpdate) shouldBe true
        checkStable(tag = "v1.1.0-beta1", versionName = "1.1.0") shouldBe GetApplicationRelease.Result.NoNewUpdate
    }
    // TNK <--
}
