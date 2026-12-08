// port-lint: source attr.rs
package io.github.kotlinmania.thiserror.impl.attr

import io.github.kotlinmania.procmacro2.Delimiter
import io.github.kotlinmania.procmacro2.Group
import io.github.kotlinmania.procmacro2.Literal
import io.github.kotlinmania.procmacro2.Punct
import io.github.kotlinmania.procmacro2.Spacing
import io.github.kotlinmania.procmacro2.Span
import io.github.kotlinmania.procmacro2.TokenStream
import io.github.kotlinmania.procmacro2.TokenTree
import io.github.kotlinmania.quote.ToTokens
import io.github.kotlinmania.quote.formatIdent
import io.github.kotlinmania.quote.quote
import io.github.kotlinmania.quote.quoteSpanned
import io.github.kotlinmania.rustlang.alloc.alloc.Global
import io.github.kotlinmania.rustlang.alloc.vec.Vec
import io.github.kotlinmania.rustlang.alloc.vec.new
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Break
import io.github.kotlinmania.rustlang.core.ops.controlflow.ControlFlow.Continue
import io.github.kotlinmania.syn.Attribute
import io.github.kotlinmania.syn.End
import io.github.kotlinmania.syn.Error
import io.github.kotlinmania.syn.ExprPath
import io.github.kotlinmania.syn.Ident
import io.github.kotlinmania.syn.Index
import io.github.kotlinmania.syn.LitFloat
import io.github.kotlinmania.syn.LitInt
import io.github.kotlinmania.syn.LitStr
import io.github.kotlinmania.syn.Meta
import io.github.kotlinmania.syn.ParseStream
import io.github.kotlinmania.syn.Result
import io.github.kotlinmania.syn.Speculative
import io.github.kotlinmania.syn.Token
import io.github.kotlinmania.syn.braced
import io.github.kotlinmania.syn.bracketed
import io.github.kotlinmania.syn.customKeyword
import io.github.kotlinmania.syn.parenthesized
import io.github.kotlinmania.syn.parseStr
import io.github.kotlinmania.syn.token.Brace
import io.github.kotlinmania.syn.token.Bracket
import io.github.kotlinmania.syn.token.Paren
import io.github.kotlinmania.btree.BTreeSet as Set
import io.github.kotlinmania.rustlang.core.result.Result as RustResult

public open class Attrs(
    public var display: Display?,
    public var source: Source?,
    public var backtrace: Attribute?,
    public var from: From?,
    public var transparent: Transparent?,
    public var fmt: Fmt?,
) {
    public companion object
}

public open class Display internal constructor(
    public var original: Attribute,
    public var fmt: LitStr,
    public var args: TokenStream,
    public var requiresFmtMachinery: Boolean,
    public var hasBonusDisplay: Boolean,
    public var infiniteRecursive: Boolean,
    public var impliedBounds: Set<Pair<Int, Trait>>,
    bindingsCtorArg: Vec<Pair<Ident, TokenStream>, Global>,
) : ToTokens {
    public var bindings: Vec<Pair<Ident, TokenStream>, Global> = bindingsCtorArg
        internal set

    public open fun clone(): Display = Display(original, fmt, args, requiresFmtMachinery, hasBonusDisplay, infiniteRecursive, impliedBounds, bindings)

    public open fun toTokens(tokens: TokenStream) {
        if (this.infiniteRecursive) {
            val span = this.fmt.span()
            tokens.extend(quoteSpanned(span, "`#`[warn (unconditional_recursion ) ] fn _fmt () { _fmt ()  }"))
        }
        val fmt = this.fmt
        val args = this.args
        // Currently `write(f, "text")` produces less efficient code than
        // `f.writeStr("text")`. We recognize the case when the format string
        // has no braces and no interpolated values, and generate simpler code.
        val write =
            if (this.requiresFmtMachinery) {
                quote(":: core :: write ! (__formatter , `#`fmt `#`args )", "fmt" to fmt, "args" to args)
            } else {
                quote("__formatter . write_str (`#`fmt )", "fmt" to fmt)
            }
        tokens.extend(if (this.bindings.isEmpty()) {
            write
        } else {
            val locals = this.bindings.map({ (local, value) -> local })
            val values = this.bindings.map({ (local, value) -> value })
            quote("match (`#`values , ) { (`#`locals , ) => `#`write  }", "values" to values, "locals" to locals, "write" to write)
        })
    }

    public companion object {
        public operator fun invoke(
            original: Attribute,
            fmt: LitStr,
            args: TokenStream,
            requiresFmtMachinery: Boolean,
            hasBonusDisplay: Boolean,
            infiniteRecursive: Boolean,
            impliedBounds: Set<Pair<Int, Trait>>,
            bindings: Vec<Pair<Ident, TokenStream>, Global>,
        ): Display = Display(
            original = original,
            fmt = fmt,
            args = args,
            requiresFmtMachinery = requiresFmtMachinery,
            hasBonusDisplay = hasBonusDisplay,
            infiniteRecursive = infiniteRecursive,
            impliedBounds = impliedBounds,
            bindingsCtorArg = bindings,
        )
    }
}

public open class Source(
    public var original: Attribute,
    public var span: Span,
) {
    public open fun clone(): Source = Source(original, span)

    public companion object
}

public open class From(
    public var original: Attribute,
    public var span: Span,
) {
    public open fun clone(): From = From(original, span)

    public companion object
}

public open class Transparent(
    public var original: Attribute,
    public var span: Span,
) {
    public open fun clone(): Transparent = Transparent(original, span)

    public companion object
}

public open class Fmt(
    public var original: Attribute,
    public var path: ExprPath,
) {
    public open fun clone(): Fmt = Fmt(original, path)

    public companion object
}

public sealed class Trait : ToTokens {
    public data object Debug : Trait()
    public data object Display : Trait()
    public data object Octal : Trait()
    public data object LowerHex : Trait()
    public data object UpperHex : Trait()
    public data object Pointer : Trait()
    public data object Binary : Trait()
    public data object LowerExp : Trait()
    public data object UpperExp : Trait()

    public fun rustEquals(other: Trait): Boolean = this == other

    private fun kmDiscriminant(): Int =
        when (this) {
        Debug -> 0
        Display -> 1
        Octal -> 2
        LowerHex -> 3
        UpperHex -> 4
        Pointer -> 5
        Binary -> 6
        LowerExp -> 7
        UpperExp -> 8
        }

    public fun toByte(): Byte = kmDiscriminant().toByte()

    public fun toUByte(): UByte = kmDiscriminant().toUByte()

    public fun toShort(): Short = kmDiscriminant().toShort()

    public fun toUShort(): UShort = kmDiscriminant().toUShort()

    public fun toInt(): Int = kmDiscriminant()

    public fun toUInt(): UInt = kmDiscriminant().toUInt()

    public fun toLong(): Long = kmDiscriminant().toLong()

    public fun toULong(): ULong = kmDiscriminant().toULong()

    public open fun toTokens(tokens: TokenStream) {
        val traitName =
            when (this) {
                Trait.Debug -> "Debug"
                Trait.Display -> "Display"
                Trait.Octal -> "Octal"
                Trait.LowerHex -> "LowerHex"
                Trait.UpperHex -> "UpperHex"
                Trait.Pointer -> "Pointer"
                Trait.Binary -> "Binary"
                Trait.LowerExp -> "LowerExp"
                Trait.UpperExp -> "UpperExp"
            }
        val ident = Ident.new(traitName, Span.callSite())
        tokens.extend(quote(":: core :: fmt ::`#`ident", "ident" to ident))
    }
}

public fun get(input: List<Attribute>): Result<Attrs> {
    val attrs = Attrs(display = null, source = null, backtrace = null, from = null, transparent = null, fmt = null)
    for (attr in input) {
        if (attr.path().isIdent("error")) {
            when (val tryResult = parseErrorAttribute(attrs, attr)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
        } else if (attr.path().isIdent("source")) {
            when (val tryResult = attr.meta.requirePathOnly()) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
            if (attrs.source != null) {
                return RustResult.Err(Error.newSpanned(attr, "duplicate #[source] attribute"))
            }
            val span = (attr.poundToken.span).join(attr.bracketToken.span.join()).unwrapOr(attr.path().getIdent().unwrap().span())
            attrs.source = Source(original = attr, span = span)
        } else if (attr.path().isIdent("backtrace")) {
            when (val tryResult = attr.meta.requirePathOnly()) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
            if (attrs.backtrace != null) {
                return RustResult.Err(Error.newSpanned(attr, "duplicate #[backtrace] attribute"))
            }
            attrs.backtrace = attr
        } else if (attr.path().isIdent("from")) {
            when (attr.meta) {
                is Meta.Path -> {}
                is Meta.List -> {
                    // Assume this is meant for deriveMore crate or something.
                    continue
                }
                is Meta.NameValue -> {
                    continue
                }
            }
            if (attrs.from != null) {
                return RustResult.Err(Error.newSpanned(attr, "duplicate #[from] attribute"))
            }
            val span1 = (attr.poundToken.span).join(attr.bracketToken.span.join()).unwrapOr(attr.path().getIdent().unwrap().span())
            attrs.from = From(original = attr, span = span1)
        }
    }
    return RustResult.Ok(attrs)
}

internal fun parseErrorAttribute(attrs: Attrs, attr: Attribute): Result<Unit> {
    customKeyword(transparent)

    customKeyword(fmt)
    return attr.parseArgsWith(closure@{ input: ParseStream ->
        val lookahead = input.lookahead1()
        val fmt =
            if (lookahead.peek(LitStr)) {
                when (val tryResult = input.parse<LitStr>()) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return@closure RustResult.Err(tryResult.errValue()) }
            } else if (lookahead.peek(transparent)) {
                val kw: Transparent = when (val tryResult = input.parse(Transparent::parse)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return@closure RustResult.Err(tryResult.errValue()) }
                if (attrs.transparent != null) {
                    return@closure RustResult.Err(Error.newSpanned(attr, "duplicate #[error(transparent)] attribute"))
                }
                attrs.transparent = Transparent(original = attr, span = kw.span)
                return@closure RustResult.Ok(Unit)
            } else if (lookahead.peek(fmt)) {
                when (val tryResult = input.parse<Fmt>()) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return@closure RustResult.Err(tryResult.errValue()) }
                when (val tryResult = input.parse(Eq::parse)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return@closure RustResult.Err(tryResult.errValue()) }
                val path: ExprPath = when (val tryResult = input.parse(ExprPath::parse)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return@closure RustResult.Err(tryResult.errValue()) }
                if (attrs.fmt != null) {
                    return@closure RustResult.Err(Error.newSpanned(attr, "duplicate #[error(fmt = ...)] attribute"))
                }
                attrs.fmt = Fmt(original = attr, path = path)
                return@closure RustResult.Ok(Unit)
            } else {
                return@closure RustResult.Err(lookahead.error())
            }
        val args =
            if (input.isEmpty() || input.peek(Comma) && input.peek2(End)) {
                when (val tryResult = (if (input.peek(Comma)) input.parse(Comma::parse) else RustResult.Ok(null))) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return@closure RustResult.Err(tryResult.errValue()) }
                TokenStream.new()
            } else {
                when (val tryResult = parseTokenExpr(input, false)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return@closure RustResult.Err(tryResult.errValue()) }
            }
        val requiresFmtMachinery = !args.isEmpty()
        val display = Display(original = attr, fmt = fmt, args = args, requiresFmtMachinery = requiresFmtMachinery, hasBonusDisplay = false, infiniteRecursive = false, impliedBounds = Set.new(), bindings = Vec.new())
        if (attrs.display != null) {
            return@closure RustResult.Err(Error.newSpanned(attr, "only one #[error(...)] attribute is allowed"))
        }
        attrs.display = display
        RustResult.Ok(Unit)
    })
}

internal fun parseTokenExpr(input: ParseStream, beginExpr: Boolean): Result<TokenStream> {
    var beginExpr1 = beginExpr
    val tokens = Vec.new()
    while (!input.isEmpty()) {
        if (input.peek(io.github.kotlinmania.syn.Group)) {
            val group: TokenTree = when (val tryResult = input.parse(TokenTree::parse)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
            tokens.push(group)
            beginExpr1 = false
            continue
        }
        if (beginExpr1 && input.peek(Dot)) {
            if (input.peek2(Ident)) {
                when (val tryResult = input.parse(Dot::parse)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
                beginExpr1 = false
                continue
            } else if (input.peek2(LitInt)) {
                when (val tryResult = input.parse(Dot::parse)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
                val int: Index = when (val tryResult = input.parse(Index::parse)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
                tokens.push(run {
                    val ident = formatIdent("_{}", int.index, span = int.span)
                    TokenTree.Ident(ident)
                })
                beginExpr1 = false
                continue
            } else if (input.peek2(LitFloat)) {
                val ahead = input.fork()
                when (val tryResult = ahead.parse(Dot::parse)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
                val float: LitFloat = when (val tryResult = ahead.parse(LitFloat::parse)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
                val repr = float.toString()
                val indices = repr.split('.').map(parseStr<Index>)
                run {
                    val matchVal = Triple(indices.next(), indices.next(), indices.next())
                    if (matchVal.first != null && matchVal.first is RustResult.Ok && matchVal.second != null && matchVal.second is RustResult.Ok && matchVal.third == null) {
                        val first = (matchVal.first!!).okValue()
                        val second = (matchVal.second!!).okValue()
                        input.advanceTo(ahead)
                        tokens.push(run {
                            val ident1 = formatIdent("_{}", first, span = float.span())
                            TokenTree.Ident(ident1)
                        })
                        tokens.push(run {
                            val punct = Punct.new('.', Spacing.Alone)
                            punct.setSpan(float.span())
                            TokenTree.Punct(punct)
                        })
                        tokens.push(run {
                            val literal = Literal.u32Unsuffixed(second.index)
                            literal.setSpan(float.span())
                            TokenTree.Literal(literal)
                        })
                        beginExpr1 = false
                        continue
                    } else {}
                }
            }
        }
        beginExpr1 = input.peek(Break) || input.peek(Continue) || input.peek(If) || input.peek(In) || input.peek(Match) || input.peek(Mut) || input.peek(Return) || input.peek(While) || input.peek(Plus) || input.peek(And) || input.peek(Not) || input.peek(Caret) || input.peek(Comma) || input.peek(Slash) || input.peek(Eq) || input.peek(Gt) || input.peek(Lt) || input.peek(Or) || input.peek(Percent) || input.peek(Semi) || input.peek(Star) || input.peek(Minus)
        val token: TokenTree =
            if (input.peek(Paren)) {
                val contentGroup = when (val tryResult = parenthesized(input)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
                val content = contentGroup.content
                val delimiter = contentGroup.token
                val nested = when (val tryResult = parseTokenExpr(content, true)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
                val group1 = Group.new(Delimiter.Parenthesis, nested)
                group1.setSpan(delimiter.span.join())
                TokenTree.Group(group1)
            } else if (input.peek(Brace)) {
                val content1Group = when (val tryResult = braced(input)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
                val content1 = content1Group.content
                val delimiter1 = content1Group.token
                val nested1 = when (val tryResult = parseTokenExpr(content1, true)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
                val group2 = Group.new(Delimiter.Brace, nested1)
                group2.setSpan(delimiter1.span.join())
                TokenTree.Group(group2)
            } else if (input.peek(Bracket)) {
                val content2Group = when (val tryResult = bracketed(input)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
                val content2 = content2Group.content
                val delimiter2 = content2Group.token
                val nested2 = when (val tryResult = parseTokenExpr(content2, true)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
                val group3 = Group.new(Delimiter.Bracket, nested2)
                group3.setSpan(delimiter2.span.join())
                TokenTree.Group(group3)
            } else {
                when (val tryResult = input.parse(TokenTree::parse)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
            }
        tokens.push(token)
    }
    return RustResult.Ok(TokenStream.fromIter(tokens))
}
