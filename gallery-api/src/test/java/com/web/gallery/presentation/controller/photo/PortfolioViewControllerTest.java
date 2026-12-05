package com.web.gallery.presentation.controller.photo;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.web.gallery.application.model.photo.PortfolioViewModel;
import com.web.gallery.application.service.photo.PortfolioViewService;
import com.web.gallery.domain.enumeration.ErrorEnum;
import com.web.gallery.domain.model.common.IpAddress;
import com.web.gallery.infrastructure.security.SessionHelper;
import com.web.gallery.infrastructure.web.ClientIpResolver;
import com.web.gallery.presentation.controller.common.CommonControllerAdvice;
import com.web.gallery.presentation.converter.photo.PortfolioConverter;
import java.nio.charset.StandardCharsets;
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
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.json.JsonMapper;

@ActiveProfiles("test")
@ExtendWith(MockitoExtension.class)
class PortfolioViewControllerTest {

  @InjectMocks private PortfolioViewController portfolioViewController;

  @Mock private PortfolioViewService portfolioViewService;

  @Mock private SessionHelper sessionHelper;

  @Mock private ClientIpResolver clientIpResolver;

  @Spy private PortfolioConverter portfolioConverter = new PortfolioConverter();

  private MockMvc mockMvc;

  private static final String VIEWS = "/api/v1/accounts/aaaaaaaa/portfolios/2/views";

  @BeforeEach
  void setUp() {
    lenient().doReturn(new IpAddress("203.0.113.1")).when(clientIpResolver).resolve(any());
    // 未ログイン時の実際の戻り値（null）を既定とする（Mockitoの既定値0Lはアカウント番号として不正な値のため）
    lenient().doReturn(null).when(sessionHelper).getAccountNo();

    mockMvc =
        MockMvcBuilders.standaloneSetup(portfolioViewController)
            .setMessageConverters(new JacksonJsonHttpMessageConverter(JsonMapper.builder().build()))
            .setControllerAdvice(new CommonControllerAdvice())
            .build();
  }

  private String readJsonFile(String fileName) throws Exception {
    return new String(
        new ClassPathResource("json/controller/PortfolioViewControllerTest/" + fileName)
            .getInputStream()
            .readAllBytes(),
        StandardCharsets.UTF_8);
  }

  @Nested
  @Order(1)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class recordPortfolioView {
    @Test
    @Order(1)
    @DisplayName("正常系：ログイン中の場合、閲覧者のアカウント番号・パスパラメータ・送信元IPアドレス・リファラを渡して記録し、204を返すこと")
    void recordPortfolioView_logged_in() throws Exception {
      doReturn(5L).when(sessionHelper).getAccountNo();

      mockMvc
          .perform(
              post(VIEWS)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(readJsonFile("view_success.json")))
          .andExpect(status().isNoContent());

      ArgumentCaptor<PortfolioViewModel> captor = ArgumentCaptor.forClass(PortfolioViewModel.class);
      verify(portfolioViewService).recordView(captor.capture());
      PortfolioViewModel actual = captor.getValue();
      assertEquals(5L, actual.getAccountNo().value());
      assertEquals("aaaaaaaa", actual.getPortfolioAccountId().value());
      assertEquals(2L, actual.getPortfolioNo().value());
      assertEquals("203.0.113.1", actual.getIpAddress().value());
      assertEquals("https://example.com/", actual.getReferer().value());
    }

    @Test
    @Order(2)
    @DisplayName("正常系：未ログインでリファラ未指定の場合、閲覧者のアカウント番号はnull、リファラは空文字で記録し、204を返すこと")
    void recordPortfolioView_anonymous_without_referer() throws Exception {
      mockMvc
          .perform(
              post(VIEWS)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(readJsonFile("view_without_referer.json")))
          .andExpect(status().isNoContent());

      ArgumentCaptor<PortfolioViewModel> captor = ArgumentCaptor.forClass(PortfolioViewModel.class);
      verify(portfolioViewService).recordView(captor.capture());
      assertNull(captor.getValue().getAccountNo());
      assertEquals("", captor.getValue().getReferer().value());
    }

    @Test
    @Order(3)
    @DisplayName("異常系：リファラが2048文字を超える場合、400を返し記録しないこと")
    void recordPortfolioView_badrequest_referer_too_long() throws Exception {
      mockMvc
          .perform(
              post(VIEWS)
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(readJsonFile("view_badrequest_referer_too_long.json")))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.message").value(ErrorEnum.INVALID_INPUT.getErrorMessage()));

      verify(portfolioViewService, times(0)).recordView(any());
    }

    @Test
    @Order(4)
    @DisplayName("異常系：アカウントIDの形式が不正な場合、400を返し記録しないこと")
    void recordPortfolioView_badrequest_invalid_accountId() throws Exception {
      mockMvc
          .perform(
              post("/api/v1/accounts/short/portfolios/2/views")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(readJsonFile("view_success.json")))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.message").value(ErrorEnum.INVALID_INPUT.getErrorMessage()));

      verify(portfolioViewService, times(0)).recordView(any());
    }

    @Test
    @Order(5)
    @DisplayName("異常系：ポートフォリオ番号が0以下の場合、400を返し記録しないこと")
    void recordPortfolioView_badrequest_invalid_portfolioNo() throws Exception {
      mockMvc
          .perform(
              post("/api/v1/accounts/aaaaaaaa/portfolios/0/views")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(readJsonFile("view_success.json")))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.message").value(ErrorEnum.INVALID_INPUT.getErrorMessage()));

      verify(portfolioViewService, times(0)).recordView(any());
    }
  }
}
