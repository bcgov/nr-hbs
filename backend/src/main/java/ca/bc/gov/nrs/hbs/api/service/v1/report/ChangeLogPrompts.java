package ca.bc.gov.nrs.hbs.api.service.v1.report;

import java.util.Map;
import java.util.Set;

/**
 * Report prompts named like the caller's user id that are really search criteria, and
 * the Scale Return Change Log's change-date range.
 *
 * <ul>
 *   <li>{@code HBS2R962 AUDITLOG_USERID} is P961's "User ID" (who made the change) and
 *       {@code HBS2R027 RB_USER_ID} is P024's "Input User ID" (who sent the batch): legacy
 *       passed the typed value. Filling them with the caller's id printed only the
 *       caller's own changes / batches.</li>
 *   <li>{@code HBS2R962} compares {@code AUDIT_DATE} with
 *       {@code TO_DATE(x, 'yyyy-mm-dd-hh24-mi-ss')}: legacy sent the From date's start of
 *       day and the To date's end of day ({@code convertToDateFrom / convertToDateTo}). A
 *       bare date is midnight, which dropped every change made on the To date.</li>
 * </ul>
 */
final class ChangeLogPrompts {

  static final String CHANGE_LOG = "HBS2R962";
  private static final Set<String> CRITERION_USER_IDS = Set.of("HBS2R962/AUDITLOG_USERID", "HBS2R027/RB_USER_ID");
  private static final String DATE = "\\d{4}-\\d{2}-\\d{2}";

  private ChangeLogPrompts() {
  }

  /** Whether the prompt is a user id typed into the search, not the caller's. */
  static boolean isUserIdCriterion(String reportId, String prompt) {
    return CRITERION_USER_IDS.contains(reportId.toUpperCase() + "/" + prompt.toUpperCase());
  }

  static void apply(String reportId, Map<String, Object> params) {
    if (!CHANGE_LOG.equalsIgnoreCase(reportId)) {
      return;
    }
    widen(params, "AUDITLOG_CHANGEDFROMDATE", "-00-00-00");
    widen(params, "AUDITLOG_CHANGEDTODATE", "-23-59-59");
  }

  private static void widen(Map<String, Object> params, String prompt, String time) {
    if (params.get(prompt) instanceof String s && s.matches(DATE)) {
      params.put(prompt, s + time);
    }
  }
}
