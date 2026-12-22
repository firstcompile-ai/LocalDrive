package com.localdrive.app.ui.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation

class CodeSyntaxTransformation(
    private val extension: String,
    private val darkTheme: Boolean
) : VisualTransformation {

    private val keywordColor = if (darkTheme) Color(0xFFC792EA) else Color(0xFF7C3AED)
    private val stringColor = if (darkTheme) Color(0xFFC3E88D) else Color(0xFF15803D)
    private val commentColor = if (darkTheme) Color(0xFF697098) else Color(0xFF64748B)
    private val numberColor = if (darkTheme) Color(0xFFF78C6C) else Color(0xFFC2410C)
    private val tagColor = if (darkTheme) Color(0xFF82AAFF) else Color(0xFF1D4ED8)
    private val attrColor = if (darkTheme) Color(0xFFFFCB6B) else Color(0xFFB45309)

    private val keywordRegex = Regex(
        "\\b(fun|val|var|class|object|interface|enum|data|sealed|private|public|protected|internal|" +
            "override|return|if|else|when|for|while|do|try|catch|finally|import|package|suspend|null|" +
            "true|false|this|super|function|const|let|async|await|export|default|def|lambda|from|as|" +
            "SELECT|FROM|WHERE|INSERT|UPDATE|DELETE|CREATE|TABLE|echo|fi|then|done|new|static|void|" +
            "int|long|double|float|boolean|char|String|final|extends|implements)\\b"
    )
    private val stringRegex = Regex("\"([^\"\\\\]|\\\\.)*\"|'([^'\\\\]|\\\\.)*'")
    private val commentRegex = Regex("//[^\\n]*|/\\*[\\s\\S]*?\\*/|#[^\\n]*|<!--[\\s\\S]*?-->")
    private val numberRegex = Regex("\\b\\d+(\\.\\d+)?\\b")
    private val tagRegex = Regex("</?[a-zA-Z][a-zA-Z0-9:-]*|/?>")
    private val attrRegex = Regex("\\b[a-zA-Z_:][a-zA-Z0-9_.:-]*(?=\\s*=)")

    override fun filter(text: AnnotatedString): TransformedText {
        val raw = text.text
        if (raw.length > 60_000) {
            return TransformedText(text, OffsetMapping.Identity)
        }
        val builder = AnnotatedString.Builder(raw)
        val ext = extension.lowercase()

        // Numbers
        numberRegex.findAll(raw).forEach { m ->
            builder.addStyle(SpanStyle(color = numberColor), m.range.first, m.range.last + 1)
        }

        // Markup tags & attributes
        if (ext in setOf("html", "htm", "xml", "svg", "jsx", "tsx")) {
            attrRegex.findAll(raw).forEach { m ->
                builder.addStyle(SpanStyle(color = attrColor), m.range.first, m.range.last + 1)
            }
            tagRegex.findAll(raw).forEach { m ->
                builder.addStyle(SpanStyle(color = tagColor, fontWeight = FontWeight.Medium), m.range.first, m.range.last + 1)
            }
        }

        // Keywords
        if (ext !in setOf("txt", "csv", "tsv", "log")) {
            keywordRegex.findAll(raw).forEach { m ->
                builder.addStyle(SpanStyle(color = keywordColor, fontWeight = FontWeight.Medium), m.range.first, m.range.last + 1)
            }
        }

        // Strings
        stringRegex.findAll(raw).forEach { m ->
            builder.addStyle(SpanStyle(color = stringColor), m.range.first, m.range.last + 1)
        }

        // Comments last so they override inner styles cleanly
        if (ext !in setOf("json", "txt", "csv")) {
            commentRegex.findAll(raw).forEach { m ->
                val isHashAllowed = ext in setOf("py", "sh", "bash", "yaml", "yml", "toml", "properties", "ini")
                if (m.value.startsWith("#") && !isHashAllowed) return@forEach
                builder.addStyle(
                    SpanStyle(color = commentColor, fontStyle = FontStyle.Italic),
                    m.range.first,
                    m.range.last + 1
                )
            }
        }

        return TransformedText(builder.toAnnotatedString(), OffsetMapping.Identity)
    }
}
