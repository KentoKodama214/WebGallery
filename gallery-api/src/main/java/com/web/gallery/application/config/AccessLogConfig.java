package com.web.gallery.application.config;

/** 閲覧ログ（写真詳細・ポートフォリオ）・写真一覧の絞り込みログに関するプロパティを取得するポート */
public interface AccessLogConfig {

  /**
   * 重複排除の時間幅（分）を取得する
   *
   * <p>同じ送信元ネットワーク（IPv4はアドレス、IPv6は/64）・同じ閲覧者・同じ対象（絞り込みログは同じ条件）の記録は、この時間内なら1回だけ残す
   *
   * @return 重複排除の時間幅（分）
   */
  Integer getDedupWindowMinutes();

  /**
   * 写真一覧の絞り込みログで、同じギャラリー・送信元ネットワーク・閲覧者が重複排除の時間幅内に残せる記録の上限件数を取得する
   *
   * <p>絞り込み条件（タグ等）を変えるだけで重複排除をすり抜けて書き込み続けられないようにする
   *
   * @return 上限件数
   */
  Integer getFilterLogMaxPerWindow();

  /**
   * ログの保持日数を取得する
   *
   * <p>過ぎた行は定期実行タスクで削除する
   *
   * @return ログの保持日数
   */
  Integer getRetentionDays();
}
