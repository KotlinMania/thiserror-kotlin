// port-lint: tests tests/test_path.rs
package io.github.kotlinmania.thiserror

import io.github.kotlinmania.procmacro2.TokenStream
import io.github.kotlinmania.thiserror.impl.deriveError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TestPath {
    private data class StructPathBuf(
        val file: String,
    ) : StdError {
        override fun toString(): String = "failed to read '$file'"
    }

    private data class StructPath(
        val file: String,
    ) : StdError {
        override fun toString(): String = "failed to read '$file'"
    }

    private sealed class EnumPathBuf : StdError {
        data class Read(
            val file: String,
        ) : EnumPathBuf() {
            override fun toString(): String = "failed to read '$file'"
        }
    }

    private data class UnsizedError(
        val head: Int,
        val tail: String,
    ) : StdError {
        override fun toString(): String = tail
    }

    private sealed class BothError : StdError {
        data class DisplayDebug(
            val path: String,
        ) : BothError() {
            override fun toString(): String = "display:$path debug:$path"
        }

        data class DebugDisplay(
            val path: String,
        ) : BothError() {
            override fun toString(): String = "debug:$path display:$path"
        }
    }

    @Test
    fun testDisplay() {
        val path = "/thiserror"

        assertEquals("failed to read '/thiserror'", StructPathBuf(path).toString())
        assertEquals("failed to read '/thiserror'", EnumPathBuf.Read(path).toString())
        assertEquals("failed to read '/thiserror'", StructPath(path).toString())
        assertEquals("tail", UnsizedError(0, "tail").toString())
        assertEquals("display:/thiserror debug:/thiserror", BothError.DisplayDebug(path).toString())
        assertEquals("debug:/thiserror display:/thiserror", BothError.DebugDisplay(path).toString())
    }

    @Test
    fun testDeriveErrorPathDisplayExpansion() {
        assertEquals("/thiserror", fmt("/thiserror".asDisplay()))

        val sources =
            listOf(
                "#[error(\"failed to read '{file}'\")] struct StructPathBuf { file: PathBuf }",
                "enum EnumPathBuf { #[error(\"failed to read '{0}'\")] Read(PathBuf) }",
                "#[error(\"display:{0} debug:{0:?}\")] struct BothPath(PathBuf);",
            )
        for (src in sources) {
            val expanded = deriveError(TokenStream.fromString(src).getOrThrow()).toString()
            assertFalse(expanded.contains("compile_error"), expanded)
            assertTrue(expanded.contains("as_display"), expanded)
        }
    }
}
