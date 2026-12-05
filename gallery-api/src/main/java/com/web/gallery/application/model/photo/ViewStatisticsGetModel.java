package com.web.gallery.application.model.photo;

import java.time.OffsetDateTime;
import lombok.Builder;
import lombok.NonNull;
import lombok.Value;

/** 管理者用アクセス解析（閲覧数の集計）を取得するために必要な情報を受け渡すためのModelクラス */
@Value
@Builder
public class ViewStatisticsGetModel {
  /** 集計期間の開始日時（この日時を含む） */
  @NonNull private OffsetDateTime fromDateTime;

  /** 集計期間の終了日時（この日時を含まない） */
  @NonNull private OffsetDateTime toDateTime;
}
