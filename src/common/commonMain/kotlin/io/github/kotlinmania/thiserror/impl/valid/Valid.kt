// port-lint: source valid.rs
package io.github.kotlinmania.thiserror.impl.valid

import io.github.kotlinmania.rustlang.core.slice.len
import io.github.kotlinmania.rustlang.core.str.len
import io.github.kotlinmania.syn.Error
import io.github.kotlinmania.syn.GenericArgument
import io.github.kotlinmania.syn.PathArguments
import io.github.kotlinmania.syn.Result
import io.github.kotlinmania.syn.Type
import io.github.kotlinmania.thiserror.impl.ast.Enum
import io.github.kotlinmania.thiserror.impl.ast.Field
import io.github.kotlinmania.thiserror.impl.ast.Input
import io.github.kotlinmania.thiserror.impl.ast.Struct
import io.github.kotlinmania.thiserror.impl.ast.Variant
import io.github.kotlinmania.thiserror.impl.attr.Attrs
import io.github.kotlinmania.thiserror.impl.prop.hasDisplay
import io.github.kotlinmania.thiserror.impl.prop.isBacktrace
import io.github.kotlinmania.rustlang.core.result.Result as RustResult

public fun Input.validate(): Result<Unit> =
    when (this) {
        is Input.Struct -> {
            val (input) = this
            input.validate()
        }
        is Input.Enum -> {
            val (input1) = this
            input1.validate()
        }
    }

public fun Struct.validate(): Result<Unit> {
    when (val tryResult = checkNonFieldAttrs(this.attrs)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
    when (val matchVal = this.attrs.transparent) {
        null -> {}
        else -> {
            val transparent = matchVal
            if (this.fields.len() != 1) {
                return RustResult.Err(Error.newSpanned(transparent.original, "#[error(transparent)] requires exactly one field"))
            }
            when (val matchVal1 = ArrayDeque(this.fields.asSlice()).firstNotNullOfOrNull({ f -> f.attrs.source })) {
                null -> {}
                else -> {
                    val source = matchVal1
                    return RustResult.Err(Error.newSpanned(source.original, "transparent error struct can't contain #[source]"))
                }
            }
        }
    }
    when (val matchVal2 = this.attrs.fmt) {
        null -> {}
        else -> {
            val fmt = matchVal2
            return RustResult.Err(Error.newSpanned(fmt.original, "#[error(fmt = ...)] is only supported in enums; for a struct, handwrite your own Display impl"))
        }
    }
    when (val tryResult = checkFieldAttrs(this.fields)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
    for (field in this.fields) {
        when (val tryResult = field.validate()) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
    }
    return RustResult.Ok(Unit)
}

public fun Enum.validate(): Result<Unit> {
    when (val tryResult = checkNonFieldAttrs(this.attrs)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
    val hasDisplay = this.hasDisplay()
    for (variant in this.variants) {
        when (val tryResult = variant.validate()) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
        if (hasDisplay && variant.attrs.display == null && variant.attrs.transparent == null && variant.attrs.fmt == null) {
            return RustResult.Err(Error.newSpanned(variant.original, "missing #[error(\"...\")] display attribute"))
        }
    }
    return RustResult.Ok(Unit)
}

public fun Variant.validate(): Result<Unit> {
    when (val tryResult = checkNonFieldAttrs(this.attrs)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
    if (this.attrs.transparent != null) {
        if (this.fields.len() != 1) {
            return RustResult.Err(Error.newSpanned(this.original, "#[error(transparent)] requires exactly one field"))
        }
        when (val matchVal = ArrayDeque(this.fields.asSlice()).firstNotNullOfOrNull({ f -> f.attrs.source })) {
            null -> {}
            else -> {
                val source = matchVal
                return RustResult.Err(Error.newSpanned(source.original, "transparent variant can't contain #[source]"))
            }
        }
    }
    when (val tryResult = checkFieldAttrs(this.fields)) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
    for (field in this.fields) {
        when (val tryResult = field.validate()) { is RustResult.Ok -> tryResult.okValue(); is RustResult.Err -> return RustResult.Err(tryResult.errValue()) }
    }
    return RustResult.Ok(Unit)
}

public fun Field.validate(): Result<Unit> {
    when (val matchVal2 = when (val matchVal1 = this.attrs.display) {
        null -> {
            when (val matchVal = this.attrs.fmt) {
                null -> {
                    null
                }
                else -> {
                    val fmt = matchVal
                    fmt.original
                }
            }
        }
        else -> {
            val display = matchVal1
            display.original
        }
    }) {
        null -> {}
        else -> {
            val unexpectedDisplayAttr = matchVal2
            return RustResult.Err(Error.newSpanned(unexpectedDisplayAttr, "not expected here; the #[error(...)] attribute belongs on top of a struct or an enum variant"))
        }
    }
    return RustResult.Ok(Unit)
}

internal fun checkNonFieldAttrs(attrs: Attrs): Result<Unit> {
    when (val matchVal = attrs.from) {
        null -> {}
        else -> {
            val from = matchVal
            return RustResult.Err(Error.newSpanned(from.original, "not expected here; the #[from] attribute belongs on a specific field"))
        }
    }
    when (val matchVal1 = attrs.source) {
        null -> {}
        else -> {
            val source = matchVal1
            return RustResult.Err(Error.newSpanned(source.original, "not expected here; the #[source] attribute belongs on a specific field"))
        }
    }
    when (val matchVal2 = attrs.backtrace) {
        null -> {}
        else -> {
            val backtrace = matchVal2
            return RustResult.Err(Error.newSpanned(backtrace, "not expected here; the #[backtrace] attribute belongs on a specific field"))
        }
    }
    if (attrs.transparent != null) {
        when (val matchVal3 = attrs.display) {
            null -> {}
            else -> {
                val display = matchVal3
                return RustResult.Err(Error.newSpanned(display.original, "cannot have both #[error(transparent)] and a display attribute"))
            }
        }
        when (val matchVal4 = attrs.fmt) {
            null -> {}
            else -> {
                val fmt = matchVal4
                return RustResult.Err(Error.newSpanned(fmt.original, "cannot have both #[error(transparent)] and #[error(fmt = ...)]"))
            }
        }
    } else run {
        val matchVal5 = Pair(attrs.display, attrs.fmt)
        if (matchVal5.first != null && matchVal5.second != null) {
            val display1 = matchVal5.first!!
            return RustResult.Err(Error.newSpanned(display1.original, "cannot have both #[error(fmt = ...)] and a format arguments attribute"))
        } else {}
    }
    return RustResult.Ok(Unit)
}

internal fun checkFieldAttrs(fields: List<Field>): Result<Unit> {
    var fromField = null
    var sourceField = null
    var backtraceField = null
    var hasBacktrace = false
    for (field in fields) {
        when (val matchVal = field.attrs.from) {
            null -> {}
            else -> {
                val from = matchVal
                if (fromField != null) {
                    return RustResult.Err(Error.newSpanned(from.original, "duplicate #[from] attribute"))
                }
                fromField = field
            }
        }
        when (val matchVal1 = field.attrs.source) {
            null -> {}
            else -> {
                val source = matchVal1
                if (sourceField != null) {
                    return RustResult.Err(Error.newSpanned(source.original, "duplicate #[source] attribute"))
                }
                sourceField = field
            }
        }
        when (val matchVal2 = field.attrs.backtrace) {
            null -> {}
            else -> {
                val backtrace = matchVal2
                if (backtraceField != null) {
                    return RustResult.Err(Error.newSpanned(backtrace, "duplicate #[backtrace] attribute"))
                }
                backtraceField = field
                hasBacktrace = true
            }
        }
        when (val matchVal3 = field.attrs.transparent) {
            null -> {}
            else -> {
                val transparent = matchVal3
                return RustResult.Err(Error.newSpanned(transparent.original, "#[error(transparent)] needs to go outside the enum or struct, not on an individual field"))
            }
        }
        hasBacktrace = hasBacktrace or field.isBacktrace()
    }
    run {
        val matchVal4 = Pair(fromField, sourceField)
        if (matchVal4.first != null && matchVal4.second != null) {
            val fromField1 = matchVal4.first!!
            val sourceField1 = matchVal4.second!!
            if (fromField1.member != sourceField1.member) {
                return RustResult.Err(Error.newSpanned(fromField1.attrs.from.unwrap().original, "#[from] is only supported on the source field, not any other field"))
            }
        } else {}
    }
    if (fromField != null) {
        val fromField2 = fromField
        val maxExpectedFields =
            when (backtraceField) {
                null -> 1 + (if (hasBacktrace) 1 else 0)
                else -> {
                    val backtraceField1 = backtraceField
                    1 + (if (fromField2.member != backtraceField1.member) 1 else 0)
                }
            }
        if (fields.size > maxExpectedFields) {
            return RustResult.Err(Error.newSpanned(fromField2.attrs.from.unwrap().original, "deriving From requires no fields other than source and backtrace"))
        }
    }
    when (val matchVal5 = (sourceField ?: fromField)) {
        null -> {}
        else -> {
            val sourceField2 = matchVal5
            if (containsNonStaticLifetime(sourceField2.ty)) {
                return RustResult.Err(Error.newSpanned(sourceField2.original.ty, "non-static lifetimes are not allowed in the source of an error, because std::error::Error requires the source is dyn Error + 'static"))
            }
        }
    }
    return RustResult.Ok(Unit)
}

internal fun containsNonStaticLifetime(ty: Type): Boolean {
    return when (ty) {
        is Type.Path -> {
            val (ty1) = ty
            val bracketed1 =
                when (val matchVal = ty1.path.segments.last()!!.arguments) {
                    is PathArguments.AngleBracketed -> {
                        val (bracketed) = matchVal
                        bracketed
                    }
                    else -> { return false }
                }
            for (arg in bracketed1.args) {
                when {
                    arg is GenericArgument.Type && containsNonStaticLifetime(arg.value) -> { return true }
                    arg is GenericArgument.Lifetime && arg.value.ident != "static" -> {
                        return true
                    }
                    else -> {}
                }
            }
            false
        }
        is Type.Reference -> {
            val (ty2) = ty
            ty2.lifetime.asRef().mapOr(false, { lifetime -> lifetime.ident != "static" })
        }
        else -> false
    }
}
