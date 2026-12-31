package com.web.gallery.domain.model.common;

import java.io.Serializable;

/**
 * 写真一覧の絞り込みログで、同じギャラリー・送信元ネットワーク・閲覧者が重複排除の時間幅内に残せる記録の上限件数の値オブジェクト
 *
 * @param value 上限件数
 */
public record AccessLogMaxRecordsPerWindow(Integer value) implements Serializable {

  /**
   * コンパクトコンストラクタ
   *
   * @throws IllegalArgumentException nullまたは1未満の場合
   */
  public AccessLogMaxRecordsPerWindow {
    if (value == null) {
      throw new IllegalArgumentException("記録の上限件数はnullにできません");
    }
    if (value < 1) {
      throw new IllegalArgumentException("記録の上限件数は1以上である必要があります");
    }
  }
}
