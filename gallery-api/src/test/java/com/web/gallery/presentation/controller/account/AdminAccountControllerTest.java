package com.web.gallery.presentation.controller.account;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.web.gallery.application.model.account.AccountModel;
import com.web.gallery.application.model.account.AccountModelList;
import com.web.gallery.application.model.account.AccountPageModel;
import com.web.gallery.application.service.account.AccountService;
import com.web.gallery.domain.constant.MessageConst;
import com.web.gallery.domain.enumeration.AuthorityEnum;
import com.web.gallery.domain.enumeration.ErrorEnum;
import com.web.gallery.domain.exception.UpdateFailureException;
import com.web.gallery.domain.model.account.AccountId;
import com.web.gallery.domain.model.account.AccountName;
import com.web.gallery.domain.model.account.AccountNo;
import com.web.gallery.domain.model.account.LastLoginDatetime;
import com.web.gallery.domain.model.account.LoginFailureCount;
import com.web.gallery.domain.model.common.IsDeleted;
import com.web.gallery.infrastructure.security.SessionHelper;
import com.web.gallery.presentation.controller.common.CommonControllerAdvice;
import com.web.gallery.presentation.converter.account.AccountConverter;
import java.nio.charset.StandardCharsets;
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
public class AdminAccountControllerTest {
  @InjectMocks private AdminAccountController adminAccountController;

  @Mock private AccountService accountService;

  @Mock private SessionHelper sessionHelper;

  @Spy private AccountConverter accountConverter = new AccountConverter();

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    JsonMapper jsonMapper = JsonMapper.builder().build();

    JacksonJsonHttpMessageConverter converter = new JacksonJsonHttpMessageConverter(jsonMapper);

    mockMvc =
        MockMvcBuilders.standaloneSetup(adminAccountController)
            .setMessageConverters(converter)
            .setControllerAdvice(new CommonControllerAdvice())
            .build();
  }

  private String readJsonFile(String fileName) throws Exception {
    return new String(
        new ClassPathResource("json/controller/AdminAccountControllerTest/" + fileName)
            .getInputStream()
            .readAllBytes(),
        StandardCharsets.UTF_8);
  }

  @Nested
  @Order(1)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class getAdminAccountList {
    @Test
    @Order(1)
    @DisplayName("正常系：管理者がアカウント一覧を取得できること")
    void getAdminAccountList_success() throws Exception {
      AccountModelList accountModels =
          AccountModelList.of(
              List.of(
                  AccountModel.builder()
                      .accountNo(new AccountNo(1L))
                      .accountId(new AccountId("aaaaaaaa"))
                      .accountName(new AccountName("AAAAAAAA"))
                      .authorityKbn(AuthorityEnum.ADMINISTRATOR)
                      .isDeleted(new IsDeleted(false))
                      .lastLoginDatetime(
                          new LastLoginDatetime(
                              OffsetDateTime.of(2024, 1, 1, 0, 0, 0, 0, ZoneOffset.ofHours(9))))
                      .loginFailureCount(new LoginFailureCount(0))
                      .build(),
                  AccountModel.builder()
                      .accountNo(new AccountNo(2L))
                      .accountId(new AccountId("bbbbbbbb"))
                      .accountName(new AccountName("BBBBBBBB"))
                      .authorityKbn(AuthorityEnum.MINI)
                      .isDeleted(new IsDeleted(true))
                      .lastLoginDatetime(
                          new LastLoginDatetime(
                              OffsetDateTime.of(2024, 1, 2, 0, 0, 0, 0, ZoneOffset.ofHours(9))))
                      .loginFailureCount(new LoginFailureCount(5))
                      .build()));

      doReturn(AccountPageModel.of(accountModels, false))
          .when(accountService)
          .getAccountListForAdmin(any());

      mockMvc
          .perform(get("/api/v1/admin/accounts"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.isLast").value(false))
          .andExpect(jsonPath("$.accountList[0].accountNo").value(1))
          .andExpect(jsonPath("$.accountList[0].accountId").value("aaaaaaaa"))
          .andExpect(jsonPath("$.accountList[0].accountName").value("AAAAAAAA"))
          .andExpect(jsonPath("$.accountList[0].authorityKbn").value("administrator"))
          .andExpect(jsonPath("$.accountList[0].isDeleted").value(false))
          .andExpect(jsonPath("$.accountList[0].loginFailureCount").value(0))
          .andExpect(jsonPath("$.accountList[1].accountNo").value(2))
          .andExpect(jsonPath("$.accountList[1].accountId").value("bbbbbbbb"))
          .andExpect(jsonPath("$.accountList[1].isDeleted").value(true))
          .andExpect(jsonPath("$.accountList[1].loginFailureCount").value(5));
    }

    @Test
    @Order(2)
    @DisplayName("正常系：アカウントが0件の場合は空リストを返すこと")
    void getAdminAccountList_empty() throws Exception {
      doReturn(AccountPageModel.of(AccountModelList.empty(), true))
          .when(accountService)
          .getAccountListForAdmin(any());

      mockMvc
          .perform(get("/api/v1/admin/accounts"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.isLast").value(true))
          .andExpect(jsonPath("$.accountList").isArray())
          .andExpect(jsonPath("$.accountList").isEmpty());
    }

    @Test
    @Order(3)
    @DisplayName("異常系：ページ番号が0以下。BadRequestExceptionをthrowする")
    void getAdminAccountList_BadRequestException_pageNo_not_positive() throws Exception {
      mockMvc
          .perform(get("/api/v1/admin/accounts").param("pageNo", "0"))
          .andExpect(status().isBadRequest());

      verify(accountService, times(0)).getAccountListForAdmin(any());
    }
  }

  @Nested
  @Order(2)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class unlockAccount {
    @Test
    @Order(1)
    @DisplayName("正常系：アカウントのロックを解除できること")
    void unlockAccount_success() throws Exception {
      doNothing().when(accountService).unlockAccount(new AccountNo(1L));

      mockMvc
          .perform(put("/api/v1/admin/accounts/1/unlock"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.httpStatus").value(200))
          .andExpect(jsonPath("$.isSuccess").value(true))
          .andExpect(jsonPath("$.message").value(MessageConst.UNLOCK_ACCOUNT));

      verify(accountService, times(1)).unlockAccount(new AccountNo(1L));
    }

    @Test
    @Order(2)
    @DisplayName("異常系：UpdateFailureExceptionが発生した場合は409を返すこと")
    void unlockAccount_updateFailure() throws Exception {
      doThrow(UpdateFailureException.class).when(accountService).unlockAccount(new AccountNo(999L));

      mockMvc.perform(put("/api/v1/admin/accounts/999/unlock")).andExpect(status().isConflict());
    }
  }

  @Nested
  @Order(3)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class lockAccount {
    @Test
    @Order(1)
    @DisplayName("正常系：アカウントを強制ロックできること")
    void lockAccount_success() throws Exception {
      doReturn(5L).when(sessionHelper).getAccountNo();
      doNothing().when(accountService).lockAccount(new AccountNo(5L), new AccountNo(1L));

      mockMvc
          .perform(put("/api/v1/admin/accounts/1/lock"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.httpStatus").value(200))
          .andExpect(jsonPath("$.isSuccess").value(true))
          .andExpect(jsonPath("$.message").value(MessageConst.LOCK_ACCOUNT));

      verify(accountService, times(1)).lockAccount(new AccountNo(5L), new AccountNo(1L));
    }

    @Test
    @Order(2)
    @DisplayName("異常系：UpdateFailureExceptionが発生した場合は409を返すこと")
    void lockAccount_updateFailure() throws Exception {
      doReturn(5L).when(sessionHelper).getAccountNo();
      doThrow(UpdateFailureException.class)
          .when(accountService)
          .lockAccount(new AccountNo(5L), new AccountNo(999L));

      mockMvc.perform(put("/api/v1/admin/accounts/999/lock")).andExpect(status().isConflict());
    }

    @Test
    @Order(3)
    @DisplayName("異常系：操作者本人または最後の管理者のロックでBadRequestExceptionが発生した場合は400を返すこと")
    void lockAccount_badRequest() throws Exception {
      doReturn(1L).when(sessionHelper).getAccountNo();
      doThrow(ErrorEnum.CANNOT_LOCK_OR_DEMOTE_OWN_ACCOUNT.toException())
          .when(accountService)
          .lockAccount(new AccountNo(1L), new AccountNo(1L));

      mockMvc
          .perform(put("/api/v1/admin/accounts/1/lock"))
          .andExpect(status().isBadRequest())
          .andExpect(
              jsonPath("$.message")
                  .value(ErrorEnum.CANNOT_LOCK_OR_DEMOTE_OWN_ACCOUNT.getErrorMessage()));
    }
  }

  @Nested
  @Order(4)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class updateAccountAuthority {
    @Test
    @Order(1)
    @DisplayName("正常系：アカウントの権限を変更できること")
    void updateAccountAuthority_success() throws Exception {
      doReturn(5L).when(sessionHelper).getAccountNo();
      doNothing().when(accountService).updateAccountAuthority(any(), any());

      mockMvc
          .perform(
              put("/api/v1/admin/accounts/1/authority")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(readJsonFile("authority_update_success.json")))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.httpStatus").value(200))
          .andExpect(jsonPath("$.isSuccess").value(true))
          .andExpect(jsonPath("$.message").value(MessageConst.UPDATE_ACCOUNT_AUTHORITY));

      verify(accountService, times(1)).updateAccountAuthority(eq(new AccountNo(5L)), any());
    }

    @Test
    @Order(2)
    @DisplayName("異常系：authorityKbnが未指定。BadRequestExceptionをthrowする")
    void updateAccountAuthority_BadRequestException_missing_authorityKbn() throws Exception {
      mockMvc
          .perform(
              put("/api/v1/admin/accounts/1/authority")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(readJsonFile("authority_update_badrequest_missing_authoritykbn.json")))
          .andExpect(status().isBadRequest());

      verify(accountService, times(0)).updateAccountAuthority(any(), any());
    }

    @Test
    @Order(3)
    @DisplayName("異常系：UpdateFailureExceptionが発生した場合は409を返すこと")
    void updateAccountAuthority_updateFailure() throws Exception {
      doReturn(5L).when(sessionHelper).getAccountNo();
      doThrow(UpdateFailureException.class)
          .when(accountService)
          .updateAccountAuthority(any(), any());

      mockMvc
          .perform(
              put("/api/v1/admin/accounts/999/authority")
                  .contentType(MediaType.APPLICATION_JSON)
                  .content(readJsonFile("authority_update_success.json")))
          .andExpect(status().isConflict());
    }
  }
}
