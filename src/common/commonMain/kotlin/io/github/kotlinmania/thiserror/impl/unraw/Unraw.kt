// port-lint: source unraw.rs
package io.github.kotlinmania.thiserror.impl.unraw

import io.github.kotlinmania.procmacro2.Ident
import io.github.kotlinmania.procmacro2.Span
import io.github.kotlinmania.procmacro2.TokenStream
import io.github.kotlinmania.quote.ToTokens
import io.github.kotlinmania.rustlang.core.cmp.Ordering
import io.github.kotlinmania.rustlang.core.cmp.Ordering.Equal
import io.github.kotlinmania.rustlang.core.cmp.Ordering.Greater
import io.github.kotlinmania.rustlang.core.cmp.Ordering.Less
import io.github.kotlinmania.rustlang.core.cmp.cmp
import io.github.kotlinmania.rustlang.core.fmt.Error
import io.github.kotlinmania.rustlang.core.mem.kmCompareValues
import io.github.kotlinmania.syn.IdentExt
import io.github.kotlinmania.syn.Index
import io.github.kotlinmania.syn.Parse
import io.github.kotlinmania.syn.ParseStream
import io.github.kotlinmania.syn.parse.Result
import io.github.kotlinmania.syn.parseStr
import io.github.kotlinmania.rustlang.core.result.Result as RustResult

public open class IdentUnraw(
    public var value: Ident,
) : Parse<IdentUnraw>, ToTokens {
    public var field0: Ident
        get() = value
        set(v) {
            value = v
        }

    public open fun clone(): IdentUnraw = IdentUnraw(value)

    public open fun toLocal(): Ident {
        val unraw = this.value.unraw()
        val repr = unraw.toString()
        if (parseStr<Ident>(repr).isErr()) {
            if (repr == "_" || repr == "super" || repr == "self" || repr == "Self" || repr == "crate") {
                // Some identifiers are never allowed to appear as raw, like r#self and r#_.
            } else {
                return Ident.newRaw(repr, Span.callSite())
            }
        }
        return unraw
    }

    public open fun setSpan(span: Span) {
        this.value.setSpan(span)
    }

    public open fun fmt(formatter: StringBuilder): RustResult<Unit, Error> = run { formatter.append((this.value.unraw()).toString()); RustResult.Ok<Unit, Error>(Unit) }

    public open fun eq(other: IdentUnraw): Boolean = (this.value.unraw() == other.value.unraw())

    public open fun eq(other: String): Boolean = this.value == other

    public open fun cmp(other: IdentUnraw): Ordering = kmCompareValues(this.value.unraw(), other.value.unraw()).let { cmpSign -> when { cmpSign < 0 -> Ordering.Less; cmpSign > 0 -> Ordering.Greater; else -> Ordering.Equal } }

    public open fun partialCmp(other: IdentUnraw): Ordering? = this.cmp(other)

    public open fun toTokens(tokens: TokenStream) {
        this.value.unraw().toTokens(tokens)
    }

    public open operator fun compareTo(other: IdentUnraw): Int = when (this.cmp(other)) { Ordering.Less -> -1; Ordering.Greater -> 1; Ordering.Equal -> 0 }

    public companion object {
        public fun new(ident: Ident): IdentUnraw = IdentUnraw(ident)

        public fun parse(input: ParseStream): Result<IdentUnraw> = input.call(Ident::parseAny).map({ IdentUnraw.new(it) })
    }
}

public sealed class MemberUnraw : ToTokens {
    public data class Named(public var value: IdentUnraw) : MemberUnraw()
    public data class Unnamed(public var value: Index) : MemberUnraw()

    public open fun span(): Span =
        when (this) {
            is MemberUnraw.Named -> {
                val (ident) = this
                ident.value.span()
            }
            is MemberUnraw.Unnamed -> {
                val (index) = this
                index.span
            }
        }

    public open fun fmt(formatter: StringBuilder): RustResult<Unit, Error> =
        when (this) {
            is MemberUnraw.Named -> {
                val (thisRef) = this
                run { formatter.append((thisRef).toString()); RustResult.Ok<Unit, Error>(Unit) }
            }
            is MemberUnraw.Unnamed -> {
                val (thisRef1) = this
                run { formatter.append((thisRef1.index).toString()); RustResult.Ok<Unit, Error>(Unit) }
            }
        }

    public open fun eq(other: MemberUnraw): Boolean =
        run {
            val matchVal = Pair(this, other)
            when {
                matchVal.first is MemberUnraw.Named && matchVal.second is MemberUnraw.Named -> {
                    val (thisRef) = matchVal.first as MemberUnraw.Named
                    val (other1) = matchVal.second as MemberUnraw.Named
                    thisRef == other1
                }
                matchVal.first is MemberUnraw.Unnamed && matchVal.second is MemberUnraw.Unnamed -> {
                    val (thisRef1) = matchVal.first as MemberUnraw.Unnamed
                    val (other2) = matchVal.second as MemberUnraw.Unnamed
                    thisRef1 == other2
                }
                else -> false
            }
        }

    public open fun eq(other: String): Boolean =
        when (this) {
            is MemberUnraw.Named -> {
                val (thisRef) = this
                thisRef == other
            }
            is MemberUnraw.Unnamed -> false
        }

    public override fun hashCode(): Int {
        var hasher = 0
        when (this) {
            is MemberUnraw.Named -> {
                val (ident) = this
                hasher = 31 * hasher + (ident.value.unraw()).hashCode()
            }
            is MemberUnraw.Unnamed -> {
                val (index) = this
                hasher = 31 * hasher + (index).hashCode()
            }
        }
        return hasher
    }

    public open fun toTokens(tokens: TokenStream) {
        when (this) {
            is MemberUnraw.Named -> {
                val (ident) = this
                ident.toLocal().toTokens(tokens)
            }
            is MemberUnraw.Unnamed -> {
                val (index) = this
                index.toTokens(tokens)
            }
        }
    }
}
