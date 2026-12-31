package com.web.gallery.domain.model.common;

import java.io.Serializable;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

/**
 * リファラ（遷移元URL）の値オブジェクト
 *
 * @param value リファラ（取得できない場合は空文字）
 */
public record Referer(String value) implements Serializable {

  /**
   * コンパクトコンストラクタ
   *
   * @throws IllegalArgumentException nullの場合
   */
  public Referer {
    if (value == null) {
      throw new IllegalArgumentException("リファラはnullにできません");
    }
  }

  /**
   * オリジン（スキーム・ホスト・ポート）だけに正規化したリファラを返す
   *
   * <p>遷移元の完全なURL（パス・クエリ文字列）には、検索語やトークンなど閲覧者に関わる情報が含まれうるため、 ログにはオリジンだけを残す。
   * http・https以外のスキームや、解釈できない値の場合は空文字にする
   *
   * @return オリジンだけに正規化した{@link Referer}
   */
  public Referer toOrigin() {
    try {
      URI uri = new URI(value.trim());
      String scheme = uri.getScheme();
      String host = uri.getHost();
      if (scheme == null || host == null) {
        return new Referer("");
      }
      String lowerScheme = scheme.toLowerCase(Locale.ROOT);
      if (!lowerScheme.equals("http") && !lowerScheme.equals("https")) {
        return new Referer("");
      }
      String origin = lowerScheme + "://" + host.toLowerCase(Locale.ROOT);
      return new Referer(uri.getPort() == -1 ? origin : origin + ":" + uri.getPort());
    } catch (URISyntaxException e) {
      return new Referer("");
    }
  }
}
