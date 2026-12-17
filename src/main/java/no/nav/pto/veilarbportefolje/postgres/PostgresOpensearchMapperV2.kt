package no.nav.pto.veilarbportefolje.postgres

import no.nav.common.types.identer.Fnr
import no.nav.poao_tilgang.client.NorskIdent
import no.nav.pto.veilarbportefolje.arbeidssoeker.v3.ArbeidssoekerregisterRepository
import no.nav.pto.veilarbportefolje.arenapakafka.ytelser.YtelsesStatusRepositoryV2
import no.nav.pto.veilarbportefolje.arbeidssoeker.v3.domene.toArbeidssoekerregisteretForOpensearch
import no.nav.pto.veilarbportefolje.cv.CVRepositoryV2
import no.nav.pto.veilarbportefolje.domene.HuskelappForBruker
import no.nav.pto.veilarbportefolje.domene.opensearchmodell.SykmeldtForOpensearch
import no.nav.pto.veilarbportefolje.fargekategori.FargekategoriRepository
import no.nav.pto.veilarbportefolje.hendelsesfilter.HendelseRepository
import no.nav.pto.veilarbportefolje.huskelapp.HuskelappRepository
import no.nav.pto.veilarbportefolje.opensearch.domene.PortefoljebrukerOpensearchModell
import no.nav.pto.veilarbportefolje.oppfolgingsbruker.OppfolgingsbrukerRepositoryV3
import no.nav.pto.veilarbportefolje.persononinfo.PdlIdentRepository
import no.nav.pto.veilarbportefolje.persononinfo.domene.NorskIdentMedHistorikk
import no.nav.pto.veilarbportefolje.skjerming.SkjermingRepository
import no.nav.pto.veilarbportefolje.sykmeldt.SykmeldtRepository
import no.nav.pto.veilarbportefolje.sykmeldt.domene.SykmeldtEntity
import no.nav.pto.veilarbportefolje.sisteoppfolging.SisteOppfolgingRepository
import no.nav.pto.veilarbportefolje.tiltakshendelse.TiltakshendelseRepository
import no.nav.pto.veilarbportefolje.util.DateUtils
import org.springframework.stereotype.Service
import java.time.LocalDate
import java.time.LocalDateTime
import no.nav.common.types.identer.NorskIdent as NorskIdentType


// V2 versjon i kotlin som vi kan flytte alle nye "flett inn" funksjoner til.
// Etterhvert kan vi få V1 over til kotlin og slå de sammen, men nå kan vi ta de gradvis.
@Service
class PostgresOpensearchMapperV2(
    private val huskelappRepository: HuskelappRepository,
    private val fargekategoriRepository: FargekategoriRepository,
    private val hendelseRepository: HendelseRepository,
    private val pdlIdentRepository: PdlIdentRepository,
    private val sykmeldtRepository: SykmeldtRepository,
    private val arbeidssoekerregisterRepository: ArbeidssoekerregisterRepository,
    private val skjermingRepository: SkjermingRepository,
    private val cvRepositoryV2: CVRepositoryV2,
    private val tiltakshendelseRepository: TiltakshendelseRepository,
    private val oppfolgingsbrukerRepositoryV3: OppfolgingsbrukerRepositoryV3,
    private val ytelsesStatusRepositoryV2: YtelsesStatusRepositoryV2,
    private val sisteOppfolgingRepository: SisteOppfolgingRepository,
) {

    fun flettInnData(brukere: List<PortefoljebrukerOpensearchModell>) {
        val fnrIdenterPerBruker = hentFnrIdenterPerBruker(pdlIdentRepository, brukere)
        flettInnHuskelapp(brukere, fnrIdenterPerBruker)
        flettInnFargekategori(brukere, fnrIdenterPerBruker)
        flettInnEldsteHendelsePerKategori(brukere, fnrIdenterPerBruker)
        flettInnSykmeldt(brukere, fnrIdenterPerBruker)
        flettInnArbeidssoekerregisteret(brukere, fnrIdenterPerBruker)
        flettInnSkjerming(brukere, fnrIdenterPerBruker)
        flettInnCv(brukere, fnrIdenterPerBruker)
        flettInnEldsteTiltakshendelse(brukere, fnrIdenterPerBruker)
        flettInnOppfolgingsbrukerArena(brukere, fnrIdenterPerBruker)
        flettInnSisteOppfolging(brukere)
    }

    private fun flettInnSisteOppfolging(brukere: List<PortefoljebrukerOpensearchModell>) {
        val aktorIder = brukere.mapNotNull { it.aktoer_id }.distinct()
        val sisteOppfolgingPerAktorId = sisteOppfolgingRepository.hentSisteOppfolgingPerAktorId(aktorIder)

        brukere.forEach { bruker ->
            bruker.siste_oppfolging = bruker.aktoer_id?.let(sisteOppfolgingPerAktorId::get)
        }
    }

    // ARENA DB LENKE: skal fjernes på sikt
    private fun flettInnOppfolgingsbrukerArena(
        brukere: List<PortefoljebrukerOpensearchModell>,
        fnrIdenterPerBruker: Map<NorskIdent, List<NorskIdentMedHistorikk>>
    ) {
        val oppfolgingsbrukerPerIdent =
            oppfolgingsbrukerRepositoryV3.hentOppfolgingsbrukerPerIdent(alleIdenter(fnrIdenterPerBruker))

        val battBrukere = mutableListOf<PortefoljebrukerOpensearchModell>()
        brukere.forEach { bruker ->
            val identer = bruker.fnr?.let { fnrIdenterPerBruker[it] } ?: emptyList()
            val oppfolgingsbruker = velgDataForPrioritertIdent(
                "oppfolgingsbruker_arena",
                bruker.fnr,
                identer,
                oppfolgingsbrukerPerIdent,
                { it.endret_dato()?.toLocalDateTime() ?: LocalDateTime.MIN }
            )

            bruker.kvalifiseringsgruppekode = oppfolgingsbruker?.kvalifiseringsgruppekode()
            bruker.aapordinerutlopsdato = null
            if (oppfolgingsbruker?.kvalifiseringsgruppekode() == "BATT" && bruker.aktoer_id != null) {
                battBrukere.add(bruker)
            }
        }

        if (battBrukere.isEmpty()) return
        val aapGrunnlagPerAktorId =
            ytelsesStatusRepositoryV2.hentAapOrdinerGrunnlagPerAktorId(battBrukere.map { it.aktoer_id })
        battBrukere.forEach { bruker ->
            val grunnlag = aapGrunnlagPerAktorId[bruker.aktoer_id] ?: return@forEach
            bruker.aapordinerutlopsdato = DateUtils.addWeeksToTodayAndGetNthDay(
                grunnlag.endretDato(),
                grunnlag.aapmaxtiduke(),
                grunnlag.antalldagerigjen()
            )
        }
    }

    // Tiltakshendelser er gyldige uavhengig av hvilken ident de er lagret på, så vi velger eldste på tvers av alle identer.
    private fun flettInnEldsteTiltakshendelse(
        brukere: List<PortefoljebrukerOpensearchModell>,
        fnrIdenterPerBruker: Map<NorskIdent, List<NorskIdentMedHistorikk>>
    ) {
        val tiltakshendelserPerIdent = tiltakshendelseRepository
            .hentTiltakshendelserForIdenter(alleIdenter(fnrIdenterPerBruker))
            .groupBy { it.fnr().get() }

        brukere.forEach { bruker ->
            val identer = bruker.fnr?.let { fnrIdenterPerBruker[it] } ?: emptyList()
            val eldsteTiltakshendelseForAlleIdenter = identer
                .flatMap { tiltakshendelserPerIdent[it.fnr] ?: emptyList() }
                .minByOrNull { it.opprettet() ?: LocalDateTime.MAX }
            bruker.tiltakshendelse = eldsteTiltakshendelseForAlleIdenter
        }
    }

    private fun flettInnCv(
        brukere: List<PortefoljebrukerOpensearchModell>,
        fnrIdenterPerBruker: Map<NorskIdent, List<NorskIdentMedHistorikk>>
    ) {
        val cvPerIdent = cvRepositoryV2.hentCvPerIdent(alleIdenter(fnrIdenterPerBruker))

        brukere.forEach { bruker ->
            val identer = bruker.fnr?.let { fnrIdenterPerBruker[it] } ?: emptyList()
            val cv = velgDataForPrioritertIdent(
                "cv",
                bruker.fnr,
                identer,
                cvPerIdent,
                { it.sisteMeldingMottatt ?: LocalDateTime.MIN }
            )

            bruker.cv_eksistere = cv?.cvEksisterer ?: false
        }
    }

    private fun flettInnArbeidssoekerregisteret(
        brukere: List<PortefoljebrukerOpensearchModell>,
        fnrIdenterPerBruker: Map<NorskIdent, List<NorskIdentMedHistorikk>>
    ) {
        val fnrs = alleIdenter(fnrIdenterPerBruker).map { Fnr.of(it) }
        val periodePerIdent = arbeidssoekerregisterRepository.hentArbeidssoekerregisterData(fnrs)
            .mapNotNull { data -> data.aggregertPeriode?.let { data.identitetsnummer to it } }
            .toMap()

        brukere.forEach { bruker ->
            val identer = bruker.fnr?.let { fnrIdenterPerBruker[it] } ?: emptyList()
            val periode = velgDataForPrioritertIdent(
                "arbeidssøkerregisteret",
                bruker.fnr,
                identer,
                periodePerIdent,
                { it.periodeStartTidspunkt.toLocalDateTime() }
            )

            bruker.arbeidssoekerregisteret = periode?.toArbeidssoekerregisteretForOpensearch()
        }
    }

    private fun flettInnSkjerming(
        brukere: List<PortefoljebrukerOpensearchModell>,
        fnrIdenterPerBruker: Map<NorskIdent, List<NorskIdentMedHistorikk>>
    ) {
        val skjermingPerIdent = skjermingRepository.hentSkjermingPerIdent(alleIdenter(fnrIdenterPerBruker))

        brukere.forEach { bruker ->
            val identer = bruker.fnr?.let { fnrIdenterPerBruker[it] } ?: emptyList()
            val skjerming = velgDataForPrioritertIdent(
                "skjerming",
                bruker.fnr,
                identer,
                skjermingPerIdent,
                { it.skjermetFra?.toLocalDateTime() ?: LocalDateTime.MIN }
            )

            bruker.egen_ansatt = skjerming?.erSkjermet ?: false
            bruker.skjermet_til = skjerming?.skjermetTil?.toLocalDateTime()
        }
    }

    private fun flettInnHuskelapp(
        brukere: List<PortefoljebrukerOpensearchModell>,
        fnrIdenterPerBruker: Map<NorskIdent, List<NorskIdentMedHistorikk>>
    ) {
        val aktivHuskelappPerIdent = huskelappRepository.hentAktivHuskelappPerIdent(alleIdenter(fnrIdenterPerBruker))

        brukere.forEach { bruker ->
            val identer = bruker.fnr?.let { fnrIdenterPerBruker[it] } ?: emptyList()
            val huskelapp = velgDataForPrioritertIdent(
                "huskelapp",
                bruker.fnr,
                identer,
                aktivHuskelappPerIdent,
                { it.endretDato()?.atStartOfDay() ?: LocalDateTime.MIN }
            )

            bruker.huskelapp = huskelapp
                ?.takeIf { it.frist() != null || it.kommentar() != null }
                ?.let {
                    HuskelappForBruker(
                        it.frist(),
                        it.kommentar(),
                        it.endretDato(),
                        it.endretAv().value,
                        it.huskelappId()?.toString(),
                        it.enhetId().get()
                    )
                }
        }
    }

    private fun flettInnFargekategori(
        brukere: List<PortefoljebrukerOpensearchModell>,
        fnrIdenterPerBruker: Map<NorskIdent, List<NorskIdentMedHistorikk>>
    ) {
        val fargekategoriPerIdent = fargekategoriRepository.hentFargekategoriPerIdent(alleIdenter(fnrIdenterPerBruker))

        brukere.forEach { bruker ->
            val identer = bruker.fnr?.let { fnrIdenterPerBruker[it] } ?: emptyList()
            val fargekategori = velgDataForPrioritertIdent(
                "fargekategori",
                bruker.fnr,
                identer,
                fargekategoriPerIdent,
                { it.sistEndret() ?: LocalDateTime.MIN }
            )

            bruker.fargekategori = fargekategori?.verdi()
            bruker.fargekategori_enhetId = fargekategori?.enhetId()
        }
    }

    private fun flettInnEldsteHendelsePerKategori(
        brukere: List<PortefoljebrukerOpensearchModell>,
        fnrIdenterPerBruker: Map<NorskIdent, List<NorskIdentMedHistorikk>>
    ) {
        val alleFnrIdenter = alleIdenter(fnrIdenterPerBruker).map { NorskIdentType.of(it) }
        val eldsteHendelserPerIdent = hendelseRepository
            .getEldstePerIdentOgKategori(alleFnrIdenter)
            .groupBy { it.personIdent.get() }

        brukere.forEach { bruker ->
            val identer = bruker.fnr?.let { fnrIdenterPerBruker[it] } ?: emptyList()
            bruker.hendelser = identer
                .flatMap { eldsteHendelserPerIdent[it.fnr].orEmpty() }
                .groupBy { it.kategori }
                .mapValues { (_, hendelserIKategori) ->
                    hendelserIKategori.minBy { it.hendelse.dato }.hendelse
                }
        }
    }

    private fun flettInnSykmeldt(
        brukere: List<PortefoljebrukerOpensearchModell>,
        fnrIdenterPerBruker: Map<NorskIdent, List<NorskIdentMedHistorikk>>
    ) {
        val sykmeldtForAlleIdenterPerBruker =
            sykmeldtRepository.hentSykmeldtPerioder(alleIdenter(fnrIdenterPerBruker))

        brukere.forEach { bruker ->
            val identer = bruker.fnr?.let { fnrIdenterPerBruker[it] } ?: emptyList()
            val aktuellPeriode = velgDataForPrioritertIdent(
                "sykmeldt",
                bruker.fnr,
                identer,
                sykmeldtForAlleIdenterPerBruker,
                SykmeldtEntity::radSistEndret
            )
            val periodeErGjeldende = aktuellPeriode != null && !aktuellPeriode.slutt.isBefore(LocalDate.now())

            bruker.sykmeldt = if (periodeErGjeldende) {
                SykmeldtForOpensearch(
                    startdato = aktuellPeriode.start,
                    sluttdato = aktuellPeriode.slutt,
                    harArbeidsgiver = aktuellPeriode.harArbeidsgiver
                )
            } else null
        }
    }
}
