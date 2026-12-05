package com.web.gallery.domain.model.photo;

import java.io.Serializable;

/**
 * 閲覧数の値オブジェクト
 *
 * @param value 閲覧数
 */
public record ViewCount(Long value) implements Serializable {

  /**
   * コンパクトコンストラクタ
   *
   * @throws IllegalArgumentException nullまたは負の値の場合
   */
  public ViewCount {
    if (value == null) {
      throw new IllegalArgumentException("閲覧数はnullにできません");
    }
    if (value < 0) {
      throw new IllegalArgumentException("閲覧数は0以上である必要があります");
    }
  }
}
