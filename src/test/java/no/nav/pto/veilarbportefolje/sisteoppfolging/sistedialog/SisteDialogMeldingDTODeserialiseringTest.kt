package no.nav.pto.veilarbportefolje.sisteoppfolging.sistedialog

import no.nav.pto.veilarbportefolje.util.objectMapper
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class SisteDialogMeldingDTODeserialiseringTest {
    @Test
    fun `deserialiserer dialogId som long og tillater null dialog`() {
        val json = """
            {
                "sisteMeldingVeileder": {
                    "dialogId": 1234567890123,
                    "tidspunkt": "2026-12-11T12:00:00Z"
                },
                "sisteMeldingBruker": null
            }
        """.trimIndent()

        val melding = objectMapper.readValue(json, SisteDialogMeldingDTO::class.java)

        assertThat(melding.sisteMeldingVeileder?.dialogId).isEqualTo(1234567890123L)
        assertThat(melding.sisteMeldingVeileder?.tidspunkt).isEqualTo("2026-12-11T12:00:00Z")
        assertThat(melding.sisteMeldingBruker).isNull()
    }
}
