package com.browser.trow.extensions

data class InjectedScript(
    val source: String,
    val matches: List<String>,
    val excludes: List<String> = emptyList(),
    val runAt: String = "document_idle"
)

data class ExtensionPackage(
    val id: String,
    val name: String,
    val version: String,
    val format: String,
    val enabled: Boolean = true,
    val scripts: List<InjectedScript>,
    val limitations: List<String> = emptyList()
)
