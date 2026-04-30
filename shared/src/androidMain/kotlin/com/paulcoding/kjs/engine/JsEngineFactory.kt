package com.paulcoding.kjs.engine

import io.ktor.client.HttpClient
import io.ktor.client.engine.android.Android
import okio.ByteString.Companion.decodeBase64
import org.mozilla.javascript.BaseFunction
import org.mozilla.javascript.Context
import org.mozilla.javascript.Function
import org.mozilla.javascript.NativeArray
import org.mozilla.javascript.NativeJavaObject
import org.mozilla.javascript.Scriptable
import org.mozilla.javascript.ScriptableObject

actual fun createJsEngine(): JsEngine {
    return AndroidJsEngine()
}

actual fun createJsEngine(ktorClient: HttpClient): JsEngine {
    return AndroidJsEngine(ktorClient)
}

@Suppress("JoinDeclarationAndAssignment")
class AndroidJsEngine(
    private val ktorClient: HttpClient = HttpClient(Android),
) : JsEngine() {
    private val context: Context
    private val scope: Scriptable

    init {
        context = Context.enter()
        context.isInterpretedMode = true
        scope = context.initStandardObjects()

        addAtoBFunction()
        addFetchFunction()
        addConsoleFunction()
        addDelayFunction()
    }

    private fun addAtoBFunction() {
        val atobFunction = object : BaseFunction() {
            override fun call(cx: Context?, scope: Scriptable?, thisObj: Scriptable?, args: Array<out Any>?): Any? {
                val encoded = (args?.getOrNull(0).toString()).takeIf { it.isNotBlank() } ?: return Context.javaToJS(
                    null,
                    this@AndroidJsEngine.scope
                )

                return try {
                    val byteString = encoded.decodeBase64()
                    if (byteString != null) {
                        val decoded = byteString.utf8()
                        Context.javaToJS(decoded, this@AndroidJsEngine.scope)
                    } else {
                        Context.javaToJS(null, this@AndroidJsEngine.scope)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                    Context.javaToJS(null, this@AndroidJsEngine.scope)
                }
            }
        }
        ScriptableObject.putProperty(scope, "atob", atobFunction)
    }

    private fun addFetchFunction() {
        val fetchFunction = object : BaseFunction() {
            override fun call(cx: Context?, scope: Scriptable?, thisObj: Scriptable?, args: Array<out Any>?): Any? {
                // toString to avoid org.mozilla.javascript.ConsString
                val url = args?.getOrNull(0).toString()
                val paramsObj = args?.getOrNull(1) as? ScriptableObject
                val method = paramsObj?.get("method") as? String ?: "GET"

                val headers = mutableMapOf<String, String>()
                (paramsObj?.get("headers") as? ScriptableObject)?.let { headersObj ->
                    headersObj.ids.forEach { id ->
                        val key = id.toString()
                        val value = headersObj.get(key)?.toString()
                        if (value != null) {
                            headers[key] = value
                        }
                    }
                }

                val data = mutableMapOf<String, String>()
                (paramsObj?.get("data") as? ScriptableObject)?.let { dataObj ->
                    dataObj.ids.forEach { id ->
                        val key = id.toString()
                        val value = dataObj.get(key)?.toString()
                        if (value != null) {
                            data[key] = value
                        }
                    }
                }

                val params = FetchParams(
                    method = method,
                    headers = headers.takeIf { it.isNotEmpty() },
                    data = data.takeIf { it.isNotEmpty() }
                )

                return try {
                    val response = ktorClient.fetch(url, params)
                    AndroidFetchResponse(response, context, this@AndroidJsEngine.scope).toJsObject()
                } catch (e: Exception) {
                    e.printStackTrace()
                    Context.javaToJS(null, this@AndroidJsEngine.scope)
                }
            }
        }
        ScriptableObject.putProperty(scope, "fetch", fetchFunction)
    }

    private fun addConsoleFunction() {
        val console = context.newObject(scope)
        val logFunction = object : BaseFunction() {
            override fun call(cx: Context?, scope: Scriptable?, thisObj: Scriptable?, args: Array<out Any?>?): Any? {
                val message = args?.joinToString(" ") { jsArgToString(it) } ?: ""
                println(message)
                return Context.javaToJS(null, this@AndroidJsEngine.scope)
            }
        }
        ScriptableObject.putProperty(console, "log", logFunction)
        ScriptableObject.putProperty(scope, "console", console)
    }

    /** Converts a Rhino JS value to a human-readable string for logging. */
    private fun jsArgToString(value: Any?): String {
        return when (value) {
            null -> "null"
            is NativeJavaObject -> {
                // Unwrap the Java object and represent it as a string
                val unwrapped = value.unwrap()
                unwrapped?.toString() ?: "null"
            }
            is NativeArray -> {
                val items = (0 until value.length).map { jsArgToString(value[it]) }
                "[${items.joinToString(", ")}]"
            }
            is ScriptableObject -> {
                val props = value.ids.joinToString(", ") { id ->
                    val k = id.toString()
                    val v = jsArgToString(value.get(k, value))
                    "\"$k\": $v"
                }
                "{$props}"
            }
            else -> value.toString()
        }
    }

    private fun addDelayFunction() {
        val delayFunction = object : BaseFunction() {
            override fun call(cx: Context?, scope: Scriptable?, thisObj: Scriptable?, args: Array<out Any>?): Any? {
                val ms = (args?.getOrNull(0) as? Number)?.toLong() ?: return Context.javaToJS(
                    null,
                    this@AndroidJsEngine.scope
                )
                if (ms > 0) {
                    Thread.sleep(ms)
                }
                return Context.javaToJS(null, this@AndroidJsEngine.scope)
            }
        }
        ScriptableObject.putProperty(scope, "delay", delayFunction)
    }

    override fun evaluateRaw(script: String): Any? {
        val result = context.evaluateString(scope, script, "script", 1, null)
        return toPlainValue(result)
    }

    override fun setVariable(name: String, value: Any?) {
        val jsValue = when (value) {
            null -> Context.javaToJS(null, scope)
            is String -> Context.javaToJS(value, scope)
            is Number -> Context.javaToJS(value, scope)
            is Boolean -> Context.javaToJS(value, scope)
            is Map<*, *> -> {
                val obj = context.newObject(scope)
                value.forEach { (k, v) ->
                    if (k is String) {
                        obj.put(k, obj, Context.javaToJS(v, scope))
                    }
                }
                obj
            }
            is List<*> -> {
                val arr = context.newArray(scope, value.size)
                value.forEachIndexed { index, v ->
                    arr.put(index, arr, Context.javaToJS(v, scope))
                }
                arr
            }
            else -> Context.javaToJS(value, scope)
        }
        ScriptableObject.putProperty(scope, name, jsValue)

    }

    override fun getVariableRaw(name: String): Any? {
        val result = ScriptableObject.getProperty(scope, name)
        return toPlainValue(result)
    }

    override fun callFunctionRaw(name: String, vararg args: Any?): Any? {
        val obj = ScriptableObject.getProperty(scope, name)
        if (obj !is Function) {
            throw JsException("'$name' is not a function")
        }
        val jsArgs = args.map { Context.javaToJS(it, scope) }.toTypedArray()
        val result = obj.call(context, scope, scope, jsArgs)
        return toPlainValue(result)
    }

    override fun close() {
        Context.exit()
    }

    private fun toPlainValue(obj: Any?): Any? {
        return when (obj) {
            null -> null
            is String -> obj
            is Boolean -> obj
            is Number -> obj.toBestKotlinNumber()
            is NativeArray -> {
                try {
                    val javaArray = Context.jsToJava(obj, Array<Any?>::class.java) as? Array<*>
                    javaArray?.map { toPlainValue(it) } ?: emptyList()
                } catch (e: Exception) {
                    e.printStackTrace()
                    emptyList()
                }
            }
            is ScriptableObject -> {
                try {
                    when (obj.typeOf) {
                        "object" -> {
                            val javaMap = Context.jsToJava(obj, Map::class.java) as? Map<*, *>
                            val props = mutableMapOf<String, Any?>()
                            javaMap?.forEach { (k, v) ->
                                if (k is String) {
                                    props[k] = toPlainValue(v)
                                }
                            }
                            props
                        }
                        "function" -> obj as kotlin.Function<*>

                        else -> {
                            println("Cannot infer ${obj.typeOf} ${obj::class}")
                            null
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                    null
                }
            }
            is List<*> -> obj.map { toPlainValue(it) }
            is Map<*, *> -> {
                obj.mapNotNull { (k, v) ->
                    (k as? String)?.let { it to toPlainValue(v) }
                }.toMap()
            }
            else -> {
                try {
                    when (val javaObj = Context.jsToJava(obj, Any::class.java)) {
                        null -> null
                        is String -> javaObj
                        is Boolean -> javaObj
                        is Number -> javaObj.toBestKotlinNumber()
                        is List<*> -> toPlainValue(javaObj)
                        is Map<*, *> -> toPlainValue(javaObj)
                        else -> javaObj.toString()
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                    obj.toString()
                }
            }
        }
    }
}
