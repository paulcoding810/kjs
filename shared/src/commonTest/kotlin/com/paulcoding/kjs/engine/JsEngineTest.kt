package com.paulcoding.kjs.engine

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.measureTime

class JsEngineTest {

    @Test
    fun testEvaluate() {
        val engine = createJsEngine()
        try {
            val result: Int? = engine.evaluate("2 + 3")
            assertEquals(5, result)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testSetAndGetVariable() {
        val engine = createJsEngine()
        try {
            engine.setVariable("testVar", "hello")
            val result: String? = engine.getVariable("testVar")
            assertEquals("hello", result)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testCallFunction() {
        val engine = createJsEngine()
        try {
            engine.evaluateRaw("function add(a, b) { return a + b; }")
            val result: Int? = engine.callFunction("add", 5, 3)
            assertEquals(8, result)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testPrimitiveTypes() {
        val engine = createJsEngine()
        try {
            val stringResult: String? = engine.evaluate("'test'")
            assertTrue(stringResult is String)

            val numberResult: Int? = engine.evaluate("42")
            assertTrue(numberResult is Int)

            val boolResult: Boolean? = engine.evaluate("true")
            assertTrue(boolResult is Boolean)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testAtoBBase64Decode() {
        val engine = createJsEngine()
        try {
            val result: String? = engine.evaluate("atob('SGVsbG8gV29ybGQ=')")
            assertEquals("Hello World", result)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testAtoBInvalidBase64() {
        val engine = createJsEngine()
        try {
            val result: String? = engine.evaluate("atob('invalid!!!')")
            assertNull(result)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testAtoBEmptyString() {
        val engine = createJsEngine()
        try {
            val result: String? = engine.evaluate("atob('')")
            assertNull(result)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testFetchFunctionExists() {
        val engine = createJsEngine()
        try {
            val result: String? = engine.evaluate("typeof fetch")
            assertEquals("function", result)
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
    fun testConsoleLogExists() {
        val engine = createJsEngine()
        try {
            val result: String? = engine.evaluate("typeof console.log")
            assertEquals("function", result)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testConsoleLogExecutes() {
        val engine = createJsEngine()
        try {
            val result: Any? = engine.evaluateRaw("console.log('hello', 'world')")
            assertNull(result)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testConsoleLogWithObject() {
        val engine = createJsEngine()
        try {
            // Should not throw and should return null (console.log returns undefined)
            val result = engine.evaluateRaw("console.log({name: 'Alice', age: 30})")
            assertNull(result)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testConsoleLogWithArray() {
        val engine = createJsEngine()
        try {
            val result = engine.evaluateRaw("console.log([1, 2, 3])")
            assertNull(result)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testConsoleLogWithMixedArgs() {
        val engine = createJsEngine()
        try {
            // Mixes primitives, objects, and arrays in a single log call
            val result = engine.evaluateRaw("console.log('count:', 42, {ok: true}, [1, 2])")
            assertNull(result)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testConsoleLogWithNull() {
        val engine = createJsEngine()
        try {
            val result = engine.evaluateRaw("console.log(null)")
            assertNull(result)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testFunctionConstructorWithMultipleArgs() {
        val engine = createJsEngine()
        try {
            val result: Int = engine.evaluate(
                """
                const fn = new Function("a", "b", "return a + b");
                fn(2, 3);
            """.trimIndent()
            )
            assertEquals(5, result)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testFunctionConstructorWithStringBody() {
        val engine = createJsEngine()
        try {
            val result: Int = engine.evaluate(
                """
                const str = "function add(a, b) { return a + b; }";
                
                // wrap + return the function
                const fn = new Function(str + "; return add;")();
                
                fn(2, 3);
            """.trimIndent()
            )
            assertEquals(5, result)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testDelayFunctionExists() {
        val engine = createJsEngine()
        try {
            val result: String? = engine.evaluate("typeof delay")
            assertEquals("function", result)
        } finally {
            engine.close()
        }
    }

    @Test
    fun testDelayBasic() {
        val engine = createJsEngine()
        try {
            val elapsed = measureTime {
                engine.evaluateRaw("delay(50)")
            }.inWholeMilliseconds
            assertTrue(elapsed >= 45, "Expected delay ~50ms but took ${elapsed}ms")
        } finally {
            engine.close()
        }
    }

    @Test
    fun testDelayZero() {
        val engine = createJsEngine()
        try {
            val elapsed = measureTime {
                engine.evaluateRaw("delay(0)")
            }.inWholeMilliseconds
            assertTrue(elapsed < 200, "delay(0) should be near-instant but took ${elapsed}ms")
        } finally {
            engine.close()
        }
    }

    @Test
    fun testDelayNegative() {
        val engine = createJsEngine()
        try {
            val elapsed = measureTime {
                engine.evaluateRaw("delay(-50)")
            }.inWholeMilliseconds
            assertTrue(elapsed < 200, "delay(-50) should be near-instant but took ${elapsed}ms")
        } finally {
            engine.close()
        }
    }

    @Test
    fun testThrowException() {
        val engine = createJsEngine()

        val exception = assertFailsWith<Exception> {
            engine.evaluateRaw(
                """
                throw("Something went wrong");
            """.trimIndent()
            )
        }

        assertTrue(exception.message!!.contains("Something went wrong"))

        engine.close()
    }
}
