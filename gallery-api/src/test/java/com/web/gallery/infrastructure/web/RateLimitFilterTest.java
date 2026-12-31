package com.web.gallery.infrastructure.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;

/** {@link RateLimitFilter} のユニットテスト */
@ActiveProfiles("test")
@ExtendWith(MockitoExtension.class)
class RateLimitFilterTest {

  @Mock private RateLimiter rateLimiter;

  private RateLimitFilter rateLimitFilter;

  private static RateLimitConfig config(boolean enabled) {
    return new RateLimitConfig(
        enabled,
        new RateLimitConfig.Bucket(10, 60),
        new RateLimitConfig.Bucket(5, 3600),
        new RateLimitConfig.Bucket(240, 60),
        new RateLimitConfig.Bucket(60, 60));
  }

  @BeforeEach
  void setUp() {
    rateLimitFilter = new RateLimitFilter(config(true), rateLimiter, new ClientIpResolver());
  }

  private MockHttpServletRequest request(String method, String uri) {
    MockHttpServletRequest request = new MockHttpServletRequest(method, uri);
    request.setRemoteAddr("203.0.113.9");
    return request;
  }

  @Nested
  @Order(1)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class doFilter {
    @Test
    @Order(1)
    @DisplayName("上限内なら後続フィルターへ処理を渡す")
    void passesThroughWhenUnderLimit() throws Exception {
      when(rateLimiter.tryAcquire(any(), any())).thenReturn(true);
      MockHttpServletResponse response = new MockHttpServletResponse();
      MockFilterChain chain = new MockFilterChain();

      rateLimitFilter.doFilter(request("GET", "/api/v1/accounts"), response, chain);

      assertEquals(200, response.getStatus());
      assertNotNull(chain.getRequest());
      assertEquals(
          "/api/v1/accounts", ((MockHttpServletRequest) chain.getRequest()).getRequestURI());
    }

    @Test
    @Order(2)
    @DisplayName("上限超過なら429を返し後続フィルターを呼ばない")
    void blocksWhenOverLimit() throws Exception {
      when(rateLimiter.tryAcquire(any(), any())).thenReturn(false);
      MockHttpServletResponse response = new MockHttpServletResponse();
      FilterChain chain = org.mockito.Mockito.mock(FilterChain.class);

      rateLimitFilter.doFilter(request("POST", "/api/v1/auth/login"), response, chain);

      assertEquals(429, response.getStatus());
      assertEquals("60", response.getHeader("Retry-After"));
      assertTrue(response.getContentAsString().contains("E-A-0003"));
      verify(chain, never()).doFilter(any(), any());
    }

    @Test
    @Order(3)
    @DisplayName("パスキーログイン・復旧のパスは AUTH カテゴリのキーで判定する")
    void loginUsesAuthCategory() throws Exception {
      when(rateLimiter.tryAcquire(eq("203.0.113.9|AUTH"), any())).thenReturn(true);

      for (String path :
          new String[] {
            "/api/v1/auth/passkey/options",
            "/api/v1/auth/passkey/login",
            "/api/v1/auth/recovery/options",
            "/api/v1/auth/recovery/login"
          }) {
        rateLimitFilter.doFilter(
            request("POST", path), new MockHttpServletResponse(), new MockFilterChain());
      }

      verify(rateLimiter, times(4)).tryAcquire(eq("203.0.113.9|AUTH"), any());
    }

    @Test
    @Order(3)
    @DisplayName("新規登録オプション発行POSTは REGISTER カテゴリのキーで判定する")
    void signupOptionsUsesRegisterCategory() throws Exception {
      when(rateLimiter.tryAcquire(eq("203.0.113.9|REGISTER"), any())).thenReturn(true);

      rateLimitFilter.doFilter(
          request("POST", "/api/v1/accounts/signup-options"),
          new MockHttpServletResponse(),
          new MockFilterChain());

      verify(rateLimiter).tryAcquire(eq("203.0.113.9|REGISTER"), any());
    }

    @Test
    @Order(4)
    @DisplayName("アカウント登録POSTは REGISTER カテゴリのキーで判定する")
    void registerUsesRegisterCategory() throws Exception {
      when(rateLimiter.tryAcquire(eq("203.0.113.9|REGISTER"), any())).thenReturn(true);
      MockHttpServletResponse response = new MockHttpServletResponse();

      rateLimitFilter.doFilter(
          request("POST", "/api/v1/accounts"), response, new MockFilterChain());

      verify(rateLimiter).tryAcquire(eq("203.0.113.9|REGISTER"), any());
    }

    @Test
    @Order(5)
    @DisplayName("ポートフォリオ閲覧記録POSTは VIEW_LOG カテゴリのキーで判定し、閲覧記録以外のポートフォリオAPIは GENERAL で判定する")
    void portfolioViewUsesViewLogCategory() throws Exception {
      when(rateLimiter.tryAcquire(eq("203.0.113.9|VIEW_LOG"), any())).thenReturn(true);
      when(rateLimiter.tryAcquire(eq("203.0.113.9|GENERAL"), any())).thenReturn(true);

      rateLimitFilter.doFilter(
          request("POST", "/api/v1/accounts/aaaaaaaa/portfolios/3/views"),
          new MockHttpServletResponse(),
          new MockFilterChain());
      rateLimitFilter.doFilter(
          request("GET", "/api/v1/accounts/aaaaaaaa/portfolios/3"),
          new MockHttpServletResponse(),
          new MockFilterChain());

      verify(rateLimiter).tryAcquire(eq("203.0.113.9|VIEW_LOG"), any());
      verify(rateLimiter).tryAcquire(eq("203.0.113.9|GENERAL"), any());
    }

    @Test
    @Order(5)
    @DisplayName("トークンリフレッシュは GENERAL カテゴリのキーで判定する")
    void refreshUsesGeneralCategory() throws Exception {
      when(rateLimiter.tryAcquire(eq("203.0.113.9|GENERAL"), any())).thenReturn(true);
      MockHttpServletResponse response = new MockHttpServletResponse();

      rateLimitFilter.doFilter(
          request("POST", "/api/v1/auth/refresh"), response, new MockFilterChain());

      verify(rateLimiter).tryAcquire(eq("203.0.113.9|GENERAL"), any());
    }

    @Test
    @Order(6)
    @DisplayName("無効化されている場合はカウントせず素通しする")
    void skipsWhenDisabled() throws Exception {
      rateLimitFilter = new RateLimitFilter(config(false), rateLimiter, new ClientIpResolver());
      MockHttpServletResponse response = new MockHttpServletResponse();

      rateLimitFilter.doFilter(
          request("POST", "/api/v1/auth/login"), response, new MockFilterChain());

      verify(rateLimiter, never()).tryAcquire(any(), any());
    }

    @Test
    @Order(7)
    @DisplayName("/api/** 以外のパスはカウントせず素通しする")
    void skipsNonApiPath() throws Exception {
      MockHttpServletResponse response = new MockHttpServletResponse();

      rateLimitFilter.doFilter(request("GET", "/scalar"), response, new MockFilterChain());

      verify(rateLimiter, never()).tryAcquire(any(), any());
    }

    @Test
    @Order(8)
    @DisplayName("送信元がIPv6の場合は、同じ/64のアドレスを同じ送信元として、/64のプレフィックスのキーで判定する")
    void ipv6UsesNetworkKey() throws Exception {
      when(rateLimiter.tryAcquire(eq("2001:db8:1:2::/64|GENERAL"), any())).thenReturn(true);

      for (String address : new String[] {"2001:db8:1:2::1", "2001:db8:1:2:ffff:ffff:ffff:ffff"}) {
        MockHttpServletRequest request = request("GET", "/api/v1/prefectures");
        request.setRemoteAddr(address);
        rateLimitFilter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());
      }

      // /64内でアドレスを変えても、同じ送信元として数える（アドレス単位だと制限をすり抜けられるため）
      verify(rateLimiter, times(2)).tryAcquire(eq("2001:db8:1:2::/64|GENERAL"), any());
    }
  }
}
