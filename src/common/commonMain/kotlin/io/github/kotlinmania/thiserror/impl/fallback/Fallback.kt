// port-lint: source fallback.rs
package io.github.kotlinmania.thiserror.impl.fallback

import io.github.kotlinmania.procmacro2.TokenStream
import io.github.kotlinmania.quote.quote
import io.github.kotlinmania.syn.DeriveInput
import io.github.kotlinmania.syn.Error
import io.github.kotlinmania.thiserror.impl.expand.callSiteIdent

public fun expand(input: DeriveInput, error: Error): TokenStream {
    val ty = callSiteIdent(input.ident)
    val (implGenerics, tyGenerics, whereClause) = input.generics.splitForImpl()
    val error1 = error.toCompileError()
    return quote("`#`error1 `#`[allow (unused_qualifications ) ] `#`[automatically_derived ] impl `#`implGenerics :: thiserror ::`#`private :: Error for `#`ty `#`tyGenerics `#`whereClause where for <'workaround > `#`ty `#`tyGenerics : :: core :: fmt :: Debug , {  } `#`[allow (unused_qualifications ) ] `#`[automatically_derived ] impl `#`implGenerics :: core :: fmt :: Display for `#`ty `#`tyGenerics `#`whereClause { fn fmt (& self , __formatter : & mut :: core :: fmt :: Formatter ) -> :: core :: fmt :: Result { :: core :: unreachable ! ()  }  }", "error1" to error1, "implGenerics" to implGenerics, "private" to private, "ty" to ty, "tyGenerics" to tyGenerics, "whereClause" to whereClause)
}
