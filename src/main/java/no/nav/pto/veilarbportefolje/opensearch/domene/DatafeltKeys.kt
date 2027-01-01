package no.nav.pto.veilarbportefolje.opensearch.domene

import no.nav.pto.veilarbportefolje.domene.EnsligeForsorgereOvergangsstonad
import no.nav.pto.veilarbportefolje.domene.HuskelappForBruker
import no.nav.pto.veilarbportefolje.domene.opensearchmodell.*
import no.nav.pto.veilarbportefolje.hendelsesfilter.Hendelse
import no.nav.pto.veilarbportefolje.oppfolgingsvedtak14a.gjeldende14aVedtak.GjeldendeVedtak14a
import no.nav.pto.veilarbportefolje.persononinfo.barnUnder18Aar.BarnUnder18AarData
import no.nav.pto.veilarbportefolje.tiltakshendelse.domain.Tiltakshendelse

/**
 * Data sendes til OpenSearch på JSON-format hvor hver enkelt key i JSON-strukturen vil mappes til et felt i OpenSearch.
 *
 * Når vi indekserer hele brukere (eksempelvis i [no.nav.pto.veilarbportefolje.opensearch.OpensearchIndexer]) populerer
 * vi først en instans av [PortefoljebrukerOpensearchModell] før denne serialiseres og sendes til OpenSearch i sin helhet.
 * Hver enkelt property i [PortefoljebrukerOpensearchModell] vil med andre ord mappes til et korresponderende felt i OpenSearch.
 *
 * Når vi derimot indekserer deler av brukere (eksempelvis i [no.nav.pto.veilarbportefolje.opensearch.OpensearchIndexerPaDatafelt])
 * skreddersyr vi JSON-strukturen vha. [org.opensearch.common.xcontent.XContentFactory.jsonBuilder]. I tillegg har vi
 * funksjonalitet for filtrering [no.nav.pto.veilarbportefolje.opensearch.OpensearchFilterQueryBuilder] og sortering
 * [no.nav.pto.veilarbportefolje.opensearch.OpensearchSortQueryBuilder] hvor vi refererer til properties i [PortefoljebrukerOpensearchModell].
 * Historisk sett ble properties referert til med hardkodede strings i disse tilfellene.
 *
 * [DatafeltKeys] har som hensikt å sikre at vi har en definert kobling fra properties i [PortefoljebrukerOpensearchModell]
 * til string-verdier som brukes for å konstruere JSON. Koblingen er her gjort ved å referere til navnet på property-en i
 * [PortefoljebrukerOpensearchModell] som aksesseres kjøretid vha. reflection. Enkelte verdier har ingen korresponderende
 * property i [PortefoljebrukerOpensearchModell]; i slike tilfeller er de hardkodet som strings i denne filen.
 *
 * Dersom man gjør endringer, eksempelvis renaming av properties i [PortefoljebrukerOpensearchModell], vil dette reflekteres
 * i [no.nav.pto.veilarbportefolje.opensearch.OpensearchIndexerPaDatafelt], slik at vi slipper å manuelt oppdatere hardkodede
 * verdier.
 */
object DatafeltKeys {
    @JvmStatic
    fun raw(felt: String) = "$felt.raw"

    object Personalia {
        val AKTOER_ID = PortefoljebrukerOpensearchModell::aktoer_id.name
        val BARN_UNDER_18_AAR = PortefoljebrukerOpensearchModell::barn_under_18_aar.name
        val BARN_UNDER_18_AAR_ALDER = BarnUnder18AarData::alder.name
        val BARN_UNDER_18_AAR_DISKRESJONSKODE = BarnUnder18AarData::diskresjonskode.name
        val BYDELSNUMMER = PortefoljebrukerOpensearchModell::bydelsnummer.name
        val DISKRESJONSKODE = PortefoljebrukerOpensearchModell::diskresjonskode.name
        val FNR = PortefoljebrukerOpensearchModell::fnr.name
        val FODSELSDATO = PortefoljebrukerOpensearchModell::fodselsdato.name
        val FOEDELAND = PortefoljebrukerOpensearchModell::foedeland.name
        val FOEDELAND_FULLT_NAVN = PortefoljebrukerOpensearchModell::foedelandFulltNavn.name
        val FODSELSDAG_I_MND = PortefoljebrukerOpensearchModell::fodselsdag_i_mnd.name
        val FULLT_NAVN = PortefoljebrukerOpensearchModell::fullt_navn.name
        val HOVED_STATSBORGERSKAP = PortefoljebrukerOpensearchModell::hovedStatsborgerskap.name
        val KJONN = PortefoljebrukerOpensearchModell::kjonn.name
        val KOMMUNENUMMER = PortefoljebrukerOpensearchModell::kommunenummer.name
        val LANDGRUPPE = PortefoljebrukerOpensearchModell::landgruppe.name
        val TALESPRAAK_TOLK = PortefoljebrukerOpensearchModell::talespraaktolk.name
        val TEGNSPRAAK_TOLK = PortefoljebrukerOpensearchModell::tegnspraaktolk.name
        val TOLKBEHOV_SIST_OPPDATERT = PortefoljebrukerOpensearchModell::tolkBehovSistOppdatert.name
    }

    object Oppfolging {
        val ENHET_ID = PortefoljebrukerOpensearchModell::enhet_id.name
        val OPPFOLGING_STARTDATO = PortefoljebrukerOpensearchModell::oppfolging_startdato.name
        val GJELDENDE_VEDTAK_14A = PortefoljebrukerOpensearchModell::gjeldendeVedtak14a.name
        val GJELDENDE_VEDTAK_14A_INNSATSGRUPPE = GjeldendeVedtak14a::innsatsgruppe.name
        val GJELDENDE_VEDTAK_14A_HOVEDMAL = GjeldendeVedtak14a::hovedmal.name
        val GJELDENDE_VEDTAK_14A_FATTET_DATO = GjeldendeVedtak14a::fattetDato.name
        val MANUELL_BRUKER = PortefoljebrukerOpensearchModell::manuell_bruker.name
        val NY_FOR_VEILEDER = PortefoljebrukerOpensearchModell::ny_for_veileder.name
        val OPPFOLGING = PortefoljebrukerOpensearchModell::oppfolging.name
        val TILDELT_TIDSPUNKT = PortefoljebrukerOpensearchModell::tildelt_tidspunkt.name
        val UTKAST_14A_STATUS = PortefoljebrukerOpensearchModell::utkast_14a_status.name
        val VEILEDER_ID = PortefoljebrukerOpensearchModell::veileder_id.name
    }

    object Arbeidssoekerregisteret {
        val ARBEIDSSOEKERREGISTERET = PortefoljebrukerOpensearchModell::arbeidssoekerregisteret.name
        val PERIODE_START_DATO = ArbeidssoekerregisteretForOpensearch::periodeStartDato.name
        val PERIODE_AVSLUTTET_DATO = ArbeidssoekerregisteretForOpensearch::periodeAvsluttetDato.name
        val OPPLYSNINGER = ArbeidssoekerregisteretForOpensearch::opplysninger.name
        val OPPLYSNINGER_BRUKERS_SITUASJONER = OpplysningerOmArbeidssoekerForOpensearch::brukersSituasjoner.name
        val OPPLYSNINGER_UTDANNING = OpplysningerOmArbeidssoekerForOpensearch::utdanning.name
        val OPPLYSNINGER_UTDANNING_BESTATT = OpplysningerOmArbeidssoekerForOpensearch::utdanningBestatt.name
        val OPPLYSNINGER_UTDANNING_GODKJENT = OpplysningerOmArbeidssoekerForOpensearch::utdanningGodkjent.name
        val OPPLYSNINGER_SENDT_INN_DATO = OpplysningerOmArbeidssoekerForOpensearch::opplysningerSistSendtInnDato.name
        val PROFILERING = ArbeidssoekerregisteretForOpensearch::profilering.name
        val PROFILERING_RESULTAT = ProfileringForOpensearch::profileringsResultat.name
    }

    object Aktiviteter {
        val AKTIVITETER = PortefoljebrukerOpensearchModell::aktiviteter.name
        val ALLE_AKTIVITETER = PortefoljebrukerOpensearchModell::alleAktiviteter.name
        val ALLE_AKTIVITETER_MOTE_STARTDATO = PortefoljebrukerOpensearchModell::alle_aktiviteter_mote_startdato.name
        val AKTIVITET_MOTE_STARTDATO = PortefoljebrukerOpensearchModell::aktivitet_mote_startdato.name
        val AKTIVITET_UTLOPSDATOER =
            "aktivitet_utlopsdatoer" // Denne har ingen korresponderende property i PortefoljebrukerOpensearchModell
        val NYESTE_UTLOPTE_AKTIVITET = PortefoljebrukerOpensearchModell::nyesteutlopteaktivitet.name
        val SISTE_ENDRINGER = PortefoljebrukerOpensearchModell::siste_endringer.name
        val SISTE_ENDRINGER_ER_SETT =
            "erSett" // Denne har ingen korresponderende property i PortefoljebrukerOpensearchModell
        val SISTE_ENDRINGER_TIDSPUNKT = Endring::tidspunkt.name
        val SISTE_ENDRINGER_AKTIVITET_ID = Endring::aktivtetId.name
        val TILTAK = PortefoljebrukerOpensearchModell::tiltak.name
    }

    object Ytelser {
        val AAP_KELVIN = PortefoljebrukerOpensearchModell::aap_kelvin.name
        val AAP_KELVIN_TOM_VEDTAKSDATO = PortefoljebrukerOpensearchModell::aap_kelvin_tom_vedtaksdato.name
        val AAP_KELVIN_RETTIGHETSTYPE = PortefoljebrukerOpensearchModell::aap_kelvin_rettighetstype.name
        val AAP_KELVIN_MAKSDATO = PortefoljebrukerOpensearchModell::aap_kelvin_maksdato.name
        val AAP_ORDINER_UTLOPSDATO = PortefoljebrukerOpensearchModell::aapordinerutlopsdato.name
        val AAP_MAXTID_UKE = PortefoljebrukerOpensearchModell::aapmaxtiduke.name
        val AAP_UNNTAK_UKER_IGJEN = PortefoljebrukerOpensearchModell::aapunntakukerigjen.name
        val ENSLIGE_FORSORGERE_OVERGANGSSTONAD =
            PortefoljebrukerOpensearchModell::enslige_forsorgere_overgangsstonad.name
        val ENSLIGE_FORSORGERE_OVERGANGSSTONAD_VEDTAKSPERIODETYPE =
            EnsligeForsorgereOvergangsstonad::vedtaksPeriodetype.name
        val ENSLIGE_FORSORGERE_OVERGANGSSTONAD_HAR_AKTIVITETSPLIKT =
            EnsligeForsorgereOvergangsstonad::harAktivitetsplikt.name
        val ENSLIGE_FORSORGERE_OVERGANGSSTONAD_UTLOPSDATO = EnsligeForsorgereOvergangsstonad::utlopsDato.name
        val `ENSLIGE_FORSORGERE_OVERGANGSSTONAD_YNGSTE_BARNS_FØDSELSDATO` =
            EnsligeForsorgereOvergangsstonad::yngsteBarnsFødselsdato.name
        val TILTAKSPENGER = PortefoljebrukerOpensearchModell::tiltakspenger.name
        val TILTAKSPENGER_VEDTAKSDATO_TOM = PortefoljebrukerOpensearchModell::tiltakspenger_vedtaksdato_tom.name
        val TILTAKSPENGER_RETTIGHET = PortefoljebrukerOpensearchModell::tiltakspenger_rettighet.name
        val UTLOPSDATO = PortefoljebrukerOpensearchModell::utlopsdato.name
        val YTELSE = PortefoljebrukerOpensearchModell::ytelse.name
        val DAGPENGER = PortefoljebrukerOpensearchModell::dagpenger.name
        val DAGPENGER_HAR_DAGPENGER = DagpengerForOpensearch::harDagpenger.name
        val DAGPENGER_RETTIGHETSTYPE = DagpengerForOpensearch::rettighetstype.name
        val DAGPENGER_ANTALL_RESTERENDE_DAGER = DagpengerForOpensearch::antallResterendeDager.name
        val DAGPENGER_DATO_STANS = DagpengerForOpensearch::datoStans.name
        val UNGDOMSPROGRAM = PortefoljebrukerOpensearchModell::ungdomsprogram.name
        val UNGDOMSPROGRAM_FRA_OG_MED = UngdomsprogramForOpensearch::fraOgMed.name
        val UNGDOMSPROGRAM_TIL_OG_MED = UngdomsprogramForOpensearch::tilOgMed.name
        val UNGDOMSPROGRAM_MAKSDATO = UngdomsprogramForOpensearch::maksdato.name
        val UNGDOMSPROGRAM_HAR_FORLENGET_PERIODE = UngdomsprogramForOpensearch::harForlengetPeriode.name
        val UFORETRYGD = PortefoljebrukerOpensearchModell::uforetrygd.name
        val UFORETRYGD_VIRKNINGSDATO = UforetrygdForOpensearch::virkningsdato.name
        val UFORETRYGD_UFOREGRAD = UforetrygdForOpensearch::uforegrad.name
    }

    object Dialog {
        val VENTER_PA_SVAR_FRA_BRUKER = PortefoljebrukerOpensearchModell::venterpasvarfrabruker.name
        val VENTER_PA_SVAR_FRA_NAV = PortefoljebrukerOpensearchModell::venterpasvarfranav.name
    }

    object NavAnsatt {
        val EGEN_ANSATT = PortefoljebrukerOpensearchModell::egen_ansatt.name
        val SKJERMET_TIL = PortefoljebrukerOpensearchModell::skjermet_til.name
    }

    object CV {
        val CV_EKSISTERE = PortefoljebrukerOpensearchModell::cv_eksistere.name
        val NESTE_CV_KAN_DELES_STATUS = PortefoljebrukerOpensearchModell::neste_cv_kan_deles_status.name
    }

    object FilterSisteOppfolging {
        val SISTE_OPPFOLGING = PortefoljebrukerOpensearchModell::siste_oppfolging.name
        val HAR_SISTE_OPPFOLGING = SisteOppfolgingForOpensearch::harSisteOppfolging.name
        val NESTE_MOTE = SisteOppfolgingForOpensearch::nesteMote.name
        val SISTE_OPPFOLGING_SAMTALEREFERAT = SisteOppfolging::samtalereferat.name
        val SISTE_OPPFOLGING_MOTE = SisteOppfolging::mote.name
        val SISTE_OPPFOLGING_DIALOG = SisteOppfolging::dialog.name
        val SISTE_OPPFOLGING_REFERANSE_ID = SisteOppfolgingReferanseForOpensearch::id.name
        val SISTE_OPPFOLGING_REFERANSE_TIDSPUNKT = SisteOppfolgingReferanseForOpensearch::tidspunkt.name
        val SISTE_OPPFOLGING_DIALOG_SISTE_MELDING_VEILEDER = DialogForOpensearch::sisteMeldingVeileder.name
        val SISTE_OPPFOLGING_DIALOG_SISTE_MELDING_BRUKER = DialogForOpensearch::sisteMeldingBruker.name
    }

    object Annet {
        val FARGEKATEGORI = PortefoljebrukerOpensearchModell::fargekategori.name
        val FARGEKATEGORI_ENHET_ID = PortefoljebrukerOpensearchModell::fargekategori_enhetId.name
        val HUSKELAPP = PortefoljebrukerOpensearchModell::huskelapp.name
        val HUSKELAPP_FRIST = HuskelappForBruker::frist.name
        val HUSKELAPP_KOMMENTAR = HuskelappForBruker::kommentar.name
        val HUSKELAPP_ENDRET_AV = HuskelappForBruker::endretAv.name
        val HUSKELAPP_ENDRET_DATO = HuskelappForBruker::endretDato.name
        val HUSKELAPP_HUSKELAPP_ID = HuskelappForBruker::huskelappId.name
        val HUSKELAPP_ENHET_ID = HuskelappForBruker::enhetId.name
        val TILTAKSHENDELSE = PortefoljebrukerOpensearchModell::tiltakshendelse.name
        val TILTAKSHENDELSE_ID = Tiltakshendelse::id.name
        val TILTAKSHENDELSE_LENKE = Tiltakshendelse::lenke.name
        val TILTAKSHENDELSE_OPPRETTET = Tiltakshendelse::opprettet.name
        val TILTAKSHENDELSE_TEKST = Tiltakshendelse::tekst.name
        val TILTAKSHENDELSE_TILTAKSTYPE = Tiltakshendelse::tiltakstype.name
        val HENDELSER = PortefoljebrukerOpensearchModell::hendelser.name
        val HENDELSER_BESKRIVELSE = Hendelse.HendelseInnhold::beskrivelse.name
        val HENDELSER_BESKRIVELSE_ENUM = Hendelse.HendelseInnhold::beskrivelseEnum.name
        val HENDELSER_DATO = Hendelse.HendelseInnhold::dato.name
        val HENDELSER_DATO_FRIST = Hendelse.HendelseInnhold::datoFrist.name
        val HENDELSER_LENKE = Hendelse.HendelseInnhold::lenke.name
        val HENDELSER_DETALJER = Hendelse.HendelseInnhold::detaljer.name
        val SISTE_OPPFOLGING = PortefoljebrukerOpensearchModell::siste_oppfolging.name
        val HAR_SISTE_OPPFOLGING = SisteOppfolgingForOpensearch::harSisteOppfolging.name
        val SISTE_OPPFOLGING_SAMTALEREFERAT = SisteOppfolging::samtalereferat.name
        val SISTE_OPPFOLGING_MOTE = SisteOppfolging::mote.name
        val SISTE_OPPFOLGING_DIALOG = SisteOppfolging::dialog.name
        val SISTE_OPPFOLGING_REFERANSE_ID = SisteOppfolgingReferanseForOpensearch::id.name
        val SISTE_OPPFOLGING_REFERANSE_TIDSPUNKT = SisteOppfolgingReferanseForOpensearch::tidspunkt.name
        val SISTE_OPPFOLGING_DIALOG_SISTE_MELDING_VEILEDER = DialogForOpensearch::sisteMeldingVeileder.name
        val SISTE_OPPFOLGING_DIALOG_SISTE_MELDING_BRUKER = DialogForOpensearch::sisteMeldingBruker.name
        val SYKMELDT = PortefoljebrukerOpensearchModell::sykmeldt.name
        val SYKMELDT_STARTDATO = SykmeldtForOpensearch::startdato.name
        val SYKMELDT_SLUTTDATO = SykmeldtForOpensearch::sluttdato.name
        val SYKMELDT_HAR_ARBEIDSGIVER = SykmeldtForOpensearch::harArbeidsgiver.name
    }
}
