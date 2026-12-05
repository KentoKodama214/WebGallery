package com.web.gallery.application.model.photo;

import com.web.gallery.domain.model.account.AccountId;
import com.web.gallery.domain.model.account.AccountName;
import com.web.gallery.domain.model.account.AccountNo;
import com.web.gallery.domain.model.photo.PortfolioNo;
import com.web.gallery.domain.model.photo.PortfolioTheme;
import com.web.gallery.domain.model.photo.ViewCount;
import lombok.Builder;
import lombok.NonNull;
import lombok.Value;

/** ポートフォリオごとの閲覧数の1件分の情報を受け渡すためのModelクラス */
@Value
@Builder
public class PortfolioViewCountModel {
  /** ポートフォリオ所有者のアカウント番号 */
  @NonNull private AccountNo accountNo;

  /** ポートフォリオ所有者のアカウントID */
  @NonNull private AccountId accountId;

  /** ポートフォリオ所有者のアカウント名 */
  @NonNull private AccountName accountName;

  /** ポートフォリオ番号 */
  @NonNull private PortfolioNo portfolioNo;

  /** ポートフォリオのテーマ */
  @NonNull private PortfolioTheme portfolioTheme;

  /** 閲覧数 */
  @NonNull private ViewCount viewCount;
}
