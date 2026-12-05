package com.web.gallery.application.model.photo;

import com.web.gallery.domain.model.common.Country;
import com.web.gallery.domain.model.photo.ViewCount;
import lombok.Builder;
import lombok.NonNull;
import lombok.Value;

/** 閲覧者の国ごとの閲覧数の1件分の情報を受け渡すためのModelクラス */
@Value
@Builder
public class CountryViewCountModel {
  /** 国（ISO 3166-1 alpha-2コード。IPアドレスから解決できなかった場合は空文字） */
  @NonNull private Country country;

  /** 閲覧数 */
  @NonNull private ViewCount viewCount;
}
