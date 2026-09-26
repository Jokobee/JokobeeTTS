package com.jokobee.tts.core

import android.content.Context
import java.io.InputStream

/** Loads a pronunciation lexicon from a TSV. */
public class TsvLexiconLoader private constructor(
    private val lang: String,
    private val entries: Map<String, String>,
) : LexiconSource {

    override fun lookup(word: String, lang: String): String? =
        if (lang == this.lang) entries[word.lowercase()] else null

    public val size: Int get() = entries.size

    public companion object {
        /** Parses a TSV stream */
        public fun fromStream(
            input: InputStream,
            lang: String,
            alphabet: PhoneticAlphabet = PhoneticAlphabet.IPA,
            onWarn: (String) -> Unit = {},
        ): TsvLexiconLoader {
            val map = HashMap<String, String>()
            input.bufferedReader().useLines { lines ->
                for (raw in lines) {
                    val line = raw.trimEnd('\n', '\r')
                    if (line.isBlank() || line.trimStart().startsWith("#")) continue
                    val tab = line.indexOf('\t')
                    if (tab < 0) { onWarn(line); continue }
                    val word = line.substring(0, tab).trim()
                    val pron = line.substring(tab + 1).trim()
                    if (word.isEmpty() || pron.isEmpty()) continue
                    map[word.lowercase()] = alphabet.toIpa(pron, onWarn)
                }
            }
            return TsvLexiconLoader(lang, map)
        }

        /**
         * Loads from an asset.
         *
         * ⚠️ [onWarn] is forwarded, and that is the point of it being here.
         *
         * This overload used to call [fromStream] without it, so the parameter fell back to
         * its no-op default: a line with no tab, or an IPA symbol the alphabet cannot map,
         * was dropped and nothing said so. The same TSV parsed through [fromStream] reported
         * both. A lexicon that silently loses entries is worse than one that fails to load —
         * the word simply comes out mispronounced, and the cause is invisible.
         *
         * The two most recent defects fixed in this engine were both of this shape: the
         * custom lexicon ignored on the English path, and out-of-vocabulary phonemes dropped
         * by the tokenizer. Both returned normally.
         */
        public fun fromAsset(
            context: Context,
            assetPath: String,
            lang: String,
            alphabet: PhoneticAlphabet = PhoneticAlphabet.IPA,
            onWarn: (String) -> Unit = {},
        ): TsvLexiconLoader =
            fromStream(context.assets.open(assetPath), lang, alphabet, onWarn)
    }
}
