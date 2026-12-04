package com.web.gallery.application.model.photo;

import com.web.gallery.domain.model.account.AccountId;
import com.web.gallery.domain.model.account.AccountNo;
import com.web.gallery.domain.model.common.IpAddress;
import com.web.gallery.domain.model.common.Referer;
import com.web.gallery.domain.model.photo.PortfolioNo;
import lombok.Builder;
import lombok.NonNull;
import lombok.Value;

/**
 * 公開ページでのポートフォリオの閲覧を記録するために必要な情報を受け渡すためのModelクラス
 *
 * @author Kento Kodama
 * @version 1.0.0
 * @since 1.0.0
 */
@Value
@Builder
public class PortfolioViewModel {
  /** 閲覧者のアカウント番号（ログイン中の場合のみ設定。未ログインの場合はnull） */
  private AccountNo accountNo;

  /** ポートフォリオ所有者のアカウントID */
  @NonNull private AccountId portfolioAccountId;

  /** ポートフォリオ番号 */
  @NonNull private PortfolioNo portfolioNo;

  /** 送信元IPアドレス */
  @NonNull private IpAddress ipAddress;

  /** リファラ */
  @NonNull private Referer referer;
}
