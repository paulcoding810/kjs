package com.paulcoding.kjs.engine

/** Reads the entire content of the file at [path] as a UTF-8 string. */
internal expect fun readFileText(path: String): String
