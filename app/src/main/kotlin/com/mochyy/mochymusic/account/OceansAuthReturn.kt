package com.mochyy.mochymusic.account

// An empty code follows the existing cancellation flow and never triggers an exchange.
internal fun returnedAuthCode(codes: List<String>, hasError: Boolean): String {
    if (hasError) return ""
    return codes.singleOrNull()?.takeIf { code ->
        code.length in 1..512 && code.none { it.isWhitespace() || it.isISOControl() }
    }.orEmpty()
}
