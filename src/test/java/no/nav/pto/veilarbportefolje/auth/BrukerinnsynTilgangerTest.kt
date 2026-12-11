package no.nav.pto.veilarbportefolje.auth

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class BrukerinnsynTilgangerTest {

    @ParameterizedTest(name = "diskresjonskode={0}, kode6={1}, kode7={2} -> {3}")
    @CsvSource(
        nullValues = ["null"],
        value = [
            "6,    true,  false, true",
            "6,    false, true,  false",
            "19,   true,  false, true",
            "19,   false, true,  false",
            "7,    false, true,  true",
            "7,    true,  false, false",
            "null, false, false, true",
            "99,   false, false, true",
        ]
    )
    fun `tilgang til adressebeskyttelse styres av riktig rolle`(
        diskresjonskode: String?,
        kode6: Boolean,
        kode7: Boolean,
        forventet: Boolean
    ) {
        val tilganger = BrukerinnsynTilganger(kode6, kode7, false)

        assertThat(tilganger.harTilgangTilAdressebeskyttelse(diskresjonskode)).isEqualTo(forventet)
    }

    @ParameterizedTest(name = "egenAnsatt={0}, skjermingtilgang={1} -> {2}")
    @CsvSource(
        "false, false, true",
        "true,  false, false",
        "true,  true,  true",
    )
    fun `skjermet bruker krever tilgang til skjerming`(
        egenAnsatt: Boolean,
        tilgangSkjerming: Boolean,
        forventet: Boolean
    ) {
        val tilganger = BrukerinnsynTilganger(true, true, tilgangSkjerming)

        assertThat(tilganger.harTilgangTilKonfidensiellInfo(null, egenAnsatt)).isEqualTo(forventet)
    }

    @Test
    fun `skjermet bruker med adressebeskyttelse krever begge tilganger`() {
        assertThat(BrukerinnsynTilganger(false, false, true).harTilgangTilKonfidensiellInfo("6", true)).isFalse()
        assertThat(BrukerinnsynTilganger(true, false, false).harTilgangTilKonfidensiellInfo("6", true)).isFalse()
        assertThat(BrukerinnsynTilganger(true, false, true).harTilgangTilKonfidensiellInfo("6", true)).isTrue()
    }

    @Test
    fun `harAlle krever alle tre tilganger`() {
        assertThat(BrukerinnsynTilganger(true, true, true).harAlle()).isTrue()
        assertThat(BrukerinnsynTilganger(false, true, true).harAlle()).isFalse()
        assertThat(BrukerinnsynTilganger(true, false, true).harAlle()).isFalse()
        assertThat(BrukerinnsynTilganger(true, true, false).harAlle()).isFalse()
    }
}
