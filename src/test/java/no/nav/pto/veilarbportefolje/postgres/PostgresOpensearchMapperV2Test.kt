package no.nav.pto.veilarbportefolje.postgres

import no.nav.common.types.identer.AktorId
import no.nav.common.types.identer.Fnr
import no.nav.common.types.identer.NorskIdent
import no.nav.pto.veilarbportefolje.arbeidssoeker.v3.ArbeidssoekerregisterRepository
import no.nav.pto.veilarbportefolje.arbeidssoeker.v3.domene.AggregertPeriodeEntity
import no.nav.pto.veilarbportefolje.arbeidssoeker.v3.domene.Profileringsresultat
import no.nav.pto.veilarbportefolje.arbeidssoeker.v3.domene.Utdanning
import no.nav.pto.veilarbportefolje.config.ApplicationConfigTest
import no.nav.pto.veilarbportefolje.cv.CVRepositoryV2
import no.nav.pto.veilarbportefolje.database.PostgresTable.*
import no.nav.pto.veilarbportefolje.hendelsesfilter.HendelseRepository
import no.nav.pto.veilarbportefolje.hendelsesfilter.Kategori
import no.nav.pto.veilarbportefolje.hendelsesfilter.genererRandomHendelse
import no.nav.pto.veilarbportefolje.kafka.KafkaRecordMetadata
import no.nav.pto.veilarbportefolje.opensearch.domene.PortefoljebrukerOpensearchModell
import no.nav.pto.veilarbportefolje.persononinfo.PdlIdentRepository
import no.nav.pto.veilarbportefolje.persononinfo.domene.PDLIdent
import no.nav.pto.veilarbportefolje.persononinfo.domene.PDLIdent.Gruppe
import no.nav.pto.veilarbportefolje.sykmeldt.SykmeldtRepository
import no.nav.pto.veilarbportefolje.sykmeldt.dto.OppfolgingstilfelleDTO
import no.nav.pto.veilarbportefolje.sisteoppfolging.sisteaktivitet.AktivitetReferenseDTO
import no.nav.pto.veilarbportefolje.sisteoppfolging.sisteaktivitet.SisteAktivitetMeldingDTO
import no.nav.pto.veilarbportefolje.sisteoppfolging.sisteaktivitet.SisteAktivitetRepository
import no.nav.pto.veilarbportefolje.sisteoppfolging.sistedialog.DialogReferenseDTO
import no.nav.pto.veilarbportefolje.sisteoppfolging.sistedialog.SisteDialogMeldingDTO
import no.nav.pto.veilarbportefolje.sisteoppfolging.sistedialog.SisteDialogRepository
import no.nav.pto.veilarbportefolje.tiltakshendelse.TiltakshendelseRepository
import no.nav.pto.veilarbportefolje.tiltakshendelse.domain.Avsender
import no.nav.pto.veilarbportefolje.tiltakshendelse.domain.Tiltakstype
import no.nav.pto.veilarbportefolje.tiltakshendelse.dto.input.KafkaTiltakshendelse
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomAktorId
import no.nav.pto.veilarbportefolje.util.TestDataUtils.randomFnr
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate
import java.sql.Timestamp
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.util.*
import no.nav.pto.veilarbportefolje.arbeidssoeker.v3.domene.OpplysningerOmArbeidssoekerEntity as OpplysningerOmArbeidssoekerEntityV3
import no.nav.pto.veilarbportefolje.arbeidssoeker.v3.domene.ProfileringEntity as ProfileringEntityV3

@SpringBootTest(classes = [ApplicationConfigTest::class])
class PostgresOpensearchMapperV2Test(
    @param:Autowired val postgresOpensearchMapperV2: PostgresOpensearchMapperV2,
    @param:Autowired val pdlIdentRepository: PdlIdentRepository,
    @param:Autowired val hendelseRepository: HendelseRepository,
    @param:Autowired val jdbcTemplate: JdbcTemplate,
    @param:Autowired val sykmeldtRepository: SykmeldtRepository,
    @param:Autowired val arbeidssoekerregisterRepository: ArbeidssoekerregisterRepository,
    @param:Autowired val cvRepositoryV2: CVRepositoryV2,
    @param:Autowired val tiltakshendelseRepository: TiltakshendelseRepository,
    @param:Autowired val sisteAktivitetRepository: SisteAktivitetRepository,
    @param:Autowired val sisteDialogRepository: SisteDialogRepository,
) {

    @BeforeEach
    fun reset() {
        jdbcTemplate.update("TRUNCATE TABLE huskelapp")
        jdbcTemplate.update("TRUNCATE TABLE fargekategori")
        jdbcTemplate.update("TRUNCATE TABLE bruker_identer")
        jdbcTemplate.update("TRUNCATE TABLE nom_skjerming")
        jdbcTemplate.update("TRUNCATE TABLE ${BRUKER_REGISTRERT_CV.TABLE_NAME}")
        jdbcTemplate.update("TRUNCATE TABLE ${HENDELSE.TABLE_NAME}")
        jdbcTemplate.update("TRUNCATE TABLE ${ARBEIDSSOEKERREGISTER_DATA.TABLE_NAME}")
        jdbcTemplate.update("TRUNCATE TABLE tiltakshendelse")
        jdbcTemplate.update("TRUNCATE TABLE oppfolgingsbruker_arena_v2")
        jdbcTemplate.update("TRUNCATE TABLE ytelse_status_for_bruker")
        jdbcTemplate.update("TRUNCATE TABLE ${SISTE_OPPFOLGING_HENDELSE_AKTIVITET.TABLE_NAME}")
        jdbcTemplate.update("TRUNCATE TABLE ${SISTE_OPPFOLGING_HENDELSE_DIALOG.TABLE_NAME}")
    }

    @Test
    fun `flettInnSisteOppfolging kobler aktivitet og dialog til aktor`() {
        val aktorId = randomAktorId()
        val metadata = KafkaRecordMetadata(partition = 1, offset = 10L, key = aktorId.get())
        sisteAktivitetRepository.oppdaterSisteAktivitet(
            aktorId,
            SisteAktivitetMeldingDTO(
                sisteSamtalereferat = AktivitetReferenseDTO("2026-12-10T09:30:00Z", "referat-1"),
                sisteGjennomforteMote = null,
                nestePlanlagteMote = AktivitetReferenseDTO("2026-12-20T12:00:00Z", "mote-2"),
            ),
            metadata,
        )
        sisteDialogRepository.oppdaterSisteDialog(
            aktorId,
            SisteDialogMeldingDTO(
                sisteMeldingVeileder = DialogReferenseDTO("2026-12-11T08:00:00Z", 123456L),
                sisteMeldingBruker = DialogReferenseDTO("2026-12-11T08:05:00Z", 123457L),
            ),
            metadata.copy(offset = 11L),
        )
        val bruker = PortefoljebrukerOpensearchModell(aktoer_id = aktorId.get())

        postgresOpensearchMapperV2.flettInnData(listOf(bruker))

        assertThat(bruker.siste_oppfolging?.harSisteOppfolging?.samtalereferat?.id).isEqualTo("referat-1")
        assertThat(bruker.siste_oppfolging?.harSisteOppfolging?.samtalereferat?.tidspunkt)
            .isEqualTo("2026-12-10T09:30:00Z")
        assertThat(bruker.siste_oppfolging?.harSisteOppfolging?.mote).isNull()
        assertThat(bruker.siste_oppfolging?.nesteMote?.id).isEqualTo("mote-2")
        assertThat(bruker.siste_oppfolging?.harSisteOppfolging?.dialog?.sisteMeldingVeileder?.id)
            .isEqualTo("123456")
        assertThat(bruker.siste_oppfolging?.harSisteOppfolging?.dialog?.sisteMeldingVeileder?.tidspunkt)
            .isEqualTo("2026-12-11T08:00:00Z")
        assertThat(bruker.siste_oppfolging?.harSisteOppfolging?.dialog?.sisteMeldingBruker?.id)
            .isEqualTo("123457")
        assertThat(bruker.siste_oppfolging?.harSisteOppfolging?.dialog?.sisteMeldingBruker?.tidspunkt)
            .isEqualTo("2026-12-11T08:05:00Z")
    }

    @Test
    fun `flettInnHuskelapp skal finne aktiv huskelapp lagret på historisk fnr`() {
        val fnr = randomFnr().get()
        val historiskFnr = randomFnr().get()
        val huskelappId = UUID.randomUUID()
        val frist = LocalDate.now().plusDays(10)

        lagreIdenter(fnr, historisk = listOf(historiskFnr))
        lagreHuskelapp(huskelappId, historiskFnr, "0220", LocalDateTime.now(), frist, "kommentar")

        val bruker = PortefoljebrukerOpensearchModell(fnr = fnr)
        postgresOpensearchMapperV2.flettInnData(listOf(bruker))

        assertThat(bruker.huskelapp?.huskelappId).isEqualTo(huskelappId.toString())
        assertThat(bruker.huskelapp?.frist).isEqualTo(frist)
        assertThat(bruker.huskelapp?.kommentar).isEqualTo("kommentar")
        assertThat(bruker.huskelapp?.enhetId).isEqualTo("0220")
        assertThat(bruker.huskelapp?.endretAv).isEqualTo("Z123456")
    }

    @Test
    fun `flettInnHuskelapp skal ignorere inaktive huskelapper`() {
        val fnr = randomFnr().get()

        lagreIdenter(fnr)
        lagreHuskelapp(UUID.randomUUID(), fnr, "0220", LocalDateTime.now(), null, "inaktiv", status = "IKKE_AKTIV")

        val bruker = PortefoljebrukerOpensearchModell(fnr = fnr)
        postgresOpensearchMapperV2.flettInnData(listOf(bruker))

        assertThat(bruker.huskelapp).isNull()
    }

    @Test
    fun `flettInnFargekategori skal finne fargekategori lagret på historisk fnr`() {
        val fnr = randomFnr().get()
        val historiskFnr = randomFnr().get()

        lagreIdenter(fnr, historisk = listOf(historiskFnr))
        lagreFargekategori(historiskFnr, "FARGEKATEGORI_A", "0220", LocalDateTime.now())

        val bruker = PortefoljebrukerOpensearchModell(fnr = fnr)
        postgresOpensearchMapperV2.flettInnData(listOf(bruker))

        assertThat(bruker.fargekategori).isEqualTo("FARGEKATEGORI_A")
        assertThat(bruker.fargekategori_enhetId).isEqualTo("0220")
    }

    @Test
    fun `skal sette huskelapp og fargekategori til null når bruker ikke har noen`() {
        val fnr = randomFnr().get()
        lagreIdenter(fnr)

        val bruker = PortefoljebrukerOpensearchModell(fnr = fnr)
        postgresOpensearchMapperV2.flettInnData(listOf(bruker))

        assertThat(bruker.huskelapp).isNull()
        assertThat(bruker.fargekategori).isNull()
        assertThat(bruker.fargekategori_enhetId).isNull()
    }

    @Test
    fun `flettInnEldsteHendelsePerKategori skal velge eldste hendelse på tvers av aktive og historiske fnr`() {
        val fnr = randomFnr().get()
        val historiskFnr = randomFnr().get()
        val naa = ZonedDateTime.now().truncatedTo(ChronoUnit.MICROS)
        lagreIdenter(fnr, historisk = listOf(historiskFnr))
        val hendelsePaaHistoriskFnr = genererRandomHendelse(
            personIdent = NorskIdent.of(historiskFnr),
            kategori = Kategori.UTGATT_VARSEL,
            hendelseDato = naa.minusDays(1)
        )
        val hendelsePaaAktivFnr = genererRandomHendelse(
            personIdent = NorskIdent.of(fnr),
            kategori = Kategori.UTGATT_VARSEL,
            hendelseDato = naa
        )
        val annenKategoriPaaAktivFnr = genererRandomHendelse(
            personIdent = NorskIdent.of(fnr),
            kategori = Kategori.UDELT_SAMTALEREFERAT
        )
        hendelseRepository.insert(hendelsePaaHistoriskFnr)
        hendelseRepository.insert(hendelsePaaAktivFnr)
        hendelseRepository.insert(annenKategoriPaaAktivFnr)

        val bruker = PortefoljebrukerOpensearchModell(fnr = fnr)
        postgresOpensearchMapperV2.flettInnData(listOf(bruker))

        assertThat(bruker.hendelser).containsOnlyKeys(Kategori.UTGATT_VARSEL, Kategori.UDELT_SAMTALEREFERAT)
        assertThat(bruker.hendelser!![Kategori.UTGATT_VARSEL]).isEqualTo(hendelsePaaHistoriskFnr.hendelse)
        assertThat(bruker.hendelser!![Kategori.UDELT_SAMTALEREFERAT]).isEqualTo(annenKategoriPaaAktivFnr.hendelse)
    }

    @Test
    fun `flettInnEldsteHendelsePerKategori skal sette tomt kart når bruker ikke har hendelser`() {
        val fnr = randomFnr().get()
        lagreIdenter(fnr)

        val bruker = PortefoljebrukerOpensearchModell(fnr = fnr)
        postgresOpensearchMapperV2.flettInnData(listOf(bruker))

        assertThat(bruker.hendelser).isEmpty()
    }

    @Test
    fun `flettInnEldsteHendelsePerKategori skal ikke mappe hendelser på tvers av personer i samme batch`() {
        val fnr1 = randomFnr().get()
        val histFnr1 = randomFnr().get()
        val fnr2 = randomFnr().get()
        val histFnr2 = randomFnr().get()
        val fnr3 = randomFnr().get()
        val histFnr3 = randomFnr().get()
        val utenforBatchFnr = randomFnr().get()
        val naa = ZonedDateTime.now().truncatedTo(ChronoUnit.MICROS)

        lagreIdenter(fnr1, historisk = listOf(histFnr1))
        lagreIdenter(fnr2, historisk = listOf(histFnr2))
        lagreIdenter(fnr3, historisk = listOf(histFnr3))
        lagreIdenter(utenforBatchFnr)

        val p1EldsteUtgatt = genererRandomHendelse(
            personIdent = NorskIdent.of(histFnr1),
            kategori = Kategori.UTGATT_VARSEL,
            hendelseDato = naa.minusDays(3)
        )
        val p1NyereUtgatt = genererRandomHendelse(
            personIdent = NorskIdent.of(fnr1),
            kategori = Kategori.UTGATT_VARSEL,
            hendelseDato = naa.minusDays(1)
        )
        val p1Samtykke = genererRandomHendelse(
            personIdent = NorskIdent.of(fnr1),
            kategori = Kategori.SAMTYKKE_TIL_CVDELING,
            hendelseDato = naa.minusDays(2)
        )

        // Person 2 har enda eldre hendelse i UTGATT_VARSEL (på aktiv fnr) og en annen kategori på historisk fnr
        val p2EldsteUtgatt = genererRandomHendelse(
            personIdent = NorskIdent.of(fnr2),
            kategori = Kategori.UTGATT_VARSEL,
            hendelseDato = naa.minusDays(10)
        )
        val p2NyereUtgatt = genererRandomHendelse(
            personIdent = NorskIdent.of(histFnr2),
            kategori = Kategori.UTGATT_VARSEL,
            hendelseDato = naa.minusDays(4)
        )
        val p2UdeltSamtale = genererRandomHendelse(
            personIdent = NorskIdent.of(histFnr2),
            kategori = Kategori.UDELT_SAMTALEREFERAT,
            hendelseDato = naa.minusDays(6)
        )

        val utenforBatchHendelse = genererRandomHendelse(
            personIdent = NorskIdent.of(utenforBatchFnr),
            kategori = Kategori.UTGATT_VARSEL,
            hendelseDato = naa.minusDays(30)
        )

        listOf(
            p1EldsteUtgatt,
            p1NyereUtgatt,
            p1Samtykke,
            p2EldsteUtgatt,
            p2NyereUtgatt,
            p2UdeltSamtale,
            utenforBatchHendelse
        ).forEach { hendelseRepository.insert(it) }

        val bruker1 = PortefoljebrukerOpensearchModell(fnr = fnr1)
        val bruker2 = PortefoljebrukerOpensearchModell(fnr = fnr2)
        val bruker3 = PortefoljebrukerOpensearchModell(fnr = fnr3)

        postgresOpensearchMapperV2.flettInnData(listOf(bruker1, bruker2, bruker3))

        assertThat(bruker1.hendelser)
            .containsExactlyInAnyOrderEntriesOf(
                mapOf(
                    Kategori.UTGATT_VARSEL to p1EldsteUtgatt.hendelse,
                    Kategori.SAMTYKKE_TIL_CVDELING to p1Samtykke.hendelse
                )
            )
        assertThat(bruker2.hendelser)
            .containsExactlyInAnyOrderEntriesOf(
                mapOf(
                    Kategori.UTGATT_VARSEL to p2EldsteUtgatt.hendelse,
                    Kategori.UDELT_SAMTALEREFERAT to p2UdeltSamtale.hendelse
                )
            )
        assertThat(bruker3.hendelser).isEmpty()
    }

    @Test
    fun `flettInnEldsteHendelsePerKategori skal håndtere bruker med fnr null sammen med andre personer`() {
        val fnr = randomFnr().get()
        lagreIdenter(fnr)
        val hendelse = genererRandomHendelse(
            personIdent = NorskIdent.of(fnr),
            kategori = Kategori.UTGATT_VARSEL
        )
        hendelseRepository.insert(hendelse)

        val brukerUtenFnr = PortefoljebrukerOpensearchModell(fnr = null)
        val brukerMedFnr = PortefoljebrukerOpensearchModell(fnr = fnr)

        postgresOpensearchMapperV2.flettInnData(listOf(brukerUtenFnr, brukerMedFnr))

        assertThat(brukerUtenFnr.hendelser).isEmpty()
        assertThat(brukerMedFnr.hendelser)
            .containsExactlyInAnyOrderEntriesOf(mapOf(Kategori.UTGATT_VARSEL to hendelse.hendelse))
    }


    @Test
    fun `flettInnSykmeldt skal kun sette sykmeldt når sluttdato er i dag eller fram i tid`() {
        val fnrMedSluttIDag = randomFnr().get()
        val fnrMedUtloptPeriode = randomFnr().get()
        lagreIdenter(fnrMedSluttIDag)
        lagreIdenter(fnrMedUtloptPeriode)
        sykmeldtRepository.upsertSykmeldtperiode(
            fnrMedSluttIDag,
            OppfolgingstilfelleDTO(
                arbeidstakerAtTilfelleEnd = true,
                start = LocalDate.now().minusWeeks(2),
                end = LocalDate.now()
            )
        )
        sykmeldtRepository.upsertSykmeldtperiode(
            fnrMedUtloptPeriode,
            OppfolgingstilfelleDTO(
                arbeidstakerAtTilfelleEnd = true,
                start = LocalDate.now().minusWeeks(2),
                end = LocalDate.now().minusDays(1)
            )
        )

        val brukerMedSluttIDag = PortefoljebrukerOpensearchModell(fnr = fnrMedSluttIDag)
        val brukerMedUtloptPeriode = PortefoljebrukerOpensearchModell(fnr = fnrMedUtloptPeriode)
        postgresOpensearchMapperV2.flettInnData(listOf(brukerMedSluttIDag, brukerMedUtloptPeriode))

        assertThat(brukerMedSluttIDag.sykmeldt?.sluttdato).isEqualTo(LocalDate.now())
        assertThat(brukerMedUtloptPeriode.sykmeldt).isNull()
    }

    @Test
    fun `flettInnArbeidssoekerregisteret skal finne data lagret på historisk fnr`() {
        val fnr = randomFnr().get()
        val historiskFnr = randomFnr().get()
        lagreIdenter(fnr, historisk = listOf(historiskFnr))
        arbeidssoekerregisterRepository.lagreSisteArbeidssoekerPeriode(
            Fnr.of(historiskFnr),
            AggregertPeriodeEntity(
                identitetsnummer = historiskFnr,
                periodeId = UUID.randomUUID(),
                periodeStartTidspunkt = ZonedDateTime.parse("2024-04-23T12:00:00Z"),
                periodeAvsluttetTidspunkt = null,
                opplysninger = OpplysningerOmArbeidssoekerEntityV3(
                    opplysningId = UUID.randomUUID(),
                    opplysningJobbsituasjonBeskrivelse = listOf("ER_PERMITTERT"),
                    opplysningUtdanningNusKode = 3,
                    opplysningUtdanningBestatt = "JA",
                    opplysningUtdanningGodkjent = "VET_IKKE",
                    opplysningSendtInnTidspunkt = Instant.parse("2024-04-24T12:00:00Z")
                ),
                profilering = ProfileringEntityV3(
                    profileringId = UUID.randomUUID(),
                    profileringResultat = Profileringsresultat.OPPGITT_HINDRINGER.name,
                    profileringSendtInnTidspunkt = Instant.parse("2024-04-25T12:00:00Z")
                )
            )
        )

        val bruker = PortefoljebrukerOpensearchModell(fnr = fnr)
        postgresOpensearchMapperV2.flettInnData(listOf(bruker))

        val arbeidssoekerregisteret = bruker.arbeidssoekerregisteret
        assertThat(arbeidssoekerregisteret).isNotNull()
        assertThat(arbeidssoekerregisteret!!.periodeStartDato).isEqualTo(LocalDate.of(2024, 4, 23))
        assertThat(arbeidssoekerregisteret.periodeAvsluttetDato).isNull()
        assertThat(arbeidssoekerregisteret.opplysninger?.brukersSituasjoner).containsExactly("ER_PERMITTERT")
        assertThat(arbeidssoekerregisteret.opplysninger?.utdanning).isEqualTo(Utdanning.VIDEREGAENDE_GRUNNUTDANNING)
        assertThat(arbeidssoekerregisteret.opplysninger?.opplysningerSistSendtInnDato).isEqualTo(
            LocalDate.of(
                2024,
                4,
                24
            )
        )
        assertThat(arbeidssoekerregisteret.profilering?.profileringsResultat).isEqualTo(Profileringsresultat.OPPGITT_HINDRINGER)
    }

    @Test
    fun `flettInnArbeidssoekerregisteret skal sette null når bruker ikke har data`() {
        val fnr = randomFnr().get()
        lagreIdenter(fnr)

        val bruker = PortefoljebrukerOpensearchModell(fnr = fnr)
        postgresOpensearchMapperV2.flettInnData(listOf(bruker))

        assertThat(bruker.arbeidssoekerregisteret).isNull()
    }

    @Test
    fun `flettInnSkjerming skal finne skjerming lagret på historisk fnr`() {
        val fnr = randomFnr().get()
        val historiskFnr = randomFnr().get()
        val skjermetTil = LocalDateTime.now().plusDays(10).truncatedTo(ChronoUnit.MINUTES)
        lagreIdenter(fnr, historisk = listOf(historiskFnr))
        lagreSkjerming(historiskFnr, true, LocalDateTime.now().minusDays(1), skjermetTil)

        val bruker = PortefoljebrukerOpensearchModell(fnr = fnr)
        postgresOpensearchMapperV2.flettInnData(listOf(bruker))

        assertThat(bruker.egen_ansatt).isTrue()
        assertThat(bruker.skjermet_til).isEqualTo(skjermetTil)
    }

    @Test
    fun `flettInnCv skal finne cv lagret på historisk fnr`() {
        val fnr = randomFnr().get()
        val historiskFnr = randomFnr().get()
        lagreIdenter(fnr, historisk = listOf(historiskFnr))
        cvRepositoryV2.upsertCvRegistrert(Fnr.of(historiskFnr), null, true)

        val bruker = PortefoljebrukerOpensearchModell(fnr = fnr)
        postgresOpensearchMapperV2.flettInnData(listOf(bruker))

        assertThat(bruker.cv_eksistere).isTrue()
    }

    @Test
    fun `flettInnCv skal sette false når bruker ikke har cv`() {
        val fnr_cv_false = randomFnr().get()
        val fnr_ikke_cv_i_tabellen = randomFnr().get()
        lagreIdenter(fnr_cv_false)
        lagreIdenter(fnr_ikke_cv_i_tabellen)
        cvRepositoryV2.upsertCvRegistrert(Fnr.of(fnr_cv_false), null, false)

        val brukere = listOf(
            PortefoljebrukerOpensearchModell(fnr = fnr_cv_false),
            PortefoljebrukerOpensearchModell(fnr = fnr_ikke_cv_i_tabellen)
        )
        postgresOpensearchMapperV2.flettInnData(brukere)

        assertThat(brukere[0].cv_eksistere).isFalse()
        assertThat(brukere[1].cv_eksistere).isFalse()
    }

    @Test
    fun `flettInnEldsteTiltakshendelse skal velge eldste tiltakshendelse på tvers av aktive og historiske fnr`() {
        val fnr = randomFnr().get()
        val historiskFnr = randomFnr().get()
        val idPaHistoriskFnr = UUID.randomUUID()
        lagreIdenter(fnr, historisk = listOf(historiskFnr))
        lagreTiltakshendelse(idPaHistoriskFnr, historiskFnr, LocalDateTime.now().minusDays(1))
        lagreTiltakshendelse(UUID.randomUUID(), fnr, LocalDateTime.now())

        val bruker = PortefoljebrukerOpensearchModell(fnr = fnr)
        postgresOpensearchMapperV2.flettInnData(listOf(bruker))

        assertThat(bruker.tiltakshendelse?.id()).isEqualTo(idPaHistoriskFnr)
    }

    @Test
    fun `flettInnEldsteTiltakshendelse skal sette null når bruker ikke har tiltakshendelser`() {
        val fnr = randomFnr().get()
        lagreIdenter(fnr)

        val bruker = PortefoljebrukerOpensearchModell(fnr = fnr)
        postgresOpensearchMapperV2.flettInnData(listOf(bruker))

        assertThat(bruker.tiltakshendelse).isNull()
    }

    @Test
    fun `flettInnOppfolgingsbrukerArena skal finne kvalifiseringsgruppekode lagret på historisk fnr`() {
        val fnr = randomFnr().get()
        val historiskFnr = randomFnr().get()
        lagreIdenter(fnr, historisk = listOf(historiskFnr))
        lagreOppfolgingsbrukerArena(historiskFnr, "IKVAL", ZonedDateTime.now())

        val bruker = PortefoljebrukerOpensearchModell(fnr = fnr)
        postgresOpensearchMapperV2.flettInnData(listOf(bruker))

        assertThat(bruker.kvalifiseringsgruppekode).isEqualTo("IKVAL")
        assertThat(bruker.fnr).isEqualTo(fnr)
    }

    @Test
    fun `flettInnOppfolgingsbrukerArena skal beregne aapordinerutlopsdato for BATT`() {
        val fnr = randomFnr().get()
        val historiskFnr = randomFnr().get()
        val aktorId = randomAktorId().get()
        val endretDato = Timestamp.valueOf(LocalDateTime.of(2025, 1, 8, 12, 0))
        lagreIdenter(fnr, historisk = listOf(historiskFnr))
        lagreOppfolgingsbrukerArena(historiskFnr, "BATT", ZonedDateTime.now())
        jdbcTemplate.update(
            "INSERT INTO ytelse_status_for_bruker (aktoerid, aapmaxtiduke, antalldagerigjen, endret_dato) VALUES (?, ?, ?, ?)",
            aktorId, 10, 3, endretDato
        )

        val bruker = PortefoljebrukerOpensearchModell(fnr = fnr, aktoer_id = aktorId)
        postgresOpensearchMapperV2.flettInnData(listOf(bruker))

        assertThat(bruker.kvalifiseringsgruppekode).isEqualTo("BATT")
        assertThat(bruker.aapordinerutlopsdato).isEqualTo(LocalDate.of(2025, 3, 20))
    }

    @Test
    fun `flettInnOppfolgingsbrukerArena skal sette null når bruker ikke har data`() {
        val fnr = randomFnr().get()
        lagreIdenter(fnr)

        val bruker = PortefoljebrukerOpensearchModell(fnr = fnr, aktoer_id = randomAktorId().get())
        postgresOpensearchMapperV2.flettInnData(listOf(bruker))

        assertThat(bruker.kvalifiseringsgruppekode).isNull()
        assertThat(bruker.aapordinerutlopsdato).isNull()
    }

    private fun lagreOppfolgingsbrukerArena(fnr: String, kvalifiseringsgruppekode: String, endretDato: ZonedDateTime) {
        jdbcTemplate.update(
            "INSERT INTO oppfolgingsbruker_arena_v2 (fodselsnr, kvalifiseringsgruppekode, endret_dato) VALUES (?, ?, ?)",
            fnr, kvalifiseringsgruppekode, Timestamp.from(endretDato.toInstant())
        )
    }

    private fun lagreTiltakshendelse(id: UUID, fnr: String, opprettet: LocalDateTime) {
        tiltakshendelseRepository.upsertTiltakshendelseOgSjekkOmDenErEldst(
            KafkaTiltakshendelse(
                id, true, opprettet, "tekst", "http.cat/200", Tiltakstype.ARBFORB, Fnr.of(fnr), Avsender.KOMET
            )
        )
    }

    private fun lagreSkjerming(
        fnr: String,
        erSkjermet: Boolean,
        skjermetFra: LocalDateTime?,
        skjermetTil: LocalDateTime?
    ) {
        jdbcTemplate.update(
            "INSERT INTO nom_skjerming (fodselsnr, er_skjermet, skjermet_fra, skjermet_til) VALUES (?, ?, ?, ?)",
            fnr, erSkjermet, skjermetFra?.let(Timestamp::valueOf), skjermetTil?.let(Timestamp::valueOf)
        )
    }

    private fun lagreIdenter(fnr: String, historisk: List<String> = emptyList()) {
        pdlIdentRepository.upsertIdenter(
            listOf(
                PDLIdent(randomAktorId().get(), false, Gruppe.AKTORID),
                PDLIdent(fnr, false, Gruppe.FOLKEREGISTERIDENT)
            ) + historisk.map { PDLIdent(it, true, Gruppe.FOLKEREGISTERIDENT) }
        )
    }

    private fun lagreHuskelapp(
        huskelappId: UUID,
        fnr: String,
        enhetId: String,
        endretDato: LocalDateTime,
        frist: LocalDate?,
        kommentar: String?,
        status: String = "AKTIV"
    ) {
        jdbcTemplate.update(
            """
            INSERT INTO huskelapp (huskelapp_id, fnr, enhet_id, endret_av_veileder, endret_dato, frist, kommentar, status)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            """,
            huskelappId, fnr, enhetId, "Z123456", Timestamp.valueOf(endretDato),
            frist?.let { Timestamp.valueOf(it.atStartOfDay()) }, kommentar, status
        )
    }

    private fun lagreFargekategori(fnr: String, verdi: String, enhetId: String, sistEndret: LocalDateTime) {
        jdbcTemplate.update(
            """
            INSERT INTO fargekategori (id, fnr, verdi, sist_endret, sist_endret_av_veilederident, enhet_id)
            VALUES (?, ?, ?, ?, ?, ?)
            """,
            UUID.randomUUID(), fnr, verdi, Timestamp.valueOf(sistEndret), "Z123456", enhetId
        )
    }
}
