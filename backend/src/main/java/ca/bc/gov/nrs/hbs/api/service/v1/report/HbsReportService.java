package ca.bc.gov.nrs.hbs.api.service.v1.report;

import ca.bc.gov.nrs.hbs.api.exception.ReportGenerationException;
import ca.bc.gov.nrs.hbs.api.exception.ReportNotFoundException;
import ca.bc.gov.nrs.hbs.api.struct.v1.report.HbsReportFormat;
import ca.bc.gov.nrs.hbs.api.struct.v1.report.HbsReportRequestDto;
import ca.bc.gov.nrs.hbs.api.query.FileTypeGroups;
import ca.bc.gov.nrs.hbs.api.util.RequestUtil;
import ca.bc.gov.nrs.hbs.api.workflow.Audit;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Locale;
import java.util.ArrayList;
import java.util.TimeZone;
import java.util.function.Function;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import javax.sql.DataSource;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JRParameter;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperExportManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.data.JRMapCollectionDataSource;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.export.JRCsvExporter;
import net.sf.jasperreports.engine.util.JRSaver;
import net.sf.jasperreports.export.SimpleExporterInput;
import net.sf.jasperreports.export.SimpleWriterExporterOutput;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

/**
 * In-process JasperReports engine for the 79 legacy HBS report units —
 * the replacement for the shared NRS JasperReports Server (JCRS) and, before
 * it, Crystal Enterprise. Same strategy as nr-fsp-new's FspReportService
 * (compile once, fill against the live Oracle datasource, export PDF/CSV),
 * extended for HBS's subreports:
 *
 * <ul>
 *   <li>The JCRS JRXMLs resolve subreports and logos through
 *       {@code $P{SUBREPORT_DIR} + name + $P{SUBREPORT_EXT}}. On first use of a
 *       report we compile the main + every subreport into a per-report
 *       directory under {@code hbs.reports.work-dir} (an emptyDir in
 *       OpenShift), copy the logos alongside, and pass that directory as
 *       {@code SUBREPORT_DIR} with {@code SUBREPORT_EXT=.jasper}.</li>
 *   <li>Prompts that encode the caller's identity are overwritten from the
 *       JWT, never trusted from the request: {@code *_USERTYPE}
 *       (MOF/CLI/SPC), {@code *_USERCLILOC} (client number for industry
 *       users), {@code *_JOBNO}, {@code *_SELECTCOUNT}.</li>
 * </ul>
 */
@Service
public class HbsReportService {

  private static final Logger LOG = LoggerFactory.getLogger(HbsReportService.class);
  private static final String ROOT = "reports/hbs/";
  /**
   * JCRS repository subreports shared by many reports (78 use {@code HBS_HEADER}),
   * vendored once under {@code _shared/} and staged beside every report.
   */
  private static final List<String> SHARED_SUBREPORTS = List.of("HBS_HEADER");
  private static final List<String> IMAGES =
      List.of("hbs_logo", "hbs_logo1.jpg", "hbs_logo2.jpg", "hbs_logo3.jpg");
  /** Legacy reports capped the rows a prompt-driven run could return. */
  private static final String DEFAULT_SELECT_COUNT = "5000";
  /**
   * Several legacy report procs build dynamic SQL by concatenating prompt
   * values (only some use HBS_GET_QUOTE_SAFE). Prompt values are therefore
   * restricted to the characters the legacy screens could produce — no
   * quotes, semicolons or comment markers.
   */
  private static final java.util.regex.Pattern SAFE_PROMPT =
      java.util.regex.Pattern.compile("[A-Za-z0-9 _.,/:%*()&#+-]{0,200}");
  private static final java.util.regex.Pattern USER_ID =
      java.util.regex.Pattern.compile("(([A-Z0-9]{1,20}\\\\)?[A-Z0-9._-]{1,60})?");
  /** Reports whose procs parse dates as 'YYYY-Mon-DD' instead of ISO (HBS3R829: FB_EXPIRING_BEFORE). */
  private static final java.util.Set<String> MON_DATE_REPORTS =
      java.util.Set.of("HBS3R972", "HBS3R973", "HBS3R974", "HBS3R979", "HBS3R829");
  private static final java.time.format.DateTimeFormatter MON_DATE =
      java.time.format.DateTimeFormatter.ofPattern("yyyy-MMM-dd", java.util.Locale.CANADA);

  private final DataSource dataSource;
  private final ObjectMapper objectMapper;
  private final Path workDir;
  /** Feeds reports whose rows come from a screen query rather than their proc ({@link FinalBillStatusRows}). */
  @org.springframework.beans.factory.annotation.Autowired(required = false)
  private ca.bc.gov.nrs.hbs.api.query.QueryService queryService;
  private final Map<String, HbsReportDefinition> catalog = new LinkedHashMap<>();
  private final ConcurrentHashMap<String, JasperReport> compiledCache = new ConcurrentHashMap<>();

  public HbsReportService(DataSource dataSource, ObjectMapper objectMapper,
      @Value("${hbs.reports.work-dir:${java.io.tmpdir}/hbs-reports}") String workDir) {
    this.dataSource = dataSource;
    this.objectMapper = objectMapper;
    this.workDir = Path.of(workDir);
  }

  @PostConstruct
  void loadCatalog() throws IOException {
    try (InputStream in = new ClassPathResource(ROOT + "catalog.json").getInputStream()) {
      List<HbsReportDefinition> defs = objectMapper.readValue(in, new TypeReference<>() {});
      defs.forEach(d -> catalog.put(d.id().toUpperCase(), d));
    }
    LOG.info("Loaded {} HBS report definitions", catalog.size());
  }

  /** All report definitions, in catalog order. */
  public List<HbsReportDefinition> listReports() {
    return List.copyOf(catalog.values());
  }

  public HbsReportDefinition definition(String reportId) {
    return Optional.ofNullable(reportId)
        .map(id -> catalog.get(id.toUpperCase()))
        .orElseThrow(() -> new ReportNotFoundException(reportId));
  }

  public HbsReportResult generateReport(String reportId, HbsReportRequestDto request) {
    HbsReportDefinition def = definition(reportId);
    HbsReportFormat format = HbsReportFormat.fromNullable(request.format());
    JasperReport jasperReport = compiledCache.computeIfAbsent(def.id(), id -> compile(def));
    // One legacy report job number (WebADE getNextJobNumber → REPORT_JOB_NUMBER_SEQ) for the
    // report's "Request No:" and its HBS_REPORT_LOG entry.
    String jobNumber = nextJobNumber();
    NamedParameterJdbcTemplate jdbc = new NamedParameterJdbcTemplate(dataSource);
    Map<String, Object> params = buildParameters(def, request.parameters(), jobNumber,
        group -> FileTypeGroups.codes(jdbc, group));
    coerce(jasperReport, params);

    try (Connection connection = dataSource.getConnection()) {
      JasperPrint print;
      if (FinalBillStatusRows.applies(def.id(), request.parameters()) && queryService != null) {
        List<Map<String, ?>> rows = new ArrayList<>();
        queryService.list(FinalBillStatusRows.QUERY, FinalBillStatusRows.criteria(request.parameters()))
            .forEach(r -> rows.add(FinalBillStatusRows.fields(r)));
        params.put(JRParameter.REPORT_CONNECTION, connection);
        print = JasperFillManager.fillReport(jasperReport, params, new JRMapCollectionDataSource(rows));
      } else {
        print = JasperFillManager.fillReport(jasperReport, params, connection);
      }
      byte[] body = switch (format) {
        case PDF -> JasperExportManager.exportReportToPdf(print);
        case CSV -> exportToCsv(print);
      };
      if (body == null || body.length == 0) {
        throw new ReportGenerationException("Empty " + format.name() + " produced for report " + reportId);
      }
      return new HbsReportResult(body, def.filename(format.getExtension()), format.getMediaType(), jobNumber);
    } catch (JRException ex) {
      LOG.error("Jasper fill/export failed for [{}]", reportId, ex);
      throw new ReportGenerationException("Failed to generate report " + reportId, ex);
    } catch (SQLException ex) {
      LOG.error("Database connection failed for report [{}]", reportId, ex);
      throw new ReportGenerationException("Database unavailable for report " + reportId, ex);
    }
  }

  /** The next legacy report job number: a plain sequence integer, as legacy printed it. */
  private String nextJobNumber() {
    try {
      Long n = new JdbcTemplate(dataSource).queryForObject("SELECT report_job_number_seq.NEXTVAL FROM dual", Long.class);
      return String.valueOf(n);
    } catch (RuntimeException ex) {
      // Never fail a report over its request number.
      LOG.warn("REPORT_JOB_NUMBER_SEQ unavailable, using a time-based request number: {}", ex.getMessage());
      return Long.toString(System.currentTimeMillis());
    }
  }

  /**
   * A report's job-number prompt. Legacy passed the job number to every one of these names
   * (ReportingFactory2, P401Action, P403Action), not only those ending in _JOBNO.
   */
  static boolean isJobNumber(String upper) {
    return upper.endsWith("_JOBNO") || upper.endsWith("_JOB_NO") || upper.endsWith("_JOBNUM")
        || upper.endsWith("_JOB") || upper.equals("PARAMJOBNO") || upper.equals("PJOBNO");
  }

  /** A file-type prompt (INVSMRY_FILETYPE1, RB_FILE_TYPE1 …): a legacy group expands to its codes. */
  private static boolean isFileType(String upper) {
    return upper.contains("FILETYPE") || upper.contains("FILE_TYPE");
  }

  Map<String, Object> buildParameters(HbsReportDefinition def, Map<String, String> supplied, String jobNumber,
      Function<String, List<String>> fileTypeCodes) {
    Map<String, Object> params = new HashMap<>();
    Map<String, String> in = supplied == null ? Map.of() : supplied;
    for (String name : def.parameters()) {
      String upper = name.toUpperCase();
      if (upper.endsWith("_USERTYPE") || upper.endsWith("_USERTYPECD")) {
        params.put(name, RequestUtil.getLegacyUserType());
      } else if (upper.endsWith("_USERCLILOC")) {
        params.put(name, RequestUtil.isMinistryUser() ? "" : RequestUtil.getCurrentClientNumber());
      } else if (ChangeLogPrompts.isUserIdCriterion(def.id(), name)) {
        params.put(name, userIdCriterion(name, in.getOrDefault(name, "")));
      } else if (upper.endsWith("_USERID") || upper.endsWith("_USER_ID") || upper.equals("USERID")) {
        // Several procs (anomalies, late submissions, final bills) only apply
        // their client / data-domain restriction when a user id is passed.
        params.put(name, RequestUtil.getCurrentAuditUserId().toUpperCase());
      } else if (isJobNumber(upper)) {
        params.put(name, jobNumber);
      } else if (upper.endsWith("_SELECTCOUNT")) {
        params.put(name, in.getOrDefault(name, DEFAULT_SELECT_COUNT));
      } else {
        String value = safePrompt(def, name, in.getOrDefault(name, ""));
        params.put(name, isFileType(upper) && FileTypeGroups.isGroup(value)
            ? String.join(",", fileTypeCodes.apply(value)) : value);
      }
    }
    HarvestHistoryPrompts.apply(def.id(), params, Map.of(HarvestHistoryPrompts.LICENCES,
        safePrompt(def, HarvestHistoryPrompts.LICENCES, in.getOrDefault(HarvestHistoryPrompts.LICENCES, ""))));
    StatementTransmissionPrompts.apply(def.id(), params, in.get(StatementTransmissionPrompts.RECENT));
    ChangeLogPrompts.apply(def.id(), params);
    Map<String, String> prompts = new HashMap<>();
    params.forEach((k, v) -> prompts.put(k, v instanceof String str ? str : null));
    ReportPromptRules.check(def.id(), prompts);
    ReportPromptRules.quoteLists(def.id(), params);
    Path dir = workDir.resolve(def.id());
    params.put("SUBREPORT_DIR", dir.toAbsolutePath() + "/");
    // Run date / time print in Pacific time whatever the container's TZ, with legacy's
    // English month abbreviations ("2026-Dec-08", not en-CA "Dec.").
    params.put(JRParameter.REPORT_TIME_ZONE, TimeZone.getTimeZone(Audit.ZONE));
    params.put(JRParameter.REPORT_LOCALE, Locale.US);
    params.put("SUBREPORT_EXT", ".jasper");
    return params;
  }

  /**
   * Prompts arrive as text; a few reports declare numeric ones (HBS2R411/412
   * {@code Avg_Rate_*} are {@code Double}), which Jasper would otherwise fail to
   * cast while filling. Blank becomes null.
   */
  static void coerce(JasperReport report, Map<String, Object> params) {
    for (net.sf.jasperreports.engine.JRParameter p : report.getParameters()) {
      if (p.isSystemDefined() || !(params.get(p.getName()) instanceof String text)) {
        continue;
      }
      Class<?> type = p.getValueClass();
      if (!Number.class.isAssignableFrom(type)) {
        continue;
      }
      String value = text.trim();
      try {
        params.put(p.getName(), value.isEmpty() ? null
            : type == Double.class ? Double.valueOf(value)
            : type == Integer.class ? Integer.valueOf(value)
            : type == Long.class ? Long.valueOf(value)
            : new java.math.BigDecimal(value));
      } catch (NumberFormatException ex) {
        throw new IllegalArgumentException("Report prompt '" + p.getName() + "' must be a number", ex);
      }
    }
  }

  /** A typed user id ({@code IDIR\JSMITH}): the one prompt that may hold a backslash. */
  static String userIdCriterion(String name, String raw) {
    String value = raw == null ? "" : raw.trim().toUpperCase();
    if (!USER_ID.matcher(value).matches()) {
      throw new IllegalArgumentException("Report prompt '" + name + "' is not a user id such as IDIR\\JSMITH");
    }
    return value;
  }

  static String safePrompt(HbsReportDefinition def, String name, String raw) {
    String value = raw == null ? "" : raw.trim();
    if (value.contains("--") || !SAFE_PROMPT.matcher(value).matches()) {
      throw new IllegalArgumentException("Report prompt '" + name + "' contains characters that aren't allowed");
    }
    if (MON_DATE_REPORTS.contains(def.id().toUpperCase()) && value.matches("\\d{4}-\\d{2}-\\d{2}")) {
      return java.time.LocalDate.parse(value).format(MON_DATE);
    }
    return value;
  }

  private JasperReport compile(HbsReportDefinition def) {
    String folder = ROOT + def.id() + "/";
    ClassPathResource main = new ClassPathResource(folder + def.id() + ".jrxml");
    if (!main.exists()) {
      throw new ReportNotFoundException(def.id());
    }
    try {
      Path dir = Files.createDirectories(workDir.resolve(def.id()));
      for (String sub : def.subreports()) {
        try (InputStream in = new ClassPathResource(folder + sub + ".jrxml").getInputStream()) {
          JRSaver.saveObject(JasperCompileManager.compileReport(in), dir.resolve(sub + ".jasper").toFile());
        }
      }
      for (String shared : SHARED_SUBREPORTS) {
        try (InputStream in = new ClassPathResource(ROOT + "_shared/" + shared + ".jrxml").getInputStream()) {
          JRSaver.saveObject(JasperCompileManager.compileReport(in), dir.resolve(shared + ".jasper").toFile());
        }
      }
      for (String image : IMAGES) {
        try (InputStream in = new ClassPathResource(ROOT + "_images/" + image).getInputStream()) {
          Files.copy(in, dir.resolve(image), StandardCopyOption.REPLACE_EXISTING);
        }
      }
      try (InputStream in = main.getInputStream()) {
        JasperReport compiled = JasperCompileManager.compileReport(in);
        LOG.info("Compiled report [{}] with {} subreport(s)", def.id(), def.subreports().size());
        return compiled;
      }
    } catch (IOException ex) {
      throw new ReportGenerationException("Failed to stage report " + def.id(), ex);
    } catch (JRException ex) {
      LOG.error("Failed to compile JRXML for [{}]", def.id(), ex);
      throw new ReportGenerationException("Failed to compile report " + def.id(), ex);
    }
  }

  private byte[] exportToCsv(JasperPrint print) throws JRException {
    StringWriter writer = new StringWriter();
    JRCsvExporter exporter = new JRCsvExporter();
    exporter.setExporterInput(new SimpleExporterInput(print));
    exporter.setExporterOutput(new SimpleWriterExporterOutput(writer));
    exporter.exportReport();
    return writer.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
  }
}
