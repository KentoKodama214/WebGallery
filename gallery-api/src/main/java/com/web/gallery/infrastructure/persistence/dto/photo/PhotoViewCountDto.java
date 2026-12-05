package com.web.gallery.infrastructure.persistence.dto.photo;

import lombok.Data;

/** 写真ごとの閲覧数の1件分のデータを保持するDtoクラス */
@Data
public class PhotoViewCountDto {
  /** 写真所有者のアカウント番号 */
  private Long accountNo;

  /** 写真所有者のアカウントID */
  private String accountId;

  /** 写真所有者のアカウント名 */
  private String accountName;

  /** 写真番号 */
  private Long photoNo;

  /** 写真タイトル日本語名 */
  private String photoJapaneseTitle;

  /** 閲覧数 */
  private Long viewCount;
}
