package com.paulcoding.kjs.engine

import org.mozilla.javascript.BaseFunction
import org.mozilla.javascript.Context
import org.mozilla.javascript.NativeJSON
import org.mozilla.javascript.Scriptable
import org.mozilla.javascript.ScriptableObject

class AndroidFetchResponse(
    private val fetchResponse: FetchResponse,
    private val context: Context,
    private val scope: Scriptable
) {
    fun toJsObject(): ScriptableObject {
        val obj = context.newObject(scope) as ScriptableObject

        obj.put("url", obj, Context.javaToJS(fetchResponse.url, scope))
        obj.put("status", obj, Context.javaToJS(fetchResponse.status, scope))
        obj.put("statusText", obj, Context.javaToJS(fetchResponse.statusText, scope))
        obj.put("body", obj, Context.javaToJS(fetchResponse.body, scope))
        obj.put("ok", obj, Context.javaToJS(fetchResponse.ok, scope))

        val textFunction = object : BaseFunction() {
            override fun call(cx: Context?, scope: Scriptable?, thisObj: Scriptable?, args: Array<out Any>?): Any? {
                return Context.javaToJS(fetchResponse.text(), scope)
            }
        }
        obj.put("text", obj, textFunction)

        val htmlFunction = object : BaseFunction() {
            override fun call(cx: Context?, scope: Scriptable?, thisObj: Scriptable?, args: Array<out Any>?): Any? {
                return Context.javaToJS(fetchResponse.html(), scope)
            }
        }
        obj.put("html", obj, htmlFunction)

        val jsonFunction = object : BaseFunction() {
            override fun call(cx: Context?, scope: Scriptable?, thisObj: Scriptable?, args: Array<out Any>?): Any? {
                return NativeJSON.parse(context, scope, fetchResponse.body) { _, _, _, args -> args[1] }
            }
        }
        obj.put("json", obj, jsonFunction)

        return obj
    }
}
