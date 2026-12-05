package com.web.gallery.infrastructure.persistence.dto.photo;

import lombok.Data;

/** 閲覧対象（写真・ポートフォリオ）の所有者アカウントごとの閲覧数の1件分のデータを保持するDtoクラス */
@Data
public class AccountViewCountDto {
  /** 所有者のアカウント番号 */
  private Long accountNo;

  /** 所有者のアカウントID */
  private String accountId;

  /** 所有者のアカウント名 */
  private String accountName;

  /** 閲覧数 */
  private Long viewCount;
}
