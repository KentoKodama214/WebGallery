package com.web.gallery.infrastructure.persistence.dto.photo;

import lombok.Data;

/** ポートフォリオごとの閲覧数の1件分のデータを保持するDtoクラス */
@Data
public class PortfolioViewCountDto {
  /** ポートフォリオ所有者のアカウント番号 */
  private Long accountNo;

  /** ポートフォリオ所有者のアカウントID */
  private String accountId;

  /** ポートフォリオ所有者のアカウント名 */
  private String accountName;

  /** ポートフォリオ番号 */
  private Long portfolioNo;

  /** ポートフォリオのテーマ */
  private String portfolioTheme;

  /** 閲覧数 */
  private Long viewCount;
}
