package no.nav.pto.veilarbportefolje.lagredefilter

import no.nav.pto.veilarbportefolje.auth.assertStatus
import no.nav.pto.veilarbportefolje.auth.somVeileder
import no.nav.pto.veilarbportefolje.lagredefilter.minefilter.MineFilterController
import no.nav.pto.veilarbportefolje.lagredefilter.minefilter.MineFilterService
import org.junit.jupiter.api.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.springframework.http.HttpStatus

class MineFilterControllerTilgangTest {

    private val mineFilterService: MineFilterService = mock(MineFilterService::class.java)
    private val controller = MineFilterController(mineFilterService)

    @Test
    fun `filter hentes for innlogget veileder`() {
        somVeileder("Z123456") { controller.hentFilterForVeileder() }

        verify(mineFilterService).hentFilterForVeileder("Z123456")
    }

    @Test
    fun `sletting er avgrenset til innlogget veileder og gir 404 for andres filter`() {
        `when`(mineFilterService.slettFilterForVeileder("Z123456", 42)).thenReturn(0)

        assertStatus(HttpStatus.NOT_FOUND) { somVeileder("Z123456") { controller.slettFilterForVeileder(42) } }
        verify(mineFilterService).slettFilterForVeileder("Z123456", 42)
    }
}
