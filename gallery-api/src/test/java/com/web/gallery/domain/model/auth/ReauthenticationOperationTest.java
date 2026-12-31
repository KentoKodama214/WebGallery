package com.web.gallery.domain.model.auth;

import static org.junit.jupiter.api.Assertions.*;

import com.web.gallery.domain.enumeration.ReauthenticationOperationEnum;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("test")
class ReauthenticationOperationTest {

  @Nested
  @Order(1)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class constructor {
    @Test
    @Order(1)
    @DisplayName("正常系：none以外の対象操作を指定した場合、インスタンスが生成されること")
    void constructor_success() {
      ReauthenticationOperation actual =
          new ReauthenticationOperation(ReauthenticationOperationEnum.PASSKEY_DELETION);

      assertEquals(ReauthenticationOperationEnum.PASSKEY_DELETION, actual.value());
    }

    @Test
    @Order(2)
    @DisplayName("異常系：nullを指定した場合、IllegalArgumentExceptionをthrowすること")
    void constructor_null() {
      assertThrows(IllegalArgumentException.class, () -> new ReauthenticationOperation(null));
    }

    @Test
    @Order(3)
    @DisplayName("異常系：noneを指定した場合、IllegalArgumentExceptionをthrowすること")
    void constructor_none() {
      assertThrows(
          IllegalArgumentException.class,
          () -> new ReauthenticationOperation(ReauthenticationOperationEnum.NONE));
    }
  }
}
