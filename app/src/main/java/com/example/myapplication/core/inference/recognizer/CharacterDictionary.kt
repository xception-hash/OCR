package com.example.myapplication.core.inference.recognizer

object CharacterDictionary {

    fun loadFromYaml(yamlText: String): List<String> {
        val lines = yamlText.lines()
        val chars = mutableListOf<String>()
        var inCharacterDict = false

        for (line in lines) {
            val stripped = line.trimStart()
            if (stripped.startsWith("character_dict:")) {
                inCharacterDict = true
                continue
            }
            if (inCharacterDict) {
                if (stripped == "-") {
                    chars.add("")
                } else if (stripped.startsWith("- ")) {
                    // Do NOT trim() the value: it would eat whitespace glyphs such as
                    // U+3000 (ideographic space) that are legitimate dictionary entries.
                    val raw = stripped.removePrefix("- ")
                    val char = when {
                        raw.length >= 2 && raw.startsWith("'") && raw.endsWith("'") ->
                            raw.substring(1, raw.length - 1).replace("''", "'") // YAML single-quote escaping
                        raw.length >= 2 && raw.startsWith("\"") && raw.endsWith("\"") ->
                            raw.substring(1, raw.length - 1)
                        else -> raw
                    }
                    chars.add(char)
                } else if (stripped.isNotEmpty() && !stripped.startsWith("-")) {
                    break
                }
            }
        }

        return chars
    }
}
