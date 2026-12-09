package ca.bc.gov.nrs.hbs.api.query;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class FileTypeGroupsTest {

  @Test
  void theEighteenLegacyGroupsInListOrder() {
    assertThat(FileTypeGroups.GROUPS).hasSize(18);
    assertThat(FileTypeGroups.GROUPS.keySet()).startsWith("REV_CROWN_ST", "MAJOR_TENURE_FILE_TYPE_CODE", "NON_BCTS_CROWN_TEN");
    assertThat(FileTypeGroups.GROUPS.get("REV_TFL_ST")).isEqualTo("Tree Farm Licences (Schedule B)");
  }

  @Test
  void onlyGroupNamesAreGroups() {
    assertThat(FileTypeGroups.isGroup("rev_crown_st")).isTrue();
    assertThat(FileTypeGroups.isGroup("A01")).isFalse();
    assertThat(FileTypeGroups.isGroup(null)).isFalse();
  }

  @Test
  void theFilterBindsTheGroup() {
    assertThat(FileTypeGroups.filter("mbc.file_type_code"))
        .startsWith("AND mbc.file_type_code IN (")
        .contains(":fileType")
        .doesNotContain("--");
  }
}
