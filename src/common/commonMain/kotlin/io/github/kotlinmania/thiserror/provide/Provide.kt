// port-lint: source provide.rs
package io.github.kotlinmania.thiserror.provide

import io.github.kotlinmania.rustlang.core.error.Error
import io.github.kotlinmania.rustlang.core.error.Request

public interface ThiserrorProvide : Sealed {
    public fun thiserrorProvide(request: Request)
}

public fun <T> T.thiserrorProvide(request: Request) where T : Error {
    this.provide(request)
}

public interface Sealed
