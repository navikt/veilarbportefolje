![](https://github.com/navikt/veilarbportefolje/workflows/Build,%20push%20and%20deploy/badge.svg)

# veilarbportefolje

## Beskrivelse

Tjeneste som aggregerer data fra andre baksystemer og håndterer oppdatering av søkeindeks brukt i modia oversikten.

Følgende data aggregeres:

* Informasjon om brukere under oppfølging via databaselink til Arena (flyttet til veilarbindexer)
* Informasjon om løpende ytelser fra arena via Kafka
* Informasjon om brukeraktiviteter fra arena via Kafka
* Reservering mot digitale henvendelser i KRR via dkif (flyttet til veilarbindexer) (ikke fungerende)
* Veiledertilordninger fra `veilarboppfolging` via Kafka
* Dialoger fra `veilarbdialog` (aktivitetsplan) via Kafka
* Aktiviteter fra `veilarbaktivitet` (aktivitetsplan) via Kafka
* Informasjon om cv registrert hos Nav fra team-cv via Kafka
* Informasjon om endring av mål fra `veilarboppfolging` via Kafka

### Swagger-dokumentasjon

Endepunktene er dokumentert vha. Swagger/OpenAPI. Dokumentasjonen er tilgjengelig på egen sti, som i skrivende stund (
08.05.24) er `https://veilarbportefoljeflate.intern.dev.nav.no/veilarbportefolje/internal/swagger-ui/index.html`.

## Hvordan bygge

Kjør `mvn clean install`

## Hvordan lage nye filtre

Det er skrevet en egen [guide](src/main/java/no/nav/pto/veilarbportefolje/NYE_FILTER_GUIDE.md) på hvordan man lager nye
filtre. Dette inkluderer alt fra inngang av data i løsningen, lagring i databaser og databasestruktur, sletting av data,
skriving til opensearch, filter og sortering, frontendmodell, og håndtering av historiske identer.

## Opensearch

OpenSearch er definert i nais.yaml-filene og administreres
i [Nais-konsollen](https://console.nav.cloud.nais.io/team/obo/opensearch).

Mere info om:
https://aiven.io/opensearch

Settings for index er definert i filen:

```
src/main/resources/opensearch_settings.json
```

Endringer i denne filen krever ny indeks. Det skjer automatisk i nattlig hovedindeksering etter deploy. Se
[NYE_FILTER_GUIDE.md](src/main/java/no/nav/pto/veilarbportefolje/NYE_FILTER_GUIDE.md#36-oppdater-opensearch_settingsjson)
for detaljer og manuell start av ny indeks.

## PostgreSQL GCP

Innloggingsinformasjon til databasen:
....

## Plugin til IntelliJ

Dette prosjektet benytter seg av [lombok](https://projectlombok.org).

Plugin kan lastes ned her: https://plugins.jetbrains.com/plugin/6317-lombok

## Kontakt og spørsmål

Opprett en issue i GitHub for eventuelle spørsmål.

Er du ansatt i Nav kan du stille spørsmål på Slack i kanalen ##team-obo-arbeidsoppfølging.

## Kode generert av GitHub Copilot

Dette repoet bruker GitHub Copilot til å generere kode.

