package no.nav.pto.veilarbportefolje.domene.frontendmodell

import no.nav.pto.veilarbportefolje.aap.domene.AapRettighetstype
import no.nav.pto.veilarbportefolje.auth.BrukerinnsynTilganger
import no.nav.pto.veilarbportefolje.dagpenger.domene.DagpengerRettighetstype
import no.nav.pto.veilarbportefolje.domene.YtelseMapping
import no.nav.pto.veilarbportefolje.domene.filtervalg.AktivitetAvansertFilterverdier
import no.nav.pto.veilarbportefolje.domene.filtervalg.AktivitetFilterverdier
import no.nav.pto.veilarbportefolje.domene.filtervalg.Brukerstatus
import no.nav.pto.veilarbportefolje.domene.filtervalg.Filtervalg
import no.nav.pto.veilarbportefolje.domene.opensearchmodell.ArbeidssoekerregisteretForOpensearch
import no.nav.pto.veilarbportefolje.domene.opensearchmodell.SykmeldtForOpensearch
import no.nav.pto.veilarbportefolje.hendelsesfilter.Hendelse
import no.nav.pto.veilarbportefolje.hendelsesfilter.Kategori
import no.nav.pto.veilarbportefolje.opensearch.domene.PortefoljebrukerOpensearchModell
import no.nav.pto.veilarbportefolje.oppfolgingsvedtak14a.gjeldende14aVedtak.GjeldendeVedtak14a
import no.nav.pto.veilarbportefolje.persononinfo.domene.Adressebeskyttelse
import no.nav.pto.veilarbportefolje.tiltakspenger.domene.TiltakspengerRettighet
import no.nav.pto.veilarbportefolje.util.DateUtils.*
import java.sql.Timestamp
import java.time.LocalDate
import java.time.temporal.ChronoUnit

object PortefoljebrukerFrontendModellMapper {

    fun toSensurertPortefoljebrukerFrontendModell(
        opensearchBruker: PortefoljebrukerOpensearchModell,
        ufordelt: Boolean,
        filtervalg: Filtervalg,
        brukerinnsynTilganger: BrukerinnsynTilganger,
    ): PortefoljebrukerFrontendModell {
        val bruker =
            toPortefoljebrukerFrontendModell(opensearchBruker, ufordelt, filtervalg)
        bruker.barnUnder18AarData = bruker.barnUnder18AarData
            ?.filter { brukerinnsynTilganger.harTilgangTilAdressebeskyttelse(it.diskresjonskode) }

        val harTilgang = brukerinnsynTilganger.harTilgangTilKonfidensiellInfo(
            opensearchBruker.diskresjonskode,
            opensearchBruker.egen_ansatt
        )
        return if (harTilgang) bruker else fjernKonfidensiellInfo(bruker)
    }

    private fun fjernKonfidensiellInfo(bruker: PortefoljebrukerFrontendModell): PortefoljebrukerFrontendModell =
        bruker.copy(
            fnr = "",
            fornavn = "",
            etternavn = "",
            etiketter = bruker.etiketter.copy(skjermetTil = null),
            foedeland = null,
            tolkebehov = Tolkebehov.of("", "", null),
            hovedStatsborgerskap = null,
            geografiskBosted = GeografiskBostedForBruker(
                bostedKommune = null,
                bostedKommuneUkjentEllerUtland = "-",
                bostedBydel = null,
                bostedSistOppdatert = null
            ),
            fargekategori = null,
            huskelapp = null
        )

    internal fun toPortefoljebrukerFrontendModell(
        opensearchBruker: PortefoljebrukerOpensearchModell,
        ufordelt: Boolean,
        filtervalg: Filtervalg
    ): PortefoljebrukerFrontendModell {
        // Det gjøres kun en sjekk på BATT i frontend, forenkler derfor til å kunne sjekke denne.
        val innsatsgruppe =
            if (opensearchBruker.kvalifiseringsgruppekode == "BATT") opensearchBruker.kvalifiseringsgruppekode else null

        val trengerOppfolgingsvedtak = opensearchBruker.gjeldendeVedtak14a == null
        val harUtenlandskAdresse = opensearchBruker.utenlandskAdresse != null

        val bostedKommuneUkjentEllerUtland = if (harUtenlandskAdresse) {
            "Utland"
        } else if (opensearchBruker.harUkjentBosted) {
            "Ukjent"
        } else {
            "-"
        }


        val frontendbruker = PortefoljebrukerFrontendModell(
            aktoerid = opensearchBruker.aktoer_id,
            etiketter = Etiketter(
                erDoed = opensearchBruker.er_doed,
                trengerOppfolgingsvedtak = trengerOppfolgingsvedtak,
                nyForVeileder = opensearchBruker.ny_for_veileder,
                nyForEnhet = ufordelt,
                harSikkerhetstiltak = opensearchBruker.sikkerhetstiltak != null,
                adressebeskyttelse = mapAdressebeskyttelse(opensearchBruker),
                skjermet = opensearchBruker.egen_ansatt,
                skjermetTil = fromLocalDateTimeToLocalDateOrNull(opensearchBruker.skjermet_til),
                profileringResultat =  opensearchBruker.arbeidssoekerregisteret?.profilering?.profileringsResultat,
                kandidatForAvslutning = erKandidatForUtmelding(opensearchBruker),
                sykmeldtMedArbeidsgiver = opensearchBruker.sykmeldt?.harArbeidsgiver == true,
                sykmeldtUtenArbeidsgiver = opensearchBruker.sykmeldt?.harArbeidsgiver == false,
            ),
            fnr = opensearchBruker.fnr,
            fornavn = opensearchBruker.fornavn,
            etternavn = opensearchBruker.etternavn,
            hovedStatsborgerskap = opensearchBruker.hovedStatsborgerskap?.let {
                StatsborgerskapForBruker(
                    statsborgerskap = it.statsborgerskap,
                    gyldigFra = it.gyldigFra
                )
            },
            foedeland = opensearchBruker.foedelandFulltNavn,
            geografiskBosted = GeografiskBostedForBruker(
                bostedKommune = opensearchBruker.kommunenummer,
                bostedBydel = opensearchBruker.bydelsnummer,
                bostedKommuneUkjentEllerUtland = bostedKommuneUkjentEllerUtland,
                bostedSistOppdatert = opensearchBruker.bostedSistOppdatert
            ),
            tolkebehov = Tolkebehov.of(
                opensearchBruker.talespraaktolk,
                opensearchBruker.tegnspraaktolk,
                opensearchBruker.tolkBehovSistOppdatert
            ),
            barnUnder18AarData = opensearchBruker.barn_under_18_aar,
            oppfolgingStartdato = fromIsoUtcToLocalDateOrNull(opensearchBruker.oppfolging_startdato),
            tildeltTidspunkt = fromLocalDateTimeToLocalDateOrNull(opensearchBruker.tildelt_tidspunkt),
            veilederId = opensearchBruker.veileder_id,
            tiltakshendelse = opensearchBruker.tiltakshendelse?.let {
                TiltakshendelseForBruker(
                    id = it.id,
                    tiltakstype = it.tiltakstype,
                    opprettet = fromLocalDateTimeToLocalDateOrNull(it.opprettet),
                    tekst = it.tekst,
                    lenke = it.lenke
                )
            },
            hendelse = mapHendelserBasertPåFiltervalg(opensearchBruker, filtervalg),
            meldingerVenterPaSvar = MeldingerVenterPaSvar(
                datoMeldingVenterPaNav = fromIsoUtcToLocalDateOrNull(opensearchBruker.venterpasvarfranav),
                datoMeldingVenterPaBruker = fromIsoUtcToLocalDateOrNull(opensearchBruker.venterpasvarfrabruker),
            ),
            aktiviteterAvtaltMedNav = AktiviteterAvtaltMedNav(
                nesteUtlopsdatoForAlleAktiviteter = mapNesteUtlopsdatoForAlleAktiviteter(opensearchBruker),
                nyesteUtlopteAktivitet = fromIsoUtcToLocalDateOrNull(opensearchBruker.nyesteutlopteaktivitet),
                nesteUtlopsdatoForFiltrerteAktiviteter = mapNesteUtlopsdatoForAktivitetBasertPåFiltervalg(
                    opensearchBruker,
                    filtervalg
                ),
                aktivitetStart = fromIsoUtcToLocalDateOrNull(opensearchBruker.aktivitet_start),
                nesteAktivitetStart = fromIsoUtcToLocalDateOrNull(opensearchBruker.neste_aktivitet_start),
                forrigeAktivitetStart = fromIsoUtcToLocalDateOrNull(opensearchBruker.forrige_aktivitet_start),
            ),
            moteMedNavIDag = mapMoteMedNavIDag(opensearchBruker),
            sisteOppfolging = mapSisteOppfolging(opensearchBruker),
            sisteEndringAvBruker = mapSisteEndringerAvBrukerBasertPåFiltervalg(opensearchBruker, filtervalg),
            arbeidssoekerregisteret = mapArbeidssoekerregisteret(opensearchBruker.arbeidssoekerregisteret),
            nesteSvarfristCvStillingFraNav = opensearchBruker.neste_svarfrist_stilling_fra_nav,
            vedtak14a = mapVedtak14a(opensearchBruker),
            ytelser = YtelserForBruker(
                ytelserArena = YtelserArena(
                    innsatsgruppe = innsatsgruppe,
                    ytelse = YtelseMapping.of(opensearchBruker.ytelse),
                    utlopsdato = toLocalDateTimeOrNull(opensearchBruker.utlopsdato),
                    dagputlopUke = opensearchBruker.dagputlopuke,
                    permutlopUke = opensearchBruker.permutlopuke,
                    aapmaxtidUke = opensearchBruker.aapmaxtiduke,
                    aapUnntakUkerIgjen = opensearchBruker.aapunntakukerigjen,
                    aapordinerutlopsdato = opensearchBruker.aapordinerutlopsdato
                ),
                aap = mapAapKelvin(opensearchBruker),
                tiltakspenger = mapTiltakspenger(opensearchBruker),
                dagpenger = mapDagpenger(opensearchBruker),
                ensligeForsorgereOvergangsstonad = opensearchBruker.enslige_forsorgere_overgangsstonad?.let {
                    EnsligForsorgerOvergangsstonad(
                        vedtaksPeriodetype = it.vedtaksPeriodetype,
                        harAktivitetsplikt = it.harAktivitetsplikt,
                        utlopsDato = it.utlopsDato,
                        yngsteBarnsFodselsdato = it.yngsteBarnsFødselsdato
                    )
                },
                ungdomsprogram = mapUngdomsprogram(opensearchBruker),
                uforetrygd = mapUforetrygd(opensearchBruker)
            ),
            sykmeldt = mapSykmeldt(opensearchBruker.sykmeldt),
            huskelapp = opensearchBruker.huskelapp,
            fargekategori = opensearchBruker.fargekategori,
            fargekategoriEnhetId = opensearchBruker.fargekategori_enhetId
        )

        return frontendbruker
    }

    fun mapDiskresjonskodeFortrolig(opensearchBruker: PortefoljebrukerOpensearchModell): String? =
        if (Adressebeskyttelse.FORTROLIG.diskresjonskode == opensearchBruker.diskresjonskode
            || Adressebeskyttelse.STRENGT_FORTROLIG.diskresjonskode == opensearchBruker.diskresjonskode
        ) opensearchBruker.diskresjonskode else null

    fun mapAdressebeskyttelse(opensearchBruker: PortefoljebrukerOpensearchModell): String? =
        when (opensearchBruker.diskresjonskode) {
            Adressebeskyttelse.FORTROLIG.diskresjonskode -> "Fortrolig"
            Adressebeskyttelse.STRENGT_FORTROLIG.diskresjonskode -> "Strengt fortrolig"
            Adressebeskyttelse.STRENGT_FORTROLIG_UTLAND.diskresjonskode -> "Strengt fortrolig utland"
            else -> null
        }

    fun erKandidatForUtmelding(opensearchBruker: PortefoljebrukerOpensearchModell): Boolean =
        opensearchBruker.hendelser?.get(Kategori.KANDIDAT_FOR_UTMELDING) != null


    private fun mapTiltakspenger(opensearchBruker: PortefoljebrukerOpensearchModell): Tiltakspenger? {
        val vedtaksdato = opensearchBruker.tiltakspenger_vedtaksdato_tom
        val rettighet = opensearchBruker.tiltakspenger_rettighet
        if (vedtaksdato == null || rettighet == null) {
            return null
        }
        val rettighetTekst = TiltakspengerRettighet.tilFrontendtekst(rettighet)

        return Tiltakspenger(
            vedtaksdatoTilOgMed = vedtaksdato,
            rettighet = rettighetTekst
        )
    }

    private fun mapDagpenger(opensearchModell: PortefoljebrukerOpensearchModell): Dagpenger? {
        opensearchModell.dagpenger?.harDagpenger ?: return null
        val rettighetstype = opensearchModell.dagpenger?.rettighetstype ?: return null
        val antallDager = opensearchModell.dagpenger?.antallResterendeDager

        val resterendeDagerTekst = if (antallDager != null) {
            if (antallDager == 1) {
                "$antallDager dag"
            } else {
                "$antallDager dager"
            }
        } else null

        return Dagpenger(
            rettighetstype = DagpengerRettighetstype.tilFrontendtekst(rettighetstype),
            datoStans = opensearchModell.dagpenger?.datoStans,
            resterendeDager = resterendeDagerTekst
        )
    }

    fun mapUngdomsprogram(opensearchModell: PortefoljebrukerOpensearchModell): Ungdomsprogram? {
        val ungdomsprogram = opensearchModell.ungdomsprogram ?: return null

        return Ungdomsprogram(
            startdato = ungdomsprogram.fraOgMed,
            sluttdato = ungdomsprogram.tilOgMed,
            maksdato = ungdomsprogram.maksdato,
            rettighet = if (ungdomsprogram.harForlengetPeriode) "Unntak" else "Ordinær"
        )
    }

    fun mapUforetrygd(opensearchModell: PortefoljebrukerOpensearchModell): Uforetrygd? {
        val uforetrygd = opensearchModell.uforetrygd ?: return null

        return Uforetrygd(
            virkningsdato = uforetrygd.virkningsdato,
            uforegrad = uforetrygd.uforegrad.toString() + '%'
        )
    }

    private fun mapAapKelvin(opensearchBruker: PortefoljebrukerOpensearchModell): AapKelvin? {
        if (!opensearchBruker.aap_kelvin) return null
        val vedtaksdato = opensearchBruker.aap_kelvin_tom_vedtaksdato
        val rettighet = opensearchBruker.aap_kelvin_rettighetstype
        val maksdato = opensearchBruker.aap_kelvin_maksdato
        if (vedtaksdato == null || rettighet == null) {
            return null
        }

        val rettighetTekst = AapRettighetstype.tilFrontendtekst(rettighet)

        return AapKelvin(
            vedtaksdatoTilOgMed = vedtaksdato,
            rettighetstype = rettighetTekst,
            maksdato = maksdato
        )
    }

    private fun mapMoteMedNavIDag(opensearchBruker: PortefoljebrukerOpensearchModell): MoteMedNavIDag? {
        val harMoteIDag = opensearchBruker.alle_aktiviteter_mote_startdato.let {
            toLocalDateOrNull(it).isEqual(LocalDate.now())
        }

        if (!harMoteIDag) {
            return null
        }

        val erAvtaltMedNav = opensearchBruker.aktivitet_mote_startdato.let {
            toLocalDateOrNull(it).isEqual(LocalDate.now())
        }

        val moteStart = toLocalDateTimeOrNull(opensearchBruker.alle_aktiviteter_mote_startdato)
        val moteSlutt = toLocalDateTimeOrNull(opensearchBruker.alle_aktiviteter_mote_utlopsdato)
        val varighet = ChronoUnit.MINUTES.between(moteStart, moteSlutt).toInt()
        val klokkeslett = String.format("%02d:%02d", moteStart.hour, moteStart.minute)

        return MoteMedNavIDag(
            avtaltMedNav = erAvtaltMedNav,
            klokkeslett = klokkeslett,
            varighetMinutter = varighet
        )
    }

    private fun mapArbeidssoekerregisteret(
        arbeidssoekerregisteret: ArbeidssoekerregisteretForOpensearch?
    ): Arbeidssoekerregisteret? {
        if (arbeidssoekerregisteret == null) return null
        return Arbeidssoekerregisteret(
            arbeidssoekerPeriodeStartdato = arbeidssoekerregisteret.periodeStartDato,
            arbeidssoekerPeriodeAvsluttetdato = arbeidssoekerregisteret.periodeAvsluttetDato,
            utdanningOgSituasjonSistEndret = arbeidssoekerregisteret.opplysninger?.opplysningerSistSendtInnDato
        )
    }

    private fun mapSykmeldt(sykmeldt: SykmeldtForOpensearch?): Sykmeldt? {
        if (sykmeldt == null) return null
        return Sykmeldt(
            startdato = sykmeldt.startdato,
            sluttdato = sykmeldt.sluttdato,
            harArbeidsgiver = if (sykmeldt.harArbeidsgiver) "Ja" else "Nei"
        )
    }

    private fun mapVedtak14a(opensearchBruker: PortefoljebrukerOpensearchModell): Vedtak14aForBruker {
        val gjeldendeVedtak14a = mapGjeldendeVedtak14a(opensearchBruker.gjeldendeVedtak14a)
        val utkast14a = mapUtkast14a(opensearchBruker)

        return Vedtak14aForBruker(
            gjeldendeVedtak14a = gjeldendeVedtak14a,
            utkast14a = utkast14a
        )
    }

    private fun mapUtkast14a(b: PortefoljebrukerOpensearchModell): Vedtak14aForBruker.Utkast14a? {
        val status = b.utkast_14a_status ?: return null
        val endret = b.utkast_14a_status_endret ?: return null
        val veileder = b.utkast_14a_ansvarlig_veileder ?: return null
        return Vedtak14aForBruker.Utkast14a(
            status = status,
            dagerSidenStatusEndretSeg = lagDagerSidenTekst(endret),
            ansvarligVeileder = veileder,
        )
    }


    private fun mapGjeldendeVedtak14a(vedtak: GjeldendeVedtak14a?): Vedtak14aForBruker.GjeldendeVedtak14a? {
        val innsatsgruppe = vedtak?.innsatsgruppe ?: return null
        val fattetDato = vedtak.fattetDato?.let(::fromZonedDateTimeToLocalDateOrNull) ?: return null

        return Vedtak14aForBruker.GjeldendeVedtak14a(
            innsatsgruppe = innsatsgruppe,
            hovedmal = vedtak.hovedmal,
            fattetDato = fattetDato,
        )
    }

    private fun lagDagerSidenTekst(utcDato: String): String {
        val parsed = fromIsoUtcToLocalDateOrNull(utcDato)
        val dager = ChronoUnit.DAYS.between(parsed, LocalDate.now())

        return when (dager) {
            0L -> "I dag"
            1L -> "1 dag siden"
            else -> "$dager dager siden"
        }
    }

    // Vi sender kun én hendelse til frontend så logikken der blir enklere, og fordi vi kun kan ha ett av hendelsesfilterne valgt av gangen
    private fun mapHendelserBasertPåFiltervalg(
        opensearchBruker: PortefoljebrukerOpensearchModell,
        filtervalg: Filtervalg
    ): HendelseInnhold? {
        if (!filtervalg.harFerdigFilter()) return null

        val kategori = when {
            filtervalg.ferdigfilterListe.contains(Brukerstatus.UTGATTE_VARSEL) -> Kategori.UTGATT_VARSEL
            filtervalg.ferdigfilterListe.contains(Brukerstatus.UDELT_SAMTALEREFERAT) -> Kategori.UDELT_SAMTALEREFERAT
            filtervalg.ferdigfilterListe.contains(Brukerstatus.KANDIDAT_FOR_UTMELDING) -> Kategori.KANDIDAT_FOR_UTMELDING
            filtervalg.ferdigfilterListe.contains(Brukerstatus.CV_KAN_DELES_STILLING_FRA_NAV) -> Kategori.SAMTYKKE_TIL_CVDELING
            else -> return null
        }

        val innhold = opensearchBruker.hendelser?.get(kategori) ?: return null
        return mapHendelseTilFrontendModell(innhold)
    }

    private fun mapHendelseTilFrontendModell(
        hendelseOpensearch: Hendelse.HendelseInnhold
    ): HendelseInnhold {
        return HendelseInnhold(
            beskrivelse = hendelseOpensearch.beskrivelse,
            dato = fromZonedDateTimeToLocalDateOrNull(hendelseOpensearch.dato),
            datoFrist = fromZonedDateTimeToLocalDateOrNull(hendelseOpensearch.datoFrist),
            lenke = hendelseOpensearch.lenke
        )
    }

    private fun mapSisteEndringerAvBrukerBasertPåFiltervalg(
        opensearchBruker: PortefoljebrukerOpensearchModell,
        filtervalg: Filtervalg
    ): SisteEndringAvBruker? {
        val opensearchSisteEndringer = opensearchBruker.siste_endringer
        if (!filtervalg.harSisteEndringFilter() || opensearchSisteEndringer.isNullOrEmpty()) return null

        val valgtFilterSisteEndringKategori = filtervalg.sisteEndringKategori ?: return null
        val endringsdataForValgtFilter = opensearchSisteEndringer[valgtFilterSisteEndringKategori] ?: return null

        return SisteEndringAvBruker(
            kategori = valgtFilterSisteEndringKategori,
            tidspunkt = toLocalDateOrNull(endringsdataForValgtFilter.tidspunkt),
            aktivitetId = endringsdataForValgtFilter.aktivtetId
        )
    }

    private fun mapAktiviteter(opensearchBruker: PortefoljebrukerOpensearchModell): MutableMap<AktivitetFilterverdier, Timestamp> {
        val aktiviteter = mutableMapOf<AktivitetFilterverdier, Timestamp>()

        listOf(
            AktivitetFilterverdier.TILTAK to opensearchBruker.aktivitet_tiltak_utlopsdato,
            AktivitetFilterverdier.BEHANDLING to opensearchBruker.aktivitet_behandling_utlopsdato,
            AktivitetFilterverdier.SOKEAVTALE to opensearchBruker.aktivitet_sokeavtale_utlopsdato,
            AktivitetFilterverdier.STILLING to opensearchBruker.aktivitet_stilling_utlopsdato,
            AktivitetFilterverdier.IJOBB to opensearchBruker.aktivitet_ijobb_utlopsdato,
            AktivitetFilterverdier.EGEN to opensearchBruker.aktivitet_egen_utlopsdato,
            AktivitetFilterverdier.GRUPPEAKTIVITET to opensearchBruker.aktivitet_gruppeaktivitet_utlopsdato,
            AktivitetFilterverdier.MOTE to opensearchBruker.aktivitet_mote_utlopsdato,
            AktivitetFilterverdier.UTDANNINGAKTIVITET to opensearchBruker.aktivitet_utdanningaktivitet_utlopsdato
        ).forEach { (aktivitetstype, dato) ->
            val utlopsdato = dateToTimestamp(dato)
            if (utlopsdato != null && !isFarInTheFutureDate(utlopsdato)) {
                aktiviteter[aktivitetstype] = utlopsdato
            }
        }
        return aktiviteter
    }

    private fun mapNesteUtlopsdatoForAlleAktiviteter(
        opensearchBruker: PortefoljebrukerOpensearchModell
    ): LocalDate? {
        val aktiviteter = mapAktiviteter(opensearchBruker)
        return aktiviteter.values.minOfOrNull { toLocalDateOrNull(it) }
    }

    private fun mapNesteUtlopsdatoForAktivitetBasertPåFiltervalg(
        opensearchBruker: PortefoljebrukerOpensearchModell,
        filtervalg: Filtervalg?
    ): LocalDate? {
        if (filtervalg == null) return null

        val aktiviteter = mapAktiviteter(opensearchBruker)
        var nesteUtopsdatoForenkletFilter: LocalDate? = null
        var nesteUlopsdatoAvansertFilter: LocalDate? = null

        when {
            filtervalg.harAktiviteterForenklet() -> {
                val aktivitetDatoerBasertPaFiltervalg =
                    filtervalg.aktiviteterForenklet.mapNotNull { navn ->
                        aktiviteter[navn]
                    }

                nesteUtopsdatoForenkletFilter = aktivitetDatoerBasertPaFiltervalg.minOfOrNull { toLocalDateOrNull(it) }
            }

            filtervalg.tiltakstyper.isNotEmpty() ->
                nesteUtopsdatoForenkletFilter = toLocalDateOrNull(aktiviteter[AktivitetFilterverdier.TILTAK])
        }

        val aktivitetDatoerBaserPaAvansertFiltervalg =
            filtervalg.aktiviteter.mapNotNull { (navn, valg) ->
                if (valg == AktivitetAvansertFilterverdier.JA) {
                    aktiviteter[navn]
                } else {
                    null
                }
            }

        nesteUlopsdatoAvansertFilter =
            aktivitetDatoerBaserPaAvansertFiltervalg.minOfOrNull { toLocalDateOrNull(it) }


        val nesteUlopsDato = listOfNotNull(nesteUtopsdatoForenkletFilter, nesteUlopsdatoAvansertFilter).minOrNull()
        return nesteUlopsDato
    }

    private fun mapSisteOppfolging(opensearchBruker: PortefoljebrukerOpensearchModell): SisteOppfolgingFrontendModell? =
        opensearchBruker.siste_oppfolging?.let { sisteOppfolging ->
            SisteOppfolgingFrontendModell(
                harSisteOppfolging = SisteOppfolgingData(

                samtalereferat = sisteOppfolging.harSisteOppfolging?.samtalereferat?.let {
                    SisteOppfolgingReferanse(id = it.id, tidspunkt = it.tidspunkt)
                },
                mote = sisteOppfolging.harSisteOppfolging?.mote?.let {
                    SisteOppfolgingReferanse(id = it.id, tidspunkt = it.tidspunkt)
                },
                dialog = sisteOppfolging.harSisteOppfolging?.dialog?.let {
                    SisteDialog(
                        sisteMeldingVeileder = it.sisteMeldingVeileder?.let { referanse ->
                            SisteOppfolgingReferanse(id = referanse.id, tidspunkt = referanse.tidspunkt)
                        },
                        sisteMeldingBruker = it.sisteMeldingBruker?.let { referanse ->
                            SisteOppfolgingReferanse(id = referanse.id, tidspunkt = referanse.tidspunkt)
                        },
                    )
                }),
                nesteMote = sisteOppfolging.nesteMote?.let {
                    SisteOppfolgingReferanse(id = it.id, tidspunkt = it.tidspunkt)
                }
            )
        }
}
