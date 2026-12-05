package com.web.gallery.application.model.photo;

import com.web.gallery.domain.model.account.AccountNo;
import com.web.gallery.domain.model.common.IpAddress;
import com.web.gallery.domain.model.common.IpGeoLocation;
import com.web.gallery.domain.model.common.Referer;
import com.web.gallery.domain.model.photo.PortfolioNo;
import lombok.Builder;
import lombok.NonNull;
import lombok.Value;

/**
 * ポートフォリオ閲覧ログを受け渡すためのModelクラス
 *
 * @author Kento Kodama
 * @version 1.0.0
 * @since 1.0.0
 */
@Value
@Builder
public class PortfolioViewLogModel {
  /** ポートフォリオアカウント番号（閲覧対象ポートフォリオの所有者） */
  @NonNull private AccountNo portfolioAccountNo;

  /** ポートフォリオ番号 */
  @NonNull private PortfolioNo portfolioNo;

  /** 閲覧者のアカウント番号（ログイン中の場合のみ設定。未ログインの場合はnull） */
  private AccountNo accountNo;

  /** リファラ */
  @NonNull private Referer referer;

  /** 送信元IPアドレス */
  @NonNull private IpAddress ipAddress;

  /** 国・地域 */
  @NonNull private IpGeoLocation geoLocation;
}
