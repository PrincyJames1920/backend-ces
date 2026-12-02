package com.bank.ces.entitlements.infrastructure.seed;

import com.bank.ces.entitlements.domain.model.AuditEvent;
import com.bank.ces.entitlements.domain.model.AuditEventType;
import com.bank.ces.entitlements.domain.model.Entitlement;
import com.bank.ces.entitlements.domain.repository.AuditRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Expands the {@code audit-seed.json} template into deterministic audit history relative to the
 * injected {@link Clock}. A fixed pseudo-random seed keeps generated volumes and rows identical on
 * every launch, while the day offsets keep the 30-day window current.
 */
@Component
public class AuditSeedSynthesizer {

  private static final long PRNG_SEED = 42L;
  private static final int MAX_LOOKBACK_DAYS = 29;
  private static final int SECONDS_PER_DAY = 86_400;
  private static final String BANK_USER = "Bank User";
  private static final String ADMIN = "Admin";
  private static final String SOFTPRO = "SoftPro";
  private static final String ALLOWED_CODE = "ALLOWED";
  private static final String PER_TXN_CODE = "EXCEEDS_PER_TXN_LIMIT";
  private static final String ALLOWED_REASON = "Eligible · within per-txn and daily limits";
  private static final String PAYMENT_TYPE = "RTP";

  private final AuditRepository auditRepository;
  private final Clock clock;

  /**
   * Constructs the synthesizer.
   *
   * @param auditRepository append-only audit repository receiving the generated events
   * @param clock injected time provider defining "today" and the local time zone
   */
  public AuditSeedSynthesizer(AuditRepository auditRepository, Clock clock) {
    this.auditRepository = auditRepository;
    this.clock = clock;
  }

  /**
   * Validates the template and writes its daily volumes followed by the canonical rows.
   *
   * @param template parsed audit seed template
   * @param entitlements loaded entitlements used as the account pool for synthetic checks and
   *     changes
   * @return number of audit events written
   * @throws IllegalStateException if the template is malformed
   */
  public int synthesize(AuditSeedTemplate template, List<Entitlement> entitlements) {
    validate(template, entitlements);
    Random random = new Random(PRNG_SEED);
    LocalDate today = LocalDate.now(clock);
    ZoneId zone = clock.getZone();
    int written = 0;

    for (DailyVolume day : template.dailyVolume()) {
      LocalDate date = today.plusDays(day.daysAgo());
      for (AuditEvent event : synthesizeDay(day, date, entitlements, random, zone)) {
        auditRepository.save(event);
        written++;
      }
    }
    for (CanonicalRow row : template.canonicalRows()) {
      auditRepository.save(canonicalEvent(row, today, zone, random));
      written++;
    }
    return written;
  }

  private List<AuditEvent> synthesizeDay(
      DailyVolume day, LocalDate date, List<Entitlement> entitlements, Random random, ZoneId zone) {
    Instant dayStart = date.atStartOfDay(zone).toInstant();
    List<AuditEvent> events = new ArrayList<>();

    for (int i = 0; i < day.signIns(); i++) {
      boolean admin = random.nextBoolean();
      events.add(signInEvent(timeWithin(dayStart, random), admin, random));
    }
    for (int i = 0; i < day.signOuts(); i++) {
      String actor = random.nextBoolean() ? ADMIN : BANK_USER;
      events.add(signOutEvent(timeWithin(dayStart, random), actor, random));
    }
    for (int i = 0; i < day.checks(); i++) {
      Entitlement entitlement = entitlements.get(random.nextInt(entitlements.size()));
      events.add(checkEvent(timeWithin(dayStart, random), entitlement, i < day.denied(), random));
    }
    for (int i = 0; i < day.creates(); i++) {
      events.add(entitlementChangeEvent(AuditEventType.CREATE, dayStart, entitlements, random));
    }
    for (int i = 0; i < day.edits(); i++) {
      events.add(entitlementChangeEvent(AuditEventType.EDIT, dayStart, entitlements, random));
    }

    events.sort(Comparator.comparing(AuditEvent::timestamp));
    return events;
  }

  private AuditEvent signInEvent(Instant timestamp, boolean admin, Random random) {
    return new AuditEvent(
        uuid(random),
        uuid(random),
        timestamp,
        admin ? ADMIN : BANK_USER,
        AuditEventType.SIGN_IN,
        admin ? "ADMIN" : "SSO",
        "Success",
        null,
        null,
        Map.of());
  }

  private AuditEvent signOutEvent(Instant timestamp, String actor, Random random) {
    return new AuditEvent(
        uuid(random),
        uuid(random),
        timestamp,
        actor,
        AuditEventType.SIGN_OUT,
        null,
        "Success",
        null,
        null,
        Map.of());
  }

  private AuditEvent checkEvent(
      Instant timestamp, Entitlement entitlement, boolean denied, Random random) {
    BigDecimal perTxnLimit = entitlement.perTxnLimit();
    int wholeLimit = Math.max(1, perTxnLimit.intValue());
    String actor =
        SOFTPRO.equalsIgnoreCase(entitlement.client())
            ? SOFTPRO
            : (random.nextBoolean() ? BANK_USER : ADMIN);
    BigDecimal amount =
        denied
            ? BigDecimal.valueOf(wholeLimit + 1L + random.nextInt(wholeLimit))
            : BigDecimal.valueOf(1L + random.nextInt(wholeLimit));
    String reasonCode = denied ? PER_TXN_CODE : ALLOWED_CODE;
    String reason =
        denied
            ? "Exceeds per-transaction limit ($" + formatDollars(perTxnLimit) + ")"
            : ALLOWED_REASON;

    return new AuditEvent(
        uuid(random),
        uuid(random),
        timestamp,
        actor,
        AuditEventType.CHECK,
        null,
        denied ? "Denied" : "Allowed",
        entitlement.client(),
        entitlement.accountNumber(),
        Map.of(
            "operatorUsername", actor,
            "channel", entitlement.channel(),
            "paymentType", PAYMENT_TYPE,
            "amount", amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString(),
            "decision", denied ? "DENIED" : "ALLOWED",
            "reasonCode", reasonCode,
            "reason", reason));
  }

  private AuditEvent entitlementChangeEvent(
      AuditEventType type, Instant dayStart, List<Entitlement> entitlements, Random random) {
    Instant timestamp = timeWithin(dayStart, random);
    Entitlement entitlement = entitlements.get(random.nextInt(entitlements.size()));
    String actor = random.nextBoolean() ? BANK_USER : ADMIN;
    return new AuditEvent(
        uuid(random),
        uuid(random),
        timestamp,
        actor,
        type,
        null,
        "Saved",
        entitlement.client(),
        entitlement.accountNumber(),
        Map.of("entitlementId", entitlement.id()));
  }

  private AuditEvent canonicalEvent(CanonicalRow row, LocalDate today, ZoneId zone, Random random) {
    Instant timestamp = today.atTime(LocalTime.parse(row.localTime())).atZone(zone).toInstant();
    return new AuditEvent(
        uuid(random),
        uuid(random),
        timestamp,
        row.actor(),
        row.eventType(),
        row.method(),
        row.result(),
        row.clientId(),
        row.accountNumber(),
        row.details());
  }

  private static Instant timeWithin(Instant dayStart, Random random) {
    return dayStart.plusSeconds(random.nextInt(SECONDS_PER_DAY));
  }

  private static String uuid(Random random) {
    return new UUID(random.nextLong(), random.nextLong()).toString();
  }

  private static String formatDollars(BigDecimal amount) {
    BigDecimal normalized = amount.stripTrailingZeros();
    if (normalized.scale() > 0) {
      return String.format(Locale.US, "%,.2f", amount);
    }
    return String.format(Locale.US, "%,d", normalized.longValueExact());
  }

  private static void validate(AuditSeedTemplate template, List<Entitlement> entitlements) {
    if (template == null || template.dailyVolume() == null || template.canonicalRows() == null) {
      throw new IllegalStateException(
          "Seed file audit-seed.json must define dailyVolume and canonicalRows");
    }
    for (DailyVolume day : template.dailyVolume()) {
      if (day.daysAgo() < -MAX_LOOKBACK_DAYS || day.daysAgo() > 0) {
        throw new IllegalStateException(
            "Seed file audit-seed.json daysAgo must be between -"
                + MAX_LOOKBACK_DAYS
                + " and 0, found "
                + day.daysAgo());
      }
      if (day.signIns() < 0
          || day.signOuts() < 0
          || day.checks() < 0
          || day.denied() < 0
          || day.creates() < 0
          || day.edits() < 0
          || day.denied() > day.checks()) {
        throw new IllegalStateException(
            "Seed file audit-seed.json day " + day.daysAgo() + " has invalid counts");
      }
      if ((day.checks() > 0 || day.creates() > 0 || day.edits() > 0)
          && (entitlements == null || entitlements.isEmpty())) {
        throw new IllegalStateException(
            "Seed file audit-seed.json requires entitlements to synthesize checks and changes");
      }
    }
    for (CanonicalRow row : template.canonicalRows()) {
      if (row.eventType() == null || row.actor() == null || row.localTime() == null) {
        throw new IllegalStateException(
            "Seed file audit-seed.json canonical rows require eventType, actor and localTime");
      }
      try {
        LocalTime.parse(row.localTime());
      } catch (DateTimeException ex) {
        throw new IllegalStateException(
            "Seed file audit-seed.json has invalid localTime '" + row.localTime() + "'", ex);
      }
    }
  }

  /**
   * Root of {@code audit-seed.json}: daily volume offsets and the canonical "today" rows.
   *
   * @param dailyVolume per-day volumes keyed by days-ago offset
   * @param canonicalRows fixed rows placed on today's local date
   */
  public record AuditSeedTemplate(
      List<DailyVolume> dailyVolume, List<CanonicalRow> canonicalRows) {}

  /**
   * Synthetic volume for one day.
   *
   * @param daysAgo offset from today, from -29 to 0
   * @param signIns number of sign-in events
   * @param signOuts number of sign-out events
   * @param checks number of check events
   * @param denied how many of the checks are denied
   * @param creates number of entitlement create events
   * @param edits number of entitlement edit events
   */
  public record DailyVolume(
      int daysAgo, int signIns, int signOuts, int checks, int denied, int creates, int edits) {}

  /**
   * Fixed audit row placed at a local time on today's date.
   *
   * @param localTime local time of day in HH:mm
   * @param actor acting user or client system user
   * @param eventType audit event category
   * @param method authentication method for sign-in rows, otherwise null
   * @param result outcome string
   * @param clientId associated client, or null
   * @param accountNumber associated account, or null
   * @param details structured context map
   */
  public record CanonicalRow(
      String localTime,
      String actor,
      AuditEventType eventType,
      String method,
      String result,
      String clientId,
      String accountNumber,
      Map<String, Object> details) {}
}
