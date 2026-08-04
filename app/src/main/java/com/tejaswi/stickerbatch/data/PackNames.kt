package com.tejaswi.stickerbatch.data

import java.util.Locale

object PackNames {
    private val repeatedWhitespace = Regex("\\s+")

    fun canonical(name: String): String = name
        .trim()
        .replace(repeatedWhitespace, " ")
        .lowercase(Locale.ROOT)

    fun match(first: String, second: String): Boolean =
        canonical(first) == canonical(second)
}

class DuplicatePackNameException(name: String) :
    IllegalArgumentException("A sticker pack named \"${name.trim()}\" already exists")
