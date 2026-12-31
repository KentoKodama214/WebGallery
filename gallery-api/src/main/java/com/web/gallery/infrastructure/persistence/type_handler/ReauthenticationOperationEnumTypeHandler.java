package com.web.gallery.infrastructure.persistence.type_handler;

import com.web.gallery.domain.enumeration.ReauthenticationOperationEnum;
import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;

/** 本人確認の対象操作のJavaとPostgresのEnum型を仲介する型変換クラス */
public class ReauthenticationOperationEnumTypeHandler
    extends BaseTypeHandler<ReauthenticationOperationEnum> {
  // Java -> DB (WHERE句やINSERTで使用)
  @Override
  public void setNonNullParameter(
      PreparedStatement ps, int i, ReauthenticationOperationEnum parameter, JdbcType jdbcType)
      throws SQLException {
    ps.setString(i, parameter.getDbValue());
  }

  // DB -> Java (SELECTの結果取得で使用)
  @Override
  public ReauthenticationOperationEnum getNullableResult(ResultSet rs, String columnName)
      throws SQLException {
    return fromDbValue(rs.getString(columnName));
  }

  @Override
  public ReauthenticationOperationEnum getNullableResult(ResultSet rs, int columnIndex)
      throws SQLException {
    return fromDbValue(rs.getString(columnIndex));
  }

  @Override
  public ReauthenticationOperationEnum getNullableResult(CallableStatement cs, int columnIndex)
      throws SQLException {
    return fromDbValue(cs.getString(columnIndex));
  }

  private ReauthenticationOperationEnum fromDbValue(String dbValue) {
    if (dbValue == null) return null;
    for (ReauthenticationOperationEnum value : ReauthenticationOperationEnum.values()) {
      if (value.getDbValue().equals(dbValue)) return value;
    }
    return null;
  }
}
