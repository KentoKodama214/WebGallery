package com.web.gallery.application.model.photo;

import com.web.gallery.domain.enumeration.DirectionEnum;
import com.web.gallery.domain.model.account.AccountNo;
import com.web.gallery.domain.model.photo.DisplayOrder;
import com.web.gallery.domain.model.photo.HasLocation;
import com.web.gallery.domain.model.photo.ImageFilePath;
import com.web.gallery.domain.model.photo.IsHiddenByAdmin;
import com.web.gallery.domain.model.photo.IsLocationPublic;
import com.web.gallery.domain.model.photo.PhotoJapaneseTitle;
import com.web.gallery.domain.model.photo.PhotoNo;
import com.web.gallery.domain.model.photo.PortfolioNo;
import com.web.gallery.domain.model.photo.TemplateSettings;
import lombok.Builder;
import lombok.NonNull;
import lombok.Value;

/**
 * ポートフォリオに設定した写真の情報を受け渡すためのModelクラス
 *
 * <p>{@code accountNo}・{@code portfolioNo}・{@code displayOrder}は登録・更新リクエストからの生成時は未設定（null）となり、
 * 集約ルート（{@link com.web.gallery.application.aggregate.Portfolio}）が所有者・並び順に応じて設定する。 {@code
 * photoJapaneseTitle}・{@code imageFilePath}・{@code directionKbn}・{@code
 * isHiddenByAdmin}は詳細取得時のみ設定される表示用の写真情報。{@code hasLocation}・{@code
 * isLocationPublic}は詳細取得時・写真検索時に設定される、地図型で地図に表示できるかの判定用の情報
 */
@Value
@Builder(toBuilder = true)
public class PortfolioPhotoModel {
  /** アカウント番号 */
  private AccountNo accountNo;

  /** ポートフォリオ番号 */
  private PortfolioNo portfolioNo;

  /** 写真番号 */
  @NonNull private PhotoNo photoNo;

  /** 表示順 */
  private DisplayOrder displayOrder;

  /** 写真単位のテンプレート設定 */
  @NonNull private TemplateSettings photoSettings;

  /** 写真タイトル日本語名（詳細取得時のみ設定） */
  private PhotoJapaneseTitle photoJapaneseTitle;

  /** 画像ファイルパス（詳細取得時のみ設定。Service層で署名付きURLに差し替える） */
  private ImageFilePath imageFilePath;

  /**
   * 向き区分（詳細取得時のみ設定）
   *
   * <p>{@link DirectionEnum}
   */
  private DirectionEnum directionKbn;

  /** 管理者非公開フラグ（詳細取得時のみ設定。非公開の写真は編集画面で外すよう案内する） */
  private IsHiddenByAdmin isHiddenByAdmin;

  /** 撮影場所登録有無（詳細取得時・写真検索時のみ設定。地図型で地図に表示できない写真を編集画面で案内する） */
  private HasLocation hasLocation;

  /** 位置情報公開フラグ（詳細取得時・写真検索時のみ設定。地図型で地図に表示できない写真を編集画面で案内する） */
  private IsLocationPublic isLocationPublic;
}
