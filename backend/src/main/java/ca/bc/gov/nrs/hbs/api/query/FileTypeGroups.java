package ca.bc.gov.nrs.hbs.api.query;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/**
 * The legacy File Type choices (OpqConstants.HBS_FILE_TYPE_GROUPS, FileTypeTag): named groups
 * of FILE_TYPE_CODEs, not single codes; users asked for the codes to go (June 2004). A group
 * expands as OpqHelper.getFileTypesInGroup did:
 * <ul>
 *   <li>REV_*_ST — the code subset of that name (ExternalSubsetCodeBean.ejbFindByCodeTable);</li>
 *   <li>MAJOR_TENURE_FILE_TYPE_CODE — the MAJOR_TENURE_FILE_TYPE_CODE table;</li>
 *   <li>REV_CROWN_ST / NON_BCTS_CROWN_TEN — every file type except the federal and private
 *       subsets (and BC Timber Sales for the latter) (CodeReaderBean).</li>
 * </ul>
 */
public final class FileTypeGroups {

  /** Value → label, in the legacy list order. Blank is "All Land". */
  public static final Map<String, String> GROUPS = new LinkedHashMap<>();

  static {
    GROUPS.put("REV_CROWN_ST", "Crown Land");
    GROUPS.put("MAJOR_TENURE_FILE_TYPE_CODE", "Major Tenures");
    GROUPS.put("NON_BCTS_CROWN_TEN", "Non-BCTS Crown Tenures");
    GROUPS.put("REV_FEDERAL_ST", "Federal Land");
    GROUPS.put("REV_PRIVATE_ST", "Private Land");
    GROUPS.put("REV_BCTS_ST", "BC Timber Sales");
    GROUPS.put("REV_BCTS_SEC20_ST", "BC Timber Sales Section 20");
    GROUPS.put("REV_FOREST_LIC_ST", "Forest Licences");
    GROUPS.put("REV_TFL_ST", "Tree Farm Licences (Schedule B)");
    GROUPS.put("REV_WOODLOT_LIC_ST", "Woodlot Licences");
    GROUPS.put("REV_TIMBER_LIC_ST", "Timber Licences");
    GROUPS.put("REV_COMSALV_LIC_ST", "Community Salvage Licences");
    GROUPS.put("REV_COMFOR_AGR_ST", "Community Forest Agreements");
    GROUPS.put("REV_ROAD_PERMIT_ST", "Road Permits");
    GROUPS.put("REV_XMAS_PERMIT_ST", "Christmas Tree Permits");
    GROUPS.put("REV_OCC_LTC_ST", "Occupant Licences To Cut");
    GROUPS.put("REV_FOR_LTC_ST", "Forestry Licences to Cut");
    GROUPS.put("REV_MASTER_LTC_ST", "Master Licences to Cut");
  }

  /** The FILE_TYPE_CODEs of the group bound as {@code :fileType}. */
  private static final String CODES = """
      SELECT cs.code_argument FROM code_subset_tbl cs
       WHERE cs.column_name = 'FILE_TYPE_CODE' AND cs.code_subset_name = :fileType
      UNION
      SELECT mt.major_tenure_file_type_code FROM major_tenure_file_type_code mt
       WHERE :fileType = 'MAJOR_TENURE_FILE_TYPE_CODE'
      UNION
      SELECT cl.code_argument FROM code_list_table cl
       WHERE cl.column_name = 'FILE_TYPE_CODE' AND :fileType IN ('REV_CROWN_ST', 'NON_BCTS_CROWN_TEN')
         AND cl.code_argument NOT IN (
             SELECT ex.code_argument FROM code_subset_tbl ex
              WHERE ex.column_name = 'FILE_TYPE_CODE'
                AND (ex.code_subset_name IN ('REV_FEDERAL_ST', 'REV_PRIVATE_ST')
                  OR (:fileType = 'NON_BCTS_CROWN_TEN' AND ex.code_subset_name = 'REV_BCTS_ST')))""";

  private FileTypeGroups() {}

  /** A catalog filter fragment: {@code column} is one of the chosen group's file types. */
  public static String filter(String column) {
    return "AND " + column + " IN (" + CODES + ")";
  }

  public static boolean isGroup(String value) {
    return value != null && GROUPS.containsKey(value.trim().toUpperCase(Locale.ROOT));
  }

  /** The group's codes, sorted (report prompts and the XML header want codes, not the group). */
  public static List<String> codes(NamedParameterJdbcTemplate jdbc, String group) {
    return jdbc.queryForList("SELECT c FROM (" + CODES.replace("SELECT cs.code_argument", "SELECT cs.code_argument AS c")
            .replace("SELECT mt.major_tenure_file_type_code", "SELECT mt.major_tenure_file_type_code AS c")
            .replace("SELECT cl.code_argument FROM code_list_table", "SELECT cl.code_argument AS c FROM code_list_table")
            + ") ORDER BY c",
        Map.of("fileType", group.trim().toUpperCase(Locale.ROOT)), String.class);
  }
}
