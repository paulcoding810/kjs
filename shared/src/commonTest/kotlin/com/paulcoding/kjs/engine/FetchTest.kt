package com.paulcoding.kjs.engine

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.content.TextContent
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.serialization.Serializable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class FetchTest {

    @Test
    fun testFetchJsonResponse() {
        val mockEngine = MockEngine { request ->
            respond(
                content = """{"name":"KJS","version":"1.0"}""",
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }

        val engine = createJsEngineWithMock(mockEngine)
        try {
            engine.evaluateRaw(
                """
                var response = fetch('https://api.example.com/data');
                var data = response.json();
            """
            )
            val name: String? = engine.evaluate("data.name")
            assertEquals("KJS", name)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testFetchWithMethodAndHeaders() {
        val mockEngine = MockEngine { request ->
            assertEquals(HttpMethod.Post, request.method)
            assertTrue(request.headers.contains("Authorization"))
            assertEquals("{\"key\":\"value\"}", (request.body as TextContent).text)

            respond(
                content = """{"success":true}""",
                status = HttpStatusCode.OK
            )
        }

        val engine = createJsEngineWithMock(mockEngine)
        try {
            engine.evaluateRaw(
                """
                fetch('https://api.example.com/post', {
                    method: 'POST',
                    headers: {
                        'Authorization': 'Bearer token123',
                        'Content-Type': 'application/json'
                    },
                    data: {"key":"value"}
                }).body;
            """
            )
        } finally {
            engine.close()
        }
    }

    @Test
    fun testFetchGetWithDataAsQueryParams() {
        val mockEngine = MockEngine { request ->
            assertEquals(HttpMethod.Get, request.method)
            assertEquals("value1", request.url.parameters["key1"])
            assertEquals("1", request.url.parameters["key2"])

            respond(
                content = """{"success":true}""",
                status = HttpStatusCode.OK
            )
        }

        val engine = createJsEngineWithMock(mockEngine)
        try {
            engine.evaluateRaw(
                """
                fetch('https://api.example.com/search', {
                    method: 'GET',
                    data: { key1: 'value1', key2: 1 }
                });
                """
            )
        } finally {
            engine.close()
        }
    }

    @Test
    fun testFetchErrorResponse() {
        val mockEngine = MockEngine { request ->
            respond(
                content = "Not Found",
                status = HttpStatusCode.NotFound
            )
        }

        val engine = createJsEngineWithMock(mockEngine)
        try {
            val result: Int = engine.evaluate("fetch('https://example.com/notfound').status")
            assertEquals(404, result)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testFetchMozillaJavascriptConsString() {
        val mockEngine = MockEngine { request ->
            respond(
                content = "Not Found",
                status = HttpStatusCode.NotFound
            )
        }
        val engine = createJsEngineWithMock(mockEngine)
        try {
            val result = engine.evaluateRaw(
                """
                 let BASE_URL = "https://example.com";
                 let url = BASE_URL + "/notfound";
                 let res = fetch(url)
                 res
             """.trimIndent()
            )
            assertNotNull(result)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testFetchInvalidUrl() {
        val engine = createJsEngine()
        try {
            engine.evaluateRaw("fetch('')")
        } catch (e: Exception) {
            assertTrue(e is JsException)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testFetchJsonPlaceholderTodoAsDataClass() {
        val jsonPlaceholderResponse = """
            {"userId":1,"id":1,"title":"delectus aut autem","completed":false}
        """.trimIndent()

        val mockEngine = MockEngine { request ->
            assertEquals("https://jsonplaceholder.typicode.com/todos/1", request.url.toString())
            respond(
                content = jsonPlaceholderResponse,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }

        val engine = createJsEngineWithMock(mockEngine)
        try {
            engine.evaluateRaw(
                """
                var response = fetch('https://jsonplaceholder.typicode.com/todos/1');
                var data = response.json();
            """.trimIndent()
            )

            val userId: Int = engine.evaluate("data.userId")
            val id: Int = engine.evaluate("data.id")
            val title: String = engine.evaluate("data.title")
            val completed: Boolean = engine.evaluate("data.completed")

            val todo = Todo(
                userId = userId,
                id = id,
                title = title,
                completed = completed,
            )

            assertEquals(1, todo.userId)
            assertEquals(1, todo.id)
            assertEquals("delectus aut autem", todo.title)
            assertFalse(todo.completed)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testFetchJsonPlaceholderTodoRawBodyDeserialization() {
        val jsonPlaceholderResponse = """
            {"userId":1,"id":1,"title":"delectus aut autem","completed":false}
        """.trimIndent()

        val mockEngine = MockEngine { request ->
            respond(
                content = jsonPlaceholderResponse,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }

        val engine = createJsEngineWithMock(mockEngine)
        try {
            val todo: Todo = engine.evaluate(
                "fetch('https://jsonplaceholder.typicode.com/todos/1').text()"
            )

            assertEquals(1, todo.userId)
            assertEquals(1, todo.id)
            assertEquals("delectus aut autem", todo.title)
            assertFalse(todo.completed)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testFetchJsonPlaceholderTodoFromJsonAsDataClass() {
        val jsonPlaceholderResponse = """
            {"userId":1,"id":1,"title":"delectus aut autem","completed":false}
        """.trimIndent()

        val mockEngine = MockEngine { request ->
            respond(
                content = jsonPlaceholderResponse,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }

        val engine = createJsEngineWithMock(mockEngine)
        try {
            engine.evaluateRaw(
                """
                var response = fetch('https://jsonplaceholder.typicode.com/todos/1');
                var data = response.json();
            """.trimIndent()
            )

            val todo: Todo = engine.evaluate("data")

            assertEquals(1, todo.userId)
            assertEquals(1, todo.id)
            assertEquals("delectus aut autem", todo.title)
            assertFalse(todo.completed)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testFetchJsonPlaceholderTodosAsListOfDataClasses() {
        val jsonPlaceholderResponse = """
            [
                {"userId":1,"id":1,"title":"todo one","completed":false},
                {"userId":1,"id":2,"title":"todo two","completed":true}
            ]
        """.trimIndent()

        val mockEngine = MockEngine { request ->
            respond(
                content = jsonPlaceholderResponse,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }

        val engine = createJsEngineWithMock(mockEngine)
        try {
            engine.evaluateRaw(
                """
                var response = fetch('https://jsonplaceholder.typicode.com/todos');
                var data = response.json();
            """.trimIndent()
            )

            val todos: List<Todo> = engine.evaluate("data")

            assertEquals(2, todos.size)
            assertEquals(1, todos[0].id)
            assertEquals("todo one", todos[0].title)
            assertFalse(todos[0].completed)
            assertEquals(2, todos[1].id)
            assertEquals("todo two", todos[1].title)
            assertTrue(todos[1].completed)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testFetchJsonPlaceholderUsersAsListOfDataClasses() {
        val jsonPlaceholderResponse = """
            [
                {
                    "id": 1,
                    "name": "Leanne Graham",
                    "username": "Bret",
                    "email": "Sincere@april.biz",
                    "address": {
                        "street": "Kulas Light",
                        "suite": "Apt. 556",
                        "city": "Gwenborough",
                        "zipcode": "92998-3874",
                        "geo": {
                            "lat": "-37.3159",
                            "lng": "81.1496"
                        }
                    },
                    "phone": "1-770-736-8031 x56442",
                    "website": "hildegard.org",
                    "company": {
                        "name": "Romaguera-Crona",
                        "catchPhrase": "Multi-layered client-server neural-net",
                        "bs": "harness real-time e-markets"
                    }
                },
                {
                    "id": 2,
                    "name": "Ervin Howell",
                    "username": "Antonette",
                    "email": "Shanna@melissa.tv",
                    "address": {
                        "street": "Victor Plains",
                        "suite": "Suite 879",
                        "city": "Wisokyburgh",
                        "zipcode": "90566-7771",
                        "geo": {
                            "lat": "-43.9509",
                            "lng": "-34.4618"
                        }
                    },
                    "phone": "010-692-6593 x09125",
                    "website": "anastasia.net",
                    "company": {
                        "name": "Deckow-Crist",
                        "catchPhrase": "Proactive didactic contingency",
                        "bs": "synergize scalable supply-chains"
                    }
                }
            ]
        """.trimIndent()

        val mockEngine = MockEngine { request ->
            assertEquals("https://jsonplaceholder.typicode.com/users", request.url.toString())
            respond(
                content = jsonPlaceholderResponse,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }

        val engine = createJsEngineWithMock(mockEngine)
        try {
            engine.evaluateRaw(
                """
                var response = fetch('https://jsonplaceholder.typicode.com/users');
                var data = response.json();
            """.trimIndent()
            )

            val users: List<User> = engine.evaluate("data")

            assertEquals(2, users.size)

            val firstUser = users[0]
            assertEquals(1, firstUser.id)
            assertEquals("Leanne Graham", firstUser.name)
            assertEquals("Bret", firstUser.username)
            assertEquals("Sincere@april.biz", firstUser.email)
            assertEquals("Kulas Light", firstUser.address.street)
            assertEquals("Apt. 556", firstUser.address.suite)
            assertEquals("Gwenborough", firstUser.address.city)
            assertEquals("92998-3874", firstUser.address.zipcode)
            assertEquals("-37.3159", firstUser.address.geo.lat)
            assertEquals("81.1496", firstUser.address.geo.lng)
            assertEquals("1-770-736-8031 x56442", firstUser.phone)
            assertEquals("hildegard.org", firstUser.website)
            assertEquals("Romaguera-Crona", firstUser.company.name)
            assertEquals("Multi-layered client-server neural-net", firstUser.company.catchPhrase)
            assertEquals("harness real-time e-markets", firstUser.company.bs)

            val secondUser = users[1]
            assertEquals(2, secondUser.id)
            assertEquals("Ervin Howell", secondUser.name)
            assertEquals("Antonette", secondUser.username)
            assertEquals("Shanna@melissa.tv", secondUser.email)
            assertEquals("Victor Plains", secondUser.address.street)
            assertEquals("Deckow-Crist", secondUser.company.name)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testFetchJsonPlaceholderUserRawBodyDeserialization() {
        val jsonPlaceholderResponse = """
            {
                "id": 1,
                "name": "Leanne Graham",
                "username": "Bret",
                "email": "Sincere@april.biz",
                "address": {
                    "street": "Kulas Light",
                    "suite": "Apt. 556",
                    "city": "Gwenborough",
                    "zipcode": "92998-3874",
                    "geo": {
                        "lat": "-37.3159",
                        "lng": "81.1496"
                    }
                },
                "phone": "1-770-736-8031 x56442",
                "website": "hildegard.org",
                "company": {
                    "name": "Romaguera-Crona",
                    "catchPhrase": "Multi-layered client-server neural-net",
                    "bs": "harness real-time e-markets"
                }
            }
        """.trimIndent()

        val mockEngine = MockEngine { request ->
            respond(
                content = jsonPlaceholderResponse,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }

        val engine = createJsEngineWithMock(mockEngine)
        try {
            val user: User = engine.evaluate(
                "fetch('https://jsonplaceholder.typicode.com/users/1').text()"
            )

            assertEquals(1, user.id)
            assertEquals("Leanne Graham", user.name)
            assertEquals("Bret", user.username)
            assertEquals("Sincere@april.biz", user.email)
            assertEquals("Kulas Light", user.address.street)
            assertEquals("Apt. 556", user.address.suite)
            assertEquals("Gwenborough", user.address.city)
            assertEquals("92998-3874", user.address.zipcode)
            assertEquals("-37.3159", user.address.geo.lat)
            assertEquals("81.1496", user.address.geo.lng)
            assertEquals("1-770-736-8031 x56442", user.phone)
            assertEquals("hildegard.org", user.website)
            assertEquals("Romaguera-Crona", user.company.name)
            assertEquals("Multi-layered client-server neural-net", user.company.catchPhrase)
            assertEquals("harness real-time e-markets", user.company.bs)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testFetchJsonPlaceholderUserFromJsonAsDataClass() {
        val jsonPlaceholderResponse = """
            {
                "id": 1,
                "name": "Leanne Graham",
                "username": "Bret",
                "email": "Sincere@april.biz",
                "address": {
                    "street": "Kulas Light",
                    "suite": "Apt. 556",
                    "city": "Gwenborough",
                    "zipcode": "92998-3874",
                    "geo": {
                        "lat": "-37.3159",
                        "lng": "81.1496"
                    }
                },
                "phone": "1-770-736-8031 x56442",
                "website": "hildegard.org",
                "company": {
                    "name": "Romaguera-Crona",
                    "catchPhrase": "Multi-layered client-server neural-net",
                    "bs": "harness real-time e-markets"
                }
            }
        """.trimIndent()

        val mockEngine = MockEngine { request ->
            respond(
                content = jsonPlaceholderResponse,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }

        val engine = createJsEngineWithMock(mockEngine)
        try {
            engine.evaluateRaw(
                """
                var response = fetch('https://jsonplaceholder.typicode.com/users/1');
                var data = response.json();
            """.trimIndent()
            )

            val user: User = engine.evaluate("data")

            assertEquals(1, user.id)
            assertEquals("Leanne Graham", user.name)
            assertEquals("Bret", user.username)
            assertEquals("Sincere@april.biz", user.email)
            assertEquals("Kulas Light", user.address.street)
            assertEquals("Apt. 556", user.address.suite)
            assertEquals("Gwenborough", user.address.city)
            assertEquals("92998-3874", user.address.zipcode)
            assertEquals("-37.3159", user.address.geo.lat)
            assertEquals("81.1496", user.address.geo.lng)
            assertEquals("1-770-736-8031 x56442", user.phone)
            assertEquals("hildegard.org", user.website)
            assertEquals("Romaguera-Crona", user.company.name)
            assertEquals("Multi-layered client-server neural-net", user.company.catchPhrase)
            assertEquals("harness real-time e-markets", user.company.bs)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testFetchPageResultFromJson() {
        val jsonResponse = """
            {
                "data": [
                    {"name": "Clean Code", "description": "A handbook of agile software craftsmanship"},
                    {"name": "The Pragmatic Programmer", "description": "Your journey to mastery"}
                ],
                "next": "https://api.example.com/books?page=2"
            }
        """.trimIndent()

        val mockEngine = MockEngine { request ->
            assertEquals("https://api.example.com/books", request.url.toString())
            respond(
                content = jsonResponse,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }

        val engine = createJsEngineWithMock(mockEngine)
        try {
            engine.evaluateRaw(
                """
                var response = fetch('https://api.example.com/books');
                var page = response.json();
                """.trimIndent()
            )

            val pageResult: PageResult = engine.evaluate("page")

            assertEquals(2, pageResult.data.size)
            assertEquals("Clean Code", pageResult.data[0].name)
            assertEquals("A handbook of agile software craftsmanship", pageResult.data[0].description)
            assertEquals("The Pragmatic Programmer", pageResult.data[1].name)
            assertEquals("Your journey to mastery", pageResult.data[1].description)
            assertEquals("https://api.example.com/books?page=2", pageResult.next)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testFetchPageResultRawBodyDeserialization() {
        val jsonResponse = """
            {
                "data": [
                    {"name": "Clean Code", "description": "A handbook of agile software craftsmanship"},
                    {"name": "The Pragmatic Programmer", "description": "Your journey to mastery"}
                ],
                "next": "https://api.example.com/books?page=2"
            }
        """.trimIndent()

        val mockEngine = MockEngine { request ->
            respond(
                content = jsonResponse,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }

        val engine = createJsEngineWithMock(mockEngine)
        try {
            val pageResult: PageResult = engine.evaluate(
                "fetch('https://api.example.com/books').text()"
            )

            assertEquals(2, pageResult.data.size)
            assertEquals("Clean Code", pageResult.data[0].name)
            assertEquals("The Pragmatic Programmer", pageResult.data[1].name)
            assertEquals("https://api.example.com/books?page=2", pageResult.next)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testFetchPageResultFieldsViaJs() {
        val jsonResponse = """
            {
                "data": [
                    {"name": "Kotlin in Action", "description": "A comprehensive guide to Kotlin"},
                    {"name": "Effective Java", "description": "Best practices for Java platform"}
                ],
                "next": "https://api.example.com/books?page=3"
            }
        """.trimIndent()

        val mockEngine = MockEngine { request ->
            respond(
                content = jsonResponse,
                status = HttpStatusCode.OK,
                headers = headersOf(HttpHeaders.ContentType, "application/json")
            )
        }

        val engine = createJsEngineWithMock(mockEngine)
        try {
            engine.evaluateRaw(
                """
                var response = fetch('https://api.example.com/books');
                var page = response.json();
                """.trimIndent()
            )

            val nextUrl: String = engine.evaluate("page.next")
            val firstBookName: String = engine.evaluate("page.data[0].name")
            val secondBookName: String = engine.evaluate("page.data[1].name")
            val dataLength: Int = engine.evaluate("page.data.length")

            assertEquals("https://api.example.com/books?page=3", nextUrl)
            assertEquals("Kotlin in Action", firstBookName)
            assertEquals("Effective Java", secondBookName)
            assertEquals(2, dataLength)
        } finally {
            engine.close()
        }
    }

    private fun createJsEngineWithMock(mockEngine: MockEngine): JsEngine {
        val ktorClient = HttpClient(mockEngine)
        return createJsEngine(ktorClient)
    }
}

@Serializable
private data class Todo(
    val userId: Int,
    val id: Int,
    val title: String,
    val completed: Boolean
)

@Serializable
private data class Geo(
    val lat: String,
    val lng: String
)

@Serializable
private data class Address(
    val street: String,
    val suite: String,
    val city: String,
    val zipcode: String,
    val geo: Geo
)

@Serializable
private data class Company(
    val name: String,
    val catchPhrase: String,
    val bs: String
)

@Serializable
private data class User(
    val id: Int,
    val name: String,
    val username: String,
    val email: String,
    val address: Address,
    val phone: String,
    val website: String,
    val company: Company
)


@Serializable
data class Book(
    val name: String,
    val description: String,
)

@Serializable
data class PageResult(
    val data: List<Book>,
    val next: String,
)