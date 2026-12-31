package com.web.gallery.domain.service;

import com.web.gallery.domain.model.account.AccountNo;
import com.web.gallery.domain.model.account.ActiveAdministratorAccountNos;
import org.springframework.stereotype.Component;

/**
 * 管理者によるアカウントのロック・降格で、管理者が不在にならないことを判定するドメインサービス
 *
 * <p>パスキーのみの認証のため、有効な管理者が0人になると、ロック解除や権限付与をDBの直接操作以外で行えなくなる
 */
@Component
public class AdministratorRetentionPolicy {

  /**
   * 操作者本人に対する操作かどうかを判定する
   *
   * @param operatorAccountNo 操作者のアカウント番号
   * @param targetAccountNo 操作対象のアカウント番号
   * @return 本人に対する操作の場合、true
   */
  public Boolean isSelfOperation(AccountNo operatorAccountNo, AccountNo targetAccountNo) {
    return operatorAccountNo.equals(targetAccountNo);
  }

  /**
   * 操作対象のアカウントをロック・降格すると、有効な管理者が0人になるかどうかを判定する
   *
   * <p>操作対象が有効な管理者でない場合は、管理者の人数が変わらないためfalseを返す
   *
   * @param targetAccountNo 操作対象のアカウント番号
   * @param activeAdministrators 操作前の有効な管理者のアカウント番号一覧
   * @return 有効な管理者が0人になる場合、true
   */
  public Boolean leavesNoActiveAdministrator(
      AccountNo targetAccountNo, ActiveAdministratorAccountNos activeAdministrators) {
    return activeAdministrators.contains(targetAccountNo) && activeAdministrators.size() <= 1;
  }
}
