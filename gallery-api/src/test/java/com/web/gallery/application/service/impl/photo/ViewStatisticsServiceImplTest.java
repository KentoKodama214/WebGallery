package com.web.gallery.application.service.impl.photo;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.web.gallery.application.config.AccessLogConfig;
import com.web.gallery.application.model.photo.AccountViewCountModelList;
import com.web.gallery.application.model.photo.CountryViewCountModelList;
import com.web.gallery.application.model.photo.PhotoViewCountModelList;
import com.web.gallery.application.model.photo.PhotoViewStatisticsModel;
import com.web.gallery.application.model.photo.PortfolioViewCountModelList;
import com.web.gallery.application.model.photo.PortfolioViewStatisticsModel;
import com.web.gallery.application.model.photo.ViewStatisticsGetModel;
import com.web.gallery.domain.constant.Consts;
import com.web.gallery.domain.model.common.AccessLogRetentionDays;
import com.web.gallery.infrastructure.persistence.repository.photo.PhotoListFilterLogRepositoryImpl;
import com.web.gallery.infrastructure.persistence.repository.photo.PhotoViewLogRepositoryImpl;
import com.web.gallery.infrastructure.persistence.repository.photo.PortfolioViewLogRepositoryImpl;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("test")
@ExtendWith(MockitoExtension.class)
public class ViewStatisticsServiceImplTest {
  @InjectMocks private ViewStatisticsServiceImpl viewStatisticsServiceImpl;

  @Mock private PhotoViewLogRepositoryImpl photoViewLogRepository;

  @Mock private PortfolioViewLogRepositoryImpl portfolioViewLogRepository;

  @Mock private PhotoListFilterLogRepositoryImpl photoListFilterLogRepository;

  @Mock private AccessLogConfig accessLogConfig;

  private final ViewStatisticsGetModel model =
      ViewStatisticsGetModel.builder()
          .fromDateTime(OffsetDateTime.of(2026, 11, 1, 0, 0, 0, 0, Consts.JST))
          .toDateTime(OffsetDateTime.of(2026, 12, 1, 0, 0, 0, 0, Consts.JST))
          .build();

  @Nested
  @Order(1)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class getPhotoViewStatistics {
    @Test
    @Order(1)
    @DisplayName("正常系：写真詳細閲覧ログの集計結果をそのまま返し、ポートフォリオ閲覧ログは集計しないこと")
    void getPhotoViewStatistics_success() {
      PhotoViewStatisticsModel expected =
          PhotoViewStatisticsModel.builder()
              .photoRanking(PhotoViewCountModelList.empty())
              .accountRanking(AccountViewCountModelList.empty())
              .accountPhotoBreakdown(PhotoViewCountModelList.empty())
              .countryRanking(CountryViewCountModelList.empty())
              .build();
      doReturn(expected).when(photoViewLogRepository).getViewStatistics(model);

      PhotoViewStatisticsModel actual = viewStatisticsServiceImpl.getPhotoViewStatistics(model);

      assertSame(expected, actual);
      verify(photoViewLogRepository, times(1)).getViewStatistics(model);
      verifyNoInteractions(portfolioViewLogRepository);
    }
  }

  @Nested
  @Order(2)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class getPortfolioViewStatistics {
    @Test
    @Order(1)
    @DisplayName("正常系：ポートフォリオ閲覧ログの集計結果をそのまま返し、写真詳細閲覧ログは集計しないこと")
    void getPortfolioViewStatistics_success() {
      PortfolioViewStatisticsModel expected =
          PortfolioViewStatisticsModel.builder()
              .portfolioRanking(PortfolioViewCountModelList.empty())
              .accountRanking(AccountViewCountModelList.empty())
              .accountPortfolioBreakdown(PortfolioViewCountModelList.empty())
              .countryRanking(CountryViewCountModelList.empty())
              .build();
      doReturn(expected).when(portfolioViewLogRepository).getViewStatistics(model);

      PortfolioViewStatisticsModel actual =
          viewStatisticsServiceImpl.getPortfolioViewStatistics(model);

      assertSame(expected, actual);
      verify(portfolioViewLogRepository, times(1)).getViewStatistics(model);
      verifyNoInteractions(photoViewLogRepository);
    }
  }

  @Nested
  @Order(3)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class purgeExpiredAccessLogs {
    @Test
    @Order(1)
    @DisplayName("正常系：設定の保持日数で、写真詳細・ポートフォリオの閲覧ログと写真一覧の絞り込みログを削除すること")
    void purgeExpiredAccessLogs_success() {
      doReturn(395).when(accessLogConfig).getRetentionDays();
      doReturn(1).when(photoViewLogRepository).deleteExpired(new AccessLogRetentionDays(395));
      doReturn(2).when(portfolioViewLogRepository).deleteExpired(new AccessLogRetentionDays(395));
      doReturn(3).when(photoListFilterLogRepository).deleteExpired(new AccessLogRetentionDays(395));

      viewStatisticsServiceImpl.purgeExpiredAccessLogs();

      verify(photoViewLogRepository, times(1)).deleteExpired(new AccessLogRetentionDays(395));
      verify(portfolioViewLogRepository, times(1)).deleteExpired(new AccessLogRetentionDays(395));
      verify(photoListFilterLogRepository, times(1)).deleteExpired(new AccessLogRetentionDays(395));
    }
  }
}
