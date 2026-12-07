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

### Fremgangsmåte ved endringer i OpenSearch settings

Når det gjøres endringer i `src/main/resources/opensearch_settings.json`, så er oppsettet slik at det må lages en ny
indeks. Dvs. man oppdaterer ikke den eksisterende indeksen. Den nye indeksen må populeres med data før den kan erstatte
den gamle.

Det er spesielt viktig å oppdatere OpenSearch settings dersom det skal sorteres på nye felt (stigende eller synkende).
Å legge til i settings vil sørge for at sortering går mye raskere så vi unngår ytelsesproblemer ved søk.

#### Fremgangsmåte

1. Gjør endringer i `src/main/resources/opensearch_settings.json`, commit, push og deploy
2. Gå til poao-admin i riktig miljø (dev/prod) og velg "Veilarbportefolje" i dropdown
3. Utfør en "Hovedindeksering". Bruk referansen i response til å følge med i loggene. Denne jobben gjør oppdatering av
   alle brukere i eksisterende indeks. Formålet er å se hvor lang tid det tar å indeksere alle brukerne.
4. Når man oppretter ny indeks (neste steg), så vil ikke endringer som kommer underveis
   oppdatere den gamle indeksen som fortsatt er i bruk. Endringene vil først bli synlige i Oversikten når den nye
   indeksen
   er ferdig indeksert, og den gamle indeksen er slettet. Se derfor hvor lang tid indekseringen i steg 3 tok, og vurder
   tidspunktet på dagen neste steg bør gjøres. Normalt sett tar indekseringen 10-15min. Dersom det tar mye lenger tid
   bør det undersøkes om nye endringer har ført til dette, f.eks. manglende databaseindeks.
5. Utfør "Hovedindeksering: Nytt alias", som oppretter ny indeks og indekserer alle brukere på den. Samtidig blir
   gjeldende indeks satt til read-only. Når indeksering er ferdig tas den nye indeksen i bruk og den gamle slettes.
   Bruk referansen i response til å følge med i loggene. Dersom jobben feiler, så skal den nye indeksen bli slettet, og
   den gamle brukes videre (read-only modus fjernes). Skulle jobben feile, så bør man kjøre en vanlig hovedindeksering
   igjen (steg 3), siden endringer som kom inn mens jobben kjørte, før den feilet, kun blir skrivet til den nye
   indeksen.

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

