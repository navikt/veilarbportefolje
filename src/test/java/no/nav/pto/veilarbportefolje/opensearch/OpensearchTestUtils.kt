package no.nav.pto.veilarbportefolje.opensearch

import no.nav.pto.veilarbportefolje.domene.Sorteringsfelt
import no.nav.pto.veilarbportefolje.domene.Sorteringsrekkefolge
import no.nav.pto.veilarbportefolje.domene.filtervalg.Filtervalg
import no.nav.pto.veilarbportefolje.domene.getFiltervalgDefaults
import no.nav.pto.veilarbportefolje.opensearch.domene.OpensearchBrukereMedAntall
import no.nav.pto.veilarbportefolje.opensearch.domene.PortefoljebrukerOpensearchModell
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomAktorId
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomFnr
import org.assertj.core.api.Assertions.assertThat
import java.util.*

fun lagBruker(
    enhet: String,
    veileder: String? = null,
    oppsett: PortefoljebrukerOpensearchModell.() -> Unit = {},
) = PortefoljebrukerOpensearchModell(
    aktoer_id = randomAktorId().get(),
    fnr = randomFnr().get(),
    oppfolging = true,
    enhet_id = enhet,
    veileder_id = veileder,
).apply(oppsett)

fun OpensearchService.hentTreffForFiltervalg(
    enhet: String,
    filtervalg: Filtervalg = getFiltervalgDefaults(),
    veileder: String? = null,
    sorteringsfelt: Sorteringsfelt = Sorteringsfelt.IKKE_SATT,
    rekkefolge: Sorteringsrekkefolge = Sorteringsrekkefolge.IKKE_SATT,
): OpensearchBrukereMedAntall = hentUsensurerteBrukereFraIndeks(
    enhet,
    Optional.ofNullable(veileder),
    rekkefolge,
    sorteringsfelt,
    filtervalg,
    null,
    null
)

fun assertTreff(respons: OpensearchBrukereMedAntall, forventet: Collection<PortefoljebrukerOpensearchModell>) {
    assertThat(respons.antall).isEqualTo(forventet.size)
    assertThat(respons.brukere.map { it.fnr }).containsExactlyInAnyOrderElementsOf(forventet.map { it.fnr })
}

fun assertTreff(respons: OpensearchBrukereMedAntall, vararg forventet: PortefoljebrukerOpensearchModell) =
    assertTreff(respons, forventet.toList())
