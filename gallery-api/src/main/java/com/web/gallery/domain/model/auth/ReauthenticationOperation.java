package com.web.gallery.domain.model.auth;

import com.web.gallery.domain.enumeration.ReauthenticationOperationEnum;
import java.io.Serializable;

/**
 * 本人確認（再認証）の対象操作の値オブジェクト
 *
 * @param value 本人確認の対象操作
 */
public record ReauthenticationOperation(ReauthenticationOperationEnum value)
    implements Serializable {

  /**
   * コンパクトコンストラクタ
   *
   * @throws IllegalArgumentException nullの場合、または本人確認用以外を表すnoneの場合
   */
  public ReauthenticationOperation {
    if (value == null) {
      throw new IllegalArgumentException("本人確認の対象操作はnullにできません");
    }
    if (value == ReauthenticationOperationEnum.NONE) {
      throw new IllegalArgumentException("本人確認の対象操作にnoneは指定できません");
    }
  }
}
