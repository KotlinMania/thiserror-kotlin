// port-lint: source generics.rs
package io.github.kotlinmania.thiserror.impl.generics

import io.github.kotlinmania.procmacro2.TokenStream
import io.github.kotlinmania.quote.ToTokens
import io.github.kotlinmania.rustlang.alloc.alloc.Global
import io.github.kotlinmania.rustlang.alloc.string.RustAllocString
import io.github.kotlinmania.rustlang.alloc.vec.Vec
import io.github.kotlinmania.rustlang.alloc.vec.new
import io.github.kotlinmania.rustlang.core.clone.clone
import io.github.kotlinmania.rustlang.core.mem.AddressableLocal
import io.github.kotlinmania.rustlang.core.mem.PrimitiveLayouts
import io.github.kotlinmania.rustlang.core.mem.RustMutableReference
import io.github.kotlinmania.rustlang.core.ptr.mutptr.write
import io.github.kotlinmania.rustlang.core.slice.asMutPtr
import io.github.kotlinmania.rustlang.std.collections.btreemap.Entry
import io.github.kotlinmania.syn.GenericArgument
import io.github.kotlinmania.syn.Generics
import io.github.kotlinmania.syn.Ident
import io.github.kotlinmania.syn.ParseQuote
import io.github.kotlinmania.syn.PathArguments
import io.github.kotlinmania.syn.Punctuated
import io.github.kotlinmania.syn.Token
import io.github.kotlinmania.syn.Type
import io.github.kotlinmania.syn.WhereClause
import io.github.kotlinmania.btree.BTreeMap as Map
import io.github.kotlinmania.btree.BTreeSet as Set

public open class ParamsInScope(
    public var names: Set<Ident>,
) {
    public open fun intersects(ty: Type): Boolean {
        val localStorageL20C8 = AddressableLocal(false, PrimitiveLayouts.BOOL)
        val found by localStorageL20C8
        crawl(this, ty, RustMutableReference(localStorageL20C8.asMutPtr(), localStorageL20C8.layout))
        return found
    }

    public companion object {
        public fun new(generics: Generics): ParamsInScope = ParamsInScope(names = generics.typeParams().map({ param -> param.ident }).toMutableSet())
    }
}

internal fun crawl(inScope: ParamsInScope, ty: Type, found: RustMutableReference<Boolean>) {
    val found1 = found
    if (ty is Type.Path) {
        val (ty1) = ty
        when (val matchVal = ty1.qself) {
            null -> {
                val front = ty1.path.segments.first()!!
                if (front.arguments == null && inScope.names.contains(front.ident)) {
                    (found1).write(true)
                }
            }
            else -> {
                val qself = matchVal
                crawl(inScope, qself.ty, found1)
            }
        }
        for (segment in ty1.path.segments) {
            when (val matchVal1 = segment.arguments) {
                is PathArguments.AngleBracketed -> {
                    val (arguments) = matchVal1
                    for (arg in arguments.args) {
                        if (arg is GenericArgument.Type) {
                            val (ty2) = arg
                            crawl(inScope, ty2, found1)
                        }
                    }
                }
                else -> {}
            }
        }
    }
}

public open class InferredBounds internal constructor(
    boundsCtorArg: Map<RustAllocString, Pair<Set<RustAllocString>, Punctuated<TokenStream, Plus>>>,
    orderCtorArg: Vec<TokenStream, Global>,
) {
    public var bounds: Map<RustAllocString, Pair<Set<RustAllocString>, Punctuated<TokenStream, Plus>>> = boundsCtorArg
        internal set

    public var order: Vec<TokenStream, Global> = orderCtorArg
        internal set

    public open fun insert(ty: ToTokens, bound: ToTokens) {
        val ty1 = ty.toTokenStream()
        val bound1 = bound.toTokenStream()
        val entry = this.bounds.entry(ty1.toString())
        if (entry is Entry.Vacant) {
            this.order.push(ty1)
        }
        val (set, tokens) = entry.orDefault()
        if (set.insert(bound1.toString())) {
            tokens.push(bound1)
        }
    }

    public open fun augmentWhereClause(generics: Generics): WhereClause {
        val generics1 = generics.clone()
        val whereClause = generics1.makeWhereClause()
        for (ty in this.order) {
            val (set, bounds) = this.bounds[ty.toString()]
            whereClause.predicates.push(parseQuote("`#`ty : `#`bounds", "ty" to ty, "bounds" to bounds))
        }
        return generics1.whereClause.unwrap()
    }

    public companion object {
        public operator fun invoke(
            bounds: Map<RustAllocString, Pair<Set<RustAllocString>, Punctuated<TokenStream, Plus>>>,
            order: Vec<TokenStream, Global>,
        ): InferredBounds = InferredBounds(
            boundsCtorArg = bounds,
            orderCtorArg = order,
        )

        public fun new(): InferredBounds = InferredBounds(bounds = Map.new(), order = Vec.new())
    }
}
