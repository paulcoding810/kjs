package com.paulcoding.kjs.engine

import okio.FileSystem
import okio.Path.Companion.toPath

internal actual fun readFileText(path: String): String =
    FileSystem.SYSTEM.read(path.toPath()) { readUtf8() }
