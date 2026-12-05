package com.web.gallery.infrastructure.persistence.repository.photo;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.web.gallery.application.model.photo.PortfolioViewLogModel;
import com.web.gallery.domain.model.account.AccountNo;
import com.web.gallery.domain.model.common.Country;
import com.web.gallery.domain.model.common.IpAddress;
import com.web.gallery.domain.model.common.IpGeoLocation;
import com.web.gallery.domain.model.common.Referer;
import com.web.gallery.domain.model.common.Region;
import com.web.gallery.domain.model.photo.PortfolioNo;
import com.web.gallery.infrastructure.persistence.entity.photo.PortfolioViewLog;
import com.web.gallery.infrastructure.persistence.mapper.photo.PortfolioViewLogMapper;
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
public class PortfolioViewLogRepositoryImplTest {
  @InjectMocks private PortfolioViewLogRepositoryImpl portfolioViewLogRepositoryImpl;

  @Mock private PortfolioViewLogMapper portfolioViewLogMapper;

  private PortfolioViewLogModel.PortfolioViewLogModelBuilder requiredFieldsBuilder() {
    return PortfolioViewLogModel.builder()
        .portfolioAccountNo(new AccountNo(1L))
        .portfolioNo(new PortfolioNo(2L))
        .referer(new Referer(""))
        .ipAddress(new IpAddress("127.0.0.1"))
        .geoLocation(IpGeoLocation.empty());
  }

  @Nested
  @Order(1)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class saveIfPublished {
    @Test
    @Order(1)
    @DisplayName("正常系：必須項目のみ指定した場合、未ログイン閲覧者アカウント番号は0、国・地域は空文字へ変換して登録し、trueを返すこと")
    void saveIfPublished_requiredFieldsOnly() {
      ArgumentCaptor<PortfolioViewLog> captor = ArgumentCaptor.forClass(PortfolioViewLog.class);
      doReturn(1).when(portfolioViewLogMapper).insertIfPublished(captor.capture());

      Boolean actual =
          portfolioViewLogRepositoryImpl.saveIfPublished(requiredFieldsBuilder().build());

      assertTrue(actual);
      PortfolioViewLog entity = captor.getValue();
      assertEquals(1L, entity.getPortfolioAccountNo());
      assertEquals(2L, entity.getPortfolioNo());
      assertEquals(0L, entity.getAccountNo());
      assertEquals("", entity.getReferer());
      assertEquals("127.0.0.1", entity.getIpAddress());
      assertEquals("", entity.getCountry());
      assertEquals("", entity.getRegion());
      assertEquals(1L, entity.getCreatedBy());
    }

    @Test
    @Order(2)
    @DisplayName("正常系：全項目指定した場合、そのままEntityへ変換して登録すること")
    void saveIfPublished_allFieldsSet() {
      ArgumentCaptor<PortfolioViewLog> captor = ArgumentCaptor.forClass(PortfolioViewLog.class);
      doReturn(1).when(portfolioViewLogMapper).insertIfPublished(captor.capture());

      portfolioViewLogRepositoryImpl.saveIfPublished(
          requiredFieldsBuilder()
              .accountNo(new AccountNo(3L))
              .referer(new Referer("https://example.com/"))
              .geoLocation(new IpGeoLocation(new Country("JP"), new Region("Tokyo")))
              .build());

      PortfolioViewLog entity = captor.getValue();
      assertEquals(3L, entity.getAccountNo());
      assertEquals("https://example.com/", entity.getReferer());
      assertEquals("JP", entity.getCountry());
      assertEquals("Tokyo", entity.getRegion());
    }

    @Test
    @Order(3)
    @DisplayName("正常系：公開中でなく登録されなかった（登録件数0）場合、falseを返すこと")
    void saveIfPublished_not_published() {
      doReturn(0).when(portfolioViewLogMapper).insertIfPublished(any(PortfolioViewLog.class));

      assertFalse(portfolioViewLogRepositoryImpl.saveIfPublished(requiredFieldsBuilder().build()));
    }
  }
}
