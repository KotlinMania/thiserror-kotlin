// port-lint: tests tests/test_option.rs
package io.github.kotlinmania.thiserror

import io.github.kotlinmania.anyhow.anyhow
import io.github.kotlinmania.procmacro2.TokenStream
import io.github.kotlinmania.thiserror.impl.deriveError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class TestOption {
    private fun io.github.kotlinmania.anyhow.Error.asStdError(): StdError =
        object : StdError {
            override fun source(): StdError? =
                this@asStdError.source()?.let { s ->
                    object : StdError {
                        override fun toString(): String = s.toString()
                    }
                }

            override fun toString(): String = this@asStdError.toString()
        }

    private data class OptSourceNoBacktrace(
        val sourceError: StdError?,
    ) : StdError {
        override fun source(): StdError? = sourceError
    }

    private data class OptSourceAlwaysBacktrace(
        val sourceError: StdError?,
        val backtrace: Backtrace,
    ) : StdError {
        override fun source(): StdError? = sourceError

        override fun provide(request: Request) {
            super.provide(request)
            request.provideBacktrace(backtrace)
        }
    }

    private data class NoSourceOptBacktrace(
        val backtrace: Backtrace?,
    ) : StdError {
        override fun provide(request: Request) {
            if (backtrace != null) {
                request.provideBacktrace(backtrace)
            }
        }
    }

    private data class AlwaysSourceOptBacktrace(
        val sourceError: StdError,
        val backtrace: Backtrace?,
    ) : StdError {
        override fun source(): StdError = sourceError

        override fun provide(request: Request) {
            super.provide(request)
            if (backtrace != null) {
                request.provideBacktrace(backtrace)
            }
        }
    }

    private data class OptSourceOptBacktrace(
        val sourceError: StdError?,
        val backtrace: Backtrace?,
    ) : StdError {
        override fun source(): StdError? = sourceError

        override fun provide(request: Request) {
            super.provide(request)
            if (backtrace != null) {
                request.provideBacktrace(backtrace)
            }
        }
    }

    private sealed class EnumOptSourceNoBacktrace : StdError {
        data class Test(
            val sourceError: StdError?,
        ) : EnumOptSourceNoBacktrace() {
            override fun source(): StdError? = sourceError
        }
    }

    private sealed class EnumOptSourceAlwaysBacktrace : StdError {
        data class Test(
            val sourceError: StdError?,
            val backtrace: Backtrace,
        ) : EnumOptSourceAlwaysBacktrace() {
            override fun source(): StdError? = sourceError

            override fun provide(request: Request) {
                super.provide(request)
                request.provideBacktrace(backtrace)
            }
        }
    }

    private sealed class EnumNoSourceOptBacktrace : StdError {
        data class Test(
            val backtrace: Backtrace?,
        ) : EnumNoSourceOptBacktrace() {
            override fun provide(request: Request) {
                if (backtrace != null) {
                    request.provideBacktrace(backtrace)
                }
            }
        }
    }

    private sealed class EnumAlwaysSourceOptBacktrace : StdError {
        data class Test(
            val sourceError: StdError,
            val backtrace: Backtrace?,
        ) : EnumAlwaysSourceOptBacktrace() {
            override fun source(): StdError = sourceError

            override fun provide(request: Request) {
                super.provide(request)
                if (backtrace != null) {
                    request.provideBacktrace(backtrace)
                }
            }
        }
    }

    private sealed class EnumOptSourceOptBacktrace : StdError {
        data class Test(
            val sourceError: StdError?,
            val backtrace: Backtrace?,
        ) : EnumOptSourceOptBacktrace() {
            override fun source(): StdError? = sourceError

            override fun provide(request: Request) {
                super.provide(request)
                if (backtrace != null) {
                    request.provideBacktrace(backtrace)
                }
            }
        }
    }

    @Test
    fun testOption() {
        val source = anyhow("source").asStdError()
        val backtrace = Backtrace("frame")

        assertSame(source, OptSourceNoBacktrace(source).source())
        assertEquals(null, OptSourceNoBacktrace(null).source())

        assertSame(source, OptSourceAlwaysBacktrace(source, backtrace).source())
        assertSame(backtrace, requestBacktrace(OptSourceAlwaysBacktrace(source, backtrace)))

        assertSame(backtrace, requestBacktrace(NoSourceOptBacktrace(backtrace)))
        assertEquals(null, requestBacktrace(NoSourceOptBacktrace(null)))

        assertSame(source, AlwaysSourceOptBacktrace(source, backtrace).source())
        assertSame(backtrace, requestBacktrace(AlwaysSourceOptBacktrace(source, backtrace)))

        assertSame(source, OptSourceOptBacktrace(source, backtrace).source())
        assertSame(backtrace, requestBacktrace(OptSourceOptBacktrace(source, backtrace)))

        assertSame(source, EnumOptSourceNoBacktrace.Test(source).source())
        assertSame(backtrace, requestBacktrace(EnumOptSourceAlwaysBacktrace.Test(source, backtrace)))
        assertSame(backtrace, requestBacktrace(EnumNoSourceOptBacktrace.Test(backtrace)))
        assertSame(source, EnumAlwaysSourceOptBacktrace.Test(source, backtrace).source())
        assertSame(backtrace, requestBacktrace(EnumOptSourceOptBacktrace.Test(source, backtrace)))
    }

    @Test
    fun testDeriveErrorOptionExpansion() {
        val sources =
            listOf(
                "#[error(\"...\")] struct OptSource { #[source] source: Option<std::io::Error> }",
                "#[error(\"...\")] struct OptBacktrace { #[backtrace] backtrace: Option<Backtrace> }",
                "enum EnumOpt { #[error(\"...\")] Test { " +
                    "#[source] source: Option<std::io::Error>, #[backtrace] backtrace: Option<Backtrace> } }",
            )
        for (src in sources) {
            val expanded = deriveError(TokenStream.fromString(src).getOrThrow()).toString()
            assertFalse(expanded.contains("compile_error"), expanded)
            assertTrue(expanded.contains("Error for"), expanded)
        }
    }

    private fun requestBacktrace(error: StdError): Backtrace? {
        val request = Request()
        error.provide(request)
        return request.backtrace()
    }
}
