package com.web.gallery.application.model.photo;

import com.web.gallery.domain.model.photo.ImageFilePath;
import com.web.gallery.domain.model.photo.PhotoNo;
import lombok.Builder;
import lombok.NonNull;
import lombok.Value;

/** 写真保存結果の情報を受け渡すためのModelクラス */
@Value
@Builder
public class PhotoSaveResultModel {
  /** 写真番号 */
  @NonNull private PhotoNo photoNo;

  /**
   * 画像ファイルパス（パストラバーサル対策済みのベース名を用いて実際に保存された値）
   *
   * <p>新規登録以外（更新のみ）の場合はファイルの再保存を行わないためnull
   */
  private ImageFilePath imageFilePath;

  /**
   * 写真の更新に伴い公開から下書きに戻したポートフォリオの一覧
   *
   * <p>撮影場所の削除・位置情報の非公開化により、地図に表示できる写真がなくなった公開中の地図型のポートフォリオ。該当なしの場合は空
   */
  @NonNull @Builder.Default
  private PortfolioModelList revertedPortfolioList = PortfolioModelList.empty();
}
