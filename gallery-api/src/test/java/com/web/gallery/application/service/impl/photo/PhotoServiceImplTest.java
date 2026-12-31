package com.web.gallery.application.service.impl.photo;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.web.gallery.application.aggregate.Photo;
import com.web.gallery.application.aggregate.Portfolio;
import com.web.gallery.application.config.AccessLogConfig;
import com.web.gallery.application.config.PhotoConfig;
import com.web.gallery.application.helper.GeoIpResolver;
import com.web.gallery.application.helper.ImageLocationMetadataRemover;
import com.web.gallery.application.model.account.AccountModel;
import com.web.gallery.application.model.photo.AdminPhotoGetModel;
import com.web.gallery.application.model.photo.AdminPhotoListGetModel;
import com.web.gallery.application.model.photo.AdminPhotoModel;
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
import com.web.gallery.application.model.photo.PhotoTagModel;
import com.web.gallery.application.model.photo.PhotoTagModelList;
import com.web.gallery.application.model.photo.PhotoViewLogModel;
import com.web.gallery.application.model.photo.PhotoVisibilityChangeModel;
import com.web.gallery.application.model.photo.PortfolioDetailModel;
import com.web.gallery.application.model.photo.PortfolioDetailModelList;
import com.web.gallery.application.model.photo.PortfolioModelList;
import com.web.gallery.application.model.photo.PortfolioPhotoModel;
import com.web.gallery.application.model.photo.PortfolioPhotoModelList;
import com.web.gallery.application.model.photo.PortfolioTagModelList;
import com.web.gallery.domain.enumeration.AuthorityEnum;
import com.web.gallery.domain.enumeration.DirectionEnum;
import com.web.gallery.domain.enumeration.ErrorEnum;
import com.web.gallery.domain.enumeration.PortfolioStatusEnum;
import com.web.gallery.domain.enumeration.PortfolioTemplateEnum;
import com.web.gallery.domain.enumeration.SortPhotoEnum;
import com.web.gallery.domain.event.PhotoDeletedEvent;
import com.web.gallery.domain.event.PhotoRegisteredEvent;
import com.web.gallery.domain.event.PhotoUpdatedEvent;
import com.web.gallery.domain.exception.BadRequestException;
import com.web.gallery.domain.exception.GalleryException;
import com.web.gallery.domain.exception.PhotoNotAdditableException;
import com.web.gallery.domain.exception.PhotoNotFoundException;
import com.web.gallery.domain.exception.RegistFailureException;
import com.web.gallery.domain.exception.UpdateFailureException;
import com.web.gallery.domain.model.account.AccountId;
import com.web.gallery.domain.model.account.AccountName;
import com.web.gallery.domain.model.account.AccountNo;
import com.web.gallery.domain.model.common.AccessLogDedupWindowMinutes;
import com.web.gallery.domain.model.common.AccessLogMaxRecordsPerWindow;
import com.web.gallery.domain.model.common.Address;
import com.web.gallery.domain.model.common.GeoLocation;
import com.web.gallery.domain.model.common.IpAddress;
import com.web.gallery.domain.model.common.IpGeoLocation;
import com.web.gallery.domain.model.common.Latitude;
import com.web.gallery.domain.model.common.LocationDisplayName;
import com.web.gallery.domain.model.common.Longitude;
import com.web.gallery.domain.model.common.Referer;
import com.web.gallery.domain.model.photo.Caption;
import com.web.gallery.domain.model.photo.DisplayOrder;
import com.web.gallery.domain.model.photo.ExifData;
import com.web.gallery.domain.model.photo.FValue;
import com.web.gallery.domain.model.photo.FavoriteCount;
import com.web.gallery.domain.model.photo.FocalLength;
import com.web.gallery.domain.model.photo.ImageFile;
import com.web.gallery.domain.model.photo.ImageFilePath;
import com.web.gallery.domain.model.photo.IsFavorite;
import com.web.gallery.domain.model.photo.IsFavoriteOnly;
import com.web.gallery.domain.model.photo.IsHiddenByAdmin;
import com.web.gallery.domain.model.photo.IsLocationPublic;
import com.web.gallery.domain.model.photo.Iso;
import com.web.gallery.domain.model.photo.LocationNo;
import com.web.gallery.domain.model.photo.MappablePhotoCount;
import com.web.gallery.domain.model.photo.MaxFileSizeMb;
import com.web.gallery.domain.model.photo.ModerationReason;
import com.web.gallery.domain.model.photo.PhotoAt;
import com.web.gallery.domain.model.photo.PhotoCount;
import com.web.gallery.domain.model.photo.PhotoEnglishTitle;
import com.web.gallery.domain.model.photo.PhotoJapaneseTitle;
import com.web.gallery.domain.model.photo.PhotoNo;
import com.web.gallery.domain.model.photo.PhotoUpperLimits;
import com.web.gallery.domain.model.photo.PortfolioDescription;
import com.web.gallery.domain.model.photo.PortfolioNo;
import com.web.gallery.domain.model.photo.PortfolioTheme;
import com.web.gallery.domain.model.photo.ShutterSpeed;
import com.web.gallery.domain.model.photo.TagEnglishName;
import com.web.gallery.domain.model.photo.TagJapaneseName;
import com.web.gallery.domain.model.photo.TagNo;
import com.web.gallery.domain.model.photo.TemplateSettings;
import com.web.gallery.domain.service.ImageFileValidationPolicy;
import com.web.gallery.domain.service.LocationInputPolicy;
import com.web.gallery.domain.service.PhotoFileExtensionPolicy;
import com.web.gallery.domain.service.PhotoQuotaPolicy;
import com.web.gallery.domain.service.PortfolioTemplateSettingsPolicy;
import com.web.gallery.infrastructure.persistence.repository.account.AccountRepositoryImpl;
import com.web.gallery.infrastructure.persistence.repository.photo.FileRepositoryImpl;
import com.web.gallery.infrastructure.persistence.repository.photo.PhotoAggregateRepositoryImpl;
import com.web.gallery.infrastructure.persistence.repository.photo.PhotoDetailRepositoryImpl;
import com.web.gallery.infrastructure.persistence.repository.photo.PhotoListFilterLogRepositoryImpl;
import com.web.gallery.infrastructure.persistence.repository.photo.PhotoMstRepositoryImpl;
import com.web.gallery.infrastructure.persistence.repository.photo.PhotoViewLogRepositoryImpl;
import com.web.gallery.infrastructure.persistence.repository.photo.PortfolioAggregateRepositoryImpl;
import com.web.gallery.infrastructure.persistence.repository.photo.PortfolioMstRepositoryImpl;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.multipart.MultipartFile;

@ActiveProfiles("test")
@ExtendWith(MockitoExtension.class)
public class PhotoServiceImplTest {

  /**
   * サーバ生成の不透明オブジェクトキー（{@code {accountId}/{写真番号}-{ランダム32桁}.{拡張子}}）であることを検証する
   *
   * @param actual 実際のキー（{@link ImageFilePath} または文字列）
   * @param accountNo アカウント番号（キーのプレフィックス。変更されうるアカウントIDは用いない）
   * @param photoNo 写真番号
   * @param extension 拡張子（ドットなし）
   */
  private static void assertOpaqueObjectKey(
      Object actual, long accountNo, long photoNo, String extension) {
    String key = actual instanceof ImageFilePath path ? path.value() : String.valueOf(actual);
    String expectedPattern = "^" + accountNo + "/" + photoNo + "-[0-9a-f]{32}\\." + extension + "$";
    assertTrue(
        key.matches(expectedPattern),
        "オブジェクトキーが不正です。expected pattern: " + expectedPattern + ", actual: " + key);
  }

  @InjectMocks private PhotoServiceImpl photoServiceImpl;

  @Mock private PhotoDetailRepositoryImpl photoDetailRepositoryImpl;

  @Mock private PhotoMstRepositoryImpl photoMstRepositoryImpl;

  @Mock private PhotoAggregateRepositoryImpl photoAggregateRepositoryImpl;

  @Mock private AccountRepositoryImpl accountRepositoryImpl;

  @Mock private FileRepositoryImpl fileRepositoryImpl;

  @Mock private ImageLocationMetadataRemover imageLocationMetadataRemover;

  @Mock private PhotoListFilterLogRepositoryImpl photoListFilterLogRepositoryImpl;

  @Mock private PhotoViewLogRepositoryImpl photoViewLogRepositoryImpl;

  @Mock private GeoIpResolver geoIpResolver;

  @Mock private PhotoConfig photoConfig;

  @Mock private AccessLogConfig accessLogConfig;

  @Mock private PhotoQuotaPolicy photoQuotaPolicy;

  @Mock private ImageFileValidationPolicy imageFileValidationPolicy;

  @Mock private PhotoFileExtensionPolicy photoFileExtensionPolicy;

  @Mock private LocationInputPolicy locationInputPolicy;

  @Mock private ApplicationEventPublisher applicationEventPublisher;

  @Mock private PortfolioMstRepositoryImpl portfolioMstRepositoryImpl;

  @Mock private PortfolioAggregateRepositoryImpl portfolioAggregateRepositoryImpl;

  @Mock private PortfolioTemplateSettingsPolicy portfolioTemplateSettingsPolicy;

  /**
   * 署名付きURL発行のスタブ。渡されたS3オブジェクトキーをそのまま返すことで、 URL差し替え後もキーベースのアサーションを維持できるようにする（実際のURL生成は {@code
   * FileRepositoryImplTest} で検証する）。
   */
  @BeforeEach
  void setUpPresignedUrlStub() {
    lenient()
        .doAnswer(invocation -> invocation.getArgument(0))
        .when(fileRepositoryImpl)
        .getPresignedUrl(any(ImageFilePath.class));
    lenient().when(geoIpResolver.resolve(any(IpAddress.class))).thenReturn(IpGeoLocation.empty());
    // 位置情報の除去は既定で入力をそのまま返す（除去したファイルを保存することは個別のテストで検証する）
    lenient()
        .doAnswer(invocation -> invocation.getArgument(0))
        .when(imageLocationMetadataRemover)
        .remove(any(ImageFile.class));
    lenient()
        .when(
            locationInputPolicy.isValid(
                any(), any(), any(), any(com.web.gallery.domain.model.common.GeoLocation.class)))
        .thenReturn(true);
    // MaxFileSizeMbのコンパクトコンストラクタは0以下を許容しないため、未設定時のデフォルト値(0)を避ける
    lenient().doReturn(5).when(photoConfig).getMaxFileSizeMb();
    lenient().doReturn(30).when(accessLogConfig).getDedupWindowMinutes();
    lenient().doReturn(20).when(accessLogConfig).getFilterLogMaxPerWindow();
    // 写真の更新・削除時に参照する、写真を使用しているポートフォリオ（個別のテストで上書きしない限りなし）
    lenient()
        .doReturn(PortfolioDetailModelList.empty())
        .when(portfolioMstRepositoryImpl)
        .getPortfolioDetailListByPhoto(any(AccountNo.class), any(PhotoNo.class));
  }

  @Nested
  @Order(1)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class getPhotoList {
    PhotoModelList createPhotoModelList() {
      List<PhotoModel> photoModelList = new ArrayList<PhotoModel>();

      List<PhotoTagModel> photoTagModelList1 = new ArrayList<PhotoTagModel>();
      photoTagModelList1.add(
          PhotoTagModel.builder()
              .accountNo(new AccountNo(1L))
              .photoNo(new PhotoNo(1L))
              .tagNo(new TagNo(1L))
              .tagJapaneseName(new TagJapaneseName("太陽"))
              .tagEnglishName(new TagEnglishName("sun"))
              .build());
      photoTagModelList1.add(
          PhotoTagModel.builder()
              .accountNo(new AccountNo(1L))
              .photoNo(new PhotoNo(1L))
              .tagNo(new TagNo(2L))
              .tagJapaneseName(new TagJapaneseName("海"))
              .tagEnglishName(new TagEnglishName("sea"))
              .build());
      PhotoModel photoModel1 =
          PhotoModel.builder()
              .accountNo(new AccountNo(1L))
              .photoNo(new PhotoNo(1L))
              .favoriteCount(new FavoriteCount(1))
              .isFavorite(new IsFavorite(false))
              .photoAt(
                  new PhotoAt(OffsetDateTime.of(2000, 12, 1, 0, 0, 0, 0, ZoneOffset.ofHours(0))))
              .imageFilePath(new ImageFilePath("DSC111.jpg"))
              .caption(new Caption("キャプション1"))
              .directionKbn(DirectionEnum.VERTICAL)
              .photoTagModelList(PhotoTagModelList.of(photoTagModelList1))
              .build();
      photoModelList.add(photoModel1);

      List<PhotoTagModel> photoTagModelList2 = new ArrayList<PhotoTagModel>();
      photoTagModelList2.add(
          PhotoTagModel.builder()
              .accountNo(new AccountNo(1L))
              .photoNo(new PhotoNo(2L))
              .tagNo(new TagNo(1L))
              .tagJapaneseName(new TagJapaneseName("太陽"))
              .tagEnglishName(new TagEnglishName("sun"))
              .build());
      photoTagModelList2.add(
          PhotoTagModel.builder()
              .accountNo(new AccountNo(1L))
              .photoNo(new PhotoNo(2L))
              .tagNo(new TagNo(2L))
              .tagJapaneseName(new TagJapaneseName("海"))
              .tagEnglishName(new TagEnglishName("sea"))
              .build());
      PhotoModel photoModel2 =
          PhotoModel.builder()
              .accountNo(new AccountNo(1L))
              .photoNo(new PhotoNo(2L))
              .favoriteCount(new FavoriteCount(3))
              .isFavorite(new IsFavorite(false))
              .photoAt(
                  new PhotoAt(OffsetDateTime.of(2001, 6, 1, 0, 0, 0, 0, ZoneOffset.ofHours(0))))
              .imageFilePath(new ImageFilePath("DSC222.jpg"))
              .caption(new Caption("キャプション2"))
              .directionKbn(DirectionEnum.VERTICAL)
              .photoTagModelList(PhotoTagModelList.of(photoTagModelList2))
              .build();
      photoModelList.add(photoModel2);

      List<PhotoTagModel> photoTagModelList3 = new ArrayList<PhotoTagModel>();
      photoTagModelList3.add(
          PhotoTagModel.builder()
              .accountNo(new AccountNo(1L))
              .photoNo(new PhotoNo(3L))
              .tagNo(new TagNo(1L))
              .tagJapaneseName(new TagJapaneseName("太陽"))
              .tagEnglishName(new TagEnglishName("sun"))
              .build());
      photoTagModelList3.add(
          PhotoTagModel.builder()
              .accountNo(new AccountNo(1L))
              .photoNo(new PhotoNo(3L))
              .tagNo(new TagNo(2L))
              .tagJapaneseName(new TagJapaneseName("海"))
              .tagEnglishName(new TagEnglishName("sea"))
              .build());
      PhotoModel photoModel3 =
          PhotoModel.builder()
              .accountNo(new AccountNo(1L))
              .photoNo(new PhotoNo(3L))
              .favoriteCount(new FavoriteCount(2))
              .isFavorite(new IsFavorite(false))
              .photoAt(
                  new PhotoAt(OffsetDateTime.of(2002, 3, 1, 0, 0, 0, 0, ZoneOffset.ofHours(0))))
              .imageFilePath(new ImageFilePath("DSC333.jpg"))
              .caption(new Caption("キャプション3"))
              .directionKbn(DirectionEnum.VERTICAL)
              .photoTagModelList(PhotoTagModelList.of(photoTagModelList3))
              .build();
      photoModelList.add(photoModel3);

      List<PhotoTagModel> photoTagModelList4 = new ArrayList<PhotoTagModel>();
      photoTagModelList4.add(
          PhotoTagModel.builder()
              .accountNo(new AccountNo(1L))
              .photoNo(new PhotoNo(4L))
              .tagNo(new TagNo(1L))
              .tagJapaneseName(new TagJapaneseName("太陽"))
              .tagEnglishName(new TagEnglishName("sun"))
              .build());
      PhotoModel photoModel4 =
          PhotoModel.builder()
              .accountNo(new AccountNo(1L))
              .photoNo(new PhotoNo(4L))
              .favoriteCount(new FavoriteCount(4))
              .isFavorite(new IsFavorite(true))
              .photoAt(
                  new PhotoAt(OffsetDateTime.of(2001, 4, 1, 0, 0, 0, 0, ZoneOffset.ofHours(0))))
              .imageFilePath(new ImageFilePath("DSC444.jpg"))
              .caption(new Caption("キャプション4"))
              .directionKbn(DirectionEnum.VERTICAL)
              .photoTagModelList(PhotoTagModelList.of(photoTagModelList4))
              .build();
      photoModelList.add(photoModel4);

      List<PhotoTagModel> photoTagModelList5 = new ArrayList<PhotoTagModel>();
      photoTagModelList5.add(
          PhotoTagModel.builder()
              .accountNo(new AccountNo(1L))
              .photoNo(new PhotoNo(5L))
              .tagNo(new TagNo(1L))
              .tagJapaneseName(new TagJapaneseName("海"))
              .tagEnglishName(new TagEnglishName("sea"))
              .build());
      PhotoModel photoModel5 =
          PhotoModel.builder()
              .accountNo(new AccountNo(1L))
              .photoNo(new PhotoNo(5L))
              .favoriteCount(new FavoriteCount(10))
              .isFavorite(new IsFavorite(false))
              .photoAt(
                  new PhotoAt(OffsetDateTime.of(2001, 5, 1, 0, 0, 0, 0, ZoneOffset.ofHours(0))))
              .imageFilePath(new ImageFilePath("DSC444.jpg"))
              .caption(new Caption("キャプション4"))
              .directionKbn(DirectionEnum.HORIZONTAL)
              .photoTagModelList(PhotoTagModelList.of(photoTagModelList5))
              .build();
      photoModelList.add(photoModel5);

      PhotoModel photoModel6 =
          PhotoModel.builder()
              .accountNo(new AccountNo(1L))
              .photoNo(new PhotoNo(6L))
              .favoriteCount(new FavoriteCount(0))
              .isFavorite(new IsFavorite(false))
              .photoAt(
                  new PhotoAt(OffsetDateTime.of(2001, 6, 1, 0, 0, 0, 0, ZoneOffset.ofHours(0))))
              .imageFilePath(new ImageFilePath("DSC666.jpg"))
              .caption(new Caption("キャプション6"))
              .directionKbn(DirectionEnum.VERTICAL)
              .photoTagModelList(PhotoTagModelList.empty())
              .build();
      photoModelList.add(photoModel6);

      return PhotoModelList.of(photoModelList);
    }

    @Test
    @Order(1)
    @DisplayName("正常系：写真が存在しなかった場合")
    void getPhotoList_not_found() throws GalleryException {
      String accountId = "aaaaaaaa";
      List<String> tags = new ArrayList<String>();

      AccountModel account = AccountModel.builder().accountNo(new AccountNo(1L)).build();
      doReturn(account).when(accountRepositoryImpl).getByAccountId(new AccountId(accountId));
      doReturn(5).when(photoConfig).getPhotoCountPerPage();

      ArgumentCaptor<PhotoGetModel> photoGetModelCaptor =
          ArgumentCaptor.forClass(PhotoGetModel.class);
      doReturn(PhotoPageModel.of(PhotoModelList.empty(), true))
          .when(photoDetailRepositoryImpl)
          .getPhotoList(photoGetModelCaptor.capture());

      PhotoListGetModel photoListGetModel =
          PhotoListGetModel.builder()
              .accountNo(new AccountNo(2L))
              .photoAccountId(new AccountId(accountId))
              .directionKbn(DirectionEnum.NONE)
              .isFavoriteOnly(new IsFavoriteOnly(false))
              .tagList(tags)
              .sortBy(SortPhotoEnum.PHOTO_AT)
              .pageNo(1)
              .searchExecuted(true)
              .logInitialView(false)
              .ipAddress(new IpAddress("203.0.113.1"))
              .referer(new Referer(""))
              .build();

      PhotoPageModel actual = photoServiceImpl.getPhotoList(photoListGetModel);
      assertTrue(actual.getPhotoModelList().isEmpty());
      assertTrue(actual.getIsLast());
      verify(accountRepositoryImpl).getByAccountId(new AccountId(accountId));
      verify(photoDetailRepositoryImpl).getPhotoList(any(PhotoGetModel.class));

      PhotoGetModel photoGetModel = photoGetModelCaptor.getValue();
      assertEquals(new AccountNo(2L), photoGetModel.getAccountNo());
      assertEquals(new AccountNo(1L), photoGetModel.getPhotoAccountNo());
      assertEquals(DirectionEnum.NONE, photoGetModel.getDirectionKbn());
      assertFalse(photoGetModel.getIsFavoriteOnly().value());
      assertEquals(tags, photoGetModel.getTagList());
      assertEquals(SortPhotoEnum.PHOTO_AT, photoGetModel.getSortBy());
      assertEquals(6, photoGetModel.getLimit());
      assertEquals(0, photoGetModel.getOffset());

      // pageNo=1かつsearchExecuted=trueのため、絞り込み・並び替えログが記録され、
      // 対象アカウントはphoto_account_no（=1）であること
      ArgumentCaptor<PhotoListFilterLogModel> filterLogCaptor =
          ArgumentCaptor.forClass(PhotoListFilterLogModel.class);
      verify(photoListFilterLogRepositoryImpl)
          .save(
              filterLogCaptor.capture(),
              eq(new AccessLogDedupWindowMinutes(30)),
              eq(new AccessLogMaxRecordsPerWindow(20)));
      assertEquals(new AccountNo(1L), filterLogCaptor.getValue().getPhotoAccountNo());
      assertEquals(DirectionEnum.NONE, filterLogCaptor.getValue().getDirectionKbn());
      // ログイン中の閲覧者のアカウント番号
      assertEquals(new AccountNo(2L), filterLogCaptor.getValue().getAccountNo());
    }

    @Test
    @Order(2)
    @DisplayName("正常系：pageNo=1でもsearchExecutedがfalseの場合、絞り込みログを記録しないこと（ログイン直後の初期表示・写真詳細からの戻り等）")
    void getPhotoList_doesNotRecordFilterLog_whenSearchNotExecuted() throws GalleryException {
      String accountId = "aaaaaaaa";

      AccountModel account = AccountModel.builder().accountNo(new AccountNo(1L)).build();
      doReturn(account).when(accountRepositoryImpl).getByAccountId(new AccountId(accountId));
      doReturn(5).when(photoConfig).getPhotoCountPerPage();
      doReturn(PhotoPageModel.of(PhotoModelList.empty(), true))
          .when(photoDetailRepositoryImpl)
          .getPhotoList(any(PhotoGetModel.class));

      PhotoListGetModel photoListGetModel =
          PhotoListGetModel.builder()
              .accountNo(new AccountNo(2L))
              .photoAccountId(new AccountId(accountId))
              .directionKbn(DirectionEnum.NONE)
              .isFavoriteOnly(new IsFavoriteOnly(false))
              .tagList(new ArrayList<String>())
              .sortBy(SortPhotoEnum.PHOTO_AT)
              .pageNo(1)
              .searchExecuted(false)
              .logInitialView(false)
              .ipAddress(new IpAddress("203.0.113.1"))
              .referer(new Referer(""))
              .build();

      photoServiceImpl.getPhotoList(photoListGetModel);

      verifyNoInteractions(photoListFilterLogRepositoryImpl);
    }

    @Test
    @Order(3)
    @DisplayName(
        "正常系：pageNo=1でsearchExecutedがfalseでも、logInitialViewがtrueかつ自分自身のギャラリーでない場合は絞り込みログを記録すること")
    void getPhotoList_recordsFilterLog_whenLogInitialViewAndNotOwnGallery()
        throws GalleryException {
      String accountId = "aaaaaaaa";

      AccountModel account = AccountModel.builder().accountNo(new AccountNo(1L)).build();
      doReturn(account).when(accountRepositoryImpl).getByAccountId(new AccountId(accountId));
      doReturn(5).when(photoConfig).getPhotoCountPerPage();
      doReturn(PhotoPageModel.of(PhotoModelList.empty(), true))
          .when(photoDetailRepositoryImpl)
          .getPhotoList(any(PhotoGetModel.class));

      PhotoListGetModel photoListGetModel =
          PhotoListGetModel.builder()
              .accountNo(new AccountNo(2L))
              .photoAccountId(new AccountId(accountId))
              .directionKbn(DirectionEnum.NONE)
              .isFavoriteOnly(new IsFavoriteOnly(false))
              .tagList(new ArrayList<String>())
              .sortBy(SortPhotoEnum.PHOTO_AT)
              .pageNo(1)
              .searchExecuted(false)
              .logInitialView(true)
              .ipAddress(new IpAddress("203.0.113.1"))
              .referer(new Referer(""))
              .build();

      photoServiceImpl.getPhotoList(photoListGetModel);

      ArgumentCaptor<PhotoListFilterLogModel> filterLogCaptor =
          ArgumentCaptor.forClass(PhotoListFilterLogModel.class);
      verify(photoListFilterLogRepositoryImpl)
          .save(
              filterLogCaptor.capture(),
              eq(new AccessLogDedupWindowMinutes(30)),
              eq(new AccessLogMaxRecordsPerWindow(20)));
      assertEquals(new AccountNo(1L), filterLogCaptor.getValue().getPhotoAccountNo());
    }

    @Test
    @Order(4)
    @DisplayName(
        "正常系：logInitialViewがtrueでも、閲覧対象が自分自身のギャラリーの場合は絞り込みログを記録しないこと（クライアントの申告を信用せずサーバー側で照合する）")
    void getPhotoList_doesNotRecordFilterLog_whenLogInitialViewAndOwnGallery()
        throws GalleryException {
      String accountId = "aaaaaaaa";

      AccountModel account = AccountModel.builder().accountNo(new AccountNo(1L)).build();
      doReturn(account).when(accountRepositoryImpl).getByAccountId(new AccountId(accountId));
      doReturn(5).when(photoConfig).getPhotoCountPerPage();
      doReturn(PhotoPageModel.of(PhotoModelList.empty(), true))
          .when(photoDetailRepositoryImpl)
          .getPhotoList(any(PhotoGetModel.class));

      PhotoListGetModel photoListGetModel =
          PhotoListGetModel.builder()
              .accountNo(new AccountNo(1L))
              .photoAccountId(new AccountId(accountId))
              .directionKbn(DirectionEnum.NONE)
              .isFavoriteOnly(new IsFavoriteOnly(false))
              .tagList(new ArrayList<String>())
              .sortBy(SortPhotoEnum.PHOTO_AT)
              .pageNo(1)
              .searchExecuted(false)
              .logInitialView(true)
              .ipAddress(new IpAddress("203.0.113.1"))
              .referer(new Referer(""))
              .build();

      photoServiceImpl.getPhotoList(photoListGetModel);

      verifyNoInteractions(photoListFilterLogRepositoryImpl);
    }

    @Test
    @Order(5)
    @DisplayName("正常系：searchExecutedがtrueでも、閲覧対象が自分自身のギャラリーの場合は絞り込みログを記録しないこと")
    void getPhotoList_doesNotRecordFilterLog_whenSearchExecutedAndOwnGallery()
        throws GalleryException {
      String accountId = "aaaaaaaa";

      AccountModel account = AccountModel.builder().accountNo(new AccountNo(1L)).build();
      doReturn(account).when(accountRepositoryImpl).getByAccountId(new AccountId(accountId));
      doReturn(5).when(photoConfig).getPhotoCountPerPage();
      doReturn(PhotoPageModel.of(PhotoModelList.empty(), true))
          .when(photoDetailRepositoryImpl)
          .getPhotoList(any(PhotoGetModel.class));

      PhotoListGetModel photoListGetModel =
          PhotoListGetModel.builder()
              .accountNo(new AccountNo(1L))
              .photoAccountId(new AccountId(accountId))
              .directionKbn(DirectionEnum.NONE)
              .isFavoriteOnly(new IsFavoriteOnly(false))
              .tagList(new ArrayList<String>())
              .sortBy(SortPhotoEnum.PHOTO_AT)
              .pageNo(1)
              .searchExecuted(true)
              .logInitialView(false)
              .ipAddress(new IpAddress("203.0.113.1"))
              .referer(new Referer(""))
              .build();

      photoServiceImpl.getPhotoList(photoListGetModel);

      verifyNoInteractions(photoListFilterLogRepositoryImpl);
    }

    @Test
    @Order(6)
    @DisplayName("正常系：sortByがSEASON以外の場合、フィルタリング・ソート済みのRepositoryの取得結果をそのまま返すこと")
    void getPhotoList_passThrough_when_sortBy_is_not_season() throws GalleryException {
      String accountId = "aaaaaaaa";
      List<String> tags = Arrays.asList("太陽", "海");

      AccountModel account = AccountModel.builder().accountNo(new AccountNo(1L)).build();
      doReturn(account).when(accountRepositoryImpl).getByAccountId(new AccountId(accountId));
      doReturn(5).when(photoConfig).getPhotoCountPerPage();

      PhotoModelList repositoryResult = createPhotoModelList();
      ArgumentCaptor<PhotoGetModel> photoGetModelCaptor =
          ArgumentCaptor.forClass(PhotoGetModel.class);
      doReturn(PhotoPageModel.of(repositoryResult, false))
          .when(photoDetailRepositoryImpl)
          .getPhotoList(photoGetModelCaptor.capture());

      PhotoListGetModel photoListGetModel =
          PhotoListGetModel.builder()
              .accountNo(new AccountNo(2L))
              .photoAccountId(new AccountId(accountId))
              .directionKbn(DirectionEnum.VERTICAL)
              .isFavoriteOnly(new IsFavoriteOnly(true))
              .tagList(tags)
              .sortBy(SortPhotoEnum.FAVORITE)
              .pageNo(1)
              .searchExecuted(false)
              .logInitialView(false)
              .ipAddress(new IpAddress("203.0.113.1"))
              .referer(new Referer(""))
              .build();

      PhotoPageModel actual = photoServiceImpl.getPhotoList(photoListGetModel);
      assertEquals(repositoryResult.toList(), actual.getPhotoModelList().toList());
      assertFalse(actual.getIsLast());

      verify(accountRepositoryImpl).getByAccountId(new AccountId(accountId));
      verify(photoDetailRepositoryImpl).getPhotoList(any(PhotoGetModel.class));

      PhotoGetModel photoGetModel = photoGetModelCaptor.getValue();
      assertEquals(new AccountNo(2L), photoGetModel.getAccountNo());
      assertEquals(new AccountNo(1L), photoGetModel.getPhotoAccountNo());
      assertEquals(DirectionEnum.VERTICAL, photoGetModel.getDirectionKbn());
      assertTrue(photoGetModel.getIsFavoriteOnly().value());
      assertEquals(tags, photoGetModel.getTagList());
      assertEquals(SortPhotoEnum.FAVORITE, photoGetModel.getSortBy());
    }

    @Test
    @Order(7)
    @DisplayName("正常系：sortByがSEASONの場合、季節・時期順に並び替えられること")
    void getPhotoList_sortBy_season() throws GalleryException {
      String accountId = "aaaaaaaa";
      List<String> tags = Arrays.asList("太陽", "海");

      AccountModel account = AccountModel.builder().accountNo(new AccountNo(1L)).build();
      doReturn(account).when(accountRepositoryImpl).getByAccountId(new AccountId(accountId));
      doReturn(5).when(photoConfig).getPhotoCountPerPage();

      // SQL側で絞り込み済みの想定で、季節順とは異なる並びでRepositoryの結果をモックする
      List<PhotoModel> repositoryResultList = new ArrayList<PhotoModel>();
      repositoryResultList.add(
          PhotoModel.builder()
              .accountNo(new AccountNo(1L))
              .photoNo(new PhotoNo(3L))
              .favoriteCount(new FavoriteCount(2))
              .isFavorite(new IsFavorite(false))
              .photoAt(
                  new PhotoAt(OffsetDateTime.of(2002, 3, 1, 0, 0, 0, 0, ZoneOffset.ofHours(0))))
              .imageFilePath(new ImageFilePath("DSC333.jpg"))
              .caption(new Caption("キャプション3"))
              .directionKbn(DirectionEnum.VERTICAL)
              .photoTagModelList(PhotoTagModelList.empty())
              .build());
      repositoryResultList.add(
          PhotoModel.builder()
              .accountNo(new AccountNo(1L))
              .photoNo(new PhotoNo(1L))
              .favoriteCount(new FavoriteCount(1))
              .isFavorite(new IsFavorite(false))
              .photoAt(
                  new PhotoAt(OffsetDateTime.of(2000, 12, 1, 0, 0, 0, 0, ZoneOffset.ofHours(0))))
              .imageFilePath(new ImageFilePath("DSC111.jpg"))
              .caption(new Caption("キャプション1"))
              .directionKbn(DirectionEnum.VERTICAL)
              .photoTagModelList(PhotoTagModelList.empty())
              .build());
      repositoryResultList.add(
          PhotoModel.builder()
              .accountNo(new AccountNo(1L))
              .photoNo(new PhotoNo(2L))
              .favoriteCount(new FavoriteCount(3))
              .isFavorite(new IsFavorite(false))
              .photoAt(
                  new PhotoAt(OffsetDateTime.of(2001, 6, 1, 0, 0, 0, 0, ZoneOffset.ofHours(0))))
              .imageFilePath(new ImageFilePath("DSC222.jpg"))
              .caption(new Caption("キャプション2"))
              .directionKbn(DirectionEnum.VERTICAL)
              .photoTagModelList(PhotoTagModelList.empty())
              .build());

      ArgumentCaptor<PhotoGetModel> photoGetModelCaptor =
          ArgumentCaptor.forClass(PhotoGetModel.class);
      doReturn(PhotoPageModel.of(PhotoModelList.of(repositoryResultList), true))
          .when(photoDetailRepositoryImpl)
          .getPhotoList(photoGetModelCaptor.capture());

      PhotoListGetModel photoListGetModel =
          PhotoListGetModel.builder()
              .accountNo(new AccountNo(2L))
              .photoAccountId(new AccountId(accountId))
              .directionKbn(DirectionEnum.VERTICAL)
              .isFavoriteOnly(new IsFavoriteOnly(false))
              .tagList(tags)
              .sortBy(SortPhotoEnum.SEASON)
              .pageNo(1)
              .searchExecuted(false)
              .logInitialView(false)
              .ipAddress(new IpAddress("203.0.113.1"))
              .referer(new Referer(""))
              .build();

      PhotoPageModel actual = photoServiceImpl.getPhotoList(photoListGetModel);
      assertEquals(3, actual.getPhotoModelList().size());
      assertEquals(1L, actual.getPhotoModelList().get(0).getPhotoNo().value());
      assertEquals(2L, actual.getPhotoModelList().get(1).getPhotoNo().value());
      assertEquals(3L, actual.getPhotoModelList().get(2).getPhotoNo().value());
      assertTrue(actual.getIsLast());

      verify(accountRepositoryImpl).getByAccountId(new AccountId(accountId));
      verify(photoDetailRepositoryImpl).getPhotoList(any(PhotoGetModel.class));

      PhotoGetModel photoGetModel = photoGetModelCaptor.getValue();
      assertEquals(new AccountNo(2L), photoGetModel.getAccountNo());
      assertEquals(new AccountNo(1L), photoGetModel.getPhotoAccountNo());
      assertEquals(SortPhotoEnum.SEASON, photoGetModel.getSortBy());
    }

    @Test
    @Order(8)
    @DisplayName("異常系：指定のアカウントが存在しない場合、PhotoNotFoundExceptionをthrowすること")
    void getPhotoList_accountNotFound() {
      String accountId = "aaaaaaaa";

      doReturn(null).when(accountRepositoryImpl).getByAccountId(new AccountId(accountId));

      PhotoListGetModel photoListGetModel =
          PhotoListGetModel.builder()
              .accountNo(new AccountNo(2L))
              .photoAccountId(new AccountId(accountId))
              .directionKbn(DirectionEnum.NONE)
              .isFavoriteOnly(new IsFavoriteOnly(false))
              .tagList(new ArrayList<String>())
              .sortBy(SortPhotoEnum.PHOTO_AT)
              .pageNo(1)
              .searchExecuted(false)
              .logInitialView(false)
              .ipAddress(new IpAddress("203.0.113.1"))
              .referer(new Referer(""))
              .build();

      assertThrows(
          PhotoNotFoundException.class, () -> photoServiceImpl.getPhotoList(photoListGetModel));
      verify(accountRepositoryImpl).getByAccountId(new AccountId(accountId));
      verify(photoDetailRepositoryImpl, never()).getPhotoList(any(PhotoGetModel.class));
    }

    @Test
    @Order(9)
    @DisplayName("正常系：絞り込み・並び替えログの記録に失敗しても、例外を握りつぶして写真一覧を正常に返すこと")
    void getPhotoList_returnsResult_evenWhenFilterLogRecordingThrows() throws GalleryException {
      String accountId = "aaaaaaaa";

      AccountModel account = AccountModel.builder().accountNo(new AccountNo(1L)).build();
      doReturn(account).when(accountRepositoryImpl).getByAccountId(new AccountId(accountId));
      doReturn(5).when(photoConfig).getPhotoCountPerPage();
      doReturn(PhotoPageModel.of(PhotoModelList.empty(), true))
          .when(photoDetailRepositoryImpl)
          .getPhotoList(any(PhotoGetModel.class));
      doThrow(new RuntimeException("log write failed"))
          .when(photoListFilterLogRepositoryImpl)
          .save(any(PhotoListFilterLogModel.class), any(), any());

      PhotoListGetModel photoListGetModel =
          PhotoListGetModel.builder()
              .accountNo(new AccountNo(2L))
              .photoAccountId(new AccountId(accountId))
              .directionKbn(DirectionEnum.NONE)
              .isFavoriteOnly(new IsFavoriteOnly(false))
              .tagList(new ArrayList<String>())
              .sortBy(SortPhotoEnum.PHOTO_AT)
              .pageNo(1)
              .searchExecuted(true)
              .logInitialView(false)
              .ipAddress(new IpAddress("203.0.113.1"))
              .referer(new Referer(""))
              .build();

      PhotoPageModel actual = photoServiceImpl.getPhotoList(photoListGetModel);

      assertTrue(actual.getPhotoModelList().isEmpty());
      assertTrue(actual.getIsLast());
      verify(photoListFilterLogRepositoryImpl)
          .save(any(PhotoListFilterLogModel.class), any(), any());
    }

    @Test
    @Order(10)
    @DisplayName("正常系：sortByがSEASONの場合、年をまたいでも月日のみで季節・時期順に並び替えられること")
    void getPhotoList_sortBy_season_wrapsAcrossYearBoundary() throws GalleryException {
      String accountId = "aaaaaaaa";

      AccountModel account = AccountModel.builder().accountNo(new AccountNo(1L)).build();
      doReturn(account).when(accountRepositoryImpl).getByAccountId(new AccountId(accountId));
      doReturn(5).when(photoConfig).getPhotoCountPerPage();

      List<PhotoModel> repositoryResultList = new ArrayList<PhotoModel>();
      repositoryResultList.add(
          PhotoModel.builder()
              .accountNo(new AccountNo(1L))
              .photoNo(new PhotoNo(1L))
              .favoriteCount(new FavoriteCount(1))
              .isFavorite(new IsFavorite(false))
              .photoAt(
                  new PhotoAt(OffsetDateTime.of(2002, 1, 1, 0, 0, 0, 0, ZoneOffset.ofHours(0))))
              .imageFilePath(new ImageFilePath("DSC111.jpg"))
              .caption(new Caption("キャプション1"))
              .directionKbn(DirectionEnum.VERTICAL)
              .photoTagModelList(PhotoTagModelList.empty())
              .build());
      repositoryResultList.add(
          PhotoModel.builder()
              .accountNo(new AccountNo(1L))
              .photoNo(new PhotoNo(2L))
              .favoriteCount(new FavoriteCount(3))
              .isFavorite(new IsFavorite(false))
              .photoAt(
                  new PhotoAt(OffsetDateTime.of(2002, 2, 1, 0, 0, 0, 0, ZoneOffset.ofHours(0))))
              .imageFilePath(new ImageFilePath("DSC222.jpg"))
              .caption(new Caption("キャプション2"))
              .directionKbn(DirectionEnum.VERTICAL)
              .photoTagModelList(PhotoTagModelList.empty())
              .build());
      repositoryResultList.add(
          PhotoModel.builder()
              .accountNo(new AccountNo(1L))
              .photoNo(new PhotoNo(3L))
              .favoriteCount(new FavoriteCount(2))
              .isFavorite(new IsFavorite(false))
              .photoAt(
                  new PhotoAt(OffsetDateTime.of(2002, 3, 1, 0, 0, 0, 0, ZoneOffset.ofHours(0))))
              .imageFilePath(new ImageFilePath("DSC333.jpg"))
              .caption(new Caption("キャプション3"))
              .directionKbn(DirectionEnum.VERTICAL)
              .photoTagModelList(PhotoTagModelList.empty())
              .build());
      repositoryResultList.add(
          PhotoModel.builder()
              .accountNo(new AccountNo(1L))
              .photoNo(new PhotoNo(4L))
              .favoriteCount(new FavoriteCount(2))
              .isFavorite(new IsFavorite(false))
              .photoAt(
                  new PhotoAt(OffsetDateTime.of(2001, 3, 31, 0, 0, 0, 0, ZoneOffset.ofHours(0))))
              .imageFilePath(new ImageFilePath("DSC444.jpg"))
              .caption(new Caption("キャプション4"))
              .directionKbn(DirectionEnum.VERTICAL)
              .photoTagModelList(PhotoTagModelList.empty())
              .build());
      repositoryResultList.add(
          PhotoModel.builder()
              .accountNo(new AccountNo(1L))
              .photoNo(new PhotoNo(5L))
              .favoriteCount(new FavoriteCount(3))
              .isFavorite(new IsFavorite(false))
              .photoAt(
                  new PhotoAt(OffsetDateTime.of(2003, 3, 31, 0, 0, 0, 0, ZoneOffset.ofHours(0))))
              .imageFilePath(new ImageFilePath("DSC555.jpg"))
              .caption(new Caption("キャプション5"))
              .directionKbn(DirectionEnum.VERTICAL)
              .photoTagModelList(PhotoTagModelList.empty())
              .build());
      doReturn(PhotoPageModel.of(PhotoModelList.of(repositoryResultList), true))
          .when(photoDetailRepositoryImpl)
          .getPhotoList(any(PhotoGetModel.class));

      PhotoListGetModel photoListGetModel =
          PhotoListGetModel.builder()
              .accountNo(new AccountNo(2L))
              .photoAccountId(new AccountId(accountId))
              .directionKbn(DirectionEnum.NONE)
              .isFavoriteOnly(new IsFavoriteOnly(false))
              .tagList(new ArrayList<String>())
              .sortBy(SortPhotoEnum.SEASON)
              .pageNo(1)
              .searchExecuted(false)
              .logInitialView(false)
              .ipAddress(new IpAddress("203.0.113.1"))
              .referer(new Referer(""))
              .build();

      PhotoPageModel actual = photoServiceImpl.getPhotoList(photoListGetModel);

      List<PhotoModel> actualData = actual.getPhotoModelList().toList();
      assertEquals(4L, actualData.get(0).getPhotoNo().value());
      assertEquals(5L, actualData.get(1).getPhotoNo().value());
      assertEquals(3L, actualData.get(2).getPhotoNo().value());
      assertEquals(2L, actualData.get(3).getPhotoNo().value());
      assertEquals(1L, actualData.get(4).getPhotoNo().value());
    }
  }

  @Nested
  @Order(2)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class getPhotoDetail {
    @Test
    @Order(1)
    @DisplayName("正常系")
    void getPhotoDetail_success() throws GalleryException {
      String accountId = "aaaaaaaa";

      AccountModel account = AccountModel.builder().accountNo(new AccountNo(1L)).build();
      doReturn(account).when(accountRepositoryImpl).getByAccountId(new AccountId(accountId));

      PhotoDetailModel actual =
          PhotoDetailModel.builder()
              .accountNo(new AccountNo(1L))
              .imageFilePath(new ImageFilePath("https://www.xxx.com/DSC111.jpg"))
              .build();
      PhotoDetailSearchModel photoDetailSearchModel =
          PhotoDetailSearchModel.builder()
              .accountNo(new AccountNo(2L))
              .photoAccountNo(new AccountNo(1L))
              .photoNo(new PhotoNo(1L))
              .build();

      doReturn(actual).when(photoDetailRepositoryImpl).getPhotoDetail(photoDetailSearchModel);

      PhotoDetailGetModel photoDetailGetModel =
          PhotoDetailGetModel.builder()
              .accountNo(new AccountNo(2L))
              .photoAccountId(new AccountId(accountId))
              .photoNo(new PhotoNo(1L))
              .ipAddress(new IpAddress("203.0.113.1"))
              .referer(new Referer(""))
              .build();

      assertEquals(actual, photoServiceImpl.getPhotoDetail(photoDetailGetModel));
      verify(accountRepositoryImpl).getByAccountId(new AccountId(accountId));

      // 写真の存在確認後は、閲覧ログが記録され、対象アカウントはphoto_account_no（=1）であること
      ArgumentCaptor<PhotoViewLogModel> viewLogCaptor =
          ArgumentCaptor.forClass(PhotoViewLogModel.class);
      verify(photoViewLogRepositoryImpl)
          .save(viewLogCaptor.capture(), eq(new AccessLogDedupWindowMinutes(30)));
      assertEquals(new AccountNo(1L), viewLogCaptor.getValue().getPhotoAccountNo());
      assertEquals(new PhotoNo(1L), viewLogCaptor.getValue().getPhotoNo());
      // ログイン中の閲覧者のアカウント番号
      assertEquals(new AccountNo(2L), viewLogCaptor.getValue().getAccountNo());
    }

    @Test
    @Order(2)
    @DisplayName("異常系：PhotoNotFoundExceptionをthrowする")
    void getPhotoDetail_PhotoNotFoundException() throws GalleryException {
      String accountId = "aaaaaaaa";

      AccountModel account = AccountModel.builder().accountNo(new AccountNo(1L)).build();
      doReturn(account).when(accountRepositoryImpl).getByAccountId(new AccountId(accountId));

      doThrow(PhotoNotFoundException.class)
          .when(photoDetailRepositoryImpl)
          .getPhotoDetail(any(PhotoDetailSearchModel.class));

      PhotoDetailGetModel photoDetailGetModel =
          PhotoDetailGetModel.builder()
              .accountNo(new AccountNo(2L))
              .photoAccountId(new AccountId(accountId))
              .photoNo(new PhotoNo(1L))
              .ipAddress(new IpAddress("203.0.113.1"))
              .referer(new Referer(""))
              .build();

      assertThrows(
          PhotoNotFoundException.class, () -> photoServiceImpl.getPhotoDetail(photoDetailGetModel));
      verify(photoDetailRepositoryImpl).getPhotoDetail(any(PhotoDetailSearchModel.class));
    }

    @Test
    @Order(3)
    @DisplayName("異常系：指定のアカウントが存在しない場合、PhotoNotFoundExceptionをthrowすること")
    void getPhotoDetail_accountNotFound() throws GalleryException {
      String accountId = "aaaaaaaa";

      doReturn(null).when(accountRepositoryImpl).getByAccountId(new AccountId(accountId));

      PhotoDetailGetModel photoDetailGetModel =
          PhotoDetailGetModel.builder()
              .accountNo(new AccountNo(2L))
              .photoAccountId(new AccountId(accountId))
              .photoNo(new PhotoNo(1L))
              .ipAddress(new IpAddress("203.0.113.1"))
              .referer(new Referer(""))
              .build();

      assertThrows(
          PhotoNotFoundException.class, () -> photoServiceImpl.getPhotoDetail(photoDetailGetModel));
      verify(accountRepositoryImpl).getByAccountId(new AccountId(accountId));
      verify(photoDetailRepositoryImpl, never()).getPhotoDetail(any(PhotoDetailSearchModel.class));
    }

    /**
     * 位置情報を持つ写真詳細モデルを組み立てる
     *
     * @param ownerAccountNo 写真所有者のアカウント番号
     * @param isLocationPublic 位置情報公開フラグ
     * @return {@link PhotoDetailModel}
     */
    private PhotoDetailModel photoWithLocation(long ownerAccountNo, boolean isLocationPublic) {
      return PhotoDetailModel.builder()
          .accountNo(new AccountNo(ownerAccountNo))
          .photoNo(new PhotoNo(1L))
          .imageFilePath(new ImageFilePath("https://www.xxx.com/DSC111.jpg"))
          .locationNo(new LocationNo(9L))
          .geoLocation(
              new GeoLocation(
                  new Address("東京都渋谷区"),
                  new Latitude(BigDecimal.valueOf(35.6812)),
                  new Longitude(BigDecimal.valueOf(139.7671))))
          .displayName(new LocationDisplayName("渋谷"))
          .isLocationPublic(new IsLocationPublic(isLocationPublic))
          .build();
    }

    private void stubDetail(long ownerAccountNo, PhotoDetailModel model) throws GalleryException {
      doReturn(AccountModel.builder().accountNo(new AccountNo(ownerAccountNo)).build())
          .when(accountRepositoryImpl)
          .getByAccountId(new AccountId("aaaaaaaa"));
      doReturn(model)
          .when(photoDetailRepositoryImpl)
          .getPhotoDetail(any(PhotoDetailSearchModel.class));
    }

    @Test
    @Order(4)
    @DisplayName("正常系：位置情報が非公開で閲覧者が本人でない場合、撮影場所と公開フラグを返さないこと")
    void getPhotoDetail_hidesLocation_whenPrivateAndNotOwner() throws GalleryException {
      PhotoDetailModel model = photoWithLocation(1L, false);
      stubDetail(1L, model);

      PhotoDetailModel actual =
          photoServiceImpl.getPhotoDetail(
              PhotoDetailGetModel.builder()
                  .accountNo(new AccountNo(2L))
                  .photoAccountId(new AccountId("aaaaaaaa"))
                  .photoNo(new PhotoNo(1L))
                  .ipAddress(new IpAddress("203.0.113.1"))
                  .referer(new Referer(""))
                  .build());

      assertNull(actual.getLocationNo());
      assertNull(actual.getDisplayName());
      assertNull(actual.getGeoLocation().address());
      assertNull(actual.getGeoLocation().latitude());
      assertNull(actual.getGeoLocation().longitude());
      // 公開フラグ自体も返さない（「撮影場所が隠された写真」であること自体を知らせないため）
      assertNull(actual.getIsLocationPublic());
    }

    @Test
    @Order(5)
    @DisplayName("正常系：位置情報が非公開でも閲覧者が本人なら撮影場所を返し、かつ閲覧ログは記録しないこと（自分自身の写真のため）")
    void getPhotoDetail_keepsLocation_whenPrivateAndOwner() throws GalleryException {
      PhotoDetailModel model = photoWithLocation(1L, false);
      stubDetail(1L, model);

      PhotoDetailModel actual =
          photoServiceImpl.getPhotoDetail(
              PhotoDetailGetModel.builder()
                  .accountNo(new AccountNo(1L))
                  .photoAccountId(new AccountId("aaaaaaaa"))
                  .photoNo(new PhotoNo(1L))
                  .ipAddress(new IpAddress("203.0.113.1"))
                  .referer(new Referer(""))
                  .build());

      assertEquals(9L, actual.getLocationNo().value());
      assertEquals("東京都渋谷区", actual.getGeoLocation().address().value());
      // 所有者には編集画面での現在値表示のために公開フラグを返す
      assertFalse(actual.getIsLocationPublic().value());
      verifyNoInteractions(photoViewLogRepositoryImpl);
    }

    @Test
    @Order(6)
    @DisplayName("正常系：位置情報が公開なら閲覧者が本人でなくても撮影場所を返すこと")
    void getPhotoDetail_keepsLocation_whenPublic() throws GalleryException {
      PhotoDetailModel model = photoWithLocation(1L, true);
      stubDetail(1L, model);

      PhotoDetailModel actual =
          photoServiceImpl.getPhotoDetail(
              PhotoDetailGetModel.builder()
                  .accountNo(new AccountNo(2L))
                  .photoAccountId(new AccountId("aaaaaaaa"))
                  .photoNo(new PhotoNo(1L))
                  .ipAddress(new IpAddress("203.0.113.1"))
                  .referer(new Referer(""))
                  .build());

      assertEquals("東京都渋谷区", actual.getGeoLocation().address().value());
      // 公開設定の写真は、他人にも公開フラグを返す
      assertTrue(actual.getIsLocationPublic().value());
    }

    @Test
    @Order(7)
    @DisplayName("正常系：未認証（閲覧者アカウント番号なし）で非公開なら撮影場所を返さないこと")
    void getPhotoDetail_hidesLocation_whenAnonymousAndPrivate() throws GalleryException {
      PhotoDetailModel model = photoWithLocation(1L, false);
      stubDetail(1L, model);

      PhotoDetailModel actual =
          photoServiceImpl.getPhotoDetail(
              PhotoDetailGetModel.builder()
                  .photoAccountId(new AccountId("aaaaaaaa"))
                  .photoNo(new PhotoNo(1L))
                  .ipAddress(new IpAddress("203.0.113.1"))
                  .referer(new Referer(""))
                  .build());

      assertNull(actual.getLocationNo());
      assertNull(actual.getGeoLocation().address());

      // 未ログイン（accountNoがnull）でも閲覧ログは記録され、閲覧者のアカウント番号はnullのまま
      // 渡されること（永続化時の0変換はEntity層で行う）
      ArgumentCaptor<PhotoViewLogModel> viewLogCaptor =
          ArgumentCaptor.forClass(PhotoViewLogModel.class);
      verify(photoViewLogRepositoryImpl)
          .save(viewLogCaptor.capture(), eq(new AccessLogDedupWindowMinutes(30)));
      assertNull(viewLogCaptor.getValue().getAccountNo());
    }

    @Test
    @Order(8)
    @DisplayName("正常系：閲覧ログの記録に失敗しても、例外を握りつぶして写真詳細を正常に返すこと")
    void getPhotoDetail_returnsResult_evenWhenViewLogRecordingThrows() throws GalleryException {
      String accountId = "aaaaaaaa";

      AccountModel account = AccountModel.builder().accountNo(new AccountNo(1L)).build();
      doReturn(account).when(accountRepositoryImpl).getByAccountId(new AccountId(accountId));

      PhotoDetailModel expected =
          PhotoDetailModel.builder()
              .accountNo(new AccountNo(1L))
              .imageFilePath(new ImageFilePath("https://www.xxx.com/DSC111.jpg"))
              .build();
      doReturn(expected)
          .when(photoDetailRepositoryImpl)
          .getPhotoDetail(any(PhotoDetailSearchModel.class));
      doThrow(new RuntimeException("log write failed"))
          .when(photoViewLogRepositoryImpl)
          .save(any(PhotoViewLogModel.class), any());

      PhotoDetailGetModel photoDetailGetModel =
          PhotoDetailGetModel.builder()
              .accountNo(new AccountNo(2L))
              .photoAccountId(new AccountId(accountId))
              .photoNo(new PhotoNo(1L))
              .ipAddress(new IpAddress("203.0.113.1"))
              .referer(new Referer(""))
              .build();

      assertEquals(expected, photoServiceImpl.getPhotoDetail(photoDetailGetModel));
      verify(photoViewLogRepositoryImpl).save(any(PhotoViewLogModel.class), any());
    }
  }

  @Nested
  @Order(3)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class savePhotos {
    PhotoDetailModel createNewPhotoWithTag() {
      List<PhotoTagModel> photoTagModelList = new ArrayList<PhotoTagModel>();
      photoTagModelList.add(
          PhotoTagModel.builder()
              .accountNo(new AccountNo(1L))
              .photoNo(new PhotoNo(5L))
              .tagNo(new TagNo(1L))
              .tagJapaneseName(new TagJapaneseName("太陽"))
              .tagEnglishName(new TagEnglishName("sun"))
              .build());
      photoTagModelList.add(
          PhotoTagModel.builder()
              .accountNo(new AccountNo(1L))
              .photoNo(new PhotoNo(5L))
              .tagNo(new TagNo(2L))
              .tagJapaneseName(new TagJapaneseName("海"))
              .tagEnglishName(new TagEnglishName("sea"))
              .build());
      MultipartFile multipartFile =
          new MockMultipartFile(
              "file", "DSC111.jpg", "multipart/form-data", "sample image".getBytes());
      return PhotoDetailModel.builder()
          .accountNo(new AccountNo(1L))
          .photoAt(new PhotoAt(OffsetDateTime.of(2000, 12, 1, 0, 0, 0, 0, ZoneOffset.ofHours(0))))
          .imageFile(new ImageFile(multipartFile))
          .imageFilePath(new ImageFilePath(""))
          .photoJapaneseTitle(new PhotoJapaneseTitle("タイトル1"))
          .photoEnglishTitle(new PhotoEnglishTitle("title1"))
          .caption(new Caption("キャプション1"))
          .exifData(
              new ExifData(
                  new FocalLength(24),
                  new FValue(BigDecimal.valueOf(2.8)),
                  new ShutterSpeed(BigDecimal.valueOf(0.01)),
                  new Iso(100)))
          .photoTagModelList(PhotoTagModelList.of(photoTagModelList))
          .build();
    }

    PhotoDetailModel createNewPhoto() {
      MultipartFile multipartFile =
          new MockMultipartFile(
              "file", "DSC222.jpg", "multipart/form-data", "sample image".getBytes());
      return PhotoDetailModel.builder()
          .accountNo(new AccountNo(1L))
          .imageFile(new ImageFile(multipartFile))
          .imageFilePath(new ImageFilePath(""))
          .build();
    }

    PhotoDetailModel createNewPhotoWithFilename(String originalFilename) {
      MultipartFile multipartFile =
          new MockMultipartFile(
              "file", originalFilename, "multipart/form-data", "sample image".getBytes());
      return PhotoDetailModel.builder()
          .accountNo(new AccountNo(1L))
          .imageFile(new ImageFile(multipartFile))
          .imageFilePath(new ImageFilePath(""))
          .build();
    }

    PhotoDetailModel createUpdatePhotoWithTag() {
      List<PhotoTagModel> photoTagModelList = new ArrayList<PhotoTagModel>();
      photoTagModelList.add(
          PhotoTagModel.builder()
              .accountNo(new AccountNo(1L))
              .photoNo(new PhotoNo(2L))
              .tagNo(new TagNo(1L))
              .tagJapaneseName(new TagJapaneseName("太陽"))
              .tagEnglishName(new TagEnglishName("sun"))
              .build());
      photoTagModelList.add(
          PhotoTagModel.builder()
              .accountNo(new AccountNo(1L))
              .photoNo(new PhotoNo(2L))
              .tagNo(new TagNo(2L))
              .tagJapaneseName(new TagJapaneseName("海"))
              .tagEnglishName(new TagEnglishName("sea"))
              .build());
      MultipartFile multipartFile =
          new MockMultipartFile(
              "file", "DSC222.jpg", "multipart/form-data", "sample image".getBytes());
      return PhotoDetailModel.builder()
          .accountNo(new AccountNo(1L))
          .photoNo(new PhotoNo(2L))
          .photoAt(new PhotoAt(OffsetDateTime.of(2000, 12, 1, 0, 0, 0, 0, ZoneOffset.ofHours(0))))
          .imageFile(new ImageFile(multipartFile))
          .imageFilePath(new ImageFilePath("https://localhost:8080/image/DSC222.jpg"))
          .photoJapaneseTitle(new PhotoJapaneseTitle("タイトル2"))
          .photoEnglishTitle(new PhotoEnglishTitle("title2"))
          .caption(new Caption("キャプション2"))
          .exifData(
              new ExifData(
                  new FocalLength(24),
                  new FValue(BigDecimal.valueOf(2.8)),
                  new ShutterSpeed(BigDecimal.valueOf(0.01)),
                  new Iso(100)))
          .photoTagModelList(PhotoTagModelList.of(photoTagModelList))
          .build();
    }

    PhotoDetailModel createUpdatePhoto() {
      MultipartFile multipartFile =
          new MockMultipartFile(
              "file", "DSC333.jpg", "multipart/form-data", "sample image".getBytes());
      return PhotoDetailModel.builder()
          .accountNo(new AccountNo(1L))
          .photoNo(new PhotoNo(3L))
          .photoAt(new PhotoAt(OffsetDateTime.of(2000, 12, 1, 0, 0, 0, 0, ZoneOffset.ofHours(0))))
          .imageFile(new ImageFile(multipartFile))
          .imageFilePath(new ImageFilePath("https://localhost:8080/image/DSC333.jpg"))
          .photoJapaneseTitle(new PhotoJapaneseTitle("タイトル3"))
          .photoEnglishTitle(new PhotoEnglishTitle("title3"))
          .caption(new Caption("キャプション3"))
          .exifData(
              new ExifData(
                  new FocalLength(24),
                  new FValue(BigDecimal.valueOf(2.8)),
                  new ShutterSpeed(BigDecimal.valueOf(0.01)),
                  new Iso(100)))
          .build();
    }

    /**
     * 写真を使用しているポートフォリオの詳細情報を生成する
     *
     * @param portfolioNo ポートフォリオ番号
     * @param templateKbn テンプレート区分
     * @param statusKbn 公開状態区分
     * @param photoNos 表示順に並べた写真番号
     * @return {@link PortfolioDetailModel}
     */
    private PortfolioDetailModel portfolioUsingPhotos(
        Long portfolioNo,
        PortfolioTemplateEnum templateKbn,
        PortfolioStatusEnum statusKbn,
        Long... photoNos) {
      List<PortfolioPhotoModel> photos = new ArrayList<>();
      for (int i = 0; i < photoNos.length; i++) {
        photos.add(
            PortfolioPhotoModel.builder()
                .accountNo(new AccountNo(1L))
                .portfolioNo(new PortfolioNo(portfolioNo))
                .photoNo(new PhotoNo(photoNos[i]))
                .displayOrder(new DisplayOrder(i + 1))
                .photoSettings(TemplateSettings.empty())
                .build());
      }
      return PortfolioDetailModel.builder()
          .accountNo(new AccountNo(1L))
          .portfolioNo(new PortfolioNo(portfolioNo))
          .theme(new PortfolioTheme("テーマ" + portfolioNo))
          .description(new PortfolioDescription(""))
          .templateKbn(templateKbn)
          .templateSettings(TemplateSettings.empty())
          .statusKbn(statusKbn)
          .portfolioPhotoModelList(PortfolioPhotoModelList.of(photos))
          .portfolioTagModelList(PortfolioTagModelList.empty())
          .build();
    }

    @Test
    @Order(30)
    @DisplayName("正常系：更新した写真を使用している公開中の地図型のポートフォリオのうち、地図に表示できる写真がなくなったものだけを下書きに戻して返すこと")
    void savePhotos_updatePhoto_revertsUnmappableMapPortfolio() throws GalleryException {
      doReturn(new PhotoNo(5L)).when(photoMstRepositoryImpl).getNewPhotoNo(new AccountNo(1L));
      doReturn(
              PhotoDetailModel.builder()
                  .accountNo(new AccountNo(1L))
                  .imageFilePath(new ImageFilePath("1/3-abc.jpg"))
                  .build())
          .when(photoDetailRepositoryImpl)
          .getPhotoDetail(any(PhotoDetailSearchModel.class));
      doReturn(
              PortfolioDetailModelList.of(
                  List.of(
                      // 地図に表示できる写真がなくなる → 下書きに戻す
                      portfolioUsingPhotos(
                          1L, PortfolioTemplateEnum.MAP, PortfolioStatusEnum.PUBLISHED, 3L, 4L),
                      // 地図に表示できる写真が残る → 公開のまま
                      portfolioUsingPhotos(
                          2L, PortfolioTemplateEnum.MAP, PortfolioStatusEnum.PUBLISHED, 3L, 5L),
                      // 下書き → 対象外
                      portfolioUsingPhotos(
                          3L, PortfolioTemplateEnum.MAP, PortfolioStatusEnum.DRAFT, 3L),
                      // 地図型以外 → 対象外
                      portfolioUsingPhotos(
                          4L, PortfolioTemplateEnum.FEATURE, PortfolioStatusEnum.PUBLISHED, 3L))))
          .when(portfolioMstRepositoryImpl)
          .getPortfolioDetailListByPhoto(new AccountNo(1L), new PhotoNo(3L));
      doReturn(true)
          .when(portfolioTemplateSettingsPolicy)
          .requiresMappablePhotoCount(PortfolioTemplateEnum.MAP);
      doReturn(false)
          .when(portfolioTemplateSettingsPolicy)
          .requiresMappablePhotoCount(PortfolioTemplateEnum.FEATURE);
      doReturn(0)
          .when(portfolioMstRepositoryImpl)
          .countMappablePhotos(
              new AccountNo(1L), PhotoNoList.of(List.of(new PhotoNo(3L), new PhotoNo(4L))));
      doReturn(1)
          .when(portfolioMstRepositoryImpl)
          .countMappablePhotos(
              new AccountNo(1L), PhotoNoList.of(List.of(new PhotoNo(3L), new PhotoNo(5L))));
      doReturn(false)
          .when(portfolioTemplateSettingsPolicy)
          .isPublishableMappablePhotoCount(PortfolioTemplateEnum.MAP, new MappablePhotoCount(0));
      doReturn(true)
          .when(portfolioTemplateSettingsPolicy)
          .isPublishableMappablePhotoCount(PortfolioTemplateEnum.MAP, new MappablePhotoCount(1));

      PhotoSaveResultModel actual =
          photoServiceImpl.savePhotos(PhotoDetailModelList.of(List.of(createUpdatePhoto())));

      ArgumentCaptor<Portfolio> portfolioCaptor = ArgumentCaptor.forClass(Portfolio.class);
      verify(portfolioAggregateRepositoryImpl).updateStatus(portfolioCaptor.capture());
      assertEquals(new PortfolioNo(1L), portfolioCaptor.getValue().getPortfolioNo());
      assertEquals(
          PortfolioStatusEnum.DRAFT, portfolioCaptor.getValue().getDetail().getStatusKbn());
      // 写真の構成は変えず、状態だけを下書きに戻す
      verify(portfolioAggregateRepositoryImpl, never()).update(any(Portfolio.class));
      verify(portfolioMstRepositoryImpl, times(2))
          .countMappablePhotos(any(AccountNo.class), any(PhotoNoList.class));

      PortfolioModelList reverted = actual.getRevertedPortfolioList();
      assertEquals(1, reverted.size());
      assertEquals(new PortfolioNo(1L), reverted.get(0).getPortfolioNo());
      assertEquals(new PortfolioTheme("テーマ1"), reverted.get(0).getTheme());
      assertEquals(PortfolioTemplateEnum.MAP, reverted.get(0).getTemplateKbn());
      assertEquals(PortfolioStatusEnum.DRAFT, reverted.get(0).getStatusKbn());
      assertEquals(new PhotoCount(2), reverted.get(0).getPhotoCount());
    }

    @Test
    @Order(1)
    @DisplayName("正常系：photoDetailModelListがnullの場合、終了")
    void savePhotos_photoDetailModelList_is_null() throws GalleryException {
      PhotoSaveResultModel actual = photoServiceImpl.savePhotos(null);
      assertNull(actual);
      verify(accountRepositoryImpl, never()).lockForUpdate(any(AccountNo.class));
      verify(photoMstRepositoryImpl, never()).getNewPhotoNo(any(AccountNo.class));
      verify(photoAggregateRepositoryImpl, never()).regist(any(Photo.class));
      verify(photoAggregateRepositoryImpl, never()).update(any(Photo.class));
      verify(applicationEventPublisher, never()).publishEvent(any());
    }

    @Test
    @Order(2)
    @DisplayName("正常系：photoDetailModelListがemptyの場合、終了")
    void savePhotos_photoDetailModelList_is_empty() throws GalleryException {
      List<PhotoDetailModel> photoDetailModelList = new ArrayList<PhotoDetailModel>();
      PhotoSaveResultModel actual =
          photoServiceImpl.savePhotos(PhotoDetailModelList.of(photoDetailModelList));
      assertNull(actual);
      verify(accountRepositoryImpl, never()).lockForUpdate(any(AccountNo.class));
      verify(photoMstRepositoryImpl, never()).getNewPhotoNo(any(AccountNo.class));
      verify(photoAggregateRepositoryImpl, never()).regist(any(Photo.class));
      verify(photoAggregateRepositoryImpl, never()).update(any(Photo.class));
      verify(applicationEventPublisher, never()).publishEvent(any());
    }

    @Test
    @Order(3)
    @DisplayName("正常系：新規登録のみ")
    void savePhotos_newPhoto() throws GalleryException {
      String accountId = "aaaaaaaa";
      String filePath = "";
      List<PhotoDetailModel> photoDetailModelList = new ArrayList<PhotoDetailModel>();

      doReturn(new PhotoNo(5L)).when(photoMstRepositoryImpl).getNewPhotoNo(new AccountNo(1L));
      doReturn(
              AccountModel.builder()
                  .accountNo(new AccountNo(1L))
                  .authorityKbn(AuthorityEnum.NORMAL)
                  .build())
          .when(accountRepositoryImpl)
          .getByAccountNo(new AccountNo(1L));
      doReturn(0).when(photoMstRepositoryImpl).count(new AccountNo(1L));
      doReturn(true).when(imageFileValidationPolicy).isAllowedContentType(any(ImageFile.class));
      doReturn(true).when(imageFileValidationPolicy).isValidSignature(any(ImageFile.class));
      doReturn(false)
          .when(imageFileValidationPolicy)
          .isSizeExceeded(any(ImageFile.class), any(MaxFileSizeMb.class));
      doReturn(true).when(photoFileExtensionPolicy).isAllowedExtension(any(ImageFile.class));

      ArgumentCaptor<Photo> photoCaptor = ArgumentCaptor.forClass(Photo.class);
      doNothing().when(photoAggregateRepositoryImpl).regist(photoCaptor.capture());

      ArgumentCaptor<FileModel> fileModelCaptor = ArgumentCaptor.forClass(FileModel.class);
      doNothing().when(fileRepositoryImpl).save(fileModelCaptor.capture());

      // 新規登録1枚目
      PhotoDetailModel photoDetailModel1 = createNewPhotoWithTag();
      photoDetailModelList.add(photoDetailModel1);

      // 新規登録2枚目
      PhotoDetailModel photoDetailModel2 = createNewPhoto();
      photoDetailModelList.add(photoDetailModel2);

      PhotoSaveResultModel actual =
          photoServiceImpl.savePhotos(PhotoDetailModelList.of(photoDetailModelList));
      // 新規登録の写真はどのポートフォリオにも使われていないため、ポートフォリオを調べない
      assertTrue(actual.getRevertedPortfolioList().isEmpty());
      verify(portfolioMstRepositoryImpl, never())
          .getPortfolioDetailListByPhoto(any(AccountNo.class), any(PhotoNo.class));

      assertEquals(new PhotoNo(5L), actual.getPhotoNo());
      assertOpaqueObjectKey(actual.getImageFilePath(), 1L, 6L, "jpg");
      verify(accountRepositoryImpl).lockForUpdate(new AccountNo(1L));
      verify(photoAggregateRepositoryImpl, times(2)).regist(any(Photo.class));
      verify(photoAggregateRepositoryImpl, never()).update(any(Photo.class));
      verify(fileRepositoryImpl, times(2)).save(any(FileModel.class));

      List<FileModel> fileModelCaptureList = fileModelCaptor.getAllValues();
      assertOpaqueObjectKey(fileModelCaptureList.get(0).getFilePath(), 1L, 5L, "jpg");
      assertEquals(photoDetailModel1.getImageFile(), fileModelCaptureList.get(0).getImageFile());
      assertOpaqueObjectKey(fileModelCaptureList.get(1).getFilePath(), 1L, 6L, "jpg");
      assertEquals(photoDetailModel2.getImageFile(), fileModelCaptureList.get(1).getImageFile());

      List<Photo> photoCaptureList = photoCaptor.getAllValues();
      assertEquals(new AccountNo(1L), photoCaptureList.get(0).getAccountNo());
      assertEquals(new PhotoNo(5L), photoCaptureList.get(0).getPhotoNo());
      assertOpaqueObjectKey(photoCaptureList.get(0).getImageFilePath(), 1L, 5L, "jpg");
      assertEquals(2, photoCaptureList.get(0).getPhotoTagModelList().size());
      assertEquals(
          new AccountNo(1L), photoCaptureList.get(0).getPhotoTagModelList().get(0).getAccountNo());
      assertEquals(
          new PhotoNo(5L), photoCaptureList.get(0).getPhotoTagModelList().get(0).getPhotoNo());
      assertEquals(1L, photoCaptureList.get(0).getPhotoTagModelList().get(0).getTagNo().value());
      assertEquals(
          "太陽", photoCaptureList.get(0).getPhotoTagModelList().get(0).getTagJapaneseName().value());
      assertEquals(
          "sun", photoCaptureList.get(0).getPhotoTagModelList().get(0).getTagEnglishName().value());
      assertEquals(
          new PhotoNo(5L), photoCaptureList.get(0).getPhotoTagModelList().get(1).getPhotoNo());
      assertEquals(2L, photoCaptureList.get(0).getPhotoTagModelList().get(1).getTagNo().value());
      assertEquals(
          "海", photoCaptureList.get(0).getPhotoTagModelList().get(1).getTagJapaneseName().value());
      assertEquals(
          "sea", photoCaptureList.get(0).getPhotoTagModelList().get(1).getTagEnglishName().value());

      assertEquals(new AccountNo(1L), photoCaptureList.get(1).getAccountNo());
      assertEquals(new PhotoNo(6L), photoCaptureList.get(1).getPhotoNo());
      assertOpaqueObjectKey(photoCaptureList.get(1).getImageFilePath(), 1L, 6L, "jpg");

      ArgumentCaptor<PhotoRegisteredEvent> photoRegisteredEventCaptor =
          ArgumentCaptor.forClass(PhotoRegisteredEvent.class);
      verify(applicationEventPublisher, times(2))
          .publishEvent(photoRegisteredEventCaptor.capture());
      List<PhotoRegisteredEvent> photoRegisteredEventCaptureList =
          photoRegisteredEventCaptor.getAllValues();
      assertEquals(new AccountNo(1L), photoRegisteredEventCaptureList.get(0).accountNo());
      assertEquals(new PhotoNo(5L), photoRegisteredEventCaptureList.get(0).photoNo());
      assertEquals(new AccountNo(1L), photoRegisteredEventCaptureList.get(1).accountNo());
      assertEquals(new PhotoNo(6L), photoRegisteredEventCaptureList.get(1).photoNo());
    }

    @Test
    @Order(4)
    @DisplayName("正常系：更新のみ")
    void savePhotos_updatePhoto() throws GalleryException {
      String accountId = "aaaaaaaa";
      String filePath = "";
      List<PhotoDetailModel> photoDetailModelList = new ArrayList<PhotoDetailModel>();

      doReturn(new PhotoNo(5L)).when(photoMstRepositoryImpl).getNewPhotoNo(new AccountNo(1L));
      doReturn(
              PhotoDetailModel.builder()
                  .accountNo(new AccountNo(1L))
                  .imageFilePath(new ImageFilePath("https://localhost:8080/image/existing.jpg"))
                  .build())
          .when(photoDetailRepositoryImpl)
          .getPhotoDetail(any(PhotoDetailSearchModel.class));

      ArgumentCaptor<Photo> photoCaptor = ArgumentCaptor.forClass(Photo.class);
      doNothing().when(photoAggregateRepositoryImpl).update(photoCaptor.capture());

      // 更新1枚目
      PhotoDetailModel photoDetailModel1 = createUpdatePhotoWithTag();
      photoDetailModelList.add(photoDetailModel1);

      // 更新2枚目
      PhotoDetailModel photoDetailModel2 = createUpdatePhoto();
      photoDetailModelList.add(photoDetailModel2);

      PhotoSaveResultModel actual =
          photoServiceImpl.savePhotos(PhotoDetailModelList.of(photoDetailModelList));

      assertEquals(new PhotoNo(3L), actual.getPhotoNo());
      assertNull(actual.getImageFilePath());
      // 写真を使用している公開中の地図型のポートフォリオがないため、下書きに戻したものはない
      assertTrue(actual.getRevertedPortfolioList().isEmpty());
      verify(portfolioAggregateRepositoryImpl, never()).updateStatus(any(Portfolio.class));
      verify(accountRepositoryImpl).lockForUpdate(new AccountNo(1L));
      verify(accountRepositoryImpl, never()).getByAccountNo(any(AccountNo.class));
      verify(photoMstRepositoryImpl, never()).count(any(AccountNo.class));
      verify(photoAggregateRepositoryImpl, never()).regist(any(Photo.class));
      verify(photoAggregateRepositoryImpl, times(2)).update(any(Photo.class));
      verify(fileRepositoryImpl, never()).save(any(FileModel.class));

      List<Photo> photoCaptureList = photoCaptor.getAllValues();
      assertEquals(new PhotoNo(2L), photoCaptureList.get(0).getPhotoNo());
      assertEquals(2, photoCaptureList.get(0).getPhotoTagModelList().size());
      assertEquals(1L, photoCaptureList.get(0).getPhotoTagModelList().get(0).getTagNo().value());
      assertEquals(
          "太陽", photoCaptureList.get(0).getPhotoTagModelList().get(0).getTagJapaneseName().value());
      assertEquals(2L, photoCaptureList.get(0).getPhotoTagModelList().get(1).getTagNo().value());
      assertEquals(
          "海", photoCaptureList.get(0).getPhotoTagModelList().get(1).getTagJapaneseName().value());

      assertEquals(new PhotoNo(3L), photoCaptureList.get(1).getPhotoNo());

      ArgumentCaptor<PhotoUpdatedEvent> photoUpdatedEventCaptor =
          ArgumentCaptor.forClass(PhotoUpdatedEvent.class);
      verify(applicationEventPublisher, times(2)).publishEvent(photoUpdatedEventCaptor.capture());
      List<PhotoUpdatedEvent> photoUpdatedEventCaptureList = photoUpdatedEventCaptor.getAllValues();
      assertEquals(new AccountNo(1L), photoUpdatedEventCaptureList.get(0).accountNo());
      assertEquals(new PhotoNo(2L), photoUpdatedEventCaptureList.get(0).photoNo());
      assertEquals(new AccountNo(1L), photoUpdatedEventCaptureList.get(1).accountNo());
      assertEquals(new PhotoNo(3L), photoUpdatedEventCaptureList.get(1).photoNo());
    }

    @Test
    @Order(5)
    @DisplayName("正常系：新規登録＋更新")
    void savePhotos_newPhoto_and_updatePhoto() throws GalleryException {
      String accountId = "aaaaaaaa";
      String filePath = "";
      List<PhotoDetailModel> photoDetailModelList = new ArrayList<PhotoDetailModel>();

      doReturn(new PhotoNo(5L)).when(photoMstRepositoryImpl).getNewPhotoNo(new AccountNo(1L));
      doReturn(
              PhotoDetailModel.builder()
                  .accountNo(new AccountNo(1L))
                  .imageFilePath(new ImageFilePath("https://localhost:8080/image/existing.jpg"))
                  .build())
          .when(photoDetailRepositoryImpl)
          .getPhotoDetail(any(PhotoDetailSearchModel.class));
      doReturn(
              AccountModel.builder()
                  .accountNo(new AccountNo(1L))
                  .authorityKbn(AuthorityEnum.NORMAL)
                  .build())
          .when(accountRepositoryImpl)
          .getByAccountNo(new AccountNo(1L));
      doReturn(0).when(photoMstRepositoryImpl).count(new AccountNo(1L));
      doReturn(true).when(imageFileValidationPolicy).isAllowedContentType(any(ImageFile.class));
      doReturn(true).when(imageFileValidationPolicy).isValidSignature(any(ImageFile.class));
      doReturn(false)
          .when(imageFileValidationPolicy)
          .isSizeExceeded(any(ImageFile.class), any(MaxFileSizeMb.class));
      doReturn(true).when(photoFileExtensionPolicy).isAllowedExtension(any(ImageFile.class));

      ArgumentCaptor<Photo> photoRegistCaptor = ArgumentCaptor.forClass(Photo.class);
      doNothing().when(photoAggregateRepositoryImpl).regist(photoRegistCaptor.capture());

      ArgumentCaptor<Photo> photoUpdateCaptor = ArgumentCaptor.forClass(Photo.class);
      doNothing().when(photoAggregateRepositoryImpl).update(photoUpdateCaptor.capture());

      ArgumentCaptor<FileModel> fileModelCaptor = ArgumentCaptor.forClass(FileModel.class);
      doNothing().when(fileRepositoryImpl).save(fileModelCaptor.capture());

      // 新規登録1枚目
      PhotoDetailModel photoDetailModel1 = createNewPhotoWithTag();
      photoDetailModelList.add(photoDetailModel1);
      // 位置情報を取り除いた画像ファイルが保存されること
      ImageFile sanitizedImageFile =
          new ImageFile(
              new MockMultipartFile("file", "sanitized.jpg", "image/jpeg", new byte[] {1}));
      doReturn(sanitizedImageFile)
          .when(imageLocationMetadataRemover)
          .remove(photoDetailModel1.getImageFile());

      // 更新1枚目
      PhotoDetailModel photoDetailModel2 = createUpdatePhoto();
      photoDetailModelList.add(photoDetailModel2);

      PhotoSaveResultModel actual =
          photoServiceImpl.savePhotos(PhotoDetailModelList.of(photoDetailModelList));

      assertEquals(new PhotoNo(3L), actual.getPhotoNo());
      assertOpaqueObjectKey(actual.getImageFilePath(), 1L, 5L, "jpg");
      verify(photoAggregateRepositoryImpl, times(1)).regist(any(Photo.class));
      verify(photoAggregateRepositoryImpl, times(1)).update(any(Photo.class));
      verify(fileRepositoryImpl, times(1)).save(any(FileModel.class));

      FileModel fileModelCapture = fileModelCaptor.getValue();
      assertOpaqueObjectKey(fileModelCapture.getFilePath(), 1L, 5L, "jpg");
      assertEquals(sanitizedImageFile, fileModelCapture.getImageFile());
      verify(imageLocationMetadataRemover, times(1)).remove(photoDetailModel1.getImageFile());

      Photo registeredPhoto = photoRegistCaptor.getValue();
      assertEquals(new PhotoNo(5L), registeredPhoto.getPhotoNo());
      assertOpaqueObjectKey(registeredPhoto.getImageFilePath(), 1L, 5L, "jpg");
      assertEquals(2, registeredPhoto.getPhotoTagModelList().size());

      Photo updatedPhoto = photoUpdateCaptor.getValue();
      assertEquals(new PhotoNo(3L), updatedPhoto.getPhotoNo());

      ArgumentCaptor<PhotoRegisteredEvent> photoRegisteredEventCaptor =
          ArgumentCaptor.forClass(PhotoRegisteredEvent.class);
      verify(applicationEventPublisher, times(1))
          .publishEvent(photoRegisteredEventCaptor.capture());
      assertEquals(new AccountNo(1L), photoRegisteredEventCaptor.getValue().accountNo());
      assertEquals(new PhotoNo(5L), photoRegisteredEventCaptor.getValue().photoNo());

      ArgumentCaptor<PhotoUpdatedEvent> photoUpdatedEventCaptor =
          ArgumentCaptor.forClass(PhotoUpdatedEvent.class);
      verify(applicationEventPublisher, times(1)).publishEvent(photoUpdatedEventCaptor.capture());
      assertEquals(new AccountNo(1L), photoUpdatedEventCaptor.getValue().accountNo());
      assertEquals(new PhotoNo(3L), photoUpdatedEventCaptor.getValue().photoNo());
    }

    @Test
    @Order(6)
    @DisplayName("異常系：写真登録でGalleryExceptionをthrowする（写真は複数枚）")
    void savePhotos_registPhoto_GalleryException() throws GalleryException {
      String accountId = "aaaaaaaa";
      String filePath = "";
      List<PhotoDetailModel> photoDetailModelList = new ArrayList<PhotoDetailModel>();

      doReturn(new PhotoNo(5L)).when(photoMstRepositoryImpl).getNewPhotoNo(new AccountNo(1L));
      doReturn(
              AccountModel.builder()
                  .accountNo(new AccountNo(1L))
                  .authorityKbn(AuthorityEnum.NORMAL)
                  .build())
          .when(accountRepositoryImpl)
          .getByAccountNo(new AccountNo(1L));
      doReturn(0).when(photoMstRepositoryImpl).count(new AccountNo(1L));
      doReturn(true).when(imageFileValidationPolicy).isAllowedContentType(any(ImageFile.class));
      doReturn(true).when(imageFileValidationPolicy).isValidSignature(any(ImageFile.class));
      doReturn(false)
          .when(imageFileValidationPolicy)
          .isSizeExceeded(any(ImageFile.class), any(MaxFileSizeMb.class));
      doReturn(true).when(photoFileExtensionPolicy).isAllowedExtension(any(ImageFile.class));
      doThrow(RegistFailureException.class)
          .when(photoAggregateRepositoryImpl)
          .regist(any(Photo.class));

      // 新規登録1枚目
      PhotoDetailModel photoDetailModel1 = createNewPhotoWithTag();
      photoDetailModelList.add(photoDetailModel1);

      // 更新1枚目
      PhotoDetailModel photoDetailModel2 = createUpdatePhoto();
      photoDetailModelList.add(photoDetailModel2);

      assertThrows(
          RegistFailureException.class,
          () -> photoServiceImpl.savePhotos(PhotoDetailModelList.of(photoDetailModelList)));

      verify(photoAggregateRepositoryImpl, times(1)).regist(any(Photo.class));
      verify(photoAggregateRepositoryImpl, never()).update(any(Photo.class));
      verify(fileRepositoryImpl, never()).save(any(FileModel.class));
      verify(applicationEventPublisher, never()).publishEvent(any());
    }

    @Test
    @Order(7)
    @DisplayName("異常系：写真更新でGalleryExceptionをthrowする（写真は複数枚）")
    void savePhotos_updatePhoto_GalleryException() throws GalleryException {
      String accountId = "aaaaaaaa";
      String filePath = "";
      List<PhotoDetailModel> photoDetailModelList = new ArrayList<PhotoDetailModel>();

      doReturn(new PhotoNo(5L)).when(photoMstRepositoryImpl).getNewPhotoNo(new AccountNo(1L));
      doReturn(
              PhotoDetailModel.builder()
                  .accountNo(new AccountNo(1L))
                  .imageFilePath(new ImageFilePath("https://localhost:8080/image/existing.jpg"))
                  .build())
          .when(photoDetailRepositoryImpl)
          .getPhotoDetail(any(PhotoDetailSearchModel.class));
      doThrow(UpdateFailureException.class)
          .when(photoAggregateRepositoryImpl)
          .update(any(Photo.class));

      // 更新1枚目
      PhotoDetailModel photoDetailModel1 = createUpdatePhotoWithTag();
      photoDetailModelList.add(photoDetailModel1);

      // 更新2枚目
      PhotoDetailModel photoDetailModel2 = createUpdatePhoto();
      photoDetailModelList.add(photoDetailModel2);

      assertThrows(
          UpdateFailureException.class,
          () -> photoServiceImpl.savePhotos(PhotoDetailModelList.of(photoDetailModelList)));

      verify(photoAggregateRepositoryImpl, never()).regist(any(Photo.class));
      verify(photoAggregateRepositoryImpl, times(1)).update(any(Photo.class));
      verify(applicationEventPublisher, never()).publishEvent(any());
    }

    @Test
    @Order(8)
    @DisplayName("異常系：更新対象の写真がDBに存在しない場合、PhotoNotFoundExceptionをthrowする")
    void savePhotos_updatePhoto_PhotoNotFoundException() throws GalleryException {
      String accountId = "aaaaaaaa";
      String filePath = "";
      List<PhotoDetailModel> photoDetailModelList = new ArrayList<PhotoDetailModel>();

      doReturn(new PhotoNo(5L)).when(photoMstRepositoryImpl).getNewPhotoNo(new AccountNo(1L));
      doThrow(PhotoNotFoundException.class)
          .when(photoDetailRepositoryImpl)
          .getPhotoDetail(any(PhotoDetailSearchModel.class));

      PhotoDetailModel photoDetailModel = createUpdatePhoto();
      photoDetailModelList.add(photoDetailModel);

      assertThrows(
          PhotoNotFoundException.class,
          () -> photoServiceImpl.savePhotos(PhotoDetailModelList.of(photoDetailModelList)));

      verify(photoAggregateRepositoryImpl, never()).update(any(Photo.class));
      verify(applicationEventPublisher, never()).publishEvent(any());
    }

    @Test
    @Order(9)
    @DisplayName("正常系：更新時にリクエストの画像ファイルパスを信用せず、DB上の既存パスで更新する（ファイルパス汚染防止）")
    void savePhotos_updatePhoto_ignoresRequestImageFilePath() throws GalleryException {
      String accountId = "aaaaaaaa";
      String filePath = "";
      ImageFilePath existingImageFilePath =
          new ImageFilePath("https://localhost:8080/image/existing.jpg");
      List<PhotoDetailModel> photoDetailModelList = new ArrayList<PhotoDetailModel>();

      doReturn(new PhotoNo(5L)).when(photoMstRepositoryImpl).getNewPhotoNo(new AccountNo(1L));
      doReturn(
              PhotoDetailModel.builder()
                  .accountNo(new AccountNo(1L))
                  .imageFilePath(existingImageFilePath)
                  .build())
          .when(photoDetailRepositoryImpl)
          .getPhotoDetail(any(PhotoDetailSearchModel.class));

      ArgumentCaptor<Photo> photoCaptor = ArgumentCaptor.forClass(Photo.class);
      doNothing().when(photoAggregateRepositoryImpl).update(photoCaptor.capture());

      // リクエストには悪意のあるファイルパスが指定されているものとする
      PhotoDetailModel photoDetailModel =
          createUpdatePhoto().toBuilder()
              .imageFilePath(new ImageFilePath("../../../etc/passwd"))
              .build();
      photoDetailModelList.add(photoDetailModel);

      photoServiceImpl.savePhotos(PhotoDetailModelList.of(photoDetailModelList));

      assertEquals(existingImageFilePath, photoCaptor.getValue().getImageFilePath());
    }

    @Test
    @Order(10)
    @DisplayName("異常系：登録枚数の上限に達している場合、トランザクション内の再検証でREACHED_REGISTRATION_LIMITをthrowすること")
    void savePhotos_reachedUpperLimit_throws() throws GalleryException {
      String accountId = "aaaaaaaa";
      List<PhotoDetailModel> photoDetailModelList = new ArrayList<PhotoDetailModel>();

      doReturn(new PhotoNo(5L)).when(photoMstRepositoryImpl).getNewPhotoNo(new AccountNo(1L));
      doReturn(
              AccountModel.builder()
                  .accountNo(new AccountNo(1L))
                  .authorityKbn(AuthorityEnum.MINI)
                  .build())
          .when(accountRepositoryImpl)
          .getByAccountNo(new AccountNo(1L));
      doReturn(3).when(photoMstRepositoryImpl).count(new AccountNo(1L));
      doReturn(true)
          .when(photoQuotaPolicy)
          .isReached(
              eq(AuthorityEnum.MINI),
              eq(new PhotoCount(3)),
              eq(new PhotoCount(1)),
              any(PhotoUpperLimits.class));

      // 新規登録1枚目
      PhotoDetailModel photoDetailModel1 = createNewPhoto();
      photoDetailModelList.add(photoDetailModel1);

      assertThrows(
          PhotoNotAdditableException.class,
          () -> photoServiceImpl.savePhotos(PhotoDetailModelList.of(photoDetailModelList)));

      verify(accountRepositoryImpl).lockForUpdate(new AccountNo(1L));
      verify(photoAggregateRepositoryImpl, never()).regist(any(Photo.class));
      verify(applicationEventPublisher, never()).publishEvent(any());
    }

    @Test
    @Order(11)
    @DisplayName("異常系：新規登録時に画像ファイルが指定されていない場合、GalleryExceptionをthrowする")
    void savePhotos_registPhoto_imageFileRequired() throws GalleryException {
      String accountId = "aaaaaaaa";
      String filePath = "";
      List<PhotoDetailModel> photoDetailModelList = new ArrayList<PhotoDetailModel>();

      doReturn(new PhotoNo(5L)).when(photoMstRepositoryImpl).getNewPhotoNo(new AccountNo(1L));
      doReturn(
              AccountModel.builder()
                  .accountNo(new AccountNo(1L))
                  .authorityKbn(AuthorityEnum.NORMAL)
                  .build())
          .when(accountRepositoryImpl)
          .getByAccountNo(new AccountNo(1L));
      doReturn(0).when(photoMstRepositoryImpl).count(new AccountNo(1L));

      PhotoDetailModel photoDetailModel = createNewPhoto().toBuilder().imageFile(null).build();
      photoDetailModelList.add(photoDetailModel);

      BadRequestException exception =
          assertThrows(
              BadRequestException.class,
              () -> photoServiceImpl.savePhotos(PhotoDetailModelList.of(photoDetailModelList)));
      assertEquals(ErrorEnum.IMAGE_FILE_REQUIRED.getErrorCode(), exception.getErrorCode());

      verify(photoAggregateRepositoryImpl, never()).regist(any(Photo.class));
      verify(fileRepositoryImpl, never()).save(any(FileModel.class));
      verify(applicationEventPublisher, never()).publishEvent(any());
    }

    @Test
    @Order(12)
    @DisplayName("正常系：オリジナルファイル名にパストラバーサルを含んでも、オブジェクトキーには一切反映されないこと")
    void savePhotos_newPhoto_sanitizes_path_traversal_filename() throws GalleryException {
      String accountId = "aaaaaaaa";
      List<PhotoDetailModel> photoDetailModelList = new ArrayList<PhotoDetailModel>();

      doReturn(new PhotoNo(5L)).when(photoMstRepositoryImpl).getNewPhotoNo(new AccountNo(1L));
      doReturn(
              AccountModel.builder()
                  .accountNo(new AccountNo(1L))
                  .authorityKbn(AuthorityEnum.NORMAL)
                  .build())
          .when(accountRepositoryImpl)
          .getByAccountNo(new AccountNo(1L));
      doReturn(0).when(photoMstRepositoryImpl).count(new AccountNo(1L));
      doReturn(true).when(imageFileValidationPolicy).isAllowedContentType(any(ImageFile.class));
      doReturn(true).when(imageFileValidationPolicy).isValidSignature(any(ImageFile.class));
      doReturn(false)
          .when(imageFileValidationPolicy)
          .isSizeExceeded(any(ImageFile.class), any(MaxFileSizeMb.class));
      doReturn(true).when(photoFileExtensionPolicy).isAllowedExtension(any(ImageFile.class));

      ArgumentCaptor<Photo> photoCaptor = ArgumentCaptor.forClass(Photo.class);
      doNothing().when(photoAggregateRepositoryImpl).regist(photoCaptor.capture());

      ArgumentCaptor<FileModel> fileModelCaptor = ArgumentCaptor.forClass(FileModel.class);
      doNothing().when(fileRepositoryImpl).save(fileModelCaptor.capture());

      // クライアントが「../../etc/evil.jpg」のようなオリジナルファイル名を送信した場合を想定
      PhotoDetailModel photoDetailModel = createNewPhotoWithFilename("../../etc/evil.jpg");
      photoDetailModelList.add(photoDetailModel);

      PhotoSaveResultModel actual =
          photoServiceImpl.savePhotos(PhotoDetailModelList.of(photoDetailModelList));

      assertEquals(new PhotoNo(5L), actual.getPhotoNo());
      verify(photoAggregateRepositoryImpl, times(1)).regist(any(Photo.class));

      // オブジェクトキーはサーバ生成の不透明値であり、クライアント送信ファイル名（../ / etc / evil）を一切含まない
      for (String key :
          List.of(
              fileModelCaptor.getValue().getFilePath().value(),
              photoCaptor.getValue().getImageFilePath().value(),
              actual.getImageFilePath().value())) {
        assertOpaqueObjectKey(key, 1L, 5L, "jpg");
        assertFalse(key.contains(".."));
        assertFalse(key.contains("etc"));
        assertFalse(key.contains("evil"));
      }
    }

    @Test
    @Order(13)
    @DisplayName("異常系：画像ファイルのContent-Typeが許可されていない（偽装された）場合、GalleryExceptionをthrowする")
    void savePhotos_registPhoto_unsupportedContentType() throws GalleryException {
      String accountId = "aaaaaaaa";
      String filePath = "";
      List<PhotoDetailModel> photoDetailModelList = new ArrayList<PhotoDetailModel>();

      doReturn(new PhotoNo(5L)).when(photoMstRepositoryImpl).getNewPhotoNo(new AccountNo(1L));
      doReturn(
              AccountModel.builder()
                  .accountNo(new AccountNo(1L))
                  .authorityKbn(AuthorityEnum.NORMAL)
                  .build())
          .when(accountRepositoryImpl)
          .getByAccountNo(new AccountNo(1L));
      doReturn(0).when(photoMstRepositoryImpl).count(new AccountNo(1L));
      doReturn(false).when(imageFileValidationPolicy).isAllowedContentType(any(ImageFile.class));

      PhotoDetailModel photoDetailModel = createNewPhoto();
      photoDetailModelList.add(photoDetailModel);

      BadRequestException exception =
          assertThrows(
              BadRequestException.class,
              () -> photoServiceImpl.savePhotos(PhotoDetailModelList.of(photoDetailModelList)));
      assertEquals(
          ErrorEnum.UNSUPPORTED_IMAGE_CONTENT_TYPE.getErrorCode(), exception.getErrorCode());

      verify(photoAggregateRepositoryImpl, never()).regist(any(Photo.class));
      verify(fileRepositoryImpl, never()).save(any(FileModel.class));
      verify(applicationEventPublisher, never()).publishEvent(any());
    }

    @Test
    @Order(14)
    @DisplayName("異常系：画像ファイルのマジックバイトが既知の画像フォーマットと一致しない場合、GalleryExceptionをthrowする")
    void savePhotos_registPhoto_invalidSignature() throws GalleryException {
      String accountId = "aaaaaaaa";
      String filePath = "";
      List<PhotoDetailModel> photoDetailModelList = new ArrayList<PhotoDetailModel>();

      doReturn(new PhotoNo(5L)).when(photoMstRepositoryImpl).getNewPhotoNo(new AccountNo(1L));
      doReturn(
              AccountModel.builder()
                  .accountNo(new AccountNo(1L))
                  .authorityKbn(AuthorityEnum.NORMAL)
                  .build())
          .when(accountRepositoryImpl)
          .getByAccountNo(new AccountNo(1L));
      doReturn(0).when(photoMstRepositoryImpl).count(new AccountNo(1L));
      doReturn(true).when(imageFileValidationPolicy).isAllowedContentType(any(ImageFile.class));
      doReturn(false).when(imageFileValidationPolicy).isValidSignature(any(ImageFile.class));

      PhotoDetailModel photoDetailModel = createNewPhoto();
      photoDetailModelList.add(photoDetailModel);

      BadRequestException exception =
          assertThrows(
              BadRequestException.class,
              () -> photoServiceImpl.savePhotos(PhotoDetailModelList.of(photoDetailModelList)));
      assertEquals(ErrorEnum.INVALID_IMAGE_SIGNATURE.getErrorCode(), exception.getErrorCode());

      verify(photoAggregateRepositoryImpl, never()).regist(any(Photo.class));
      verify(fileRepositoryImpl, never()).save(any(FileModel.class));
      verify(applicationEventPublisher, never()).publishEvent(any());
    }

    @Test
    @Order(15)
    @DisplayName("異常系：画像ファイルのサイズが上限を超えている場合、GalleryExceptionをthrowする")
    void savePhotos_registPhoto_sizeExceeded() throws GalleryException {
      String accountId = "aaaaaaaa";
      String filePath = "";
      List<PhotoDetailModel> photoDetailModelList = new ArrayList<PhotoDetailModel>();

      doReturn(new PhotoNo(5L)).when(photoMstRepositoryImpl).getNewPhotoNo(new AccountNo(1L));
      doReturn(
              AccountModel.builder()
                  .accountNo(new AccountNo(1L))
                  .authorityKbn(AuthorityEnum.NORMAL)
                  .build())
          .when(accountRepositoryImpl)
          .getByAccountNo(new AccountNo(1L));
      doReturn(0).when(photoMstRepositoryImpl).count(new AccountNo(1L));
      doReturn(true)
          .when(imageFileValidationPolicy)
          .isSizeExceeded(any(ImageFile.class), any(MaxFileSizeMb.class));

      PhotoDetailModel photoDetailModel = createNewPhoto();
      photoDetailModelList.add(photoDetailModel);

      BadRequestException exception =
          assertThrows(
              BadRequestException.class,
              () -> photoServiceImpl.savePhotos(PhotoDetailModelList.of(photoDetailModelList)));
      assertEquals(ErrorEnum.IMAGE_FILE_SIZE_EXCEEDED.getErrorCode(), exception.getErrorCode());

      verify(photoAggregateRepositoryImpl, never()).regist(any(Photo.class));
      verify(fileRepositoryImpl, never()).save(any(FileModel.class));
      verify(applicationEventPublisher, never()).publishEvent(any());
    }

    @Test
    @Order(16)
    @DisplayName("異常系：許可されていない拡張子の場合、BadRequestExceptionをthrowし登録処理を行わないこと")
    void savePhotos_newPhoto_disallowed_extension() throws GalleryException {
      String accountId = "aaaaaaaa";
      String filePath = "";
      List<PhotoDetailModel> photoDetailModelList = new ArrayList<PhotoDetailModel>();

      doReturn(new PhotoNo(5L)).when(photoMstRepositoryImpl).getNewPhotoNo(new AccountNo(1L));
      doReturn(
              AccountModel.builder()
                  .accountNo(new AccountNo(1L))
                  .authorityKbn(AuthorityEnum.NORMAL)
                  .build())
          .when(accountRepositoryImpl)
          .getByAccountNo(new AccountNo(1L));
      doReturn(0).when(photoMstRepositoryImpl).count(new AccountNo(1L));
      doReturn(true).when(imageFileValidationPolicy).isAllowedContentType(any(ImageFile.class));
      doReturn(true).when(imageFileValidationPolicy).isValidSignature(any(ImageFile.class));
      doReturn(false)
          .when(imageFileValidationPolicy)
          .isSizeExceeded(any(ImageFile.class), any(MaxFileSizeMb.class));
      doReturn(false).when(photoFileExtensionPolicy).isAllowedExtension(any(ImageFile.class));

      PhotoDetailModel photoDetailModel = createNewPhotoWithFilename("malicious.exe");
      photoDetailModelList.add(photoDetailModel);

      assertThrows(
          BadRequestException.class,
          () -> photoServiceImpl.savePhotos(PhotoDetailModelList.of(photoDetailModelList)));

      verify(photoAggregateRepositoryImpl, never()).regist(any(Photo.class));
      verify(fileRepositoryImpl, never()).save(any(FileModel.class));
      verify(applicationEventPublisher, never()).publishEvent(any());
    }

    @Test
    @Order(17)
    @DisplayName("異常系：複数枚新規登録中にN枚目でDB登録が失敗した場合、書き込み済みファイルを補償削除する")
    void savePhotos_registPhoto_compensatesOrphanedFileOnFailure() throws GalleryException {
      String accountId = "aaaaaaaa";
      String filePath = "";
      List<PhotoDetailModel> photoDetailModelList = new ArrayList<PhotoDetailModel>();

      doReturn(new PhotoNo(5L)).when(photoMstRepositoryImpl).getNewPhotoNo(new AccountNo(1L));
      doReturn(
              AccountModel.builder()
                  .accountNo(new AccountNo(1L))
                  .authorityKbn(AuthorityEnum.NORMAL)
                  .build())
          .when(accountRepositoryImpl)
          .getByAccountNo(new AccountNo(1L));
      doReturn(0).when(photoMstRepositoryImpl).count(new AccountNo(1L));
      doReturn(true).when(imageFileValidationPolicy).isAllowedContentType(any(ImageFile.class));
      doReturn(true).when(imageFileValidationPolicy).isValidSignature(any(ImageFile.class));
      doReturn(false)
          .when(imageFileValidationPolicy)
          .isSizeExceeded(any(ImageFile.class), any(MaxFileSizeMb.class));
      doReturn(true).when(photoFileExtensionPolicy).isAllowedExtension(any(ImageFile.class));
      // 1枚目のDB登録は成功、2枚目のDB登録で失敗させる
      doNothing()
          .doThrow(RegistFailureException.class)
          .when(photoAggregateRepositoryImpl)
          .regist(any(Photo.class));

      // 新規登録1枚目（成功する）
      PhotoDetailModel photoDetailModel1 = createNewPhotoWithTag();
      photoDetailModelList.add(photoDetailModel1);

      // 新規登録2枚目（DB登録が失敗する）
      PhotoDetailModel photoDetailModel2 = createNewPhoto();
      photoDetailModelList.add(photoDetailModel2);

      assertThrows(
          RegistFailureException.class,
          () -> photoServiceImpl.savePhotos(PhotoDetailModelList.of(photoDetailModelList)));

      verify(photoAggregateRepositoryImpl, times(2)).regist(any(Photo.class));
      verify(fileRepositoryImpl, times(1)).save(any(FileModel.class));

      // 1枚目は既にファイル書き込みが成功しているため、DBロールバックとの整合性を保つべく補償削除される
      ArgumentCaptor<ImageFilePath> deleteCaptor = ArgumentCaptor.forClass(ImageFilePath.class);
      verify(fileRepositoryImpl, times(1)).delete(deleteCaptor.capture());
      assertOpaqueObjectKey(deleteCaptor.getValue(), 1L, 5L, "jpg");
    }

    @Test
    @Order(18)
    @DisplayName("異常系：補償削除自体が失敗しても、元のGalleryExceptionが伝播する")
    void savePhotos_registPhoto_deleteFailureDoesNotMaskOriginalException()
        throws GalleryException {
      String accountId = "aaaaaaaa";
      String filePath = "";
      List<PhotoDetailModel> photoDetailModelList = new ArrayList<PhotoDetailModel>();

      doReturn(new PhotoNo(5L)).when(photoMstRepositoryImpl).getNewPhotoNo(new AccountNo(1L));
      doReturn(
              AccountModel.builder()
                  .accountNo(new AccountNo(1L))
                  .authorityKbn(AuthorityEnum.NORMAL)
                  .build())
          .when(accountRepositoryImpl)
          .getByAccountNo(new AccountNo(1L));
      doReturn(0).when(photoMstRepositoryImpl).count(new AccountNo(1L));
      doReturn(true).when(imageFileValidationPolicy).isAllowedContentType(any(ImageFile.class));
      doReturn(true).when(imageFileValidationPolicy).isValidSignature(any(ImageFile.class));
      doReturn(false)
          .when(imageFileValidationPolicy)
          .isSizeExceeded(any(ImageFile.class), any(MaxFileSizeMb.class));
      doReturn(true).when(photoFileExtensionPolicy).isAllowedExtension(any(ImageFile.class));
      doNothing()
          .doThrow(RegistFailureException.class)
          .when(photoAggregateRepositoryImpl)
          .regist(any(Photo.class));
      doThrow(new RuntimeException("delete failed"))
          .when(fileRepositoryImpl)
          .delete(any(ImageFilePath.class));

      PhotoDetailModel photoDetailModel1 = createNewPhotoWithTag();
      photoDetailModelList.add(photoDetailModel1);
      PhotoDetailModel photoDetailModel2 = createNewPhoto();
      photoDetailModelList.add(photoDetailModel2);

      assertThrows(
          RegistFailureException.class,
          () -> photoServiceImpl.savePhotos(PhotoDetailModelList.of(photoDetailModelList)));
    }

    /**
     * {@code GalleryException}以外の実行時例外（MyBatisの{@code DataAccessException}等）でトランザクションが
     * ロールバックされる場合も、書き込み済みファイルは自動的には戻らないため補償削除される（{@code PhotoServiceImpl#savePhotos}の{@code catch
     * (RuntimeException e)}分岐）。{@code GalleryException}分岐（Order(17)）と
     * 同じ補償削除ロジックだが例外型で分岐が分かれているため、別途検証する
     */
    @Test
    @Order(19)
    @DisplayName("異常系：GalleryException以外の実行時例外の場合も、書き込み済みファイルを補償削除する")
    void savePhotos_registPhoto_compensatesOrphanedFileOnNonGalleryRuntimeException()
        throws GalleryException {
      String accountId = "aaaaaaaa";
      List<PhotoDetailModel> photoDetailModelList = new ArrayList<PhotoDetailModel>();

      doReturn(new PhotoNo(5L)).when(photoMstRepositoryImpl).getNewPhotoNo(new AccountNo(1L));
      doReturn(
              AccountModel.builder()
                  .accountNo(new AccountNo(1L))
                  .authorityKbn(AuthorityEnum.NORMAL)
                  .build())
          .when(accountRepositoryImpl)
          .getByAccountNo(new AccountNo(1L));
      doReturn(0).when(photoMstRepositoryImpl).count(new AccountNo(1L));
      doReturn(true).when(imageFileValidationPolicy).isAllowedContentType(any(ImageFile.class));
      doReturn(true).when(imageFileValidationPolicy).isValidSignature(any(ImageFile.class));
      doReturn(false)
          .when(imageFileValidationPolicy)
          .isSizeExceeded(any(ImageFile.class), any(MaxFileSizeMb.class));
      doReturn(true).when(photoFileExtensionPolicy).isAllowedExtension(any(ImageFile.class));
      // 1枚目のDB登録は成功、2枚目のDB登録でGalleryException以外の実行時例外が発生させる
      doNothing()
          .doThrow(new RuntimeException("db error"))
          .when(photoAggregateRepositoryImpl)
          .regist(any(Photo.class));

      // 新規登録1枚目（成功する）
      PhotoDetailModel photoDetailModel1 = createNewPhotoWithTag();
      photoDetailModelList.add(photoDetailModel1);

      // 新規登録2枚目（DB登録でRuntimeExceptionが発生する）
      PhotoDetailModel photoDetailModel2 = createNewPhoto();
      photoDetailModelList.add(photoDetailModel2);

      RuntimeException exception =
          assertThrows(
              RuntimeException.class,
              () -> photoServiceImpl.savePhotos(PhotoDetailModelList.of(photoDetailModelList)));
      assertEquals("db error", exception.getMessage());

      verify(photoAggregateRepositoryImpl, times(2)).regist(any(Photo.class));
      verify(fileRepositoryImpl, times(1)).save(any(FileModel.class));

      // 1枚目は既にファイル書き込みが成功しているため、DBロールバックとの整合性を保つべく補償削除される
      ArgumentCaptor<ImageFilePath> deleteCaptor = ArgumentCaptor.forClass(ImageFilePath.class);
      verify(fileRepositoryImpl, times(1)).delete(deleteCaptor.capture());
      assertOpaqueObjectKey(deleteCaptor.getValue(), 1L, 5L, "jpg");
    }

    @Test
    @Order(20)
    @DisplayName("異常系：ロケーション入力が整合しない場合、BadRequestExceptionをthrowし登録処理を一切行わないこと")
    void savePhotos_invalidLocationInput() throws GalleryException {
      String accountId = "aaaaaaaa";
      doReturn(false)
          .when(locationInputPolicy)
          .isValid(any(), any(), any(), any(com.web.gallery.domain.model.common.GeoLocation.class));

      PhotoDetailModel photoDetailModel =
          createNewPhoto().toBuilder().displayName(new LocationDisplayName("渋谷")).build();

      assertThrows(
          BadRequestException.class,
          () -> photoServiceImpl.savePhotos(PhotoDetailModelList.of(List.of(photoDetailModel))));

      verify(accountRepositoryImpl, never()).lockForUpdate(any(AccountNo.class));
      verify(photoAggregateRepositoryImpl, never()).regist(any(Photo.class));
      verify(photoAggregateRepositoryImpl, never()).update(any(Photo.class));
    }

    @Test
    @Order(21)
    @DisplayName("正常系：更新時の既存写真の取得は所有者本人として行うこと（管理者により非公開にされた写真も本人は更新できるようにするため）")
    void savePhotos_updatePhoto_lookupAsOwner() throws GalleryException {
      doReturn(new PhotoNo(5L)).when(photoMstRepositoryImpl).getNewPhotoNo(new AccountNo(1L));
      ArgumentCaptor<PhotoDetailSearchModel> searchModelCaptor =
          ArgumentCaptor.forClass(PhotoDetailSearchModel.class);
      doReturn(
              PhotoDetailModel.builder()
                  .accountNo(new AccountNo(1L))
                  .imageFilePath(new ImageFilePath("1/2-existing.jpg"))
                  .build())
          .when(photoDetailRepositoryImpl)
          .getPhotoDetail(searchModelCaptor.capture());

      photoServiceImpl.savePhotos(PhotoDetailModelList.of(List.of(createUpdatePhoto())));

      PhotoDetailSearchModel searchModel = searchModelCaptor.getValue();
      assertEquals(new AccountNo(1L), searchModel.getAccountNo());
      assertEquals(new AccountNo(1L), searchModel.getPhotoAccountNo());
    }
  }

  @Nested
  @Order(4)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class deletePhotos {
    @Test
    @Order(1)
    @DisplayName("正常系：photoDeleteModelListが0件の場合、終了")
    void deletePhotos_photoDeleteModelList_empty() throws GalleryException {

      PortfolioModelList result = photoServiceImpl.deletePhotos(PhotoDeleteModelList.empty());
      assertTrue(result.isEmpty());
      verify(photoAggregateRepositoryImpl, never()).delete(any(Photo.class));
      verify(applicationEventPublisher, never()).publishEvent(any());
    }

    @Test
    @Order(2)
    @DisplayName("正常系：photoDetailModelListが2件以上の場合")
    void deletePhotos_success() throws GalleryException {

      ArgumentCaptor<Photo> photoCaptor = ArgumentCaptor.forClass(Photo.class);
      doNothing().when(photoAggregateRepositoryImpl).delete(photoCaptor.capture());

      ArgumentCaptor<ImageFilePath> fileDeleteCaptor = ArgumentCaptor.forClass(ImageFilePath.class);
      doNothing().when(fileRepositoryImpl).delete(fileDeleteCaptor.capture());

      // 削除対象のS3オブジェクトキーはリクエスト値ではなくDB上の値（写真番号で引く）を用いる
      doAnswer(
              invocation -> {
                PhotoDetailSearchModel searchModel = invocation.getArgument(0);
                long photoNo = searchModel.getPhotoNo().value();
                return PhotoDetailModel.builder()
                    .accountNo(searchModel.getPhotoAccountNo())
                    .photoNo(searchModel.getPhotoNo())
                    .imageFilePath(new ImageFilePath("aaaaaaaa/DSC" + photoNo + ".jpg"))
                    .build();
              })
          .when(photoDetailRepositoryImpl)
          .getPhotoDetail(any(PhotoDetailSearchModel.class));
      // 削除する写真はどのポートフォリオにも使用されていない
      doReturn(PortfolioDetailModelList.empty())
          .when(portfolioMstRepositoryImpl)
          .getPortfolioDetailListByPhoto(any(AccountNo.class), any(PhotoNo.class));

      List<PhotoDeleteModel> photoDeleteModelList = new ArrayList<PhotoDeleteModel>();
      photoDeleteModelList.add(
          PhotoDeleteModel.builder()
              .accountNo(new AccountNo(1L))
              .photoNo(new PhotoNo(1L))
              .imageFilePath(new ImageFilePath("クライアント送信値は無視される"))
              .build());
      photoDeleteModelList.add(
          PhotoDeleteModel.builder()
              .accountNo(new AccountNo(1L))
              .photoNo(new PhotoNo(2L))
              .imageFilePath(new ImageFilePath("クライアント送信値は無視される"))
              .build());

      PortfolioModelList result =
          photoServiceImpl.deletePhotos(PhotoDeleteModelList.of(photoDeleteModelList));
      assertTrue(result.isEmpty());
      verify(portfolioAggregateRepositoryImpl, never()).update(any(Portfolio.class));
      verify(photoAggregateRepositoryImpl, times(2)).delete(any(Photo.class));
      verify(fileRepositoryImpl, times(2)).delete(any(ImageFilePath.class));

      List<ImageFilePath> fileDeleteCaptureList = fileDeleteCaptor.getAllValues();
      assertEquals(new ImageFilePath("aaaaaaaa/DSC1.jpg"), fileDeleteCaptureList.get(0));
      assertEquals(new ImageFilePath("aaaaaaaa/DSC2.jpg"), fileDeleteCaptureList.get(1));

      List<Photo> photoCaptureList = photoCaptor.getAllValues();
      assertEquals(new AccountNo(1L), photoCaptureList.get(0).getAccountNo());
      assertEquals(1L, photoCaptureList.get(0).getPhotoNo().value());
      assertTrue(photoCaptureList.get(0).isDeleted());
      assertEquals(
          new ImageFilePath("aaaaaaaa/DSC1.jpg"),
          photoCaptureList.get(0).getImageFilePathForDelete());
      assertEquals(new AccountNo(1L), photoCaptureList.get(1).getAccountNo());
      assertEquals(2L, photoCaptureList.get(1).getPhotoNo().value());
      assertEquals(
          new ImageFilePath("aaaaaaaa/DSC2.jpg"),
          photoCaptureList.get(1).getImageFilePathForDelete());

      ArgumentCaptor<PhotoDeletedEvent> photoDeletedEventCaptor =
          ArgumentCaptor.forClass(PhotoDeletedEvent.class);
      verify(applicationEventPublisher, times(2)).publishEvent(photoDeletedEventCaptor.capture());
      List<PhotoDeletedEvent> photoDeletedEventCaptureList = photoDeletedEventCaptor.getAllValues();
      assertEquals(new AccountNo(1L), photoDeletedEventCaptureList.get(0).accountNo());
      assertEquals(1L, photoDeletedEventCaptureList.get(0).photoNo().value());
      assertEquals(new AccountNo(1L), photoDeletedEventCaptureList.get(1).accountNo());
      assertEquals(2L, photoDeletedEventCaptureList.get(1).photoNo().value());
    }

    @Test
    @Order(3)
    @DisplayName("正常系：削除した写真を使用しているポートフォリオから写真を除外し、公開中だったものだけを下書きに戻して返すこと")
    void deletePhotos_revert_published_portfolio() throws GalleryException {
      doReturn(
              PhotoDetailModel.builder()
                  .accountNo(new AccountNo(1L))
                  .photoNo(new PhotoNo(2L))
                  .imageFilePath(new ImageFilePath("1/2-abc.jpg"))
                  .build())
          .when(photoDetailRepositoryImpl)
          .getPhotoDetail(any(PhotoDetailSearchModel.class));
      doReturn(
              PortfolioDetailModelList.of(
                  List.of(
                      portfolioUsingPhotos(1L, PortfolioStatusEnum.PUBLISHED, 1L, 2L, 3L),
                      portfolioUsingPhotos(2L, PortfolioStatusEnum.DRAFT, 2L))))
          .when(portfolioMstRepositoryImpl)
          .getPortfolioDetailListByPhoto(new AccountNo(1L), new PhotoNo(2L));

      PortfolioModelList result =
          photoServiceImpl.deletePhotos(
              PhotoDeleteModelList.of(
                  List.of(
                      PhotoDeleteModel.builder()
                          .accountNo(new AccountNo(1L))
                          .photoNo(new PhotoNo(2L))
                          .imageFilePath(new ImageFilePath("1/2-abc.jpg"))
                          .build())));

      ArgumentCaptor<Portfolio> portfolioCaptor = ArgumentCaptor.forClass(Portfolio.class);
      verify(portfolioAggregateRepositoryImpl, times(2)).update(portfolioCaptor.capture());
      List<Portfolio> updatedPortfolios = portfolioCaptor.getAllValues();

      // 公開中だったポートフォリオ：写真2を除外して表示順を詰め、下書きに戻す
      Portfolio published = updatedPortfolios.get(0);
      assertEquals(new PortfolioNo(1L), published.getPortfolioNo());
      assertEquals(PortfolioStatusEnum.DRAFT, published.getDetail().getStatusKbn());
      assertEquals(
          List.of(new PhotoNo(1L), new PhotoNo(3L)),
          published.getDetail().getPortfolioPhotoModelList().stream()
              .map(PortfolioPhotoModel::getPhotoNo)
              .toList());
      assertEquals(
          List.of(new DisplayOrder(1), new DisplayOrder(2)),
          published.getDetail().getPortfolioPhotoModelList().stream()
              .map(PortfolioPhotoModel::getDisplayOrder)
              .toList());

      // 下書きだったポートフォリオ：写真を除外するが状態は下書きのまま
      Portfolio draft = updatedPortfolios.get(1);
      assertEquals(new PortfolioNo(2L), draft.getPortfolioNo());
      assertEquals(PortfolioStatusEnum.DRAFT, draft.getDetail().getStatusKbn());
      assertTrue(draft.getDetail().getPortfolioPhotoModelList().isEmpty());

      // 公開から下書きに戻したものだけを返す
      assertEquals(1, result.size());
      assertEquals(new PortfolioNo(1L), result.get(0).getPortfolioNo());
      assertEquals(new PortfolioTheme("テーマ1"), result.get(0).getTheme());
      assertEquals(PortfolioStatusEnum.DRAFT, result.get(0).getStatusKbn());
      assertEquals(new PhotoCount(2), result.get(0).getPhotoCount());
    }

    @Test
    @Order(4)
    @DisplayName("正常系：複数枚の写真の削除で同じポートフォリオが下書きに戻った場合、戻り値に重複して含めないこと")
    void deletePhotos_revert_without_duplicate() throws GalleryException {
      doAnswer(
              invocation -> {
                PhotoDetailSearchModel searchModel = invocation.getArgument(0);
                return PhotoDetailModel.builder()
                    .accountNo(searchModel.getPhotoAccountNo())
                    .photoNo(searchModel.getPhotoNo())
                    .imageFilePath(new ImageFilePath("1/" + searchModel.getPhotoNo().value()))
                    .build();
              })
          .when(photoDetailRepositoryImpl)
          .getPhotoDetail(any(PhotoDetailSearchModel.class));
      // 1枚目の削除で下書きに戻り、2枚目の削除時点では既に下書きになっている
      doReturn(
              PortfolioDetailModelList.of(
                  List.of(portfolioUsingPhotos(1L, PortfolioStatusEnum.PUBLISHED, 1L, 2L))))
          .when(portfolioMstRepositoryImpl)
          .getPortfolioDetailListByPhoto(new AccountNo(1L), new PhotoNo(1L));
      doReturn(
              PortfolioDetailModelList.of(
                  List.of(portfolioUsingPhotos(1L, PortfolioStatusEnum.DRAFT, 2L))))
          .when(portfolioMstRepositoryImpl)
          .getPortfolioDetailListByPhoto(new AccountNo(1L), new PhotoNo(2L));

      PortfolioModelList result =
          photoServiceImpl.deletePhotos(
              PhotoDeleteModelList.of(
                  List.of(
                      PhotoDeleteModel.builder()
                          .accountNo(new AccountNo(1L))
                          .photoNo(new PhotoNo(1L))
                          .imageFilePath(new ImageFilePath("1/1"))
                          .build(),
                      PhotoDeleteModel.builder()
                          .accountNo(new AccountNo(1L))
                          .photoNo(new PhotoNo(2L))
                          .imageFilePath(new ImageFilePath("1/2"))
                          .build())));

      verify(portfolioAggregateRepositoryImpl, times(2)).update(any(Portfolio.class));
      assertEquals(1, result.size());
      assertEquals(new PortfolioNo(1L), result.get(0).getPortfolioNo());
    }

    @Test
    @Order(5)
    @DisplayName("異常系：対象写真が存在しない場合、PhotoNotFoundExceptionをthrowする")
    void deletePhotos_PhotoNotFoundException() throws GalleryException {
      doThrow(PhotoNotFoundException.class)
          .when(photoDetailRepositoryImpl)
          .getPhotoDetail(any(PhotoDetailSearchModel.class));

      List<PhotoDeleteModel> photoDeleteModelList = new ArrayList<PhotoDeleteModel>();
      photoDeleteModelList.add(
          PhotoDeleteModel.builder()
              .accountNo(new AccountNo(1L))
              .photoNo(new PhotoNo(1L))
              .imageFilePath(new ImageFilePath("クライアント送信値は無視される"))
              .build());

      assertThrows(
          PhotoNotFoundException.class,
          () -> photoServiceImpl.deletePhotos(PhotoDeleteModelList.of(photoDeleteModelList)));

      verify(photoAggregateRepositoryImpl, never()).delete(any(Photo.class));
      verify(portfolioAggregateRepositoryImpl, never()).update(any(Portfolio.class));
      verify(fileRepositoryImpl, never()).delete(any(ImageFilePath.class));
      verify(applicationEventPublisher, never()).publishEvent(any());
    }

    @Test
    @Order(6)
    @DisplayName("正常系：削除対象の写真の取得は所有者本人として行うこと（管理者により非公開にされた写真も本人は削除できるようにするため）")
    void deletePhotos_lookupAsOwner() throws GalleryException {
      ArgumentCaptor<PhotoDetailSearchModel> searchModelCaptor =
          ArgumentCaptor.forClass(PhotoDetailSearchModel.class);
      doReturn(
              PhotoDetailModel.builder()
                  .accountNo(new AccountNo(1L))
                  .photoNo(new PhotoNo(1L))
                  .imageFilePath(new ImageFilePath("1/1-hidden.jpg"))
                  .build())
          .when(photoDetailRepositoryImpl)
          .getPhotoDetail(searchModelCaptor.capture());
      doReturn(PortfolioDetailModelList.empty())
          .when(portfolioMstRepositoryImpl)
          .getPortfolioDetailListByPhoto(any(AccountNo.class), any(PhotoNo.class));

      photoServiceImpl.deletePhotos(
          PhotoDeleteModelList.of(
              List.of(
                  PhotoDeleteModel.builder()
                      .accountNo(new AccountNo(1L))
                      .photoNo(new PhotoNo(1L))
                      .imageFilePath(new ImageFilePath("クライアント送信値は無視される"))
                      .build())));

      PhotoDetailSearchModel searchModel = searchModelCaptor.getValue();
      assertEquals(new AccountNo(1L), searchModel.getAccountNo());
      assertEquals(new AccountNo(1L), searchModel.getPhotoAccountNo());
      verify(photoAggregateRepositoryImpl).delete(any(Photo.class));
    }

    /**
     * 指定した写真を使用しているポートフォリオの詳細情報を生成する
     *
     * @param portfolioNo ポートフォリオ番号
     * @param statusKbn 公開状態区分
     * @param photoNos 表示順に並べた写真番号
     * @return {@link PortfolioDetailModel}
     */
    private PortfolioDetailModel portfolioUsingPhotos(
        Long portfolioNo, PortfolioStatusEnum statusKbn, Long... photoNos) {
      List<PortfolioPhotoModel> photos = new ArrayList<>();
      for (int i = 0; i < photoNos.length; i++) {
        photos.add(
            PortfolioPhotoModel.builder()
                .accountNo(new AccountNo(1L))
                .portfolioNo(new PortfolioNo(portfolioNo))
                .photoNo(new PhotoNo(photoNos[i]))
                .displayOrder(new DisplayOrder(i + 1))
                .photoSettings(TemplateSettings.empty())
                .build());
      }
      return PortfolioDetailModel.builder()
          .accountNo(new AccountNo(1L))
          .portfolioNo(new PortfolioNo(portfolioNo))
          .theme(new PortfolioTheme("テーマ" + portfolioNo))
          .description(new PortfolioDescription(""))
          .templateKbn(PortfolioTemplateEnum.FEATURE)
          .templateSettings(TemplateSettings.empty())
          .statusKbn(statusKbn)
          .portfolioPhotoModelList(PortfolioPhotoModelList.of(photos))
          .portfolioTagModelList(PortfolioTagModelList.empty())
          .build();
    }
  }

  @Nested
  @Order(5)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class isReachedUpperLimit {
    @Test
    @Order(1)
    @DisplayName("異常系：アカウント番号がnullの場合、NullPointerExceptionをthrowする")
    void isReachedUpperLimit_accountNo_is_null() {
      assertThrows(NullPointerException.class, () -> photoServiceImpl.isReachedUpperLimit(null));
      verify(photoQuotaPolicy, never())
          .isReached(any(AuthorityEnum.class), any(PhotoCount.class), any(PhotoUpperLimits.class));
    }

    @Test
    @Order(2)
    @DisplayName("正常系：PhotoQuotaPolicyの判定結果（上限に達している）をそのまま返すこと")
    void isReachedUpperLimit_reached() {
      AccountNo accountNo = new AccountNo(1L);
      AccountModel account = AccountModel.builder().authorityKbn(AuthorityEnum.MINI).build();
      doReturn(account).when(accountRepositoryImpl).getByAccountNo(accountNo);
      doReturn(10).when(photoMstRepositoryImpl).count(accountNo);
      doReturn(true)
          .when(photoQuotaPolicy)
          .isReached(eq(AuthorityEnum.MINI), eq(new PhotoCount(10)), any(PhotoUpperLimits.class));

      assertTrue(photoServiceImpl.isReachedUpperLimit(accountNo));
      verify(photoQuotaPolicy)
          .isReached(eq(AuthorityEnum.MINI), eq(new PhotoCount(10)), any(PhotoUpperLimits.class));
    }

    @Test
    @Order(3)
    @DisplayName("正常系：PhotoQuotaPolicyの判定結果（上限に達していない）をそのまま返すこと")
    void isReachedUpperLimit_not_reached() {
      AccountNo accountNo = new AccountNo(1L);
      AccountModel account = AccountModel.builder().authorityKbn(AuthorityEnum.NORMAL).build();
      doReturn(account).when(accountRepositoryImpl).getByAccountNo(accountNo);
      doReturn(999).when(photoMstRepositoryImpl).count(accountNo);
      doReturn(false)
          .when(photoQuotaPolicy)
          .isReached(
              eq(AuthorityEnum.NORMAL), eq(new PhotoCount(999)), any(PhotoUpperLimits.class));

      assertFalse(photoServiceImpl.isReachedUpperLimit(accountNo));
      verify(photoQuotaPolicy)
          .isReached(
              eq(AuthorityEnum.NORMAL), eq(new PhotoCount(999)), any(PhotoUpperLimits.class));
    }
  }

  @Nested
  @Order(6)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class getRemainingPhotoCount {
    @Test
    @Order(1)
    @DisplayName("異常系：アカウント番号がnullの場合、NullPointerExceptionをthrowする")
    void getRemainingPhotoCount_accountNo_is_null() {
      assertThrows(NullPointerException.class, () -> photoServiceImpl.getRemainingPhotoCount(null));
      verify(photoQuotaPolicy, never())
          .remainingCount(
              any(AuthorityEnum.class), any(PhotoCount.class), any(PhotoUpperLimits.class));
    }

    @Test
    @Order(2)
    @DisplayName("正常系：PhotoQuotaPolicyが算出した残り登録可能枚数をそのまま返すこと")
    void getRemainingPhotoCount_returns_remaining_count() {
      AccountNo accountNo = new AccountNo(1L);
      AccountModel account = AccountModel.builder().authorityKbn(AuthorityEnum.NORMAL).build();
      doReturn(account).when(accountRepositoryImpl).getByAccountNo(accountNo);
      doReturn(3).when(photoMstRepositoryImpl).count(accountNo);
      doReturn(97)
          .when(photoQuotaPolicy)
          .remainingCount(
              eq(AuthorityEnum.NORMAL), eq(new PhotoCount(3)), any(PhotoUpperLimits.class));

      assertEquals(97, photoServiceImpl.getRemainingPhotoCount(accountNo));
      verify(photoQuotaPolicy)
          .remainingCount(
              eq(AuthorityEnum.NORMAL), eq(new PhotoCount(3)), any(PhotoUpperLimits.class));
    }
  }

  @Nested
  @Order(7)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class getPhotoListForAdmin {
    @Test
    @Order(1)
    @DisplayName("正常系：ページング情報を組み立ててRepositoryに渡し、画像ファイルパスを署名付きURLへ差し替えて返すこと")
    void getPhotoListForAdmin_success() {
      doReturn(20).when(photoConfig).getPhotoCountPerPage();
      ArgumentCaptor<AdminPhotoGetModel> getModelCaptor =
          ArgumentCaptor.forClass(AdminPhotoGetModel.class);
      AdminPhotoModel adminPhotoModel =
          AdminPhotoModel.builder()
              .accountNo(new AccountNo(1L))
              .accountId(new AccountId("aaaaaaaa"))
              .accountName(new AccountName("テストユーザー"))
              .photoNo(new PhotoNo(3L))
              .photoJapaneseTitle(new PhotoJapaneseTitle("タイトル"))
              .imageFilePath(new ImageFilePath("1/3-abc.jpg"))
              .isHiddenByAdmin(new IsHiddenByAdmin(true))
              .createdAt(OffsetDateTime.parse("2026-11-01T10:00:00+09:00"))
              .build();
      doReturn(AdminPhotoPageModel.of(AdminPhotoModelList.of(List.of(adminPhotoModel)), true))
          .when(photoDetailRepositoryImpl)
          .getPhotoListForAdmin(getModelCaptor.capture());
      doReturn(new ImageFilePath("https://signed.example/1/3-abc.jpg"))
          .when(fileRepositoryImpl)
          .getPresignedUrl(new ImageFilePath("1/3-abc.jpg"));

      AdminPhotoPageModel actual =
          photoServiceImpl.getPhotoListForAdmin(
              AdminPhotoListGetModel.builder()
                  .accountId(new AccountId("aaaaaaaa"))
                  .isHiddenByAdmin(new IsHiddenByAdmin(true))
                  .pageNo(2)
                  .build());

      AdminPhotoGetModel getModel = getModelCaptor.getValue();
      assertEquals(new AccountId("aaaaaaaa"), getModel.getAccountId());
      assertEquals(new IsHiddenByAdmin(true), getModel.getIsHiddenByAdmin());
      assertEquals(21, getModel.getLimit());
      assertEquals(20, getModel.getOffset());

      assertTrue(actual.getIsLast());
      assertEquals(1, actual.getAdminPhotoModelList().size());
      AdminPhotoModel actualModel = actual.getAdminPhotoModelList().get(0);
      assertEquals(
          new ImageFilePath("https://signed.example/1/3-abc.jpg"), actualModel.getImageFilePath());
      assertEquals(new PhotoNo(3L), actualModel.getPhotoNo());
      assertTrue(actualModel.getIsHiddenByAdmin().value());
    }
  }

  @Nested
  @Order(8)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class changePhotoVisibilityByAdmin {
    @Test
    @Order(1)
    @DisplayName("正常系：非公開にする場合、管理者非公開フラグがtrueの写真集約を永続化すること")
    void changePhotoVisibilityByAdmin_hide() throws GalleryException {
      ArgumentCaptor<Photo> photoCaptor = ArgumentCaptor.forClass(Photo.class);
      doNothing().when(photoAggregateRepositoryImpl).changeVisibility(photoCaptor.capture());

      photoServiceImpl.changePhotoVisibilityByAdmin(createVisibilityChangeModel(true, "不適切な画像のため"));

      Photo photo = photoCaptor.getValue();
      assertEquals(new AccountNo(1L), photo.getAccountNo());
      assertEquals(new PhotoNo(3L), photo.getPhotoNo());
      assertTrue(photo.getHiddenByAdmin().value());
      assertEquals(new AccountNo(99L), photo.getModeratorAccountNo());
      assertEquals(new ModerationReason("不適切な画像のため"), photo.getModerationReason());
      // 画像ファイル（S3オブジェクト）は削除しない
      verify(fileRepositoryImpl, never()).delete(any(ImageFilePath.class));
    }

    @Test
    @Order(2)
    @DisplayName("正常系：非公開を解除する場合、管理者非公開フラグがfalseの写真集約を永続化すること")
    void changePhotoVisibilityByAdmin_unhide() throws GalleryException {
      ArgumentCaptor<Photo> photoCaptor = ArgumentCaptor.forClass(Photo.class);
      doNothing().when(photoAggregateRepositoryImpl).changeVisibility(photoCaptor.capture());

      photoServiceImpl.changePhotoVisibilityByAdmin(createVisibilityChangeModel(false, "誤判定だったため"));

      Photo photo = photoCaptor.getValue();
      assertFalse(photo.getHiddenByAdmin().value());
      assertEquals(new AccountNo(99L), photo.getModeratorAccountNo());
      assertEquals(new ModerationReason("誤判定だったため"), photo.getModerationReason());
    }

    @Test
    @Order(3)
    @DisplayName("異常系：写真が存在しない場合、PhotoNotFoundExceptionをthrowする")
    void changePhotoVisibilityByAdmin_PhotoNotFoundException() throws GalleryException {
      doThrow(PhotoNotFoundException.class)
          .when(photoAggregateRepositoryImpl)
          .changeVisibility(any(Photo.class));

      assertThrows(
          PhotoNotFoundException.class,
          () ->
              photoServiceImpl.changePhotoVisibilityByAdmin(
                  createVisibilityChangeModel(true, "不適切な画像のため")));
    }

    /**
     * 写真番号3（所有者のアカウント番号1）に対する、管理者（アカウント番号99）の公開状態変更Modelを生成する
     *
     * @param isHiddenByAdmin 非公開にする場合はtrue
     * @param reason 理由
     * @return {@link PhotoVisibilityChangeModel}
     */
    private PhotoVisibilityChangeModel createVisibilityChangeModel(
        boolean isHiddenByAdmin, String reason) {
      return PhotoVisibilityChangeModel.builder()
          .photoAccountNo(new AccountNo(1L))
          .photoNo(new PhotoNo(3L))
          .adminAccountNo(new AccountNo(99L))
          .isHiddenByAdmin(new IsHiddenByAdmin(isHiddenByAdmin))
          .reason(new ModerationReason(reason))
          .build();
    }
  }
}
