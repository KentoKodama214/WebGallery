package com.web.gallery.infrastructure.persistence.type_handler;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.web.gallery.domain.enumeration.ReauthenticationOperationEnum;
import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import org.apache.ibatis.type.JdbcType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("test")
@ExtendWith(MockitoExtension.class)
class ReauthenticationOperationEnumTypeHandlerTest {
  @InjectMocks
  private ReauthenticationOperationEnumTypeHandler reauthenticationOperationEnumTypeHandler;

  @Mock private PreparedStatement preparedStatement;
  @Mock private ResultSet resultSet;
  @Mock private CallableStatement callableStatement;

  @Nested
  @Order(1)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class setNonNullParameter {
    @Test
    @Order(1)
    @DisplayName("正常系：Enum値に対応するDB保存値がPreparedStatementに設定されること")
    void setNonNullParameter_success() throws SQLException {
      reauthenticationOperationEnumTypeHandler.setNonNullParameter(
          preparedStatement, 1, ReauthenticationOperationEnum.ACCOUNT_DELETION, JdbcType.VARCHAR);

      verify(preparedStatement, times(1))
          .setString(1, ReauthenticationOperationEnum.ACCOUNT_DELETION.getDbValue());
    }
  }

  @Nested
  @Order(2)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class getNullableResultByColumnName {
    @Test
    @Order(1)
    @DisplayName("正常系：DB保存値がPASSKEY_REGISTRATIONに対応する場合、PASSKEY_REGISTRATIONを返すこと")
    void getNullableResultByColumnName_registration() throws SQLException {
      doReturn(ReauthenticationOperationEnum.PASSKEY_REGISTRATION.getDbValue())
          .when(resultSet)
          .getString("operation_kbn");

      ReauthenticationOperationEnum actual =
          reauthenticationOperationEnumTypeHandler.getNullableResult(resultSet, "operation_kbn");

      assertEquals(ReauthenticationOperationEnum.PASSKEY_REGISTRATION, actual);
    }

    @Test
    @Order(2)
    @DisplayName("正常系：DB保存値がACCOUNT_DELETIONに対応する場合、ACCOUNT_DELETIONを返すこと")
    void getNullableResultByColumnName_authentication() throws SQLException {
      doReturn(ReauthenticationOperationEnum.ACCOUNT_DELETION.getDbValue())
          .when(resultSet)
          .getString("operation_kbn");

      ReauthenticationOperationEnum actual =
          reauthenticationOperationEnumTypeHandler.getNullableResult(resultSet, "operation_kbn");

      assertEquals(ReauthenticationOperationEnum.ACCOUNT_DELETION, actual);
    }

    @Test
    @Order(3)
    @DisplayName("異常系：DB値がnullの場合、nullを返すこと")
    void getNullableResultByColumnName_null() throws SQLException {
      doReturn(null).when(resultSet).getString("operation_kbn");

      assertNull(
          reauthenticationOperationEnumTypeHandler.getNullableResult(resultSet, "operation_kbn"));
    }

    @Test
    @Order(4)
    @DisplayName("異常系：DB保存値に一致するEnum値がない場合、nullを返すこと")
    void getNullableResultByColumnName_unmatched() throws SQLException {
      doReturn("unknown").when(resultSet).getString("operation_kbn");

      assertNull(
          reauthenticationOperationEnumTypeHandler.getNullableResult(resultSet, "operation_kbn"));
    }
  }

  @Nested
  @Order(3)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class getNullableResultByColumnIndex {
    @Test
    @Order(1)
    @DisplayName("正常系：DB保存値に一致するEnum値を返すこと")
    void getNullableResultByColumnIndex_matched() throws SQLException {
      doReturn(ReauthenticationOperationEnum.PASSKEY_REGISTRATION.getDbValue())
          .when(resultSet)
          .getString(1);

      assertEquals(
          ReauthenticationOperationEnum.PASSKEY_REGISTRATION,
          reauthenticationOperationEnumTypeHandler.getNullableResult(resultSet, 1));
    }
  }

  @Nested
  @Order(4)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class getNullableResultByCallableStatement {
    @Test
    @Order(1)
    @DisplayName("正常系：DB保存値に一致するEnum値を返すこと")
    void getNullableResultByCallableStatement_matched() throws SQLException {
      doReturn(ReauthenticationOperationEnum.ACCOUNT_DELETION.getDbValue())
          .when(callableStatement)
          .getString(1);

      assertEquals(
          ReauthenticationOperationEnum.ACCOUNT_DELETION,
          reauthenticationOperationEnumTypeHandler.getNullableResult(callableStatement, 1));
    }
  }
}
