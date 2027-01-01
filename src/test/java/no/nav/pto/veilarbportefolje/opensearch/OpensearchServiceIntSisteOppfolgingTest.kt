package no.nav.pto.veilarbportefolje.opensearch

import no.nav.pto.veilarbportefolje.domene.filtervalg.SisteOppfolging
import no.nav.pto.veilarbportefolje.domene.getFiltervalgDefaults
import no.nav.pto.veilarbportefolje.domene.opensearchmodell.SisteOppfolging as SisteOppfolgingData
import no.nav.pto.veilarbportefolje.domene.opensearchmodell.SisteOppfolgingForOpensearch
import no.nav.pto.veilarbportefolje.domene.opensearchmodell.SisteOppfolgingReferanseForOpensearch
import no.nav.pto.veilarbportefolje.util.EndToEndTest
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomNavKontor
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomVeilederId
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired

class OpensearchServiceIntSisteOppfolgingTest @Autowired constructor(
    private val opensearchService: OpensearchService,
) : EndToEndTest() {

    @Test
    fun `filtrerer paa siste oppfoelging, ikke bare om siste_oppfoelging finnes`() {
        val enhet = randomNavKontor().value
        val veileder = randomVeilederId().value!!
        val medSisteOppfolging = lagBruker(enhet, veileder) {
            siste_oppfolging = SisteOppfolgingForOpensearch(
                harSisteOppfolging = SisteOppfolgingData(
                    samtalereferat = SisteOppfolgingReferanseForOpensearch("samtale-id", "2026-12-01")
                )
            )
        }
        val kunNesteMote = lagBruker(enhet, veileder) {
            siste_oppfolging = SisteOppfolgingForOpensearch(
                nesteMote = SisteOppfolgingReferanseForOpensearch("mote-id", "2026-12-02")
            )
        }
        val utenSisteOppfolging = lagBruker(enhet, veileder)
        skrivTilIndeksOgRefresh(medSisteOppfolging, kunNesteMote, utenSisteOppfolging)

        fun hent(filter: SisteOppfolging) =
            opensearchService.hentTreffForFiltervalg(enhet, getFiltervalgDefaults().copy(sisteOppfolging = filter), veileder)

        assertTreff(hent(SisteOppfolging.HAR_SISTE_OPPFOLGING), medSisteOppfolging)
        assertTreff(
            hent(SisteOppfolging.HAR_IKKE_SISTE_OPPFOLGING),
            kunNesteMote,
            utenSisteOppfolging
        )
    }
}
