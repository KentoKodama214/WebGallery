package com.web.gallery.presentation.controller.photo.integration;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.web.gallery.application.AccountPrincipal;
import com.web.gallery.application.model.account.AccountModel;
import com.web.gallery.application.repository.photo.FileRepository;
import com.web.gallery.domain.enumeration.AuthorityEnum;
import com.web.gallery.domain.model.account.AccountId;
import com.web.gallery.domain.model.account.AccountName;
import com.web.gallery.domain.model.account.AccountNo;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.ClassPathResource;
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
// Controller層の統合テスト全クラスで同一の宣言に揃え、Springのテストコンテキストを共有する
@MockitoBean(types = FileRepository.class)
public class PortfolioViewControllerIntegrationTest {
  @Autowired private MockMvc mockMvc;

  @Autowired private JdbcTemplate jdbcTemplate;

  private static final String PORTFOLIOS = "/api/v1/accounts/aaaaaaaa/portfolios";

  private Authentication createAuthentication(Long accountNo, String accountId) {
    AccountModel sessionAccount =
        AccountModel.builder()
            .accountNo(new AccountNo(accountNo))
            .accountId(new AccountId(accountId))
            .accountName(new AccountName(accountId.toUpperCase()))
            .authorityKbn(AuthorityEnum.NORMAL)
            .build();
    AccountPrincipal accountPrincipal = new AccountPrincipal(sessionAccount, 0);
    return new UsernamePasswordAuthenticationToken(
        accountPrincipal, null, accountPrincipal.getAuthorities());
  }

  private String readJsonFile(String fileName) throws Exception {
    return new String(
        new ClassPathResource(
                "json/controller/integration/PortfolioViewControllerIntegrationTest/" + fileName)
            .getInputStream()
            .readAllBytes(),
        StandardCharsets.UTF_8);
  }

  private List<Map<String, Object>> viewLogsOf(Long portfolioNo) {
    return jdbcTemplate.queryForList(
        "SELECT * FROM photo.portfolio_view_log WHERE portfolio_account_no = 1 AND portfolio_no = ?"
            + " ORDER BY portfolio_view_log_no",
        portfolioNo);
  }

  @Nested
  @Order(1)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  @Sql("/sql/common/cleanup.sql")
  @Sql("/sql/controller/PortfolioViewControllerIntegrationTest.sql")
  class recordPortfolioView {
    @Test
    @Order(1)
    @DisplayName("正常系：未ログインでも公開中のポートフォリオの閲覧を記録でき、閲覧者のアカウント番号は0で記録される")
    void recordPortfolioView_anonymous() throws Exception {
      mockMvc
          .perform(
              post(PORTFOLIOS + "/1/views")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(readJsonFile("view_success.json")))
          .andExpect(status().isNoContent());

      List<Map<String, Object>> logs = viewLogsOf(1L);
      assertEquals(1, logs.size());
      assertEquals(0L, logs.getFirst().get("account_no"));
      // 遷移元はオリジンだけに正規化して記録する
      assertEquals("https://example.com", logs.getFirst().get("referer"));
      assertEquals("127.0.0.1", logs.getFirst().get("ip_address"));
      assertEquals(1L, logs.getFirst().get("created_by"));
    }

    @Test
    @Order(2)
    @DisplayName("正常系：他人がログイン中に閲覧した場合、閲覧者のアカウント番号が記録される")
    void recordPortfolioView_logged_in_viewer() throws Exception {
      mockMvc
          .perform(
              post(PORTFOLIOS + "/1/views")
                  .with(
                      SecurityMockMvcRequestPostProcessors.authentication(
                          createAuthentication(2L, "bbbbbbbb")))
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(readJsonFile("view_success.json")))
          .andExpect(status().isNoContent());

      List<Map<String, Object>> logs = viewLogsOf(1L);
      assertEquals(1, logs.size());
      assertEquals(2L, logs.getFirst().get("account_no"));
    }

    @Test
    @Order(3)
    @DisplayName("正常系：所有者本人が閲覧した場合、204を返すが記録しない")
    void recordPortfolioView_owner() throws Exception {
      mockMvc
          .perform(
              post(PORTFOLIOS + "/1/views")
                  .with(
                      SecurityMockMvcRequestPostProcessors.authentication(
                          createAuthentication(1L, "aaaaaaaa")))
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(readJsonFile("view_success.json")))
          .andExpect(status().isNoContent());

      assertEquals(0, viewLogsOf(1L).size());
    }

    @Test
    @Order(4)
    @DisplayName("正常系：下書きのポートフォリオの場合、204を返すが記録しない")
    void recordPortfolioView_draft() throws Exception {
      mockMvc
          .perform(
              post(PORTFOLIOS + "/2/views")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(readJsonFile("view_success.json")))
          .andExpect(status().isNoContent());

      assertEquals(0, viewLogsOf(2L).size());
    }

    @Test
    @Order(5)
    @DisplayName("正常系：存在しないポートフォリオ・アカウントの場合、204を返すが記録しない（存在有無を区別しない）")
    void recordPortfolioView_not_found() throws Exception {
      mockMvc
          .perform(
              post(PORTFOLIOS + "/99/views")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(readJsonFile("view_success.json")))
          .andExpect(status().isNoContent());
      mockMvc
          .perform(
              post("/api/v1/accounts/zzzzzzzz/portfolios/1/views")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(readJsonFile("view_success.json")))
          .andExpect(status().isNoContent());

      assertEquals(
          0,
          jdbcTemplate.queryForObject(
              "SELECT COUNT(*) FROM photo.portfolio_view_log", Integer.class));
    }

    @Test
    @Order(6)
    @DisplayName("正常系：閲覧ログがあるポートフォリオを所有者が削除した場合、閲覧ログも削除される")
    void recordPortfolioView_then_delete_portfolio() throws Exception {
      mockMvc
          .perform(
              post(PORTFOLIOS + "/1/views")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(readJsonFile("view_success.json")))
          .andExpect(status().isNoContent());
      assertEquals(1, viewLogsOf(1L).size());

      mockMvc
          .perform(
              delete(PORTFOLIOS + "/1")
                  .with(
                      SecurityMockMvcRequestPostProcessors.authentication(
                          createAuthentication(1L, "aaaaaaaa"))))
          .andExpect(status().isOk());

      assertEquals(0, viewLogsOf(1L).size());
    }

    @Test
    @Order(7)
    @DisplayName("正常系：同じ送信元IP・閲覧者が重複排除の時間幅内に繰り返し閲覧しても、閲覧ログは1件だけ記録される")
    void recordPortfolioView_dedup() throws Exception {
      for (int i = 0; i < 3; i++) {
        mockMvc
            .perform(
                post(PORTFOLIOS + "/1/views")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(readJsonFile("view_success.json")))
            .andExpect(status().isNoContent());
      }

      assertEquals(1, viewLogsOf(1L).size());
    }

    @Test
    @Order(8)
    @DisplayName("正常系：重複排除の時間幅を過ぎた同じ閲覧は、新たに記録される")
    void recordPortfolioView_afterDedupWindow() throws Exception {
      mockMvc
          .perform(
              post(PORTFOLIOS + "/1/views")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(readJsonFile("view_success.json")))
          .andExpect(status().isNoContent());
      // 1件目を時間幅（既定の30分）より前の記録にする
      jdbcTemplate.update(
          "UPDATE photo.portfolio_view_log SET created_at = NOW() - interval '31 minutes'");

      mockMvc
          .perform(
              post(PORTFOLIOS + "/1/views")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(readJsonFile("view_success.json")))
          .andExpect(status().isNoContent());

      assertEquals(2, viewLogsOf(1L).size());
    }
  }
}
