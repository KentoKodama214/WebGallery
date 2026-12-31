package com.web.gallery.domain.model.common;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("test")
class IpAddressTest {

  @Nested
  @Order(1)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class constructor {
    @Test
    @Order(1)
    @DisplayName("正常系：nullでない値を指定した場合、インスタンスが生成されること")
    void constructor_success() {
      IpAddress actual = new IpAddress("192.168.0.1");

      assertEquals("192.168.0.1", actual.value());
    }

    @Test
    @Order(2)
    @DisplayName("異常系：nullを指定した場合、IllegalArgumentExceptionをスローすること")
    void constructor_null() {
      assertThrows(IllegalArgumentException.class, () -> new IpAddress(null));
    }
  }

  @Nested
  @Order(2)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class toNetwork {
    @Test
    @Order(1)
    @DisplayName("正常系：IPv4アドレスの場合、アドレスそのものを返すこと")
    void toNetwork_ipv4() {
      assertEquals(new IpNetwork("192.168.0.1"), new IpAddress("192.168.0.1").toNetwork());
    }

    @Test
    @Order(2)
    @DisplayName("正常系：IPv6アドレスの場合、/64のプレフィックスを返すこと")
    void toNetwork_ipv6() {
      assertEquals(
          new IpNetwork("2001:db8:1:2::/64"), new IpAddress("2001:db8:1:2:3:4:5:6").toNetwork());
    }

    @Test
    @Order(3)
    @DisplayName("正常系：同じ/64に属するIPv6アドレスは、表記が違っても同じ値になること")
    void toNetwork_ipv6_sameNetwork() {
      assertEquals(
          new IpNetwork("2001:db8:1:2::/64"),
          new IpAddress("2001:0db8:0001:0002:ffff:ffff:ffff:ffff").toNetwork());
    }

    @Test
    @Order(4)
    @DisplayName("正常系：省略表記（::）のIPv6アドレスも/64のプレフィックスにすること")
    void toNetwork_ipv6_compressed() {
      assertEquals(new IpNetwork("2001:db8:0:0::/64"), new IpAddress("2001:db8::1").toNetwork());
    }

    @Test
    @Order(5)
    @DisplayName("正常系：ゾーンID付きのIPv6アドレスは、ゾーンIDを除いて/64のプレフィックスにすること")
    void toNetwork_ipv6_zoneId() {
      assertEquals(new IpNetwork("fe80:0:0:0::/64"), new IpAddress("fe80::1%eth0").toNetwork());
    }

    @Test
    @Order(6)
    @DisplayName("正常系：IPv4射影アドレスの場合、IPv4アドレスとして返すこと")
    void toNetwork_ipv4Mapped() {
      assertEquals(new IpNetwork("192.0.2.1"), new IpAddress("::ffff:192.0.2.1").toNetwork());
    }

    @Test
    @Order(7)
    @DisplayName("正常系：IPアドレスとして解釈できない値の場合、元の値のまま返すこと")
    void toNetwork_unknown() {
      assertEquals(new IpNetwork("unknown"), new IpAddress("unknown").toNetwork());
    }

    @Test
    @Order(8)
    @DisplayName("正常系：空文字の場合、空文字を返すこと")
    void toNetwork_empty() {
      assertEquals(new IpNetwork(""), new IpAddress("").toNetwork());
    }

    @Test
    @Order(9)
    @DisplayName("正常系：IPv6のリテラルに使えない文字を含む場合、名前解決せずに元の値のまま返すこと")
    void toNetwork_hostnameLike() {
      assertEquals(
          new IpNetwork("example.com:8080"), new IpAddress("example.com:8080").toNetwork());
    }

    @Test
    @Order(10)
    @DisplayName("正常系：IPv6として不正な値の場合、元の値のまま返すこと")
    void toNetwork_invalidIpv6() {
      assertEquals(new IpNetwork("2001:db8:::1"), new IpAddress("2001:db8:::1").toNetwork());
    }
  }
}
