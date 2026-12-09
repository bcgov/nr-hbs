package ca.bc.gov.nrs.hbs.api.service.v1.report;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import net.sf.jasperreports.engine.JRParameter;
import org.junit.jupiter.api.Test;

/**
 * Legacy printed one WebADE job number (REPORT_JOB_NUMBER_SEQ) as every report's "Request No:",
 * whatever its prompt was called, and ran the header's date / time in Pacific time.
 */
class HbsReportServiceJobNumberTest {

  private final HbsReportService service = new HbsReportService(null, null, System.getProperty("java.io.tmpdir"));

  @Test
  void everyLegacyJobPromptGetsTheJobNumber() {
    List<String> names = List.of("RB_JOBNO", "RB_JOB_NO", "WSAGED_JOB", "PARAM_JOBNUM", "PARAMJOBNO", "PJOBNO");
    var def = new HbsReportDefinition("HBS2R412", "t", "HBS2R412", names, List.of());
    Map<String, Object> params = service.buildParameters(def, Map.of("WSAGED_JOB", "0"), "433535", g -> List.of());
    names.forEach(n -> assertThat(params).as(n).containsEntry(n, "433535"));
  }

  @Test
  void reportsRunInPacificTimeWithLegacyMonthNames() {
    var def = new HbsReportDefinition("HBS2R027", "t", "HBS2R027", List.of("RB_JOBNO"), List.of());
    Map<String, Object> params = service.buildParameters(def, Map.of(), "1", g -> List.of());
    assertThat(params.get(JRParameter.REPORT_TIME_ZONE)).isEqualTo(TimeZone.getTimeZone("America/Vancouver"));
    assertThat(params.get(JRParameter.REPORT_LOCALE)).isEqualTo(Locale.US);
  }

  @Test
  void aFileTypeGroupIsSentAsItsCodes() {
    var def = new HbsReportDefinition("HBS3R431", "t", "HBS3R431",
        List.of("INVSMRY_FILETYPE1", "INVSMRY_FILETYPE2", "INVSMRY_FILETYPE3"), List.of());
    Map<String, Object> params = service.buildParameters(def, Map.of("INVSMRY_FILETYPE1", "REV_FOREST_LIC_ST"), "1",
        g -> g.equals("REV_FOREST_LIC_ST") ? List.of("A01", "A25", "A41") : List.of());
    // quoteLists then quotes the codes for the proc's IN (...).
    assertThat(params).containsEntry("INVSMRY_FILETYPE1", "'A01','A25','A41'");
  }
}
