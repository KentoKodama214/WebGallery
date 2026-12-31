package com.web.gallery.domain.service;

import static org.junit.jupiter.api.Assertions.*;

import com.web.gallery.domain.model.account.AccountNo;
import com.web.gallery.domain.model.account.ActiveAdministratorAccountNos;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("test")
class AdministratorRetentionPolicyTest {
  private final AdministratorRetentionPolicy administratorRetentionPolicy =
      new AdministratorRetentionPolicy();

  @Nested
  @Order(1)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class isSelfOperation {
    @Test
    @Order(1)
    @DisplayName("正常系：操作者と操作対象が同じアカウントの場合、trueを返すこと")
    void isSelfOperation_same() {
      assertTrue(
          administratorRetentionPolicy.isSelfOperation(new AccountNo(1L), new AccountNo(1L)));
    }

    @Test
    @Order(2)
    @DisplayName("正常系：操作者と操作対象が異なるアカウントの場合、falseを返すこと")
    void isSelfOperation_different() {
      assertFalse(
          administratorRetentionPolicy.isSelfOperation(new AccountNo(1L), new AccountNo(2L)));
    }
  }

  @Nested
  @Order(2)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class leavesNoActiveAdministrator {
    @Test
    @Order(1)
    @DisplayName("正常系：操作対象が唯一の有効な管理者の場合、trueを返すこと")
    void leavesNoActiveAdministrator_lastAdministrator() {
      assertTrue(
          administratorRetentionPolicy.leavesNoActiveAdministrator(
              new AccountNo(1L), new ActiveAdministratorAccountNos(List.of(new AccountNo(1L)))));
    }

    @Test
    @Order(2)
    @DisplayName("正常系：操作対象のほかに有効な管理者が残る場合、falseを返すこと")
    void leavesNoActiveAdministrator_otherAdministratorRemains() {
      assertFalse(
          administratorRetentionPolicy.leavesNoActiveAdministrator(
              new AccountNo(1L),
              new ActiveAdministratorAccountNos(List.of(new AccountNo(1L), new AccountNo(2L)))));
    }

    @Test
    @Order(3)
    @DisplayName("正常系：操作対象が有効な管理者でない場合、管理者の人数が変わらないためfalseを返すこと")
    void leavesNoActiveAdministrator_targetIsNotAdministrator() {
      assertFalse(
          administratorRetentionPolicy.leavesNoActiveAdministrator(
              new AccountNo(3L), new ActiveAdministratorAccountNos(List.of(new AccountNo(1L)))));
      assertFalse(
          administratorRetentionPolicy.leavesNoActiveAdministrator(
              new AccountNo(3L), new ActiveAdministratorAccountNos(List.of())));
    }
  }
}
