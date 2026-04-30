package com.paulcoding.kjs.engine

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals

class HtmlTest {

    @Test
    fun testHtmlBodyText() {
        val mockEngine = MockEngine { _ ->
            respond(
                content = "<html><body>Hello World</body></html>",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "text/html")
            )
        }

        val engine = createJsEngineWithMock(mockEngine)
        try {
            val result: String? = engine.evaluate(
                "fetch('https://example.com').html().body().text()"
            )
            assertEquals("Hello World", result)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testAbsUrlResolvesRelativeHref() {
        val mockEngine = MockEngine { _ ->
            respond(
                content = """
                    <html>
                        <body>
                            <a href="/about">About</a>
                            <a href="https://other.com/contact">Contact</a>
                        </body>
                    </html>
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "text/html")
            )
        }

        val engine = createJsEngineWithMock(mockEngine)
        try {
            engine.evaluateRaw(
                """
                var doc = fetch('https://example.com/page').html();
                var links = doc.select('a');
                """.trimIndent()
            )

            // Relative href should be resolved against the fetch base URL
            val relativeAbsUrl: String = engine.evaluate("links.get(0).absUrl('href')")
            // Already-absolute href should be returned as-is
            val absoluteAbsUrl: String = engine.evaluate("links.get(1).absUrl('href')")

            assertEquals("https://example.com/about", relativeAbsUrl)
            assertEquals("https://other.com/contact", absoluteAbsUrl)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testAbsUrlResolvesRelativeSrc() {
        val mockEngine = MockEngine { _ ->
            respond(
                content = """
                    <html>
                        <body>
                            <img src="/images/logo.png" alt="Logo">
                            <img src="banner.jpg" alt="Banner">
                        </body>
                    </html>
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "text/html")
            )
        }

        val engine = createJsEngineWithMock(mockEngine)
        try {
            engine.evaluateRaw(
                """
                var doc = fetch('https://example.com/page/').html();
                var images = doc.select('img');
                """.trimIndent()
            )

            val rootRelativeSrc: String = engine.evaluate("images.get(0).absUrl('src')")
            val relativeFileSrc: String = engine.evaluate("images.get(1).absUrl('src')")

            assertEquals("https://example.com/images/logo.png", rootRelativeSrc)
            assertEquals("https://example.com/page/banner.jpg", relativeFileSrc)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testAbsUrlReturnsEmptyForMissingAttribute() {
        val mockEngine = MockEngine { _ ->
            respond(
                content = "<html><body><p>No links here</p></body></html>",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "text/html")
            )
        }

        val engine = createJsEngineWithMock(mockEngine)
        try {
            engine.evaluateRaw(
                """
                var doc = fetch('https://example.com').html();
                var para = doc.select('p').get(0);
                """.trimIndent()
            )

            // absUrl on a non-existent attribute should return an empty string
            val result: String = engine.evaluate("para.absUrl('href')")
            assertEquals("", result)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testSelectFirstOnDocument() {
        val mockEngine = MockEngine { _ ->
            respond(
                content = """
                    <html>
                        <body>
                            <p class="intro">First paragraph</p>
                            <p class="other">Second paragraph</p>
                        </body>
                    </html>
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "text/html")
            )
        }

        val engine = createJsEngineWithMock(mockEngine)
        try {
            engine.evaluateRaw(
                """
                var doc = fetch('https://example.com').html();
                var first = doc.selectFirst('p');
                """.trimIndent()
            )

            val text: String = engine.evaluate("first.text()")
            assertEquals("First paragraph", text)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testSelectFirstOnElement() {
        val mockEngine = MockEngine { _ ->
            respond(
                content = """
                    <html>
                        <body>
                            <ul id="list">
                                <li>Item A</li>
                                <li>Item B</li>
                            </ul>
                        </body>
                    </html>
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "text/html")
            )
        }

        val engine = createJsEngineWithMock(mockEngine)
        try {
            engine.evaluateRaw(
                """
                var doc = fetch('https://example.com').html();
                var ul = doc.selectFirst('ul');
                var firstItem = ul.selectFirst('li');
                """.trimIndent()
            )

            val text: String = engine.evaluate("firstItem.text()")
            assertEquals("Item A", text)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testChildrenOnElement() {
        val mockEngine = MockEngine { _ ->
            respond(
                content = """
                    <html>
                        <body>
                            <ul>
                                <li>Alpha</li>
                                <li>Beta</li>
                                <li>Gamma</li>
                            </ul>
                        </body>
                    </html>
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "text/html")
            )
        }

        val engine = createJsEngineWithMock(mockEngine)
        try {
            engine.evaluateRaw(
                """
                var doc = fetch('https://example.com').html();
                var items = doc.selectFirst('ul').children();
                """.trimIndent()
            )

            val size: Int = engine.evaluate("items.size()")
            val first: String = engine.evaluate("items.get(0).text()")
            val last: String = engine.evaluate("items.get(2).text()")

            assertEquals(3, size)
            assertEquals("Alpha", first)
            assertEquals("Gamma", last)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testFirstOnElements() {

        val engine = createJsEngineWithMock(
            """
            <html>
                <body>
                    <ul>
                        <li>Alpha</li>
                        <li>Beta</li>
                        <li>Gamma</li>
                    </ul>
                </body>
            </html>
        """.trimIndent()
        )
        try {
            val first = engine.evaluateRaw(
                """
                var doc = fetch('https://example.com').html();
                doc.select('li').first().text();
                """.trimIndent()
            )

            assertEquals("Alpha", first)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testLastOnElements() {

        val engine = createJsEngineWithMock(
            """
            <html>
                <body>
                    <ul>
                        <li>Alpha</li>
                        <li>Beta</li>
                        <li>Gamma</li>
                    </ul>
                </body>
            </html>
        """.trimIndent()
        )
        try {
            val last = engine.evaluateRaw(
                """
                var doc = fetch('https://example.com').html();
                doc.select('li').last().text();
                """.trimIndent()
            )

            assertEquals("Gamma", last)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testSelectOnElementsUsesFirstChild() {
        val mockEngine = MockEngine { _ ->
            respond(
                content = """
                    <html>
                        <body>
                            <div class="container">
                                <a href="/one">Link One</a>
                                <a href="/two">Link Two</a>
                            </div>
                        </body>
                    </html>
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "text/html")
            )
        }

        val engine = createJsEngineWithMock(mockEngine)
        try {
            engine.evaluateRaw(
                """
                var doc = fetch('https://example.com').html();
                var links = doc.select('div').select('a');
                """.trimIndent()
            )

            val size: Int = engine.evaluate("links.size()")
            val firstText: String = engine.evaluate("links.get(0).text()")
            val secondText: String = engine.evaluate("links.get(1).text()")

            assertEquals(2, size)
            assertEquals("Link One", firstText)
            assertEquals("Link Two", secondText)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testTextOnElements() {
        val mockEngine = MockEngine { _ ->
            respond(
                content = "<html><body><h1>Title</h1><p>Paragraph</p></body></html>",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "text/html")
            )
        }

        val engine = createJsEngineWithMock(mockEngine)
        try {
            // Only one <h1> match, so first-element and all-elements produce the same result
            val result: String = engine.evaluate(
                "fetch('https://example.com').html().select('h1').text()"
            )
            assertEquals("Title", result)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testHtmlOnElements() {
        val engine = createJsEngineWithMock(
            """
                <html>
                    <body>
                        <ul>
                            <li>Apple</li>
                        </ul>
                    </body>
                </html>
        """.trimIndent()
        )
        try {
            // Only one <ul> match, so first-element and all-elements produce the same result
            val result: String = engine.evaluate(
                "fetch('https://example.com').html().select('ul').html()"
            )
            assertEquals("<li>Apple</li>", result)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testOuterHtmlOnElements() {
        val engine = createJsEngineWithMock(
            """
            <html><body><h1>Title</h1><p>Paragraph</p></body></html>
        """.trimIndent()
        )
        try {
            val result: String = engine.evaluate(
                "fetch('https://example.com').html().selectFirst('p').outerHtml()"
            )
            assertEquals("<p>Paragraph</p>", result)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testAttrOnElements() {
        val mockEngine = MockEngine { _ ->
            respond(
                content = """<html><body><a href="/first">A</a><a href="/second">B</a></body></html>""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "text/html")
            )
        }

        val engine = createJsEngineWithMock(mockEngine)
        try {
            val result: String = engine.evaluate(
                "fetch('https://example.com').html().select('a').attr('href')"
            )
            assertEquals("/first", result)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testAdjacentSiblingSelector() {
        val engine = createJsEngineWithMock(
            """
            <html>
              <body>
                <ul class="pagination">
                  <li class="active"><a href="/1">1</a></li>
                  <li><a href="/2">2</a></li>
                  <li><a href="/3">3</a></li>
                </ul>
              </body>
            </html>
            """.trimIndent()
        )
        try {
            // Adjacent sibling selector (+) should select the <li> immediately after the active one
            val result: String = engine.evaluate(
                """
                fetch('https://example.com').html()
                    .select(".pagination")
                    .select("li.active + li")
                    .select("a")
                    .attr("href")
                """.trimIndent()
            )
            assertEquals("/2", result)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testForEachOnElements() {
        val mockEngine = MockEngine { _ ->
            respond(
                content = """
                    <html>
                        <body>
                            <ul>
                                <li>Apple</li>
                                <li>Banana</li>
                                <li>Cherry</li>
                            </ul>
                        </body>
                    </html>
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "text/html")
            )
        }

        val engine = createJsEngineWithMock(mockEngine)
        try {
            engine.evaluateRaw(
                """
                var doc = fetch('https://example.com').html();
                var texts = [];
                doc.select('li').forEach(item => {
                    texts.push(item.text());
                });
                """.trimIndent()
            )

            val size: Int = engine.evaluate("texts.length")
            val first: String = engine.evaluate("texts[0]")
            val last: String = engine.evaluate("texts[2]")

            assertEquals(3, size)
            assertEquals("Apple", first)
            assertEquals("Cherry", last)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testRemoveElement() {
        val mockEngine = MockEngine { _ ->
            respond(
                content = """
                    <html>
                        <body>
                            <ul>
                                <li>Alpha</li>
                                <li>Beta</li>
                            </ul>
                        </body>
                    </html>
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "text/html")
            )
        }

        val engine = createJsEngineWithMock(mockEngine)
        try {
            engine.evaluateRaw(
                """
                var doc = fetch('https://example.com').html();
                doc.selectFirst('li').remove();
                var items = doc.select('li');
                """.trimIndent()
            )

            val size: Int = engine.evaluate("items.size()")
            val firstText: String = engine.evaluate("items.get(0).text()")

            assertEquals(1, size)
            assertEquals("Beta", firstText)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testNextElementSibling() {
        val mockEngine = MockEngine { _ ->
            respond(
                content = """
                    <html>
                        <body>
                            <ul>
                                <li>Alpha</li>
                                <li>Beta</li>
                            </ul>
                        </body>
                    </html>
                """.trimIndent(),
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "text/html")
            )
        }

        val engine = createJsEngineWithMock(mockEngine)
        try {
            val result: String = engine.evaluate(
                "fetch('https://example.com').html().selectFirst('li').nextElementSibling().text()"
            )

            assertEquals("Beta", result)
        } finally {
            engine.close()
        }
    }

    private fun createJsEngineWithMock(mockEngine: MockEngine): JsEngine {
        val ktorClient = HttpClient(mockEngine)
        return createJsEngine(ktorClient)
    }

    private fun createJsEngineWithMock(html: String): JsEngine {
        val ktorClient = HttpClient(
            MockEngine { _ ->
                respond(
                    content = html,
                    status = HttpStatusCode.OK,
                    headers = headersOf(HttpHeaders.ContentType, "text/html")
                )
            }
        )
        return createJsEngine(ktorClient)
    }
}
