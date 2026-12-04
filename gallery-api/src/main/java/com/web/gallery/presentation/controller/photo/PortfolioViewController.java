package com.web.gallery.presentation.controller.photo;

import com.web.gallery.application.service.photo.PortfolioViewService;
import com.web.gallery.domain.constant.ApiRoutes;
import com.web.gallery.domain.enumeration.ErrorEnum;
import com.web.gallery.domain.exception.GalleryException;
import com.web.gallery.domain.model.account.AccountId;
import com.web.gallery.domain.model.account.AccountNo;
import com.web.gallery.domain.model.photo.PortfolioNo;
import com.web.gallery.infrastructure.security.SessionHelper;
import com.web.gallery.infrastructure.web.ClientIpResolver;
import com.web.gallery.infrastructure.web.ValidationErrorLogger;
import com.web.gallery.presentation.converter.photo.PortfolioConverter;
import com.web.gallery.presentation.request.photo.PortfolioViewRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindingResult;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * 公開ページでのポートフォリオの閲覧に関するAPI通信を扱うControllerクラス
 *
 * <p>公開ページの表示自体は portfolio-api（読み取り専用）が担うため、閲覧の記録だけをこのAPIで受け付ける。
 * 未ログインでも呼び出せ、ログイン中の場合は閲覧者のアカウント番号も記録する
 */
@Slf4j
@RestController
@RequiredArgsConstructor
@Tag(name = "ポートフォリオ閲覧", description = "公開ページでのポートフォリオの閲覧に関するAPI")
public class PortfolioViewController {

  private final PortfolioViewService portfolioViewService;
  private final SessionHelper sessionHelper;
  private final ClientIpResolver clientIpResolver;
  private final PortfolioConverter portfolioConverter;

  /**
   * ポートフォリオ閲覧記録
   *
   * <p>ポートフォリオが存在しない・公開中でない場合や、閲覧者が所有者本人の場合も、記録せずに204を返す （公開ページの表示と同じく、ポートフォリオの存在有無を応答で区別しないため）
   *
   * @param accountId ポートフォリオ所有者のアカウントID
   * @param portfolioNo ポートフォリオ番号
   * @param portfolioViewRequest {@link PortfolioViewRequest}
   * @param result PortfolioViewRequestのバインディング結果
   * @param request リクエスト（送信元IPアドレスの取得に使用）
   * @return 本文なしのレスポンス
   * @throws GalleryException リクエストパラメータが不正な場合
   */
  @Operation(
      summary = "ポートフォリオ閲覧記録",
      description =
          "公開ページでのポートフォリオの閲覧を記録する（未ログインでも利用可）。"
              + "ポートフォリオが存在しない・公開中でない場合、閲覧者が所有者本人の場合は記録しないが、いずれも204を返す")
  @ApiResponse(responseCode = "204", description = "受付成功")
  @ApiResponse(responseCode = "400", description = "リクエストパラメータ不正", content = @Content)
  @PostMapping(ApiRoutes.API_PORTFOLIO_VIEWS)
  public ResponseEntity<Void> recordPortfolioView(
      @PathVariable String accountId,
      @PathVariable Long portfolioNo,
      @RequestBody @Validated PortfolioViewRequest portfolioViewRequest,
      BindingResult result,
      HttpServletRequest request)
      throws GalleryException {
    if (result.hasErrors()) {
      ValidationErrorLogger.logFieldErrors(log, result);
      throw ErrorEnum.INVALID_INPUT.toException();
    }

    AccountId portfolioAccountId = toAccountId(accountId);
    PortfolioNo validPortfolioNo = toPortfolioNo(portfolioNo);
    Long viewerAccountNo = sessionHelper.getAccountNo();
    portfolioViewService.recordView(
        portfolioConverter.toPortfolioViewModel(
            portfolioViewRequest,
            viewerAccountNo != null ? new AccountNo(viewerAccountNo) : null,
            portfolioAccountId,
            validPortfolioNo,
            clientIpResolver.resolve(request)));

    return ResponseEntity.noContent().build();
  }

  /**
   * パスパラメータのアカウントIDを値オブジェクトに変換する
   *
   * @param accountId パスパラメータのアカウントID
   * @return {@link AccountId}
   * @throws GalleryException 形式が不正な場合（値オブジェクトの生成で例外となりシステムエラー扱いになるのを避ける）
   */
  private AccountId toAccountId(String accountId) throws GalleryException {
    try {
      return new AccountId(accountId);
    } catch (IllegalArgumentException e) {
      throw ErrorEnum.INVALID_INPUT.toException();
    }
  }

  /**
   * パスパラメータのポートフォリオ番号を値オブジェクトに変換する
   *
   * @param portfolioNo パスパラメータのポートフォリオ番号
   * @return {@link PortfolioNo}
   * @throws GalleryException 0以下の場合（値オブジェクトの生成で例外となりシステムエラー扱いになるのを避ける）
   */
  private PortfolioNo toPortfolioNo(Long portfolioNo) throws GalleryException {
    if (portfolioNo == null || portfolioNo <= 0) {
      throw ErrorEnum.INVALID_INPUT.toException();
    }
    return new PortfolioNo(portfolioNo);
  }
}
