package no.nav.pto.veilarbportefolje.opensearch.domene;

import java.util.List;

public record OpensearchBrukereMedAntall(int antall, List<PortefoljebrukerOpensearchModell> brukere) {
}
