// port-lint: source ast.rs
package io.github.kotlinmania.thiserror.impl.ast

import io.github.kotlinmania.procmacro2.Span
import io.github.kotlinmania.rustlang.alloc.alloc.Global
import io.github.kotlinmania.rustlang.alloc.vec.Vec
import io.github.kotlinmania.rustlang.core.clone.clone
import io.github.kotlinmania.syn.Data
import io.github.kotlinmania.syn.DataEnum
import io.github.kotlinmania.syn.DataStruct
import io.github.kotlinmania.syn.DeriveInput
import io.github.kotlinmania.syn.Error
import io.github.kotlinmania.syn.Fields
import io.github.kotlinmania.syn.Generics
import io.github.kotlinmania.syn.Ident
import io.github.kotlinmania.syn.Index
import io.github.kotlinmania.syn.Result
import io.github.kotlinmania.syn.Type
import io.github.kotlinmania.thiserror.impl.attr.Attrs
import io.github.kotlinmania.thiserror.impl.attr.get
import io.github.kotlinmania.thiserror.impl.fmt.expandShorthand
import io.github.kotlinmania.thiserror.impl.generics.ParamsInScope
import io.github.kotlinmania.thiserror.impl.unraw.IdentUnraw
import io.github.kotlinmania.thiserror.impl.unraw.MemberUnraw
import io.github.kotlinmania.rustlang.core.result.Result as RustResult

public sealed class Input {
    public data class Struct(public var value: io.github.kotlinmania.thiserror.impl.ast.Struct) : Input()
    public data class Enum(public var value: io.github.kotlinmania.thiserror.impl.ast.Enum) : Input()

    public companion object {
        public fun fromSyn(node: DeriveInput): Result<Input> =
            when (val matchVal = node.data) {
                is Data.Struct -> {
                    val (data) = matchVal
                    io.github.kotlinmania.thiserror.impl.ast.Struct.fromSyn(node, data).map({ Input.Struct(it) })
                }
                is Data.Enum -> {
                    val (data1) = matchVal
                    io.github.kotlinmania.thiserror.impl.ast.Enum.fromSyn(node, data1).map({ Input.Enum(it) })
                }
                is Data.Union -> RustResult.Err(Error.newSpanned(node, "union as errors are not supported"))
            }
    }
}

public open class Struct internal constructor(
    public var attrs: Attrs,
    public var ident: Ident,
    public var generics: Generics,
    fieldsCtorArg: Vec<Field, Global>,
) {
    public var fields: Vec<Field, Global> = fieldsCtorArg
        internal set

    public companion object {
        public operator fun invoke(
            attrs: Attrs,
            ident: Ident,
            generics: Generics,
            fields: Vec<Field, Global>,
        ): Struct = Struct(
            attrs = attrs,
            ident = ident,
            generics = generics,
            fieldsCtorArg = fields,
        )

        public fun fromSyn(node: DeriveInput, data: DataStruct): Result<Struct> {
            var attrs = when (val tryResult = get(node.attrs)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
            val scope = ParamsInScope.new(node.generics)
            val fields = when (val tryResult = Field.multipleFromSyn(data.fields, scope)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
            when (val matchVal = attrs.display) {
                null -> {}
                else -> {
                    val display = matchVal
                    val container = ContainerKind.fromStruct(data)
                    when (val tryResult = display.expandShorthand(fields, container)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
                }
            }
            return RustResult.Ok(Struct(attrs = attrs, ident = node.ident.clone(), generics = node.generics, fields = fields))
        }
    }
}

public open class Enum internal constructor(
    public var attrs: Attrs,
    public var ident: Ident,
    public var generics: Generics,
    variantsCtorArg: Vec<Variant, Global>,
) {
    public var variants: Vec<Variant, Global> = variantsCtorArg
        internal set

    public companion object {
        public operator fun invoke(
            attrs: Attrs,
            ident: Ident,
            generics: Generics,
            variants: Vec<Variant, Global>,
        ): Enum = Enum(
            attrs = attrs,
            ident = ident,
            generics = generics,
            variantsCtorArg = variants,
        )

        public fun fromSyn(node: DeriveInput, data: DataEnum): Result<Enum> {
            val attrs = when (val tryResult = get(node.attrs)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
            val scope = ParamsInScope.new(node.generics)
            val variants =
                kotlin.run { val tryResult = data.variants.iter().map(closure@{ node1 ->
                    var variant = when (val tryResult = Variant.fromSyn(node1, scope)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return@closure RustResult.Err(tryResult.errValue()) }
                    if (variant.attrs.display == null && variant.attrs.transparent == null && variant.attrs.fmt == null) {
                        variant.attrs.display = attrs.display
                        variant.attrs.transparent = attrs.transparent
                        variant.attrs.fmt = attrs.fmt
                    }
                    when (val matchVal = variant.attrs.display) {
                        null -> {}
                        else -> {
                            val display = matchVal
                            val container = ContainerKind.fromVariant(node1)
                            when (val tryResult = display.expandShorthand(variant.fields, container)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return@closure RustResult.Err(tryResult.errValue()) }
                        }
                    }
                    RustResult.Ok(variant)
                }).collect<Result>(); when (tryResult) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) } }
            return RustResult.Ok(Enum(attrs = attrs, ident = node.ident.clone(), generics = node.generics, variants = variants))
        }
    }
}

public open class Variant internal constructor(
    public var original: io.github.kotlinmania.syn.Variant,
    public var attrs: Attrs,
    public var ident: Ident,
    fieldsCtorArg: Vec<Field, Global>,
) {
    public var fields: Vec<Field, Global> = fieldsCtorArg
        internal set

    public companion object {
        public operator fun invoke(
            original: io.github.kotlinmania.syn.Variant,
            attrs: Attrs,
            ident: Ident,
            fields: Vec<Field, Global>,
        ): Variant = Variant(
            original = original,
            attrs = attrs,
            ident = ident,
            fieldsCtorArg = fields,
        )

        public fun fromSyn(node: io.github.kotlinmania.syn.Variant, scope: ParamsInScope): Result<Variant> {
            val attrs = when (val tryResult = get(node.attrs)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
            return RustResult.Ok(Variant(original = node, attrs = attrs, ident = node.ident.clone(), fields = when (val tryResult = Field.multipleFromSyn(node.fields, scope)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }))
        }
    }
}

public open class Field(
    public var original: io.github.kotlinmania.syn.Field,
    public var attrs: Attrs,
    public var member: MemberUnraw,
    public var ty: Type,
    public var containsGeneric: Boolean,
) {
    public companion object {
        public fun multipleFromSyn(fields: Fields, scope: ParamsInScope): Result<Vec<Field, Global>> = fields.iter().mapIndexed { index, item -> Pair(index, item) }.map({ (i, field) -> Field.fromSyn(i, field, scope) }).collect()

        public fun fromSyn(i: Int, node: io.github.kotlinmania.syn.Field, scope: ParamsInScope): Result<Field> {
            return RustResult.Ok(Field(original = node, attrs = when (val tryResult = get(node.attrs)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }, member = when (val matchVal = node.ident) {
                null -> MemberUnraw.Unnamed(Index(index = i.toUInt(), span = Span.callSite()))
                else -> {
                    val name = matchVal
                    MemberUnraw.Named(IdentUnraw.new(name.clone()))
                }
            }, ty = node.ty, containsGeneric = scope.intersects(node.ty)))
        }
    }
}

public sealed class ContainerKind {
    public data object Struct : ContainerKind()
    public data object TupleStruct : ContainerKind()
    public data object UnitStruct : ContainerKind()
    public data object StructVariant : ContainerKind()
    public data object TupleVariant : ContainerKind()
    public data object UnitVariant : ContainerKind()

    private fun kmDiscriminant(): Int =
        when (this) {
        Struct -> 0
        TupleStruct -> 1
        UnitStruct -> 2
        StructVariant -> 3
        TupleVariant -> 4
        UnitVariant -> 5
        }

    public fun toByte(): Byte = kmDiscriminant().toByte()

    public fun toUByte(): UByte = kmDiscriminant().toUByte()

    public fun toShort(): Short = kmDiscriminant().toShort()

    public fun toUShort(): UShort = kmDiscriminant().toUShort()

    public fun toInt(): Int = kmDiscriminant()

    public fun toUInt(): UInt = kmDiscriminant().toUInt()

    public fun toLong(): Long = kmDiscriminant().toLong()

    public fun toULong(): ULong = kmDiscriminant().toULong()

    public open fun fmt(formatter: StringBuilder): RustResult<Unit, io.github.kotlinmania.rustlang.core.fmt.Error> =
        run {
formatter.append(when (this) {
            ContainerKind.Struct -> "struct"
            ContainerKind.TupleStruct -> "tuple struct"
            ContainerKind.UnitStruct -> "unit struct"
            ContainerKind.StructVariant -> "struct variant"
            ContainerKind.TupleVariant -> "tuple variant"
            ContainerKind.UnitVariant -> "unit variant"
        })
RustResult.Ok<Unit, io.github.kotlinmania.rustlang.core.fmt.Error>(Unit)
}

    public companion object {
        public fun fromStruct(node: DataStruct): ContainerKind =
            when (node.fields) {
                is Fields.Named -> ContainerKind.Struct
                is Fields.Unnamed -> ContainerKind.TupleStruct
                Fields.Unit -> ContainerKind.UnitStruct
            }

        public fun fromVariant(node: io.github.kotlinmania.syn.Variant): ContainerKind =
            when (node.fields) {
                is Fields.Named -> ContainerKind.StructVariant
                is Fields.Unnamed -> ContainerKind.TupleVariant
                Fields.Unit -> ContainerKind.UnitVariant
            }
    }
}
