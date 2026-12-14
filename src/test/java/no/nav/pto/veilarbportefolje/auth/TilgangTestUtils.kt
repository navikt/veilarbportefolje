package no.nav.pto.veilarbportefolje.auth

import no.nav.common.auth.context.AuthContext
import no.nav.common.auth.context.AuthContextHolderThreadLocal
import no.nav.common.auth.context.UserRole
import no.nav.common.utils.fn.UnsafeSupplier
import no.nav.poao_tilgang.client.Decision
import no.nav.pto.veilarbportefolje.util.TestDataUtils
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.springframework.http.HttpStatus
import org.springframework.web.server.ResponseStatusException
import java.util.UUID

val DENY = Decision.Deny("", "")

fun <T> somVeileder(navIdent: String, kall: () -> T): T =
    AuthContextHolderThreadLocal.instance().withContext(
        AuthContext(UserRole.INTERN, TestDataUtils.generateJWT(navIdent, UUID.randomUUID().toString())),
        UnsafeSupplier { kall() }
    )

fun assertStatus(forventet: HttpStatus, kall: () -> Any?) {
    assertThatThrownBy { kall() }
        .isInstanceOf(ResponseStatusException::class.java)
        .extracting { (it as ResponseStatusException).statusCode }
        .isEqualTo(forventet)
}
