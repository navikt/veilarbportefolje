# Rutiner for å bygge filtre

Denne guiden oppsummerer hvordan vi bygger et nytt filter i veilarbportefolje – fra data kommer inn, til de lagres i
Postgres, skrives til OpenSearch, filtreres på og til slutt vises i frontend.

Hver datakilde har typisk egen pakke med strukturen:

```
<datakilde>/
  <Datakilde>Client.kt       // REST-klient mot API
  <Datakilde>Service.kt      // forretningslogikk, Kafka-håndtering, oppdatering av OpenSearch
  <Datakilde>Repository.kt   // lesing/skriving mot Postgres
  domene/                    // entiteter (rader fra databasen) og enums
  dto/                       // request/response- og Kafka-DTO-er
```

### Beskrivelse i servicen

Alle servicer skal ha en kommentar / readMe-fil som beskriver:

- **Domenet:** hva dataene er, og hvilke brukere de gjelder.
- **Data inn:** kilde (Kafka-topic, API, cron-jobb, oppfølging start), og om Kafka-meldingen bare er en trigger for
  API-oppslag. Hvor dataene lagres (tabell) og hvilke felt som oppdateres i OpenSearch.
- **Data ut / sletting:** f.eks. når oppfølging avsluttes, kafka-stopp melding, når perioden er utløpt eller når bruker
  ikke lenger finnes i
  API-responsen.
- **Annet nyttig:** forretningsregler (f.eks. hva som regnes som gjeldende), midlertidige løsninger, kjente
  begrensninger og hvilket team som eier datakilden.

```kotlin
/**
 * Håndterer behandling av Kafka-meldinger fra [Topic.SYKMELDT_TOPIC] (eid av teamsykefravr).
 *
 * Domene: Sykmeldtperioder for brukere under oppfølging, både med og uten arbeidsgiver.
 *
 * Data inn: Kafka-meldingen brukes kun som trigger for å hente sykmeldtperioder fra isoppfolgingstilfelle.
 * Data hentes også ved oppfølging start og ved batchjobb fra admin.
 *
 * Data ut: Gjeldende periode lagres i SYKMELDT-tabellen og skrives til feltet `sykmeldt` i OpenSearch.
 *
 * Sletting: Perioden slettes når bruker ikke lenger er sykmeldt, når perioden er utenfor
 * oppfølgingsperioden eller når oppfølging avsluttes.
 */
@Service
class SykmeldtService(...)
```

---

## 1. Data - inngang og utgang

Ulike domener får inn data på ulike måter:

| Variant                 | Eksempel                             | Data inngang                                                                                                                       | Data utgang                                                                                                                                                                                                                                                                          |
|-------------------------|--------------------------------------|------------------------------------------------------------------------------------------------------------------------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Kun Kafka               | Hendelsesfilter, tiltakshendelse, CV | Lagre ved start-/endringsmelding. Vurder om det bør være en sjekk på om brukere er under oppfølging.                               | Slett ved stopp-/slettemelding (disse bør gå gjennom selv om bruker ikke er under oppfølging). Vurder om det bør slettes ved oppfølging slutt - dette avhenger av hvordan data kommer inn igjen om en bruker går tilbake til oppføliging, og om produsenten styrer hele flyten selv. |
| Kun API (cron-jobb)     | Ungdomsprogram                       | Cron-jobb henter data jevnlig. Lagre kun for brukere under oppfølging og innenfor oppfølgingsperioden.                             | Slett når bruker ikke lenger er i API-responsen, er utenfor oppfølgingsperioden eller oppfølging avsluttes.                                                                                                                                                                          |
| Kafka som trigger + API | Sykmeldt, AAP, dagpenger             | Kafka-melding trigger API-oppslag. Hent også ved oppfølging start, og vurder en batchjobb for første innlasting (adminController). | Slett når API ikke gir gjeldende data i oppfølgingsperioden, og ved oppfølging slutt.                                                                                                                                                                                                |
| Kafka (med data) + API  | Arbeidssøkerregisteret               | Lagre data fra Kafka. Bruk API ved oppfølging start og evt batchjobb.                                                              | Slett ved oppfølging slutt, og når Kafka-meldingen sier at dataene ikke lenger gjelder.                                                                                                                                                                                              |

Velg bevisst når data hentes inn og når de slettes. Vi skal helst kun ha data for brukere under oppfølging, men for noen
domener må vi ta vare på alt.
Ta stilling til:

- **Oppfølgingssjekk før lagring:** Skal vi sjekke om bruker er under oppfølging før vi lagrer,
  eller sender produsenten kun data for brukere under oppfølging? For noen domener som kun har kafka må vi ta vare på
  alt (f eks skjermet-status), mens i de fleste tilfeller trenger vi denne sjekken.
- **Oppfølging start:** Skal vi hente data når oppfølging starter? Det er nødvendig hvis
  produsenten ikke sender data på nytt når brukeren kommer under oppfølging, men kun mulig om vi har et API.
- **Oppfølging slutt:** Skal vi slette data når oppfølging avsluttes? For de uten API må vi i så fall vite at vi får ny
  melding ved oppfølging start.
- **Produsenten styrer flyten:** Alternativt styrer produsenten hele livssyklusen selv, f.eks. med START/OPPDATER/STOPP-
  operasjoner (se `HendelseService`). Da må vi vite hvordan produsenten håndterer oppfølging start og slutt.
- **Gyldighet:** Skal data utenfor oppfølgingsperioden eller med utløpt sluttdato ignoreres eller slettes?
- **Første innlasting:** Trenger vi en batchjobb for å laste inn data for alle eksisterende brukere? For API har vi
  generisk kode i adminController hvor man kan koble på en ny datakilde. For kafka jobbes det med generisk kode for å
  kunne lese inn alle meldinger på nytt. Produsenter kan også evt publisere meldinger så man kan lese inn initiell last
  på den måten.

Beskriv valgene i beskrivelsen over servicen, og dokumenter hvordan dette domenet fungerer.

### API

1. Lag en klient i Kotlin, f.eks. `UngdomsprogramClient`, med `RestClient.baseClient()` og et
   `Supplier<String>` for machine-to-machine-token.
2. Registrer klienten som `@Bean` i `config/ClientConfig.java` med
   `tokenClient.createMachineToMachineToken(<scope>)`.
3. Legg til URL og scope:
    - felter i `config/EnvironmentProperties.java`
    - `app.env.<navn>-url=${<NAVN>_URL}` og `app.env.<navn>-scope=${<NAVN>_SCOPE}` i `application.properties`
    - env-variabler og `accessPolicy.outbound.rules` i `.nais/application/application-config-{dev,prod}.yaml`
4. Mock klienten som `@Bean` i `ApplicationConfigTest` (se [Tester](#6-tester)).
5. Man kan lage en midlertidig dev-only controller for å teste rett mot endepunktet for å teste koblingen. Så kan man
   [generere token](https://azure-token-generator.intern.dev.nav.no/api/m2m?aud=dev-gcp:obo:veilarbportefolje) og kjøre
   kallet fra Intellij (scratch.http-fil).

Dersom datakilden ikke har Kafka, lages en cron-jobb (se `UngdomsprogramScheduler`): en `@Component` med
`@Scheduled(cron = ...)` som returnerer tidlig hvis `!leaderElectionClient.isLeader`, og som fanger og logger
exceptions.

### Kafka

1. Finn ut hvem om skal eie topicet. Om det er oss, må man gi teamet tilgang i egen fil i mappen .nais/kafka.
2. Legg til topic i enumen `KafkaConfigCommon.Topic`.
2. Legg til en `TopicConfig` i `KafkaConfigCommon` med `withLogging()`, `withMetrics(...)`,
   `withStoreOnFailure(consumerRepository)` og `Deserializers.jsonDeserializer(<Dto>::class.java)`.
3. Servicen arver `KafkaCommonNonKeyedConsumerService<Dto>` (eller `KafkaCommonKeyedConsumerService`) og
   implementerer `behandleKafkaMeldingLogikk`.

## 2. Databasestruktur

- Migrasjoner ligger i `src/main/resources/db/postgres/` og følger Flyway-navngivning
  `V1_<neste nummer>__<beskrivelse>.sql`.
- Hvilke data man lagrer avhenger av domenet, men i minste fall bør man alltid ha med:
    - `rad_sist_endret` – timestamp som oppdateres hver gang man endrer noe i raden
    - `rad_opprettet` - timestamp på når raden først ble lagret
- For rene kafka-domener er det også lurt å lagre kafka-metadata (nøkkel, partition, offset)
- Legg til relevane indekser. Dette gjelder spesielt identer (der de ikke er primærnøkler) og andre ting man slår opp
  på.
- Tabell- og kolonnenavn legges som konstanter i `database/PostgresTable.java`.
- Sett alle verdier som er garanterte til "not null" så får vi bedre kontroll på dataene.
- Som generelt prisnipp er det best å lagre data man får fra produsent mest mulig likt og uprosessert. Det gjør sporing
  og verifisering av data lettere.
- Deploy av tabeller i dev - ta disse i egne runder så det ikke blir liggende flere migreringsskript samtidig.

## 3. Skriving til OpenSearch

OpenSearch-dokumentet er `opensearch/domene/PortefoljebrukerOpensearchModell.kt`, med aktørId som dokument-id.
Det finnes to skriveveier som **begge** må implementeres:

### 3.1 Full indeksering (hele brukeren)

`OpensearchIndexer.flettInnNodvendigData` bygger hele dokumentet ved å flette inn data fra Postgres. Legg til en
`flettInn<X>`-funksjon i:

- `postgres/PostgresYtelserMapper.kt` for ytelser
- `postgres/PostgresOpensearchMapperV2.kt` for annet

Disse henter data for alle brukere i bolken i ett oppslag, og velger riktig rad per bruker med
`velgDataForPrioritertIdent` (se [seksjon 4](#4-håndtering-av-historiske-identer---fnr)). Her legges også til logikk på
om
dataene fortsatt er
gjeldende (f.eks. at sluttdato ikke er passert) og på hva som skal skrives.

### 3.2 Delvis oppdatering (for det spesifikke domenet

Når ny data kommer inn oppdateres kun det aktuelle feltet via `opensearch/OpensearchIndexerPaDatafelt.kt`:

Pass på at logikken her for hva som skrives til opensearch er helt lik som for full indeksering.

### 3.3 Nøstede objekter

Har filteret flere felter som hører sammen, lag en egen nullable klasse i stedet for flere flate felter i
`PortefoljebrukerOpensearchModell`. På den måten kan man garantere non-null verdier i data klassen, om objektet finnes.

1. Lag en dataklasse i `domene/opensearchmodell/`, f.eks. `UngdomsprogramForOpensearch`, eller bruk en domeneklasse om
   det gir mening.
2. Legg til et nullable felt i `PortefoljebrukerOpensearchModell`, f.eks.
   `var ungdomsprogram: UngdomsprogramForOpensearch? = null`.
3. Legg til nøkler i `opensearch/domene/DatafeltKeys.kt` basert på property-navn (ikke hardkodede strenger):

   ```kotlin
   val UNGDOMSPROGRAM = PortefoljebrukerOpensearchModell::ungdomsprogram.name
   val UNGDOMSPROGRAM_FRA_OG_MED = UngdomsprogramForOpensearch::fraOgMed.name
   ```
4. Referer til underfelt med punktum: `"$SYKMELDT.$SYKMELDT_HAR_ARBEIDSGIVER"`.
5. Hele objektet kan slettes med `nullField(...)`, og «har data» kan sjekkes med `existsQuery(UNGDOMSPROGRAM)`.

### 3.4 Filtrering

1. Lag en enum for filterverdiene i `domene/filtervalg/`, f.eks. `YtelseUngdomsprogram` eller `Sykmeldt`.
2. Legg til feltet i `Filtervalg.kt`, lag `har<X>Filter()` og ta den med i `harAktiveFilter()`.
3. Legg til feltet i `lagredefilter/minefilter/AktiveFiltervalg.kt` (både dataklassen og mappingen begge veier), slik
   at filteret kan lagres i «Mine filter».
4. Bygg spørringen i `OpensearchFilterQueryBuilder.leggTilManuelleFilter`.
5. Legg til mapping for feltene som filtreres på, se [3.6](#36-oppdater-opensearch_settingsjson).

### 3.5 Sortering

1. Legg til verdi i `domene/Sorteringsfelt.java`.
2. Implementer i `OpensearchSortQueryBuilder.kt`.
3. Legg til mapping for feltene som sorteres på, se [3.6](#36-oppdater-opensearch_settingsjson).

### 3.6 Oppdater opensearch_settings.json

`src/main/resources/opensearch_settings.json` definerer indeksen: `settings` (shards, replicas, analyzers) og
`mappings` (felt og typer).

#### Hvilke felt trenger mapping

Alle felt som brukes til **filtrering eller sortering** skal ha mapping under `mappings.properties`. Felt som kun vises
i frontend trenger det ikke.

Uten mapping gjetter OpenSearch typen. Strenger blir da `text`, som ikke kan sorteres på og gir feil treff med
`term`-filter, og datoer kan bli lagret som tekst. Koden vår bruker ikke `.keyword`-underfelt, så feltet må ha riktig
type direkte.

| Bruk                             | Type                |
|----------------------------------|---------------------|
| Kodeverdier, enum, id            | `keyword`           |
| Datoer (range-filter, sortering) | `date`              |
| Ja/nei                           | `boolean`           |
| Tall                             | `integer` / `long`  |
| Fritekstsøk (navn, fnr)          | `text` med analyzer |

Nøstede objekter (se [3.3](#33-nøstede-objekter)) får egne `properties`:

```json
"ungdomsprogram": {
"properties": {
"fraOgMed": {"type": "date"},
"harForlengetPeriode": {"type": "boolean"}
}
}
```

#### Ny indeks

En eksisterende indeks kan ikke oppdateres med ny mapping, så ved endringer i filen må det lages en ny indeks som fylles
med data før den erstatter den gamle.

#### Automatisk opprettelse av ny indeks ved endringer i opensearch_settings-fil

Hver indeks får en SHA-256-hash av `opensearch_settings.json` lagret i `mappings._meta.settings_hash`. Den nattlige
hovedindekseringen (`HovedIndekserer.hovedIndeksering`, kl. 02:15) sjekker om hashen på gjeldende indeks avviker fra
filen i deployet versjon. Hvis den gjør det, indekseres alle brukere på en ny indeks som alias flyttes til
("Hovedindeksering: Nytt alias"). Ellers oppdateres brukerne i gjeldende indeks som vanlig. Normalt er det derfor nok
å deploye endringen; ny mapping er i bruk morgenen etter.

Feiler indekseringen på ny indeks, prøver jobben på nytt hvert 10. minutt (opptil 5 ganger), og metrikken
`veilarbportefolje_opensearch_ny_indeks_feilet_total` økes. Alerten «Automatisk opprettelse av ny OpenSearch-indeks
feilet» (`.nais/alerts/alerts-config-prod.yaml`) går da i prod.

#### Manuell start av ny indeks

Brukes dersom ny indeks allikevel må trigges manuelt. Dette kan startes fra poao-admin, under fanen "Veilarbportefolje".
Kjør "Hovedindeksering: Nytt alias" og følg med i loggene med referansen fra responsen. Når den er ferdig, tas ny
indeks i bruk og den gamle slettes. Feiler jobben, slettes ny indeks og den gamle brukes videre. Kjør da en vanlig
"Hovedindeksering" for å få med endringer som kom underveis.

---

## 4. Håndtering av historiske identer - FNR

NB! Vi har fortsatt ikke lagt til håndtering av historiske aktørider, men fnr skal nå være på plass for alle domener (
per
2.12.2026)

En person kan ha flere fnr/dnr (historiske identer). Alle identer ligger i `bruker_identer` og hentes via
`persononinfo/PdlIdentRepository`. Data kan være lagret eller komme inn på en historisk ident, og vi må derfor alltid se
på alle identene til personen. Man kan hente ut alle fnr-identer i starten av servicen, og så bruke de videre i alle
transaksjoner.

```kotlin
    val alleFnrIdenterForBruker = pdlIdentRepository.hentFnrIdenterForBruker(personIdent).identer
```

### Sjekk på oppfølging

Data kan komme inn på en historisk ident, og oppfølgingsperioden kan være registrert på en annen id enn den i
meldingen. Sjekk derfor oppfølging på alle identene til personen, med denne funksjonen:

```kotlin
val erUnderOppfolging = pdlIdentRepository.erBrukerUnderOppfolging(kafkaMelding.personId)
```

### Lagring

Når man henter/mottar data for en person, må man sjekke på evt rader på andre fnr før man lagrer. Evaluer om man skal
slette rader på historisk ident før man lagrer/upserter ny data (ved fnr som primary key).
Eksempel:

```kotlin
fun upsertSykmeldtperiodeForAktivIdentForBruker(personIdent: String, periode: OppfolgingstilfelleDTO) {
    val alleFnrIdenterForBruker = pdlIdentRepository.hentFnrIdenterForBruker(personIdent).identer
    if (alleFnrIdenterForBruker.size > 1) {
        alleFnrIdenterForBruker.forEach { sykmeldtRepository.slettSykmeldtForBruker(it) }
    }
    sykmeldtRepository.upsertSykmeldtperiode(personIdent, periode)
}
```

### Sletting

Slett for alle identer, så gamle rader også blir tatt med. Bruk `= ANY (?::varchar[])` med identene som
postgres-array. Eksempelvis:

```kotlin
// Service
fun slettArbeidssoekerregisterDataVedAvsluttOppfolging(aktorId: AktorId) {
    val alleFnrForPerson = pdlIdentRepository.hentFnrIdenterForBruker(aktorId.get()).identer.map { Fnr.of(it) }
    arbeidssoekerregisterRepository.slettArbeidssoekerregisterData(alleFnrForPerson)
}

// Repository
fun slettArbeidssoekerregisterData(fnrs: List<Fnr>): Int {
    if (fnrs.isEmpty()) return 0
    val sql =
        "DELETE FROM ${ARBEIDSSOEKERREGISTER_DATA.TABLE_NAME} WHERE ${ARBEIDSSOEKERREGISTER_DATA.IDENTITETSNUMMER} = ANY (?::varchar[])"
    return db.update(sql, fnrs.joinToString(",", "{", "}") { it.get() })
}
```

### Lesing ved indeksering

Ved indeksering starter man med aktiv aktørId. Hent så alle fnr (om domenet er lagret på fnr) og hent data for alle
identer for en bruker.

Bruk hjelpefunksjonene i `postgres/PostgresIdentPrioritering.kt` (eksempel fra
`PostgresOpensearchMapperV2.flettInnArbeidssoekerregisteret`):

```kotlin
val fnrs = alleIdenter(fnrIdenterPerBruker).map { Fnr.of(it) }
val dataPerIdent = dataRepository.hentData(fnrs)
    .mapNotNull { data -> data.dataEntity?.let { data.identitetsnummer to it } }
    .toMap()

brukere.forEach { bruker ->
    val identer = bruker.fnr?.let { fnrIdenterPerBruker[it] } ?: emptyList()
    val prioritertDataForBruker = velgDataForPrioritertIdent(
        "arbeidssøkerregisteret",
        bruker.fnr,
        identer,
        periodePerIdent,
        { it.periodeStartTidspunkt.toLocalDateTime() }
    )
    bruker.datatype = dataEntity?.toDataForOpensearch()
}
```

`velgDataForPrioritertIdent` velger data på aktiv ident først, ellers raden med nyeste tidspunkt (siste parameter), og
logger en advarsel dersom det finnes data på flere identer. Så i hovedsak prioriteres data på aktiv ident om det finnes
flere, men det er avhengig av domenet (tiltakshendelse tar alltid den eldste på tvers av identer).

### OpenSearch

- Dokumentet er nøklet på aktiv aktørId. Oppdatering på historisk aktørId ignoreres av
  `OpensearchIndexerPaDatafelt`.
- Ved identendring (`PdlBrukerdataKafkaService`) slettes dokumenter for inaktive aktørIder og brukeren reindekseres.
  Dermed plukkes data lagret på historisk ident opp av `flettInn`-funksjonene.

---

## 5. Frontendmodell

API-et returnerer `domene/frontendmodell/PortefoljebrukerFrontendModell.kt`, som mappes fra OpenSearch-modellen i
`PortefoljebrukerFrontendModellMapper.kt`.

1. Lag en dataklasse i `domene/frontendmodell/`, f.eks. `Sykmeldt` eller `Ungdomsprogram`. Den skal være tilpasset
   visning i frontend, ikke speile OpenSearch-modellen. Navn og tekster formateres her (f.eks. `"Unntak"`/`"Ordinær"`,
   `tilFrontendtekst(...)`, `"$antall dager"`).
2. Legg til feltet i `PortefoljebrukerFrontendModell`.
3. Lag en `map<X>`-funksjon i mapperen som returnerer `null` hvis OpenSearch-feltet mangler:
4. Er dataene sensitive, fjern dem i `fjernKonfidensiellInfo`.
5. Frontendmodellen må også oppdateres i frontend.

---

## 6. Tester

Test hver regel på det laveste nivået der den kan testes. Kanttilfeller (null, eldre/nyere, like tidspunkt,
tidsfrister) hører hjemme i raske enhetstester. Integrasjonstestene skal vise at delene henger sammen, ikke gjenta
alle variantene. Mock kun det vi ikke eier (eksterne API-er), og bruk ekte Postgres og OpenSearch via Testcontainers.

### Domenetester

Hvert domene har typisk tester for kontrakter, repository og service i egen pakke, f.eks. `sykmeldt/`.

#### Kontrakter

- **Client** (`<Datakilde>ClientTest`): test deserialisering av responsen og oppførselen til endepunktet med WireMock:
  forventet respons, tom respons/404 og feilrespons (5xx). Eksempel: `SykmeldtClientTest`, `DagpengerClientTest`.
- **Kafka-deserialisering**: test at reelle payloads (JSON-filer i `src/test/resources`) deserialiseres til riktig
  DTO, inkludert nye/gamle schemaversjoner og ugyldige meldinger. Rene enhetstester uten Spring. Eksempel:
  `DataFormatTest`, `SisteOppfolgingsperiodeV3DtoDeserialiseringTest`.
- **Controller** (våre endepunkter): test autentisering og tilgang (403 uten tilgang til Modia/enhet/bruker, og at
  servicen ikke kalles), validering (400), responser (404/204) og ev. form på payload. Tilgangstester kan skrives som
  rene enhetstester med ekte `AuthService` og mocket `PoaoTilgangWrapper`, med hjelperne `somVeileder` og
  `assertStatus` i `auth/TilgangTestUtils.kt`. Eksempel: `VeilederControllerTilgangTest`,
  `VeiledergrupperControllerTilgangTest`. Controllere kan ligge i domenemappe der det gir mening (f eks huskelapp),
  eller i controller-mappa.

#### Repository

`<Datakilde>RepositoryTest` med `@SpringBootTest(classes = [ApplicationConfigTest::class])` mot ekte Postgres. Test
upsert, henting, sletting på alle identer (`= ANY (?::varchar[])`) og null-håndtering. Én test per spørring eller
tilfelle med logikk.

#### Service / integrasjonstester

`<Datakilde>ServiceTest` arver fra `EndToEndTest`, med klienter mocket i `ApplicationConfigTest`. Test flyten fra
Kafka-melding eller API til Postgres og OpenSearch, for eksempel:

- data lagres og skrives til OpenSearch (indeksering på domenefeltet, ikke alle felter)
- melding ignoreres for bruker som ikke er under oppfølging
- sletting (stopp-melding, avsluttet oppfølging, utløpt periode)
- historiske identer: data på gammel ident flyttes eller slettes

Forretningsregler som "eldre melding ignoreres" eller tidsfrister bør trekkes ut i rene funksjoner og testes som
enhetstester. Behold et representativt scenario i integrasjons-testene.

### OpenSearch

- **Filtrering**: test at riktige brukere treffes og at antallet stemmer, direkte mot OpenSearch-modellen med
  `OpensearchService.hentUsensurerteBrukereFraIndeks`. Ta med brukere som skal treffes og brukere som ikke skal det,
  og kombinasjon med andre filtre der det er relevant. Bruk hjelperne i `opensearch/OpensearchTestUtils.kt`.
- **Sortering**: tester rekkefølgen i begge retninger (stigende og synkende), og hvor brukere uten verdi (`null`)
  havner. Testene er parameterisert i: `OpensearchSorteringTest`, men et utvalg for de generiske sorteringsfunksjonene
  slik som dato.
- **Postgres til OpenSearch** (`flettInn<X>`): "Flett-inn" tester som tester logikk ved indeksering av hele brukeren (
  ikke kun enkelt-felt). Skriver og leser fra db og tester at data fra Postgres havner i riktig felt i
  `PortefoljebrukerOpensearchModell`. Evt forretningslogikk testes her (f eks perioder som har utgått og som ikke skal
  skrives til opensearch). Eksempel: `PostgresYtelserMapperTest`, `PostgresOpensearchMapperV2Test`.

### Frontend

**Mapping til frontendbruker**: sjekk korrekt mapping fra OpenSearch-modellen til frontendmodellen i
`PortefoljebrukerFrontendModellMapperTest` (formatering, tekster, `null` når feltet mangler). Test sensurering av
sensitive felter for brukere med adressebeskyttelse eller skjerming i `SensurerBrukerTest`. Usensurerte treff skal
ikke returneres fra API-et.

---

## Sjekkliste

**Service**

- [ ] Beskrivelse over servicen: domene, data inn/ut, når data slettes og annet nyttig

**1. Data**

- [ ] Valgt variant (kun Kafka, kun API, Kafka som trigger + API, Kafka med data + API)
- [ ] Tatt stilling til oppfølgingssjekk før lagring
- [ ] API: klient med config
- [ ] API uten Kafka: cron-jobb med leader election og feilhåndtering
- [ ] Kafka: eierskap/tilgang i `.nais/kafka`, topic i `KafkaConfigCommon.Topic`, `TopicConfig` og consumer-service
- [ ] Koblinger i `OppfolgingStartetService`, `OppfolgingAvsluttetService` og ev. batchjobb i `AdminController`

**2. Databasestruktur**

- [ ] Flyway-migrasjon med `rad_sist_endret`, `rad_opprettet`, `not null` der det er mulig (og Kafka-metadata for rene
  Kafka-domener)
- [ ] Konstanter i `PostgresTable` + repository + entitet

**3. OpenSearch**

- [ ] Felt (eller egen nullable klasse for nøstede objekter) i `PortefoljebrukerOpensearchModell`
- [ ] Nøkler i `DatafeltKeys` basert på property-navn
- [ ] Mapping i `opensearch_settings.json` for felt som filtreres eller sorteres på
- [ ] `flettInn<X>` i `PostgresYtelserMapper` eller `PostgresOpensearchMapperV2`
- [ ] `oppdater<X>`/`slett<X>` i `OpensearchIndexerPaDatafelt`, med samme logikk som ved full indeksering
- [ ] Filterenum + `Filtervalg` (`har<X>Filter`, `harAktiveFilter`) + `AktiveFiltervalg` +
  `OpensearchFilterQueryBuilder`
- [ ] Ev. `Sorteringsfelt` + `OpensearchSortQueryBuilder`
- [ ] Ny indeks dersom `opensearch_settings.json` er endret (lages automatisk av nattlig hovedindeksering, se 3.6)

**4. Historiske identer**

- [ ] Sjekk på om bruker er under oppfølging på alle identer for personen
- [ ] Lagring: sjekk/slett data på andre fnr før upsert, og sammenlign mot data på alle identer
- [ ] Sletting på alle identer med `= ANY (?::varchar[])`
- [ ] Lesing ved indeksering med `hentFnrIdenterPerBruker`, `alleIdenter` og `velgDataForPrioritertIdent`

**5. Frontendmodell**

- [ ] Dataklasse i `domene/frontendmodell/` tilpasset visning
- [ ] Felt i `PortefoljebrukerFrontendModell` + `map<X>` i mapperen
- [ ] Sensitive data fjernet i `fjernKonfidensiellInfo`
- [ ] Frontend oppdatert

**6. Tester**

- [ ] Kontrakter: client (WireMock), Kafka-deserialisering og ev. controller med tilgangstester
- [ ] Repository
- [ ] Service/integrasjon: lagring, ignorering, sletting og historiske identer
- [ ] OpenSearch: filtrering, ev. sortering, og `flettInn<X>`
- [ ] Frontend: mapping til frontendmodell og ev. sensurering
