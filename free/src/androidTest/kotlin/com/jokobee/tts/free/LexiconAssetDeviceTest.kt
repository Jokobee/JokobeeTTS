package com.jokobee.tts.free

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.jokobee.tts.core.PhoneticAlphabet
import com.jokobee.tts.core.TsvLexiconLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * ON-DEVICE: `TsvLexiconLoader.fromAsset` remonte-t-il les lignes fautives ?
 *
 * ⚠️ Pourquoi ce test est sur l'appareil alors qu'un test JVM existe déjà.
 *
 * `fromAsset` appelait `fromStream` **sans passer `onWarn`**, donc le paramètre retombait sur
 * son défaut sans effet : une ligne sans tabulation était écartée en silence, le mot sortait
 * mal prononcé, et rien ne nommait la cause.
 *
 * Le test JVM (`LexiconLoadingTest.tsvLoaderSignaleLesLignesFautives`) passe sa propre lambda
 * directement à `fromStream`. Il épingle le comportement de `fromStream`, et il resterait
 * **vert** si quelqu'un retirait à nouveau l'argument dans `fromAsset` — il ne peut pas voir
 * le défaut pour lequel il a été écrit.
 *
 * Celui-ci passe par le vrai chemin, celui qui exige un `Context`, sur un asset qui contient
 * une ligne fautive exprès. C'est le seul des deux qui rougirait.
 */
@RunWith(AndroidJUnit4::class)
class LexiconAssetDeviceTest {

    @Test fun fromAssetRemonteLesLignesFautives() {
        val ctx = InstrumentationRegistry.getInstrumentation().context
        val vus = ArrayList<String>()

        val src = TsvLexiconLoader.fromAsset(
            ctx,
            "lexique_temoin.tsv",
            "fr",
            PhoneticAlphabet.IPA,
        ) { vus.add(it) }

        // Les deux entrees valides sont la, la fautive est ecartee.
        assertEquals(2, src.size)
        assertEquals("bɔ̃ʒuʁ", src.lookup("bonjour", "fr"))
        assertEquals("mɛʁsi", src.lookup("Merci", "fr"))          // cle insensible a la casse
        assertNull(src.lookup("bonjour", "es"))                   // une seule langue

        // Et surtout : la fautive a ete NOMMEE, pas avalee.
        assertEquals(1, vus.size)
        assertTrue("l'avertissement doit citer la ligne : ${vus.firstOrNull()}",
            vus[0].contains("ligne sans tabulation"))
    }
}
