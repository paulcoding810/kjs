package com.paulcoding.kjs.engine

/**
 * Converts a JavaScript-style Number (always a double) into the most
 * appropriate Kotlin numeric type:
 * - Int  → if the value is a whole number and fits in a 32-bit signed int
 * - Long → if the value is a whole number and fits in a 64-bit signed long
 * - Double → otherwise (fractional, NaN, or infinite)
 */
fun Number.toBestKotlinNumber(): Number {
    val d = toDouble()

    if (d.isNaN() || d.isInfinite()) return d

    if (d == d.toInt().toDouble()) return d.toInt()
    if (d == d.toLong().toDouble()) return d.toLong()

    return d
}
