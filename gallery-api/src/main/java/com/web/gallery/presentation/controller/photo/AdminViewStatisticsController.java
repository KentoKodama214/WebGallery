package com.web.gallery.presentation.controller.photo;

import com.web.gallery.application.service.photo.ViewStatisticsService;
import com.web.gallery.domain.constant.ApiRoutes;
import com.web.gallery.domain.enumeration.ErrorEnum;
import com.web.gallery.domain.exception.GalleryException;
import com.web.gallery.infrastructure.security.RequireAdminAuthority;
import com.web.gallery.infrastructure.web.ValidationErrorLogger;
import com.web.gallery.presentation.converter.photo.PhotoConverter;
import com.web.gallery.presentation.request.photo.ViewStatisticsRequest;
import com.web.gallery.presentation.response.photo.ViewStatisticsGetResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RestController;

/** 管理者用アクセス解析（写真詳細・ポートフォリオ公開ページの閲覧数の集計）に関するAPI通信を扱うControllerクラス */
@Slf4j
@RestController
@RequiredArgsConstructor
@Tag(name = "管理者アクセス解析", description = "管理者用の写真詳細・ポートフォリオの閲覧数の集計に関するAPI")
@SecurityRequirement(name = "Bearer")
public class AdminViewStatisticsController {

  private final ViewStatisticsService viewStatisticsService;
  private final PhotoConverter photoConverter;

  /**
   * 管理者用写真詳細アクセス解析取得
   *
   * @param viewStatisticsRequest {@link ViewStatisticsRequest}
   * @param result バリデーション結果
   * @return {@link ViewStatisticsGetResponse}
   * @throws GalleryException 以下のいずれかに該当する場合 ・管理者権限がない場合 ・リクエストパラメータが不正な場合
   */
  @Operation(
      summary = "管理者用写真詳細アクセス解析取得",
      description = "期間内（閲覧日時）の写真詳細の閲覧数を、写真ごと・アカウントごと・アカウントごとの写真別の内訳・国ごとに、閲覧数の多い順で取得する")
  @ApiResponse(responseCode = "200", description = "取得成功")
  @ApiResponse(responseCode = "400", description = "リクエストパラメータ不正", content = @Content)
  @ApiResponse(responseCode = "403", description = "管理者権限がない", content = @Content)
  @RequireAdminAuthority
  @GetMapping(ApiRoutes.API_ADMIN_PHOTO_VIEW_STATISTICS)
  public ResponseEntity<ViewStatisticsGetResponse> getPhotoViewStatistics(
      @ParameterObject @ModelAttribute @Validated ViewStatisticsRequest viewStatisticsRequest,
      BindingResult result)
      throws GalleryException {
    if (result.hasErrors()) {
      ValidationErrorLogger.logFieldErrors(log, result);
      throw ErrorEnum.INVALID_INPUT.toException();
    }

    return ResponseEntity.ok(
        ViewStatisticsGetResponse.from(
            viewStatisticsService.getPhotoViewStatistics(
                photoConverter.toViewStatisticsGetModel(viewStatisticsRequest))));
  }

  /**
   * 管理者用ポートフォリオアクセス解析取得
   *
   * @param viewStatisticsRequest {@link ViewStatisticsRequest}
   * @param result バリデーション結果
   * @return {@link ViewStatisticsGetResponse}
   * @throws GalleryException 以下のいずれかに該当する場合 ・管理者権限がない場合 ・リクエストパラメータが不正な場合
   */
  @Operation(
      summary = "管理者用ポートフォリオアクセス解析取得",
      description =
          "期間内（閲覧日時）のポートフォリオ公開ページの閲覧数を、ポートフォリオごと・アカウントごと・アカウントごとのポートフォリオ別の内訳・国ごとに、閲覧数の多い順で取得する")
  @ApiResponse(responseCode = "200", description = "取得成功")
  @ApiResponse(responseCode = "400", description = "リクエストパラメータ不正", content = @Content)
  @ApiResponse(responseCode = "403", description = "管理者権限がない", content = @Content)
  @RequireAdminAuthority
  @GetMapping(ApiRoutes.API_ADMIN_PORTFOLIO_VIEW_STATISTICS)
  public ResponseEntity<ViewStatisticsGetResponse> getPortfolioViewStatistics(
      @ParameterObject @ModelAttribute @Validated ViewStatisticsRequest viewStatisticsRequest,
      BindingResult result)
      throws GalleryException {
    if (result.hasErrors()) {
      ValidationErrorLogger.logFieldErrors(log, result);
      throw ErrorEnum.INVALID_INPUT.toException();
    }

    return ResponseEntity.ok(
        ViewStatisticsGetResponse.from(
            viewStatisticsService.getPortfolioViewStatistics(
                photoConverter.toViewStatisticsGetModel(viewStatisticsRequest))));
  }
}
