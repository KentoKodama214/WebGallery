package com.web.gallery.domain.model.account;

import java.io.Serializable;
import java.util.List;

/**
 * 有効な管理者（管理者権限を持ち、削除・ロックされていない）のアカウント番号一覧の値オブジェクト
 *
 * @param values 有効な管理者のアカウント番号一覧
 */
public record ActiveAdministratorAccountNos(List<AccountNo> values) implements Serializable {

  /** コンパクトコンストラクタ（nullの場合は空リストとし、不変リストとして保持する） */
  public ActiveAdministratorAccountNos {
    values = values == null ? List.of() : List.copyOf(values);
  }

  /**
   * 指定したアカウント番号が有効な管理者に含まれるかどうかを判定する
   *
   * @param accountNo アカウント番号
   * @return 含まれる場合、true
   */
  public boolean contains(AccountNo accountNo) {
    return values.contains(accountNo);
  }

  /**
   * 有効な管理者の人数を返す
   *
   * @return 有効な管理者の人数
   */
  public int size() {
    return values.size();
  }
}
