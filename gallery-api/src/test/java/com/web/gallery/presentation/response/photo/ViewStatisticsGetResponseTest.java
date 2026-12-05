package com.web.gallery.presentation.response.photo;

import static org.junit.jupiter.api.Assertions.*;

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
import com.web.gallery.domain.model.account.AccountId;
import com.web.gallery.domain.model.account.AccountName;
import com.web.gallery.domain.model.account.AccountNo;
import com.web.gallery.domain.model.common.Country;
import com.web.gallery.domain.model.photo.PhotoJapaneseTitle;
import com.web.gallery.domain.model.photo.PhotoNo;
import com.web.gallery.domain.model.photo.PortfolioNo;
import com.web.gallery.domain.model.photo.PortfolioTheme;
import com.web.gallery.domain.model.photo.ViewCount;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("test")
class ViewStatisticsGetResponseTest {

  private PhotoViewCountModel photoViewCountModel(Long photoNo, Long viewCount) {
    return PhotoViewCountModel.builder()
        .accountNo(new AccountNo(1L))
        .accountId(new AccountId("aaaaaaaa"))
        .accountName(new AccountName("AAAAAAAA"))
        .photoNo(new PhotoNo(photoNo))
        .photoJapaneseTitle(new PhotoJapaneseTitle("タイトル" + photoNo))
        .viewCount(new ViewCount(viewCount))
        .build();
  }

  private PortfolioViewCountModel portfolioViewCountModel(Long portfolioNo, Long viewCount) {
    return PortfolioViewCountModel.builder()
        .accountNo(new AccountNo(2L))
        .accountId(new AccountId("bbbbbbbb"))
        .accountName(new AccountName("BBBBBBBB"))
        .portfolioNo(new PortfolioNo(portfolioNo))
        .portfolioTheme(new PortfolioTheme("テーマ" + portfolioNo))
        .viewCount(new ViewCount(viewCount))
        .build();
  }

  private final AccountViewCountModelList accountRanking =
      AccountViewCountModelList.of(
          List.of(
              AccountViewCountModel.builder()
                  .accountNo(new AccountNo(1L))
                  .accountId(new AccountId("aaaaaaaa"))
                  .accountName(new AccountName("AAAAAAAA"))
                  .viewCount(new ViewCount(10L))
                  .build()));

  private final CountryViewCountModelList countryRanking =
      CountryViewCountModelList.of(
          List.of(
              CountryViewCountModel.builder()
                  .country(new Country("JP"))
                  .viewCount(new ViewCount(8L))
                  .build(),
              CountryViewCountModel.builder()
                  .country(new Country(""))
                  .viewCount(new ViewCount(2L))
                  .build()));

  private void assertCommon(ViewStatisticsGetResponse actual) {
    assertEquals(1, actual.getAccountRanking().size());
    AccountViewCountResponse account = actual.getAccountRanking().getFirst();
    assertEquals(1L, account.getAccountNo());
    assertEquals("aaaaaaaa", account.getAccountId());
    assertEquals("AAAAAAAA", account.getAccountName());
    assertEquals(10L, account.getViewCount());

    assertEquals(2, actual.getCountryRanking().size());
    assertEquals("JP", actual.getCountryRanking().get(0).getCountry());
    assertEquals(8L, actual.getCountryRanking().get(0).getViewCount());
    // 国を解決できなかった閲覧は空文字のまま返す（表示名への変換はfrontendで行う）
    assertEquals("", actual.getCountryRanking().get(1).getCountry());
    assertEquals(2L, actual.getCountryRanking().get(1).getViewCount());
  }

  @Nested
  @Order(1)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class fromPhotoViewStatisticsModel {
    @Test
    @Order(1)
    @DisplayName("正常系：写真の集計結果が、写真を閲覧対象（item）として順序を保ったまま転写されること")
    void from_success() {
      ViewStatisticsGetResponse actual =
          ViewStatisticsGetResponse.from(
              PhotoViewStatisticsModel.builder()
                  .photoRanking(
                      PhotoViewCountModelList.of(
                          List.of(photoViewCountModel(2L, 6L), photoViewCountModel(1L, 4L))))
                  .accountRanking(accountRanking)
                  .accountPhotoBreakdown(
                      PhotoViewCountModelList.of(List.of(photoViewCountModel(2L, 6L))))
                  .countryRanking(countryRanking)
                  .build());

      assertEquals(2, actual.getItemRanking().size());
      ItemViewCountResponse first = actual.getItemRanking().get(0);
      assertEquals(1L, first.getAccountNo());
      assertEquals("aaaaaaaa", first.getAccountId());
      assertEquals("AAAAAAAA", first.getAccountName());
      assertEquals(2L, first.getItemNo());
      assertEquals("タイトル2", first.getItemTitle());
      assertEquals(6L, first.getViewCount());
      assertEquals(1L, actual.getItemRanking().get(1).getItemNo());

      assertEquals(1, actual.getAccountItemBreakdown().size());
      assertEquals(2L, actual.getAccountItemBreakdown().getFirst().getItemNo());
      assertCommon(actual);
    }

    @Test
    @Order(2)
    @DisplayName("正常系：集計結果が0件の場合、空のリストになること")
    void from_empty() {
      ViewStatisticsGetResponse actual =
          ViewStatisticsGetResponse.from(
              PhotoViewStatisticsModel.builder()
                  .photoRanking(PhotoViewCountModelList.empty())
                  .accountRanking(AccountViewCountModelList.empty())
                  .accountPhotoBreakdown(PhotoViewCountModelList.empty())
                  .countryRanking(CountryViewCountModelList.empty())
                  .build());

      assertTrue(actual.getItemRanking().isEmpty());
      assertTrue(actual.getAccountRanking().isEmpty());
      assertTrue(actual.getAccountItemBreakdown().isEmpty());
      assertTrue(actual.getCountryRanking().isEmpty());
    }
  }

  @Nested
  @Order(2)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class fromPortfolioViewStatisticsModel {
    @Test
    @Order(1)
    @DisplayName("正常系：ポートフォリオの集計結果が、ポートフォリオを閲覧対象（item）として順序を保ったまま転写されること")
    void from_success() {
      ViewStatisticsGetResponse actual =
          ViewStatisticsGetResponse.from(
              PortfolioViewStatisticsModel.builder()
                  .portfolioRanking(
                      PortfolioViewCountModelList.of(
                          List.of(
                              portfolioViewCountModel(3L, 7L), portfolioViewCountModel(1L, 2L))))
                  .accountRanking(accountRanking)
                  .accountPortfolioBreakdown(
                      PortfolioViewCountModelList.of(List.of(portfolioViewCountModel(3L, 7L))))
                  .countryRanking(countryRanking)
                  .build());

      assertEquals(2, actual.getItemRanking().size());
      ItemViewCountResponse first = actual.getItemRanking().get(0);
      assertEquals(2L, first.getAccountNo());
      assertEquals("bbbbbbbb", first.getAccountId());
      assertEquals("BBBBBBBB", first.getAccountName());
      assertEquals(3L, first.getItemNo());
      assertEquals("テーマ3", first.getItemTitle());
      assertEquals(7L, first.getViewCount());
      assertEquals(1L, actual.getItemRanking().get(1).getItemNo());

      assertEquals(1, actual.getAccountItemBreakdown().size());
      assertEquals(3L, actual.getAccountItemBreakdown().getFirst().getItemNo());
      assertCommon(actual);
    }

    @Test
    @Order(2)
    @DisplayName("正常系：集計結果が0件の場合、空のリストになること")
    void from_empty() {
      ViewStatisticsGetResponse actual =
          ViewStatisticsGetResponse.from(
              PortfolioViewStatisticsModel.builder()
                  .portfolioRanking(PortfolioViewCountModelList.empty())
                  .accountRanking(AccountViewCountModelList.empty())
                  .accountPortfolioBreakdown(PortfolioViewCountModelList.empty())
                  .countryRanking(CountryViewCountModelList.empty())
                  .build());

      assertTrue(actual.getItemRanking().isEmpty());
      assertTrue(actual.getAccountRanking().isEmpty());
      assertTrue(actual.getAccountItemBreakdown().isEmpty());
      assertTrue(actual.getCountryRanking().isEmpty());
    }
  }
}
