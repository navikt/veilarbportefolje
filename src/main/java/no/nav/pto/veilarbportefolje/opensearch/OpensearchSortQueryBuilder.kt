package no.nav.pto.veilarbportefolje.opensearch

import no.nav.pto.veilarbportefolje.auth.BrukerinnsynTilganger
import no.nav.pto.veilarbportefolje.domene.Sorteringsfelt
import no.nav.pto.veilarbportefolje.domene.Sorteringsrekkefolge
import no.nav.pto.veilarbportefolje.domene.filtervalg.*
import no.nav.pto.veilarbportefolje.hendelsesfilter.Kategori
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Aktiviteter.AKTIVITET_MOTE_STARTDATO
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Aktiviteter.AKTIVITET_UTLOPSDATOER
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Aktiviteter.ALLE_AKTIVITETER_MOTE_STARTDATO
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Aktiviteter.NYESTE_UTLOPTE_AKTIVITET
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Aktiviteter.SISTE_ENDRINGER
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Aktiviteter.SISTE_ENDRINGER_TIDSPUNKT
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Annet.FARGEKATEGORI
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Annet.HENDELSER
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Annet.HENDELSER_BESKRIVELSE_ENUM
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Annet.HENDELSER_DATO
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Annet.HENDELSER_DATO_FRIST
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Annet.HUSKELAPP
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Annet.HUSKELAPP_ENDRET_DATO
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Annet.HUSKELAPP_FRIST
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Annet.HUSKELAPP_KOMMENTAR
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Annet.SYKMELDT
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Annet.SYKMELDT_HAR_ARBEIDSGIVER
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Annet.SYKMELDT_SLUTTDATO
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Annet.SYKMELDT_STARTDATO
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Annet.TILTAKSHENDELSE
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Annet.TILTAKSHENDELSE_OPPRETTET
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Annet.TILTAKSHENDELSE_TEKST
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Arbeidssoekerregisteret.ARBEIDSSOEKERREGISTERET
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Arbeidssoekerregisteret.OPPLYSNINGER
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Arbeidssoekerregisteret.OPPLYSNINGER_SENDT_INN_DATO
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Arbeidssoekerregisteret.PERIODE_AVSLUTTET_DATO
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Arbeidssoekerregisteret.PERIODE_START_DATO
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Oppfolging.GJELDENDE_VEDTAK_14A
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Oppfolging.GJELDENDE_VEDTAK_14A_FATTET_DATO
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Oppfolging.GJELDENDE_VEDTAK_14A_HOVEDMAL
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Oppfolging.GJELDENDE_VEDTAK_14A_INNSATSGRUPPE
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Oppfolging.TILDELT_TIDSPUNKT
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Oppfolging.UTKAST_14A_STATUS
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Personalia.AKTOER_ID
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Personalia.BARN_UNDER_18_AAR
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Personalia.BARN_UNDER_18_AAR_DISKRESJONSKODE
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Personalia.FNR
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Personalia.FOEDELAND_FULLT_NAVN
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Personalia.HOVED_STATSBORGERSKAP
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Personalia.TALESPRAAK_TOLK
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Personalia.TEGNSPRAAK_TOLK
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Personalia.TOLKBEHOV_SIST_OPPDATERT
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Ytelser.AAP_KELVIN_MAKSDATO
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Ytelser.AAP_KELVIN_RETTIGHETSTYPE
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Ytelser.AAP_KELVIN_TOM_VEDTAKSDATO
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Ytelser.AAP_MAXTID_UKE
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Ytelser.AAP_ORDINER_UTLOPSDATO
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Ytelser.AAP_UNNTAK_UKER_IGJEN
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Ytelser.DAGPENGER
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Ytelser.DAGPENGER_ANTALL_RESTERENDE_DAGER
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Ytelser.DAGPENGER_DATO_STANS
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Ytelser.DAGPENGER_HAR_DAGPENGER
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Ytelser.DAGPENGER_RETTIGHETSTYPE
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Ytelser.ENSLIGE_FORSORGERE_OVERGANGSSTONAD
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Ytelser.ENSLIGE_FORSORGERE_OVERGANGSSTONAD_HAR_AKTIVITETSPLIKT
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Ytelser.ENSLIGE_FORSORGERE_OVERGANGSSTONAD_UTLOPSDATO
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Ytelser.ENSLIGE_FORSORGERE_OVERGANGSSTONAD_VEDTAKSPERIODETYPE
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Ytelser.ENSLIGE_FORSORGERE_OVERGANGSSTONAD_YNGSTE_BARNS_FØDSELSDATO
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Ytelser.TILTAKSPENGER_RETTIGHET
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Ytelser.TILTAKSPENGER_VEDTAKSDATO_TOM
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Ytelser.UFORETRYGD
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Ytelser.UFORETRYGD_UFOREGRAD
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Ytelser.UFORETRYGD_VIRKNINGSDATO
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Ytelser.UNGDOMSPROGRAM
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Ytelser.UNGDOMSPROGRAM_FRA_OG_MED
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Ytelser.UNGDOMSPROGRAM_HAR_FORLENGET_PERIODE
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Ytelser.UNGDOMSPROGRAM_MAKSDATO
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Ytelser.UNGDOMSPROGRAM_TIL_OG_MED
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Ytelser.UTLOPSDATO
import no.nav.pto.veilarbportefolje.opensearch.domene.DatafeltKeys.Ytelser.YTELSE
import no.nav.pto.veilarbportefolje.opensearch.domene.PortefoljebrukerOpensearchModell
import org.opensearch.script.Script
import org.opensearch.search.builder.SearchSourceBuilder
import org.opensearch.search.sort.FieldSortBuilder
import org.opensearch.search.sort.ScriptSortBuilder
import org.opensearch.search.sort.ScriptSortBuilder.ScriptSortType
import org.opensearch.search.sort.SortMode
import org.opensearch.search.sort.SortOrder
import org.springframework.stereotype.Service
import java.util.*

@Service
class OpensearchSortQueryBuilder {
    companion object {
        // 3017-10-07T00:00:00Z + 1 i millis, brukes for å sortere brukere uten dato bakerst
        private const val DATO_LANGT_FREM_I_TID = 33064243200001.0

        // 2050-01-01 i millis
        private const val DATO_2050_01_01 = 2524653462000.0
    }

    /**
     * Tar i mot en [SearchSourceBuilder] og utvider denne med sorteringsqueryer basert på valgt sorteringsrekkefølge,
     * sorteringsfelt og valgte filter.
     *
     *
     * Merk: [Sorteringsfelt] er en enum som representerer lovlige sorteringsfelter slik frontend har definert dem.
     * Disse mappes til felter i OpenSearch, dvs. for enkelte verdier av [Sorteringsfelt] kan det være at feltet
     * det faktisk sorteres på heter noe annet i OpenSearch. Siden [PortefoljebrukerOpensearchModell] er "fasiten" for hvilke felter
     * som er lov å sortere på i OpenSearch er det viktig at vi ikke legger til nye sorteringsfelter i [Sorteringsfelt]
     * uten å sørge for at disse også er tilgjengelige i [PortefoljebrukerOpensearchModell].
     */
    fun sorterQueryParametere(
        sorteringsrekkefolge: Sorteringsrekkefolge,
        sorteringsfelt: Sorteringsfelt,
        searchSourceBuilder: SearchSourceBuilder,
        filtervalg: Filtervalg,
        brukerinnsynTilganger: BrukerinnsynTilganger,
    ): SearchSourceBuilder {
        val builder = searchSourceBuilder
        val order = if (Sorteringsrekkefolge.STIGENDE == sorteringsrekkefolge) SortOrder.ASC else SortOrder.DESC
        val ferdigfiltre = filtervalg.ferdigfilterListe

        when (sorteringsfelt) {
            Sorteringsfelt.IKKE_SATT -> brukStandardsorteringBasertPaValgteFilter(filtervalg, builder)
            Sorteringsfelt.VALGTE_AKTIVITETER -> sorterValgteAktiviteter(filtervalg, builder, order)
            Sorteringsfelt.MOTER_MED_NAV_IDAG -> builder.sort(ALLE_AKTIVITETER_MOTE_STARTDATO, order)
            Sorteringsfelt.MOTESTATUS -> builder.sort(AKTIVITET_MOTE_STARTDATO, order)
            Sorteringsfelt.I_AVTALT_AKTIVITET -> builder.sort(
                FieldSortBuilder(AKTIVITET_UTLOPSDATOER).order(order).sortMode(SortMode.MIN)
            )

            Sorteringsfelt.FODSELSNUMMER -> builder.sort("$FNR.raw", order)
            Sorteringsfelt.UTLOPTE_AKTIVITETER -> builder.sort(NYESTE_UTLOPTE_AKTIVITET, order)
            Sorteringsfelt.AAP_TYPE -> builder.sort(YTELSE, order)
            Sorteringsfelt.AAP_VURDERINGSFRIST -> sorterAapVurderingsfrist(builder, order, filtervalg)
            Sorteringsfelt.AAP_RETTIGHETSPERIODE -> sorterAapRettighetsPeriode(builder, order)
            Sorteringsfelt.GJELDENDE_VEDTAK_14A_INNSATSGRUPPE ->
                builder.sort("$GJELDENDE_VEDTAK_14A.$GJELDENDE_VEDTAK_14A_INNSATSGRUPPE", order)

            Sorteringsfelt.GJELDENDE_VEDTAK_14A_HOVEDMAL ->
                builder.sort("$GJELDENDE_VEDTAK_14A.$GJELDENDE_VEDTAK_14A_HOVEDMAL", order)

            Sorteringsfelt.GJELDENDE_VEDTAK_14A_VEDTAKSDATO ->
                builder.sort("$GJELDENDE_VEDTAK_14A.$GJELDENDE_VEDTAK_14A_FATTET_DATO", order)

            Sorteringsfelt.UTKAST_14A_STATUS -> builder.sort(UTKAST_14A_STATUS, order)
            Sorteringsfelt.SISTE_ENDRING_DATO -> sorterSisteEndringTidspunkt(builder, order, filtervalg)
            Sorteringsfelt.FODELAND -> builder.sort(FOEDELAND_FULLT_NAVN, order)
            Sorteringsfelt.STATSBORGERSKAP -> builder.sort("$HOVED_STATSBORGERSKAP.statsborgerskap", order)
            Sorteringsfelt.STATSBORGERSKAP_GYLDIG_FRA -> builder.sort("$HOVED_STATSBORGERSKAP.gyldigFra", order)
            Sorteringsfelt.TOLKESPRAK -> sorterTolkeSpraak(filtervalg, builder, order)
            Sorteringsfelt.TOLKEBEHOV_SIST_OPPDATERT -> builder.sort(TOLKBEHOV_SIST_OPPDATERT, order)
            Sorteringsfelt.ENSLIGE_FORSORGERE_UTLOP_YTELSE -> sorterPaDato(
                builder, order,
                "$ENSLIGE_FORSORGERE_OVERGANGSSTONAD.$ENSLIGE_FORSORGERE_OVERGANGSSTONAD_UTLOPSDATO",
                0.0
            )

            Sorteringsfelt.ENSLIGE_FORSORGERE_VEDTAKSPERIODETYPE -> builder.sort(
                "$ENSLIGE_FORSORGERE_OVERGANGSSTONAD.$ENSLIGE_FORSORGERE_OVERGANGSSTONAD_VEDTAKSPERIODETYPE",
                order
            )

            Sorteringsfelt.ENSLIGE_FORSORGERE_AKTIVITETSPLIKT -> builder.sort(
                "$ENSLIGE_FORSORGERE_OVERGANGSSTONAD.$ENSLIGE_FORSORGERE_OVERGANGSSTONAD_HAR_AKTIVITETSPLIKT",
                order
            )

            Sorteringsfelt.ENSLIGE_FORSORGERE_OM_BARNET -> sorterPaDato(
                builder, order,
                "$ENSLIGE_FORSORGERE_OVERGANGSSTONAD.$ENSLIGE_FORSORGERE_OVERGANGSSTONAD_YNGSTE_BARNS_FØDSELSDATO",
                0.0
            )

            Sorteringsfelt.BARN_UNDER_18_AR -> sorterBarnUnder18(builder, order, brukerinnsynTilganger, filtervalg)
            Sorteringsfelt.UTDANNING_OG_SITUASJON_SIST_ENDRET ->
                builder.sort("$ARBEIDSSOEKERREGISTERET.$OPPLYSNINGER.$OPPLYSNINGER_SENDT_INN_DATO", order)

            Sorteringsfelt.HUSKELAPP_FRIST -> sorterPaDatoMedTommeSist(builder, order, "$HUSKELAPP.$HUSKELAPP_FRIST")
            Sorteringsfelt.HUSKELAPP -> sorterPaDatoMedTommeSist(builder, order, "$HUSKELAPP.$HUSKELAPP_FRIST")
            Sorteringsfelt.HUSKELAPP_KOMMENTAR -> builder.sort("$HUSKELAPP.$HUSKELAPP_KOMMENTAR", order)
            Sorteringsfelt.HUSKELAPP_SIST_ENDRET -> sorterPaDato(builder, order, "$HUSKELAPP.$HUSKELAPP_ENDRET_DATO")
            Sorteringsfelt.FARGEKATEGORI -> builder.sort(FARGEKATEGORI, order)
            Sorteringsfelt.TILTAKSHENDELSE_DATO_OPPRETTET ->
                builder.sort("$TILTAKSHENDELSE.$TILTAKSHENDELSE_OPPRETTET", order)

            Sorteringsfelt.TILTAKSHENDELSE_TEKST -> builder.sort("$TILTAKSHENDELSE.$TILTAKSHENDELSE_TEKST", order)
            Sorteringsfelt.FILTERHENDELSE_DATO -> when {
                ferdigfiltre.contains(Brukerstatus.UTGATTE_VARSEL) ->
                    sorterPaHendelse(builder, order, Kategori.UTGATT_VARSEL, HENDELSER_DATO)

                ferdigfiltre.contains(Brukerstatus.UDELT_SAMTALEREFERAT) ->
                    sorterPaHendelse(builder, order, Kategori.UDELT_SAMTALEREFERAT, HENDELSER_DATO)

                ferdigfiltre.contains(Brukerstatus.KANDIDAT_FOR_UTMELDING) ->
                    sorterPaHendelse(builder, order, Kategori.KANDIDAT_FOR_UTMELDING, HENDELSER_DATO)

                ferdigfiltre.contains(Brukerstatus.CV_KAN_DELES_STILLING_FRA_NAV) ->
                    sorterPaHendelse(builder, order, Kategori.SAMTYKKE_TIL_CVDELING, HENDELSER_DATO)
            }

            Sorteringsfelt.FILTERHENDELSE_DATO_FRIST -> when {
                ferdigfiltre.contains(Brukerstatus.KANDIDAT_FOR_UTMELDING) ->
                    sorterPaHendelse(builder, order, Kategori.KANDIDAT_FOR_UTMELDING, HENDELSER_DATO_FRIST)

                ferdigfiltre.contains(Brukerstatus.CV_KAN_DELES_STILLING_FRA_NAV) ->
                    sorterPaHendelse(builder, order, Kategori.SAMTYKKE_TIL_CVDELING, HENDELSER_DATO_FRIST)
            }

            Sorteringsfelt.FILTERHENDELSE_BESKRIVELSE_ENUM -> {
                if (ferdigfiltre.contains(Brukerstatus.KANDIDAT_FOR_UTMELDING)) {
                    sorterPaHendelse(builder, order, Kategori.KANDIDAT_FOR_UTMELDING, HENDELSER_BESKRIVELSE_ENUM)
                }
            }

            Sorteringsfelt.AAP_KELVIN_TOM_VEDTAKSDATO -> sorterPaDato(builder, order, AAP_KELVIN_TOM_VEDTAKSDATO)
            Sorteringsfelt.AAP_KELVIN_MAKSDATO -> sorterPaDato(builder, order, AAP_KELVIN_MAKSDATO)
            Sorteringsfelt.AAP_KELVIN_RETTIGHETSTYPE -> builder.sort(AAP_KELVIN_RETTIGHETSTYPE, order)
            Sorteringsfelt.UNGDOMSPROGRAM_STARTDATO ->
                sorterPaDato(builder, order, "$UNGDOMSPROGRAM.$UNGDOMSPROGRAM_FRA_OG_MED")

            Sorteringsfelt.UNGDOMSPROGRAM_SLUTTDATO ->
                sorterPaDato(builder, order, "$UNGDOMSPROGRAM.$UNGDOMSPROGRAM_TIL_OG_MED")

            Sorteringsfelt.UNGDSOMPROGRAM_MAKSDATO ->
                sorterPaDato(builder, order, "$UNGDOMSPROGRAM.$UNGDOMSPROGRAM_MAKSDATO")

            Sorteringsfelt.UNGDSOMPROGRAM_RETTIGHET ->
                builder.sort("$UNGDOMSPROGRAM.$UNGDOMSPROGRAM_HAR_FORLENGET_PERIODE", order)

            Sorteringsfelt.UFORETRYGD_VIRKNINGSDATO ->
                sorterPaDato(builder, order, "$UFORETRYGD.$UFORETRYGD_VIRKNINGSDATO")

            Sorteringsfelt.UFORETRYGD_UFOREGRAD -> builder.sort("$UFORETRYGD.$UFORETRYGD_UFOREGRAD", order)
            Sorteringsfelt.SYKMELDT_STARTDATO -> sorterPaDato(builder, order, "$SYKMELDT.$SYKMELDT_STARTDATO")
            Sorteringsfelt.SYKMELDT_SLUTTDATO -> sorterPaDato(builder, order, "$SYKMELDT.$SYKMELDT_SLUTTDATO")
            Sorteringsfelt.SYKMELDT_HAR_ARBEIDSGIVER -> builder.sort("$SYKMELDT.$SYKMELDT_HAR_ARBEIDSGIVER", order)
            Sorteringsfelt.ARBEIDSSOEKERREGISTERET_PERIODE_STARTDATO ->
                sorterPaDato(builder, order, "$ARBEIDSSOEKERREGISTERET.$PERIODE_START_DATO")

            Sorteringsfelt.ARBEIDSSOEKERREGISTERET_PERIODE_AVSLUTTETDATO ->
                sorterPaDato(builder, order, "$ARBEIDSSOEKERREGISTERET.$PERIODE_AVSLUTTET_DATO")

            Sorteringsfelt.TILDELT_TIDSPUNKT -> sorterPaDato(builder, order, TILDELT_TIDSPUNKT)
            Sorteringsfelt.TILTAKSPENGER_VEDTAKSDATO_TOM -> sorterPaDato(builder, order, TILTAKSPENGER_VEDTAKSDATO_TOM)
            Sorteringsfelt.TILTAKSPENGER_RETTIGHET -> builder.sort(TILTAKSPENGER_RETTIGHET, order)
            Sorteringsfelt.DAGPENGER_RETTIGHETSTYPE -> builder.sort("$DAGPENGER.$DAGPENGER_RETTIGHETSTYPE", order)
            Sorteringsfelt.DAGPENGER_ANTALL_RESTERENDE_DAGER ->
                builder.sort("$DAGPENGER.$DAGPENGER_ANTALL_RESTERENDE_DAGER", order)
            Sorteringsfelt.DAGPENGER_STANS -> sorterDagpengerStansDato(builder, order)

            // Alle kolonner som sorteres på samme verdi som sorteringsfelt-navnet
            Sorteringsfelt.ETTERNAVN, Sorteringsfelt.CV_SVARFRIST, Sorteringsfelt.AAP_MAXTID_UKE,
            Sorteringsfelt.AAP_UNNTAK_UKER_IGJEN, Sorteringsfelt.VENTER_PA_SVAR_FRA_NAV, Sorteringsfelt.VENTER_PA_SVAR_FRA_BRUKER,
            Sorteringsfelt.STARTDATO_FOR_AVTALT_AKTIVITET, Sorteringsfelt.NESTE_STARTDATO_FOR_AVTALT_AKTIVITET,
            Sorteringsfelt.FORRIGE_DATO_FOR_AVTALT_AKTIVITET, Sorteringsfelt.UTKAST_14A_STATUS_ENDRET,
            Sorteringsfelt.UTKAST_14A_ANSVARLIG_VEILEDER, Sorteringsfelt.BOSTED_KOMMUNE, Sorteringsfelt.BOSTED_BYDEL,
            Sorteringsfelt.BOSTED_SIST_OPPDATERT, Sorteringsfelt.OPPFOLGING_STARTET, Sorteringsfelt.UTLOPSDATO,
            Sorteringsfelt.VEILEDER_IDENT, Sorteringsfelt.DAGPENGER_UTLOP_UKE, Sorteringsfelt.DAGPENGER_PERM_UTLOP_UKE ->
                builder.sort(sorteringsfelt.sorteringsverdi, order)
        }
        builder.sort(AKTOER_ID, SortOrder.ASC)
        return builder
    }

    private fun brukStandardsorteringBasertPaValgteFilter(filtervalg: Filtervalg, builder: SearchSourceBuilder) {
        val filtrertPaTiltakshendelse = filtervalg.ferdigfilterListe.contains(Brukerstatus.TILTAKSHENDELSER)
        val filtrertPaUtgatteVarsel = filtervalg.ferdigfilterListe.contains(Brukerstatus.UTGATTE_VARSEL)
        val filtrertPaEtGjeldendeVedtak14aFilter = filtervalg.gjeldendeVedtak14a.contains("HAR_14A_VEDTAK") ||
                (filtervalg.harInnsatsgruppeGjeldendeVedtak14a()) ||
                (filtervalg.harHovedmalGjeldendeVedtak14a())

        if (filtrertPaTiltakshendelse) {
            builder.sort("$TILTAKSHENDELSE.$TILTAKSHENDELSE_OPPRETTET", SortOrder.ASC)
        } else if (filtrertPaUtgatteVarsel) {
            sorterPaHendelse(builder, SortOrder.ASC, Kategori.UTGATT_VARSEL, HENDELSER_DATO)
        } else if (filtrertPaEtGjeldendeVedtak14aFilter) {
            builder.sort("$GJELDENDE_VEDTAK_14A.$GJELDENDE_VEDTAK_14A_FATTET_DATO", SortOrder.ASC)
        } else {
            builder.sort(AKTOER_ID, SortOrder.ASC)
        }
    }

    private fun sorterSisteEndringTidspunkt(builder: SearchSourceBuilder, order: SortOrder, filtervalg: Filtervalg) {
        if (!filtervalg.harSisteEndringFilter()) {
            return
        }
        sorterPaDato(
            builder,
            order,
            "$SISTE_ENDRINGER.${filtervalg.sisteEndringKategori}.$SISTE_ENDRINGER_TIDSPUNKT"
        )
    }

    private fun sorterTolkeSpraak(filtervalg: Filtervalg, builder: SearchSourceBuilder, order: SortOrder) {
        if (filtervalg.harTalespraaktolkFilter()) {
            builder.sort(TALESPRAAK_TOLK, order)
        }
        if (filtervalg.harTegnspraakFilter()) {
            builder.sort(TEGNSPRAAK_TOLK, order)
        }
    }

    private fun sorterAapRettighetsPeriode(builder: SearchSourceBuilder, order: SortOrder) {
        sorterPaScript(
            builder,
            order,
            "Math.max((doc.$AAP_MAXTID_UKE.size() != 0) ? doc.$AAP_MAXTID_UKE.value : 0, (doc.$AAP_UNNTAK_UKER_IGJEN.size() != 0) ? doc.$AAP_UNNTAK_UKER_IGJEN.value : 0)"
        )
    }

    private fun sorterAapVurderingsfrist(builder: SearchSourceBuilder, order: SortOrder, filtervalg: Filtervalg) {
        if (!filtervalg.harYtelseAapArenaFilter()) {
            return
        }

        val unntakUtlopsdato = """
                    if (doc.containsKey('$AAP_UNNTAK_UKER_IGJEN') && !doc['$AAP_UNNTAK_UKER_IGJEN'].empty && doc['$AAP_UNNTAK_UKER_IGJEN'].value != 0) {
                        return doc['$UTLOPSDATO'].value.toInstant().toEpochMilli();
                    }
                    """.trimIndent()

        val ordinarUtlopsdatoEllerMaxtid = """
                    if (doc.containsKey('$AAP_ORDINER_UTLOPSDATO') && !doc['$AAP_ORDINER_UTLOPSDATO'].empty) {
                        return doc['$AAP_ORDINER_UTLOPSDATO'].value.toInstant().toEpochMilli();
                    }
                    if (doc.containsKey('$AAP_MAXTID_UKE') && !doc['$AAP_MAXTID_UKE'].empty) {
                        // Legger til 01.01.2050 i millis for å sortere bak de som har dato
                        return $DATO_2050_01_01 + doc['$AAP_MAXTID_UKE'].value;
                    }
                    """.trimIndent()

        val kunUnntakUtlopsdato = """
                    if (doc.containsKey('$UTLOPSDATO') && !doc['$UTLOPSDATO'].empty) {
                        return doc['$UTLOPSDATO'].value.toInstant().toEpochMilli();
                    }
                    """.trimIndent()

        val expression = when {
            filtervalg.ytelseAapArena.size == 2 -> "$unntakUtlopsdato\n$ordinarUtlopsdatoEllerMaxtid"
            filtervalg.ytelseAapArena.contains(YtelseAapArena.HAR_AAP_ORDINAR) -> ordinarUtlopsdatoEllerMaxtid
            filtervalg.ytelseAapArena.contains(YtelseAapArena.HAR_AAP_UNNTAK) -> kunUnntakUtlopsdato
            else -> return
        }

        sorterPaScript(builder, order, "$expression\nreturn 0;")
    }

    fun sorterValgteAktiviteter(
        filtervalg: Filtervalg,
        builder: SearchSourceBuilder,
        order: SortOrder
    ): SearchSourceBuilder {
        val sorteringsAktiviteter: List<String> = when {
            filtervalg.harAktiviteterForenklet() -> filtervalg.aktiviteterForenklet.map(AktivitetFilterverdier::name)
            filtervalg.tiltakstyper.isNotEmpty() -> listOf("TILTAK")
            else -> filtervalg.aktiviteter
                .filter { it.value == AktivitetAvansertFilterverdier.JA }
                .map { it.key.name }
        }

        if (sorteringsAktiviteter.isEmpty()) {
            return builder
        }

        val script = buildString {
            append("List l = new ArrayList(); ")
            sorteringsAktiviteter.forEach { aktivitet ->
                val felt = "aktivitet_${aktivitet.lowercase(Locale.getDefault())}_utlopsdato"
                append("if (doc.containsKey('$felt') && !doc['$felt'].empty) { l.add(doc['$felt'].value.toInstant().toEpochMilli()); } ")
            }
            append("if (l.isEmpty()) { return ${verdiForTommeSist(order)}; } ")
            append("return l.stream().sorted().findFirst().get();")
        }

        sorterPaScript(builder, order, script)
        return builder
    }

    private fun sorterDagpengerStansDato(builder: SearchSourceBuilder, order: SortOrder) {
        val verdiUtenDagpenger = if (order == SortOrder.ASC) 43064243200001.0 else 0.0
        val expression = """
                    if (doc.containsKey('$DAGPENGER.$DAGPENGER_DATO_STANS') && !doc['$DAGPENGER.$DAGPENGER_DATO_STANS'].empty) {
                        return doc['$DAGPENGER.$DAGPENGER_DATO_STANS'].value.toInstant().toEpochMilli();
                    } else if (doc.containsKey('$DAGPENGER.$DAGPENGER_HAR_DAGPENGER') 
                    && !doc['$DAGPENGER.$DAGPENGER_HAR_DAGPENGER'].empty
                    && doc['$DAGPENGER.$DAGPENGER_HAR_DAGPENGER'].value == true) {
                        return $DATO_LANGT_FREM_I_TID;
                    } else {
                         return $verdiUtenDagpenger;
                    }
                    """.trimIndent()
        sorterPaScript(builder, order, expression)
    }

    private fun sorterBarnUnder18(
        builder: SearchSourceBuilder,
        order: SortOrder,
        brukerinnsynTilganger: BrukerinnsynTilganger,
        filtervalg: Filtervalg
    ) {
        if (!filtervalg.harBarnUnder18AarFilter()) {
            return
        }

        val harTilgangKode6 = brukerinnsynTilganger.tilgangTilAdressebeskyttelseStrengtFortrolig
        val harTilgangKode7 = brukerinnsynTilganger.tilgangTilAdressebeskyttelseFortrolig

        if (harTilgangKode6 && harTilgangKode7) {
            sorterPaScript(builder, order, "params._source.$BARN_UNDER_18_AAR.size()")
            return
        }

        val kode = "item.$BARN_UNDER_18_AAR_DISKRESJONSKODE"
        val betingelse = when {
            harTilgangKode6 -> "($kode == null) || ($kode == '6') || ($kode == '19')"
            harTilgangKode7 -> "($kode == null) || ($kode == '7')"
            else -> "$kode == null"
        }

        val expression = """
                    int count = 0;
                    for (item in params._source.$BARN_UNDER_18_AAR) {
                        if ($betingelse){ count = count + 1; }
                    }
                    return count;
                    
                    """.trimIndent()
        sorterPaScript(builder, order, expression)
    }

    /**
     * Brukere uten dato får [verdiNarDatoMangler] som sorteringsverdi.
     * Om man bruker sorterPaDato med [DATO_LANGT_FREM_I_TID]: brukere uten dato havner sist ved stigende og først ved synkende sortering.
     * Om man ønsker at de uten datoer alltid havner nederst/sist, bruk funksjonen sorterPaDatoMedTommeSist.
     */
    private fun sorterPaDato(
        builder: SearchSourceBuilder,
        order: SortOrder,
        felt: String,
        verdiNarDatoMangler: Double = DATO_LANGT_FREM_I_TID
    ) {
        val expression = """
                    if (doc.containsKey('$felt') && !doc['$felt'].empty) {
                        return doc['$felt'].value.toInstant().toEpochMilli();
                    } else {
                        return $verdiNarDatoMangler;
                    }
                    
                    """.trimIndent()
        sorterPaScript(builder, order, expression)
    }

    private fun sorterPaDatoMedTommeSist(builder: SearchSourceBuilder, order: SortOrder, felt: String) {
        sorterPaDato(builder, order, felt, verdiForTommeSist(order))
    }

    private fun verdiForTommeSist(order: SortOrder): Double =
        if (order == SortOrder.ASC) DATO_LANGT_FREM_I_TID else 0.0

    private fun sorterPaHendelse(builder: SearchSourceBuilder, order: SortOrder, kategori: Kategori, felt: String) {
        builder.sort("$HENDELSER.${kategori.name}.$felt", order)
    }

    private fun sorterPaScript(builder: SearchSourceBuilder, order: SortOrder, expression: String) {
        builder.sort(ScriptSortBuilder(Script(expression), ScriptSortType.NUMBER).order(order))
    }
}
