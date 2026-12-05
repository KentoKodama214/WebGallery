package com.web.gallery.application.model.photo;

import com.web.gallery.domain.model.account.AccountId;
import com.web.gallery.domain.model.account.AccountName;
import com.web.gallery.domain.model.account.AccountNo;
import com.web.gallery.domain.model.photo.PhotoJapaneseTitle;
import com.web.gallery.domain.model.photo.PhotoNo;
import com.web.gallery.domain.model.photo.ViewCount;
import lombok.Builder;
import lombok.NonNull;
import lombok.Value;

/** 写真ごとの閲覧数の1件分の情報を受け渡すためのModelクラス */
@Value
@Builder
public class PhotoViewCountModel {
  /** 写真所有者のアカウント番号 */
  @NonNull private AccountNo accountNo;

  /** 写真所有者のアカウントID */
  @NonNull private AccountId accountId;

  /** 写真所有者のアカウント名 */
  @NonNull private AccountName accountName;

  /** 写真番号 */
  @NonNull private PhotoNo photoNo;

  /** 写真タイトル日本語名 */
  @NonNull private PhotoJapaneseTitle photoJapaneseTitle;

  /** 閲覧数 */
  @NonNull private ViewCount viewCount;
}
