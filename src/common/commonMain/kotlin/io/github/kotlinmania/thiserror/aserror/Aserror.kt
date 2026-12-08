// port-lint: source aserror.rs
package io.github.kotlinmania.thiserror.aserror

import io.github.kotlinmania.rustlang.core.error.Error

public interface AsDynError : Sealed {
    public fun asDynError(): Error
}

public fun <T : Error> T.asDynError(): Error = this

public fun Error.asDynError(): Error = this

public interface Sealed
