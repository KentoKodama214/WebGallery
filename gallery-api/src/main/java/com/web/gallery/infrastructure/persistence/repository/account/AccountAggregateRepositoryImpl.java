package com.web.gallery.infrastructure.persistence.repository.account;

import com.web.gallery.application.aggregate.Account;
import com.web.gallery.application.model.photo.PhotoNoList;
import com.web.gallery.application.repository.account.AccountAggregateRepository;
import com.web.gallery.infrastructure.persistence.dto.photo.PhotoDeletionDto;
import com.web.gallery.infrastructure.persistence.entity.account.AccountAuthorityCondition;
import com.web.gallery.infrastructure.persistence.entity.account.AccountCondition;
import com.web.gallery.infrastructure.persistence.entity.account.LoginHistoryCondition;
import com.web.gallery.infrastructure.persistence.entity.auth.PasskeyCredentialCondition;
import com.web.gallery.infrastructure.persistence.entity.auth.PasskeyUserHandleCondition;
import com.web.gallery.infrastructure.persistence.entity.auth.RecoveryCodeCondition;
import com.web.gallery.infrastructure.persistence.entity.auth.WebAuthnChallengeCondition;
import com.web.gallery.infrastructure.persistence.entity.common.LocationMstCondition;
import com.web.gallery.infrastructure.persistence.entity.inquiry.InquiryMstCondition;
import com.web.gallery.infrastructure.persistence.entity.inquiry.InquiryReplyMstCondition;
import com.web.gallery.infrastructure.persistence.entity.photo.FrameTemplateMstCondition;
import com.web.gallery.infrastructure.persistence.entity.photo.PhotoFavoriteCondition;
import com.web.gallery.infrastructure.persistence.entity.photo.PhotoListFilterLogCondition;
import com.web.gallery.infrastructure.persistence.entity.photo.PhotoModerationLogCondition;
import com.web.gallery.infrastructure.persistence.entity.photo.PhotoTagMstCondition;
import com.web.gallery.infrastructure.persistence.entity.photo.PhotoViewLogCondition;
import com.web.gallery.infrastructure.persistence.entity.photo.PortfolioMstCondition;
import com.web.gallery.infrastructure.persistence.entity.photo.PortfolioPhotoCondition;
import com.web.gallery.infrastructure.persistence.entity.photo.PortfolioTagMstCondition;
import com.web.gallery.infrastructure.persistence.entity.photo.PortfolioViewLogCondition;
import com.web.gallery.infrastructure.persistence.mapper.account.AccountAuthorityMapper;
import com.web.gallery.infrastructure.persistence.mapper.account.AccountMapper;
import com.web.gallery.infrastructure.persistence.mapper.account.LoginHistoryMapper;
import com.web.gallery.infrastructure.persistence.mapper.auth.PasskeyCredentialMapper;
import com.web.gallery.infrastructure.persistence.mapper.auth.PasskeyUserHandleMapper;
import com.web.gallery.infrastructure.persistence.mapper.auth.RecoveryCodeMapper;
import com.web.gallery.infrastructure.persistence.mapper.auth.RefreshTokenMapper;
import com.web.gallery.infrastructure.persistence.mapper.auth.WebAuthnChallengeMapper;
import com.web.gallery.infrastructure.persistence.mapper.common.LocationMstMapper;
import com.web.gallery.infrastructure.persistence.mapper.inquiry.InquiryMstMapper;
import com.web.gallery.infrastructure.persistence.mapper.inquiry.InquiryReplyMstMapper;
import com.web.gallery.infrastructure.persistence.mapper.photo.FrameTemplateMstMapper;
import com.web.gallery.infrastructure.persistence.mapper.photo.PhotoFavoriteMapper;
import com.web.gallery.infrastructure.persistence.mapper.photo.PhotoListFilterLogMapper;
import com.web.gallery.infrastructure.persistence.mapper.photo.PhotoModerationLogMapper;
import com.web.gallery.infrastructure.persistence.mapper.photo.PhotoMstMapper;
import com.web.gallery.infrastructure.persistence.mapper.photo.PhotoTagMstMapper;
import com.web.gallery.infrastructure.persistence.mapper.photo.PhotoViewLogMapper;
import com.web.gallery.infrastructure.persistence.mapper.photo.PortfolioMstMapper;
import com.web.gallery.infrastructure.persistence.mapper.photo.PortfolioPhotoMapper;
import com.web.gallery.infrastructure.persistence.mapper.photo.PortfolioTagMstMapper;
import com.web.gallery.infrastructure.persistence.mapper.photo.PortfolioViewLogMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;

/**
 * アカウント集約（{@link Account}）を永続化するRepositoryの実装クラス
 *
 * <p>お気に入り・写真タグ・写真マスタ・リフレッシュトークン・ロケーションマスタ・お問い合わせ・アカウント権限・
 * アカウントの各テーブルへの永続化を、アカウント削除というユースケース単位で整合性のある1操作としてまとめる。 他のRepositoryには依存せず、Mapperを直接操作する。
 *
 * <p>{@code common.account(account_no)}を参照する外部キーはいずれも{@code ON DELETE RESTRICT}であるため、
 * 参照元テーブルの削除漏れはアカウント本体の物理削除を外部キー違反で失敗させる。テーブル追加時は {@code
 * AccountAggregateRepositoryImplIntegrationTest}の参照元テーブル網羅テストが検出する。 例外は{@code
 * common.inquiry_reply_mst.admin_account_no}で、これは削除ではなく {@code
 * AccountServiceImpl#deleteAccount}が削除自体をブロックする（他ユーザーのお問い合わせから 回答本文だけが消えるのを避けるための業務ルール）。
 *
 * <p>外部キーを持たない「閲覧者側」のログ（{@code photo_view_log.account_no} / {@code
 * photo_list_filter_log.account_no}。未ログインを0で表すセンチネル値のためFKなし）は、
 * 所有者側の分析データを残したまま退会者の個人データだけを消すため、削除ではなく匿名化する
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class AccountAggregateRepositoryImpl implements AccountAggregateRepository {

  private final AccountMapper accountMapper;
  private final AccountAuthorityMapper accountAuthorityMapper;
  private final PhotoFavoriteMapper photoFavoriteMapper;
  private final PhotoTagMstMapper photoTagMstMapper;
  private final PhotoMstMapper photoMstMapper;
  private final RefreshTokenMapper refreshTokenMapper;
  private final PasskeyCredentialMapper passkeyCredentialMapper;
  private final PasskeyUserHandleMapper passkeyUserHandleMapper;
  private final WebAuthnChallengeMapper webAuthnChallengeMapper;
  private final RecoveryCodeMapper recoveryCodeMapper;
  private final LoginHistoryMapper loginHistoryMapper;
  private final PhotoListFilterLogMapper photoListFilterLogMapper;
  private final PhotoViewLogMapper photoViewLogMapper;
  private final PortfolioViewLogMapper portfolioViewLogMapper;
  private final PhotoModerationLogMapper photoModerationLogMapper;
  private final LocationMstMapper locationMstMapper;
  private final InquiryMstMapper inquiryMstMapper;
  private final InquiryReplyMstMapper inquiryReplyMstMapper;
  private final PortfolioMstMapper portfolioMstMapper;
  private final FrameTemplateMstMapper frameTemplateMstMapper;
  private final PortfolioPhotoMapper portfolioPhotoMapper;
  private final PortfolioTagMstMapper portfolioTagMstMapper;

  /**
   * アカウント集約を削除する
   *
   * @param account {@link Account}
   */
  @Override
  public void delete(Account account) {
    Long accountNo = account.getAccountNo().value();

    // 自分が登録したお気に入りを削除
    photoFavoriteMapper.delete(PhotoFavoriteCondition.byAccountNo(accountNo));

    // 自分の写真に対する他人のお気に入りを削除
    photoFavoriteMapper.delete(PhotoFavoriteCondition.byFavoritePhotoAccountNo(accountNo));

    // 写真タグを削除
    photoTagMstMapper.delete(PhotoTagMstCondition.byAccountNo(accountNo));

    // ポートフォリオ写真・ポートフォリオタグ・ポートフォリオ閲覧ログ・ポートフォリオを削除（ポートフォリオ写真は
    // 写真マスタを、ポートフォリオ写真・タグ・閲覧ログはポートフォリオを外部キー（ON DELETE RESTRICT）で参照するため、
    // 写真マスタ・アカウントの物理削除に先立って子テーブルから順に実施）
    portfolioPhotoMapper.delete(PortfolioPhotoCondition.byAccountNo(accountNo));
    portfolioTagMstMapper.delete(PortfolioTagMstCondition.byAccountNo(accountNo));
    portfolioViewLogMapper.delete(PortfolioViewLogCondition.byPortfolioAccountNo(accountNo));
    portfolioMstMapper.delete(PortfolioMstCondition.byAccountNo(accountNo));

    // 額縁テンプレートを削除（アカウントを外部キーで参照するため、アカウントの物理削除に先立って実施）
    frameTemplateMstMapper.delete(FrameTemplateMstCondition.byAccountNo(accountNo));

    // 写真詳細閲覧ログを削除（外部キー制約に抵触しないよう、写真マスタの物理削除に先立って実施）
    photoViewLogMapper.delete(PhotoViewLogCondition.byPhotoAccountNo(accountNo));

    // 自分の写真に対する管理者の非公開・解除の操作履歴を削除（外部キー制約に抵触しないよう、写真マスタの
    // 物理削除に先立って実施）。このアカウントが「管理者として」操作した履歴は外部キーを持たないため残す
    photoModerationLogMapper.delete(PhotoModerationLogCondition.byPhotoAccountNo(accountNo));

    // 写真マスタを物理削除し、削除時点で未削除だった写真番号を取得
    // SELECTとDELETEの間のTOCTOUギャップを無くすため単一SQLでアトミックに実施し、
    // 既に論理削除済みだった写真はイベントの重複発行を避けるため対象から除外する
    PhotoNoList deletedPhotoNoList =
        PhotoNoList.from(
            photoMstMapper.deletePhotosByAccountNo(accountNo).stream()
                .filter(dto -> !dto.getIsDeleted())
                .map(PhotoDeletionDto::getPhotoNo)
                .toList());
    account.recordDeletedPhotoNos(deletedPhotoNoList);

    // リフレッシュトークンを失効
    refreshTokenMapper.revokeAllByAccountNo(accountNo, accountNo);

    // パスキー・ユーザーハンドル・リカバリーコードを削除し、アカウントに紐づくチャレンジの残骸も消す
    // （チャレンジのaccount_noは認証用で0を取るため外部キーが無く、削除漏れが外部キー違反として検出されない）
    passkeyCredentialMapper.delete(PasskeyCredentialCondition.byAccountNo(accountNo));
    recoveryCodeMapper.delete(RecoveryCodeCondition.byAccountNo(accountNo));
    passkeyUserHandleMapper.delete(PasskeyUserHandleCondition.byAccountNo(accountNo));
    webAuthnChallengeMapper.delete(WebAuthnChallengeCondition.byAccountNo(accountNo));

    // ログイン履歴・写真一覧絞り込みログを削除（外部キー制約に抵触しないよう、アカウントの物理削除に先立って実施）
    loginHistoryMapper.delete(LoginHistoryCondition.byAccountNo(accountNo));
    photoListFilterLogMapper.delete(PhotoListFilterLogCondition.byPhotoAccountNo(accountNo));

    // 他人のギャラリー・ポートフォリオを閲覧した際に「閲覧者」として残したログを匿名化する。閲覧者の
    // アカウント番号は外部キーを持たない（未ログインを0で表すセンチネル値）ため放置しても削除は成功してしまい、
    // 退会後もIPアドレス等が他人の写真・ポートフォリオのログとして残り続ける
    photoViewLogMapper.anonymizeViewer(accountNo);
    photoListFilterLogMapper.anonymizeViewer(accountNo);
    portfolioViewLogMapper.anonymizeViewer(accountNo);

    // ロケーションマスタを削除（common.account への外部キーがON DELETE RESTRICTのため、
    // 残したままだとアカウント本体の物理削除が外部キー違反になる）
    locationMstMapper.delete(LocationMstCondition.byAccountNo(accountNo));

    // このアカウントが登録したお問い合わせに紐づく返信を削除する（inquiry_id 参照の解消）。
    // inquiry_reply_mst は inquiry_mst を ON DELETE RESTRICT で参照するため、お問い合わせ本体より先に消す。
    // このアカウントが「管理者として」投稿した返信（admin_account_no 参照）はここでは消さない。
    // 他ユーザーのお問い合わせスレッドから回答本文だけが消えてしまうため、
    // AccountServiceImpl#deleteAccount が削除自体をブロックしている
    inquiryReplyMstMapper.delete(InquiryReplyMstCondition.byInquiryAccountNo(accountNo));

    // お問い合わせ本体を削除（common.account への外部キーがON DELETE RESTRICTのため、
    // 残したままだとアカウント本体の物理削除が外部キー違反になる）
    inquiryMstMapper.delete(InquiryMstCondition.byAccountNo(accountNo));

    // アカウント権限を削除（外部キー制約に抵触しないよう、アカウントの物理削除に先立って実施）
    accountAuthorityMapper.delete(AccountAuthorityCondition.byAccountNo(accountNo));

    // アカウントを物理削除
    accountMapper.delete(AccountCondition.byAccountNo(accountNo));
  }
}
