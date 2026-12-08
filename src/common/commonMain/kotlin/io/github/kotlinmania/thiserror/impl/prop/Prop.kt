// port-lint: source prop.rs
package io.github.kotlinmania.thiserror.impl.prop

import io.github.kotlinmania.procmacro2.Span
import io.github.kotlinmania.syn.Type
import io.github.kotlinmania.thiserror.impl.ast.Enum
import io.github.kotlinmania.thiserror.impl.ast.Field
import io.github.kotlinmania.thiserror.impl.ast.Struct
import io.github.kotlinmania.thiserror.impl.ast.Variant
import io.github.kotlinmania.thiserror.impl.unraw.MemberUnraw

public fun Struct.fromField(): Field? = io.github.kotlinmania.thiserror.impl.prop.fromField(this.fields)

public fun Struct.sourceField(): Field? = io.github.kotlinmania.thiserror.impl.prop.sourceField(this.fields)

public fun Struct.backtraceField(): Field? = io.github.kotlinmania.thiserror.impl.prop.backtraceField(this.fields)

public fun Struct.distinctBacktraceField(): Field? {
    val backtraceField = (this.backtraceField() ?: return null)
    return io.github.kotlinmania.thiserror.impl.prop.distinctBacktraceField(backtraceField, this.fromField())
}

public fun Enum.hasSource(): Boolean = this.variants.any({ variant -> variant.sourceField() != null || variant.attrs.transparent != null })

public fun Enum.hasBacktrace(): Boolean = this.variants.any({ variant -> variant.backtraceField() != null })

public fun Enum.hasDisplay(): Boolean = this.attrs.display != null || this.attrs.transparent != null || this.attrs.fmt != null || this.variants.any({ variant -> variant.attrs.display != null || variant.attrs.fmt != null }) || this.variants.all({ variant -> variant.attrs.transparent != null })

public fun Variant.fromField(): Field? = io.github.kotlinmania.thiserror.impl.prop.fromField(this.fields)

public fun Variant.sourceField(): Field? = io.github.kotlinmania.thiserror.impl.prop.sourceField(this.fields)

public fun Variant.backtraceField(): Field? = io.github.kotlinmania.thiserror.impl.prop.backtraceField(this.fields)

public fun Variant.distinctBacktraceField(): Field? {
    val backtraceField = (this.backtraceField() ?: return null)
    return io.github.kotlinmania.thiserror.impl.prop.distinctBacktraceField(backtraceField, this.fromField())
}

public fun Field.isBacktrace(): Boolean = typeIsBacktrace(this.ty)

public fun Field.sourceSpan(): Span =
    when (val matchVal1 = this.attrs.source) {
        null -> {
            when (val matchVal = this.attrs.from) {
                null -> {
                    this.member.span()
                }
                else -> {
                    val fromAttr = matchVal
                    fromAttr.span
                }
            }
        }
        else -> {
            val sourceAttr = matchVal1
            sourceAttr.span
        }
    }

internal fun fromField(fields: List<Field>): Field? {
    for (field in fields) {
        if (field.attrs.from != null) {
            return field
        }
    }
    return null
}

internal fun sourceField(fields: List<Field>): Field? {
    for (field in fields) {
        if (field.attrs.from != null || field.attrs.source != null) {
            return field
        }
    }
    for (field1 in fields) {
        run {
            val matchVal = field1.member
            when {
                matchVal is MemberUnraw.Named && matchVal.value == "source" -> { return field1 }
                else -> {}
            }
        }
    }
    return null
}

internal fun backtraceField(fields: List<Field>): Field? {
    for (field in fields) {
        if (field.attrs.backtrace != null) {
            return field
        }
    }
    for (field1 in fields) {
        if (field1.isBacktrace()) {
            return field1
        }
    }
    return null
}

// The @backtrace field, if it is not the same as the @from field.
internal fun distinctBacktraceField(backtraceField: Field, fromField: Field?): Field? =
    if ((fromField?.let({ fromField1 ->
        fromField1.member == backtraceField.member
    }) ?: false)) {
        null
    } else {
        backtraceField
    }

internal fun typeIsBacktrace(ty: Type): Boolean {
    val path =
        when (ty) {
            is Type.Path -> {
                val (ty1) = ty
                ty1.path
            }
            else -> { return false }
        }
    val last = path.segments.last()!!
    return last.ident == "Backtrace" && last.arguments.isEmpty()
}
