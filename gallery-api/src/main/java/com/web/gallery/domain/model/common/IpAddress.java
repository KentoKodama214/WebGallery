package com.web.gallery.domain.model.common;

import java.io.Serializable;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.regex.Pattern;

/**
 * IPアドレスの値オブジェクト
 *
 * @param value IPアドレス
 */
public record IpAddress(String value) implements Serializable {

  /** IPv6アドレスのリテラルとして使える文字だけで構成されているか（ゾーンIDは除いて判定する） */
  private static final Pattern IPV6_LITERAL = Pattern.compile("^[0-9A-Fa-f:.]+$");

  /** IPv6でネットワーク（/64）として残す先頭のバイト数 */
  private static final int IPV6_NETWORK_BYTES = 8;

  /**
   * コンパクトコンストラクタ
   *
   * @throws IllegalArgumentException nullの場合
   */
  public IpAddress {
    if (value == null) {
      throw new IllegalArgumentException("IPアドレスはnullにできません");
    }
  }

  /**
   * レート制限・閲覧ログの重複排除で「同じ送信元」とみなす単位（送信元ネットワーク）に変換する
   *
   * <p>IPv4はアドレスそのもの、IPv6は/64のプレフィックス（例：{@code 2001:db8:1:2::/64}）にする。 IPv4射影アドレス（{@code
   * ::ffff:192.0.2.1}）はIPv4として扱う。IPアドレスとして解釈できない値 （取得できなかった場合の{@code unknown}や匿名化後の空文字など）は元の値のまま返す
   *
   * @return {@link IpNetwork}
   */
  public IpNetwork toNetwork() {
    if (!value.contains(":")) {
      return new IpNetwork(value);
    }
    int zoneIndex = value.indexOf('%');
    String literal = zoneIndex >= 0 ? value.substring(0, zoneIndex) : value;
    // IPv6のリテラルに使える文字だけの場合に限って解釈する（ホスト名として名前解決させないため）
    if (!IPV6_LITERAL.matcher(literal).matches()) {
      return new IpNetwork(value);
    }
    InetAddress address;
    try {
      address = InetAddress.getByName(literal);
    } catch (UnknownHostException e) {
      return new IpNetwork(value);
    }
    if (address instanceof Inet4Address) {
      return new IpNetwork(address.getHostAddress());
    }
    if (!(address instanceof Inet6Address)) {
      return new IpNetwork(value);
    }
    byte[] bytes = address.getAddress();
    StringBuilder network = new StringBuilder();
    for (int i = 0; i < IPV6_NETWORK_BYTES; i += 2) {
      int group = ((bytes[i] & 0xFF) << 8) | (bytes[i + 1] & 0xFF);
      network.append(Integer.toHexString(group)).append(':');
    }
    return new IpNetwork(network.append(":/64").toString());
  }
}
