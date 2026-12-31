package com.web.gallery.domain.model.account;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("test")
class ActiveAdministratorAccountNosTest {

  @Nested
  @Order(1)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class constructor {
    @Test
    @Order(1)
    @DisplayName("正常系：指定したアカウント番号一覧を保持し、元のリストを変更しても影響を受けないこと")
    void constructor_success() {
      List<AccountNo> source = new ArrayList<>(List.of(new AccountNo(1L), new AccountNo(2L)));
      ActiveAdministratorAccountNos actual = new ActiveAdministratorAccountNos(source);
      source.add(new AccountNo(3L));

      assertEquals(List.of(new AccountNo(1L), new AccountNo(2L)), actual.values());
      assertThrows(
          UnsupportedOperationException.class, () -> actual.values().add(new AccountNo(4L)));
    }

    @Test
    @Order(2)
    @DisplayName("正常系：nullを指定した場合、空のリストを保持すること")
    void constructor_null() {
      ActiveAdministratorAccountNos actual = new ActiveAdministratorAccountNos(null);

      assertTrue(actual.values().isEmpty());
      assertEquals(0, actual.size());
    }
  }

  @Nested
  @Order(2)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class containsAndSize {
    @Test
    @Order(1)
    @DisplayName("正常系：含まれるアカウント番号の場合はtrue、含まれない場合はfalseを返し、人数を返すこと")
    void containsAndSize_success() {
      ActiveAdministratorAccountNos actual =
          new ActiveAdministratorAccountNos(List.of(new AccountNo(1L), new AccountNo(2L)));

      assertTrue(actual.contains(new AccountNo(1L)));
      assertFalse(actual.contains(new AccountNo(3L)));
      assertEquals(2, actual.size());
    }
  }
}
