package app.watchd.core.data.transfer

/** Minimal RFC 4180 CSV: quoted fields, doubled quotes, commas and newlines inside quotes. */
internal object Csv {
    private val SPECIAL = setOf(',', '"', '\n', '\r')

    fun escape(value: String?): String {
        val v = value.orEmpty()
        if (v.none { it in SPECIAL }) return v
        return "\"" + v.replace("\"", "\"\"") + "\""
    }

    fun row(vararg values: Any?): String = values.joinToString(",") { escape(it?.toString()) }

    fun parse(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val row = mutableListOf<String>()
        val field = StringBuilder()
        var quoted = false
        var i = 0
        fun endField() {
            row += field.toString()
            field.clear()
        }
        fun endRow() {
            endField()
            if (row.any { it.isNotEmpty() }) rows += row.toList()
            row.clear()
        }
        while (i < text.length) {
            val c = text[i]
            when {
                quoted && c == '"' && text.getOrNull(i + 1) == '"' -> {
                    field.append('"')
                    i++
                }
                c == '"' -> quoted = !quoted
                !quoted && c == ',' -> endField()
                !quoted && c == '\n' -> endRow()
                !quoted && c == '\r' -> Unit
                else -> field.append(c)
            }
            i++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) endRow()
        return rows
    }
}
