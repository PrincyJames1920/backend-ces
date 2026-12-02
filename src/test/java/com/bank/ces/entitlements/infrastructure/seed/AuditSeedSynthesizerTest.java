package com.bank.ces.entitlements.infrastructure.seed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import com.bank.ces.entitlements.domain.model.AuditEvent;
import com.bank.ces.entitlements.domain.model.AuditEventType;
import com.bank.ces.entitlements.domain.model.Entitlement;
import com.bank.ces.entitlements.infrastructure.seed.AuditSeedSynthesizer.AuditSeedTemplate;
import com.bank.ces.entitlements.infrastructure.seed.AuditSeedSynthesizer.CanonicalRow;
import com.bank.ces.entitlements.infrastructure.seed.AuditSeedSynthesizer.DailyVolume;
import com.bank.ces.entitlements.persistence.memory.InMemoryAuditRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;

class AuditSeedSynthesizerTest {

  private static final ZoneId ZONE = ZoneId.of("America/New_York");
  private static final Instant NOW = Instant.parse("2026-12-02T20:00:00Z");
  private static final LocalDate TODAY = LocalDate.of(2026, 12, 2);

  private final ObjectMapper objectMapper = new ObjectMapper();

  @Test
  @DisplayName(
      "US-009 AC-084: Synthesizes 30 days of sign-in, sign-out, check, create, and edit events")
  void shouldSynthesizeThirtyDaysOfEveryEventTypeRelativeToClock() throws IOException {
    SynthesisRun run = synthesize(Clock.fixed(NOW, ZONE));
    List<AuditEvent> events = run.repository().findAll();

    assertThat(events)
        .extracting(AuditEvent::eventType)
        .contains(
            AuditEventType.SIGN_IN,
            AuditEventType.SIGN_OUT,
            AuditEventType.CHECK,
            AuditEventType.CREATE,
            AuditEventType.EDIT);
    assertThat(events)
        .allSatisfy(event -> assertThat(dateOf(event)).isBetween(TODAY.minusDays(29), TODAY));
    assertThat(events)
        .anySatisfy(event -> assertThat(dateOf(event)).isEqualTo(TODAY.minusDays(29)));
    assertThat(events).hasSize(run.written());
  }

  @Test
  @DisplayName(
      "US-009 AC-084: Seven-day window matches the 1,248 checks, 52 denied, 9 limit changes")
  void shouldMatchSevenDayPrdVolumesWithCanonicalRows() throws IOException {
    List<AuditEvent> events = synthesize(Clock.fixed(NOW, ZONE)).repository().findAll();
    LocalDate windowStart = TODAY.minusDays(6);
    List<AuditEvent> window =
        events.stream().filter(event -> !dateOf(event).isBefore(windowStart)).toList();

    long checks = countOfType(window, AuditEventType.CHECK);
    long denied = window.stream().filter(event -> "Denied".equals(event.result())).count();
    long limitChanges =
        countOfType(window, AuditEventType.CREATE) + countOfType(window, AuditEventType.EDIT);

    assertThat(checks).isEqualTo(1248);
    assertThat(denied).isEqualTo(52);
    assertThat(checks - denied).isEqualTo(1196);
    assertThat(limitChanges).isEqualTo(9);
  }

  @Test
  @DisplayName("US-009 AC-084: Repeated synthesis with the same clock yields identical history")
  void shouldProduceIdenticalHistoryAcrossLaunches() throws IOException {
    Clock clock = Clock.fixed(NOW, ZONE);

    List<AuditEvent> first = synthesize(clock).repository().findAll();
    List<AuditEvent> second = synthesize(clock).repository().findAll();

    assertThat(second).isEqualTo(first);
  }

  @Test
  @DisplayName("US-009 AC-084: History window moves with the injected clock date")
  void shouldShiftWindowWhenClockAdvancesOneDay() throws IOException {
    Clock nextDay = Clock.fixed(NOW.plus(1, ChronoUnit.DAYS), ZONE);

    List<AuditEvent> events = synthesize(nextDay).repository().findAll();

    LocalDate earliest =
        events.stream()
            .map(AuditSeedSynthesizerTest::dateOf)
            .min(Comparator.naturalOrder())
            .orElseThrow();
    assertThat(earliest).isEqualTo(LocalDate.of(2026, 11, 4));
  }

  @Test
  @DisplayName("US-009 AC-085: Today holds exactly the four canonical records in PRD order")
  void shouldPlaceExactlyFourCanonicalRecordsOnToday() throws IOException {
    List<AuditEvent> events = synthesize(Clock.fixed(NOW, ZONE)).repository().findAll();

    List<AuditEvent> today =
        events.stream()
            .filter(event -> dateOf(event).equals(TODAY))
            .sorted(Comparator.comparing(AuditEvent::timestamp))
            .toList();

    assertThat(today).hasSize(4);
    assertThat(today)
        .extracting(
            AuditEvent::actor,
            AuditEvent::eventType,
            AuditEvent::result,
            AuditEvent::clientId,
            AuditEvent::accountNumber)
        .containsExactly(
            tuple("Bank User", AuditEventType.SIGN_IN, "Success", null, null),
            tuple("Bank User", AuditEventType.CHECK, "Denied", "Qualia", "4567"),
            tuple("Bank User", AuditEventType.EDIT, "Saved", "SoftPro", "8901"),
            tuple("Bank User", AuditEventType.CHECK, "Allowed", "Qualia", "1234"));
    assertThat(today.stream().map(event -> event.timestamp().atZone(ZONE).toLocalTime()).toList())
        .containsExactly(
            LocalTime.of(9, 30), LocalTime.of(11, 15), LocalTime.of(13, 47), LocalTime.of(14, 2));
  }

  @Test
  @DisplayName("US-009 AC-084: Rejects a daily offset outside -29..0 with a descriptive error")
  void shouldRejectDailyOffsetOutsideLookbackWindow() throws IOException {
    AuditSeedTemplate template =
        new AuditSeedTemplate(List.of(new DailyVolume(1, 0, 0, 0, 0, 0, 0)), List.of());
    AuditSeedSynthesizer synthesizer =
        new AuditSeedSynthesizer(new InMemoryAuditRepository(), Clock.fixed(NOW, ZONE));

    assertThatThrownBy(() -> synthesizer.synthesize(template, loadEntitlements()))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("daysAgo must be between -29 and 0");
  }

  @Test
  @DisplayName("US-009 AC-084: Rejects a day whose denied count exceeds its checks")
  void shouldRejectDeniedCountAboveChecks() throws IOException {
    AuditSeedTemplate template =
        new AuditSeedTemplate(List.of(new DailyVolume(-1, 0, 0, 2, 3, 0, 0)), List.of());
    AuditSeedSynthesizer synthesizer =
        new AuditSeedSynthesizer(new InMemoryAuditRepository(), Clock.fixed(NOW, ZONE));

    assertThatThrownBy(() -> synthesizer.synthesize(template, loadEntitlements()))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("invalid counts");
  }

  @Test
  @DisplayName("US-009 AC-084: Rejects a daily offset below -29 with a descriptive error")
  void shouldRejectDailyOffsetBelowLookbackWindow() throws IOException {
    AuditSeedTemplate template =
        new AuditSeedTemplate(List.of(new DailyVolume(-30, 0, 0, 0, 0, 0, 0)), List.of());
    AuditSeedSynthesizer synthesizer =
        new AuditSeedSynthesizer(new InMemoryAuditRepository(), Clock.fixed(NOW, ZONE));

    assertThatThrownBy(() -> synthesizer.synthesize(template, loadEntitlements()))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("daysAgo must be between -29 and 0");
  }

  @Test
  @DisplayName("US-009 AC-084: Rejects changes without entitlements to draw from")
  void shouldRejectChangesWithoutEntitlements() {
    AuditSeedTemplate template =
        new AuditSeedTemplate(List.of(new DailyVolume(-1, 0, 0, 0, 0, 1, 0)), List.of());
    AuditSeedSynthesizer synthesizer =
        new AuditSeedSynthesizer(new InMemoryAuditRepository(), Clock.fixed(NOW, ZONE));

    assertThatThrownBy(() -> synthesizer.synthesize(template, List.of()))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("requires entitlements");
  }

  @Test
  @DisplayName("US-009 AC-085: Rejects a canonical row with an invalid localTime")
  void shouldRejectCanonicalRowWithInvalidLocalTime() {
    AuditSeedTemplate template =
        new AuditSeedTemplate(
            List.of(),
            List.of(
                new CanonicalRow(
                    "25:99",
                    "Bank User",
                    AuditEventType.SIGN_IN,
                    "SSO",
                    "Success",
                    null,
                    null,
                    Map.of())));
    AuditSeedSynthesizer synthesizer =
        new AuditSeedSynthesizer(new InMemoryAuditRepository(), Clock.fixed(NOW, ZONE));

    assertThatThrownBy(() -> synthesizer.synthesize(template, List.of()))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("invalid localTime");
  }

  private SynthesisRun synthesize(Clock clock) throws IOException {
    InMemoryAuditRepository repository = new InMemoryAuditRepository();
    AuditSeedTemplate template =
        readResource("seed/audit-seed.json", new TypeReference<AuditSeedTemplate>() {});
    int written =
        new AuditSeedSynthesizer(repository, clock).synthesize(template, loadEntitlements());
    return new SynthesisRun(repository, written);
  }

  private List<Entitlement> loadEntitlements() throws IOException {
    return readResource("seed/entitlements.json", new TypeReference<List<Entitlement>>() {});
  }

  private <T> T readResource(String path, TypeReference<T> type) throws IOException {
    try (InputStream inputStream = new ClassPathResource(path).getInputStream()) {
      return objectMapper.readValue(inputStream, type);
    }
  }

  private static LocalDate dateOf(AuditEvent event) {
    return event.timestamp().atZone(ZONE).toLocalDate();
  }

  private static long countOfType(List<AuditEvent> events, AuditEventType type) {
    return events.stream().filter(event -> event.eventType() == type).count();
  }

  private record SynthesisRun(InMemoryAuditRepository repository, int written) {}
}
