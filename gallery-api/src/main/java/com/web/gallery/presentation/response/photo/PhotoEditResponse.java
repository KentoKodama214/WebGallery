package com.web.gallery.presentation.response.photo;

import com.web.gallery.application.model.photo.PhotoSaveResultModel;
import com.web.gallery.application.model.photo.PortfolioModelList;
import com.web.gallery.domain.constant.Consts;
import com.web.gallery.domain.constant.MessageConst;
import com.web.gallery.presentation.request.photo.PhotoSaveRequest;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.Builder;
import lombok.Data;
import org.springframework.http.HttpStatus;

/** 写真登録・編集のレスポンスパラメータを保持するクラス */
@Schema(description = "写真編集レスポンス")
@Data
@Builder(toBuilder = true)
public class PhotoEditResponse {
  /** HTTPステータス */
  @Schema(description = "HTTPステータスコード", example = "200")
  private Integer httpStatus;

  /** 登録成功 */
  @Schema(description = "成功", example = "true")
  private Boolean isSuccess;

  /** メッセージ */
  @Schema(description = "メッセージ")
  private String message;

  /** 写真番号 */
  @Schema(description = "写真番号")
  private Long photoNo;

  /** 画像ファイルパス */
  @Schema(description = "画像ファイルパス")
  private String imageFilePath;

  /** 写真の削除・更新に伴い公開から下書きに戻したポートフォリオの一覧（写真削除・写真更新時のみ設定） */
  @Schema(description = "写真の削除・更新に伴い公開から下書きに戻したポートフォリオの一覧（写真削除・写真更新時のみ設定。該当なしの場合は空）")
  private List<RevertedPortfolioResponse> revertedPortfolioList;

  /**
   * 成功レスポンスを生成する
   *
   * @param message メッセージ
   * @param photoNo 写真番号
   * @param imageFilePath 画像ファイルパス
   * @return {@link PhotoEditResponse}
   */
  public static PhotoEditResponse of(String message, Long photoNo, String imageFilePath) {
    return PhotoEditResponse.builder()
        .httpStatus(HttpStatus.OK.value())
        .isSuccess(true)
        .message(message)
        .photoNo(photoNo)
        .imageFilePath(imageFilePath)
        .build();
  }

  /**
   * 写真保存の成功レスポンスを生成する
   *
   * <p>新規登録でファイルアップロードされた場合は実際に保存されたファイルパス（パストラバーサル対策済み）を、 それ以外の場合はリクエストの画像ファイルパスを設定する
   *
   * <p>写真の更新に伴い公開から下書きに戻した地図型のポートフォリオがある場合は、撮影場所を確認して公開し直すよう促すメッセージにする
   *
   * @param photoSaveResultModel {@link PhotoSaveResultModel}
   * @param photoSaveRequest {@link PhotoSaveRequest}
   * @return {@link PhotoEditResponse}
   */
  public static PhotoEditResponse of(
      PhotoSaveResultModel photoSaveResultModel, PhotoSaveRequest photoSaveRequest) {
    String savedImageFilePath =
        Objects.nonNull(photoSaveResultModel.getImageFilePath())
            ? photoSaveResultModel.getImageFilePath().value()
            : Optional.ofNullable(photoSaveRequest.getImageFilePath()).orElse(Consts.STRING_EMPTY);

    PortfolioModelList revertedPortfolioModelList = photoSaveResultModel.getRevertedPortfolioList();
    String message =
        revertedPortfolioModelList.isEmpty()
            ? MessageConst.REGIST_PHOTO
            : String.format(
                MessageConst.UPDATE_PHOTO_WITH_REVERTED_PORTFOLIO,
                joinThemes(revertedPortfolioModelList));

    return of(message, photoSaveResultModel.getPhotoNo().value(), savedImageFilePath).toBuilder()
        .revertedPortfolioList(
            revertedPortfolioModelList.stream().map(RevertedPortfolioResponse::from).toList())
        .build();
  }

  /**
   * 下書きに戻したポートフォリオのテーマを「、」区切りでつなげる
   *
   * @param revertedPortfolioModelList 下書きに戻したポートフォリオの一覧
   * @return テーマを「、」区切りでつなげた文字列
   */
  private static String joinThemes(PortfolioModelList revertedPortfolioModelList) {
    return revertedPortfolioModelList.stream()
        .map(model -> model.getTheme().value())
        .collect(Collectors.joining("、"));
  }

  /**
   * 写真削除の成功レスポンスを生成する
   *
   * <p>写真の削除に伴い公開から下書きに戻したポートフォリオがある場合は、確認して公開し直すよう促すメッセージにする
   *
   * @param revertedPortfolioModelList 写真の削除に伴い公開から下書きに戻したポートフォリオの一覧
   * @return {@link PhotoEditResponse}
   */
  public static PhotoEditResponse ofDeleted(PortfolioModelList revertedPortfolioModelList) {
    String message =
        revertedPortfolioModelList.isEmpty()
            ? MessageConst.DELETE_PHOTO
            : String.format(
                MessageConst.DELETE_PHOTO_WITH_REVERTED_PORTFOLIO,
                joinThemes(revertedPortfolioModelList));

    return PhotoEditResponse.builder()
        .httpStatus(HttpStatus.OK.value())
        .isSuccess(true)
        .message(message)
        .revertedPortfolioList(
            revertedPortfolioModelList.stream().map(RevertedPortfolioResponse::from).toList())
        .build();
  }
}
