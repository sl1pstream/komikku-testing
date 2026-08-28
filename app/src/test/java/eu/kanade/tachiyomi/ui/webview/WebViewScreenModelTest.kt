package eu.kanade.tachiyomi.ui.webview

import eu.kanade.tachiyomi.source.online.HttpSource
import io.kotest.matchers.maps.shouldBeEmpty
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.seconds

class WebViewScreenModelTest {

    @Test
    fun `a source whose headers throw an Error opens the page without them`() = runBlocking<Unit> {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        try {
            // Like an extension calling TODO() in headersBuilder()
            val source = mockk<HttpSource> { every { headers } throws NotImplementedError("headers") }

            val model = WebViewScreenModel(
                sourceId = SOURCE_ID,
                sourceManager = mockk { coEvery { get(SOURCE_ID) } returns source },
                network = mockk(),
            )

            withTimeout(10.seconds) { model.headers.filterNotNull().first() }.shouldBeEmpty()
        } finally {
            Dispatchers.resetMain()
        }
    }

    private companion object {
        const val SOURCE_ID = 1L
    }
}
