// port-lint: source var.rs
package io.github.kotlinmania.thiserror.variable

import io.github.kotlinmania.rustlang.core.fmt.Error
import io.github.kotlinmania.rustlang.core.fmt.fmt
import io.github.kotlinmania.rustlang.core.result.Result

public open class Var<T>(
    public var value: T,
) {
    public var field0: T
        get() = value
        set(v) {
            value = v
        }

    public open fun fmt(formatter: StringBuilder): Result<Unit, Error> = run { this.value.fmt(formatter); Result.Ok<Unit, Error>(Unit) }

    public companion object
}
