package dev.felov.aiyou.ui.components.markdown

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun codeExtensionFor(language: String, isHtml: Boolean = false): String {
    val normalized = language.trim().lowercase().substringBefore(' ').removePrefix("language-")
    val extension = when (normalized) {
        "kotlin", "kt", "kts" -> "kt"
        "java" -> "java"
        "python", "py", "python3" -> "py"
        "javascript", "js", "jsx", "node" -> "js"
        "typescript", "ts", "tsx" -> "ts"
        "html", "htm", "xhtml" -> "html"
        "svg" -> "svg"
        "css" -> "css"
        "scss" -> "scss"
        "json", "jsonc", "json5" -> "json"
        "xml" -> "xml"
        "yaml", "yml" -> "yaml"
        "toml" -> "toml"
        "sql", "sqlite", "postgres", "postgresql", "mysql" -> "sql"
        "bash", "sh", "zsh", "shell", "console" -> "sh"
        "c" -> "c"
        "h" -> "h"
        "cpp", "c++", "cc", "cxx", "hpp" -> "cpp"
        "csharp", "cs" -> "cs"
        "go", "golang" -> "go"
        "rust", "rs" -> "rs"
        "swift" -> "swift"
        "dart" -> "dart"
        "php" -> "php"
        "ruby", "rb" -> "rb"
        "markdown", "md" -> "md"
        else -> "txt"
    }
    return if (extension == "txt" && isHtml) "html" else extension
}

internal fun codeDownloadFileName(
    language: String,
    isHtml: Boolean = false,
    nowMillis: Long = System.currentTimeMillis(),
): String {
    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(nowMillis))
    return "aiyou_${stamp}.${codeExtensionFor(language, isHtml)}"
}

private val HTML_HINT = Regex(
    "<\\s*(?:!doctype\\s+html|html|body|svg)\\b",
    RegexOption.IGNORE_CASE,
)

/**
 * HTML-блоки можно запускать во встроенном полноэкранном просмотре.
 * Также распознаём SVG и XML/код без языковой метки, если внутри явно есть
 * HTML- или SVG-разметка.
 */
internal fun isHtmlPreviewCode(language: String, code: String): Boolean {
    val normalized = language.trim().lowercase().substringBefore(' ').removePrefix("language-")
    if (normalized in setOf("html", "htm", "xhtml", "svg")) return true
    if (normalized.isEmpty() || normalized == "xml") return HTML_HINT.containsMatchIn(code)
    return false
}

