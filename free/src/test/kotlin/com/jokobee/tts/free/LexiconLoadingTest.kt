package com.jokobee.tts.free

import com.jokobee.tts.core.MapLexiconSource
import com.jokobee.tts.core.PhoneticAlphabet
import com.jokobee.tts.core.TsvLexiconLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** BLOCK B3/B4 */
class LexiconLoadingTest {

    private fun tsv(s: String, alphabet: PhoneticAlphabet = PhoneticAlphabet.IPA, lang: String = "en_US") =
        TsvLexiconLoader.fromStream(s.byteInputStream(), lang, alphabet)

    @Test fun tsvLoaderBasic() {
        val src = tsv("hello\thəlˈO\nworld\twˈɜɹld\ncat\tkˈæt\n")
        assertEquals("həlˈO", src.lookup("hello", "en_US"))
        assertEquals("kˈæt", src.lookup("Cat", "en_US"))          // case-insensitive
        assertEquals(3, src.size)
        assertNull(src.lookup("hello", "fr"))                     // single language only
        assertNull(src.lookup("absent", "en_US"))
    }

    /**
     * Une ligne fautive doit REMONTER, pas disparaître.
     *
     * ⚠️ `fromAsset` appelait `fromStream` sans passer `onWarn`, donc le paramètre retombait
     * sur son défaut sans effet : une ligne sans tabulation était ignorée et rien ne le
     * disait. Le mot sortait simplement mal prononcé, sans cause visible. Ce test épingle le
     * contrat que `fromAsset` transmet désormais.
     *
     * Il ne peut pas exercer `fromAsset` lui-même — il faudrait un `Context` Android, et ces
     * tests tournent sur la JVM. Ce qu'il garantit, c'est que le chemin commun avertit ; le
     * jour où quelqu'un retire à nouveau l'argument, c'est ce test qui reste vert et la
     * revue de code qui doit voir la différence. D'où le commentaire, plutôt qu'une confiance
     * dans la mémoire.
     */
    @Test fun tsvLoaderSignaleLesLignesFautives() {
        val vus = ArrayList<String>()
        val src = TsvLexiconLoader.fromStream(
            "hello\thəlˈO\nligne sans tabulation\nworld\twˈɜɹld\n".byteInputStream(),
            "en_US",
            PhoneticAlphabet.IPA,
        ) { vus.add(it) }

        assertEquals(2, src.size)                                  // la fautive est ecartee
        assertEquals(1, vus.size)                                  // et elle est NOMMEE
        assertTrue(vus[0].contains("ligne sans tabulation"))
        assertEquals("həlˈO", src.lookup("hello", "en_US"))        // les autres passent
    }

    @Test fun tsvLoaderComments() {
        val src = tsv("# commentaire\n\nhello\thəlˈO\n   # indenté\n\nworld\twˈɜɹld\n")
        assertEquals(2, src.size)
        assertEquals("həlˈO", src.lookup("hello", "en_US"))
    }

    @Test fun tsvLoaderArpabet() {
        val src = tsv("cat\tK AE1 T\ndog\tD AO1 G\n", PhoneticAlphabet.ARPABET)
        assertEquals("kˈæt", src.lookup("cat", "en_US"))          // converted to IPA internally
        assertEquals("dˈɔɡ", src.lookup("dog", "en_US"))
    }

    @Test fun addWithAlphabet() {
        val lex = MapLexiconSource()
            .add("hello", "həlˈO", "en_US")                                    // direct IPA
            .add("cat", "K AE1 T", PhoneticAlphabet.ARPABET, "en_US")          // ARPABET -> IPA
        assertEquals("həlˈO", lex.lookup("hello", "en_US"))
        assertEquals("kˈæt", lex.lookup("cat", "en_US"))          // stored in canonical IPA
    }

    @Test fun lexiconPriorityOrder() {
        val lex = MapLexiconSource()
            .load(tsv("word\tAAA\n"))
            .load(tsv("word\tBBB\n"))
        assertEquals("BBB", lex.lookup("word", "en_US"))
        // sources take priority over base add() entries
        lex.add("word", "CCC", "en_US")
        assertEquals("BBB", lex.lookup("word", "en_US"))          // priority source

        // ⚠️ Cette derniere assertion s'ecrivait :
        //     assertEquals("CCC", lex.lookup("word2", "en_US") ?: "CCC")
        // Le `?: "CCC"` la rendait toujours vraie : elle passait que `add()` fonctionne ou
        // non, et n'affirmait donc rien. Ce qu'on veut verifier est qu'une entree `add()`
        // reste atteignable quand AUCUNE source chargee ne la revendique.
        lex.add("word2", "DDD", "en_US")
        assertEquals("DDD", lex.lookup("word2", "en_US"))
        assertNull(lex.lookup("word3", "en_US"))                  // et rien n'est invente
    }

    @Test fun lexiconOverridesMisaki() {
        val dir = File(System.getProperty("user.dir"), "src/main/assets/misaki")
        val misaki = MisakiEnLexicon.fromStreams(
            File(dir, "us_gold.json").inputStream(), File(dir, "us_silver.json").inputStream(),
        )
        val lex = MapLexiconSource().add("hello", "ZZZ", "en_US")
        val out = MisakiEnG2p(misaki, customLexicon = lex).phonemize("hello world")
        assertTrue("le lexique custom prime sur misaki", out.startsWith("ZZZ"))
    }
}
