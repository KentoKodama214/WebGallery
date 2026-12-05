package com.web.gallery.domain.constant;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/** デフォルト値を管理するクラス */
public final class Consts {
  // String
  /** 空文字（""） */
  public static final String STRING_EMPTY = "";

  /** 半角スペース */
  public static final String HALF_SPACE = " ";

  /** 全角スペース */
  public static final String FULL_SPACE = "　";

  /** none */
  public static final String STRING_NONE = "none";

  /** mini-user */
  public static final String AUTHORITY_MINI = "mini-user";

  /** normal-user */
  public static final String AUTHORITY_NORMAL = "normal-user";

  /** special-user */
  public static final String AUTHORITY_SPECIAL = "special-user";

  /** administrator */
  public static final String ADMINISTRATOR = "administrator";

  /** prefecture */
  public static final String PREFECTURE = "prefecture";

  // ZoneOffset
  public static final ZoneOffset JST = ZoneOffset.ofHours(9);

  /** タイムゾーンID（日本標準時）。{@code @Scheduled} の zone 属性等で使用する */
  public static final String ZONE_ID_ASIA_TOKYO = "Asia/Tokyo";

  // LocalDate
  /** 1900-01-01 */
  public static final LocalDate MIN_LOCAL_DATE = LocalDate.of(1900, 1, 1);

  // OffsetDateTime
  /** 1900-01-01 00:00:00 (+9:00) */
  public static final OffsetDateTime MIN_OFFSET_DATE_TIME =
      OffsetDateTime.of(1900, 1, 1, 0, 0, 0, 0, JST);

  // Hash Algorithm
  public static final String SHA_256 = "SHA-256";

  // Integer
  /** 写真一覧のタグリストで指定できるタグ数の上限 */
  public static final Integer TAG_LIST_MAX_SIZE = 20;

  /** 1枚の写真に登録できるタグ数の上限（アノテーション属性で参照するためint型で定義する） */
  public static final int PHOTO_TAG_MAX_SIZE = 20;

  /** タグ名（日本語・英語）の最大文字数（DBの varchar(20) に合わせる） */
  public static final int TAG_NAME_MAX_LENGTH = 20;

  /** 写真の新規一括登録で1リクエストにつき送信できる写真枚数の上限（アノテーション属性で参照するためint型で定義する） */
  public static final int PHOTO_BULK_REGIST_MAX_SIZE = 10;

  /** お問い合わせ件名の最大文字数（アノテーション属性で参照するためint型で定義する） */
  public static final int INQUIRY_SUBJECT_MAX_LENGTH = 100;

  /** お問い合わせ本文・返信本文の最大文字数（アノテーション属性で参照するためint型で定義する） */
  public static final int INQUIRY_BODY_MAX_LENGTH = 2000;

  /** 管理者が写真を非公開・非公開解除する理由の最大文字数（DBの varchar(500) に合わせる。アノテーション属性で参照するためint型で定義する） */
  public static final int MODERATION_REASON_MAX_LENGTH = 500;

  /** ポートフォリオのテーマ・写真ごとのテーマ・サブテーマの最大文字数（アノテーション属性で参照するためint型で定義する） */
  public static final int PORTFOLIO_THEME_MAX_LENGTH = 100;

  /** ポートフォリオの説明文・写真ごとの説明の最大文字数（アノテーション属性で参照するためint型で定義する） */
  public static final int PORTFOLIO_DESCRIPTION_MAX_LENGTH = 2000;

  /** 1つのポートフォリオに設定できる写真枚数の上限（アノテーション属性で参照するためint型で定義する） */
  public static final int PORTFOLIO_PHOTO_MAX_SIZE = 200;

  /** 1つのポートフォリオに登録できるタグ数の上限（アノテーション属性で参照するためint型で定義する） */
  public static final int PORTFOLIO_TAG_MAX_SIZE = 30;

  /** ポートフォリオのテンプレート設定・写真設定のJSON構造の現行バージョン */
  public static final int PORTFOLIO_SETTINGS_VERSION = 1;

  /** 額縁テンプレートのテンプレート名の最大文字数（DBの varchar(50) に合わせる。アノテーション属性で参照するためint型で定義する） */
  public static final int FRAME_TEMPLATE_NAME_MAX_LENGTH = 50;

  /** 1つのアカウントが作成できる額縁テンプレートの数の上限 */
  public static final int FRAME_TEMPLATE_MAX_SIZE = 50;

  /** 1つの額縁に配置できる写真枠の数の上限 */
  public static final int FRAME_SLOT_MAX_SIZE = 30;

  /** 1つの額縁に配置できるメッセージ枠の数の上限 */
  public static final int FRAME_TEXT_MAX_SIZE = 10;

  /** 額縁に添えるメッセージ1件あたりの最大文字数 */
  public static final int FRAME_MESSAGE_MAX_LENGTH = 200;

  /** アルバム型のポートフォリオ1つに作成できるページ数の上限（見開きの片面を1ページと数える） */
  public static final int ALBUM_PAGE_MAX_SIZE = 100;

  /** 管理者用アクセス解析の各ランキング（写真・ポートフォリオごと、アカウントごと）で取得する件数の上限 */
  public static final int VIEW_STATISTICS_RANKING_LIMIT = 100;

  /** 管理者用アクセス解析のアカウントごとの内訳で、アカウントごとに個別に表示する写真・ポートフォリオの件数の上限（残りは「その他」にまとめる） */
  public static final int VIEW_STATISTICS_BREAKDOWN_ITEM_LIMIT = 5;
}
