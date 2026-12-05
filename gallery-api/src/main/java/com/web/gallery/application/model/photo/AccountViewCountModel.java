package com.web.gallery.application.model.photo;

import com.web.gallery.domain.model.account.AccountId;
import com.web.gallery.domain.model.account.AccountName;
import com.web.gallery.domain.model.account.AccountNo;
import com.web.gallery.domain.model.photo.ViewCount;
import lombok.Builder;
import lombok.NonNull;
import lombok.Value;

/** 閲覧対象（写真・ポートフォリオ）の所有者アカウントごとの閲覧数の1件分の情報を受け渡すためのModelクラス */
@Value
@Builder
public class AccountViewCountModel {
  /** 所有者のアカウント番号 */
  @NonNull private AccountNo accountNo;

  /** 所有者のアカウントID */
  @NonNull private AccountId accountId;

  /** 所有者のアカウント名 */
  @NonNull private AccountName accountName;

  /** 閲覧数 */
  @NonNull private ViewCount viewCount;
}
