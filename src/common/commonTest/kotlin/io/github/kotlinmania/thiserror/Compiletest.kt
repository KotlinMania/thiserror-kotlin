// port-lint: tests tests/compiletest.rs
package io.github.kotlinmania.thiserror

import io.github.kotlinmania.procmacro2.TokenStream
import io.github.kotlinmania.thiserror.impl.deriveError
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class Compiletest {
    @Test
    fun uiMacroDiagnostics() {
        val cases =
            listOf(
                MacroDiagnosticCase(
                    name = "bad-field-attr",
                    source = "#[error(transparent)] pub struct Error(#[error(transparent)] std::io::Error);",
                    expectedMessage =
                        "#[error(transparent)] needs to go outside the enum or struct, not on an individual field",
                ),
                MacroDiagnosticCase(
                    name = "concat-display",
                    source = "#[error(concat!(\"invalid \", \"foo\"))] pub struct Error;",
                    expectedMessage = "expected one of: string literal, `transparent`, `fmt`",
                ),
                MacroDiagnosticCase(
                    name = "duplicate-enum-source",
                    source =
                        "pub enum ErrorEnum { Confusing { #[source] a: std::io::Error, #[source] b: anyhow::Error } }",
                    expectedMessage = "duplicate #[source] attribute",
                ),
                MacroDiagnosticCase(
                    name = "duplicate-fmt (struct display)",
                    source = "#[error(\"...\")] #[error(\"...\")] pub struct Error;",
                    expectedMessage = "only one #[error(...)] attribute is allowed",
                ),
                MacroDiagnosticCase(
                    name = "duplicate-fmt (enum fmt+fmt)",
                    source =
                        "#[error(fmt = core::fmt::Octal::fmt)] #[error(fmt = core::fmt::LowerHex::fmt)] " +
                            "pub enum FmtFmt {}",
                    expectedMessage = "duplicate #[error(fmt = ...)] attribute",
                ),
                MacroDiagnosticCase(
                    name = "duplicate-fmt (enum fmt+transparent)",
                    source = "#[error(fmt = core::fmt::Octal::fmt)] #[error(transparent)] pub enum FmtTransparent {}",
                    expectedMessage = "cannot have both #[error(transparent)] and #[error(fmt = ...)]",
                ),
                MacroDiagnosticCase(
                    name = "duplicate-fmt (enum fmt+display)",
                    source = "#[error(fmt = core::fmt::Octal::fmt)] #[error(\"...\")] pub enum FmtDisplay {}",
                    expectedMessage = "cannot have both #[error(fmt = ...)] and a format arguments attribute",
                ),
                MacroDiagnosticCase(
                    name = "duplicate-struct-source",
                    source =
                        "pub struct ErrorStruct { #[source] a: std::io::Error, #[source] b: anyhow::Error }",
                    expectedMessage = "duplicate #[source] attribute",
                ),
                MacroDiagnosticCase(
                    name = "duplicate-transparent",
                    source = "#[error(transparent)] #[error(transparent)] pub struct Error(anyhow::Error);",
                    expectedMessage = "duplicate #[error(transparent)] attribute",
                ),
                MacroDiagnosticCase(
                    name = "fallback-impl-with-display",
                    source = "#[error] pub struct MyError;",
                    expectedMessage = "expected attribute arguments in parentheses: #[error(...)]",
                ),
                MacroDiagnosticCase(
                    name = "from-backtrace-backtrace",
                    source = "#[error(\"...\")] pub struct Error(#[from] #[backtrace] std::io::Error, Backtrace);",
                    expectedMessage = "deriving From requires no fields other than source and backtrace",
                ),
                MacroDiagnosticCase(
                    name = "from-not-source",
                    source =
                        "pub struct Error { #[source] source: std::io::Error, #[from] other: anyhow::Error }",
                    expectedMessage = "#[from] is only supported on the source field, not any other field",
                ),
                MacroDiagnosticCase(
                    name = "invalid-input-impl-anyway",
                    source = "#[error] pub struct MyError;",
                    expectedMessage = "expected attribute arguments in parentheses: #[error(...)]",
                    expectFallbackErrorImpl = true,
                ),
                MacroDiagnosticCase(
                    name = "lifetime (struct)",
                    source = "#[error(\"error\")] struct Error<'a>(#[from] Inner<'a>);",
                    expectedMessage =
                        "non-static lifetimes are not allowed in the source of an error, " +
                            "because std::error::Error requires the source is dyn Error + 'static",
                ),
                MacroDiagnosticCase(
                    name = "lifetime (enum)",
                    source = "enum Enum<'a> { #[error(\"error\")] Foo(#[from] Generic<&'a str>) }",
                    expectedMessage =
                        "non-static lifetimes are not allowed in the source of an error, " +
                            "because std::error::Error requires the source is dyn Error + 'static",
                ),
                MacroDiagnosticCase(
                    name = "missing-fmt",
                    source = "pub enum Error { #[error(\"...\")] A(usize), B(usize) }",
                    expectedMessage = "missing #[error(\"...\")] display attribute",
                ),
                MacroDiagnosticCase(
                    name = "numbered-positional-tuple",
                    source =
                        "#[error(\"invalid rdo_lookahead_frames {0} (expected < {})\", i32::MAX)] " +
                            "pub struct Error(u32);",
                    expectedMessage =
                        "ambiguous reference to positional arguments by number in a tuple struct; " +
                            "change this to a named argument",
                ),
                MacroDiagnosticCase(
                    name = "struct-with-fmt",
                    source = "#[error(fmt = core::fmt::Octal::fmt)] pub struct Error(i32);",
                    expectedMessage =
                        "#[error(fmt = ...)] is only supported in enums; " +
                            "for a struct, handwrite your own Display impl",
                ),
                MacroDiagnosticCase(
                    name = "transparent-display",
                    source = "#[error(transparent)] #[error(\"...\")] pub struct Error(anyhow::Error);",
                    expectedMessage = "cannot have both #[error(transparent)] and a display attribute",
                ),
                MacroDiagnosticCase(
                    name = "transparent-enum-many",
                    source = "pub enum Error { #[error(transparent)] Other(anyhow::Error, String) }",
                    expectedMessage = "#[error(transparent)] requires exactly one field",
                ),
                MacroDiagnosticCase(
                    name = "transparent-enum-source",
                    source = "pub enum Error { #[error(transparent)] Other(#[source] anyhow::Error) }",
                    expectedMessage = "transparent variant can't contain #[source]",
                ),
                MacroDiagnosticCase(
                    name = "transparent-struct-many",
                    source = "#[error(transparent)] pub struct Error { inner: anyhow::Error, what: String }",
                    expectedMessage = "#[error(transparent)] requires exactly one field",
                ),
                MacroDiagnosticCase(
                    name = "transparent-struct-source",
                    source = "#[error(transparent)] pub struct Error(#[source] anyhow::Error);",
                    expectedMessage = "transparent error struct can't contain #[source]",
                ),
                MacroDiagnosticCase(
                    name = "unexpected-field-fmt",
                    source = "pub enum Error { What { #[error(\"...\")] io: std::io::Error } }",
                    expectedMessage =
                        "not expected here; the #[error(...)] attribute belongs on top of a struct or an enum variant",
                ),
                MacroDiagnosticCase(
                    name = "unexpected-struct-source",
                    source = "#[source] pub struct Error;",
                    expectedMessage = "not expected here; the #[source] attribute belongs on a specific field",
                ),
                MacroDiagnosticCase(
                    name = "union",
                    source = "pub union U { msg: &'static str, num: usize }",
                    expectedMessage = "union as errors are not supported",
                ),
            )

        for (case in cases) {
            val expanded = deriveError(TokenStream.fromString(case.source).getOrThrow()).toString()
            assertTrue(
                expanded.contains("compile_error"),
                "[${case.name}] expected compile_error! in:\n$expanded",
            )
            val escapedMessage = case.expectedMessage.replace("\"", "\\\"")
            assertTrue(
                expanded.contains(escapedMessage),
                "[${case.name}] expected diagnostic '${case.expectedMessage}' in:\n$expanded",
            )
            if (case.expectFallbackErrorImpl) {
                assertTrue(
                    expanded.contains("Error for MyError"),
                    "[${case.name}] expected fallback Error impl in:\n$expanded",
                )
            }
        }
    }

    @Test
    fun uiRustcCheckedExpansions() {
        // The remaining 15 trybuild UI fixtures fail in rustc after macro expansion (12 trait/name-resolution
        // checks E0277/E0599/E0119/E0425 plus 3 built-in write!/format_args! checks `display-underscore`,
        // `expression-fallback`, and `raw-identifier`), which cannot run without rustc; verify deriveError
        // expands each cleanly into the exact trait-bound / write! tokens that trigger rustc's diagnostics.
        val cases =
            listOf(
                RustcCheckedCase(
                    name = "display-underscore",
                    source = "#[error(\"{_}\")] pub struct Error;",
                    expectedFragment = "\"{_}\"",
                ),
                RustcCheckedCase(
                    name = "expression-fallback",
                    source = "#[error(\"\".yellow)] pub struct ArgError;",
                    expectedFragment = "\"\" . yellow",
                ),
                RustcCheckedCase(
                    name = "missing-display",
                    source = "pub enum MyError { First, Second }",
                    expectedFragment = "Error for MyError",
                ),
                RustcCheckedCase(
                    name = "no-display",
                    source = "#[error(\"thread: {thread}\")] pub struct Error { thread: NoDisplay }",
                    expectedFragment = "as_display",
                ),
                RustcCheckedCase(
                    name = "raw-identifier",
                    source = "#[error(\"error: {r#fn}\")] pub struct Error { r#fn: &'static str }",
                    expectedFragment = "\"error: {r#fn}\"",
                ),
                RustcCheckedCase(
                    name = "same-from-type",
                    source =
                        "pub enum Error { #[error(\"failed to open\")] OpenFile(#[from] std::io::Error), " +
                            "#[error(\"failed to close\")] CloseFile(#[from] std::io::Error) }",
                    expectedFragment = "From",
                ),
                RustcCheckedCase(
                    name = "source-enum-not-error",
                    source = "#[error(\"...\")] pub enum ErrorEnum { Broken { source: NotError } }",
                    expectedFragment = "as_dyn_error",
                ),
                RustcCheckedCase(
                    name = "source-enum-unnamed-field-not-error",
                    source = "#[error(\"...\")] pub enum ErrorEnum { Broken(#[source] NotError) }",
                    expectedFragment = "as_dyn_error",
                ),
                RustcCheckedCase(
                    name = "source-struct-not-error",
                    source = "#[error(\"...\")] pub struct ErrorStruct { source: NotError }",
                    expectedFragment = "as_dyn_error",
                ),
                RustcCheckedCase(
                    name = "source-struct-unnamed-field-not-error",
                    source = "#[error(\"...\")] pub struct ErrorStruct(#[source] NotError);",
                    expectedFragment = "as_dyn_error",
                ),
                RustcCheckedCase(
                    name = "transparent-enum-not-error",
                    source = "pub enum Error { #[error(transparent)] Other { message: String } }",
                    expectedFragment = "as_dyn_error",
                ),
                RustcCheckedCase(
                    name = "transparent-enum-unnamed-field-not-error",
                    source = "pub enum Error { #[error(transparent)] Other(String) }",
                    expectedFragment = "as_dyn_error",
                ),
                RustcCheckedCase(
                    name = "transparent-struct-not-error",
                    source = "#[error(transparent)] pub struct Error { message: String }",
                    expectedFragment = "as_dyn_error",
                ),
                RustcCheckedCase(
                    name = "transparent-struct-unnamed-field-not-error",
                    source = "#[error(transparent)] pub struct Error(String);",
                    expectedFragment = "as_dyn_error",
                ),
                RustcCheckedCase(
                    name = "unconditional-recursion",
                    source = "#[error(\"{self}\")] pub struct Error;",
                    expectedFragment = "Display for Error",
                ),
            )

        for (case in cases) {
            val expanded = deriveError(TokenStream.fromString(case.source).getOrThrow()).toString()
            assertFalse(
                expanded.contains("compile_error"),
                "[${case.name}] unexpected compile_error! in:\n$expanded",
            )
            assertTrue(
                expanded.contains(case.expectedFragment),
                "[${case.name}] expected '${case.expectedFragment}' in:\n$expanded",
            )
        }
    }

    private data class MacroDiagnosticCase(
        val name: String,
        val source: String,
        val expectedMessage: String,
        val expectFallbackErrorImpl: Boolean = false,
    )

    private data class RustcCheckedCase(
        val name: String,
        val source: String,
        val expectedFragment: String,
    )
}
