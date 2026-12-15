package no.nav.pto.veilarbportefolje.auth

import no.nav.common.token_client.client.AzureAdMachineToMachineTokenClient
import no.nav.common.token_client.client.AzureAdOnBehalfOfTokenClient
import no.nav.common.types.identer.EnhetId
import no.nav.common.types.identer.Fnr
import no.nav.poao_tilgang.client.Decision
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatNoException
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import org.springframework.http.HttpStatus

class AuthServiceTest {

    private val poaoTilgangWrapper: PoaoTilgangWrapper = mock(PoaoTilgangWrapper::class.java)
    private val authService = AuthService(
        mock(AzureAdOnBehalfOfTokenClient::class.java),
        mock(AzureAdMachineToMachineTokenClient::class.java),
        poaoTilgangWrapper
    )

    @Test
    fun `veileder uten modiatilgang far 403`() {
        `when`(poaoTilgangWrapper.harVeilederTilgangTilModia()).thenReturn(DENY)

        assertStatus(HttpStatus.FORBIDDEN) { authService.innloggetVeilederHarTilgangTilOppfolging() }
    }

    @Test
    fun `veileder med modiatilgang slipper gjennom`() {
        `when`(poaoTilgangWrapper.harVeilederTilgangTilModia()).thenReturn(Decision.Permit)

        assertThatNoException().isThrownBy { authService.innloggetVeilederHarTilgangTilOppfolging() }
    }

    @Test
    fun `veileder uten tilgang til bruker far 403`() {
        `when`(poaoTilgangWrapper.harTilgangTilPerson(Fnr.of("12345678910"))).thenReturn(DENY)

        assertStatus(HttpStatus.FORBIDDEN) { authService.innloggetVeilederHarTilgangTilBruker("12345678910") }
    }

    @Test
    fun `veileder uten tilgang til enhet far 403`() {
        `when`(poaoTilgangWrapper.harVeilederTilgangTilEnhet(EnhetId.of("0123"))).thenReturn(DENY)

        assertStatus(HttpStatus.FORBIDDEN) {
            somVeileder("Z123456") { authService.innloggetVeilederHarTilgangTilEnhet("0123") }
        }
    }

    @Test
    fun `veileder med tilgang til enhet slipper gjennom`() {
        `when`(poaoTilgangWrapper.harVeilederTilgangTilEnhet(EnhetId.of("0123"))).thenReturn(Decision.Permit)

        assertThatNoException().isThrownBy {
            somVeileder("Z123456") { authService.innloggetVeilederHarTilgangTilEnhet("0123") }
        }
    }

    @Test
    fun `feil mot poao-tilgang gir ikke tilgang`() {
        `when`(poaoTilgangWrapper.harVeilederTilgangTilModia()).thenThrow(RuntimeException("poao-tilgang nede"))
        `when`(poaoTilgangWrapper.harTilgangTilPerson(any())).thenThrow(RuntimeException("poao-tilgang nede"))
        `when`(poaoTilgangWrapper.harVeilederTilgangTilEnhet(any())).thenThrow(RuntimeException("poao-tilgang nede"))

        assertThatThrownBy { authService.innloggetVeilederHarTilgangTilOppfolging() }
        assertThatThrownBy { authService.innloggetVeilederHarTilgangTilBruker("12345678910") }
        assertThatThrownBy { somVeileder("Z123456") { authService.innloggetVeilederHarTilgangTilEnhet("0123") } }
    }

    @Test
    fun `enhetstilgang vurderes per enhet`() {
        `when`(poaoTilgangWrapper.harVeilederTilgangTilEnhet(EnhetId.of("0001"))).thenReturn(Decision.Permit)
        `when`(poaoTilgangWrapper.harVeilederTilgangTilEnhet(EnhetId.of("0002"))).thenReturn(DENY)

        assertThat(authService.harVeilederTilgangTilEnhet("Z111111", "0001")).isTrue()
        assertThat(authService.harVeilederTilgangTilEnhet("Z111111", "0002")).isFalse()
        assertThat(authService.harVeilederTilgangTilEnhet("Z111111", "0001")).isTrue()
    }

    @Test
    fun `brukerinnsyntilganger mappes fra riktig policy`() {
        `when`(poaoTilgangWrapper.harVeilederTilgangTilKode6()).thenReturn(Decision.Permit)
        `when`(poaoTilgangWrapper.harVeilederTilgangTilKode7()).thenReturn(DENY)
        `when`(poaoTilgangWrapper.harVeilederTilgangTilEgenAnsatt()).thenReturn(Decision.Permit)

        assertThat(authService.hentVeilederBrukerInnsynTilganger())
            .isEqualTo(BrukerinnsynTilganger(true, false, true))
    }
}
