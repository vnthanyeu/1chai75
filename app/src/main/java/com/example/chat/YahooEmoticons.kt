package com.example.chat

import java.security.MessageDigest

object YahooEmoticons {
    const val ADMIN_CHECK = "a0013ad843588f588cc8f4cdb15abea09858c2c56c1d3e62951e1f794ac377cf"

    val emoticonList: List<Pair<String, String>> = listOf(
        ":)" to "🙂",
        ":(" to "🙁",
        ";)" to "😉",
        ":D" to "😃",
        ";;)" to "🥰",
        ">:D<" to "🤗",
        ":-/" to "😕",
        ":x" to "😍",
        ":\">" to "😳",
        ":P" to "😛",
        ":-*" to "😘",
        "=((" to "💔",
        ":-O" to "😮",
        "X(" to "😠",
        ":>" to "😏",
        "B-)" to "😎",
        ":-S" to "😟",
        "#:-S" to "😅",
        ">:)" to "😈",
        ":((" to "😭",
        ":))" to "😆",
        ":|" to "😐",
        "/:)" to "🤨",
        "=))" to "🤣",
        "O:-)" to "😇",
        ":-B" to "🤓",
        "=;" to "✋",
        "I-)" to "😴",
        "8-|" to "🙄",
        "L-)" to "😞",
        ":-&" to "🤢",
        ":-$" to "🤐",
        "[-(" to "😶",
        ":O)" to "🤡",
        "8-}" to "🤪",
        "<:-P" to "🥳",
        "(:|" to "🥱",
        "=P~" to "🤤",
        ":-?" to "🤔",
        "#-o" to "🤦",
        "=D>" to "👏",
        ":-SS" to "😬",
        "@-)" to "😵‍💫",
        ":^o" to "🤥",
        ":-w" to "⌛",
        ":-<" to "😔",
        ">:P" to "😝",
        "<):)" to "🤠",
        ":@)" to "🐷",
        "3:-O" to "🐮",
        ":(|)" to "🐵",
        "~:>" to "🐔",
        "@};-" to "🌹",
        "%%-" to "🍀",
        "**==" to "🚩",
        "(~~)" to "🎃",
        "~O)" to "☕",
        "*-:)" to "💡",
        "8-X" to "💀",
        "=:)" to "🐛",
        ">-)" to "👽",
        ":-L" to "😤",
        "[-O<" to "🙏",
        "$-)" to "🤑",
        ":-\"" to "😗",
        "b-(" to "🤕",
        ":)>-" to "✌️",
        "[-X" to "🙅",
        "\\:D/" to "💃",
        ">:/" to "💪",
        ";))" to "🤭",
        "o->" to "👦",
        "o=>" to "🧑",
        "o-+" to "👧",
        "(%)" to "☯️",
        ":-@" to "🗣️",
        "^:)^" to "🙇",
        ":-j" to "😁",
        "(*)" to "⭐",
        ":)]" to "📞",
        ":-c" to "🤙",
        "~X(" to "😖",
        ":-h" to "👋",
        ":-t" to "⏱️",
        "8->" to "😌",
        ":-??" to "🤷",
        "%-(" to "🙉",
        ":o3" to "🥺",
        "X_X" to "🙈",
        ":!!" to "⏩",
        "\\m/" to "🤘",
        ":-q" to "👎",
        ":-bd" to "👍",
        "^#(^" to "🫣",
        ":bz" to "🐝",
        ":ar!" to "🏴‍☠️",
        "[..]" to "🤖",
    )

    private val emoticonMap: Map<String, String> = emoticonList.associate { (code, emoji) ->
        code.lowercase() to emoji
    }

    private val emoticonRegex: Regex = Regex(
        emoticonList
            .map { it.first }
            .sortedByDescending { it.length }
            .joinToString("|") { Regex.escape(it) },
        RegexOption.IGNORE_CASE,
    )

    fun formatMessageWithEmoticons(text: String): String {
        if (text.isEmpty()) return text
        return emoticonRegex.replace(text) { match ->
            emoticonMap[match.value.lowercase()] ?: match.value
        }
    }

    fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
