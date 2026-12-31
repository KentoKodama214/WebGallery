package com.web.gallery.domain.model.common;

import java.io.Serializable;

/**
 * 送信元ネットワークの値オブジェクト
 *
 * <p>レート制限・閲覧ログの重複排除で「同じ送信元」とみなす単位。IPv4はアドレスそのもの、IPv6は/64のプレフィックス （例：{@code
 * 2001:db8:1:2::/64}）を表す。IPv6では1契約・1台に/64が割り当てられるのが一般的で、その範囲内でアドレスを
 * 変えるだけでアドレス単位の制限をすり抜けられるため、/64を1つの送信元として扱う（{@link IpAddress#toNetwork()}で生成する）
 *
 * @param value 送信元ネットワーク（IPアドレスとして解釈できない値の場合は元の値。退会による匿名化後は空文字）
 */
public record IpNetwork(String value) implements Serializable {

  /**
   * コンパクトコンストラクタ
   *
   * @throws IllegalArgumentException nullの場合
   */
  public IpNetwork {
    if (value == null) {
      throw new IllegalArgumentException("送信元ネットワークはnullにできません");
    }
  }
}
