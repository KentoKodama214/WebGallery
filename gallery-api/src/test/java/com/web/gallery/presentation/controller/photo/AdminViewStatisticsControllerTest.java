package com.web.gallery.presentation.controller.photo;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.web.gallery.application.model.photo.AccountViewCountModel;
import com.web.gallery.application.model.photo.AccountViewCountModelList;
import com.web.gallery.application.model.photo.CountryViewCountModel;
import com.web.gallery.application.model.photo.CountryViewCountModelList;
import com.web.gallery.application.model.photo.PhotoViewCountModel;
import com.web.gallery.application.model.photo.PhotoViewCountModelList;
import com.web.gallery.application.model.photo.PhotoViewStatisticsModel;
import com.web.gallery.application.model.photo.PortfolioViewCountModel;
import com.web.gallery.application.model.photo.PortfolioViewCountModelList;
import com.web.gallery.application.model.photo.PortfolioViewStatisticsModel;
import com.web.gallery.application.model.photo.ViewStatisticsGetModel;
import com.web.gallery.application.service.photo.ViewStatisticsService;
import com.web.gallery.domain.model.account.AccountId;
import com.web.gallery.domain.model.account.AccountName;
import com.web.gallery.domain.model.account.AccountNo;
import com.web.gallery.domain.model.common.Country;
import com.web.gallery.domain.model.photo.PhotoJapaneseTitle;
import com.web.gallery.domain.model.photo.PhotoNo;
import com.web.gallery.domain.model.photo.PortfolioNo;
import com.web.gallery.domain.model.photo.PortfolioTheme;
import com.web.gallery.domain.model.photo.ViewCount;
import com.web.gallery.presentation.controller.common.CommonControllerAdvice;
import com.web.gallery.presentation.converter.photo.PhotoConverter;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ActiveProfiles("test")
@ExtendWith(MockitoExtension.class)
public class AdminViewStatisticsControllerTest {
  @InjectMocks private AdminViewStatisticsController adminViewStatisticsController;

  @Mock private ViewStatisticsService viewStatisticsService;

  @Spy private PhotoConverter photoConverter = new PhotoConverter();

  private MockMvc mockMvc;

  private static final String PHOTO_URL = "/api/v1/admin/view-statistics/photos";

  private static final String PORTFOLIO_URL = "/api/v1/admin/view-statistics/portfolios";

  @BeforeEach
  void setUp() {
    mockMvc =
        MockMvcBuilders.standaloneSetup(adminViewStatisticsController)
            .setControllerAdvice(new CommonControllerAdvice())
            .build();
  }

  private AccountViewCountModelList accountRanking() {
    return AccountViewCountModelList.of(
        List.of(
            AccountViewCountModel.builder()
                .accountNo(new AccountNo(1L))
                .accountId(new AccountId("aaaaaaaa"))
                .accountName(new AccountName("AAAAAAAA"))
                .viewCount(new ViewCount(10L))
                .build()));
  }

  private CountryViewCountModelList countryRanking() {
    return CountryViewCountModelList.of(
        List.of(
            CountryViewCountModel.builder()
                .country(new Country("JP"))
                .viewCount(new ViewCount(10L))
                .build()));
  }

  /** 集計期間が開始日の0時（日本時間）から終了日の翌日0時（日本時間）に変換されたことを検証する */
  private void assertPeriod(ViewStatisticsGetModel actual) {
    assertEquals(
        OffsetDateTime.of(2026, 11, 1, 0, 0, 0, 0, ZoneOffset.ofHours(9)),
        actual.getFromDateTime());
    assertEquals(
        OffsetDateTime.of(2026, 12, 1, 0, 0, 0, 0, ZoneOffset.ofHours(9)), actual.getToDateTime());
  }

  @Nested
  @Order(1)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class getPhotoViewStatistics {
    @Test
    @Order(1)
    @DisplayName("正常系：期間を指定した場合、写真の集計結果を返すこと")
    void getPhotoViewStatistics_success() throws Exception {
      PhotoViewCountModel photo =
          PhotoViewCountModel.builder()
              .accountNo(new AccountNo(1L))
              .accountId(new AccountId("aaaaaaaa"))
              .accountName(new AccountName("AAAAAAAA"))
              .photoNo(new PhotoNo(3L))
              .photoJapaneseTitle(new PhotoJapaneseTitle("タイトル"))
              .viewCount(new ViewCount(10L))
              .build();
      ArgumentCaptor<ViewStatisticsGetModel> captor =
          ArgumentCaptor.forClass(ViewStatisticsGetModel.class);
      doReturn(
              PhotoViewStatisticsModel.builder()
                  .photoRanking(PhotoViewCountModelList.of(List.of(photo)))
                  .accountRanking(accountRanking())
                  .accountPhotoBreakdown(PhotoViewCountModelList.of(List.of(photo)))
                  .countryRanking(countryRanking())
                  .build())
          .when(viewStatisticsService)
          .getPhotoViewStatistics(captor.capture());

      mockMvc
          .perform(get(PHOTO_URL).param("fromDate", "2026-11-01").param("toDate", "2026-11-30"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.itemRanking[0].accountNo").value(1))
          .andExpect(jsonPath("$.itemRanking[0].accountId").value("aaaaaaaa"))
          .andExpect(jsonPath("$.itemRanking[0].accountName").value("AAAAAAAA"))
          .andExpect(jsonPath("$.itemRanking[0].itemNo").value(3))
          .andExpect(jsonPath("$.itemRanking[0].itemTitle").value("タイトル"))
          .andExpect(jsonPath("$.itemRanking[0].viewCount").value(10))
          .andExpect(jsonPath("$.accountRanking[0].accountId").value("aaaaaaaa"))
          .andExpect(jsonPath("$.accountRanking[0].viewCount").value(10))
          .andExpect(jsonPath("$.accountItemBreakdown[0].itemNo").value(3))
          .andExpect(jsonPath("$.countryRanking[0].country").value("JP"))
          .andExpect(jsonPath("$.countryRanking[0].viewCount").value(10));

      assertPeriod(captor.getValue());
      verify(viewStatisticsService, never()).getPortfolioViewStatistics(any());
    }

    @Test
    @Order(2)
    @DisplayName("異常系：開始日が未指定の場合、400を返すこと")
    void getPhotoViewStatistics_fromDate_null() throws Exception {
      mockMvc
          .perform(get(PHOTO_URL).param("toDate", "2026-11-30"))
          .andExpect(status().isBadRequest());

      verify(viewStatisticsService, times(0)).getPhotoViewStatistics(any());
    }

    @Test
    @Order(3)
    @DisplayName("異常系：終了日が未指定の場合、400を返すこと")
    void getPhotoViewStatistics_toDate_null() throws Exception {
      mockMvc
          .perform(get(PHOTO_URL).param("fromDate", "2026-11-01"))
          .andExpect(status().isBadRequest());

      verify(viewStatisticsService, times(0)).getPhotoViewStatistics(any());
    }

    @Test
    @Order(4)
    @DisplayName("異常系：日付の形式が不正な場合、400を返すこと")
    void getPhotoViewStatistics_invalid_format() throws Exception {
      mockMvc
          .perform(get(PHOTO_URL).param("fromDate", "2026/11/01").param("toDate", "2026-11-30"))
          .andExpect(status().isBadRequest());

      verify(viewStatisticsService, times(0)).getPhotoViewStatistics(any());
    }

    @Test
    @Order(5)
    @DisplayName("異常系：開始日が終了日より後の場合、400を返すこと")
    void getPhotoViewStatistics_invalid_period() throws Exception {
      mockMvc
          .perform(get(PHOTO_URL).param("fromDate", "2026-12-01").param("toDate", "2026-11-30"))
          .andExpect(status().isBadRequest());

      verify(viewStatisticsService, times(0)).getPhotoViewStatistics(any());
    }
  }

  @Nested
  @Order(2)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class getPortfolioViewStatistics {
    @Test
    @Order(1)
    @DisplayName("正常系：期間を指定した場合、ポートフォリオの集計結果を返すこと")
    void getPortfolioViewStatistics_success() throws Exception {
      PortfolioViewCountModel portfolio =
          PortfolioViewCountModel.builder()
              .accountNo(new AccountNo(1L))
              .accountId(new AccountId("aaaaaaaa"))
              .accountName(new AccountName("AAAAAAAA"))
              .portfolioNo(new PortfolioNo(2L))
              .portfolioTheme(new PortfolioTheme("テーマ"))
              .viewCount(new ViewCount(10L))
              .build();
      ArgumentCaptor<ViewStatisticsGetModel> captor =
          ArgumentCaptor.forClass(ViewStatisticsGetModel.class);
      doReturn(
              PortfolioViewStatisticsModel.builder()
                  .portfolioRanking(PortfolioViewCountModelList.of(List.of(portfolio)))
                  .accountRanking(accountRanking())
                  .accountPortfolioBreakdown(PortfolioViewCountModelList.of(List.of(portfolio)))
                  .countryRanking(countryRanking())
                  .build())
          .when(viewStatisticsService)
          .getPortfolioViewStatistics(captor.capture());

      mockMvc
          .perform(get(PORTFOLIO_URL).param("fromDate", "2026-11-01").param("toDate", "2026-11-30"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.itemRanking[0].itemNo").value(2))
          .andExpect(jsonPath("$.itemRanking[0].itemTitle").value("テーマ"))
          .andExpect(jsonPath("$.itemRanking[0].viewCount").value(10))
          .andExpect(jsonPath("$.accountRanking[0].accountId").value("aaaaaaaa"))
          .andExpect(jsonPath("$.accountItemBreakdown[0].itemNo").value(2))
          .andExpect(jsonPath("$.countryRanking[0].country").value("JP"));

      assertPeriod(captor.getValue());
      verify(viewStatisticsService, never()).getPhotoViewStatistics(any());
    }

    @Test
    @Order(2)
    @DisplayName("異常系：開始日が終了日より後の場合、400を返すこと")
    void getPortfolioViewStatistics_invalid_period() throws Exception {
      mockMvc
          .perform(get(PORTFOLIO_URL).param("fromDate", "2026-12-01").param("toDate", "2026-11-30"))
          .andExpect(status().isBadRequest());

      verify(viewStatisticsService, times(0)).getPortfolioViewStatistics(any());
    }

    @Test
    @Order(3)
    @DisplayName("異常系：開始日・終了日が未指定の場合、400を返すこと")
    void getPortfolioViewStatistics_period_null() throws Exception {
      mockMvc.perform(get(PORTFOLIO_URL)).andExpect(status().isBadRequest());

      verify(viewStatisticsService, times(0)).getPortfolioViewStatistics(any());
    }
  }
}
