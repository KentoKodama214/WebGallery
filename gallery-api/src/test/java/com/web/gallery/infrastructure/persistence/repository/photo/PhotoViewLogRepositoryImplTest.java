package com.web.gallery.infrastructure.persistence.repository.photo;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.web.gallery.application.model.photo.AccountViewCountModel;
import com.web.gallery.application.model.photo.PhotoViewCountModel;
import com.web.gallery.application.model.photo.PhotoViewLogModel;
import com.web.gallery.application.model.photo.PhotoViewStatisticsModel;
import com.web.gallery.application.model.photo.ViewStatisticsGetModel;
import com.web.gallery.domain.constant.Consts;
import com.web.gallery.domain.model.account.AccountNo;
import com.web.gallery.domain.model.common.AccessLogDedupWindowMinutes;
import com.web.gallery.domain.model.common.AccessLogRetentionDays;
import com.web.gallery.domain.model.common.Country;
import com.web.gallery.domain.model.common.IpAddress;
import com.web.gallery.domain.model.common.IpGeoLocation;
import com.web.gallery.domain.model.common.Referer;
import com.web.gallery.domain.model.common.Region;
import com.web.gallery.domain.model.photo.PhotoNo;
import com.web.gallery.infrastructure.persistence.dto.photo.AccountViewCountDto;
import com.web.gallery.infrastructure.persistence.dto.photo.CountryViewCountDto;
import com.web.gallery.infrastructure.persistence.dto.photo.PhotoViewCountDto;
import com.web.gallery.infrastructure.persistence.dto.photo.ViewStatisticsGetDto;
import com.web.gallery.infrastructure.persistence.entity.photo.PhotoViewLog;
import com.web.gallery.infrastructure.persistence.entity.photo.PhotoViewLogCondition;
import com.web.gallery.infrastructure.persistence.mapper.photo.PhotoViewLogMapper;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("test")
@ExtendWith(MockitoExtension.class)
public class PhotoViewLogRepositoryImplTest {
  @InjectMocks private PhotoViewLogRepositoryImpl photoViewLogRepositoryImpl;

  @Mock private PhotoViewLogMapper photoViewLogMapper;

  private PhotoViewLogModel.PhotoViewLogModelBuilder requiredFieldsBuilder() {
    return PhotoViewLogModel.builder()
        .photoAccountNo(new AccountNo(1L))
        .photoNo(new PhotoNo(1L))
        .referer(new Referer(""))
        .ipAddress(new IpAddress("127.0.0.1"))
        .geoLocation(IpGeoLocation.empty());
  }

  @Nested
  @Order(1)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class save {
    @Test
    @Order(1)
    @DisplayName("正常系：必須項目のみ指定した場合、未ログイン閲覧者アカウント番号は0、国・地域は空文字へ変換して登録すること")
    void save_requiredFieldsOnly() {
      PhotoViewLogModel model = requiredFieldsBuilder().build();

      ArgumentCaptor<PhotoViewLog> captor = ArgumentCaptor.forClass(PhotoViewLog.class);
      doReturn(1).when(photoViewLogMapper).insert(captor.capture(), eq(30));

      photoViewLogRepositoryImpl.save(model, new AccessLogDedupWindowMinutes(30));

      // 重複排除の判定を、同じ写真・送信元IP・閲覧者の記録の間で直列化してから登録する
      InOrder inOrder = inOrder(photoViewLogMapper);
      inOrder.verify(photoViewLogMapper).lockForDedup("photo_view_log:1:1:127.0.0.1:0");
      inOrder.verify(photoViewLogMapper).insert(any(PhotoViewLog.class), eq(30));
      PhotoViewLog actual = captor.getValue();
      assertEquals(1L, actual.getPhotoAccountNo());
      assertEquals(0L, actual.getAccountNo());
      assertEquals(1L, actual.getPhotoNo());
      assertEquals("", actual.getReferer());
      assertEquals("127.0.0.1", actual.getIpAddress());
      assertEquals("", actual.getCountry());
      assertEquals("", actual.getRegion());
      assertEquals(1L, actual.getCreatedBy());
    }

    @Test
    @Order(2)
    @DisplayName("正常系：全項目指定した場合、そのままEntityへ変換して登録すること")
    void save_allFieldsSet() {
      PhotoViewLogModel model =
          requiredFieldsBuilder()
              .accountNo(new AccountNo(2L))
              .referer(new Referer("https://example.com/"))
              .geoLocation(new IpGeoLocation(new Country("JP"), new Region("Tokyo")))
              .build();

      ArgumentCaptor<PhotoViewLog> captor = ArgumentCaptor.forClass(PhotoViewLog.class);
      doReturn(1).when(photoViewLogMapper).insert(captor.capture(), eq(30));

      photoViewLogRepositoryImpl.save(model, new AccessLogDedupWindowMinutes(30));

      PhotoViewLog actual = captor.getValue();
      assertEquals(2L, actual.getAccountNo());
      assertEquals("https://example.com/", actual.getReferer());
      assertEquals("JP", actual.getCountry());
      assertEquals("Tokyo", actual.getRegion());
    }
  }

  @Nested
  @Order(2)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class deleteByPhotoAccountNo {
    @Test
    @Order(1)
    @DisplayName("正常系：指定した写真アカウント番号の抽出条件でMapperへ削除を委譲すること")
    void deleteByPhotoAccountNo_success() {
      ArgumentCaptor<PhotoViewLogCondition> captor =
          ArgumentCaptor.forClass(PhotoViewLogCondition.class);
      doReturn(1).when(photoViewLogMapper).delete(captor.capture());

      photoViewLogRepositoryImpl.deleteByPhotoAccountNo(new AccountNo(1L));

      assertEquals(1L, captor.getValue().getPhotoAccountNo());
    }
  }

  private PhotoViewCountDto photoViewCountDto(
      Long accountNo, Long photoNo, String title, Long viewCount) {
    PhotoViewCountDto dto = new PhotoViewCountDto();
    dto.setAccountNo(accountNo);
    dto.setAccountId("aaaaaaaa");
    dto.setAccountName("AAAAAAAA");
    dto.setPhotoNo(photoNo);
    dto.setPhotoJapaneseTitle(title);
    dto.setViewCount(viewCount);
    return dto;
  }

  @Nested
  @Order(3)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class getViewStatistics {
    private final ViewStatisticsGetModel model =
        ViewStatisticsGetModel.builder()
            .fromDateTime(OffsetDateTime.of(2026, 11, 1, 0, 0, 0, 0, Consts.JST))
            .toDateTime(OffsetDateTime.of(2026, 12, 1, 0, 0, 0, 0, Consts.JST))
            .build();

    @Test
    @Order(1)
    @DisplayName("正常系：4つの集計結果がそれぞれModelへ変換され、全ての集計に同じ集計条件が渡されること")
    void getViewStatistics_success() {
      AccountViewCountDto accountDto = new AccountViewCountDto();
      accountDto.setAccountNo(1L);
      accountDto.setAccountId("aaaaaaaa");
      accountDto.setAccountName("AAAAAAAA");
      accountDto.setViewCount(5L);
      CountryViewCountDto countryDto = new CountryViewCountDto();
      countryDto.setCountry("");
      countryDto.setViewCount(5L);
      ArgumentCaptor<ViewStatisticsGetDto> captor =
          ArgumentCaptor.forClass(ViewStatisticsGetDto.class);
      doReturn(List.of(photoViewCountDto(1L, 2L, "タイトル", 3L)))
          .when(photoViewLogMapper)
          .selectPhotoRanking(captor.capture());
      doReturn(List.of(accountDto)).when(photoViewLogMapper).selectAccountRanking(captor.capture());
      doReturn(
              List.of(
                  photoViewCountDto(1L, 3L, "タイトル2", 2L), photoViewCountDto(1L, 2L, "タイトル", 3L)))
          .when(photoViewLogMapper)
          .selectAccountPhotoBreakdown(captor.capture());
      doReturn(List.of(countryDto)).when(photoViewLogMapper).selectCountryRanking(captor.capture());

      PhotoViewStatisticsModel actual = photoViewLogRepositoryImpl.getViewStatistics(model);

      assertEquals(1, actual.getPhotoRanking().size());
      PhotoViewCountModel item = actual.getPhotoRanking().get(0);
      assertEquals(1L, item.getAccountNo().value());
      assertEquals("aaaaaaaa", item.getAccountId().value());
      assertEquals("AAAAAAAA", item.getAccountName().value());
      assertEquals(2L, item.getPhotoNo().value());
      assertEquals("タイトル", item.getPhotoJapaneseTitle().value());
      assertEquals(3L, item.getViewCount().value());

      assertEquals(1, actual.getAccountRanking().size());
      AccountViewCountModel account = actual.getAccountRanking().get(0);
      assertEquals(1L, account.getAccountNo().value());
      assertEquals("aaaaaaaa", account.getAccountId().value());
      assertEquals("AAAAAAAA", account.getAccountName().value());
      assertEquals(5L, account.getViewCount().value());

      // 内訳はMapperから返った順のまま保持する
      assertEquals(2, actual.getAccountPhotoBreakdown().size());
      assertEquals(3L, actual.getAccountPhotoBreakdown().get(0).getPhotoNo().value());
      assertEquals(2L, actual.getAccountPhotoBreakdown().get(1).getPhotoNo().value());

      assertEquals(1, actual.getCountryRanking().size());
      assertEquals("", actual.getCountryRanking().get(0).getCountry().value());
      assertEquals(5L, actual.getCountryRanking().get(0).getViewCount().value());

      assertEquals(4, captor.getAllValues().size());
      for (ViewStatisticsGetDto dto : captor.getAllValues()) {
        assertEquals(model.getFromDateTime(), dto.getFromDateTime());
        assertEquals(model.getToDateTime(), dto.getToDateTime());
        assertEquals(Consts.VIEW_STATISTICS_RANKING_LIMIT, dto.getRankingLimit());
        assertEquals(Consts.VIEW_STATISTICS_BREAKDOWN_ITEM_LIMIT, dto.getBreakdownItemLimit());
      }
    }

    @Test
    @Order(2)
    @DisplayName("正常系：集計結果がいずれも0件の場合、空のModelListとなること")
    void getViewStatistics_empty() {
      doReturn(List.of()).when(photoViewLogMapper).selectPhotoRanking(any());
      doReturn(List.of()).when(photoViewLogMapper).selectAccountRanking(any());
      doReturn(List.of()).when(photoViewLogMapper).selectAccountPhotoBreakdown(any());
      doReturn(List.of()).when(photoViewLogMapper).selectCountryRanking(any());

      PhotoViewStatisticsModel actual = photoViewLogRepositoryImpl.getViewStatistics(model);

      assertTrue(actual.getPhotoRanking().isEmpty());
      assertTrue(actual.getAccountRanking().isEmpty());
      assertTrue(actual.getAccountPhotoBreakdown().isEmpty());
      assertTrue(actual.getCountryRanking().isEmpty());
    }
  }

  @Nested
  @Order(4)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class deleteExpired {
    @Test
    @Order(1)
    @DisplayName("正常系：保持日数を渡してMapperで削除し、削除件数を返すこと")
    void deleteExpired_success() {
      doReturn(5).when(photoViewLogMapper).deleteExpired(395);

      assertEquals(5, photoViewLogRepositoryImpl.deleteExpired(new AccessLogRetentionDays(395)));
      verify(photoViewLogMapper, times(1)).deleteExpired(395);
    }
  }
}
