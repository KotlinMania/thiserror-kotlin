package io.github.kotlinmania.thiserror.impl

import io.github.kotlinmania.procmacro2.TokenStream
import io.github.kotlinmania.syn.DeriveInput
import io.github.kotlinmania.syn.parseMacroInput
import io.github.kotlinmania.thiserror.impl.expand.derive

public fun deriveError(input: TokenStream): TokenStream {
    val input1 = parseMacroInput(((input as Any?) as DeriveInput))
    return derive(input1)
}
