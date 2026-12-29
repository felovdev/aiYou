package dev.felov.aiyou.ui.components.markdown

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import java.util.concurrent.ConcurrentHashMap

data class CodePalette(
    val background: Color,
    val header: Color,
    val border: Color,
    val plain: Color,
    val muted: Color,
    val comment: Color,
    val keyword: Color,
    val string: Color,
    val number: Color,
    val function: Color,
)

val LightCodePalette = CodePalette(
    background = Color(0xFFF6F7F9),
    header = Color(0xFFECEEF2),
    border = Color(0xFFDFE2E8),
    plain = Color(0xFF23272E),
    muted = Color(0xFF6B7280),
    comment = Color(0xFF7A828E),
    keyword = Color(0xFF7A3FC2),
    string = Color(0xFF2E7D32),
    number = Color(0xFFB45309),
    function = Color(0xFF0B63C5),
)

val DarkCodePalette = CodePalette(
    background = Color(0xFF111419),
    header = Color(0xFF1A1F27),
    border = Color(0xFF2A313C),
    plain = Color(0xFFE6EAF1),
    muted = Color(0xFF8B95A5),
    comment = Color(0xFF718096),
    keyword = Color(0xFFC792EA),
    string = Color(0xFFA5D6A7),
    number = Color(0xFFFFB86B),
    function = Color(0xFF82AAFF),
)

private enum class CommentStyle {
    C_LIKE,
    HASH,
    SQL,
    HTML,
    NONE,
}

private data class LanguageSpec(
    val keywords: Set<String> = emptySet(),
    val literals: Set<String> = DEFAULT_LITERALS,
    val commentStyle: CommentStyle = CommentStyle.C_LIKE,
    val isJson: Boolean = false,
    val isMarkup: Boolean = false,
    val isPlainText: Boolean = false,
)

private val DEFAULT_LITERALS = setOf(
    "true", "false", "null", "none", "nil", "undefined", "nan", "infinity",
)

private fun words(vararg values: String): Set<String> = values.toSet()

private val KOTLIN_KEYWORDS = words(
    "package", "import", "as", "fun", "class", "interface", "object", "val", "var",
    "if", "else", "when", "for", "while", "do", "return", "break", "continue", "try",
    "catch", "finally", "throw", "in", "is", "out", "by", "where", "init", "constructor",
    "companion", "data", "sealed", "enum", "annotation", "inner", "open", "override",
    "private", "protected", "public", "internal", "abstract", "final", "lateinit",
    "suspend", "inline", "noinline", "crossinline", "reified", "vararg", "typealias",
    "this", "super", "file", "field", "property", "get", "set", "value", "operator",
    "infix", "tailrec", "expect", "actual", "const", "delegate",
)

private val JAVA_KEYWORDS = words(
    "abstract", "assert", "boolean", "break", "byte", "case", "catch", "char", "class",
    "const", "continue", "default", "do", "double", "else", "enum", "extends", "final",
    "finally", "float", "for", "goto", "if", "implements", "import", "instanceof", "int",
    "interface", "long", "native", "new", "package", "private", "protected", "public",
    "return", "short", "static", "strictfp", "super", "switch", "synchronized", "this",
    "throw", "throws", "transient", "try", "void", "volatile", "while", "var", "record",
    "sealed", "permits", "yield", "non-sealed",
)

private val PYTHON_KEYWORDS = words(
    "and", "as", "assert", "async", "await", "break", "class", "continue", "def", "del",
    "elif", "else", "except", "finally", "for", "from", "global", "if", "import", "in",
    "is", "lambda", "nonlocal", "not", "or", "pass", "raise", "return", "try", "while",
    "with", "yield", "match", "case", "self", "cls",
)

private val JS_KEYWORDS = words(
    "break", "case", "catch", "class", "const", "continue", "debugger", "default", "delete",
    "do", "else", "export", "extends", "finally", "for", "function", "if", "import", "in",
    "instanceof", "let", "new", "return", "super", "switch", "this", "throw", "try",
    "typeof", "var", "void", "while", "with", "yield", "async", "await", "of", "from",
    "as", "type", "interface", "enum", "implements", "private", "protected", "public",
    "readonly", "namespace", "declare", "abstract", "static", "get", "set", "constructor",
    "keyof", "infer", "satisfies",
)

private val CPP_KEYWORDS = words(
    "auto", "break", "case", "char", "const", "continue", "default", "do", "double", "else",
    "enum", "extern", "float", "for", "goto", "if", "inline", "int", "long", "register",
    "return", "short", "signed", "sizeof", "static", "struct", "switch", "typedef", "union",
    "unsigned", "void", "volatile", "while", "class", "namespace", "template", "typename",
    "public", "private", "protected", "virtual", "override", "final", "using", "new",
    "delete", "try", "catch", "throw", "constexpr", "nullptr", "this", "operator", "friend",
    "explicit", "mutable", "noexcept", "decltype", "static_cast", "dynamic_cast",
    "const_cast", "reinterpret_cast", "bool", "wchar_t", "include", "define", "ifdef",
    "ifndef", "endif", "pragma", "undef", "elif", "namespace", "std",
)

private val GO_KEYWORDS = words(
    "break", "default", "func", "interface", "select", "case", "defer", "go", "map",
    "struct", "chan", "else", "goto", "package", "switch", "const", "fallthrough", "if",
    "range", "type", "continue", "for", "import", "return", "var", "nil", "true", "false",
)

private val RUST_KEYWORDS = words(
    "as", "break", "const", "continue", "crate", "else", "enum", "extern", "fn", "for",
    "if", "impl", "in", "let", "loop", "match", "mod", "move", "mut", "pub", "ref", "return",
    "self", "Self", "static", "struct", "super", "trait", "type", "unsafe", "use", "where",
    "while", "async", "await", "dyn", "abstract", "become", "box", "do", "final", "macro",
    "override", "priv", "typeof", "unsized", "virtual", "yield", "try", "union",
).map { it.lowercase() }.toSet()

private val SQL_KEYWORDS = words(
    "select", "from", "where", "insert", "into", "values", "update", "set", "delete",
    "create", "table", "alter", "drop", "index", "view", "join", "inner", "left", "right",
    "full", "outer", "on", "group", "by", "order", "having", "limit", "offset", "as", "and",
    "or", "not", "null", "is", "in", "like", "between", "exists", "distinct", "union", "all",
    "case", "when", "then", "else", "end", "primary", "key", "foreign", "references",
    "default", "unique", "check", "constraint", "database", "schema", "with", "returning",
    "asc", "desc", "count", "sum", "avg", "min", "max", "true", "false",
)

private val BASH_KEYWORDS = words(
    "if", "then", "else", "elif", "fi", "for", "in", "do", "done", "while", "until", "case",
    "esac", "function", "select", "time", "coproc", "echo", "export", "local", "readonly",
    "declare", "unset", "shift", "source", "alias", "cd", "pwd", "exit", "return", "set",
    "test", "printf", "read", "mkdir", "rm", "cp", "mv", "grep", "sed", "awk",
)

private val regexCache = ConcurrentHashMap<String, Regex>()

internal fun highlightCode(
    code: String,
    language: String,
    palette: CodePalette,
): AnnotatedString {
    val normalized = normalizeLanguage(language)
    val spec = specFor(normalized)
    if (spec.isPlainText) return AnnotatedString(code)

    val regex = regexCache.getOrPut(normalized) { Regex(buildPattern(spec)) }
    return buildAnnotatedString {
        var lastAppend = 0
        for (match in regex.findAll(code)) {
            if (match.range.first > lastAppend) {
                append(code.substring(lastAppend, match.range.first))
            }
            val groupIndex = match.groups.drop(1).indexOfFirst { it != null } + 1
            val token = match.value
            val style = when (groupIndex) {
                1, 3 -> {
                    if (groupIndex == 3 && spec.isJson && isFollowedByColon(code, match.range.last + 1)) {
                        SpanStyle(color = palette.function)
                    } else {
                        SpanStyle(color = palette.string)
                    }
                }

                2 -> SpanStyle(color = palette.comment, fontStyle = FontStyle.Italic)
                4 -> SpanStyle(color = palette.number)
                5 -> wordStyle(token, code, match.range.last + 1, spec, palette)
                6 -> SpanStyle(color = palette.keyword, fontWeight = FontWeight.Medium)
                else -> null
            }
            if (style != null) {
                withStyle(style) { append(token) }
            } else {
                append(token)
            }
            lastAppend = match.range.last + 1
        }
        if (lastAppend < code.length) append(code.substring(lastAppend))
    }
}

private fun normalizeLanguage(language: String): String =
    language.trim().lowercase().substringBefore(' ').removePrefix("language-")

private fun specFor(language: String): LanguageSpec = when (language) {
    "kotlin", "kt", "kts" -> LanguageSpec(keywords = KOTLIN_KEYWORDS)
    "java" -> LanguageSpec(keywords = JAVA_KEYWORDS)
    "python", "py", "python3" -> LanguageSpec(
        keywords = PYTHON_KEYWORDS,
        commentStyle = CommentStyle.HASH,
    )

    "javascript", "js", "jsx", "typescript", "ts", "tsx", "node" ->
        LanguageSpec(keywords = JS_KEYWORDS)

    "c", "h", "cpp", "c++", "cc", "cxx", "hpp", "csharp", "cs" ->
        LanguageSpec(keywords = CPP_KEYWORDS)

    "go", "golang" -> LanguageSpec(keywords = GO_KEYWORDS)
    "rust", "rs" -> LanguageSpec(keywords = RUST_KEYWORDS)
    "sql", "sqlite", "postgres", "postgresql", "mysql" ->
        LanguageSpec(keywords = SQL_KEYWORDS, commentStyle = CommentStyle.SQL)

    "bash", "sh", "zsh", "shell", "console" -> LanguageSpec(
        keywords = BASH_KEYWORDS,
        commentStyle = CommentStyle.HASH,
    )

    "json" -> LanguageSpec(commentStyle = CommentStyle.NONE, isJson = true)
    "jsonc", "json5" -> LanguageSpec(commentStyle = CommentStyle.C_LIKE, isJson = true)
    "xml", "html", "xhtml", "svg" ->
        LanguageSpec(commentStyle = CommentStyle.HTML, isMarkup = true)

    "yaml", "yml", "toml", "ini", "properties" -> LanguageSpec(
        literals = DEFAULT_LITERALS + setOf("yes", "no", "on", "off"),
        commentStyle = CommentStyle.HASH,
    )

    "text", "txt", "plain", "plaintext", "md", "markdown" ->
        LanguageSpec(isPlainText = true)

    else -> LanguageSpec()
}

private fun buildPattern(spec: LanguageSpec): String {
    val never = "(?!x)x"
    val triple = "\"\"\"[\\s\\S]*?\"\"\"|'''[\\s\\S]*?'''"
    val comment = when (spec.commentStyle) {
        CommentStyle.C_LIKE -> "//[^\\n]*|/\\*[\\s\\S]*?\\*/"
        CommentStyle.HASH -> "#[^\\n]*"
        CommentStyle.SQL -> "--[^\\n]*|/\\*[\\s\\S]*?\\*/"
        CommentStyle.HTML -> "<!--[\\s\\S]*?-->"
        CommentStyle.NONE -> never
    }
    val string = "\"(?:\\\\.|[^\"\\\\\\n])*\"|'(?:\\\\.|[^'\\\\\\n])*'|`(?:\\\\.|[^`\\\\])*`"
    val number = "\\b\\d+(?:\\.\\d+)?(?:[eE][+-]?\\d+)?\\b"
    val word = "\\b[A-Za-z_][A-Za-z0-9_]*\\b"
    val tag = if (spec.isMarkup) "</?[A-Za-z][A-Za-z0-9:_-]*" else never

    return "(?m)($triple)|($comment)|($string)|($number)|($word)|($tag)"
}

private fun wordStyle(
    token: String,
    code: String,
    nextIndex: Int,
    spec: LanguageSpec,
    palette: CodePalette,
): SpanStyle? {
    val lower = token.lowercase()
    return when {
        lower in spec.literals -> SpanStyle(color = palette.number)
        lower in spec.keywords -> SpanStyle(color = palette.keyword, fontWeight = FontWeight.Medium)
        isFollowedByChar(code, nextIndex, '(') -> SpanStyle(color = palette.function)
        else -> null
    }
}

private fun isFollowedByColon(code: String, from: Int): Boolean =
    isFollowedByChar(code, from, ':')

private fun isFollowedByChar(code: String, from: Int, target: Char): Boolean {
    var index = from
    while (index < code.length && (code[index] == ' ' || code[index] == '\t')) index++
    return index < code.length && code[index] == target
}
