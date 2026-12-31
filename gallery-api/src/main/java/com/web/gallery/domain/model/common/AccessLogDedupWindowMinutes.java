package com.web.gallery.domain.model.common;

import java.io.Serializable;

/**
 * 閲覧ログ・写真一覧の絞り込みログの重複排除の時間幅（分）の値オブジェクト
 *
 * @param value 重複排除の時間幅（分）
 */
public record AccessLogDedupWindowMinutes(Integer value) implements Serializable {

  /**
   * コンパクトコンストラクタ
   *
   * @throws IllegalArgumentException nullまたは1未満の場合
   */
  public AccessLogDedupWindowMinutes {
    if (value == null) {
      throw new IllegalArgumentException("重複排除の時間幅（分）はnullにできません");
    }
    if (value < 1) {
      throw new IllegalArgumentException("重複排除の時間幅（分）は1以上である必要があります");
    }
  }
}
