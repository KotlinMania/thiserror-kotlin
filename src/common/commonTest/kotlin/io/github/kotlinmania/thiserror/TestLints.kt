// port-lint: tests tests/test_lints.rs
package io.github.kotlinmania.thiserror

import io.github.kotlinmania.anyhow.anyhow
import io.github.kotlinmania.procmacro2.TokenStream
import io.github.kotlinmania.thiserror.impl.deriveError
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class TestLints {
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

    private data class MyError(
        val sourceError: StdError? = null,
    ) : StdError {
        override fun source(): StdError? = sourceError

        override fun toString(): String = "..."
    }

    private sealed class MyLifetimeError : StdError {
        data class A(
            val sourceError: StdError,
        ) : MyLifetimeError() {
            override fun source(): StdError = sourceError

            override fun toString(): String = "..."
        }

        data class B(
            val value: Unit,
        ) : MyLifetimeError() {
            override fun toString(): String = "..."
        }
    }

    private class DeprecatedStruct : StdError {
        override fun toString(): String = "..."
    }

    private data class DeprecatedStructField(
        val message: String,
    ) : StdError {
        override fun toString(): String = "$message $message"
    }

    private sealed class DeprecatedEnum : StdError {
        data object Variant : DeprecatedEnum() {
            override fun toString(): String = "..."
        }
    }

    private sealed class DeprecatedVariant : StdError {
        data object Variant : DeprecatedVariant() {
            override fun toString(): String = "..."
        }
    }

    private sealed class DeprecatedFrom : StdError {
        data class Variant(
            val sourceError: DeprecatedStruct,
        ) : DeprecatedFrom() {
            override fun source(): StdError = sourceError

            override fun toString(): String = sourceError.toString()
        }
    }

    @Test
    fun testAllowAttributes() {
        val source = anyhow("source").asStdError()
        val error = MyError(source)

        assertEquals("...", error.toString())
        assertEquals(source, error.source())
    }

    @Test
    fun testUnusedQualifications() {
        assertEquals("...", MyError().toString())
    }

    @Test
    fun testNeedlessLifetimes() {
        val source = anyhow("source").asStdError()
        val error = MyLifetimeError.A(source)

        assertEquals(source, error.source())
        assertEquals("...", MyLifetimeError.B(Unit).toString())
    }

    @Test
    fun testForbidNeedlessLifetimes() {
        val source = anyhow("source").asStdError()

        assertEquals(source, MyError(source).source())
    }

    @Test
    fun testDeprecated() {
        val deprecatedStruct = DeprecatedStruct()
        val deprecatedStructField = DeprecatedStructField("...")
        val deprecatedEnum = DeprecatedEnum.Variant
        val deprecatedVariant = DeprecatedVariant.Variant
        val deprecatedFrom = DeprecatedFrom.Variant(deprecatedStruct)

        assertEquals("...", deprecatedStruct.toString())
        assertEquals("... ...", deprecatedStructField.toString())
        assertEquals("...", deprecatedEnum.toString())
        assertEquals("...", deprecatedVariant.toString())
        assertEquals("...", deprecatedFrom.toString())
        assertIs<DeprecatedStruct>(deprecatedFrom.source())
    }

    @Test
    fun testDeriveErrorLintsExpansion() {
        val sources =
            listOf(
                "#[deprecated] #[error(\"...\")] pub struct DeprecatedStruct;",
                "#[error(\"...\")] pub struct DeprecatedField(#[deprecated] pub String);",
                "#[error(\"...\")] pub struct LifetimeError<'a> { pub msg: &'a str }",
            )
        for (src in sources) {
            val expanded = deriveError(TokenStream.fromString(src).getOrThrow()).toString()
            assertFalse(expanded.contains("compile_error"), expanded)
            assertTrue(expanded.contains("automatically_derived"), expanded)
            assertTrue(expanded.contains("Error for"), expanded)
        }
    }
}
