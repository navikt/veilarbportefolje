package no.nav.pto.veilarbportefolje.cv

import no.nav.common.types.identer.AktorId
import no.nav.common.types.identer.Fnr
import no.nav.pto.veilarbportefolje.opensearch.OpensearchIndexerPaDatafelt
import no.nav.pto.veilarbportefolje.persononinfo.PdlIdentRepository
import no.nav.pto.veilarbportefolje.persononinfo.domene.IdenterForBruker
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.anyList
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.doThrow
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import java.util.Optional

class CVServiceV2Test {

    private lateinit var cvRepositoryV2: CVRepositoryV2
    private lateinit var pdlIdentRepository: PdlIdentRepository
    private lateinit var cvServiceV2: CVServiceV2

    private val aktorId = AktorId.of("1234567890123")
    private val fnr = Fnr.of("12345678901")

    @BeforeEach
    fun setup() {
        val opensearchIndexer = mock(OpensearchIndexerPaDatafelt::class.java)
        cvRepositoryV2 = mock(CVRepositoryV2::class.java)
        pdlIdentRepository = mock(PdlIdentRepository::class.java)
        `when`(pdlIdentRepository.hentFnrIdenterForBruker(anyString())).thenReturn(IdenterForBruker(emptyList()))
        cvServiceV2 = CVServiceV2(opensearchIndexer, cvRepositoryV2, pdlIdentRepository)
    }

    @Test
    fun slettCvData_skal_slette_cv_nar_fnr_finnes() {
        cvServiceV2.slettCvDataVedAvsluttOppfolging(aktorId, Optional.of(fnr))

        verify(cvRepositoryV2, times(1)).slettCvRegistrert(listOf(fnr))
    }

    @Test
    fun slettCvData_skal_slette_cv_paa_alle_fnr_identer() {
        val historiskFnr = Fnr.of("10987654321")
        `when`(pdlIdentRepository.hentFnrIdenterForBruker(fnr.get()))
            .thenReturn(IdenterForBruker(listOf(fnr.get(), historiskFnr.get())))

        cvServiceV2.slettCvDataVedAvsluttOppfolging(aktorId, Optional.of(fnr))

        verify(cvRepositoryV2, times(1)).slettCvRegistrert(listOf(fnr, historiskFnr))
    }

    @Test
    fun slettCvData_skal_ikke_slette_nar_fnr_er_tom() {
        cvServiceV2.slettCvDataVedAvsluttOppfolging(aktorId, Optional.empty())

        verify(cvRepositoryV2, never()).slettCvRegistrert(anyList())
    }

    @Test
    fun slettCvData_skal_ikke_kaste_exception_ved_feil() {
        doThrow(RuntimeException("DB-feil")).`when`(cvRepositoryV2).slettCvRegistrert(listOf(fnr))

        cvServiceV2.slettCvDataVedAvsluttOppfolging(aktorId, Optional.of(fnr))

        verify(cvRepositoryV2, times(1)).slettCvRegistrert(listOf(fnr))
    }
}
