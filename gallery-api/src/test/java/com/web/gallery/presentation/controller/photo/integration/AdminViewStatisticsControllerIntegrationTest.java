package com.web.gallery.presentation.controller.photo.integration;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.web.gallery.application.AccountPrincipal;
import com.web.gallery.application.model.account.AccountModel;
import com.web.gallery.application.repository.photo.FileRepository;
import com.web.gallery.domain.enumeration.AuthorityEnum;
import com.web.gallery.domain.enumeration.ErrorEnum;
import com.web.gallery.domain.model.account.AccountId;
import com.web.gallery.domain.model.account.AccountName;
import com.web.gallery.domain.model.account.AccountNo;
import com.web.gallery.domain.model.account.Password;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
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
public class AdminViewStatisticsControllerIntegrationTest {
  @Autowired private MockMvc mockMvc;

  private static final String PHOTO_URL = "/api/v1/admin/view-statistics/photos";

  private static final String PORTFOLIO_URL = "/api/v1/admin/view-statistics/portfolios";

  private Authentication createAuthentication(
      Long accountNo, String accountId, AuthorityEnum authorityKbn) {
    AccountModel sessionAccount =
        AccountModel.builder()
            .accountNo(new AccountNo(accountNo))
            .accountId(new AccountId(accountId))
            .accountName(new AccountName(accountId.toUpperCase()))
            .password(new Password("$2a$10$password1"))
            .authorityKbn(authorityKbn)
            .build();
    AccountPrincipal accountPrincipal = new AccountPrincipal(sessionAccount, 0);
    return new UsernamePasswordAuthenticationToken(
        accountPrincipal, null, accountPrincipal.getAuthorities());
  }

  private Authentication createAdminAuthentication() {
    return createAuthentication(1L, "aaaaaaaa", AuthorityEnum.ADMINISTRATOR);
  }

  private Authentication createNonAdminAuthentication() {
    return createAuthentication(2L, "bbbbbbbb", AuthorityEnum.SPECIAL);
  }

  @Nested
  @Order(1)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  @Sql("/sql/common/cleanup.sql")
  @Sql("/sql/controller/AdminViewStatisticsControllerIntegrationTest.sql")
  class getPhotoViewStatistics {
    @Test
    @Order(1)
    @DisplayName("正常系：管理者が期間内（日本時間の開始日〜終了日）の写真詳細の閲覧数の集計を取得できる")
    void getPhotoViewStatistics_success() throws Exception {
      mockMvc
          .perform(
              get(PHOTO_URL)
                  .param("fromDate", "2026-11-01")
                  .param("toDate", "2026-11-30")
                  .with(
                      SecurityMockMvcRequestPostProcessors.authentication(
                          createAdminAuthentication()))
                  .with(csrf()))
          .andExpect(status().isOk())
          .andExpect(content().contentType(MediaType.APPLICATION_JSON))
          .andExpect(jsonPath("$.itemRanking.length()").value(3))
          .andExpect(jsonPath("$.itemRanking[0].accountId").value("aaaaaaaa"))
          .andExpect(jsonPath("$.itemRanking[0].accountName").value("AAAAAAAA"))
          .andExpect(jsonPath("$.itemRanking[0].itemNo").value(1))
          .andExpect(jsonPath("$.itemRanking[0].itemTitle").value("タイトル11"))
          .andExpect(jsonPath("$.itemRanking[0].viewCount").value(2))
          .andExpect(jsonPath("$.itemRanking[1].itemTitle").value("タイトル12"))
          .andExpect(jsonPath("$.itemRanking[1].viewCount").value(1))
          .andExpect(jsonPath("$.itemRanking[2].itemTitle").value("タイトル21"))
          // 終了日の翌日0時ちょうどの閲覧は含まない
          .andExpect(jsonPath("$.itemRanking[2].viewCount").value(1))
          .andExpect(jsonPath("$.accountRanking.length()").value(2))
          .andExpect(jsonPath("$.accountRanking[0].accountId").value("aaaaaaaa"))
          .andExpect(jsonPath("$.accountRanking[0].viewCount").value(3))
          .andExpect(jsonPath("$.accountRanking[1].accountId").value("bbbbbbbb"))
          .andExpect(jsonPath("$.accountRanking[1].viewCount").value(1))
          .andExpect(jsonPath("$.accountItemBreakdown.length()").value(3))
          .andExpect(jsonPath("$.accountItemBreakdown[0].itemTitle").value("タイトル11"))
          .andExpect(jsonPath("$.accountItemBreakdown[1].itemTitle").value("タイトル12"))
          .andExpect(jsonPath("$.accountItemBreakdown[2].itemTitle").value("タイトル21"))
          .andExpect(jsonPath("$.countryRanking.length()").value(3))
          .andExpect(jsonPath("$.countryRanking[0].country").value("JP"))
          .andExpect(jsonPath("$.countryRanking[0].viewCount").value(2))
          .andExpect(jsonPath("$.countryRanking[1].country").value(""))
          .andExpect(jsonPath("$.countryRanking[2].country").value("US"));
    }

    @Test
    @Order(2)
    @DisplayName("異常系：開始日が終了日より後の場合、400を返す")
    void getPhotoViewStatistics_invalid_period() throws Exception {
      mockMvc
          .perform(
              get(PHOTO_URL)
                  .param("fromDate", "2026-12-01")
                  .param("toDate", "2026-11-30")
                  .with(
                      SecurityMockMvcRequestPostProcessors.authentication(
                          createAdminAuthentication()))
                  .with(csrf()))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.message").value(ErrorEnum.INVALID_INPUT.getErrorMessage()));
    }

    @Test
    @Order(3)
    @DisplayName("異常系：管理者以外は403を返す")
    void getPhotoViewStatistics_forbidden() throws Exception {
      mockMvc
          .perform(
              get(PHOTO_URL)
                  .param("fromDate", "2026-11-01")
                  .param("toDate", "2026-11-30")
                  .with(
                      SecurityMockMvcRequestPostProcessors.authentication(
                          createNonAdminAuthentication()))
                  .with(csrf()))
          .andExpect(status().isForbidden())
          .andExpect(
              jsonPath("$.errorCode").value(ErrorEnum.NOT_AUTHORIZED_TO_ADMIN.getErrorCode()));
    }
  }

  @Nested
  @Order(2)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  @Sql("/sql/common/cleanup.sql")
  @Sql("/sql/controller/AdminViewStatisticsControllerIntegrationTest.sql")
  class getPortfolioViewStatistics {
    @Test
    @Order(1)
    @DisplayName("正常系：管理者が期間内のポートフォリオ公開ページの閲覧数の集計を取得できる")
    void getPortfolioViewStatistics_success() throws Exception {
      mockMvc
          .perform(
              get(PORTFOLIO_URL)
                  .param("fromDate", "2026-11-01")
                  .param("toDate", "2026-11-30")
                  .with(
                      SecurityMockMvcRequestPostProcessors.authentication(
                          createAdminAuthentication()))
                  .with(csrf()))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.itemRanking.length()").value(1))
          .andExpect(jsonPath("$.itemRanking[0].accountId").value("bbbbbbbb"))
          .andExpect(jsonPath("$.itemRanking[0].itemNo").value(1))
          .andExpect(jsonPath("$.itemRanking[0].itemTitle").value("ポートフォリオ21"))
          .andExpect(jsonPath("$.itemRanking[0].viewCount").value(2))
          .andExpect(jsonPath("$.accountRanking.length()").value(1))
          .andExpect(jsonPath("$.accountRanking[0].viewCount").value(2))
          .andExpect(jsonPath("$.accountItemBreakdown.length()").value(1))
          .andExpect(jsonPath("$.countryRanking.length()").value(1))
          .andExpect(jsonPath("$.countryRanking[0].country").value("JP"));
    }

    @Test
    @Order(2)
    @DisplayName("正常系：期間内の閲覧がない場合、いずれの集計も空で返す")
    void getPortfolioViewStatistics_empty() throws Exception {
      mockMvc
          .perform(
              get(PORTFOLIO_URL)
                  .param("fromDate", "2026-12-01")
                  .param("toDate", "2026-12-31")
                  .with(
                      SecurityMockMvcRequestPostProcessors.authentication(
                          createAdminAuthentication()))
                  .with(csrf()))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.itemRanking.length()").value(0))
          .andExpect(jsonPath("$.accountRanking.length()").value(0))
          .andExpect(jsonPath("$.accountItemBreakdown.length()").value(0))
          .andExpect(jsonPath("$.countryRanking.length()").value(0));
    }

    @Test
    @Order(3)
    @DisplayName("異常系：管理者以外は403を返す")
    void getPortfolioViewStatistics_forbidden() throws Exception {
      mockMvc
          .perform(
              get(PORTFOLIO_URL)
                  .param("fromDate", "2026-11-01")
                  .param("toDate", "2026-11-30")
                  .with(
                      SecurityMockMvcRequestPostProcessors.authentication(
                          createNonAdminAuthentication()))
                  .with(csrf()))
          .andExpect(status().isForbidden())
          .andExpect(
              jsonPath("$.errorCode").value(ErrorEnum.NOT_AUTHORIZED_TO_ADMIN.getErrorCode()));
    }
  }
}
