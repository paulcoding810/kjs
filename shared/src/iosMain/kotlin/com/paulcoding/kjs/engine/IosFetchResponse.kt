package com.paulcoding.kjs.engine

import com.fleeksoft.ksoup.nodes.Document
import com.fleeksoft.ksoup.nodes.Element
import com.fleeksoft.ksoup.select.Elements
import platform.Foundation.NSString
import platform.JavaScriptCore.JSContext
import platform.JavaScriptCore.JSValue
import platform.JavaScriptCore.setObject

@Suppress("CAST_NEVER_SUCCEEDS")
class IosFetchResponse(
    private val fetchResponse: FetchResponse,
    private val context: JSContext
) {
    fun toJsValue(): JSValue {
        val obj = JSValue.valueWithNewObjectInContext(context)!!
        obj.setObject(fetchResponse.url, forKeyedSubscript = "url")
        obj.setObject(fetchResponse.status, forKeyedSubscript = "status")
        obj.setObject(fetchResponse.statusText, forKeyedSubscript = "statusText")
        obj.setObject(fetchResponse.body, forKeyedSubscript = "body")
        obj.setObject(fetchResponse.ok, forKeyedSubscript = "ok")
        obj.setObject(fetchResponse::text, forKeyedSubscript = "text")
        obj.setObject(::htmlToJs, forKeyedSubscript = "html")
        obj.setObject(::jsonToJs, forKeyedSubscript = "json")
        return obj
    }

    private fun htmlToJs(): JSValue {
        return wrapDocument(fetchResponse.html())
    }

    private fun jsonToJs(): JSValue {
        val bodyValue = JSValue.valueWithObject(fetchResponse.body, context)
        context.setObject(bodyValue, forKeyedSubscript = "__fetch_body" as NSString)
        val result = context.evaluateScript("JSON.parse(__fetch_body)")
        context.evaluateScript("delete __fetch_body")
        return result!!
    }

    private fun JSValue.registerFunctions(vararg pairs: Pair<String, Any?>) {
        pairs.forEach { (key, fn) ->
            setObject(fn, forKeyedSubscript = key)
        }
    }

    private fun wrapDocument(doc: Document): JSValue {
        val obj = JSValue.valueWithNewObjectInContext(context)!!

        obj.registerFunctions(
            "body" to { wrapElement(doc.body()) },
            "text" to { doc.text() },
            "html" to { doc.html() },
            "title" to { doc.title() },
            "select" to { selector: String -> wrapElements(doc.select(selector)) },
            "selectFirst" to { selector: String -> doc.selectFirst(selector)?.let { wrapElement(it) } },
        )

        return obj
    }

    private fun wrapElement(element: Element): JSValue {
        val obj = JSValue.valueWithNewObjectInContext(context)!!

        obj.registerFunctions(
            "text" to { element.text() },
            "html" to { element.html() },
            "outerHtml" to { element.outerHtml() },
            "attr" to { name: String -> element.attr(name) },
            "absUrl" to { name: String -> element.absUrl(name) },
            "select" to { selector: String -> wrapElements(element.select(selector)) },
            "selectFirst" to { selector: String -> element.selectFirst(selector)?.let { wrapElement(it) } },
            "children" to { wrapElements(element.children()) },
            "remove" to { element.remove() },
            "nextElementSibling" to { element.nextElementSibling()?.let { wrapElement(it) } },
        )

        return obj
    }

    private fun wrapElements(elements: Elements): JSValue {
        val obj = JSValue.valueWithNewObjectInContext(context)!!

        obj.registerFunctions(
            "first" to { elements.firstOrNull()?.let { wrapElement(it) } },
            "last" to { elements.lastOrNull()?.let { wrapElement(it) } },
            "get" to { index: Double -> elements.getOrNull(index.toInt())?.let { wrapElement(it) } },
            "size" to { elements.size },
            "select" to { cssQuery: String ->
                elements.firstOrNull()?.let { wrapElements(it.select(cssQuery)) }
            },
            "text" to { elements.firstOrNull()?.text() },
            "html" to { elements.firstOrNull()?.html() },
            "attr" to { name: String -> elements.firstOrNull()?.attr(name) },
            "absUrl" to { name: String -> elements.firstOrNull()?.absUrl(name) },
            "forEach" to context.evaluateScript(
                // Implemented as a pure JS function to avoid JSC/Kotlin-Native type-bridging issues
                // when passing a JS function as a block argument. `this` refers to the Elements object.
                "(function(callback) { var n = this.size(); for (var i = 0; i < n; i++) { callback(this.get(i), i); } })"
            ),
        )

        return obj
    }
}
