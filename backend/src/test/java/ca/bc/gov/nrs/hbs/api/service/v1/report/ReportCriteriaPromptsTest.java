package ca.bc.gov.nrs.hbs.api.service.v1.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ReportCriteriaPromptsTest {

  @Test
  void changeLogAndBatchUserIdsAreTheTypedCriterion() {
    assertThat(ChangeLogPrompts.isUserIdCriterion("HBS2R962", "AUDITLOG_USERID")).isTrue();
    assertThat(ChangeLogPrompts.isUserIdCriterion("hbs2r027", "RB_USER_ID")).isTrue();
    assertThat(ChangeLogPrompts.isUserIdCriterion("HBS2R912", "RB_USER_ID")).isFalse();
    assertThat(ChangeLogPrompts.isUserIdCriterion("HBS3R829", "FB_USERID")).isFalse();
  }

  @Test
  void typedUserIdsAllowOneDomainBackslashOnly() {
    assertThat(HbsReportService.userIdCriterion("X", " idir\\jsmith ")).isEqualTo("IDIR\\JSMITH");
    assertThat(HbsReportService.userIdCriterion("X", "")).isEmpty();
    assertThat(HbsReportService.userIdCriterion("X", "HBSBATCH")).isEqualTo("HBSBATCH");
    assertThatThrownBy(() -> HbsReportService.userIdCriterion("X", "IDIR\\X' OR '1'='1"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> HbsReportService.userIdCriterion("X", "A\\B\\C"))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void changeLogDatesCoverWholeDays() {
    Map<String, Object> p = new HashMap<>(Map.of(
        "AUDITLOG_CHANGEDFROMDATE", "2026-11-01", "AUDITLOG_CHANGEDTODATE", "2026-12-08"));
    ChangeLogPrompts.apply("HBS2R962", p);
    assertThat(p).containsEntry("AUDITLOG_CHANGEDFROMDATE", "2026-11-01-00-00-00")
        .containsEntry("AUDITLOG_CHANGEDTODATE", "2026-12-08-23-59-59");
    Map<String, Object> other = new HashMap<>(Map.of("AUDITLOG_CHANGEDTODATE", "2026-12-08"));
    ChangeLogPrompts.apply("HBS3R453", other);
    assertThat(other).containsEntry("AUDITLOG_CHANGEDTODATE", "2026-12-08");
  }

  @Test
  void finalBillStatusUsesTheScreenCriteriaAndProcFieldFormats() {
    assertThat(FinalBillStatusRows.applies("HBS3R829", Map.of("FB_STRATUM_FLAG", "N"))).isTrue();
    assertThat(FinalBillStatusRows.applies("HBS3R829", Map.of("FB_STRATUM_FLAG", "Y"))).isFalse();
    assertThat(FinalBillStatusRows.criteria(Map.of("FB_SAMPLING_YEAR", "2025", "FB_RADIO_SELECTED", "ALL",
        "FB_ORG_UNIT_NO", "", "FB_EXPIRING_BEFORE", "2026-01-01", "FB_NO_ELIGIBLE_BILLS_FLAG", "Y",
        "FB_USERID", "IDIR\\X")))
        .containsOnly(Map.entry("samplingYear", "2025"), Map.entry("districtScope", "ALL"),
            Map.entry("expiringBefore", "2026-01-01"), Map.entry("suppressNoEligible", "Y"));
    Map<String, Object> row = new HashMap<>();
    row.put("populationNumber", "1096");
    row.put("popExpiry", "2025-12-31");
    row.put("eligiblePsym", new BigDecimal("2"));
    row.put("total", 1);
    row.put("eligiblePsymFlag", "*");
    assertThat(FinalBillStatusRows.fields(row))
        .containsEntry("POPULATION_NUMBER", "1096")
        .containsEntry("EXPIRY_DATE", "2025-Dec-31")
        .containsEntry("ELIGIBLE_PSYM", new BigDecimal("2"))
        .containsEntry("TOTAL", new BigDecimal("1"))
        .containsEntry("STAR", "*")
        .containsEntry("LAST_GEN_DATE", null);
  }
}
