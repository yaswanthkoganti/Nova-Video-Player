package com.nova.player.data

import java.math.BigInteger

/** Compare strings naturally, so numbered names sort by numeric value. */
fun naturalSort(a: String, b: String): Int {
    var left = 0
    var right = 0

    while (left < a.length && right < b.length) {
        val leftChar = a[left]
        val rightChar = b[right]

        if (leftChar.isDigit() && rightChar.isDigit()) {
            val leftStart = left
            val rightStart = right
            while (left < a.length && a[left].isDigit()) left++
            while (right < b.length && b[right].isDigit()) right++

            val leftNumber = a.substring(leftStart, left).trimStart('0')
            val rightNumber = b.substring(rightStart, right).trimStart('0')
            val numericComparison = BigInteger(leftNumber.ifEmpty { "0" })
                .compareTo(BigInteger(rightNumber.ifEmpty { "0" }))
            if (numericComparison != 0) return numericComparison

            val lengthComparison = leftNumber.length.compareTo(rightNumber.length)
            if (lengthComparison != 0) return lengthComparison
        } else {
            val charComparison = leftChar.lowercaseChar().compareTo(rightChar.lowercaseChar())
            if (charComparison != 0) return charComparison
            left++
            right++
        }
    }

    val remainingComparison = (a.length - left).compareTo(b.length - right)
    if (remainingComparison != 0) return remainingComparison
    return a.compareTo(b, ignoreCase = true)
}
