package no.nav.pto.veilarbportefolje.util;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.sql.Timestamp;
import java.text.ParseException;
import java.time.*;
import java.time.temporal.WeekFields;
import java.util.Comparator;
import java.util.List;

import static java.time.Duration.ofSeconds;
import static java.time.temporal.ChronoUnit.SECONDS;
import static no.nav.pto.veilarbportefolje.util.DateUtils.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class DateUtilsTest {
    private final LocalDate fodselsdato = LocalDate.of(1980, 10, 10);

    @Test
    public void skal_kalkulere_riktig_tidsintervall_basert_paa_timestamp() {
        Instant twoHoursAgo = Instant.now().minus(30, SECONDS);
        Duration duration = DateUtils.calculateTimeElapsed(twoHoursAgo);
        assertThat(duration.toMillis()).isLessThanOrEqualTo(ofSeconds(31).toMillis());
        assertThat(duration.toMillis()).isGreaterThanOrEqualTo(ofSeconds(29).toMillis());
    }

    @Test
    public void should_return_correct_date() {
        String original = "2010-12-03T10:15:30.100+02:00";
        Timestamp timestampFromString = timestampFromISO8601(original);
        String fromTimestamp = iso8601FromTimestamp(timestampFromString, ZoneId.of("+02:00"));

        assertThat(fromTimestamp).isEqualTo(original);
    }

    @Test
    public void should_return_utc_from_zonedDateTime() {
        String original = "2010-12-03T10:15:30.100+02:00";
        ZonedDateTime zonedDateTime = ZonedDateTime.parse(original);
        String fromTimestamp = DateUtils.toIsoUTC(zonedDateTime);

        assertThat(fromTimestamp).isEqualTo("2010-12-03T08:15:30.100Z");
    }

    @Test
    public void should_return_utc_timestring_with_seconds() {
        Timestamp timestamp = timestampFromISO8601("2010-01-01T12:00+01:00");
        String utcString = toIsoUTC(timestamp);

        assertThat(utcString).isEqualTo("2010-01-01T11:00:00Z");
    }

    @Test
    public void shouldBeEqualToEpoch0() {
        assertTrue(isEpoch0(new Timestamp(0)));
    }

    @Test
    public void kort_datostring_skal_ikke_vaere_null() {
        Timestamp godkjentTimestamp = getTimestampFromSimpleISODate("2019-10-28");
        Timestamp feilendeTimestamp = getTimestampFromSimpleISODate("20191028");
        assertThat(godkjentTimestamp.toString()).isEqualTo("2019-10-28 00:00:00.0");
        assertThat(feilendeTimestamp).isNull();
    }

    @Test
    public void ugyldig_dato_skal_kaste_exception() {
        assertThrows(ParseException.class, () -> getISODateFormatter().parse("2019-20-20"));
    }

    @Test
    public void tekst_skal_returnere_null() {
        Timestamp hipp_hurra = getTimestampFromSimpleISODate("hipp hurra");
        assertThat(hipp_hurra).isNull();
    }

    @Test
    public void null_skal_kaste_exception() {
        assertThrows(NullPointerException.class, () -> getTimestampFromSimpleISODate(null));
    }

    @Test
    public void liste_av_datoer_som_inneholder_i_dag_skal_returnere_i_dag_som_naermeste_dag() {
        LocalDate Idag = LocalDate.now();
        LocalDate Imorgen = Idag.plusDays(1);
        LocalDate Igaar = Idag.minusDays(1);
        List<LocalDate> datoListeInneholderDagensDato = List.of(Idag, Igaar, Imorgen);

        LocalDate datoNaermestIdag = datoListeInneholderDagensDato.stream().min(Comparator.comparing(dato -> dato, closestToTodayComparator())).get();

        assertThat(datoNaermestIdag).isEqualTo(Idag);
    }

    @Test
    public void liste_av_datoer_som_inneholder_femti_dager_frem_og_forti_dager_siden_skal_returnere_forti_dager_siden_som_naermeste_dag() {
        LocalDate idag = LocalDate.now();
        LocalDate femtiDagerFrem = idag.plusDays(50);
        LocalDate fortiDagerSiden = idag.minusDays(40);
        List<LocalDate> datoliste = List.of(femtiDagerFrem, fortiDagerSiden);

        LocalDate datoNaermestIdag = datoliste.stream().min(Comparator.comparing(dato -> dato, closestToTodayComparator())).get();

        assertThat(datoNaermestIdag).isEqualTo(fortiDagerSiden);
    }

    @Test
    public void liste_av_datoer_som_inneholder_ti_dager_frem_og_fjorten_dager_siden_skal_returnere_ti_dager_frem_som_naermeste_dag() {
        LocalDate Idag = LocalDate.now();
        LocalDate TiDagerFrem = Idag.plusDays(10);
        LocalDate FjortenDagerSiden = Idag.minusDays(14);
        List<LocalDate> datoliste = List.of(TiDagerFrem, FjortenDagerSiden);

        LocalDate datoNaermestIdag = datoliste.stream().min(Comparator.comparing(dato -> dato, closestToTodayComparator())).get();

        assertThat(datoNaermestIdag).isEqualTo(TiDagerFrem);
    }

    @Test
    public void liste_av_datoer_som_inneholder_kun_en_dato_skal_returnere_den_datoen() {
        LocalDate Idag = LocalDate.now();
        LocalDate SekstiDagerFrem = Idag.plusDays(60);
        List<LocalDate> datoliste = List.of(SekstiDagerFrem);

        LocalDate datoNaermestIdag = datoliste.stream().min(Comparator.comparing(dato -> dato, closestToTodayComparator())).get();

        assertThat(datoNaermestIdag).isEqualTo(SekstiDagerFrem);
    }

    @Test
    public void testAddWeeksToTodayAndGetNthDay() {
        WeekFields weekFields = WeekFields.ISO;
        LocalDate initialDate = LocalDate.now();
        Timestamp initialDay = Timestamp.valueOf(initialDate.atStartOfDay());

        LocalDate dateInFuture = addWeeksToTodayAndGetNthDay(initialDay, 5, 3);
        assertThat(dateInFuture.getDayOfWeek().getValue()).isEqualTo(4);
        assertThat(dateInFuture.minusWeeks(5).get(weekFields.weekOfWeekBasedYear()))
                .isEqualTo(initialDate.get(weekFields.weekOfWeekBasedYear()));
        assertThat(dateInFuture.minusWeeks(5).get(weekFields.weekBasedYear()))
                .isEqualTo(initialDate.get(weekFields.weekBasedYear()));

        dateInFuture = addWeeksToTodayAndGetNthDay(initialDay, 45, 1);
        assertThat(dateInFuture.getDayOfWeek().getValue()).isEqualTo(2);
        assertThat(dateInFuture.minusWeeks(45).get(weekFields.weekOfWeekBasedYear()))
                .isEqualTo(initialDate.get(weekFields.weekOfWeekBasedYear()));
        assertThat(dateInFuture.minusWeeks(45).get(weekFields.weekBasedYear()))
                .isEqualTo(initialDate.get(weekFields.weekBasedYear()));

        dateInFuture = addWeeksToTodayAndGetNthDay(initialDay, 123, 6);
        assertThat(dateInFuture.getDayOfWeek().getValue()).isEqualTo(7);
        assertThat(dateInFuture.minusWeeks(123).get(weekFields.weekOfWeekBasedYear()))
                .isEqualTo(initialDate.get(weekFields.weekOfWeekBasedYear()));
        assertThat(dateInFuture.minusWeeks(123).get(weekFields.weekBasedYear()))
                .isEqualTo(initialDate.get(weekFields.weekBasedYear()));
    }

    @Test
    public void girRiktigAlder_alderFraFodselsdato() {
        LocalDate fodselsdatoFylt12Aar = LocalDate.now().minusYears(12).minusMonths(3);
        LocalDate fodselsdatoFylt13Aar = LocalDate.now().minusYears(13)
                .minusMonths(2)
                .plusDays(3);

        Integer age12 = alderFraFodselsdato(fodselsdatoFylt12Aar);
        Integer age13 = alderFraFodselsdato(fodselsdatoFylt13Aar);

        Assertions.assertEquals(12, (int) age12);
        Assertions.assertEquals(13, (int) age13);
    }

    @Test
    public void testToLocalDateOrNull() {
        LocalDate localDate = DateUtils.toLocalDateOrNull("2023-08-02");
        Assertions.assertNotNull(localDate);
        Assertions.assertEquals(2023, localDate.getYear());
        Assertions.assertEquals(8, localDate.getMonthValue());
        Assertions.assertEquals(2, localDate.getDayOfMonth());
        Assertions.assertFalse(localDate.isAfter(LocalDate.now()));
    }

    @Test
    public void testErUnder18Aar() {
        LocalDate fodselsdatoFylt18Aar = LocalDate.now().minusYears(18).minusDays(1);
        LocalDate fodselsdatoFylt17Aar = LocalDate.now().minusYears(17)
                .minusMonths(11)
                .minusDays(22);

        Assertions.assertFalse(DateUtils.erUnder18Aar(fodselsdatoFylt18Aar));
        assertTrue(DateUtils.erUnder18Aar(fodselsdatoFylt17Aar));

    }

    @Test
    public void skalLageFodselsdatoStringPaaUTCFormat() {
        assertThat(DateUtils.lagFodselsdato(fodselsdato)).isEqualTo("1980-10-10T00:00:00Z");
    }

    @Test
    public void toLocalDateTimeOrNull_isoInstantFormat() {
        LocalDateTime result = DateUtils.toLocalDateTimeOrNull("2022-09-28T12:23:36Z");
        assertThat(result).isNotNull();
        assertThat(result.getYear()).isEqualTo(2022);
        assertThat(result.getMonthValue()).isEqualTo(9);
        assertThat(result.getDayOfMonth()).isEqualTo(28);
    }

    @Test
    public void toLocalDateTimeOrNull_localDateTimeFormat() {
        LocalDateTime result = DateUtils.toLocalDateTimeOrNull("2022-09-28T12:23:36");
        assertThat(result).isNotNull();
        assertThat(result.getYear()).isEqualTo(2022);
        assertThat(result.getMonthValue()).isEqualTo(9);
        assertThat(result.getDayOfMonth()).isEqualTo(28);
        assertThat(result.getHour()).isEqualTo(12);
        assertThat(result.getMinute()).isEqualTo(23);
        assertThat(result.getSecond()).isEqualTo(36);
    }

    @Test
    public void toLocalDateTimeOrNull_nullReturnsNull() {
        assertThat(DateUtils.toLocalDateTimeOrNull((String) null)).isNull();
    }
}
