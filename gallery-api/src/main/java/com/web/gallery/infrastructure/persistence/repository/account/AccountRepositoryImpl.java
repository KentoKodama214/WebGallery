package com.web.gallery.infrastructure.persistence.repository.account;

import com.web.gallery.application.model.account.AccountGetModel;
import com.web.gallery.application.model.account.AccountModel;
import com.web.gallery.application.model.account.AccountModelList;
import com.web.gallery.application.model.account.AccountPageModel;
import com.web.gallery.application.repository.account.AccountRepository;
import com.web.gallery.domain.enumeration.ErrorEnum;
import com.web.gallery.domain.exception.GalleryException;
import com.web.gallery.domain.model.account.AccountId;
import com.web.gallery.domain.model.account.AccountName;
import com.web.gallery.domain.model.account.AccountNo;
import com.web.gallery.domain.model.account.ActiveAdministratorAccountNos;
import com.web.gallery.domain.model.account.BirthDate;
import com.web.gallery.domain.model.account.BirthplacePrefectureKbnCode;
import com.web.gallery.domain.model.account.FreeMemo;
import com.web.gallery.domain.model.account.IsAdminLocked;
import com.web.gallery.domain.model.account.LastLoginDatetime;
import com.web.gallery.domain.model.account.LoginFailureCount;
import com.web.gallery.domain.model.account.ResidentPrefectureKbnCode;
import com.web.gallery.domain.model.common.IsDeleted;
import com.web.gallery.domain.model.common.UpdatedAt;
import com.web.gallery.infrastructure.persistence.dto.account.AccountDto;
import com.web.gallery.infrastructure.persistence.entity.account.Account;
import com.web.gallery.infrastructure.persistence.entity.account.AccountAuthority;
import com.web.gallery.infrastructure.persistence.entity.account.AccountAuthorityCondition;
import com.web.gallery.infrastructure.persistence.entity.account.AccountAuthorityUpdateTarget;
import com.web.gallery.infrastructure.persistence.entity.account.AccountCondition;
import com.web.gallery.infrastructure.persistence.entity.account.AccountUpdateTarget;
import com.web.gallery.infrastructure.persistence.mapper.account.AccountAuthorityMapper;
import com.web.gallery.infrastructure.persistence.mapper.account.AccountMapper;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;

/** アカウントデータを永続化するRepositoryの実装クラス */
@Slf4j
@Repository
@RequiredArgsConstructor
public class AccountRepositoryImpl implements AccountRepository {

  private final AccountMapper accountMapper;
  private final AccountAuthorityMapper accountAuthorityMapper;

  /**
   * Accountテーブルで該当するレコードを取得する
   *
   * @param accountNo アカウント番号
   * @return AccountModel {@link AccountModel}
   *     <p>取得できない場合はnullを返す
   */
  @Override
  public AccountModel getByAccountNo(AccountNo accountNo) {
    List<AccountDto> accountDtoList =
        accountMapper.select(AccountCondition.byAccountNo(accountNo.value()));
    return accountDtoList.isEmpty() ? null : toAccountModel(accountDtoList.getFirst());
  }

  /**
   * Accountテーブルで該当するレコードを取得する
   *
   * @param accountId アカウントId
   * @return AccountModel {@link AccountModel}
   *     <p>取得できない場合はnullを返す
   */
  @Override
  public AccountModel getByAccountId(AccountId accountId) {
    List<AccountDto> accountDtoList =
        accountMapper.select(AccountCondition.byAccountId(accountId.value()));
    return accountDtoList.isEmpty() ? null : toAccountModel(accountDtoList.getFirst());
  }

  /**
   * Accountテーブルへ登録する
   *
   * <p>{@code common.account}と{@code common.account_authority}へ、同一のアカウント番号で登録する
   *
   * @param accountModel {@link AccountModel}
   * @throws GalleryException 登録に失敗した場合
   */
  @Override
  public void regist(AccountModel accountModel) throws GalleryException {
    Long accountNo = accountMapper.nextAccountNo();
    Account account = Account.from(accountModel, accountNo);

    try {
      accountMapper.insert(account);
    } catch (DuplicateKeyException e) {
      log.warn("Account: Duplicate Key (AccountId: {})", accountModel.getAccountId().value(), e);
      throw ErrorEnum.FAIL_TO_REGIST_ACCOUNT.toException();
    }
    accountAuthorityMapper.insert(AccountAuthority.forRegist(accountNo));
  }

  /**
   * Accountテーブルで該当するレコードを更新する
   *
   * @param accountModel {@link AccountModel}
   * @throws GalleryException 更新に失敗した場合
   */
  @Override
  public void update(AccountModel accountModel) throws GalleryException {
    AccountCondition condition = AccountCondition.byAccountNo(accountModel.getAccountNo().value());
    AccountUpdateTarget target = AccountUpdateTarget.fromForUpdate(accountModel);

    try {
      if (accountMapper.update(condition, target) < 1) {
        log.warn("Account: Update Failed (AccountNo: {})", accountModel.getAccountNo().value());
        throw ErrorEnum.FAIL_TO_UPDATE_ACCOUNT.toException();
      }
    } catch (DuplicateKeyException e) {
      log.warn("Account: Duplicate Key (AccountNo: {})", accountModel.getAccountNo().value(), e);
      throw ErrorEnum.FAIL_TO_UPDATE_ACCOUNT.toException();
    }
  }

  /**
   * Accountテーブルのログイン失敗回数を更新する
   *
   * @param accountModel {@link AccountModel}
   * @throws GalleryException 更新に失敗した場合
   */
  @Override
  public void updateLoginFailureCount(AccountModel accountModel) throws GalleryException {
    AccountCondition condition = AccountCondition.byAccountNo(accountModel.getAccountNo().value());
    AccountUpdateTarget target = AccountUpdateTarget.fromForUpdateLoginFailure(accountModel);

    if (accountMapper.update(condition, target) < 1) {
      log.warn("Account: Update Failed (AccountNo: {})", accountModel.getAccountNo().value());
      throw ErrorEnum.FAIL_TO_UPDATE_ACCOUNT.toException();
    }
  }

  /**
   * Accountテーブルのログイン失敗回数をSQL側で原子的にインクリメントする
   *
   * @param accountNo アカウント番号
   * @throws GalleryException 更新に失敗した場合
   */
  @Override
  public void incrementLoginFailureCount(AccountNo accountNo) throws GalleryException {
    if (accountMapper.incrementLoginFailureCount(accountNo.value()) < 1) {
      log.warn("Account: Update Failed (AccountNo: {})", accountNo.value());
      throw ErrorEnum.FAIL_TO_UPDATE_ACCOUNT.toException();
    }
  }

  /**
   * AccountAuthorityテーブルの権限区分を更新する
   *
   * @param accountModel {@link AccountModel}
   * @throws GalleryException 更新に失敗した場合
   */
  @Override
  public void updateAuthority(AccountModel accountModel) throws GalleryException {
    AccountAuthorityCondition condition =
        AccountAuthorityCondition.byAccountNo(accountModel.getAccountNo().value());
    AccountAuthorityUpdateTarget target = AccountAuthorityUpdateTarget.fromForUpdate(accountModel);

    if (accountAuthorityMapper.update(condition, target) < 1) {
      log.warn(
          "AccountAuthority: Update Failed (AccountNo: {})", accountModel.getAccountNo().value());
      throw ErrorEnum.FAIL_TO_UPDATE_ACCOUNT.toException();
    }
  }

  /**
   * アカウントIDに該当するアカウントの存在有無をチェックする（新規登録用、除外なし）
   *
   * @param accountId アカウントID
   * @return true：存在する
   */
  @Override
  public Boolean isExistAccount(AccountId accountId) {
    return accountMapper.isExistAccount(AccountCondition.forExistCheck(null, accountId.value()));
  }

  /**
   * アカウントIDに該当するアカウントの存在有無をチェックする（更新用、自分自身を除外）
   *
   * @param accountNo 検索対象外のアカウント番号
   * @param accountId アカウントID
   * @return true：存在する
   */
  @Override
  public Boolean isExistAccount(AccountNo accountNo, AccountId accountId) {
    return accountMapper.isExistAccount(
        AccountCondition.forExistCheck(accountNo.value(), accountId.value()));
  }

  /**
   * アカウントの一覧を、ページング情報に従い取得する
   *
   * <p>最後のページかどうかを判定するため、DBからは1ページあたりの表示件数より1件多く取得し、 実際に返す件数が上限を超えていた場合は表示件数分のみに切り詰める
   *
   * @param accountGetModel {@link AccountGetModel}
   * @return {@link AccountPageModel}
   */
  @Override
  public AccountPageModel getAccountList(AccountGetModel accountGetModel) {
    List<AccountDto> accountDtoList =
        accountMapper.selectList(AccountCondition.forList(accountGetModel));

    Boolean isLast = accountDtoList.size() < accountGetModel.getLimit();
    List<AccountDto> pageAccountDtoList =
        isLast ? accountDtoList : accountDtoList.subList(0, accountGetModel.getLimit() - 1);

    return AccountPageModel.of(
        AccountModelList.of(pageAccountDtoList.stream().map(this::toAccountModel).toList()),
        isLast);
  }

  /**
   * 管理者用：削除済みを含む全アカウントの一覧を、ページング情報に従い取得する
   *
   * <p>最後のページかどうかを判定するため、DBからは1ページあたりの表示件数より1件多く取得し、 実際に返す件数が上限を超えていた場合は表示件数分のみに切り詰める
   *
   * @param accountGetModel {@link AccountGetModel}
   * @return {@link AccountPageModel}
   */
  @Override
  public AccountPageModel getAccountListForAdmin(AccountGetModel accountGetModel) {
    List<AccountDto> accountDtoList =
        accountMapper.selectList(AccountCondition.forAdminList(accountGetModel));

    Boolean isLast = accountDtoList.size() < accountGetModel.getLimit();
    List<AccountDto> pageAccountDtoList =
        isLast ? accountDtoList : accountDtoList.subList(0, accountGetModel.getLimit() - 1);

    return AccountPageModel.of(
        AccountModelList.of(pageAccountDtoList.stream().map(this::toAccountModel).toList()),
        isLast);
  }

  /**
   * Accountテーブルから該当するレコードを物理削除する
   *
   * <p>外部キー制約に抵触しないよう、account_authorityの削除を先に行う
   *
   * @param accountNo アカウント番号
   */
  @Override
  public void delete(AccountNo accountNo) {
    accountAuthorityMapper.delete(AccountAuthorityCondition.byAccountNo(accountNo.value()));
    accountMapper.delete(AccountCondition.byAccountNo(accountNo.value()));
  }

  /**
   * アカウントの行ロックを取得する（排他制御用）
   *
   * @param accountNo アカウント番号
   */
  @Override
  public void lockForUpdate(AccountNo accountNo) {
    accountMapper.lockAccount(accountNo.value());
  }

  /**
   * ログイン試行を同一アカウントIDで直列化するためのトランザクションレベルのアドバイザリロックを取得する
   *
   * @param accountId アカウントID
   */
  @Override
  public void lockForLoginAttempt(AccountId accountId) {
    accountMapper.lockForLoginAttempt(accountId.value());
  }

  /**
   * 有効な管理者の行ロックを取得し、そのアカウント番号一覧を返す
   *
   * @param failCount ログイン失敗回数の上限（この回数以上はロック中とみなす）
   * @return {@link ActiveAdministratorAccountNos}
   */
  @Override
  public ActiveAdministratorAccountNos lockActiveAdministrators(LoginFailureCount failCount) {
    return new ActiveAdministratorAccountNos(
        accountMapper.lockActiveAdministrators(failCount.value()).stream()
            .map(AccountNo::new)
            .toList());
  }

  /**
   * アカウントと権限区分を結合したAccountDtoからAccountModelを組み立てる
   *
   * @param dto {@link AccountDto}
   * @return {@link AccountModel}
   */
  private AccountModel toAccountModel(AccountDto dto) {
    return AccountModel.builder()
        .accountNo(new AccountNo(dto.getAccountNo()))
        .accountId(new AccountId(dto.getAccountId()))
        .accountName(new AccountName(dto.getAccountName()))
        .birthdate(dto.getBirthdate() != null ? new BirthDate(dto.getBirthdate()) : null)
        .sexKbn(dto.getSexKbn())
        .birthplacePrefectureKbnCode(
            dto.getBirthplacePrefectureKbnCode() != null
                ? new BirthplacePrefectureKbnCode(dto.getBirthplacePrefectureKbnCode())
                : null)
        .residentPrefectureKbnCode(
            dto.getResidentPrefectureKbnCode() != null
                ? new ResidentPrefectureKbnCode(dto.getResidentPrefectureKbnCode())
                : null)
        .freeMemo(dto.getFreeMemo() != null ? new FreeMemo(dto.getFreeMemo()) : null)
        .authorityKbn(dto.getAuthorityKbn())
        .lastLoginDatetime(
            dto.getLastLoginDatetime() != null
                ? new LastLoginDatetime(dto.getLastLoginDatetime())
                : null)
        .loginFailureCount(
            dto.getLoginFailureCount() != null
                ? new LoginFailureCount(dto.getLoginFailureCount())
                : null)
        .isAdminLocked(
            dto.getIsAdminLocked() != null ? new IsAdminLocked(dto.getIsAdminLocked()) : null)
        .updatedAt(dto.getUpdatedAt() != null ? new UpdatedAt(dto.getUpdatedAt()) : null)
        .isDeleted(new IsDeleted(dto.getIsDeleted()))
        .build();
  }
}
