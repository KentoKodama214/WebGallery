package com.web.gallery.presentation.controller.account.integration;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.web.gallery.application.AccountPrincipal;
import com.web.gallery.application.model.account.AccountModel;
import com.web.gallery.application.repository.photo.FileRepository;
import com.web.gallery.domain.constant.MessageConst;
import com.web.gallery.domain.enumeration.AuthorityEnum;
import com.web.gallery.domain.enumeration.ErrorEnum;
import com.web.gallery.domain.enumeration.SexEnum;
import com.web.gallery.domain.model.account.AccountId;
import com.web.gallery.domain.model.account.AccountName;
import com.web.gallery.domain.model.account.AccountNo;
import com.web.gallery.infrastructure.persistence.entity.account.Account;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@ActiveProfiles("test")
@SpringBootTest
@Transactional
@AutoConfigureMockMvc
// S3ストレージアクセスはモックする（統合テストでは実ストレージへ接続しない）。
// Controller層の統合テスト全クラスで同一の宣言に揃えることで、Springのテストコンテキストが
// 共有され（フィールド宣言とクラスレベル宣言が混在するとコンテキストキーが変わり再生成される）、
// コンテキスト生成回数が減ってCIの実行時間が短くなる
@MockitoBean(types = FileRepository.class)
public class AdminAccountControllerIntegrationTest {
  @Autowired private MockMvc mockMvc;

  @Autowired private JdbcTemplate jdbcTemplate;

  private Authentication createAdminAuthentication() {
    AccountModel sessionAccount =
        AccountModel.builder()
            .accountNo(new AccountNo(1L))
            .accountId(new AccountId("aaaaaaaa"))
            .accountName(new AccountName("AAAAAAAA"))
            .authorityKbn(AuthorityEnum.ADMINISTRATOR)
            .build();
    AccountPrincipal accountPrincipal = new AccountPrincipal(sessionAccount, 0);
    return new UsernamePasswordAuthenticationToken(
        accountPrincipal, null, accountPrincipal.getAuthorities());
  }

  private Authentication createNonAdminAuthentication() {
    AccountModel sessionAccount =
        AccountModel.builder()
            .accountNo(new AccountNo(2L))
            .accountId(new AccountId("bbbbbbbb"))
            .accountName(new AccountName("BBBBBBBB"))
            .authorityKbn(AuthorityEnum.MINI)
            .build();
    AccountPrincipal accountPrincipal = new AccountPrincipal(sessionAccount, 0);
    return new UsernamePasswordAuthenticationToken(
        accountPrincipal, null, accountPrincipal.getAuthorities());
  }

  /**
   * 操作者以外の有効な管理者がいない状態を作るため、指定したアカウントを管理者ロックする
   *
   * <p>操作者（アカウント番号1）のアクセストークンは有効なまま、DB上では管理者ロック済みの状態を表す
   */
  private void adminLock(long accountNo) {
    jdbcTemplate.update(
        "UPDATE common.account SET is_admin_locked = true WHERE account_no = ?", accountNo);
  }

  @Nested
  @Order(1)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  @Sql("/sql/common/cleanup.sql")
  @Sql("/sql/controller/AdminAccountControllerIntegrationTest.sql")
  class getAdminAccountList {
    @Test
    @Order(1)
    @DisplayName("正常系：管理者が全アカウント一覧を取得できる（削除済み含む）")
    void getAdminAccountList_success() throws Exception {
      mockMvc
          .perform(
              get("/api/v1/admin/accounts")
                  .with(
                      SecurityMockMvcRequestPostProcessors.authentication(
                          createAdminAuthentication()))
                  .with(csrf()))
          .andExpect(status().isOk())
          .andExpect(content().contentType(MediaType.APPLICATION_JSON))
          .andExpect(jsonPath("$.isLast").value(true))
          .andExpect(jsonPath("$.accountList.length()").value(4))
          .andExpect(jsonPath("$.accountList[0].accountId").value("aaaaaaaa"))
          .andExpect(jsonPath("$.accountList[0].accountName").value("AAAAAAAA"))
          .andExpect(jsonPath("$.accountList[0].authorityKbn").value("administrator"))
          .andExpect(jsonPath("$.accountList[0].isDeleted").value(false))
          .andExpect(jsonPath("$.accountList[0].loginFailureCount").value(0))
          .andExpect(jsonPath("$.accountList[1].accountId").value("bbbbbbbb"))
          .andExpect(jsonPath("$.accountList[1].isDeleted").value(false))
          .andExpect(jsonPath("$.accountList[1].loginFailureCount").value(10))
          .andExpect(jsonPath("$.accountList[2].accountId").value("cccccccc"))
          .andExpect(jsonPath("$.accountList[2].isDeleted").value(true))
          .andExpect(jsonPath("$.accountList[3].accountId").value("dddddddd"))
          .andExpect(jsonPath("$.accountList[3].authorityKbn").value("administrator"));
    }

    @Test
    @Order(2)
    @DisplayName("異常系：管理者以外は403を返す")
    void getAdminAccountList_forbidden() throws Exception {
      mockMvc
          .perform(
              get("/api/v1/admin/accounts")
                  .with(
                      SecurityMockMvcRequestPostProcessors.authentication(
                          createNonAdminAuthentication()))
                  .with(csrf()))
          .andExpect(status().isForbidden())
          .andExpect(content().contentType(MediaType.APPLICATION_JSON))
          .andExpect(jsonPath("$.httpStatus").value(HttpStatus.FORBIDDEN.value()))
          .andExpect(
              jsonPath("$.errorCode").value(ErrorEnum.NOT_AUTHORIZED_TO_ADMIN.getErrorCode()))
          .andExpect(
              jsonPath("$.errorMessage")
                  .value(ErrorEnum.NOT_AUTHORIZED_TO_ADMIN.getErrorMessage()));
    }

    @Test
    @Order(3)
    @DisplayName("異常系：pageNoが不正な場合は400を返す")
    void getAdminAccountList_badRequest() throws Exception {
      mockMvc
          .perform(
              get("/api/v1/admin/accounts")
                  .param("pageNo", "0")
                  .with(
                      SecurityMockMvcRequestPostProcessors.authentication(
                          createAdminAuthentication()))
                  .with(csrf()))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.message").value(MessageConst.ERR_INVALID_INPUT));
    }
  }

  @Nested
  @Order(2)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  @Sql("/sql/common/cleanup.sql")
  @Sql("/sql/controller/AdminAccountControllerIntegrationTest.sql")
  class unlockAccountTest {
    @Test
    @Order(1)
    @DisplayName("正常系：ロックされたアカウントを解除できる")
    void unlockAccount_success() throws Exception {
      OffsetDateTime transactionNow =
          jdbcTemplate.queryForObject("SELECT NOW()", OffsetDateTime.class);
      mockMvc
          .perform(
              put("/api/v1/admin/accounts/2/unlock")
                  .with(
                      SecurityMockMvcRequestPostProcessors.authentication(
                          createAdminAuthentication()))
                  .with(csrf()))
          .andExpect(status().isOk())
          .andExpect(content().contentType(MediaType.APPLICATION_JSON))
          .andExpect(jsonPath("$.httpStatus").value(200))
          .andExpect(jsonPath("$.isSuccess").value(true))
          .andExpect(jsonPath("$.message").value(MessageConst.UNLOCK_ACCOUNT));

      List<Account> actualData =
          jdbcTemplate.query(
              "SELECT * FROM common.account WHERE account_no = 2",
              (rs, rowNum) ->
                  Account.builder()
                      .accountNo(rs.getLong("account_no"))
                      .createdBy(rs.getLong("created_by"))
                      .createdAt(rs.getObject("created_at", OffsetDateTime.class))
                      .updatedBy(rs.getLong("updated_by"))
                      .updatedAt(rs.getObject("updated_at", OffsetDateTime.class))
                      .isDeleted(rs.getBoolean("is_deleted"))
                      .accountId(rs.getString("account_id"))
                      .accountName(rs.getString("account_name"))
                      .birthdate(rs.getObject("birthdate", LocalDate.class))
                      .sexKbn(SexEnum.getOrDefault(rs.getString("sex_kbn")))
                      .birthplacePrefectureKbnCode(rs.getString("birthplace_prefecture_kbn_code"))
                      .residentPrefectureKbnCode(rs.getString("resident_prefecture_kbn_code"))
                      .freeMemo(rs.getString("free_memo"))
                      .lastLoginDatetime(rs.getObject("last_login_datetime", OffsetDateTime.class))
                      .loginFailureCount(rs.getInt("login_failure_count"))
                      .isAdminLocked(rs.getBoolean("is_admin_locked"))
                      .build());

      assertEquals(1, actualData.size());
      assertEquals(2L, actualData.getFirst().getAccountNo());
      assertEquals(2L, actualData.getFirst().getCreatedBy());
      assertEquals(
          OffsetDateTime.of(2000, 1, 2, 0, 0, 0, 0, ZoneOffset.ofHours(0)),
          actualData.getFirst().getCreatedAt());
      // updated_byは本操作では更新対象に含まれないため、フィクスチャの値がそのまま残る
      assertEquals(2L, actualData.getFirst().getUpdatedBy());
      assertEquals(transactionNow, actualData.getFirst().getUpdatedAt());
      assertFalse(actualData.getFirst().getIsDeleted());
      assertEquals("bbbbbbbb", actualData.getFirst().getAccountId());
      assertEquals("BBBBBBBB", actualData.getFirst().getAccountName());
      assertEquals(LocalDate.of(1900, 1, 1), actualData.getFirst().getBirthdate());
      assertEquals(SexEnum.MAN, actualData.getFirst().getSexKbn());
      assertEquals("none", actualData.getFirst().getBirthplacePrefectureKbnCode());
      assertEquals("none", actualData.getFirst().getResidentPrefectureKbnCode());
      assertEquals("", actualData.getFirst().getFreeMemo());
      assertEquals(
          OffsetDateTime.of(2002, 1, 1, 0, 0, 0, 0, ZoneOffset.ofHours(0)),
          actualData.getFirst().getLastLoginDatetime());
      assertEquals(0, actualData.getFirst().getLoginFailureCount());
      assertFalse(actualData.getFirst().getIsAdminLocked());
    }

    @Test
    @Order(2)
    @DisplayName("異常系：管理者以外は403を返す")
    void unlockAccount_forbidden() throws Exception {
      mockMvc
          .perform(
              put("/api/v1/admin/accounts/2/unlock")
                  .with(
                      SecurityMockMvcRequestPostProcessors.authentication(
                          createNonAdminAuthentication()))
                  .with(csrf()))
          .andExpect(status().isForbidden());

      Integer loginFailureCount =
          jdbcTemplate.queryForObject(
              "SELECT login_failure_count FROM common.account WHERE account_no = 2", Integer.class);
      assertEquals(10, loginFailureCount);
    }

    @Test
    @Order(3)
    @DisplayName("異常系：存在しないアカウント番号の場合は409を返す")
    void unlockAccount_notFound() throws Exception {
      mockMvc
          .perform(
              put("/api/v1/admin/accounts/999/unlock")
                  .with(
                      SecurityMockMvcRequestPostProcessors.authentication(
                          createAdminAuthentication()))
                  .with(csrf()))
          .andExpect(status().isConflict());
    }
  }

  @Nested
  @Order(3)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  @Sql("/sql/common/cleanup.sql")
  @Sql("/sql/controller/AdminAccountControllerIntegrationTest.sql")
  class lockAccountTest {
    @Test
    @Order(1)
    @DisplayName("正常系：他の管理者が残る場合、別の管理者アカウントを強制ロックできる")
    void lockAccount_success() throws Exception {
      OffsetDateTime transactionNow =
          jdbcTemplate.queryForObject("SELECT NOW()", OffsetDateTime.class);
      mockMvc
          .perform(
              put("/api/v1/admin/accounts/4/lock")
                  .with(
                      SecurityMockMvcRequestPostProcessors.authentication(
                          createAdminAuthentication()))
                  .with(csrf()))
          .andExpect(status().isOk())
          .andExpect(content().contentType(MediaType.APPLICATION_JSON))
          .andExpect(jsonPath("$.httpStatus").value(200))
          .andExpect(jsonPath("$.isSuccess").value(true))
          .andExpect(jsonPath("$.message").value(MessageConst.LOCK_ACCOUNT));

      List<Account> actualData =
          jdbcTemplate.query(
              "SELECT * FROM common.account WHERE account_no = 4",
              (rs, rowNum) ->
                  Account.builder()
                      .accountNo(rs.getLong("account_no"))
                      .createdBy(rs.getLong("created_by"))
                      .createdAt(rs.getObject("created_at", OffsetDateTime.class))
                      .updatedBy(rs.getLong("updated_by"))
                      .updatedAt(rs.getObject("updated_at", OffsetDateTime.class))
                      .isDeleted(rs.getBoolean("is_deleted"))
                      .accountId(rs.getString("account_id"))
                      .accountName(rs.getString("account_name"))
                      .birthdate(rs.getObject("birthdate", LocalDate.class))
                      .sexKbn(SexEnum.getOrDefault(rs.getString("sex_kbn")))
                      .birthplacePrefectureKbnCode(rs.getString("birthplace_prefecture_kbn_code"))
                      .residentPrefectureKbnCode(rs.getString("resident_prefecture_kbn_code"))
                      .freeMemo(rs.getString("free_memo"))
                      .lastLoginDatetime(rs.getObject("last_login_datetime", OffsetDateTime.class))
                      .loginFailureCount(rs.getInt("login_failure_count"))
                      .isAdminLocked(rs.getBoolean("is_admin_locked"))
                      .build());

      assertEquals(1, actualData.size());
      assertEquals(4L, actualData.getFirst().getAccountNo());
      assertEquals(4L, actualData.getFirst().getCreatedBy());
      assertEquals(
          OffsetDateTime.of(2000, 1, 4, 0, 0, 0, 0, ZoneOffset.ofHours(0)),
          actualData.getFirst().getCreatedAt());
      // updated_byは本操作では更新対象に含まれないため、フィクスチャの値がそのまま残る
      assertEquals(4L, actualData.getFirst().getUpdatedBy());
      assertEquals(transactionNow, actualData.getFirst().getUpdatedAt());
      assertFalse(actualData.getFirst().getIsDeleted());
      assertEquals("dddddddd", actualData.getFirst().getAccountId());
      assertEquals("DDDDDDDD", actualData.getFirst().getAccountName());
      assertEquals(LocalDate.of(1900, 1, 1), actualData.getFirst().getBirthdate());
      assertEquals(SexEnum.NONE, actualData.getFirst().getSexKbn());
      assertEquals("none", actualData.getFirst().getBirthplacePrefectureKbnCode());
      assertEquals("none", actualData.getFirst().getResidentPrefectureKbnCode());
      assertEquals("", actualData.getFirst().getFreeMemo());
      assertEquals(
          OffsetDateTime.of(2002, 1, 1, 0, 0, 0, 0, ZoneOffset.ofHours(0)),
          actualData.getFirst().getLastLoginDatetime());
      assertTrue(actualData.getFirst().getLoginFailureCount() > 0);
      assertTrue(actualData.getFirst().getIsAdminLocked());
    }

    @Test
    @Order(2)
    @DisplayName("異常系：管理者以外は403を返す")
    void lockAccount_forbidden() throws Exception {
      mockMvc
          .perform(
              put("/api/v1/admin/accounts/1/lock")
                  .with(
                      SecurityMockMvcRequestPostProcessors.authentication(
                          createNonAdminAuthentication()))
                  .with(csrf()))
          .andExpect(status().isForbidden());

      Integer loginFailureCount =
          jdbcTemplate.queryForObject(
              "SELECT login_failure_count FROM common.account WHERE account_no = 1", Integer.class);
      assertEquals(0, loginFailureCount);
    }

    @Test
    @Order(3)
    @DisplayName("異常系：存在しないアカウント番号の場合は409を返す")
    void lockAccount_notFound() throws Exception {
      mockMvc
          .perform(
              put("/api/v1/admin/accounts/999/lock")
                  .with(
                      SecurityMockMvcRequestPostProcessors.authentication(
                          createAdminAuthentication()))
                  .with(csrf()))
          .andExpect(status().isConflict());
    }

    @Test
    @Order(4)
    @DisplayName("異常系：accountNoが数値でない場合、共通のJSONエラー形式で400を返す")
    void lockAccount_badRequest_notNumeric() throws Exception {
      mockMvc
          .perform(
              put("/api/v1/admin/accounts/not-a-number/lock")
                  .with(
                      SecurityMockMvcRequestPostProcessors.authentication(
                          createAdminAuthentication()))
                  .with(csrf()))
          .andExpect(status().isBadRequest())
          .andExpect(content().contentType(MediaType.APPLICATION_JSON))
          .andExpect(jsonPath("$.httpStatus").value(HttpStatus.BAD_REQUEST.value()))
          .andExpect(jsonPath("$.isSuccess").value(false))
          .andExpect(jsonPath("$.message").value(ErrorEnum.INVALID_INPUT.getErrorMessage()));
    }

    @Test
    @Order(5)
    @DisplayName("異常系：操作者本人をロックしようとした場合は400を返し、DBに副作用が発生しない")
    void lockAccount_self() throws Exception {
      mockMvc
          .perform(
              put("/api/v1/admin/accounts/1/lock")
                  .with(
                      SecurityMockMvcRequestPostProcessors.authentication(
                          createAdminAuthentication()))
                  .with(csrf()))
          .andExpect(status().isBadRequest())
          .andExpect(content().contentType(MediaType.APPLICATION_JSON))
          .andExpect(
              jsonPath("$.message")
                  .value(ErrorEnum.CANNOT_LOCK_OR_DEMOTE_OWN_ACCOUNT.getErrorMessage()));

      Boolean actual =
          jdbcTemplate.queryForObject(
              "SELECT is_admin_locked FROM common.account WHERE account_no = 1", Boolean.class);
      assertFalse(actual);
    }

    @Test
    @Order(6)
    @DisplayName("異常系：ロックすると有効な管理者が0人になる場合は400を返し、DBに副作用が発生しない")
    void lockAccount_lastAdministrator() throws Exception {
      adminLock(1L);

      mockMvc
          .perform(
              put("/api/v1/admin/accounts/4/lock")
                  .with(
                      SecurityMockMvcRequestPostProcessors.authentication(
                          createAdminAuthentication()))
                  .with(csrf()))
          .andExpect(status().isBadRequest())
          .andExpect(content().contentType(MediaType.APPLICATION_JSON))
          .andExpect(
              jsonPath("$.message")
                  .value(ErrorEnum.CANNOT_REMOVE_LAST_ADMINISTRATOR.getErrorMessage()));

      Boolean actual =
          jdbcTemplate.queryForObject(
              "SELECT is_admin_locked FROM common.account WHERE account_no = 4", Boolean.class);
      assertFalse(actual);
    }

    @Test
    @Order(7)
    @DisplayName("正常系：有効な管理者でないアカウントは、操作者以外に有効な管理者がいなくてもロックできる")
    void lockAccount_nonAdministrator_whenNoOtherAdministrator() throws Exception {
      adminLock(4L);

      mockMvc
          .perform(
              put("/api/v1/admin/accounts/3/lock")
                  .with(
                      SecurityMockMvcRequestPostProcessors.authentication(
                          createAdminAuthentication()))
                  .with(csrf()))
          .andExpect(status().isOk());

      Boolean actual =
          jdbcTemplate.queryForObject(
              "SELECT is_admin_locked FROM common.account WHERE account_no = 3", Boolean.class);
      assertTrue(actual);
    }
  }

  @Nested
  @Order(4)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  @Sql("/sql/common/cleanup.sql")
  @Sql("/sql/controller/AdminAccountControllerIntegrationTest.sql")
  class updateAccountAuthorityTest {
    @Test
    @Order(1)
    @DisplayName("正常系：アカウントの権限を変更できる")
    void updateAccountAuthority_success() throws Exception {
      OffsetDateTime transactionNow =
          jdbcTemplate.queryForObject("SELECT NOW()", OffsetDateTime.class);
      mockMvc
          .perform(
              put("/api/v1/admin/accounts/2/authority")
                  .with(
                      SecurityMockMvcRequestPostProcessors.authentication(
                          createAdminAuthentication()))
                  .with(csrf())
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"authorityKbn\": \"normal-user\"}"))
          .andExpect(status().isOk())
          .andExpect(content().contentType(MediaType.APPLICATION_JSON))
          .andExpect(jsonPath("$.httpStatus").value(200))
          .andExpect(jsonPath("$.isSuccess").value(true))
          .andExpect(jsonPath("$.message").value(MessageConst.UPDATE_ACCOUNT_AUTHORITY));

      Long createdBy =
          jdbcTemplate.queryForObject(
              "SELECT created_by FROM common.account_authority WHERE account_no = 2", Long.class);
      assertEquals(2L, createdBy);
      OffsetDateTime createdAt =
          jdbcTemplate.queryForObject(
              "SELECT created_at FROM common.account_authority WHERE account_no = 2",
              OffsetDateTime.class);
      assertEquals(OffsetDateTime.of(2000, 1, 2, 0, 0, 0, 0, ZoneOffset.ofHours(0)), createdAt);
      // updated_byは権限変更時に0固定で更新される仕様
      Long updatedBy =
          jdbcTemplate.queryForObject(
              "SELECT updated_by FROM common.account_authority WHERE account_no = 2", Long.class);
      assertEquals(0L, updatedBy);
      OffsetDateTime updatedAt =
          jdbcTemplate.queryForObject(
              "SELECT updated_at FROM common.account_authority WHERE account_no = 2",
              OffsetDateTime.class);
      assertEquals(transactionNow, updatedAt);
      String authorityKbn =
          jdbcTemplate.queryForObject(
              "SELECT authority_kbn FROM common.account_authority WHERE account_no = 2",
              String.class);
      assertEquals("normal-user", authorityKbn);
    }

    @Test
    @Order(2)
    @DisplayName("異常系：管理者以外は403を返す")
    void updateAccountAuthority_forbidden() throws Exception {
      mockMvc
          .perform(
              put("/api/v1/admin/accounts/2/authority")
                  .with(
                      SecurityMockMvcRequestPostProcessors.authentication(
                          createNonAdminAuthentication()))
                  .with(csrf())
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"authorityKbn\": \"normal-user\"}"))
          .andExpect(status().isForbidden());

      String authorityKbn =
          jdbcTemplate.queryForObject(
              "SELECT authority_kbn FROM common.account_authority WHERE account_no = 2",
              String.class);
      assertEquals("mini-user", authorityKbn);
    }

    @Test
    @Order(3)
    @DisplayName("異常系：authorityKbnが未指定の場合は400を返す")
    void updateAccountAuthority_badRequest_missing_authorityKbn() throws Exception {
      mockMvc
          .perform(
              put("/api/v1/admin/accounts/2/authority")
                  .with(
                      SecurityMockMvcRequestPostProcessors.authentication(
                          createAdminAuthentication()))
                  .with(csrf())
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{}"))
          .andExpect(status().isBadRequest());
    }

    @Test
    @Order(4)
    @DisplayName("異常系：存在しないアカウント番号の場合は409を返す")
    void updateAccountAuthority_notFound() throws Exception {
      mockMvc
          .perform(
              put("/api/v1/admin/accounts/999/authority")
                  .with(
                      SecurityMockMvcRequestPostProcessors.authentication(
                          createAdminAuthentication()))
                  .with(csrf())
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"authorityKbn\": \"normal-user\"}"))
          .andExpect(status().isConflict());
    }

    @Test
    @Order(5)
    @DisplayName("正常系：他の管理者が残る場合、別の管理者アカウントを降格できる")
    void updateAccountAuthority_demoteOtherAdministrator() throws Exception {
      mockMvc
          .perform(
              put("/api/v1/admin/accounts/4/authority")
                  .with(
                      SecurityMockMvcRequestPostProcessors.authentication(
                          createAdminAuthentication()))
                  .with(csrf())
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"authorityKbn\": \"normal-user\"}"))
          .andExpect(status().isOk());

      String actual =
          jdbcTemplate.queryForObject(
              "SELECT authority_kbn FROM common.account_authority WHERE account_no = 4",
              String.class);
      assertEquals("normal-user", actual);
    }

    @Test
    @Order(6)
    @DisplayName("異常系：操作者本人を降格しようとした場合は400を返し、DBに副作用が発生しない")
    void updateAccountAuthority_selfDemotion() throws Exception {
      mockMvc
          .perform(
              put("/api/v1/admin/accounts/1/authority")
                  .with(
                      SecurityMockMvcRequestPostProcessors.authentication(
                          createAdminAuthentication()))
                  .with(csrf())
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"authorityKbn\": \"normal-user\"}"))
          .andExpect(status().isBadRequest())
          .andExpect(content().contentType(MediaType.APPLICATION_JSON))
          .andExpect(
              jsonPath("$.message")
                  .value(ErrorEnum.CANNOT_LOCK_OR_DEMOTE_OWN_ACCOUNT.getErrorMessage()));

      String actual =
          jdbcTemplate.queryForObject(
              "SELECT authority_kbn FROM common.account_authority WHERE account_no = 1",
              String.class);
      assertEquals("administrator", actual);
    }

    @Test
    @Order(7)
    @DisplayName("異常系：降格すると有効な管理者が0人になる場合は400を返し、DBに副作用が発生しない")
    void updateAccountAuthority_lastAdministrator() throws Exception {
      adminLock(1L);

      mockMvc
          .perform(
              put("/api/v1/admin/accounts/4/authority")
                  .with(
                      SecurityMockMvcRequestPostProcessors.authentication(
                          createAdminAuthentication()))
                  .with(csrf())
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"authorityKbn\": \"special-user\"}"))
          .andExpect(status().isBadRequest())
          .andExpect(content().contentType(MediaType.APPLICATION_JSON))
          .andExpect(
              jsonPath("$.message")
                  .value(ErrorEnum.CANNOT_REMOVE_LAST_ADMINISTRATOR.getErrorMessage()));

      String actual =
          jdbcTemplate.queryForObject(
              "SELECT authority_kbn FROM common.account_authority WHERE account_no = 4",
              String.class);
      assertEquals("administrator", actual);
    }
  }

  /** 未認証（認証情報なし）で管理者用アカウント管理エンドポイントにアクセスした場合の共通挙動を検証する */
  @Nested
  @Order(5)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  @Sql("/sql/common/cleanup.sql")
  @Sql("/sql/controller/AdminAccountControllerIntegrationTest.sql")
  class unauthenticatedAccess {
    @Test
    @Order(1)
    @DisplayName("異常系：未認証でアカウント一覧取得にアクセスすると403ではなく401で共通JSONエラーを返す")
    void getAdminAccountList_unauthenticated() throws Exception {
      mockMvc
          .perform(get("/api/v1/admin/accounts"))
          .andExpect(status().isUnauthorized())
          .andExpect(content().contentType(MediaType.APPLICATION_JSON))
          .andExpect(jsonPath("$.httpStatus").value(HttpStatus.UNAUTHORIZED.value()))
          .andExpect(jsonPath("$.errorCode").value("E-A-0002"));
    }

    @Test
    @Order(2)
    @DisplayName("異常系：未認証でアカウントロック解除にアクセスすると403ではなく401で共通JSONエラーを返し、DBに副作用が発生しない")
    void unlockAccount_unauthenticated() throws Exception {
      mockMvc
          .perform(put("/api/v1/admin/accounts/2/unlock"))
          .andExpect(status().isUnauthorized())
          .andExpect(content().contentType(MediaType.APPLICATION_JSON))
          .andExpect(jsonPath("$.httpStatus").value(HttpStatus.UNAUTHORIZED.value()))
          .andExpect(jsonPath("$.errorCode").value("E-A-0002"));

      Integer loginFailureCount =
          jdbcTemplate.queryForObject(
              "SELECT login_failure_count FROM common.account WHERE account_no = 2", Integer.class);
      assertEquals(10, loginFailureCount);
    }

    @Test
    @Order(3)
    @DisplayName("異常系：未認証でアカウント強制ロックにアクセスすると403ではなく401で共通JSONエラーを返し、DBに副作用が発生しない")
    void lockAccount_unauthenticated() throws Exception {
      mockMvc
          .perform(put("/api/v1/admin/accounts/1/lock"))
          .andExpect(status().isUnauthorized())
          .andExpect(content().contentType(MediaType.APPLICATION_JSON))
          .andExpect(jsonPath("$.httpStatus").value(HttpStatus.UNAUTHORIZED.value()))
          .andExpect(jsonPath("$.errorCode").value("E-A-0002"));

      Integer loginFailureCount =
          jdbcTemplate.queryForObject(
              "SELECT login_failure_count FROM common.account WHERE account_no = 1", Integer.class);
      assertEquals(0, loginFailureCount);
      Boolean isAdminLocked =
          jdbcTemplate.queryForObject(
              "SELECT is_admin_locked FROM common.account WHERE account_no = 1", Boolean.class);
      assertFalse(isAdminLocked);
    }

    @Test
    @Order(4)
    @DisplayName("異常系：未認証でアカウント権限変更にアクセスすると403ではなく401で共通JSONエラーを返し、DBに副作用が発生しない")
    void updateAccountAuthority_unauthenticated() throws Exception {
      mockMvc
          .perform(
              put("/api/v1/admin/accounts/2/authority")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"authorityKbn\": \"normal-user\"}"))
          .andExpect(status().isUnauthorized())
          .andExpect(content().contentType(MediaType.APPLICATION_JSON))
          .andExpect(jsonPath("$.httpStatus").value(HttpStatus.UNAUTHORIZED.value()))
          .andExpect(jsonPath("$.errorCode").value("E-A-0002"));

      String authorityKbn =
          jdbcTemplate.queryForObject(
              "SELECT authority_kbn FROM common.account_authority WHERE account_no = 2",
              String.class);
      assertEquals("mini-user", authorityKbn);
    }
  }
}
