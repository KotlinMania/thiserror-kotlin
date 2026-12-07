// port-lint: tests tests/test_source.rs
package io.github.kotlinmania.thiserror

import io.github.kotlinmania.procmacro2.TokenStream
import io.github.kotlinmania.thiserror.impl.deriveError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class TestSource {
    private data class IoError(
        val message: String,
    ) : StdError {
        override fun toString(): String = message
    }

    private data class ImplicitSource(
        val inner: StdError,
    ) : StdError {
        override fun source(): StdError = inner

        override fun toString(): String = "implicit source"
    }

    private data class ExplicitSource(
        val sourceText: String,
        val io: StdError,
    ) : StdError {
        override fun source(): StdError = io

        override fun toString(): String = "explicit source"
    }

    private data class BoxedSource(
        val inner: StdError,
    ) : StdError {
        override fun source(): StdError = inner

        override fun toString(): String = "boxed source"
    }

    private sealed class MacroSource : StdError {
        data class Variant(
            val inner: StdError,
        ) : MacroSource() {
            override fun source(): StdError = inner

            override fun toString(): String = "Something"
        }
    }

    @Test
    fun testImplicitSource() {
        val io = IoError("oh no!")
        val error = ImplicitSource(io)

        assertSame(io, error.source())
    }

    @Test
    fun testExplicitSource() {
        val io = IoError("oh no!")
        val error = ExplicitSource("", io)

        assertSame(io, error.source())
    }

    @Test
    fun testBoxedSource() {
        val source = IoError("oh no!")
        val error = BoxedSource(source)

        assertSame(source, error.source())
    }

    @Test
    fun testNotSource() {
        data class NotSource(
            val source: Char,
            val destination: Char,
        ) : StdError {
            override fun toString(): String = "$source ==> $destination"
        }

        val error = NotSource('S', 'D')

        assertEquals("S ==> D", error.toString())
        assertEquals(null, error.source())
    }

    @Test
    fun testAsDynErrorHelpersAndDeriveExpansion() {
        val inner = IoError("boom")
        assertSame(inner, asDynError(inner))
        assertSame(inner, inner.asDynError())

        val sources =
            listOf(
                "#[error(\"...\")] struct ImplicitSource { source: std::io::Error }",
                "#[error(\"...\")] struct ExplicitSource { #[source] cause: std::io::Error }",
                "#[error(\"...\")] struct BoxedSource { #[source] cause: Box<dyn std::error::Error + Send + Sync> }",
            )
        for (src in sources) {
            val expanded = deriveError(TokenStream.fromString(src).getOrThrow()).toString()
            assertFalse(expanded.contains("compile_error"), expanded)
            assertTrue(expanded.contains("as_dyn_error"), expanded)
        }
    }
}
