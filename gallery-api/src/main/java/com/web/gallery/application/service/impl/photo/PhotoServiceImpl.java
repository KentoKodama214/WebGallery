package com.web.gallery.application.service.impl.photo;

import com.web.gallery.application.aggregate.Photo;
import com.web.gallery.application.aggregate.Portfolio;
import com.web.gallery.application.config.AccessLogConfig;
import com.web.gallery.application.config.PhotoConfig;
import com.web.gallery.application.helper.GeoIpResolver;
import com.web.gallery.application.helper.ImageLocationMetadataRemover;
import com.web.gallery.application.model.account.AccountModel;
import com.web.gallery.application.model.photo.AdminPhotoGetModel;
import com.web.gallery.application.model.photo.AdminPhotoListGetModel;
import com.web.gallery.application.model.photo.AdminPhotoModelList;
import com.web.gallery.application.model.photo.AdminPhotoPageModel;
import com.web.gallery.application.model.photo.FileModel;
import com.web.gallery.application.model.photo.PhotoDeleteModel;
import com.web.gallery.application.model.photo.PhotoDeleteModelList;
import com.web.gallery.application.model.photo.PhotoDetailGetModel;
import com.web.gallery.application.model.photo.PhotoDetailModel;
import com.web.gallery.application.model.photo.PhotoDetailModelList;
import com.web.gallery.application.model.photo.PhotoDetailSearchModel;
import com.web.gallery.application.model.photo.PhotoGetModel;
import com.web.gallery.application.model.photo.PhotoListFilterLogModel;
import com.web.gallery.application.model.photo.PhotoListGetModel;
import com.web.gallery.application.model.photo.PhotoModel;
import com.web.gallery.application.model.photo.PhotoModelList;
import com.web.gallery.application.model.photo.PhotoNoList;
import com.web.gallery.application.model.photo.PhotoPageModel;
import com.web.gallery.application.model.photo.PhotoSaveResultModel;
import com.web.gallery.application.model.photo.PhotoViewLogModel;
import com.web.gallery.application.model.photo.PhotoVisibilityChangeModel;
import com.web.gallery.application.model.photo.PortfolioDetailModel;
import com.web.gallery.application.model.photo.PortfolioDetailModelList;
import com.web.gallery.application.model.photo.PortfolioModel;
import com.web.gallery.application.model.photo.PortfolioModelList;
import com.web.gallery.application.model.photo.PortfolioPhotoModel;
import com.web.gallery.application.repository.account.AccountRepository;
import com.web.gallery.application.repository.photo.FileRepository;
import com.web.gallery.application.repository.photo.PhotoAggregateRepository;
import com.web.gallery.application.repository.photo.PhotoDetailRepository;
import com.web.gallery.application.repository.photo.PhotoListFilterLogRepository;
import com.web.gallery.application.repository.photo.PhotoMstRepository;
import com.web.gallery.application.repository.photo.PhotoViewLogRepository;
import com.web.gallery.application.repository.photo.PortfolioAggregateRepository;
import com.web.gallery.application.repository.photo.PortfolioMstRepository;
import com.web.gallery.application.service.photo.PhotoService;
import com.web.gallery.domain.constant.Consts;
import com.web.gallery.domain.enumeration.ErrorEnum;
import com.web.gallery.domain.enumeration.PortfolioTemplateEnum;
import com.web.gallery.domain.enumeration.SortPhotoEnum;
import com.web.gallery.domain.event.PhotoDeletedEvent;
import com.web.gallery.domain.event.PhotoRegisteredEvent;
import com.web.gallery.domain.event.PhotoUpdatedEvent;
import com.web.gallery.domain.exception.GalleryException;
import com.web.gallery.domain.model.account.AccountNo;
import com.web.gallery.domain.model.common.AccessLogDedupWindowMinutes;
import com.web.gallery.domain.model.common.AccessLogMaxRecordsPerWindow;
import com.web.gallery.domain.model.common.GeoLocation;
import com.web.gallery.domain.model.common.IpGeoLocation;
import com.web.gallery.domain.model.photo.ImageFile;
import com.web.gallery.domain.model.photo.ImageFilePath;
import com.web.gallery.domain.model.photo.MappablePhotoCount;
import com.web.gallery.domain.model.photo.MaxFileSizeMb;
import com.web.gallery.domain.model.photo.PhotoCount;
import com.web.gallery.domain.model.photo.PhotoNo;
import com.web.gallery.domain.model.photo.PhotoUpperLimits;
import com.web.gallery.domain.model.photo.PortfolioNo;
import com.web.gallery.domain.service.ImageFileValidationPolicy;
import com.web.gallery.domain.service.LocationInputPolicy;
import com.web.gallery.domain.service.PhotoFileExtensionPolicy;
import com.web.gallery.domain.service.PhotoQuotaPolicy;
import com.web.gallery.domain.service.PortfolioTemplateSettingsPolicy;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** 写真に関するビジネスロジックを行うServiceの実装クラス */
@Slf4j
@Service
@RequiredArgsConstructor
public class PhotoServiceImpl implements PhotoService {

  private final PhotoDetailRepository photoDetailRepository;
  private final PhotoMstRepository photoMstRepository;
  private final PhotoAggregateRepository photoAggregateRepository;
  private final AccountRepository accountRepository;
  private final FileRepository fileRepository;
  private final ImageLocationMetadataRemover imageLocationMetadataRemover;
  private final PhotoListFilterLogRepository photoListFilterLogRepository;
  private final PhotoViewLogRepository photoViewLogRepository;
  private final GeoIpResolver geoIpResolver;
  private final PhotoConfig photoConfig;
  private final AccessLogConfig accessLogConfig;
  private final PhotoQuotaPolicy photoQuotaPolicy;
  private final ImageFileValidationPolicy imageFileValidationPolicy;
  private final PhotoFileExtensionPolicy photoFileExtensionPolicy;
  private final LocationInputPolicy locationInputPolicy;
  private final ApplicationEventPublisher applicationEventPublisher;
  private final PortfolioMstRepository portfolioMstRepository;
  private final PortfolioAggregateRepository portfolioAggregateRepository;
  private final PortfolioTemplateSettingsPolicy portfolioTemplateSettingsPolicy;

  /**
   * 写真一覧を、ページング情報に従い取得する
   *
   * <p>季節・時期順の場合、DB側でも近似的に月日順で並び替えた上でページング対象を絞り込んでいるが、 取得したページ内での厳密な並び順を保証するためアプリケーション層でも並び替えを行う
   *
   * @param photoListGetModel {@link PhotoListGetModel}
   * @return {@link PhotoPageModel}
   * @throws GalleryException 指定のアカウントが存在しなかった場合
   */
  @Override
  @Transactional(readOnly = true)
  public PhotoPageModel getPhotoList(PhotoListGetModel photoListGetModel) throws GalleryException {
    AccountModel accountModel =
        accountRepository.getByAccountId(photoListGetModel.getPhotoAccountId());
    if (Objects.isNull(accountModel)) {
      throw ErrorEnum.PHOTO_NOT_FOUND.toException();
    }

    PhotoPageModel photoPageModel =
        photoDetailRepository.getPhotoList(
            PhotoGetModel.of(
                photoListGetModel,
                accountModel.getAccountNo(),
                photoConfig.getPhotoCountPerPage()));

    // 絞り込み・並び替え条件の利用状況ログ。閲覧対象が自分自身のギャラリーの場合は、絞り込み
    // パネルからの明示的な検索実行を含めて一切対象外とする（自分自身かどうかはクライアントの
    // 申告を信用せず、ここで照合し直す（多層防御））。自分以外のギャラリーの場合のみ、以下の
    // いずれかで記録する
    // ・ユーザーが絞り込みパネルから明示的に検索を実行した場合
    // ・そのギャラリーを初めて開いた場合（「見た」事実を残す目的。アカウント一覧経由・URL直接
    //   アクセスいずれも対象）
    // ログイン直後の自分自身のギャラリーへの初期表示・写真詳細ページからの戻り・「もっと見る」に
    // よるページ送り等の自動取得は対象外とする
    boolean isOwnGallery =
        photoListGetModel.getAccountNo() != null
            && photoListGetModel.getAccountNo().equals(accountModel.getAccountNo());
    if (photoListGetModel.getPageNo() == 1
        && !isOwnGallery
        && (Boolean.TRUE.equals(photoListGetModel.getSearchExecuted())
            || Boolean.TRUE.equals(photoListGetModel.getLogInitialView()))) {
      recordPhotoListFilterLog(photoListGetModel, accountModel.getAccountNo());
    }

    PhotoModelList photoModelList = toPresignedUrls(photoPageModel.getPhotoModelList());

    if (SortPhotoEnum.SEASON.equals(photoListGetModel.getSortBy())) {
      return PhotoPageModel.of(
          photoModelList.sorted(getSeasonComparator()), photoPageModel.getIsLast());
    }
    return PhotoPageModel.of(photoModelList, photoPageModel.getIsLast());
  }

  /**
   * 写真一覧の各要素の画像ファイルパス（S3オブジェクトキー）を、有効期限付きの署名付きURLへ差し替える
   *
   * @param photoModelList 差し替え前の{@link PhotoModelList}
   * @return 差し替え後の{@link PhotoModelList}
   */
  private PhotoModelList toPresignedUrls(PhotoModelList photoModelList) {
    return PhotoModelList.of(
        photoModelList.stream()
            .map(photoModel ->
                photoModel.toBuilder()
                    .imageFilePath(fileRepository.getPresignedUrl(photoModel.getImageFilePath()))
                    .build())
            .toList());
  }

  /**
   * 写真一覧の絞り込み・並び替え条件の利用状況ログを記録する
   *
   * <p>このメソッド自体は{@code getPhotoList}の{@code readOnly = true}トランザクション内で実行されるが、 実際の書き込みは{@link
   * PhotoListFilterLogRepository#save}がREQUIRES_NEWで独立したトランザクションとして行う。
   * 同じギャラリー・送信元ネットワーク・閲覧者・絞り込み条件の記録は、重複排除の時間幅（{@code
   * app.access-log.dedup-window-minutes}）内なら1回だけ残し、
   * 条件が異なっても同じギャラリー・送信元ネットワーク・閲覧者の記録は時間幅内に上限件数（{@code
   * app.access-log.filter-log-max-per-window}）までにする。 ログ記録に失敗しても写真一覧の取得という主機能を妨げないよう、例外は握りつぶす
   *
   * @param photoListGetModel {@link PhotoListGetModel}
   * @param photoAccountNo 写真アカウント番号（閲覧対象ギャラリーの所有者）
   */
  private void recordPhotoListFilterLog(
      PhotoListGetModel photoListGetModel, AccountNo photoAccountNo) {
    try {
      IpGeoLocation geoLocation = geoIpResolver.resolve(photoListGetModel.getIpAddress());
      photoListFilterLogRepository.save(
          PhotoListFilterLogModel.builder()
              .photoAccountNo(photoAccountNo)
              .accountNo(photoListGetModel.getAccountNo())
              .directionKbn(photoListGetModel.getDirectionKbn())
              .isFavoriteOnly(photoListGetModel.getIsFavoriteOnly())
              .tagList(String.join(",", photoListGetModel.getTagList()))
              .sortBy(photoListGetModel.getSortBy())
              // 遷移元はオリジンだけを残す（パス・クエリ文字列は閲覧者に関わる情報を含みうるため）
              .referer(photoListGetModel.getReferer().toOrigin())
              .ipAddress(photoListGetModel.getIpAddress())
              .geoLocation(geoLocation)
              .build(),
          new AccessLogDedupWindowMinutes(accessLogConfig.getDedupWindowMinutes()),
          new AccessLogMaxRecordsPerWindow(accessLogConfig.getFilterLogMaxPerWindow()));
    } catch (RuntimeException e) {
      log.warn(
          "Failed to record photo list filter log. (photoAccountNo: {})",
          photoAccountNo.value(),
          e);
    }
  }

  /**
   * 写真詳細閲覧ログを記録する
   *
   * <p>このメソッド自体は{@code getPhotoDetail}の{@code readOnly = true}トランザクション内で実行されるが、 実際の書き込みは{@link
   * PhotoViewLogRepository#save}がREQUIRES_NEWで独立したトランザクションとして行う。
   * 同じ写真・送信元ネットワーク・閲覧者の記録は、重複排除の時間幅（{@code app.access-log.dedup-window-minutes}）内なら1回だけ残す。
   * ログ記録に失敗しても写真詳細の取得という主機能を妨げないよう、例外は握りつぶす
   *
   * @param photoDetailGetModel {@link PhotoDetailGetModel}
   * @param photoAccountNo 写真アカウント番号
   */
  private void recordPhotoViewLog(
      PhotoDetailGetModel photoDetailGetModel, AccountNo photoAccountNo) {
    try {
      IpGeoLocation geoLocation = geoIpResolver.resolve(photoDetailGetModel.getIpAddress());
      photoViewLogRepository.save(
          PhotoViewLogModel.builder()
              .photoAccountNo(photoAccountNo)
              .accountNo(photoDetailGetModel.getAccountNo())
              .photoNo(photoDetailGetModel.getPhotoNo())
              // 遷移元はオリジンだけを残す（パス・クエリ文字列は閲覧者に関わる情報を含みうるため）
              .referer(photoDetailGetModel.getReferer().toOrigin())
              .ipAddress(photoDetailGetModel.getIpAddress())
              .geoLocation(geoLocation)
              .build(),
          new AccessLogDedupWindowMinutes(accessLogConfig.getDedupWindowMinutes()));
    } catch (RuntimeException e) {
      log.warn("Failed to record photo view log. (photoAccountNo: {})", photoAccountNo.value(), e);
    }
  }

  /**
   * 写真のメタデータを含めた詳細情報を取得する
   *
   * @param photoDetailGetModel {@link PhotoDetailGetModel}
   * @return {@link PhotoDetailModel}
   * @throws GalleryException 写真、または指定のアカウントが存在しなかった場合
   */
  @Override
  @Transactional(readOnly = true)
  public PhotoDetailModel getPhotoDetail(PhotoDetailGetModel photoDetailGetModel)
      throws GalleryException {
    AccountModel accountModel =
        accountRepository.getByAccountId(photoDetailGetModel.getPhotoAccountId());
    if (Objects.isNull(accountModel)) {
      throw ErrorEnum.PHOTO_NOT_FOUND.toException();
    }

    PhotoDetailModel photoDetailModel =
        photoDetailRepository.getPhotoDetail(
            PhotoDetailSearchModel.of(photoDetailGetModel, accountModel.getAccountNo()));

    // 写真詳細閲覧ログ（写真の存在確認が通った場合のみ記録する）。ただし閲覧者が写真の所有者
    // 本人の場合は対象外とする（自分自身の写真を見ただけでは記録しない）
    boolean isOwnPhoto =
        photoDetailGetModel.getAccountNo() != null
            && photoDetailGetModel.getAccountNo().equals(accountModel.getAccountNo());
    if (!isOwnPhoto) {
      recordPhotoViewLog(photoDetailGetModel, accountModel.getAccountNo());
    }

    var builder =
        photoDetailModel.toBuilder()
            .imageFilePath(fileRepository.getPresignedUrl(photoDetailModel.getImageFilePath()));

    // 位置情報が非公開の写真は、閲覧者が本人でない限り撮影場所（ロケーション番号・住所・緯度経度・
    // 表示名）を返さない（撮影場所からの個人特定を防ぐ）。公開フラグ自体も本人以外には返さない
    // （「撮影場所が隠された写真」であること自体を知らせないため。所有者の編集画面でのみ必要な値）
    if (isLocationHiddenFor(photoDetailModel, photoDetailGetModel, accountModel.getAccountNo())) {
      builder
          .locationNo(null)
          .geoLocation(GeoLocation.empty())
          .displayName(null)
          .isLocationPublic(null);
    }
    return builder.build();
  }

  /**
   * この写真詳細の閲覧要求に対して、位置情報を秘匿すべきかどうかを判定する
   *
   * @param photoDetailModel 取得した写真詳細
   * @param photoDetailGetModel 取得要求（閲覧者のアカウント番号を含む。未認証なら null）
   * @param ownerAccountNo 写真所有者のアカウント番号
   * @return 位置情報を秘匿すべき場合 true
   */
  private boolean isLocationHiddenFor(
      PhotoDetailModel photoDetailModel,
      PhotoDetailGetModel photoDetailGetModel,
      AccountNo ownerAccountNo) {
    boolean isLocationPublic =
        photoDetailModel.getIsLocationPublic() != null
            && photoDetailModel.getIsLocationPublic().value();
    if (isLocationPublic) {
      return false;
    }
    AccountNo viewerAccountNo = photoDetailGetModel.getAccountNo();
    boolean isOwner =
        viewerAccountNo != null && viewerAccountNo.value().equals(ownerAccountNo.value());
    return !isOwner;
  }

  /**
   * 写真を登録・更新する
   *
   * <p>新規登録分については、アカウント行のロックにより直列化したうえで登録枚数の上限を トランザクション内で再検証し、チェックと登録の間のレースによる上限バイパスを防ぐ
   *
   * @param photoDetailModelList {@link PhotoDetailModelList}
   * @throws GalleryException 以下のいずれかに該当する場合 ・新規登録時に画像ファイルが指定されていない場合 ・許可されていない拡張子のファイルの場合
   *     ・画像ファイルのContent-Typeが許可されていない場合 ・画像ファイルのマジックバイトが既知の画像フォーマットと一致しない、または構造が壊れている場合
   *     ・画像ファイルのサイズが上限を超えている場合 ・同じファイル名のファイルが既に保存済みの場合 ・登録枚数の上限に達している場合
   *     ・ロケーションの新規入力なのに管理名・表示名・緯度・経度のいずれかが未指定の場合 ・選択されたロケーションが本人所有でない場合 ・登録に失敗した場合 ・更新に失敗した場合
   */
  @Override
  @Transactional(rollbackFor = GalleryException.class)
  public PhotoSaveResultModel savePhotos(PhotoDetailModelList photoDetailModelList)
      throws GalleryException {
    if (Objects.isNull(photoDetailModelList)) return null;
    if (photoDetailModelList.isEmpty()) return null;

    for (PhotoDetailModel photoDetailModel : photoDetailModelList) {
      if (!locationInputPolicy.isValid(
          photoDetailModel.getLocationNo(),
          photoDetailModel.getManagementName(),
          photoDetailModel.getDisplayName(),
          photoDetailModel.getGeoLocation())) {
        throw ErrorEnum.INVALID_INPUT.toException();
      }
    }

    AccountNo photoAccountNo = photoDetailModelList.getFirst().getAccountNo();
    accountRepository.lockForUpdate(photoAccountNo);

    Long photoNo = photoMstRepository.getNewPhotoNo(photoAccountNo).value();
    PhotoNo savedPhotoNo = new PhotoNo(photoNo);
    ImageFilePath savedImageFilePath = null;
    // DBおよびS3には「{アカウント番号}/{写真番号}-{ランダム}.{拡張子}」形式のオブジェクトキーを保存する。
    // クライアント送信のファイル名はキーに含めない（パストラバーサル・特殊文字混入・衝突・列挙の防止）。
    // 表示名としての元ファイル名は photo_mst.image_file_name に別途保持する。
    // プレフィックスには変更されうるアカウントIDではなく不変のアカウント番号を用いる
    // （ID変更後にアカウントを削除しても旧IDプレフィックス配下のオブジェクトが残るのを防ぐ）
    String filePath = photoAccountNo.value() + "/";

    // ファイルI/OはDBトランザクションの対象外のため、途中の登録失敗でDBがロールバックされても
    // 書き込み済みのファイルは自動的には戻らない。登録済みファイルを記録しておき、失敗時に補償削除する
    List<ImageFilePath> registeredImageFilePaths = new ArrayList<>();
    // 写真の更新に伴い下書きに戻したポートフォリオ（画面でユーザーに通知するため戻り値で返す）
    Map<PortfolioNo, PortfolioModel> revertedPortfolios = new LinkedHashMap<>();

    // 新規登録分については、1件も登録処理（ファイルアップロード・DB登録）を始める前に、
    // リクエスト全体の枚数で登録枚数の上限超過を判定する
    long newRegistrationCount =
        photoDetailModelList.stream().filter(m -> Objects.isNull(m.getPhotoNo())).count();
    if (newRegistrationCount > 0) {
      AccountModel accountModel = accountRepository.getByAccountNo(photoAccountNo);
      PhotoCount registeredCount = new PhotoCount(photoMstRepository.count(photoAccountNo));
      if (photoQuotaPolicy.isReached(
          accountModel.getAuthorityKbn(),
          registeredCount,
          new PhotoCount((int) newRegistrationCount),
          buildPhotoUpperLimits())) {
        throw ErrorEnum.REACHED_REGISTRATION_LIMIT.toException();
      }
    }

    try {
      for (PhotoDetailModel photoDetailModel : photoDetailModelList) {
        if (Objects.isNull(photoDetailModel.getPhotoNo())) {
          savedImageFilePath = registPhoto(photoDetailModel, new PhotoNo(photoNo), filePath);
          registeredImageFilePaths.add(savedImageFilePath);
          ++photoNo;
        } else {
          savedPhotoNo = photoDetailModel.getPhotoNo();
          updatePhoto(photoDetailModel, revertedPortfolios);
        }
      }
    } catch (GalleryException e) {
      deleteOrphanedFiles(registeredImageFilePaths);
      throw e;
    } catch (RuntimeException e) {
      // GalleryException 以外（DBアクセスエラー等）でトランザクションがロールバックされる場合も、
      // 書き込み済みのファイルは自動的には戻らないため補償削除する
      deleteOrphanedFiles(registeredImageFilePaths);
      throw e;
    }
    // 新規登録があった場合、フロントのアップロード後プレビュー用に署名付きURLを返す
    ImageFilePath savedImageUrl =
        Objects.nonNull(savedImageFilePath)
            ? fileRepository.getPresignedUrl(savedImageFilePath)
            : null;
    return PhotoSaveResultModel.builder()
        .photoNo(savedPhotoNo)
        .imageFilePath(savedImageUrl)
        .revertedPortfolioList(PortfolioModelList.of(List.copyOf(revertedPortfolios.values())))
        .build();
  }

  /**
   * 写真を1件登録し、登録イベントを発行する
   *
   * @param photoDetailModel {@link PhotoDetailModel}
   * @param newPhotoNo 新規採番した写真番号
   * @param filePath 写真の保存先ディレクトリパス
   * @return 保存した画像ファイルパス
   * @throws GalleryException 以下のいずれかに該当する場合 ・画像ファイルが指定されていない場合 ・許可されていない拡張子のファイルの場合
   *     ・画像ファイルのContent-Typeが許可されていない場合 ・画像ファイルのマジックバイトが既知の画像フォーマットと一致しない、または構造が壊れている場合
   *     ・画像ファイルのサイズが上限を超えている場合 ・同じファイル名のファイルが既に保存済みの場合 ・登録に失敗した場合
   */
  private ImageFilePath registPhoto(
      PhotoDetailModel photoDetailModel, PhotoNo newPhotoNo, String filePath)
      throws GalleryException {
    validateImageFile(photoDetailModel.getImageFile());

    if (!photoFileExtensionPolicy.isAllowedExtension(photoDetailModel.getImageFile())) {
      throw ErrorEnum.INVALID_PHOTO_FILE_EXTENSION.toException();
    }

    // 画像に埋め込まれた撮影場所（EXIFのGPS情報等）は、位置情報を非公開にした写真でも署名付きURLから
    // 読み取れてしまうため、保存前に取り除く（撮影設定は抽出済みのため表示に影響しない）
    ImageFile sanitizedImageFile =
        imageLocationMetadataRemover.remove(photoDetailModel.getImageFile());

    // オブジェクトキーはサーバ側で生成する。クライアント送信のファイル名は一切キーに含めない
    // （写真番号はアカウント内で一意、ランダム値で推測・列挙を防止、拡張子は検証済みのものを用いる）
    String objectKey =
        filePath
            + newPhotoNo.value()
            + "-"
            + UUID.randomUUID().toString().replace("-", "")
            + "."
            + resolveExtension(photoDetailModel.getImageFile());
    Photo photo = Photo.forRegist(photoDetailModel, newPhotoNo, new ImageFilePath(objectKey));
    photoAggregateRepository.regist(photo);
    fileRepository.save(FileModel.of(photo.getImageFilePath(), sanitizedImageFile));
    applicationEventPublisher.publishEvent(
        new PhotoRegisteredEvent(photo.getAccountNo(), photo.getPhotoNo()));
    return photo.getImageFilePath();
  }

  /**
   * 画像ファイルの拡張子（小文字）を返す
   *
   * <p>呼び出し前に {@code photoFileExtensionPolicy.isAllowedExtension} で許可拡張子であることを検証済みの前提。
   * 生成するオブジェクトキーの末尾に付与し、Content-Type の決定にも用いる。
   *
   * @param imageFile {@link ImageFile}
   * @return 拡張子（小文字。ドットは含まない）
   */
  private String resolveExtension(ImageFile imageFile) {
    String originalFilename = imageFile.value().getOriginalFilename();
    int lastDotIndex = originalFilename == null ? -1 : originalFilename.lastIndexOf('.');
    return originalFilename == null || lastDotIndex < 0
        ? "bin"
        : originalFilename.substring(lastDotIndex + 1).toLowerCase(Locale.ROOT);
  }

  /**
   * 登録済みだがDBロールバック対象となった孤立ファイルを削除する
   *
   * <p>削除自体の失敗は元の例外の伝播を妨げないよう、ログ出力のみに留める
   *
   * @param imageFilePaths 削除対象の画像ファイルパスのリスト
   */
  private void deleteOrphanedFiles(List<ImageFilePath> imageFilePaths) {
    for (ImageFilePath imageFilePath : imageFilePaths) {
      try {
        fileRepository.delete(imageFilePath);
      } catch (RuntimeException e) {
        log.warn(
            "Failed to delete orphaned file after registration rollback. (imageFilePath: {})",
            imageFilePath.value(),
            e);
      }
    }
  }

  /**
   * 画像ファイルの物理削除をトランザクションのコミット後に遅延実行する
   *
   * <p>トランザクション内で先にファイルを消すと、後続処理の失敗でDBがロールバックされたときに 「レコードはあるが実体ファイルが無い」不整合が残る。コミット確定後に削除することでこれを防ぐ。
   * 削除自体の失敗はログ出力に留め、削除漏れは後続のクリーンアップに委ねる。 トランザクションが無い場合（単体実行等）は即時削除する
   *
   * @param imageFilePaths 削除対象の画像ファイルパスのリスト
   */
  private void deleteFilesAfterCommit(List<ImageFilePath> imageFilePaths) {
    if (imageFilePaths.isEmpty()) {
      return;
    }
    List<ImageFilePath> targets = List.copyOf(imageFilePaths);
    if (TransactionSynchronizationManager.isSynchronizationActive()) {
      TransactionSynchronizationManager.registerSynchronization(
          new TransactionSynchronization() {
            @Override
            public void afterCommit() {
              deleteFilesQuietly(targets);
            }
          });
    } else {
      deleteFilesQuietly(targets);
    }
  }

  /**
   * 画像ファイルを削除する。失敗しても例外を伝播させずログ出力に留める
   *
   * @param imageFilePaths 削除対象の画像ファイルパスのリスト
   */
  private void deleteFilesQuietly(List<ImageFilePath> imageFilePaths) {
    for (ImageFilePath imageFilePath : imageFilePaths) {
      try {
        fileRepository.delete(imageFilePath);
      } catch (RuntimeException e) {
        log.warn(
            "Failed to delete image file after commit. (imageFilePath: {})",
            imageFilePath.value(),
            e);
      }
    }
  }

  /**
   * 新規登録時の画像ファイルの実効性を検証する（Content-Type・マジックバイト・サイズ）
   *
   * <p>新規登録時は画像ファイルの指定が必須であり、拡張子やContent-Typeの偽装を見破るため実際のバイナリ内容も検証する
   *
   * @param imageFile {@link ImageFile}
   * @throws GalleryException 以下のいずれかに該当する場合 ・画像ファイルが指定されていない場合 ・画像ファイルのContent-Typeが許可されていない場合
   *     ・画像ファイルのマジックバイトが既知の画像フォーマットと一致しない場合 ・画像ファイルのサイズが上限を超えている場合
   */
  private void validateImageFile(ImageFile imageFile) throws GalleryException {
    if (Objects.isNull(imageFile)) {
      throw ErrorEnum.IMAGE_FILE_REQUIRED.toException();
    }
    // サイズ超過はバイナリ内容を読む前に弾く（大きなファイルの読み込みコストを避ける）
    if (imageFileValidationPolicy.isSizeExceeded(
        imageFile, new MaxFileSizeMb(photoConfig.getMaxFileSizeMb()))) {
      throw ErrorEnum.IMAGE_FILE_SIZE_EXCEEDED.toException();
    }
    if (!imageFileValidationPolicy.isAllowedContentType(imageFile)) {
      throw ErrorEnum.UNSUPPORTED_IMAGE_CONTENT_TYPE.toException();
    }
    if (!imageFileValidationPolicy.isValidSignature(imageFile)) {
      throw ErrorEnum.INVALID_IMAGE_SIGNATURE.toException();
    }
  }

  /**
   * 写真を1件更新し、更新イベントを発行する
   *
   * <p>画像ファイルパスはリクエスト値を信用せず、DB上の既存値をそのまま引き継ぐ（クライアント入力によるファイルパス汚染を防ぐため）
   *
   * <p>撮影場所の削除・位置情報の非公開化により地図に表示できる写真がなくなった、公開中の地図型のポートフォリオは下書きに戻す
   *
   * @param photoDetailModel {@link PhotoDetailModel}
   * @param revertedPortfolios 下書きに戻したポートフォリオ（ポートフォリオ番号をキーとする）
   * @throws GalleryException 更新に失敗した場合
   */
  private void updatePhoto(
      PhotoDetailModel photoDetailModel, Map<PortfolioNo, PortfolioModel> revertedPortfolios)
      throws GalleryException {
    PhotoDetailModel existing =
        photoDetailRepository.getPhotoDetail(
            PhotoDetailSearchModel.builder()
                // 所有者本人として取得する（管理者により非公開にされた写真も本人は編集できるため）
                .accountNo(photoDetailModel.getAccountNo())
                .photoAccountNo(photoDetailModel.getAccountNo())
                .photoNo(photoDetailModel.getPhotoNo())
                .build());
    Photo photo =
        Photo.forUpdate(
            photoDetailModel.toBuilder().imageFilePath(existing.getImageFilePath()).build());
    photoAggregateRepository.update(photo);
    revertUnmappableMapPortfolios(photo.getAccountNo(), photo.getPhotoNo(), revertedPortfolios);
    applicationEventPublisher.publishEvent(
        new PhotoUpdatedEvent(photo.getAccountNo(), photo.getPhotoNo()));
  }

  /**
   * 更新した写真を使用している公開中の地図型のポートフォリオのうち、地図に表示できる写真がなくなったものを下書きに戻す
   *
   * <p>写真の撮影場所の削除・位置情報の非公開化により、公開ページの地図にピンを1本も立てられなくなるため、公開時と同じ条件
   * （地図に表示できる写真が1枚以上）で判定し直す。地図に表示できる写真が1枚でも残っていれば公開のままとする。
   * 地図型以外・下書きのポートフォリオは撮影場所に左右されないため対象外。下書きに戻したものは{@code revertedPortfolios}に追加する
   *
   * @param accountNo 写真所有者のアカウント番号
   * @param photoNo 更新した写真の写真番号
   * @param revertedPortfolios 下書きに戻したポートフォリオ（ポートフォリオ番号をキーとする）
   * @throws GalleryException ポートフォリオの更新に失敗した場合
   */
  private void revertUnmappableMapPortfolios(
      AccountNo accountNo, PhotoNo photoNo, Map<PortfolioNo, PortfolioModel> revertedPortfolios)
      throws GalleryException {
    PortfolioDetailModelList portfolios =
        portfolioMstRepository.getPortfolioDetailListByPhoto(accountNo, photoNo);
    for (PortfolioDetailModel detail : portfolios) {
      Portfolio portfolio = Portfolio.reconstruct(detail);
      PortfolioTemplateEnum templateKbn = detail.getTemplateKbn();
      if (!portfolio.isPublished()
          || !portfolioTemplateSettingsPolicy.requiresMappablePhotoCount(templateKbn)) {
        continue;
      }
      List<PhotoNo> photoNos =
          detail.getPortfolioPhotoModelList().stream()
              .map(PortfolioPhotoModel::getPhotoNo)
              .toList();
      MappablePhotoCount mappablePhotoCount =
          new MappablePhotoCount(
              portfolioMstRepository.countMappablePhotos(accountNo, PhotoNoList.of(photoNos)));
      if (portfolioTemplateSettingsPolicy.isPublishableMappablePhotoCount(
          templateKbn, mappablePhotoCount)) {
        continue;
      }

      portfolio.revertToDraft();
      portfolioAggregateRepository.updateStatus(portfolio);
      revertedPortfolios.put(portfolio.getPortfolioNo(), toRevertedPortfolioModel(portfolio));
    }
  }

  /**
   * 写真を削除する
   *
   * <p>削除対象のS3オブジェクトキーはクライアント送信値を信用せず、写真番号をキーにDB上の値を取得して用いる
   * （クライアント入力によるファイルパス汚染・他オブジェクトの巻き込み削除を防ぐため）
   *
   * <p>削除した写真を使用しているポートフォリオからは、写真の削除と同じトランザクション内で写真を除外し、公開中だった
   * ポートフォリオは下書きに戻す（写真の構成が変わり公開ページの表示が崩れうるため、ユーザーに確認してから公開し直してもらう）。
   * 下書きに戻したポートフォリオは、画面でユーザーに通知するため戻り値で返す
   *
   * @param photoDeleteModelList {@link PhotoDeleteModelList}
   * @return 写真の削除に伴い公開から下書きに戻したポートフォリオの一覧
   * @throws GalleryException 写真が存在しない場合、または削除に失敗した場合
   */
  @Override
  @Transactional(rollbackFor = GalleryException.class)
  public PortfolioModelList deletePhotos(PhotoDeleteModelList photoDeleteModelList)
      throws GalleryException {
    List<ImageFilePath> deletedImageFilePaths = new ArrayList<>();
    Map<PortfolioNo, PortfolioModel> revertedPortfolios = new LinkedHashMap<>();
    for (PhotoDeleteModel photoDeleteModel : photoDeleteModelList) {
      // 画像ファイルパス（S3オブジェクトキー）はリクエスト値を信用せず、DB上の既存値を用いる
      PhotoDetailModel existing =
          photoDetailRepository.getPhotoDetail(
              PhotoDetailSearchModel.builder()
                  // 所有者本人として取得する（管理者により非公開にされた写真も本人は削除できるため）
                  .accountNo(photoDeleteModel.getAccountNo())
                  .photoAccountNo(photoDeleteModel.getAccountNo())
                  .photoNo(photoDeleteModel.getPhotoNo())
                  .build());
      ImageFilePath imageFilePathForDelete = existing.getImageFilePath();
      Photo photo =
          Photo.forDelete(
              photoDeleteModel.getAccountNo(),
              photoDeleteModel.getPhotoNo(),
              imageFilePathForDelete);
      photoAggregateRepository.delete(photo);
      deletedImageFilePaths.add(imageFilePathForDelete);
      removePhotoFromPortfolios(photo.getAccountNo(), photo.getPhotoNo(), revertedPortfolios);
      applicationEventPublisher.publishEvent(
          new PhotoDeletedEvent(photo.getAccountNo(), photo.getPhotoNo()));
    }

    // ファイルの物理削除はDBコミット確定後に行う（ロールバック時の不整合を防ぐ）
    deleteFilesAfterCommit(deletedImageFilePaths);

    return PortfolioModelList.of(List.copyOf(revertedPortfolios.values()));
  }

  /**
   * 削除した写真を、その写真を使用しているポートフォリオから除外する
   *
   * <p>公開中だったポートフォリオは{@link Portfolio#removePhoto}が下書きに戻すため、戻したものを{@code
   * revertedPortfolios}に追加する（複数枚の削除で同じポートフォリオが重複しないよう、ポートフォリオ番号をキーにする）
   *
   * @param accountNo 写真所有者のアカウント番号
   * @param photoNo 削除した写真の写真番号
   * @param revertedPortfolios 下書きに戻したポートフォリオ（ポートフォリオ番号をキーとする）
   * @throws GalleryException ポートフォリオの更新に失敗した場合
   */
  private void removePhotoFromPortfolios(
      AccountNo accountNo, PhotoNo photoNo, Map<PortfolioNo, PortfolioModel> revertedPortfolios)
      throws GalleryException {
    PortfolioDetailModelList portfolios =
        portfolioMstRepository.getPortfolioDetailListByPhoto(accountNo, photoNo);
    for (PortfolioDetailModel detail : portfolios) {
      Portfolio portfolio = Portfolio.reconstruct(detail);
      portfolio.removePhoto(photoNo);
      portfolioAggregateRepository.update(portfolio);

      if (portfolio.isRevertedToDraft()) {
        revertedPortfolios.put(portfolio.getPortfolioNo(), toRevertedPortfolioModel(portfolio));
      }
    }
  }

  /**
   * 下書きに戻したポートフォリオを、画面への通知用の{@link PortfolioModel}に変換する
   *
   * @param portfolio 下書きに戻した{@link Portfolio}
   * @return {@link PortfolioModel}
   */
  private PortfolioModel toRevertedPortfolioModel(Portfolio portfolio) {
    PortfolioDetailModel reverted = portfolio.getDetail();
    return PortfolioModel.builder()
        .accountNo(portfolio.getAccountNo())
        .portfolioNo(portfolio.getPortfolioNo())
        .theme(reverted.getTheme())
        .templateKbn(reverted.getTemplateKbn())
        .statusKbn(reverted.getStatusKbn())
        .photoCount(portfolio.getPhotoCount())
        .createdAt(reverted.getCreatedAt())
        .updatedAt(reverted.getUpdatedAt())
        .build();
  }

  /**
   * 全アカウントの写真一覧を、ページング情報に従い取得する（管理者用）
   *
   * <p>管理者により非公開にされた写真も含めて取得し、画像ファイルパスは署名付きURLへ差し替えて返す
   *
   * @param adminPhotoListGetModel {@link AdminPhotoListGetModel}
   * @return {@link AdminPhotoPageModel}
   */
  @Override
  @Transactional(readOnly = true)
  public AdminPhotoPageModel getPhotoListForAdmin(AdminPhotoListGetModel adminPhotoListGetModel) {
    AdminPhotoPageModel adminPhotoPageModel =
        photoDetailRepository.getPhotoListForAdmin(
            AdminPhotoGetModel.of(adminPhotoListGetModel, photoConfig.getPhotoCountPerPage()));

    return AdminPhotoPageModel.of(
        AdminPhotoModelList.of(
            adminPhotoPageModel.getAdminPhotoModelList().stream()
                .map(adminPhotoModel ->
                    adminPhotoModel.toBuilder()
                        .imageFilePath(
                            fileRepository.getPresignedUrl(adminPhotoModel.getImageFilePath()))
                        .build())
                .toList()),
        adminPhotoPageModel.getIsLast());
  }

  /**
   * 管理者により写真を非公開にする、または非公開を解除する
   *
   * <p>写真マスタの管理者非公開フラグの更新と、操作履歴（写真モデレーションログ）の登録を同一トランザクションで行う。
   * 画像ファイル（S3オブジェクト）は削除しない（誤判定時に解除で元に戻せるようにするため）
   *
   * @param photoVisibilityChangeModel {@link PhotoVisibilityChangeModel}
   * @throws GalleryException 写真が存在しない場合
   */
  @Override
  @Transactional(rollbackFor = GalleryException.class)
  public void changePhotoVisibilityByAdmin(PhotoVisibilityChangeModel photoVisibilityChangeModel)
      throws GalleryException {
    Photo photo =
        Photo.forModeration(
            photoVisibilityChangeModel.getPhotoAccountNo(),
            photoVisibilityChangeModel.getPhotoNo());
    if (photoVisibilityChangeModel.getIsHiddenByAdmin().value()) {
      photo.hideByAdmin(
          photoVisibilityChangeModel.getAdminAccountNo(), photoVisibilityChangeModel.getReason());
    } else {
      photo.unhideByAdmin(
          photoVisibilityChangeModel.getAdminAccountNo(), photoVisibilityChangeModel.getReason());
    }
    photoAggregateRepository.changeVisibility(photo);
    log.info(
        "Photo visibility changed by admin (accountNo: {}, photoNo: {}, isHiddenByAdmin: {},"
            + " adminAccountNo: {})",
        photo.getAccountNo().value(),
        photo.getPhotoNo().value(),
        photo.getHiddenByAdmin().value(),
        photo.getModeratorAccountNo().value());
  }

  /**
   * 該当アカウントが写真の登録枚数の上限に達しているかチェックする
   *
   * @param accountNo アカウント番号
   * @return 上限に達している場合、true
   */
  @Override
  @Transactional(readOnly = true)
  public Boolean isReachedUpperLimit(AccountNo accountNo) {
    AccountModel accountModel = accountRepository.getByAccountNo(accountNo);
    Integer count = photoMstRepository.count(accountNo);

    return photoQuotaPolicy.isReached(
        accountModel.getAuthorityKbn(), new PhotoCount(count), buildPhotoUpperLimits());
  }

  @Override
  @Transactional(readOnly = true)
  public Integer getRemainingPhotoCount(AccountNo accountNo) {
    AccountModel accountModel = accountRepository.getByAccountNo(accountNo);
    Integer count = photoMstRepository.count(accountNo);

    return photoQuotaPolicy.remainingCount(
        accountModel.getAuthorityKbn(), new PhotoCount(count), buildPhotoUpperLimits());
  }

  /**
   * 設定値から権限区分ごとの写真登録枚数上限を組み立てる
   *
   * @return {@link PhotoUpperLimits}
   */
  private PhotoUpperLimits buildPhotoUpperLimits() {
    return new PhotoUpperLimits(
        photoConfig.getMiniUserUpperLimit(), photoConfig.getNormalUserUpperLimit());
  }

  /**
   * 写真一覧の季節・時期順のComparatorを取得する
   *
   * <p>月日ベースの近似ソートのため、SQLのORDER BYではなくアプリケーション層で計算する
   *
   * @return {@link PhotoModel}のComparator
   */
  private Comparator<PhotoModel> getSeasonComparator() {
    return new Comparator<PhotoModel>() {
      @Override
      public int compare(PhotoModel photoModelA, PhotoModel photoModelB) {
        OffsetDateTime photoAtA =
            photoModelA.getPhotoAt().value().withOffsetSameInstant(Consts.JST);
        OffsetDateTime photoAtB =
            photoModelB.getPhotoAt().value().withOffsetSameInstant(Consts.JST);

        LocalDate dateA =
            LocalDate.of(2000, photoAtA.getMonth().getValue(), photoAtA.getDayOfMonth());
        LocalDate dateB =
            LocalDate.of(2000, photoAtB.getMonth().getValue(), photoAtB.getDayOfMonth());

        return (int) ChronoUnit.DAYS.between(dateA, dateB);
      }
    };
  }
}
