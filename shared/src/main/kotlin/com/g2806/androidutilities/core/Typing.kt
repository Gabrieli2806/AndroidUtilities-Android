package com.g2806.androidutilities.core

import java.text.Normalizer

/** What the scrcpy server can type. It looks up a key for each character and skips the ones that have none. */
object TypedText {
    // The accented letters the server composes with a dead key: the map in KeyComposition of server 5.2.
    private const val ACCENTED =
        "ÀÁÂÃÄÈÉÊËÌÍÎÏÑÒÓÔÕÖÙÚÛÜÝàáâãäèéêëìíîïñòóôõöùúûüýÿĆćĈĉĜĝĤĥĨĩĴĵĹĺŃńŔŕŚśŜŝŨũŴŵŶŷŸŹźǴǵǸǹ" +
            "ḦḧḰḱḾḿṔṕẀẁẂẃẄẅẌẍẐẑẗẼẽỲỳỸỹ"

    /** The messages that put [text] into the focused field: typed where the server can, pasted where it cannot. */
    fun messages(text: String): List<ByteArray> {
        val composed = Normalizer.normalize(text, Normalizer.Form.NFC)
        val out = mutableListOf<ByteArray>()
        val run = StringBuilder()
        fun flush() {
            if (run.isEmpty()) return
            val s = run.toString()
            run.clear()
            if (canType(s)) s.chunked(100).forEach { out += ControlMessages.text(it) } else out += ControlMessages.setClipboard(0, s, paste = true)
        }
        for (c in composed) {
            if (c == '\n') { flush(); out += ControlMessages.press(Keys.ENTER) } else run.append(c)
        }
        flush()
        return out
    }

    fun canType(text: String) = text.all { it in ' '..'~' || it in ACCENTED }
}

/**
 * Turns what an Android keyboard does to its field into what the other device's field needs: some characters deleted,
 * then some typed. A keyboard rewrites the word it is composing over and over; only the difference is sent.
 */
class Composer {
    private var composing = ""

    data class Edit(val delete: Int, val insert: String)

    /** The keyboard shows [text] as the word being written. */
    fun compose(text: String): Edit = change(text).also { composing = text }

    /** The keyboard settled on [text]. */
    fun commit(text: String): Edit = change(text).also { composing = "" }

    /** The word stays as it is. */
    fun finish() { composing = "" }

    private fun change(text: String): Edit {
        var same = composing.commonPrefixWith(text).length
        // Never half an emoji.
        if (same > 0 && text.getOrNull(same - 1)?.isHighSurrogate() == true) same--
        return Edit(composing.codePointCount(same, composing.length), text.substring(same))
    }
}
