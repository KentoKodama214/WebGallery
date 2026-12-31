package com.web.gallery.infrastructure.persistence.entity.photo;

import static org.junit.jupiter.api.Assertions.*;

import com.web.gallery.application.model.photo.PortfolioViewLogModel;
import com.web.gallery.domain.model.account.AccountNo;
import com.web.gallery.domain.model.common.Country;
import com.web.gallery.domain.model.common.IpAddress;
import com.web.gallery.domain.model.common.IpGeoLocation;
import com.web.gallery.domain.model.common.Referer;
import com.web.gallery.domain.model.common.Region;
import com.web.gallery.domain.model.photo.PortfolioNo;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("test")
class PortfolioViewLogTest {

  private PortfolioViewLogModel.PortfolioViewLogModelBuilder baseBuilder() {
    return PortfolioViewLogModel.builder()
        .portfolioAccountNo(new AccountNo(1L))
        .portfolioNo(new PortfolioNo(3L))
        .referer(new Referer("https://example.com/"))
        .ipAddress(new IpAddress("203.0.113.1"));
  }

  @Nested
  @Order(1)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class from {
    @Test
    @Order(1)
    @DisplayName("正常系：全項目が設定されている場合、そのまま値が反映されること")
    void from_allFieldsPresent() {
      PortfolioViewLogModel model =
          baseBuilder()
              .accountNo(new AccountNo(2L))
              .geoLocation(new IpGeoLocation(new Country("JP"), new Region("Tokyo")))
              .build();

      PortfolioViewLog actual = PortfolioViewLog.from(model);

      assertNull(actual.getPortfolioViewLogNo());
      assertEquals(1L, actual.getPortfolioAccountNo());
      assertEquals(3L, actual.getPortfolioNo());
      assertEquals(2L, actual.getAccountNo());
      assertEquals("https://example.com/", actual.getReferer());
      assertEquals("203.0.113.1", actual.getIpAddress());
      assertEquals("203.0.113.1", actual.getIpNetwork());
      assertEquals("JP", actual.getCountry());
      assertEquals("Tokyo", actual.getRegion());
      assertEquals(1L, actual.getCreatedBy());
      assertNull(actual.getCreatedAt());
    }

    @Test
    @Order(2)
    @DisplayName("異常系：閲覧者のアカウント番号・国・地域が未設定の場合、デフォルト値が反映されること")
    void from_optionalFieldsAbsent() {
      PortfolioViewLogModel model =
          baseBuilder().accountNo(null).geoLocation(IpGeoLocation.empty()).build();

      PortfolioViewLog actual = PortfolioViewLog.from(model);

      assertEquals(0L, actual.getAccountNo());
      assertEquals("", actual.getCountry());
      assertEquals("", actual.getRegion());
    }

    @Test
    @Order(3)
    @DisplayName("正常系：送信元がIPv6の場合、IPアドレスは元のまま、送信元ネットワークには/64のプレフィックスが反映されること")
    void from_ipv6() {
      PortfolioViewLogModel model =
          baseBuilder()
              .ipAddress(new IpAddress("2001:db8:1:2:3:4:5:6"))
              .geoLocation(IpGeoLocation.empty())
              .build();

      PortfolioViewLog actual = PortfolioViewLog.from(model);

      assertEquals("2001:db8:1:2:3:4:5:6", actual.getIpAddress());
      assertEquals("2001:db8:1:2::/64", actual.getIpNetwork());
    }
  }
}
