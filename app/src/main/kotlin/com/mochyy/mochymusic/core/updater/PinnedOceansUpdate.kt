package com.mochyy.mochymusic.core.updater

private val pinned = Regex(
    """https://raw\.githubusercontent\.com/${Regex.escape(OceansUpdateRepo)}/[a-f0-9]{40}/Oceans-Prueba-\d+\.\d+\.\d+(?:-B\d+(?:\.\d+)?)?-(?:universal|arm64|arm|x86|x86_64)\.apk"""
)

internal fun isPinnedApk(url: String) = pinned.matches(url)

internal fun pinnedUpdate(body: String, version: String, arch: String, packageId: String): String? {
    if (packageId != "app.oceans.music.next.fast") return null
    val links = Regex("""\((https://[^\s()]+)\)""").findAll(body)
        .map { it.groupValues[1] }.filter(::isPinnedApk).toList()
    return listOf(arch, "universal").firstNotNullOfOrNull { abi ->
        links.firstOrNull { it.endsWith("/Oceans-Prueba-$version-$abi.apk") }
    }
}
