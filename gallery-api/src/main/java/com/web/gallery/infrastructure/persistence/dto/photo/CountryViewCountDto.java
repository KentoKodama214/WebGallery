package com.web.gallery.infrastructure.persistence.dto.photo;

import lombok.Data;

/** 閲覧者の国ごとの閲覧数の1件分のデータを保持するDtoクラス */
@Data
public class CountryViewCountDto {
  /** 国（ISO 3166-1 alpha-2コード。未解決時は空文字） */
  private String country;

  /** 閲覧数 */
  private Long viewCount;
}
