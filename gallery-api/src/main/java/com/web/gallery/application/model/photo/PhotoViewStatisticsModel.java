package com.web.gallery.application.model.photo;

import lombok.Builder;
import lombok.NonNull;
import lombok.Value;

/** 写真詳細の閲覧数の集計結果を受け渡すためのModelクラス */
@Value
@Builder
public class PhotoViewStatisticsModel {
  /** 写真ごとの閲覧数（閲覧数の多い順。上位のみ） */
  @NonNull private PhotoViewCountModelList photoRanking;

  /** 写真所有者のアカウントごとの閲覧数（閲覧数の多い順。上位のみ） */
  @NonNull private AccountViewCountModelList accountRanking;

  /**
   * アカウントごとの写真別の閲覧数の内訳
   *
   * <p>{@link #accountRanking}と同じ順のアカウントごとに、閲覧数の多い写真から上位のみを並べる
   */
  @NonNull private PhotoViewCountModelList accountPhotoBreakdown;

  /** 閲覧者の国ごとの閲覧数（閲覧数の多い順。全件） */
  @NonNull private CountryViewCountModelList countryRanking;
}
