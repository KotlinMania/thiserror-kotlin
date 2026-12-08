// port-lint: source fmt.rs
package io.github.kotlinmania.thiserror.impl.fmt

import io.github.kotlinmania.btree.BTreeSet
import io.github.kotlinmania.procmacro2.Delimiter
import io.github.kotlinmania.procmacro2.TokenStream
import io.github.kotlinmania.procmacro2.TokenTree
import io.github.kotlinmania.quote.ToTokens
import io.github.kotlinmania.quote.formatIdent
import io.github.kotlinmania.quote.quote
import io.github.kotlinmania.quote.quoteSpanned
import io.github.kotlinmania.rustlang.alloc.string.RustAllocString
import io.github.kotlinmania.rustlang.alloc.vec.Vec
import io.github.kotlinmania.rustlang.alloc.vec.new
import io.github.kotlinmania.rustlang.core.clone.clone
import io.github.kotlinmania.rustlang.core.slice.splitAt
import io.github.kotlinmania.rustlang.core.str.rustChars
import io.github.kotlinmania.syn.Expr
import io.github.kotlinmania.syn.Ident
import io.github.kotlinmania.syn.IdentExt
import io.github.kotlinmania.syn.Index
import io.github.kotlinmania.syn.LitStr
import io.github.kotlinmania.syn.ParseStream
import io.github.kotlinmania.syn.Parser
import io.github.kotlinmania.syn.Speculative
import io.github.kotlinmania.syn.Token
import io.github.kotlinmania.syn.parse.Error
import io.github.kotlinmania.syn.parse.Result
import io.github.kotlinmania.syn.parse2
import io.github.kotlinmania.thiserror.impl.ast.ContainerKind
import io.github.kotlinmania.thiserror.impl.ast.Field
import io.github.kotlinmania.thiserror.impl.attr.Display
import io.github.kotlinmania.thiserror.impl.attr.Trait
import io.github.kotlinmania.thiserror.impl.scanexpr.scanExpr
import io.github.kotlinmania.thiserror.impl.unraw.IdentUnraw
import io.github.kotlinmania.thiserror.impl.unraw.MemberUnraw
import io.github.kotlinmania.rustlang.core.result.Result as RustResult

public fun Display.expandShorthand(fields: List<Field>, container: ContainerKind): Result<Unit> {
    val rawArgs = this.args.clone()
    val structVal = ::explicitNamedArgs.parse2(rawArgs).unwrap()
    val userNamedArgs = structVal.named
    val firstUnnamed = structVal.firstUnnamed
    val memberIndex = mutableMapOf()
    var extraPositionalArgumentsAllowed = true
    for ((i, field) in fields.mapIndexed { index, item -> Pair(index, item) }) {
        memberIndex.put(field.member, i)
        extraPositionalArgumentsAllowed = extraPositionalArgumentsAllowed and when (field.member) {
            is MemberUnraw.Named -> true
            else -> false
        }
    }
    val span = this.fmt.span()
    val fmt = this.fmt.value()
    var read = fmt
    val out = RustAllocString.new()
    var hasBonusDisplay = false
    var infiniteRecursive = false
    val impliedBounds = BTreeSet.new()
    val bindings = Vec.new()
    val macroNamedArgs = BTreeSet.new()
    this.requiresFmtMachinery = this.requiresFmtMachinery || fmt.contains('}')
    while (true) {
        val matchVal1 = read.indexOf('{').takeIf { it >= 0 }
        if (matchVal1 == null) break
        val brace = matchVal1
        this.requiresFmtMachinery = true
        out.pushStr(read.substring(0 until brace + 1))
        read = read.substring(brace + 1)
        if (read.startsWith('{')) {
            out.push('{')
            read = read.substring(1)
            continue
        }
        val next1 =
            when (val matchVal2 = read.rustChars().next()) {
                null -> { return RustResult.Ok(Unit) }
                else -> {
                    val next = matchVal2
                    next
                }
            }
        val member =
            when (next1) {
                in '0'..'9' -> {
                    val int = takeInt(read)
                    if (!extraPositionalArgumentsAllowed) {
                        if (firstUnnamed != null) {
                            val firstUnnamed1 = firstUnnamed
                            val msg = RustAllocString.from("ambiguous reference to positional arguments by number in a $container; change this to a named argument")
                            return RustResult.Err(Error.newSpanned(firstUnnamed1, msg))
                        }
                    }
                    run {
                        val matchVal3 = (int.toUIntOrNull()?.let { RustResult.Ok<UInt, String>(it) } ?: RustResult.Err<UInt, String>("failed to parse UInt"))
                        when (matchVal3) { is RustResult.Ok -> {
                            val index = matchVal3.okValue()
                            MemberUnraw.Unnamed(Index(index = index, span = span))
                        }; is RustResult.Err -> {
                            return RustResult.Ok(Unit)
                        } }
                    }
                }
                in 'a'..'z', in 'A'..'Z', '_' -> {
                    if (read.startsWith("r#")) {
                        continue
                    }
                    val repr = takeIdent(read)
                    if (repr == "_") {
                        // Invalid. Let rustc produce the diagnostic.
                        out.pushStr(repr)
                        continue
                    }
                    val ident = IdentUnraw.new(Ident.new(repr, span))
                    if (userNamedArgs.contains(ident)) {
                        // Refers to a named argument written by the user, not to field.
                        out.pushStr(repr)
                        continue
                    }
                    MemberUnraw.Named(ident)
                }
                else -> { continue }
            }
        val endSpec1 =
            when (val matchVal4 = read.indexOf('}').takeIf { it >= 0 }) {
                null -> { return RustResult.Ok(Unit) }
                else -> {
                    val endSpec = matchVal4
                    endSpec
                }
            }
        var bonusDisplay = false
        val bound =
            run {
                val matchVal5 = read.substring(0 until endSpec1).rustChars().nextBack()
                when {
                    matchVal5 != null && matchVal5 == '?' -> Trait.Debug
                    matchVal5 != null && matchVal5 == 'o' -> Trait.Octal
                    matchVal5 != null && matchVal5 == 'x' -> Trait.LowerHex
                    matchVal5 != null && matchVal5 == 'X' -> Trait.UpperHex
                    matchVal5 != null && matchVal5 == 'p' -> Trait.Pointer
                    matchVal5 != null && matchVal5 == 'b' -> Trait.Binary
                    matchVal5 != null && matchVal5 == 'e' -> Trait.LowerExp
                    matchVal5 != null && matchVal5 == 'E' -> Trait.UpperExp
                    matchVal5 != null -> Trait.Display
                    else -> {
                        bonusDisplay = true
                        hasBonusDisplay = true
                        Trait.Display
                    }
                }
            }
        infiniteRecursive = infiniteRecursive or (member == "self" && bound == Trait.Display)
        val field2 =
            when (val matchVal6 = memberIndex.get(member)) {
                null -> {
                    out.pushStr(member.toString())
                    continue
                }
                else -> {
                    val field1 = matchVal6
                    field1
                }
            }
        impliedBounds.insert(Pair(field2, bound))
        val formatvarPrefix =
            if (bonusDisplay) {
                "__display"
            } else if (bound == Trait.Pointer) {
                "__pointer"
            } else {
                "__field"
            }
        var formatvar =
            IdentUnraw.new(when (member) {
                is MemberUnraw.Unnamed -> {
                    val (index1) = member
                    formatIdent("{}{}", formatvarPrefix, index1)
                }
                is MemberUnraw.Named -> {
                    val (ident1) = member
                    formatIdent("{}_{}", formatvarPrefix, ident1.toString())
                }
            })
        while (userNamedArgs.contains(formatvar)) {
            formatvar = IdentUnraw.new(formatIdent("_{}", formatvar.toString()))
        }
        formatvar.setSpan(span)
        out.pushStr(formatvar.toString())
        if (!macroNamedArgs.insert(formatvar.clone())) {
            // Already added to bindings by a previous use.
            continue
        }
        var bindingValue =
            when (member) {
                is MemberUnraw.Unnamed -> {
                    val (index2) = member
                    formatIdent("_{}", index2)
                }
                is MemberUnraw.Named -> {
                    val (ident2) = member
                    ident2.toLocal()
                }
            }
        bindingValue.setSpan(span.resolvedAt(fields[field2].member.span()))
        val wrappedBindingValue =
            if (bonusDisplay) {
                quoteSpanned(span, "`#`bindingValue . as_display ()", "bindingValue" to bindingValue)
            } else if (bound == Trait.Pointer) {
                quote(":: thiserror ::`#`private :: Var (`#`bindingValue )", "private" to private, "bindingValue" to bindingValue)
            } else {
                bindingValue.intoTokenStream()
            }
        bindings.push(Pair(formatvar.toLocal(), wrappedBindingValue))
    }
    out.pushStr(read)
    this.fmt = LitStr.new(out.asStr(), this.fmt.span())
    this.hasBonusDisplay = hasBonusDisplay
    this.infiniteRecursive = infiniteRecursive
    this.impliedBounds = impliedBounds
    this.bindings = bindings
    return RustResult.Ok(Unit)
}

public open class FmtArguments internal constructor(
    namedCtorArg: BTreeSet<IdentUnraw>,
    public var firstUnnamed: TokenStream?,
) {
    public var named: BTreeSet<IdentUnraw> = namedCtorArg
        internal set

    public companion object {
        public operator fun invoke(
            named: BTreeSet<IdentUnraw>,
            firstUnnamed: TokenStream?,
        ): FmtArguments = FmtArguments(
            namedCtorArg = named,
            firstUnnamed = firstUnnamed,
        )
    }
}

internal fun explicitNamedArgs(input: ParseStream): Result<FmtArguments> {
    val ahead = input.fork()
    when (val matchVal = tryExplicitNamedArgs(ahead)) {
        is RustResult.Ok -> {
            val set = matchVal.okValue()
            input.advanceTo(ahead)
            return RustResult.Ok(set)
        }
        else -> {}
    }
    val ahead1 = input.fork()
    when (val matchVal1 = fallbackExplicitNamedArgs(ahead1)) {
        is RustResult.Ok -> {
            val set1 = matchVal1.okValue()
            input.advanceTo(ahead1)
            return RustResult.Ok(set1)
        }
        else -> {}
    }
    input.parse<TokenStream>().unwrap()
    return RustResult.Ok(FmtArguments(named = BTreeSet.new(), firstUnnamed = null))
}

internal fun tryExplicitNamedArgs(input: ParseStream): Result<FmtArguments> {
    var synFull = null
    val args = FmtArguments(named = BTreeSet.new(), firstUnnamed = null)
    while (!input.isEmpty()) {
        when (val tryResult = input.parse(Comma::parse)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
        if (input.isEmpty()) {
            break
        }
        var beginUnnamed = null
        if (input.peek(Ident::peekAny) && input.peek2(Eq) && !input.peek2(EqEq)) {
            val ident: IdentUnraw = when (val tryResult = input.parse(IdentUnraw::parse)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
            when (val tryResult = input.parse(Eq::parse)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
            args.named.insert(ident)
        } else {
            beginUnnamed = input.fork()
        }
        val ahead = input.fork()
        if ((synFull ?: (isSynFull()).also { synFull = it }) && ahead.parse<Expr>().isOk()) {
            input.advanceTo(ahead)
        } else {
            when (val tryResult = scanExpr(input)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
        }
        if (beginUnnamed != null) {
            val beginUnnamed1 = beginUnnamed
            if (args.firstUnnamed == null) {
                args.firstUnnamed = between(beginUnnamed1, input)
            }
        }
    }
    return RustResult.Ok(args)
}

internal fun fallbackExplicitNamedArgs(input: ParseStream): Result<FmtArguments> {
    val args = FmtArguments(named = BTreeSet.new(), firstUnnamed = null)
    while (!input.isEmpty()) {
        if (input.peek(Comma) && input.peek2(Ident::peekAny) && input.peek3(Eq) && !input.peek3(EqEq)) {
            when (val tryResult = input.parse(Comma::parse)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
            val ident: IdentUnraw = when (val tryResult = input.parse(IdentUnraw::parse)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
            when (val tryResult = input.parse(Eq::parse)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
            args.named.insert(ident)
        } else {
            when (val tryResult = input.parse(TokenTree::parse)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
        }
    }
    return RustResult.Ok(args)
}

internal fun isSynFull(): Boolean {
    // Expr.Block contains syn.Block which contains Vec<syn.Stmt>. In the
    // current version of Syn, syn.Stmt is exhaustive and could only plausibly
    // represent `interface Trait ()` in Stmt.Item which contains syn.Item. Most
    // of the point of syn's non-"full" mode is to avoid compiling Item and the
    // entire expansive syntax tree it comprises. So the following expression
    // being parsed to Expr.Block is a reliable indication that "full" is
    // enabled.
    val test = quote("{ trait Trait {  }  }")
    return run {
        val matchVal = parse2(test)
        when {
            matchVal is RustResult.Ok && matchVal.okValue() is Expr.Verbatim -> false
            matchVal is RustResult.Err -> false
            matchVal is RustResult.Ok && matchVal.okValue() is Expr.Block -> true
            matchVal is RustResult.Ok -> error("unreachable")
            else -> error("unreachable")
        }
    }
}

internal fun takeInt(read: String): String {
    var read1 = read
    var intLen = 0
    for (ch in read1.rustChars()) {
        when (ch) {
            in '0'..'9' -> intLen += 1
            else -> { break }
        }
    }
    val (int, rest) = read1.splitAt(intLen)
    read1 = rest
    return int
}

internal fun takeIdent(read: String): String {
    var read1 = read
    var identLen = 0
    for (ch in read1.rustChars()) {
        when (ch) {
            in 'a'..'z', in 'A'..'Z', in '0'..'9', '_' -> identLen += 1
            else -> { break }
        }
    }
    val (ident, rest) = read1.splitAt(identLen)
    read1 = rest
    return ident
}

internal fun between(begin: ParseStream, end: ParseStream): TokenStream {
    val end1 = end.cursor()
    var cursor = begin.cursor()
    val tokens = TokenStream.new()
    while (cursor < end1) {
        val (tt, next) = cursor.tokenTree().unwrap()
        if (end1 < next) {
            when (val matchVal = cursor.group(Delimiter.None)) {
                null -> {}
                else -> {
                    val inside = matchVal.first
                    cursor = inside
                    continue
                }
            }
            if (tokens.isEmpty()) {
                tokens.extend(Iter.once(tt))
            }
            break
        }
        tokens.extend(Iter.once(tt))
        cursor = next
    }
    return tokens
}
