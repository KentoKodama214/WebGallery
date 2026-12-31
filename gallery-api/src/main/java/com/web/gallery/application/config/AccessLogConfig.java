package com.web.gallery.application.config;

/** 閲覧ログ（写真詳細・ポートフォリオ）・写真一覧の絞り込みログに関するプロパティを取得するポート */
public interface AccessLogConfig {

  /**
   * 重複排除の時間幅（分）を取得する
   *
   * <p>同じ送信元IP・同じ閲覧者・同じ対象（絞り込みログは同じ条件）の記録は、この時間内なら1回だけ残す
   *
   * @return 重複排除の時間幅（分）
   */
  Integer getDedupWindowMinutes();

  /**
   * ログの保持日数を取得する
   *
   * <p>過ぎた行は定期実行タスクで削除する
   *
   * @return ログの保持日数
   */
  Integer getRetentionDays();
}
