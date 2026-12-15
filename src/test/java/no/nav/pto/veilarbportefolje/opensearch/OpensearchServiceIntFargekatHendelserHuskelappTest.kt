package no.nav.pto.veilarbportefolje.opensearch

import no.nav.common.types.identer.Fnr
import no.nav.pto.veilarbportefolje.domene.Statustall
import no.nav.pto.veilarbportefolje.domene.filtervalg.Brukerstatus
import no.nav.pto.veilarbportefolje.domene.getFiltervalgDefaults
import no.nav.pto.veilarbportefolje.fargekategori.FargekategoriVerdi
import no.nav.pto.veilarbportefolje.hendelsesfilter.Kategori
import no.nav.pto.veilarbportefolje.hendelsesfilter.genererRandomHendelse
import no.nav.pto.veilarbportefolje.opensearch.domene.PortefoljebrukerOpensearchModell
import no.nav.pto.veilarbportefolje.tiltakshendelse.domain.Tiltakshendelse
import no.nav.pto.veilarbportefolje.tiltakshendelse.domain.Tiltakstype
import no.nav.pto.veilarbportefolje.util.EndToEndTest
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomNavKontor
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomVeilederId
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.springframework.beans.factory.annotation.Autowired
import java.time.LocalDateTime
import java.util.*

class OpensearchServiceIntFargekatHendelserHuskelappTest @Autowired constructor(
    private val opensearchService: OpensearchService,
) : EndToEndTest() {

    private lateinit var enhet: String
    private lateinit var veileder: String

    @BeforeEach
    fun setup() {
        enhet = randomNavKontor().value
        veileder = randomVeilederId().value!!
    }

    @Test
    fun `skal filtrere paa fargekategori og paa brukere uten fargekategori`() {
        val kategoriA = lagBruker(enhet, veileder) { fargekategori(FargekategoriVerdi.FARGEKATEGORI_A) }
        val kategoriB = lagBruker(enhet, veileder) { fargekategori(FargekategoriVerdi.FARGEKATEGORI_B) }
        val kategoriD = lagBruker(enhet, veileder) { fargekategori(FargekategoriVerdi.FARGEKATEGORI_D) }
        val utenKategori = lagBruker(enhet, veileder)
        skrivTilIndeksOgRefresh(kategoriA, kategoriB, kategoriD, utenKategori)

        fun hentMedFargekategorier(vararg kategorier: String) = opensearchService.hentTreffForFiltervalg(
            enhet,
            getFiltervalgDefaults().copy(fargekategorier = kategorier.toList())
        )

        assertTreff(
            hentMedFargekategorier(FargekategoriVerdi.FARGEKATEGORI_A.name, FargekategoriVerdi.FARGEKATEGORI_B.name),
            kategoriA,
            kategoriB
        )
        assertTreff(hentMedFargekategorier("INGEN_KATEGORI"), utenKategori)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("hendelsesfiltre")
    fun `ferdigfilter og statustall skal kun telle brukere med hendelsen`(case: Hendelsecase) {
        val treff = List(2) { lagBruker(enhet, veileder, oppsett = case.treff) }
        val ikkeTreff = case.ikkeTreff.map { lagBruker(enhet, veileder, oppsett = it) }
        skrivTilIndeksOgRefresh(treff + ikkeTreff)

        val filtervalg = getFiltervalgDefaults().copy(ferdigfilterListe = listOf(case.ferdigfilter))
        assertTreff(opensearchService.hentTreffForFiltervalg(enhet, filtervalg), treff)
        assertThat(case.statustall(opensearchService.hentStatustallForVeilederPortefolje(veileder, enhet))).isEqualTo(2)
        assertThat(case.statustall(opensearchService.hentStatusTallForEnhetPortefolje(enhet))).isEqualTo(2)
    }

    class Hendelsecase(
        val ferdigfilter: Brukerstatus,
        val statustall: (Statustall) -> Long,
        val treff: PortefoljebrukerOpensearchModell.() -> Unit,
        val ikkeTreff: List<PortefoljebrukerOpensearchModell.() -> Unit>,
    ) {
        override fun toString() = ferdigfilter.name
    }

    private fun PortefoljebrukerOpensearchModell.fargekategori(verdi: FargekategoriVerdi) {
        fargekategori = verdi.name
        fargekategori_enhetId = enhet_id
    }

    companion object {
        private fun PortefoljebrukerOpensearchModell.hendelse(kategori: Kategori) {
            hendelser = mapOf(kategori to genererRandomHendelse(kategori).hendelse)
        }

        private fun PortefoljebrukerOpensearchModell.tiltakshendelse() {
            tiltakshendelse = Tiltakshendelse(
                UUID.randomUUID(),
                LocalDateTime.now(),
                "Forslag: Endre alt",
                "http.cat/200",
                Tiltakstype.ARBFORB,
                Fnr.of(fnr)
            )
        }

        @JvmStatic
        fun hendelsesfiltre() = listOf(
            Hendelsecase(
                Brukerstatus.TILTAKSHENDELSER,
                Statustall::getTiltakshendelser,
                treff = { tiltakshendelse() },
                ikkeTreff = listOf { tiltakshendelse = null },
            ),
            Hendelsecase(
                Brukerstatus.UTGATTE_VARSEL,
                Statustall::getUtgatteVarsel,
                treff = { hendelse(Kategori.UTGATT_VARSEL) },
                ikkeTreff = listOf({ hendelser = emptyMap() }, { hendelse(Kategori.KANDIDAT_FOR_UTMELDING) }),
            ),
            Hendelsecase(
                Brukerstatus.CV_KAN_DELES_STILLING_FRA_NAV,
                Statustall::getCvKanDelesStillingFraNav,
                treff = { hendelse(Kategori.SAMTYKKE_TIL_CVDELING) },
                ikkeTreff = listOf({ hendelser = emptyMap() }, { hendelse(Kategori.KANDIDAT_FOR_UTMELDING) }),
            ),
        )
    }
}
