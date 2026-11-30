package com.web.gallery.application.service.impl.photo;

import com.web.gallery.application.aggregate.Portfolio;
import com.web.gallery.application.config.PhotoConfig;
import com.web.gallery.application.config.PortfolioConfig;
import com.web.gallery.application.model.account.AccountModel;
import com.web.gallery.application.model.photo.PhotoNoList;
import com.web.gallery.application.model.photo.PortfolioDetailModel;
import com.web.gallery.application.model.photo.PortfolioDisplayOrderMoveModel;
import com.web.gallery.application.model.photo.PortfolioListGetModel;
import com.web.gallery.application.model.photo.PortfolioNoList;
import com.web.gallery.application.model.photo.PortfolioPageModel;
import com.web.gallery.application.model.photo.PortfolioPhotoModel;
import com.web.gallery.application.model.photo.PortfolioPhotoModelList;
import com.web.gallery.application.model.photo.PortfolioPhotoPageModel;
import com.web.gallery.application.model.photo.PortfolioPhotoSearchModel;
import com.web.gallery.application.repository.account.AccountRepository;
import com.web.gallery.application.repository.photo.FileRepository;
import com.web.gallery.application.repository.photo.PortfolioAggregateRepository;
import com.web.gallery.application.repository.photo.PortfolioMstRepository;
import com.web.gallery.application.service.photo.PortfolioService;
import com.web.gallery.domain.enumeration.ErrorEnum;
import com.web.gallery.domain.enumeration.PortfolioTemplateEnum;
import com.web.gallery.domain.exception.GalleryException;
import com.web.gallery.domain.model.account.AccountNo;
import com.web.gallery.domain.model.photo.MappablePhotoCount;
import com.web.gallery.domain.model.photo.PhotoNo;
import com.web.gallery.domain.model.photo.PortfolioCount;
import com.web.gallery.domain.model.photo.PortfolioNo;
import com.web.gallery.domain.model.photo.PortfolioUpperLimits;
import com.web.gallery.domain.service.PortfolioQuotaPolicy;
import com.web.gallery.domain.service.PortfolioTemplateSettingsPolicy;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** ポートフォリオの設定に関するビジネスロジックを扱うServiceの実装クラス */
@Slf4j
@Service
@RequiredArgsConstructor
public class PortfolioServiceImpl implements PortfolioService {

  private final PortfolioMstRepository portfolioMstRepository;
  private final PortfolioAggregateRepository portfolioAggregateRepository;
  private final FileRepository fileRepository;
  private final AccountRepository accountRepository;
  private final PortfolioConfig portfolioConfig;
  private final PhotoConfig photoConfig;
  private final PortfolioTemplateSettingsPolicy portfolioTemplateSettingsPolicy;
  private final PortfolioQuotaPolicy portfolioQuotaPolicy;

  /**
   * 本人のポートフォリオ一覧（下書きを含む）を、検索語のテーマ・タグ名いずれかへの部分一致で絞り込み、表示順に1ページ分取得する
   *
   * <p>1ページの件数は設定値（{@link PortfolioConfig#getPortfolioCountPerPage()}）を使う
   *
   * @param portfolioListGetModel {@link PortfolioListGetModel}（絞り込み条件は未指定可）
   * @return {@link PortfolioPageModel}
   */
  @Override
  @Transactional(readOnly = true)
  public PortfolioPageModel getPortfolioList(PortfolioListGetModel portfolioListGetModel) {
    return portfolioMstRepository.getPortfolioList(
        portfolioListGetModel.toBuilder()
            .pageSize(portfolioConfig.getPortfolioCountPerPage())
            .build());
  }

  /**
   * 作成済みのポートフォリオ（下書きを含む）の件数が、アカウントの権限区分ごとの上限に達しているかを判定する
   *
   * @param accountNo アカウント番号
   * @return 上限に達している（これ以上作成できない）場合、true
   */
  @Override
  @Transactional(readOnly = true)
  public Boolean isReachedUpperLimit(AccountNo accountNo) {
    AccountModel accountModel = accountRepository.getByAccountNo(accountNo);
    return portfolioQuotaPolicy.isReached(
        accountModel.getAuthorityKbn(),
        new PortfolioCount(portfolioMstRepository.count(accountNo)),
        buildUpperLimits());
  }

  /**
   * ポートフォリオに設定する写真を、本人の未削除の写真から、タイトル・撮影場所の名前・撮影場所の住所・タグ名のいずれかに検索語が部分一致するものを検索する
   *
   * <p>写真の画像ファイルパスは署名付きURLに差し替えて返す。1ページの件数は写真一覧と同じ設定値を使う
   *
   * @param portfolioPhotoSearchModel {@link PortfolioPhotoSearchModel}
   * @return {@link PortfolioPhotoPageModel}
   */
  @Override
  @Transactional(readOnly = true)
  public PortfolioPhotoPageModel searchPhotos(PortfolioPhotoSearchModel portfolioPhotoSearchModel) {
    PortfolioPhotoPageModel page =
        portfolioMstRepository.searchAvailablePhotos(
            portfolioPhotoSearchModel.toBuilder()
                .pageSize(photoConfig.getPhotoCountPerPage())
                .build());
    return PortfolioPhotoPageModel.of(
        toSignedPhotoModelList(page.getPortfolioPhotoModelList()), page.getIsLast());
  }

  /**
   * 本人のポートフォリオの詳細情報（写真・タグを含む）を取得する
   *
   * <p>写真の画像ファイルパスは署名付きURLに差し替えて返す
   *
   * @param accountNo アカウント番号
   * @param portfolioNo ポートフォリオ番号
   * @return {@link PortfolioDetailModel}
   * @throws GalleryException ポートフォリオが存在しない場合
   */
  @Override
  @Transactional(readOnly = true)
  public PortfolioDetailModel getPortfolioDetail(AccountNo accountNo, PortfolioNo portfolioNo)
      throws GalleryException {
    PortfolioDetailModel detail = portfolioMstRepository.getPortfolioDetail(accountNo, portfolioNo);

    return detail.toBuilder()
        .portfolioPhotoModelList(toSignedPhotoModelList(detail.getPortfolioPhotoModelList()))
        .build();
  }

  /**
   * 写真の画像ファイルパス（オブジェクトキー）を署名付きURLに差し替える
   *
   * @param photoModelList 画像ファイルパスがオブジェクトキーの{@link PortfolioPhotoModelList}
   * @return 画像ファイルパスを署名付きURLに差し替えた{@link PortfolioPhotoModelList}
   */
  private PortfolioPhotoModelList toSignedPhotoModelList(PortfolioPhotoModelList photoModelList) {
    List<PortfolioPhotoModel> signedPhotos =
        photoModelList.stream()
            .map(photo ->
                photo.toBuilder()
                    .imageFilePath(fileRepository.getPresignedUrl(photo.getImageFilePath()))
                    .build())
            .toList();
    return PortfolioPhotoModelList.of(signedPhotos);
  }

  /**
   * ポートフォリオを下書きとして新規登録する
   *
   * <p>作成済みのポートフォリオ（下書きを含む）の件数が、アカウントの権限区分ごとの上限に達している場合は登録しない
   *
   * @param requestDetail 登録リクエストのポートフォリオ詳細情報
   * @return 新規採番したポートフォリオ番号
   * @throws GalleryException 以下のいずれかに該当する場合 ・作成数が上限に達している場合 ・設定内容が不正な場合 ・設定できない写真が含まれる場合 ・登録に失敗した場合
   */
  @Override
  @Transactional(rollbackFor = GalleryException.class)
  public PortfolioNo registPortfolio(PortfolioDetailModel requestDetail) throws GalleryException {
    validateQuota(requestDetail.getAccountNo());
    validateContent(requestDetail);

    PortfolioNo newPortfolioNo =
        portfolioMstRepository.getNewPortfolioNo(requestDetail.getAccountNo());
    Portfolio portfolio = Portfolio.forRegist(requestDetail, newPortfolioNo);
    portfolioAggregateRepository.regist(portfolio);

    return portfolio.getPortfolioNo();
  }

  /**
   * 作成済みのポートフォリオの件数が、アカウントの権限区分ごとの上限に達していないことを検証する
   *
   * @param accountNo アカウント番号
   * @throws GalleryException 作成数が上限に達している場合
   */
  private void validateQuota(AccountNo accountNo) throws GalleryException {
    if (isReachedUpperLimit(accountNo)) {
      log.info("Portfolio: Reached Upper Limit (AccountNo: {})", accountNo.value());
      throw ErrorEnum.REACHED_PORTFOLIO_LIMIT.toException();
    }
  }

  /**
   * 設定値から権限区分ごとのポートフォリオ作成数上限を組み立てる
   *
   * @return {@link PortfolioUpperLimits}
   */
  private PortfolioUpperLimits buildUpperLimits() {
    return new PortfolioUpperLimits(
        portfolioConfig.getMiniUserUpperLimit(), portfolioConfig.getNormalUserUpperLimit());
  }

  /**
   * ポートフォリオを更新する
   *
   * <p>公開状態は変更しない。公開中のポートフォリオは、更新後の内容が公開できる状態であることを要求する （公開ページの表示が崩れた状態で公開され続けるのを防ぐため）
   *
   * @param requestDetail 更新リクエストのポートフォリオ詳細情報（ポートフォリオ番号を含む）
   * @throws GalleryException 以下のいずれかに該当する場合 ・ポートフォリオが存在しない場合 ・設定内容が不正な場合 ・設定できない写真が含まれる場合
   *     ・公開中で、更新後の内容が公開できない場合 ・更新に失敗した場合
   */
  @Override
  @Transactional(rollbackFor = GalleryException.class)
  public void updatePortfolio(PortfolioDetailModel requestDetail) throws GalleryException {
    PortfolioDetailModel existing =
        portfolioMstRepository.getPortfolioDetail(
            requestDetail.getAccountNo(), requestDetail.getPortfolioNo());
    validateContent(requestDetail);

    Portfolio portfolio = Portfolio.forUpdate(existing, requestDetail);
    if (portfolio.isPublished()) {
      validatePublishable(portfolio);
    }
    portfolioAggregateRepository.update(portfolio);
  }

  /**
   * ポートフォリオを公開する
   *
   * <p>既に公開中の場合も、公開できる状態かを確認したうえで公開状態を更新する（何度呼び出しても結果が変わらない冪等な操作）
   *
   * @param accountNo アカウント番号
   * @param portfolioNo ポートフォリオ番号
   * @throws GalleryException 以下のいずれかに該当する場合 ・ポートフォリオが存在しない場合 ・公開に必要な設定が不足している場合 ・更新に失敗した場合
   */
  @Override
  @Transactional(rollbackFor = GalleryException.class)
  public void publishPortfolio(AccountNo accountNo, PortfolioNo portfolioNo)
      throws GalleryException {
    Portfolio portfolio =
        Portfolio.reconstruct(portfolioMstRepository.getPortfolioDetail(accountNo, portfolioNo));
    validatePublishable(portfolio);

    portfolio.publish();
    portfolioAggregateRepository.updateStatus(portfolio);
  }

  /**
   * ポートフォリオを下書きに戻す
   *
   * @param accountNo アカウント番号
   * @param portfolioNo ポートフォリオ番号
   * @throws GalleryException 以下のいずれかに該当する場合 ・ポートフォリオが存在しない場合 ・更新に失敗した場合
   */
  @Override
  @Transactional(rollbackFor = GalleryException.class)
  public void unpublishPortfolio(AccountNo accountNo, PortfolioNo portfolioNo)
      throws GalleryException {
    Portfolio portfolio =
        Portfolio.reconstruct(portfolioMstRepository.getPortfolioDetail(accountNo, portfolioNo));

    portfolio.unpublish();
    portfolioAggregateRepository.updateStatus(portfolio);
  }

  /**
   * 本人のポートフォリオを、表示順で隣のポートフォリオと入れ替えて1つ上・下へ移動する
   *
   * <p>一覧はページングして表示するため、画面に表示中の一部ではなく、DBの全件の並びをもとに入れ替える。
   * 全件の行をロックしてから並びを読み、表示順を1から振り直して保存するため、並行した並び替えが互いの結果を上書きしない。 先頭を上へ・末尾を下へ移動しようとした場合は何もしない
   *
   * @param moveModel {@link PortfolioDisplayOrderMoveModel}（アカウント番号・ポートフォリオ番号・移動方向）
   * @throws GalleryException 以下のいずれかに該当する場合 ・ポートフォリオが存在しない場合 ・更新に失敗した場合
   */
  @Override
  @Transactional(rollbackFor = GalleryException.class)
  public void moveDisplayOrder(PortfolioDisplayOrderMoveModel moveModel) throws GalleryException {
    AccountNo accountNo = moveModel.getAccountNo();
    PortfolioNo portfolioNo = moveModel.getPortfolioNo();
    PortfolioNoList current = portfolioMstRepository.getPortfolioNoListForUpdate(accountNo);
    if (!current.contains(portfolioNo)) {
      log.info(
          "Portfolio: Not Found for display order (AccountNo: {}, PortfolioNo: {})",
          accountNo.value(),
          portfolioNo.value());
      throw ErrorEnum.PORTFOLIO_NOT_FOUND.toException();
    }
    PortfolioNoList moved = current.move(portfolioNo, moveModel.getDirection());
    if (moved.equals(current)) {
      return;
    }
    portfolioAggregateRepository.updateDisplayOrder(accountNo, moved);
  }

  /**
   * ポートフォリオを削除する
   *
   * @param accountNo アカウント番号
   * @param portfolioNo ポートフォリオ番号
   * @throws GalleryException ポートフォリオが存在しない場合
   */
  @Override
  @Transactional(rollbackFor = GalleryException.class)
  public void deletePortfolio(AccountNo accountNo, PortfolioNo portfolioNo)
      throws GalleryException {
    portfolioAggregateRepository.delete(Portfolio.forDelete(accountNo, portfolioNo));
  }

  /**
   * 登録・更新リクエストの内容を検証する（下書き保存時の検証）
   *
   * @param detail 登録・更新リクエストのポートフォリオ詳細情報
   * @throws GalleryException 以下のいずれかに該当する場合 ・同じ写真が重複して指定されている場合 ・テンプレート設定の構造が不正な場合
   *     ・本人が所有する未削除の写真以外が含まれる場合
   */
  private void validateContent(PortfolioDetailModel detail) throws GalleryException {
    PortfolioTemplateEnum templateKbn = detail.getTemplateKbn();
    List<PhotoNo> photoNos =
        detail.getPortfolioPhotoModelList().stream().map(PortfolioPhotoModel::getPhotoNo).toList();

    if (photoNos.stream().distinct().count() != photoNos.size()) {
      log.info(
          "Portfolio: Duplicate photo (AccountNo: {}, PhotoNos: {})",
          detail.getAccountNo().value(),
          photoNos);
      throw ErrorEnum.INVALID_INPUT.toException();
    }

    boolean isValidSettings =
        portfolioTemplateSettingsPolicy.isValidTemplateSettings(
                templateKbn, detail.getTemplateSettings())
            && detail.getPortfolioPhotoModelList().stream()
                .allMatch(photo ->
                    portfolioTemplateSettingsPolicy.isValidPhotoSettings(
                        templateKbn, photo.getPhotoSettings()));
    if (!isValidSettings) {
      log.info(
          "Portfolio: Invalid settings (AccountNo: {}, TemplateKbn: {})",
          detail.getAccountNo().value(),
          templateKbn);
      throw ErrorEnum.INVALID_PORTFOLIO_SETTINGS.toException();
    }

    Integer availableCount =
        portfolioMstRepository.countAvailablePhotos(
            detail.getAccountNo(), PhotoNoList.of(photoNos));
    if (availableCount != photoNos.size()) {
      // 他人の写真・削除済みの写真・管理者により非公開にされた写真・存在しない写真番号を指定された場合
      log.info(
          "Portfolio: Unavailable photo (AccountNo: {}, PhotoNos: {})",
          detail.getAccountNo().value(),
          photoNos);
      throw ErrorEnum.PORTFOLIO_PHOTO_NOT_AVAILABLE.toException();
    }
  }

  /**
   * ポートフォリオが公開できる状態かを検証する（公開時・公開中の更新時の検証）
   *
   * @param portfolio {@link Portfolio}
   * @throws GalleryException 公開に必要な設定が不足している場合
   */
  private void validatePublishable(Portfolio portfolio) throws GalleryException {
    PortfolioDetailModel detail = portfolio.getDetail();
    PortfolioTemplateEnum templateKbn = detail.getTemplateKbn();

    boolean isPublishable =
        portfolioTemplateSettingsPolicy.isPublishable(
                templateKbn, detail.getTemplateSettings(), portfolio.getPhotoCount())
            && detail.getPortfolioPhotoModelList().stream()
                .allMatch(photo ->
                    portfolioTemplateSettingsPolicy.isPublishablePhotoSettings(
                        templateKbn, photo.getPhotoSettings()))
            && isPublishableMappablePhotos(detail);
    if (!isPublishable) {
      log.info(
          "Portfolio: Not publishable (AccountNo: {}, PortfolioNo: {})",
          portfolio.getAccountNo().value(),
          portfolio.getPortfolioNo().value());
      throw ErrorEnum.PORTFOLIO_NOT_PUBLISHABLE.toException();
    }
  }

  /**
   * 地図に表示できる写真の枚数が、公開できる状態かを判定する
   *
   * <p>地図に表示できる写真の枚数が必要なテンプレート（地図型）の場合だけ、DBから枚数を数える
   *
   * @param detail ポートフォリオ詳細情報
   * @return 公開できる場合、true（地図に表示できる写真の枚数が不要なテンプレートは常にtrue）
   */
  private boolean isPublishableMappablePhotos(PortfolioDetailModel detail) {
    PortfolioTemplateEnum templateKbn = detail.getTemplateKbn();
    if (!portfolioTemplateSettingsPolicy.requiresMappablePhotoCount(templateKbn)) {
      return true;
    }
    List<PhotoNo> photoNos =
        detail.getPortfolioPhotoModelList().stream().map(PortfolioPhotoModel::getPhotoNo).toList();
    MappablePhotoCount mappablePhotoCount =
        new MappablePhotoCount(
            portfolioMstRepository.countMappablePhotos(
                detail.getAccountNo(), PhotoNoList.of(photoNos)));
    return portfolioTemplateSettingsPolicy.isPublishableMappablePhotoCount(
        templateKbn, mappablePhotoCount);
  }
}
