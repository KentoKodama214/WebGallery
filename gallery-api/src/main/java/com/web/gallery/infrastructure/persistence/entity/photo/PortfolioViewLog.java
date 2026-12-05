package com.web.gallery.infrastructure.persistence.entity.photo;

import com.web.gallery.application.model.photo.PortfolioViewLogModel;
import java.time.OffsetDateTime;
import lombok.Builder;
import lombok.Data;

/**
 * ポートフォリオ閲覧ログテーブルのEntityクラス
 *
 * @author Kento Kodama
 * @version 1.0.0
 * @since 1.0.0
 */
@Data
@Builder
public class PortfolioViewLog {
  /** ポートフォリオ閲覧ログNo */
  private Long portfolioViewLogNo;

  /** ポートフォリオアカウント番号 */
  private Long portfolioAccountNo;

  /** ポートフォリオ番号 */
  private Long portfolioNo;

  /** 閲覧者のアカウント番号（未ログインの場合は0） */
  private Long accountNo;

  /** リファラ（取得できない場合は空文字） */
  private String referer;

  /** 送信元IPアドレス */
  private String ipAddress;

  /** 国（未解決時は空文字） */
  private String country;

  /** 地域（未解決時は空文字） */
  private String region;

  /** 作成者 */
  private Long createdBy;

  /** 作成日時 */
  private OffsetDateTime createdAt;

  /**
   * PortfolioViewLogModelからPortfolioViewLogエンティティを生成する
   *
   * @param model {@link PortfolioViewLogModel}
   * @return {@link PortfolioViewLog}
   */
  public static PortfolioViewLog from(PortfolioViewLogModel model) {
    return PortfolioViewLog.builder()
        .portfolioAccountNo(model.getPortfolioAccountNo().value())
        .portfolioNo(model.getPortfolioNo().value())
        .accountNo(model.getAccountNo() != null ? model.getAccountNo().value() : 0L)
        .referer(model.getReferer().value())
        .ipAddress(model.getIpAddress().value())
        .country(
            model.getGeoLocation().country() != null
                ? model.getGeoLocation().country().value()
                : "")
        .region(
            model.getGeoLocation().region() != null ? model.getGeoLocation().region().value() : "")
        .createdBy(model.getPortfolioAccountNo().value())
        .build();
  }
}
