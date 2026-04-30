package com.paulcoding.kjs.engine

abstract class JsEngine {
    abstract fun evaluateRaw(script: String): Any?
    abstract fun setVariable(name: String, value: Any?)
    abstract fun getVariableRaw(name: String): Any?
    abstract fun callFunctionRaw(name: String, vararg args: Any?): Any?
    abstract fun close()

    inline fun <reified T> evaluate(script: String): T {
        return decodePlainValue(evaluateRaw(script))
    }

    inline fun <reified T> getVariable(name: String): T {
        return decodePlainValue(getVariableRaw(name))
    }

    inline fun <reified T> callFunction(name: String, vararg args: Any?): T {
        return decodePlainValue(callFunctionRaw(name, *args))
    }

    /** Reads a JS file at [path] from the filesystem and evaluates it, returning the raw result. */
    fun loadFileRaw(path: String): Any? {
        val content = readFileText(path)
        return evaluateRaw(content)
    }
}
