package no.nav.pto.veilarbportefolje.lagredefilter

import no.nav.common.token_client.client.AzureAdMachineToMachineTokenClient
import no.nav.common.token_client.client.AzureAdOnBehalfOfTokenClient
import no.nav.common.types.identer.EnhetId
import no.nav.poao_tilgang.client.Decision
import no.nav.pto.veilarbportefolje.auth.AuthService
import no.nav.pto.veilarbportefolje.auth.DENY
import no.nav.pto.veilarbportefolje.auth.PoaoTilgangWrapper
import no.nav.pto.veilarbportefolje.auth.assertStatus
import no.nav.pto.veilarbportefolje.auth.somVeileder
import no.nav.pto.veilarbportefolje.lagredefilter.veiledergrupper.VeiledergrupperController
import no.nav.pto.veilarbportefolje.lagredefilter.veiledergrupper.VeiledergrupperService
import no.nav.pto.veilarbportefolje.lagredefilter.veiledergrupper.domene.NyVeiledergruppeRequest
import no.nav.pto.veilarbportefolje.lagredefilter.veiledergrupper.domene.OppdaterVeiledergruppeRequest
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.Arguments
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.Mockito.mock
import org.mockito.Mockito.verifyNoInteractions
import org.mockito.Mockito.`when`
import org.springframework.http.HttpStatus

class VeiledergrupperControllerTilgangTest {

    private val poaoTilgangWrapper: PoaoTilgangWrapper = mock(PoaoTilgangWrapper::class.java)
    private val veiledergrupperService: VeiledergrupperService = mock(VeiledergrupperService::class.java)
    private val controller = VeiledergrupperController(
        AuthService(
            mock(AzureAdOnBehalfOfTokenClient::class.java),
            mock(AzureAdMachineToMachineTokenClient::class.java),
            poaoTilgangWrapper
        ),
        veiledergrupperService
    )

    @ParameterizedTest(name = "{0}")
    @MethodSource("endepunkter")
    fun `alle endepunkter krever tilgang til enheten`(
        @Suppress("UNUSED_PARAMETER") navn: String,
        kall: (VeiledergrupperController, String) -> Any?
    ) {
        `when`(poaoTilgangWrapper.harVeilederTilgangTilEnhet(EnhetId.of(ENHET))).thenReturn(DENY)

        assertStatus(HttpStatus.FORBIDDEN) { somVeileder("Z123456") { kall(controller, ENHET) } }
        verifyNoInteractions(veiledergrupperService)
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("endepunkter")
    fun `alle endepunkter avviser ugyldig enhet`(
        @Suppress("UNUSED_PARAMETER") navn: String,
        kall: (VeiledergrupperController, String) -> Any?
    ) {
        assertStatus(HttpStatus.BAD_REQUEST) { somVeileder("Z123456") { kall(controller, "1") } }
        verifyNoInteractions(poaoTilgangWrapper, veiledergrupperService)
    }

    @Test
    fun `sletting av gruppe som ikke finnes pa enheten gir 404`() {
        `when`(poaoTilgangWrapper.harVeilederTilgangTilEnhet(EnhetId.of(ENHET))).thenReturn(Decision.Permit)
        `when`(veiledergrupperService.slettVeiledergruppeForEnhet(ENHET, 42)).thenReturn(0)

        assertStatus(HttpStatus.NOT_FOUND) { somVeileder("Z123456") { controller.slettVeiledergruppe(ENHET, 42) } }
    }

    companion object {
        private const val ENHET = "0123"

        @JvmStatic
        fun endepunkter() = listOf(
            Arguments.of(
                "hent",
                { c: VeiledergrupperController, enhet: String -> c.hentVeiledergrupperForEnhet(enhet) }),
            Arguments.of(
                "lagre",
                { c: VeiledergrupperController, enhet: String ->
                    c.lagreNyVeiledergrupperForEnhet(enhet, NyVeiledergruppeRequest("Gruppe", listOf("Z1")))
                }),
            Arguments.of(
                "oppdater",
                { c: VeiledergrupperController, enhet: String ->
                    c.oppdaterLagretVeilederGruppeForEnhet(enhet, OppdaterVeiledergruppeRequest(1, "Gruppe", listOf("Z1")))
                }),
            Arguments.of(
                "slett",
                { c: VeiledergrupperController, enhet: String -> c.slettVeiledergruppe(enhet, 1) }),
        )
    }
}
