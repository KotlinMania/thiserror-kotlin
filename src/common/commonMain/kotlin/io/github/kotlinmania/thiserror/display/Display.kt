// port-lint: source display.rs
package io.github.kotlinmania.thiserror.display

import io.github.kotlinmania.rustlang.core.clone.clone
import io.github.kotlinmania.rustlang.core.ffi.cstr.Display
import io.github.kotlinmania.rustlang.std.path.Path
import io.github.kotlinmania.rustlang.std.path.PathBuf

public interface AsDisplay<out Target> : Sealed {
    public fun asDisplay(): Target
}

public fun <T> T.asDisplay(): T = this.clone()

public fun Path.asDisplay(): Display = this.display()

public fun PathBuf.asDisplay(): Display = this.display()

public interface Sealed
