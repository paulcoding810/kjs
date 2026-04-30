package com.paulcoding.kjs.engine

import java.io.File

internal actual fun readFileText(path: String): String = File(path).readText()
