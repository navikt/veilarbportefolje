package no.nav.pto.veilarbportefolje.controller

import no.nav.common.token_client.client.AzureAdMachineToMachineTokenClient
import no.nav.common.token_client.client.AzureAdOnBehalfOfTokenClient
import no.nav.common.types.identer.EnhetId
import no.nav.poao_tilgang.client.Decision
import no.nav.pto.veilarbportefolje.aktiviteter.AktivitetService
import no.nav.pto.veilarbportefolje.auth.AuthService
import no.nav.pto.veilarbportefolje.auth.BrukerinnsynTilganger
import no.nav.pto.veilarbportefolje.auth.DENY
import no.nav.pto.veilarbportefolje.auth.PoaoTilgangWrapper
import no.nav.pto.veilarbportefolje.auth.assertStatus
import no.nav.pto.veilarbportefolje.auth.somVeileder
import no.nav.pto.veilarbportefolje.domene.Sorteringsfelt
import no.nav.pto.veilarbportefolje.domene.VeilederId
import no.nav.pto.veilarbportefolje.domene.getFiltervalgDefaults
import no.nav.pto.veilarbportefolje.opensearch.OpensearchService
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when`
import org.springframework.http.HttpStatus

class VeilederControllerTilgangTest {

    private val veileder = "Z123456"
    private val enhet = "0123"

    private val poaoTilgangWrapper: PoaoTilgangWrapper = mock(PoaoTilgangWrapper::class.java)
    private val opensearchService: OpensearchService = mock(OpensearchService::class.java)
    private val aktivitetService: AktivitetService = mock(AktivitetService::class.java)
    private val controller = VeilederController(
        opensearchService,
        AuthService(
            mock(AzureAdOnBehalfOfTokenClient::class.java),
            mock(AzureAdMachineToMachineTokenClient::class.java),
            poaoTilgangWrapper
        ),
        aktivitetService
    )

    @Test
    fun `portefolje krever modiatilgang`() {
        `when`(poaoTilgangWrapper.harVeilederTilgangTilModia()).thenReturn(DENY)
        `when`(poaoTilgangWrapper.harVeilederTilgangTilEnhet(any())).thenReturn(Decision.Permit)

        assertStatus(HttpStatus.FORBIDDEN) { somVeileder(veileder) { hentPortefolje() } }
        verifyNoInteractions(opensearchService)
    }

    @Test
    fun `portefolje krever enhetstilgang`() {
        `when`(poaoTilgangWrapper.harVeilederTilgangTilModia()).thenReturn(Decision.Permit)
        `when`(poaoTilgangWrapper.harVeilederTilgangTilEnhet(any())).thenReturn(DENY)

        assertStatus(HttpStatus.FORBIDDEN) { somVeileder(veileder) { hentPortefolje() } }
        verifyNoInteractions(opensearchService)
    }

    @Test
    fun `statustall krever enhetstilgang`() {
        `when`(poaoTilgangWrapper.harVeilederTilgangTilEnhet(any())).thenReturn(DENY)

        assertStatus(HttpStatus.FORBIDDEN) {
            somVeileder(veileder) { controller.hentVeilederportefoljeStatustall(veileder, enhet) }
        }
        verifyNoInteractions(opensearchService)
    }

    @Test
    fun `moteplan krever enhetstilgang`() {
        `when`(poaoTilgangWrapper.harVeilederTilgangTilEnhet(any())).thenReturn(DENY)

        assertStatus(HttpStatus.FORBIDDEN) {
            somVeileder(veileder) { controller.hentMoteplanForVeileder(VeilederId.of(veileder), EnhetId.of(enhet)) }
        }
        verifyNoInteractions(aktivitetService)
    }

    @Test
    fun `moteplan sender veileders innsynstilganger videre`() {
        `when`(poaoTilgangWrapper.harVeilederTilgangTilEnhet(any())).thenReturn(Decision.Permit)
        `when`(poaoTilgangWrapper.harVeilederTilgangTilKode6()).thenReturn(DENY)
        `when`(poaoTilgangWrapper.harVeilederTilgangTilKode7()).thenReturn(Decision.Permit)
        `when`(poaoTilgangWrapper.harVeilederTilgangTilEgenAnsatt()).thenReturn(DENY)

        somVeileder(veileder) { controller.hentMoteplanForVeileder(VeilederId.of(veileder), EnhetId.of(enhet)) }

        verify(aktivitetService).hentMoteplan(
            VeilederId.of(veileder),
            EnhetId.of(enhet),
            BrukerinnsynTilganger(false, true, false)
        )
    }

    @Test
    fun `ugyldig enhet gir 400 uten tilgangssjekk`() {
        assertStatus(HttpStatus.BAD_REQUEST) {
            somVeileder(veileder) { controller.hentVeilederportefoljeStatustall(veileder, "ikke-en-enhet") }
        }
        verifyNoInteractions(poaoTilgangWrapper, opensearchService)
    }

    private fun hentPortefolje() = controller.hentPortefoljeForVeileder(
        veileder,
        enhet,
        null,
        null,
        "ikke_satt",
        Sorteringsfelt.IKKE_SATT.sorteringsverdi,
        getFiltervalgDefaults()
    )
}
