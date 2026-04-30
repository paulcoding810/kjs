package com.paulcoding.kjs.engine

import io.ktor.client.HttpClient
import io.ktor.client.engine.darwin.Darwin
import okio.ByteString.Companion.decodeBase64
import platform.Foundation.NSThread
import platform.Foundation.NSString
import platform.JavaScriptCore.JSContext
import platform.JavaScriptCore.JSValue
import platform.JavaScriptCore.objectForKeyedSubscript
import platform.JavaScriptCore.setObject

actual fun createJsEngine(): JsEngine {
    return IosJsEngine()
}

actual fun createJsEngine(ktorClient: HttpClient): JsEngine {
    return IosJsEngine(ktorClient)
}

@Suppress("CAST_NEVER_SUCCEEDS")
class IosJsEngine(private val ktorClient: HttpClient = HttpClient(Darwin)) : JsEngine() {
    private val context: JSContext = JSContext()

    init {
        addAtoBFunction()
        addFetchFunction()
        addConsoleFunction()
        addDelayFunction()
    }

    private fun addAtoBFunction() {
        val atobBlock: (String) -> Any? = { encoded ->
            try {
                val decoded = encoded.decodeBase64()?.utf8()
                if (decoded.isNullOrEmpty()) JSValue.valueWithNullInContext(context)
                else JSValue.valueWithObject(decoded, context)
            } catch (e: Exception) {
                e.printStackTrace()
                JSValue.valueWithNullInContext(context)
            }
        }
        context.setObject(atobBlock, forKeyedSubscript = "atob" as NSString)
    }

    private fun addFetchFunction() {
        val fetchBlock: (String, Map<String, Any?>?) -> Any? = { url, params ->
            try {
                val fetchParams = params?.let {
                    val method = it["method"] as? String ?: "GET"

                    val headersRaw = it["headers"] as? Map<*, *>
                    val headers = headersRaw?.mapNotNull { (k, v) ->
                        val key = k as? String ?: return@mapNotNull null
                        val value = v?.toString() ?: return@mapNotNull null
                        key to value
                    }?.toMap()

                    val dataRaw = it["data"] as? Map<*, *>
                    val data = dataRaw?.mapNotNull { (k, v) ->
                        val key = k as? String ?: return@mapNotNull null
                        // JS numbers are always doubles; snap whole numbers to Int/Long for clean string representation (e.g. 1 not 1.0)
                        val value = when (v) {
                            null -> return@mapNotNull null
                            is Number -> v.toBestKotlinNumber().toString()
                            else -> v.toString()
                        }
                        key to value
                    }?.toMap()

                    FetchParams(method = method, headers = headers, data = data)
                }

                val response = ktorClient.fetch(url, fetchParams)
                IosFetchResponse(response, context).toJsValue()
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }
        context.setObject(fetchBlock, forKeyedSubscript = "fetch" as NSString)
    }

    private fun addConsoleFunction() {
        val logBlock: (String) -> Unit = { message ->
            println(message)
        }
        context.setObject(logBlock, forKeyedSubscript = "_kjsConsoleLog" as NSString)
        // Stringify each argument: objects/arrays use JSON.stringify, primitives use String().
        context.evaluateScript(
            """
            var console = {
                log: function() {
                    _kjsConsoleLog(Array.prototype.slice.call(arguments).map(function(a) {
                        return (a !== null && typeof a === 'object') ? JSON.stringify(a) : String(a);
                    }).join(' '));
                }
            };
            """.trimIndent()
        )
    }

    private fun addDelayFunction() {
        val delayBlock: (Double) -> Any? = { ms ->
            val seconds = ms / 1000.0
            if (seconds > 0) {
                NSThread.sleepForTimeInterval(seconds)
            }
            JSValue.valueWithUndefinedInContext(context)
        }
        context.setObject(delayBlock, forKeyedSubscript = "delay" as NSString)
    }

    override fun evaluateRaw(script: String): Any? {
        val result = context.evaluateScript(script)
        context.exception?.let { ex ->
            context.exception = null
            throw JsException(ex.toString())
        }

        return toPlainValue(result)
    }

    override fun setVariable(name: String, value: Any?) {
        val jsValue = when (value) {
            null -> JSValue.valueWithNullInContext(context)
            is String -> JSValue.valueWithObject(value, context)
            is Number -> JSValue.valueWithDouble(value.toDouble(), context)
            is Boolean -> JSValue.valueWithBool(value, context)
            is Map<*, *> -> {
                val obj = JSValue.valueWithNewObjectInContext(context)!!
                value.forEach { (k, v) ->
                    if (k is String) {
                        obj.setObject(toJsObject(v ?: "null"), forKeyedSubscript = k)
                    }
                }
                obj
            }
            is List<*> -> {
                val arr = JSValue.valueWithNewArrayInContext(context)!!
                value.forEachIndexed { index, item ->
                    arr.setObject(toJsObject(item ?: "null"), forKeyedSubscript = index.toString())
                }
                arr
            }
            else -> JSValue.valueWithObject(value.toString(), context)
        }
        context.setObject(jsValue, forKeyedSubscript = name as NSString?)
    }

    override fun getVariableRaw(name: String): Any? {
        val result = context.objectForKeyedSubscript(name)
        return toPlainValue(result)
    }

    override fun callFunctionRaw(name: String, vararg args: Any?): Any? {
        val func = context.objectForKeyedSubscript(name)
        if (func !is JSValue || !func.isObject()) {
            throw JsException("'$name' is not a function")
        }
        val jsArgs = args.map { arg ->
            when (arg) {
                null -> JSValue.valueWithNullInContext(context)
                is String -> JSValue.valueWithObject(arg, context)
                is Number -> JSValue.valueWithDouble(arg.toDouble(), context)
                is Boolean -> JSValue.valueWithBool(arg, context)
                else -> JSValue.valueWithObject(arg.toString(), context)
            }
        }
        val result = func.callWithArguments(jsArgs)
        context.exception?.let { ex ->
            context.exception = null
            throw JsException(ex.toString())
        }
        return toPlainValue(result)
    }

    override fun close() {
        context.exception = null
    }

    /**
     * Recursively converts a plain Kotlin value (which may be a native-bridged type from
     * JavaScriptCore) into the same format used on Android: `String`, `Boolean`, `Number`,
     * `List<Any?>`, or `Map<String, Any?>`.
     */
    private fun toPlainValue(value: Any?): Any? {
        return when (value) {
            null -> null
            is JSValue -> toJsValue(value)
            is String -> value
            is Boolean -> value
            is Number -> value.toBestKotlinNumber()
            is List<*> -> value.map { toPlainValue(it) }
            is Map<*, *> -> {
                value.mapNotNull { (k, v) ->
                    (k as? String)?.let { it to toPlainValue(v) }
                }.toMap()
            }
            else -> value.toString()
        }
    }

    private fun toJsValue(jsValue: JSValue?): Any? {
        if (jsValue == null) return null

        return when {
            jsValue.isUndefined() -> null
            jsValue.isNull() -> null
            jsValue.isString() -> jsValue.toString()
            jsValue.isBoolean() -> jsValue.toBool()
            jsValue.isNumber() -> jsValue.toDouble().toBestKotlinNumber()
            jsValue.isArray() -> {
                val arr = jsValue.toArray()!!
                arr.map { toPlainValue(it) }
            }
            jsValue.isObject() -> {
                val obj = jsValue.toDictionary()!!
                val props = mutableMapOf<String, Any?>()
                obj.forEach { (k, v) ->
                    if (k is String) {
                        props[k] = toPlainValue(v)
                    }
                }
                props
            }
            else -> jsValue.toString()
        }
    }

    private fun toJsObject(value: Any): JSValue? {
        return when (value) {
            is String -> JSValue.valueWithObject(value, context)
            is Number -> JSValue.valueWithDouble(value.toDouble(), context)
            is Boolean -> JSValue.valueWithBool(value, context)
            is Map<*, *> -> {
                val obj = JSValue.valueWithNewObjectInContext(context)!!
                value.forEach { (k, v) ->
                    if (k is String) {
                        obj.setObject(toJsObject(v ?: "null"), forKeyedSubscript = k)
                    }
                }
                obj
            }
            is List<*> -> {
                val arr = JSValue.valueWithNewArrayInContext(context)!!
                value.forEachIndexed { index, item ->
                    arr.setObject(toJsObject(item ?: "null"), forKeyedSubscript = index.toString())
                }
                arr
            }
            else -> JSValue.valueWithObject(value.toString(), context)
        }
    }
}
