package ca.bc.gov.nrs.hbs.api.service.v1.report;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The rows of the Final Bill Status Summary report ({@code HBS3R829}, P828 Print), taken
 * from the screen's own query ({@code billing.finalBillStatus.populations}) instead of the
 * report's legacy proc.
 *
 * <p>The proc can't print what the screen lists:
 * <ul>
 *   <li>it reads the caller's {@code HBS_USER} type first and fails with ORA-01403 when
 *       there is no row (and builds no query for an SPC user);</li>
 *   <li>for a ministry user it outer-joins the populations to the caller's
 *       {@code HBS_USER_DIST_DATA_DOMAIN} districts, then keeps only the joined ones, so
 *       "All Populations" printed only the populations of the user's own districts.</li>
 * </ul>
 * The query applies the same criteria, client fence and capability as the search, so the
 * printout lists exactly the populations on the screen. The fields keep the proc's names
 * and text formats ({@code TO_CHAR(..., 'YYYY-Mon-DD')}).
 */
final class FinalBillStatusRows {

  static final String REPORT = "HBS3R829";
  static final String QUERY = "billing.finalBillStatus.populations";

  /** Report prompt → screen criterion. */
  private static final Map<String, String> CRITERIA = new LinkedHashMap<>();

  static {
    CRITERIA.put("FB_SAMPLING_YEAR", "samplingYear");
    CRITERIA.put("FB_RADIO_SELECTED", "districtScope");
    CRITERIA.put("FB_ORG_UNIT_NO", "orgUnit");
    CRITERIA.put("FB_POPULATION_NMBR", "population");
    CRITERIA.put("FB_CLIENT_NUMBER", "clientNumber");
    CRITERIA.put("FB_CLIENT_LOCN_CODE", "clientLocnCode");
    CRITERIA.put("FB_EXPIRING_BEFORE", "expiringBefore");
    CRITERIA.put("FB_BILLS_COMPLETED_FLAG", "suppressCompleted");
    CRITERIA.put("FB_YEAR_IN_PROGRESS_FLAG", "suppressInProgress");
    CRITERIA.put("FB_NO_ELIGIBLE_BILLS_FLAG", "suppressNoEligible");
  }

  private static final DateTimeFormatter MON_DATE = DateTimeFormatter.ofPattern("yyyy-MMM-dd", Locale.US);
  private static final List<String> COUNTS =
      List.of("TOTAL", "ISSUED", "READY", "HELD", "ERROR", "CANCELLED", "DELETED", "OTHER");

  private FinalBillStatusRows() {
  }

  /** The population list (P828); the stratum list ({@code FB_STRATUM_FLAG} = Y) still runs the proc. */
  static boolean applies(String reportId, Map<String, String> prompts) {
    return REPORT.equalsIgnoreCase(reportId)
        && (prompts == null || !"Y".equalsIgnoreCase(prompts.get("FB_STRATUM_FLAG")));
  }

  /** The search criteria for the prompts the screen sent (as typed, before any reformatting). */
  static Map<String, String> criteria(Map<String, String> prompts) {
    Map<String, String> out = new HashMap<>();
    Map<String, String> in = prompts == null ? Map.of() : prompts;
    CRITERIA.forEach((prompt, criterion) -> {
      String v = in.get(prompt);
      if (v != null && !v.isBlank()) {
        out.put(criterion, v.trim());
      }
    });
    return out;
  }

  /** One search row as the report's fields. */
  static Map<String, Object> fields(Map<String, Object> row) {
    Map<String, Object> f = new HashMap<>();
    f.put("POPULATION_NUMBER", text(row.get("populationNumber")));
    f.put("STRATUM_NUMBER", text(row.get("stratumNumber")));
    f.put("EXPIRY_DATE", monDate(row.get("popExpiry")));
    f.put("ELIGIBLE_PSYM", number(row.get("eligiblePsym")));
    f.put("LAST_GEN_DATE", monDate(row.get("lastGenDate")));
    for (String c : COUNTS) {
      f.put(c, number(row.get(c.toLowerCase())));
    }
    f.put("STAR", text(row.get("eligiblePsymFlag")));
    return f;
  }

  private static String text(Object v) {
    return v == null ? null : v.toString();
  }

  private static BigDecimal number(Object v) {
    if (v == null) {
      return null;
    }
    return v instanceof BigDecimal b ? b : new BigDecimal(v.toString());
  }

  private static String monDate(Object v) {
    if (v == null) {
      return null;
    }
    String s = v.toString();
    return s.length() >= 10 && s.matches("\\d{4}-\\d{2}-\\d{2}.*")
        ? LocalDate.parse(s.substring(0, 10)).format(MON_DATE) : s;
  }
}
