// port-lint: source expand.rs
package io.github.kotlinmania.thiserror.impl.expand

import io.github.kotlinmania.procmacro2.Ident
import io.github.kotlinmania.procmacro2.Span
import io.github.kotlinmania.procmacro2.TokenStream
import io.github.kotlinmania.quote.ToTokens
import io.github.kotlinmania.quote.formatIdent
import io.github.kotlinmania.quote.quote
import io.github.kotlinmania.quote.quoteSpanned
import io.github.kotlinmania.rustlang.alloc.vec.Vec
import io.github.kotlinmania.rustlang.core.clone.clone
import io.github.kotlinmania.rustlang.core.slice.len
import io.github.kotlinmania.rustlang.core.str.len
import io.github.kotlinmania.syn.DeriveInput
import io.github.kotlinmania.syn.GenericArgument
import io.github.kotlinmania.syn.PathArguments
import io.github.kotlinmania.syn.Result
import io.github.kotlinmania.syn.Token
import io.github.kotlinmania.syn.Type
import io.github.kotlinmania.thiserror.impl.ast.Enum
import io.github.kotlinmania.thiserror.impl.ast.Field
import io.github.kotlinmania.thiserror.impl.ast.Input
import io.github.kotlinmania.thiserror.impl.ast.Struct
import io.github.kotlinmania.thiserror.impl.attr.Display
import io.github.kotlinmania.thiserror.impl.attr.Trait
import io.github.kotlinmania.thiserror.impl.fallback.expand
import io.github.kotlinmania.thiserror.impl.generics.InferredBounds
import io.github.kotlinmania.thiserror.impl.prop.backtraceField
import io.github.kotlinmania.thiserror.impl.prop.distinctBacktraceField
import io.github.kotlinmania.thiserror.impl.prop.fromField
import io.github.kotlinmania.thiserror.impl.prop.hasBacktrace
import io.github.kotlinmania.thiserror.impl.prop.hasDisplay
import io.github.kotlinmania.thiserror.impl.prop.hasSource
import io.github.kotlinmania.thiserror.impl.prop.sourceField
import io.github.kotlinmania.thiserror.impl.prop.sourceSpan
import io.github.kotlinmania.thiserror.impl.unraw.MemberUnraw
import io.github.kotlinmania.thiserror.impl.valid.validate
import io.github.kotlinmania.btree.BTreeSet as Set
import io.github.kotlinmania.rustlang.core.result.Result as RustResult

public fun derive(input: DeriveInput): TokenStream =
    run {
        val matchVal = tryExpand(input)
        when (matchVal) { is RustResult.Ok -> {
            val expanded = matchVal.okValue()
            expanded
        }; is RustResult.Err -> {
            val error = matchVal.errValue()
            expand(input, error)
        } }
    }

internal fun tryExpand(input: DeriveInput): Result<TokenStream> {
    val input1 = when (val tryResult = Input.fromSyn(input)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
    when (val tryResult = input1.validate()) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
    return RustResult.Ok(when (input1) {
        is Input.Struct -> {
            val (input2) = input1
            implStruct(input2)
        }
        is Input.Enum -> {
            val (input3) = input1
            implEnum(input3)
        }
    })
}

internal fun implStruct(input: Struct): TokenStream {
    val ty = callSiteIdent(input.ident)
    val (implGenerics, tyGenerics, whereClause) = input.generics.splitForImpl()
    val errorInferredBounds = InferredBounds.new()
    val sourceBody =
        when (val matchVal1 = input.attrs.transparent) {
            null -> {
                when (val matchVal = input.sourceField()) {
                    null -> {
                        null
                    }
                    else -> {
                        val sourceField = matchVal
                        val source = sourceField.member
                        if (sourceField.containsGeneric) {
                            val ty1 = unoptionalType(sourceField.ty)
                            errorInferredBounds.insert(ty1, quote(":: thiserror ::`#`private :: Error + 'static", "private" to private))
                        }
                        val asref =
                            if (typeIsOption(sourceField.ty)) {
                                quoteSpanned(source.span(), ". as_ref () ?")
                            } else {
                                null
                            }
                        val dynError = quoteSpanned(sourceField.sourceSpan(), "self .`#`source `#`asref . as_dyn_error ()", "source" to source, "asref" to asref)
                        quote(":: core :: option :: Option :: Some (`#`dynError )", "dynError" to dynError)
                    }
                }
            }
            else -> {
                val transparentAttr = matchVal1
                val onlyField = input.fields.get(0)
                if (onlyField.containsGeneric) {
                    errorInferredBounds.insert(onlyField.ty, quote(":: thiserror ::`#`private :: Error", "private" to private))
                }
                val member = onlyField.member
                quoteSpanned(transparentAttr.span, ":: thiserror ::`#`private :: Error :: source (self .`#`member . as_dyn_error () )", "private" to private, "member" to member)
            }
        }
    val sourceMethod =
        sourceBody.map({ body ->
            quote("fn source (& self ) -> :: core :: option :: Option <& (dyn :: thiserror ::`#`private :: Error + 'static ) > { use :: thiserror ::`#`private :: AsDynError as _ ; `#`body  }", "private" to private, "body" to body)
        })
    val provideMethod =
        input.backtraceField()?.let({ backtraceField ->
            val request = quote("request")
            val backtrace = backtraceField.member
            val body =
                when (val matchVal2 = input.sourceField()) {
                    null -> {
                        if (typeIsOption(backtraceField.ty)) {
                            quote("if let :: core :: option :: Option :: Some (backtrace ) = & self .`#`backtrace { `#`request . provide_ref ::<:: thiserror ::`#`private :: Backtrace > (backtrace ) ;  }", "backtrace" to backtrace, "request" to request, "private" to private)
                        } else {
                            quote("`#`request . provide_ref ::<:: thiserror ::`#`private :: Backtrace > (& self .`#`backtrace ) ;", "request" to request, "private" to private, "backtrace" to backtrace)
                        }
                    }
                    else -> {
                        val sourceField1 = matchVal2
                        val source1 = sourceField1.member
                        val sourceProvide =
                            if (typeIsOption(sourceField1.ty)) {
                                quoteSpanned(source1.span(), "if let :: core :: option :: Option :: Some (source ) = & self .`#`source1 { source . thiserror_provide (`#`request ) ;  }", "source1" to source1, "request" to request)
                            } else {
                                quoteSpanned(source1.span(), "self .`#`source1 . thiserror_provide (`#`request ) ;", "source1" to source1, "request" to request)
                            }
                        val selfProvide =
                            if (source1 == backtrace) {
                                null
                            } else if (typeIsOption(backtraceField.ty)) {
                                quote("if let :: core :: option :: Option :: Some (backtrace ) = & self .`#`backtrace { `#`request . provide_ref ::<:: thiserror ::`#`private :: Backtrace > (backtrace ) ;  }", "backtrace" to backtrace, "request" to request, "private" to private)
                            } else {
                                quote("`#`request . provide_ref ::<:: thiserror ::`#`private :: Backtrace > (& self .`#`backtrace ) ;", "request" to request, "private" to private, "backtrace" to backtrace)
                            }
                        quote("use :: thiserror ::`#`private :: ThiserrorProvide as _ ; `#`sourceProvide `#`selfProvide", "private" to private, "sourceProvide" to sourceProvide, "selfProvide" to selfProvide)
                    }
                }
            quote("fn provide <'_request > (&'_request self , `#`request : & mut :: core :: error :: Request <'_request > ) { `#`body  }", "request" to request, "body" to body)
        })
    val displayImpliedBounds = Set.new()
    val displayBody =
        if (input.attrs.transparent != null) {
            val onlyField1 = input.fields.get(0).member
            displayImpliedBounds.insert(Pair(0, Trait.Display))
            quote(":: core :: fmt :: Display :: fmt (& self .`#`onlyField1 , __formatter )", "onlyField1" to onlyField1)
        } else when (val matchVal2 = input.attrs.display) {
            null -> {
                null
            }
            else -> {
                val display = matchVal2
                displayImpliedBounds.cloneFrom(display.impliedBounds)
                val useAsDisplay = useAsDisplay(display.hasBonusDisplay)
                val pat = fieldsPat(input.fields)
                quote("`#`useAsDisplay `#`[allow (unused_variables , deprecated ) ] let Self `#`pat = self ; `#`display", "useAsDisplay" to useAsDisplay, "pat" to pat, "display" to display)
            }
        }
    val displayImpl =
        displayBody.map({ body ->
            var displayInferredBounds = InferredBounds.new()
            for ((field, bound) in displayImpliedBounds) {
                val field1 = input.fields.get(field)
                if (field1.containsGeneric) {
                    displayInferredBounds.insert(field1.ty, bound)
                }
            }
            val displayWhereClause = displayInferredBounds.augmentWhereClause(input.generics)
            quote("`#`[allow (unused_qualifications ) ] `#`[automatically_derived ] impl `#`implGenerics :: core :: fmt :: Display for `#`ty `#`tyGenerics `#`displayWhereClause { `#`[allow (clippy :: used_underscore_binding ) ] fn fmt (& self , __formatter : & mut :: core :: fmt :: Formatter ) -> :: core :: fmt :: Result { `#`body  }  }", "implGenerics" to implGenerics, "ty" to ty, "tyGenerics" to tyGenerics, "displayWhereClause" to displayWhereClause, "body" to body)
        })
    val fromImpl =
        input.fromField()?.let({ fromField ->
            val span = fromField.attrs.from!!.span
            val backtraceField = input.distinctBacktraceField()
            val from = unoptionalType(fromField.ty)
            val sourceVar = Ident.new("source", span)
            val body = fromInitializer(fromField, backtraceField, sourceVar)
            val fromFunction = quote("fn from (`#`sourceVar : `#`from ) -> Self { `#`ty `#`body  }", "sourceVar" to sourceVar, "from" to from, "ty" to ty, "body" to body)
            val fromImpl = quoteSpanned(span, "`#`[automatically_derived ] impl `#`implGenerics :: core :: convert :: From <`#`from > for `#`ty `#`tyGenerics `#`whereClause { `#`fromFunction  }", "implGenerics" to implGenerics, "from" to from, "ty" to ty, "tyGenerics" to tyGenerics, "whereClause" to whereClause, "fromFunction" to fromFunction)
            val lintAllows =
                if (input.generics.lifetimes().next() != null) {
                    quote("clippy :: elidable_lifetime_names , clippy :: needless_lifetimes ,")
                } else {
                    null
                }
            quote("`#`[allow (deprecated , unused_qualifications , `#`lintAllows ) ] `#`fromImpl", "lintAllows" to lintAllows, "fromImpl" to fromImpl)
        })
    if (input.generics.typeParams().next() != null) {
        val selfToken = SelfType.default()
        errorInferredBounds.insert(selfToken, Trait.Debug)
        errorInferredBounds.insert(selfToken, Trait.Display)
    }
    val errorWhereClause = errorInferredBounds.augmentWhereClause(input.generics)
    return quote("`#`[allow (unused_qualifications ) ] `#`[automatically_derived ] impl `#`implGenerics :: thiserror ::`#`private :: Error for `#`ty `#`tyGenerics `#`errorWhereClause { `#`sourceMethod `#`provideMethod  } `#`displayImpl `#`fromImpl", "implGenerics" to implGenerics, "private" to private, "ty" to ty, "tyGenerics" to tyGenerics, "errorWhereClause" to errorWhereClause, "sourceMethod" to sourceMethod, "provideMethod" to provideMethod, "displayImpl" to displayImpl, "fromImpl" to fromImpl)
}

internal fun implEnum(input: Enum): TokenStream {
    val ty = callSiteIdent(input.ident)
    val (implGenerics, tyGenerics, whereClause) = input.generics.splitForImpl()
    val errorInferredBounds = InferredBounds.new()
    val sourceMethod =
        if (input.hasSource()) {
            val arms =
                input.variants.map({ variant ->
                    val ident = variant.ident
                    when (val matchVal1 = variant.attrs.transparent) {
                        null -> {
                            when (val matchVal = variant.sourceField()) {
                                null -> {
                                    quote("`#`ty ::`#`ident { ..  } => :: core :: option :: Option :: None ,", "ty" to ty, "ident" to ident)
                                }
                                else -> {
                                    val sourceField = matchVal
                                    val source = sourceField.member
                                    if (sourceField.containsGeneric) {
                                        val ty1 = unoptionalType(sourceField.ty)
                                        errorInferredBounds.insert(ty1, quote(":: thiserror ::`#`private :: Error + 'static", "private" to private))
                                    }
                                    val asref =
                                        if (typeIsOption(sourceField.ty)) {
                                            quoteSpanned(source.span(), ". as_ref () ?")
                                        } else {
                                            null
                                        }
                                    val varsource = quote("source")
                                    val dynError = quoteSpanned(sourceField.sourceSpan(), "`#`varsource `#`asref . as_dyn_error ()", "varsource" to varsource, "asref" to asref)
                                    quote("`#`ty ::`#`ident { `#`source : `#`varsource , ..  } => :: core :: option :: Option :: Some (`#`dynError ) ,", "ty" to ty, "ident" to ident, "source" to source, "varsource" to varsource, "dynError" to dynError)
                                }
                            }
                        }
                        else -> {
                            val transparentAttr = matchVal1
                            val onlyField = variant.fields.get(0)
                            if (onlyField.containsGeneric) {
                                errorInferredBounds.insert(onlyField.ty, quote(":: thiserror ::`#`private :: Error", "private" to private))
                            }
                            val member = onlyField.member
                            val source1 = quoteSpanned(transparentAttr.span, ":: thiserror ::`#`private :: Error :: source (transparent . as_dyn_error () )", "private" to private)
                            quote("`#`ty ::`#`ident { `#`member : transparent  } => `#`source1 ,", "ty" to ty, "ident" to ident, "member" to member, "source1" to source1)
                        }
                    }
                })
            quote("fn source (& self ) -> :: core :: option :: Option <& (dyn :: thiserror ::`#`private :: Error + 'static ) > { use :: thiserror ::`#`private :: AsDynError as _ ; `#`[allow (deprecated ) ] match self { `#`arms  }  }", "private" to private, "arms" to arms)
        } else {
            null
        }
    val provideMethod =
        if (input.hasBacktrace()) {
            val request = quote("request")
            val arms1 =
                input.variants.map({ variant ->
                    val ident = variant.ident
                    run {
                        val matchVal = Pair(variant.backtraceField(), variant.sourceField())
                        when {
                            matchVal.first != null && matchVal.second != null && matchVal.first!!.attrs.backtrace == null -> {
                                val backtraceField = matchVal.first!!
                                val sourceField = matchVal.second!!
                                val backtrace = backtraceField.member
                                val source = sourceField.member
                                val varsource = quote("source")
                                val sourceProvide =
                                    if (typeIsOption(sourceField.ty)) {
                                        quoteSpanned(source.span(), "if let :: core :: option :: Option :: Some (source ) = `#`varsource { source . thiserror_provide (`#`request ) ;  }", "varsource" to varsource, "request" to request)
                                    } else {
                                        quoteSpanned(source.span(), "`#`varsource . thiserror_provide (`#`request ) ;", "varsource" to varsource, "request" to request)
                                    }
                                val selfProvide =
                                    if (typeIsOption(backtraceField.ty)) {
                                        quote("if let :: core :: option :: Option :: Some (backtrace ) = backtrace { `#`request . provide_ref ::<:: thiserror ::`#`private :: Backtrace > (backtrace ) ;  }", "request" to request, "private" to private)
                                    } else {
                                        quote("`#`request . provide_ref ::<:: thiserror ::`#`private :: Backtrace > (backtrace ) ;", "request" to request, "private" to private)
                                    }
                                quote("`#`ty ::`#`ident { `#`backtrace : backtrace , `#`source : `#`varsource , ..  } => { use :: thiserror ::`#`private :: ThiserrorProvide as _ ; `#`sourceProvide `#`selfProvide  }", "ty" to ty, "ident" to ident, "backtrace" to backtrace, "source" to source, "varsource" to varsource, "private" to private, "sourceProvide" to sourceProvide, "selfProvide" to selfProvide)
                            }
                            matchVal.first != null && matchVal.second != null && matchVal.first!!.member == matchVal.second!!.member -> {
                                val backtraceField1 = matchVal.first!!
                                val sourceField1 = matchVal.second!!
                                val backtrace1 = backtraceField1.member
                                val varsource1 = quote("source")
                                val sourceProvide1 =
                                    if (typeIsOption(sourceField1.ty)) {
                                        quoteSpanned(backtrace1.span(), "if let :: core :: option :: Option :: Some (source ) = `#`varsource1 { source . thiserror_provide (`#`request ) ;  }", "varsource1" to varsource1, "request" to request)
                                    } else {
                                        quoteSpanned(backtrace1.span(), "`#`varsource1 . thiserror_provide (`#`request ) ;", "varsource1" to varsource1, "request" to request)
                                    }
                                quote("`#`ty ::`#`ident { `#`backtrace1 : `#`varsource1 , ..  } => { use :: thiserror ::`#`private :: ThiserrorProvide as _ ; `#`sourceProvide1  }", "ty" to ty, "ident" to ident, "backtrace1" to backtrace1, "varsource1" to varsource1, "private" to private, "sourceProvide1" to sourceProvide1)
                            }
                            matchVal.first != null -> {
                                val backtraceField2 = matchVal.first!!
                                val backtrace2 = backtraceField2.member
                                val body =
                                    if (typeIsOption(backtraceField2.ty)) {
                                        quote("if let :: core :: option :: Option :: Some (backtrace ) = backtrace { `#`request . provide_ref ::<:: thiserror ::`#`private :: Backtrace > (backtrace ) ;  }", "request" to request, "private" to private)
                                    } else {
                                        quote("`#`request . provide_ref ::<:: thiserror ::`#`private :: Backtrace > (backtrace ) ;", "request" to request, "private" to private)
                                    }
                                quote("`#`ty ::`#`ident { `#`backtrace2 : backtrace , ..  } => { `#`body  }", "ty" to ty, "ident" to ident, "backtrace2" to backtrace2, "body" to body)
                            }
                            else -> quote("`#`ty ::`#`ident { ..  } => {  }", "ty" to ty, "ident" to ident)
                        }
                    }
                })
            quote("fn provide <'_request > (&'_request self , `#`request : & mut :: core :: error :: Request <'_request > ) { `#`[allow (deprecated ) ] match self { `#`arms1  }  }", "request" to request, "arms1" to arms1)
        } else {
            null
        }
    val displayImpl =
        if (input.hasDisplay()) {
            val displayInferredBounds = InferredBounds.new()
            val hasBonusDisplay =
                input.variants.any({ v ->
                    (v.attrs.display?.let({ display -> display.hasBonusDisplay }) ?: false)
                })
            val useAsDisplay = useAsDisplay(hasBonusDisplay)
            val voidDeref =
                if (input.variants.isEmpty()) {
                    quote("*")
                } else {
                    null
                }
            val arms2 =
                input.variants.map({ variant ->
                    var displayImpliedBounds = Set.new()
                    val display1 =
                        when (val matchVal2 = variant.attrs.display) {
                            null -> {
                                when (val matchVal1 = variant.attrs.fmt) {
                                    null -> {
                                        val onlyField =
                                            when (val matchVal = variant.fields.get(0).member) {
                                                is MemberUnraw.Named -> {
                                                    val (ident) = matchVal
                                                    ident.toLocal()
                                                }
                                                is MemberUnraw.Unnamed -> {
                                                    val (index) = matchVal
                                                    formatIdent("_{}", index)
                                                }
                                            }
                                        displayImpliedBounds.insert(Pair(0, Trait.Display))
                                        quote(":: core :: fmt :: Display :: fmt (`#`onlyField , __formatter )", "onlyField" to onlyField)
                                    }
                                    else -> {
                                        val fmt = matchVal1
                                        val fmtPath = fmt.path
                                        val vars =
                                            variant.fields.map({ field -> when (val matchVal2 = field.member) {
                                                is MemberUnraw.Named -> {
                                                    val (ident1) = matchVal2
                                                    ident1.toLocal()
                                                }
                                                is MemberUnraw.Unnamed -> {
                                                    val (index1) = matchVal2
                                                    formatIdent("_{}", index1)
                                                }
                                            } })
                                        quote("`#`fmtPath (`#`vars , __formatter )", "fmtPath" to fmtPath, "vars" to vars)
                                    }
                                }
                            }
                            else -> {
                                val display = matchVal2
                                displayImpliedBounds.cloneFrom(display.impliedBounds)
                                display.toTokenStream()
                            }
                        }
                    for ((field, bound) in displayImpliedBounds) {
                        val field1 = variant.fields.get(field)
                        if (field1.containsGeneric) {
                            displayInferredBounds.insert(field1.ty, bound)
                        }
                    }
                    val ident1 = variant.ident
                    val pat = fieldsPat(variant.fields)
                    quote("`#`ty ::`#`ident1 `#`pat => `#`display1", "ty" to ty, "ident1" to ident1, "pat" to pat, "display1" to display1)
                })
            val arms3 = Vec.from(arms2.toList())
            val displayWhereClause = displayInferredBounds.augmentWhereClause(input.generics)
            quote("`#`[allow (unused_qualifications ) ] `#`[automatically_derived ] impl `#`implGenerics :: core :: fmt :: Display for `#`ty `#`tyGenerics `#`displayWhereClause { fn fmt (& self , __formatter : & mut :: core :: fmt :: Formatter ) -> :: core :: fmt :: Result { `#`useAsDisplay `#`[allow (unused_variables , deprecated , clippy :: used_underscore_binding ) ] match `#`voidDeref self { `#`arms3 ,  }  }  }", "implGenerics" to implGenerics, "ty" to ty, "tyGenerics" to tyGenerics, "displayWhereClause" to displayWhereClause, "useAsDisplay" to useAsDisplay, "voidDeref" to voidDeref, "arms3" to arms3)
        } else {
            null
        }
    val fromImpls =
        input.variants.mapNotNull(closure@{ variant ->
            val fromField = (variant.fromField() ?: return@closure null)
            val span = fromField.attrs.from!!.span
            val backtraceField = variant.distinctBacktraceField()
            val variant1 = variant.ident
            val from = unoptionalType(fromField.ty)
            val sourceVar = Ident.new("source", span)
            val body = fromInitializer(fromField, backtraceField, sourceVar)
            val fromFunction = quote("fn from (`#`sourceVar : `#`from ) -> Self { `#`ty ::`#`variant1 `#`body  }", "sourceVar" to sourceVar, "from" to from, "ty" to ty, "variant1" to variant1, "body" to body)
            val fromImpl = quoteSpanned(span, "`#`[automatically_derived ] impl `#`implGenerics :: core :: convert :: From <`#`from > for `#`ty `#`tyGenerics `#`whereClause { `#`fromFunction  }", "implGenerics" to implGenerics, "from" to from, "ty" to ty, "tyGenerics" to tyGenerics, "whereClause" to whereClause, "fromFunction" to fromFunction)
            val lintAllows =
                if (input.generics.lifetimes().next() != null) {
                    quote("clippy :: elidable_lifetime_names , clippy :: needless_lifetimes ,")
                } else {
                    null
                }
            quote("`#`[allow (deprecated , unused_qualifications , `#`lintAllows ) ] `#`fromImpl", "lintAllows" to lintAllows, "fromImpl" to fromImpl)
        })
    if (input.generics.typeParams().next() != null) {
        val selfToken = SelfType.default()
        errorInferredBounds.insert(selfToken, Trait.Debug)
        errorInferredBounds.insert(selfToken, Trait.Display)
    }
    val errorWhereClause = errorInferredBounds.augmentWhereClause(input.generics)
    return quote("`#`[allow (unused_qualifications ) ] `#`[automatically_derived ] impl `#`implGenerics :: thiserror ::`#`private :: Error for `#`ty `#`tyGenerics `#`errorWhereClause { `#`sourceMethod `#`provideMethod  } `#`displayImpl `#`fromImpls", "implGenerics" to implGenerics, "private" to private, "ty" to ty, "tyGenerics" to tyGenerics, "errorWhereClause" to errorWhereClause, "sourceMethod" to sourceMethod, "provideMethod" to provideMethod, "displayImpl" to displayImpl, "fromImpls" to fromImpls)
}

// Create an ident with which we can expand `implementation Trait for # ident ()` on a
// deprecated type without triggering deprecation warning on the generated impl.
public fun callSiteIdent(ident: Ident): Ident {
    val ident1 = ident.clone()
    ident1.setSpan(ident1.span().resolvedAt(Span.callSite()))
    return ident1
}

internal fun fieldsPat(fields: List<Field>): TokenStream {
    val members = fields.map({ field -> field.member }).peekable()
    return when (members.peek()) {
        is MemberUnraw.Named -> quote("{ `#`members ,*  }", "members" to members)
        is MemberUnraw.Unnamed -> {
            val vars =
                members.map({ member -> when (member) {
                    is MemberUnraw.Unnamed -> {
                        val (index) = member
                        formatIdent("_{}", index)
                    }
                    is MemberUnraw.Named -> error("unreachable")
                } })
            quote("(`#`vars ,* )", "vars" to vars)
        }
        null -> quote("{  }")
    }
}

internal fun useAsDisplay(needsAsDisplay: Boolean): TokenStream? =
    if (needsAsDisplay) {
        quote("use :: thiserror ::`#`private :: AsDisplay as _ ;", "private" to private)
    } else {
        null
    }

internal fun fromInitializer(fromField: Field, backtraceField: Field?, sourceVar: Ident): TokenStream {
    val fromMember = fromField.member
    val someSource =
        if (typeIsOption(fromField.ty)) {
            quote(":: core :: option :: Option :: Some (`#`sourceVar )", "sourceVar" to sourceVar)
        } else {
            quote("`#`sourceVar", "sourceVar" to sourceVar)
        }
    val backtrace =
        backtraceField?.let({ backtraceField1 ->
            val backtraceMember = backtraceField1.member
            if (typeIsOption(backtraceField1.ty)) {
                quote("`#`backtraceMember : :: core :: option :: Option :: Some (:: thiserror ::`#`private :: Backtrace :: capture () ) ,", "backtraceMember" to backtraceMember, "private" to private)
            } else {
                quote("`#`backtraceMember : :: core :: convert :: From :: from (:: thiserror ::`#`private :: Backtrace :: capture () ) ,", "backtraceMember" to backtraceMember, "private" to private)
            }
        })
    return quote("{ `#`fromMember : `#`someSource , `#`backtrace  }", "fromMember" to fromMember, "someSource" to someSource, "backtrace" to backtrace)
}

internal fun typeIsOption(ty: Type): Boolean = typeParameterOfOption(ty) != null

internal fun unoptionalType(ty: Type): TokenStream {
    val unoptional = (typeParameterOfOption(ty) ?: ty)
    return quote("`#`unoptional", "unoptional" to unoptional)
}

internal fun typeParameterOfOption(ty: Type): Type? {
    val path =
        when (ty) {
            is Type.Path -> {
                val (ty1) = ty
                ty1.path
            }
            else -> { return null }
        }
    val last = path.segments.last()!!
    if (last.ident != "Option") {
        return null
    }
    val bracketed1 =
        when (val matchVal = last.arguments) {
            is PathArguments.AngleBracketed -> {
                val (bracketed) = matchVal
                bracketed
            }
            else -> { return null }
        }
    if (bracketed1.args.len() != 1) {
        return null
    }
    return when (val matchVal1 = bracketed1.args[0]) {
        is GenericArgument.Type -> {
            val (arg) = matchVal1
            arg
        }
        else -> null
    }
}
