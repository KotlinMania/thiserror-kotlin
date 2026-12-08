package io.github.kotlinmania.thiserror.impl

import io.github.kotlinmania.procmacro2.Ident
import io.github.kotlinmania.procmacro2.Span
import io.github.kotlinmania.procmacro2.TokenStream
import io.github.kotlinmania.quote.ToTokens

public open class Private : ToTokens {
    public open fun toTokens(tokens: TokenStream) {
        tokens.append(Ident.new("__private18", Span.callSite()))
    }

    public companion object
}
