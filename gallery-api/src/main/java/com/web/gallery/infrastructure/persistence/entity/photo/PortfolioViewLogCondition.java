package com.web.gallery.infrastructure.persistence.entity.photo;

import lombok.Builder;
import lombok.Data;

/** ポートフォリオ閲覧ログテーブルの抽出条件クラス */
@Data
@Builder
public class PortfolioViewLogCondition {
  /** ポートフォリオアカウント番号 */
  private Long portfolioAccountNo;

  /** ポートフォリオ番号 */
  private Long portfolioNo;

  /**
   * ポートフォリオアカウント番号で削除用の抽出条件を生成する（アカウント削除時に使用する）
   *
   * @param portfolioAccountNo ポートフォリオアカウント番号
   * @return {@link PortfolioViewLogCondition}
   */
  public static PortfolioViewLogCondition byPortfolioAccountNo(Long portfolioAccountNo) {
    return PortfolioViewLogCondition.builder().portfolioAccountNo(portfolioAccountNo).build();
  }

  /**
   * ポートフォリオアカウント番号・ポートフォリオ番号で削除用の抽出条件を生成する（ポートフォリオ削除時に使用する）
   *
   * @param portfolioAccountNo ポートフォリオアカウント番号
   * @param portfolioNo ポートフォリオ番号
   * @return {@link PortfolioViewLogCondition}
   */
  public static PortfolioViewLogCondition byAccountAndPortfolio(
      Long portfolioAccountNo, Long portfolioNo) {
    return PortfolioViewLogCondition.builder()
        .portfolioAccountNo(portfolioAccountNo)
        .portfolioNo(portfolioNo)
        .build();
  }
}
