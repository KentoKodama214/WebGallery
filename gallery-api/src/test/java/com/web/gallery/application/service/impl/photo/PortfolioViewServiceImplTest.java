package com.web.gallery.application.service.impl.photo;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.web.gallery.application.config.AccessLogConfig;
import com.web.gallery.application.helper.GeoIpResolver;
import com.web.gallery.application.model.account.AccountModel;
import com.web.gallery.application.model.photo.PortfolioViewLogModel;
import com.web.gallery.application.model.photo.PortfolioViewModel;
import com.web.gallery.domain.model.account.AccountId;
import com.web.gallery.domain.model.account.AccountNo;
import com.web.gallery.domain.model.common.AccessLogDedupWindowMinutes;
import com.web.gallery.domain.model.common.Country;
import com.web.gallery.domain.model.common.IpAddress;
import com.web.gallery.domain.model.common.IpGeoLocation;
import com.web.gallery.domain.model.common.Referer;
import com.web.gallery.domain.model.common.Region;
import com.web.gallery.domain.model.photo.PortfolioNo;
import com.web.gallery.infrastructure.persistence.repository.account.AccountRepositoryImpl;
import com.web.gallery.infrastructure.persistence.repository.photo.PortfolioViewLogRepositoryImpl;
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
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("test")
@ExtendWith(MockitoExtension.class)
class PortfolioViewServiceImplTest {

  @InjectMocks private PortfolioViewServiceImpl portfolioViewServiceImpl;

  @Mock private AccountRepositoryImpl accountRepositoryImpl;

  @Mock private PortfolioViewLogRepositoryImpl portfolioViewLogRepositoryImpl;

  @Mock private GeoIpResolver geoIpResolver;

  @Mock private AccessLogConfig accessLogConfig;

  @BeforeEach
  void setUpAccessLogConfig() {
    lenient().doReturn(30).when(accessLogConfig).getDedupWindowMinutes();
  }

  private static final AccountId OWNER_ID = new AccountId("aaaaaaaa");

  private PortfolioViewModel viewModel(AccountNo viewerAccountNo) {
    return PortfolioViewModel.builder()
        .accountNo(viewerAccountNo)
        .portfolioAccountId(OWNER_ID)
        .portfolioNo(new PortfolioNo(2L))
        .ipAddress(new IpAddress("203.0.113.1"))
        .referer(new Referer("https://example.com/"))
        .build();
  }

  @Nested
  @Order(1)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class recordView {
    @Test
    @Order(1)
    @DisplayName("正常系：他人がログイン中に閲覧した場合、所有者のアカウント番号・閲覧者のアカウント番号・解決した国・地域を付けて記録すること")
    void recordView_logged_in_viewer() {
      doReturn(AccountModel.builder().accountNo(new AccountNo(1L)).build())
          .when(accountRepositoryImpl)
          .getByAccountId(OWNER_ID);
      IpGeoLocation geoLocation = new IpGeoLocation(new Country("JP"), new Region("Tokyo"));
      doReturn(geoLocation).when(geoIpResolver).resolve(new IpAddress("203.0.113.1"));
      doReturn(true).when(portfolioViewLogRepositoryImpl).saveIfPublished(any(), any());

      portfolioViewServiceImpl.recordView(viewModel(new AccountNo(3L)));

      ArgumentCaptor<PortfolioViewLogModel> captor =
          ArgumentCaptor.forClass(PortfolioViewLogModel.class);
      verify(portfolioViewLogRepositoryImpl)
          .saveIfPublished(captor.capture(), eq(new AccessLogDedupWindowMinutes(30)));
      PortfolioViewLogModel actual = captor.getValue();
      assertEquals(new AccountNo(1L), actual.getPortfolioAccountNo());
      assertEquals(new PortfolioNo(2L), actual.getPortfolioNo());
      assertEquals(new AccountNo(3L), actual.getAccountNo());
      // 遷移元はオリジンだけに正規化して記録する
      assertEquals(new Referer("https://example.com"), actual.getReferer());
      assertEquals(new IpAddress("203.0.113.1"), actual.getIpAddress());
      assertEquals(geoLocation, actual.getGeoLocation());
    }

    @Test
    @Order(2)
    @DisplayName("正常系：未ログインで閲覧した場合、閲覧者のアカウント番号をnullのまま記録すること")
    void recordView_anonymous_viewer() {
      doReturn(AccountModel.builder().accountNo(new AccountNo(1L)).build())
          .when(accountRepositoryImpl)
          .getByAccountId(OWNER_ID);
      doReturn(IpGeoLocation.empty()).when(geoIpResolver).resolve(any());
      doReturn(true).when(portfolioViewLogRepositoryImpl).saveIfPublished(any(), any());

      portfolioViewServiceImpl.recordView(viewModel(null));

      ArgumentCaptor<PortfolioViewLogModel> captor =
          ArgumentCaptor.forClass(PortfolioViewLogModel.class);
      verify(portfolioViewLogRepositoryImpl)
          .saveIfPublished(captor.capture(), eq(new AccessLogDedupWindowMinutes(30)));
      assertNull(captor.getValue().getAccountNo());
      assertEquals(IpGeoLocation.empty(), captor.getValue().getGeoLocation());
    }

    @Test
    @Order(3)
    @DisplayName("正常系：公開中でなく記録されなかった場合も、例外をthrowしないこと")
    void recordView_not_published() {
      doReturn(AccountModel.builder().accountNo(new AccountNo(1L)).build())
          .when(accountRepositoryImpl)
          .getByAccountId(OWNER_ID);
      doReturn(IpGeoLocation.empty()).when(geoIpResolver).resolve(any());
      doReturn(false).when(portfolioViewLogRepositoryImpl).saveIfPublished(any(), any());

      assertDoesNotThrow(() -> portfolioViewServiceImpl.recordView(viewModel(null)));
    }

    @Test
    @Order(4)
    @DisplayName("正常系：閲覧者がポートフォリオの所有者本人の場合、記録しないこと")
    void recordView_own_portfolio() {
      doReturn(AccountModel.builder().accountNo(new AccountNo(1L)).build())
          .when(accountRepositoryImpl)
          .getByAccountId(OWNER_ID);

      portfolioViewServiceImpl.recordView(viewModel(new AccountNo(1L)));

      verifyNoInteractions(portfolioViewLogRepositoryImpl);
      verifyNoInteractions(geoIpResolver);
    }

    @Test
    @Order(5)
    @DisplayName("異常系：ポートフォリオ所有者のアカウントが存在しない場合、例外をthrowせず記録しないこと")
    void recordView_owner_not_found() {
      doReturn(null).when(accountRepositoryImpl).getByAccountId(OWNER_ID);

      assertDoesNotThrow(() -> portfolioViewServiceImpl.recordView(viewModel(null)));

      verifyNoInteractions(portfolioViewLogRepositoryImpl);
      verifyNoInteractions(geoIpResolver);
    }
  }
}
