// port-lint: source scan_expr.rs
package io.github.kotlinmania.thiserror.impl.scanexpr

import io.github.kotlinmania.procmacro2.Delimiter
import io.github.kotlinmania.procmacro2.Ident
import io.github.kotlinmania.procmacro2.Spacing
import io.github.kotlinmania.procmacro2.TokenTree
import io.github.kotlinmania.rustlang.core.str.rustChars
import io.github.kotlinmania.syn.AngleBracketedGenericArguments
import io.github.kotlinmania.syn.BinOp
import io.github.kotlinmania.syn.Expr
import io.github.kotlinmania.syn.ExprPath
import io.github.kotlinmania.syn.Lifetime
import io.github.kotlinmania.syn.Lit
import io.github.kotlinmania.syn.ParseStream
import io.github.kotlinmania.syn.Token
import io.github.kotlinmania.syn.Type
import io.github.kotlinmania.syn.parse.Result
import io.github.kotlinmania.thiserror.impl.scanexpr.Action.*
import io.github.kotlinmania.thiserror.impl.scanexpr.Input.*
import io.github.kotlinmania.rustlang.core.result.Result as RustResult

public sealed class Input {
    public data class Keyword(public var value: String) : Input()
    public data class Punct(public var value: String) : Input()
    public data object ConsumeAny : Input()
    public data object ConsumeBinOp : Input()
    public data object ConsumeBrace : Input()
    public data object ConsumeDelimiter : Input()
    public data object ConsumeIdent : Input()
    public data object ConsumeLifetime : Input()
    public data object ConsumeLiteral : Input()
    public data object ConsumeNestedBrace : Input()
    public data object ExpectPath : Input()
    public data object ExpectTurbofish : Input()
    public data object ExpectType : Input()
    public data object CanBeginExpr : Input()
    public data object Otherwise : Input()
    public data object Empty : Input()
}

public sealed class Action {
    public data class SetState(public var value: List<Pair<Input, Action>>) : Action()
    public data object IncDepth : Action()
    public data object DecDepth : Action()
    public data object Finish : Action()
}

public var INIT: List<Pair<Input, Action>> = listOf(Pair(ConsumeDelimiter, SetState(POSTFIX)), Pair(Keyword("async"), SetState(ASYNC)), Pair(Keyword("break"), SetState(BREAK_LABEL)), Pair(Keyword("const"), SetState(CONST)), Pair(Keyword("continue"), SetState(CONTINUE)), Pair(Keyword("for"), SetState(FOR)), Pair(Keyword("if"), IncDepth), Pair(Keyword("let"), SetState(PATTERN)), Pair(Keyword("loop"), SetState(BLOCK)), Pair(Keyword("match"), IncDepth), Pair(Keyword("move"), SetState(CLOSURE)), Pair(Keyword("return"), SetState(RETURN)), Pair(Keyword("static"), SetState(CLOSURE)), Pair(Keyword("unsafe"), SetState(BLOCK)), Pair(Keyword("while"), IncDepth), Pair(Keyword("yield"), SetState(RETURN)), Pair(Keyword("_"), SetState(POSTFIX)), Pair(Punct("!"), SetState(INIT)), Pair(Punct("#"), SetState(listOf(Pair(ConsumeDelimiter, SetState(INIT))))), Pair(Punct("&"), SetState(REFERENCE)), Pair(Punct("*"), SetState(INIT)), Pair(Punct("-"), SetState(INIT)), Pair(Punct("..="), SetState(INIT)), Pair(Punct(".."), SetState(RANGE)), Pair(Punct("|"), SetState(CLOSURE_ARGS)), Pair(ConsumeLifetime, SetState(listOf(Pair(Punct(":"), SetState(INIT))))), Pair(ConsumeLiteral, SetState(POSTFIX)), Pair(ExpectPath, SetState(PATH)))

public var POSTFIX: List<Pair<Input, Action>> = listOf(Pair(Keyword("as"), SetState(listOf(Pair(ExpectType, SetState(POSTFIX))))), Pair(Punct("..="), SetState(INIT)), Pair(Punct(".."), SetState(RANGE)), Pair(Punct("."), SetState(DOT)), Pair(Punct("?"), SetState(POSTFIX)), Pair(ConsumeBinOp, SetState(INIT)), Pair(Punct("="), SetState(INIT)), Pair(ConsumeNestedBrace, SetState(IF_THEN)), Pair(ConsumeDelimiter, SetState(POSTFIX)), Pair(Empty, Finish))

public var ASYNC: List<Pair<Input, Action>> = listOf(Pair(Keyword("move"), SetState(ASYNC)), Pair(Punct("|"), SetState(CLOSURE_ARGS)), Pair(ConsumeBrace, SetState(POSTFIX)))

public var BLOCK: List<Pair<Input, Action>> = listOf(Pair(ConsumeBrace, SetState(POSTFIX)))

public var BREAK_LABEL: List<Pair<Input, Action>> = listOf(Pair(ConsumeLifetime, SetState(BREAK_VALUE)), Pair(Otherwise, SetState(BREAK_VALUE)))

public var BREAK_VALUE: List<Pair<Input, Action>> = listOf(Pair(ConsumeNestedBrace, SetState(IF_THEN)), Pair(CanBeginExpr, SetState(INIT)), Pair(Otherwise, SetState(POSTFIX)))

public var CLOSURE: List<Pair<Input, Action>> = listOf(Pair(Keyword("async"), SetState(CLOSURE)), Pair(Keyword("move"), SetState(CLOSURE)), Pair(Punct(","), SetState(CLOSURE)), Pair(Punct(">"), SetState(CLOSURE)), Pair(Punct("|"), SetState(CLOSURE_ARGS)), Pair(ConsumeLifetime, SetState(CLOSURE)))

public var CLOSURE_ARGS: List<Pair<Input, Action>> = listOf(Pair(Punct("|"), SetState(CLOSURE_RET)), Pair(ConsumeAny, SetState(CLOSURE_ARGS)))

public var CLOSURE_RET: List<Pair<Input, Action>> = listOf(Pair(Punct("->"), SetState(listOf(Pair(ExpectType, SetState(BLOCK))))), Pair(Otherwise, SetState(INIT)))

public var CONST: List<Pair<Input, Action>> = listOf(Pair(Punct("|"), SetState(CLOSURE_ARGS)), Pair(ConsumeBrace, SetState(POSTFIX)))

public var CONTINUE: List<Pair<Input, Action>> = listOf(Pair(ConsumeLifetime, SetState(POSTFIX)), Pair(Otherwise, SetState(POSTFIX)))

public var DOT: List<Pair<Input, Action>> = listOf(Pair(Keyword("await"), SetState(POSTFIX)), Pair(ConsumeIdent, SetState(METHOD)), Pair(ConsumeLiteral, SetState(POSTFIX)))

public var FOR: List<Pair<Input, Action>> = listOf(Pair(Punct("<"), SetState(CLOSURE)), Pair(Otherwise, SetState(PATTERN)))

public var IF_ELSE: List<Pair<Input, Action>> = listOf(Pair(Keyword("if"), SetState(INIT)), Pair(ConsumeBrace, DecDepth))

public var IF_THEN: List<Pair<Input, Action>> = listOf(Pair(Keyword("else"), SetState(IF_ELSE)), Pair(Otherwise, DecDepth))

public var METHOD: List<Pair<Input, Action>> = listOf(Pair(ExpectTurbofish, SetState(POSTFIX)))

public var PATH: List<Pair<Input, Action>> = listOf(Pair(Punct("!="), SetState(INIT)), Pair(Punct("!"), SetState(INIT)), Pair(ConsumeNestedBrace, SetState(IF_THEN)), Pair(Otherwise, SetState(POSTFIX)))

public var PATTERN: List<Pair<Input, Action>> = listOf(Pair(ConsumeDelimiter, SetState(PATTERN)), Pair(Keyword("box"), SetState(PATTERN)), Pair(Keyword("in"), IncDepth), Pair(Keyword("mut"), SetState(PATTERN)), Pair(Keyword("ref"), SetState(PATTERN)), Pair(Keyword("_"), SetState(PATTERN)), Pair(Punct("!"), SetState(PATTERN)), Pair(Punct("&"), SetState(PATTERN)), Pair(Punct("..="), SetState(PATTERN)), Pair(Punct(".."), SetState(PATTERN)), Pair(Punct("="), SetState(INIT)), Pair(Punct("@"), SetState(PATTERN)), Pair(Punct("|"), SetState(PATTERN)), Pair(ConsumeLiteral, SetState(PATTERN)), Pair(ExpectPath, SetState(PATTERN)))

public var RANGE: List<Pair<Input, Action>> = listOf(Pair(Punct("..="), SetState(INIT)), Pair(Punct(".."), SetState(RANGE)), Pair(Punct("."), SetState(DOT)), Pair(ConsumeNestedBrace, SetState(IF_THEN)), Pair(Empty, Finish), Pair(Otherwise, SetState(INIT)))

public var RAW: List<Pair<Input, Action>> = listOf(Pair(Keyword("const"), SetState(INIT)), Pair(Keyword("mut"), SetState(INIT)), Pair(Otherwise, SetState(POSTFIX)))

public var REFERENCE: List<Pair<Input, Action>> = listOf(Pair(Keyword("mut"), SetState(INIT)), Pair(Keyword("raw"), SetState(RAW)), Pair(Otherwise, SetState(INIT)))

public var RETURN: List<Pair<Input, Action>> = listOf(Pair(CanBeginExpr, SetState(INIT)), Pair(Otherwise, SetState(POSTFIX)))

public fun scanExpr(input: ParseStream): Result<Unit> {
    var state = INIT.asSlice()
    var depth = 0
    while (true) {
        for (rule in state) {
            if (when (val matchVal = rule.first) {
                is Input.Keyword -> {
                    val (expected) = matchVal
                    when (val tryResult = input.step({ cursor -> run {
                        val matchVal1 = cursor.ident()
                        when {
                            matchVal1 != null && matchVal1.first == expected -> {
                                val rest = matchVal1.second
                                RustResult.Ok(Pair(true, rest))
                            }
                            else -> RustResult.Ok(Pair(false, cursor))
                        }
                    } })) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
                }
                is Input.Punct -> {
                    val (expected1) = matchVal
                    kotlin.run { val tryResult = input.step(closure@{ cursor ->
                        val begin = cursor
                        var cursor1 = begin
                        for ((i, ch) in expected1.rustChars().enumerate()) {
                            run {
                                val matchVal1 = cursor1.punct()
                                when {
                                    matchVal1 != null && matchVal1.first.asChar() != ch -> { break }
                                    matchVal1 != null && i == expected1.length - 1 -> {
                                        val rest = matchVal1.second
                                        return@closure RustResult.Ok(Pair(true, rest))
                                    }
                                    matchVal1 != null && matchVal1.first.spacing() == Spacing.Joint -> {
                                        val rest1 = matchVal1.second
                                        cursor1 = rest1
                                    }
                                    else -> { break }
                                }
                            }
                        }
                        RustResult.Ok(Pair(false, begin))
                    }); when (tryResult) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) } }
                }
                Input.ConsumeAny -> when (val tryResult = input.parse<TokenTree?>()) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) } != null
                Input.ConsumeBinOp -> input.parse(BinOp::parse).isOk()
                Input.ConsumeBrace, Input.ConsumeNestedBrace -> {
                    (when (rule.first) {
                        Input.ConsumeBrace -> true
                        else -> false
                    } || depth > 0) &&
                        when (val tryResult = input.step({ cursor -> when (val matchVal1 = cursor.group(Delimiter.Brace)) {
                            null -> RustResult.Ok(Pair(false, cursor))
                            else -> {
                                val rest = matchVal1.third
                                RustResult.Ok(Pair(true, rest))
                            }
                        } })) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
                }
                Input.ConsumeDelimiter -> when (val tryResult = input.step({ cursor -> when (val matchVal1 = cursor.anyGroup()) {
                    null -> RustResult.Ok(Pair(false, cursor))
                    else -> {
                        val rest = matchVal1[3]
                        RustResult.Ok(Pair(true, rest))
                    }
                } })) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
                Input.ConsumeIdent -> when (val tryResult = (if (input.peek(Ident)) input.parse(Ident::parse) else RustResult.Ok(null))) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) } != null
                Input.ConsumeLifetime -> when (val tryResult = (if (input.peek(Lifetime)) input.parse(Lifetime::parse) else RustResult.Ok(null))) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) } != null
                Input.ConsumeLiteral -> when (val tryResult = (if (input.peek(Lit)) input.parse(Lit::parse) else RustResult.Ok(null))) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) } != null
                Input.ExpectPath -> {
                    when (val tryResult = input.parse(ExprPath::parse)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
                    true
                }
                Input.ExpectTurbofish -> {
                    if (input.peek(PathSep)) {
                        when (val tryResult = input.parse(AngleBracketedGenericArguments::parse)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
                    }
                    true
                }
                Input.ExpectType -> {
                    when (val tryResult = Type.withoutPlus(input)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
                    true
                }
                Input.CanBeginExpr -> Expr.peek(input)
                Input.Otherwise -> true
                Input.Empty -> input.isEmpty() || input.peek(Comma)
            }) {
                state = when (val matchVal1 = rule.second) {
                    is Action.SetState -> {
                        val (next) = matchVal1
                        next
                    }
                    Action.IncDepth -> Pair(depth += 1, INIT).second
                    Action.DecDepth -> Pair(depth -= 1, POSTFIX).second
                    Action.Finish -> {
                        return if (depth == 0) {
                        RustResult.Ok(Unit)
                    } else {
                        break
                    }
                    }
                }
                continue
            }
        }
        return RustResult.Err(input.error("unsupported expression"))
    }
}
