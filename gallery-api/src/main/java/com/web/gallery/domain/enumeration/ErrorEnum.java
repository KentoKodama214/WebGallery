package com.web.gallery.domain.enumeration;

import com.web.gallery.domain.constant.MessageConst;
import com.web.gallery.domain.exception.BadRequestException;
import com.web.gallery.domain.exception.FavoriteNotFoundException;
import com.web.gallery.domain.exception.FileDuplicateException;
import com.web.gallery.domain.exception.ForbiddenAccountException;
import com.web.gallery.domain.exception.FrameTemplateNotFoundException;
import com.web.gallery.domain.exception.GalleryException;
import com.web.gallery.domain.exception.InquiryNotFoundException;
import com.web.gallery.domain.exception.PasskeyNotFoundException;
import com.web.gallery.domain.exception.PhotoNotAdditableException;
import com.web.gallery.domain.exception.PhotoNotFoundException;
import com.web.gallery.domain.exception.PortfolioNotFoundException;
import com.web.gallery.domain.exception.RegistFailureException;
import com.web.gallery.domain.exception.SystemException;
import com.web.gallery.domain.exception.UpdateFailureException;
import lombok.Getter;

/** エラーに関する情報を管理するEnumクラス */
@Getter
public enum ErrorEnum {
  /**
   * エラーコード：E-A-0001
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_NOT_AUTHORIZED_TO_ADMIN}
   */
  NOT_AUTHORIZED_TO_ADMIN("E-A-0001", MessageConst.ERR_NOT_AUTHORIZED_TO_ADMIN) {
    @Override
    public GalleryException toException() {
      return new ForbiddenAccountException(this);
    }
  },

  /**
   * エラーコード：E-C-0000
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_INVALID_INPUT}
   */
  INVALID_INPUT("E-C-0000", MessageConst.ERR_INVALID_INPUT) {
    @Override
    public GalleryException toException() {
      return new BadRequestException(this);
    }
  },

  /**
   * エラーコード：E-C-0001
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_FAIL_TO_REGIST_ACCOUNT}
   */
  FAIL_TO_REGIST_ACCOUNT("E-C-0001", MessageConst.ERR_FAIL_TO_REGIST_ACCOUNT) {
    @Override
    public GalleryException toException() {
      return new RegistFailureException(this);
    }
  },

  /**
   * エラーコード：E-C-0002
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_FAIL_TO_UPDATE_ACCOUNT}
   */
  FAIL_TO_UPDATE_ACCOUNT("E-C-0002", MessageConst.ERR_FAIL_TO_UPDATE_ACCOUNT) {
    @Override
    public GalleryException toException() {
      return new UpdateFailureException(this);
    }
  },

  /**
   * エラーコード：E-C-0003
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_NOT_AUTHORIZED_TO_EDIT_ACCOUNT}
   */
  NOT_AUTHORIZED_TO_EDIT_ACCOUNT("E-C-0003", MessageConst.ERR_NOT_AUTHORIZED_TO_EDIT_ACCOUNT) {
    @Override
    public GalleryException toException() {
      return new ForbiddenAccountException(this);
    }
  },

  /**
   * エラーコード：E-C-0004
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_FAIL_TO_DELETE_ACCOUNT}
   */
  FAIL_TO_DELETE_ACCOUNT("E-C-0004", MessageConst.ERR_FAIL_TO_DELETE_ACCOUNT) {
    @Override
    public GalleryException toException() {
      return new UpdateFailureException(this);
    }
  },

  /**
   * エラーコード：E-C-0005
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_REAUTHENTICATION_FAILED}
   *
   * <p>重要操作の前のパスキーによる本人確認（再認証）に失敗した場合。失敗理由はログにのみ出し、クライアントへは区別して返さない
   */
  REAUTHENTICATION_FAILED("E-C-0005", MessageConst.ERR_REAUTHENTICATION_FAILED) {
    @Override
    public GalleryException toException() {
      return new ForbiddenAccountException(this);
    }
  },

  /**
   * エラーコード：E-C-0006
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_CANNOT_DELETE_ACCOUNT_WITH_ADMIN_REPLY}
   *
   * <p>管理者として他ユーザーのお問い合わせへ投稿した返信が残っているアカウントは削除できない。 返信を巻き込んで削除すると、無関係な第三者のお問い合わせスレッドから回答本文だけが消え、
   * お問い合わせのステータス（回答済み）と実データが食い違ってしまうため、業務ルールとして禁止する
   */
  CANNOT_DELETE_ACCOUNT_WITH_ADMIN_REPLY(
      "E-C-0006", MessageConst.ERR_CANNOT_DELETE_ACCOUNT_WITH_ADMIN_REPLY) {
    @Override
    public GalleryException toException() {
      return new BadRequestException(this);
    }
  },

  /**
   * エラーコード：E-C-0007
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_PASSKEY_NOT_FOUND}
   */
  PASSKEY_NOT_FOUND("E-C-0007", MessageConst.ERR_PASSKEY_NOT_FOUND) {
    @Override
    public GalleryException toException() {
      return new PasskeyNotFoundException(this);
    }
  },

  /**
   * エラーコード：E-C-0008
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_INVALID_PASSKEY_REGISTRATION}
   *
   * <p>チャレンジの期限切れ・使用済み、origin・RP IDの不一致、ユーザー検証の欠如、署名の不正など、
   * 登録レスポンスの検証に失敗した場合。失敗理由はログにのみ出し、クライアントへは区別して返さない
   */
  INVALID_PASSKEY_REGISTRATION("E-C-0008", MessageConst.ERR_INVALID_PASSKEY_REGISTRATION) {
    @Override
    public GalleryException toException() {
      return new BadRequestException(this);
    }
  },

  /**
   * エラーコード：E-C-0009
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_DUPLICATE_PASSKEY}
   */
  DUPLICATE_PASSKEY("E-C-0009", MessageConst.ERR_DUPLICATE_PASSKEY) {
    @Override
    public GalleryException toException() {
      return new RegistFailureException(this);
    }
  },

  /**
   * エラーコード：E-C-0010
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_REACHED_PASSKEY_LIMIT}
   */
  REACHED_PASSKEY_LIMIT("E-C-0010", MessageConst.ERR_REACHED_PASSKEY_LIMIT) {
    @Override
    public GalleryException toException() {
      return new BadRequestException(this);
    }
  },

  /**
   * エラーコード：E-C-0011
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_CANNOT_DELETE_LAST_PASSKEY}
   *
   * <p>パスキーがログインの唯一の手段のため、最後の1件は削除させない（リカバリーコードしかログイン手段が残らなくなるのを防ぐ）
   */
  CANNOT_DELETE_LAST_PASSKEY("E-C-0011", MessageConst.ERR_CANNOT_DELETE_LAST_PASSKEY) {
    @Override
    public GalleryException toException() {
      return new BadRequestException(this);
    }
  },

  /**
   * エラーコード：E-C-0012
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_DUPLICATE_ACCOUNT_ID}
   */
  DUPLICATE_ACCOUNT_ID("E-C-0012", MessageConst.ERR_DUPLICATE_ACCOUNT_ID) {
    @Override
    public GalleryException toException() {
      return new RegistFailureException(this);
    }
  },

  /**
   * エラーコード：E-C-0013
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_CANNOT_LOCK_OR_DEMOTE_OWN_ACCOUNT}
   *
   * <p>管理者が自分自身をロック・降格すると、自分の操作で管理画面を使えなくなるため禁止する
   */
  CANNOT_LOCK_OR_DEMOTE_OWN_ACCOUNT(
      "E-C-0013", MessageConst.ERR_CANNOT_LOCK_OR_DEMOTE_OWN_ACCOUNT) {
    @Override
    public GalleryException toException() {
      return new BadRequestException(this);
    }
  },

  /**
   * エラーコード：E-C-0014
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_CANNOT_REMOVE_LAST_ADMINISTRATOR}
   *
   * <p>ロック・降格・退会によって有効な管理者が0人になると、ロック解除や権限付与ができなくなり、 DBを直接操作しない限り復旧できなくなるため禁止する
   */
  CANNOT_REMOVE_LAST_ADMINISTRATOR("E-C-0014", MessageConst.ERR_CANNOT_REMOVE_LAST_ADMINISTRATOR) {
    @Override
    public GalleryException toException() {
      return new BadRequestException(this);
    }
  },

  /**
   * エラーコード：E-I-0001
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_FAIL_TO_REGIST_INQUIRY}
   */
  FAIL_TO_REGIST_INQUIRY("E-I-0001", MessageConst.ERR_FAIL_TO_REGIST_INQUIRY) {
    @Override
    public GalleryException toException() {
      return new RegistFailureException(this);
    }
  },

  /**
   * エラーコード：E-I-0002
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_FAIL_TO_REPLY_INQUIRY}
   */
  FAIL_TO_REPLY_INQUIRY("E-I-0002", MessageConst.ERR_FAIL_TO_REPLY_INQUIRY) {
    @Override
    public GalleryException toException() {
      return new RegistFailureException(this);
    }
  },

  /**
   * エラーコード：E-I-0003
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_INQUIRY_NOT_FOUND}
   */
  INQUIRY_NOT_FOUND("E-I-0003", MessageConst.ERR_INQUIRY_NOT_FOUND) {
    @Override
    public GalleryException toException() {
      return new InquiryNotFoundException(this);
    }
  },

  /**
   * エラーコード：E-I-0004
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_NOT_AUTHORIZED_TO_VIEW_INQUIRY}
   */
  NOT_AUTHORIZED_TO_VIEW_INQUIRY("E-I-0004", MessageConst.ERR_NOT_AUTHORIZED_TO_VIEW_INQUIRY) {
    @Override
    public GalleryException toException() {
      return new ForbiddenAccountException(this);
    }
  },

  /**
   * エラーコード：E-I-0005
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_FAIL_TO_WITHDRAW_INQUIRY}
   */
  FAIL_TO_WITHDRAW_INQUIRY("E-I-0005", MessageConst.ERR_FAIL_TO_WITHDRAW_INQUIRY) {
    @Override
    public GalleryException toException() {
      return new UpdateFailureException(this);
    }
  },

  /**
   * エラーコード：E-I-0006
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_CANNOT_REPLY_TO_WITHDRAWN_INQUIRY}
   */
  CANNOT_REPLY_TO_WITHDRAWN_INQUIRY(
      "E-I-0006", MessageConst.ERR_CANNOT_REPLY_TO_WITHDRAWN_INQUIRY) {
    @Override
    public GalleryException toException() {
      return new BadRequestException(this);
    }
  },

  /**
   * エラーコード：E-P-0001
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_FAIL_TO_REGIST_PHOTO}
   */
  FAIL_TO_REGIST_PHOTO("E-P-0001", MessageConst.ERR_FAIL_TO_REGIST_PHOTO) {
    @Override
    public GalleryException toException() {
      return new RegistFailureException(this);
    }
  },

  /**
   * エラーコード：E-P-0002
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_FAIL_TO_UPDATE_PHOTO}
   */
  FAIL_TO_UPDATE_PHOTO("E-P-0002", MessageConst.ERR_FAIL_TO_UPDATE_PHOTO) {
    @Override
    public GalleryException toException() {
      return new UpdateFailureException(this);
    }
  },

  /**
   * エラーコード：E-P-0003
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_FAIL_TO_DELETE_PHOTO}
   */
  FAIL_TO_DELETE_PHOTO("E-P-0003", MessageConst.ERR_FAIL_TO_DELETE_PHOTO) {
    @Override
    public GalleryException toException() {
      return new UpdateFailureException(this);
    }
  },

  /**
   * エラーコード：E-P-0004
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_FAIL_TO_REGIST_PHOTO_TAG}
   */
  FAIL_TO_REGIST_PHOTO_TAG("E-P-0004", MessageConst.ERR_FAIL_TO_REGIST_PHOTO_TAG) {
    @Override
    public GalleryException toException() {
      return new RegistFailureException(this);
    }
  },

  /**
   * エラーコード：E-P-0005
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_FAIL_TO_REGIST_FAVORITE}
   */
  FAIL_TO_REGIST_FAVORITE("E-P-0005", MessageConst.ERR_FAIL_TO_REGIST_FAVORITE) {
    @Override
    public GalleryException toException() {
      return new RegistFailureException(this);
    }
  },

  /**
   * エラーコード：E-P-0006
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_FAIL_TO_CANCEL_FAVORITE}
   */
  FAIL_TO_CANCEL_FAVORITE("E-P-0006", MessageConst.ERR_FAIL_TO_CANCEL_FAVORITE) {
    @Override
    public GalleryException toException() {
      return new UpdateFailureException(this);
    }
  },

  /**
   * エラーコード：E-P-0007
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_DUPLICATE_PHOTO_FILE}
   */
  DUPLICATE_PHOTO_FILE("E-P-0007", MessageConst.ERR_DUPLICATE_PHOTO_FILE) {
    @Override
    public GalleryException toException() {
      return new FileDuplicateException(this);
    }
  },

  /**
   * エラーコード：E-P-0008
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_NOT_AUTHORIZED_TO_EDIT_PHOTO}
   */
  NOT_AUTHORIZED_TO_EDIT_PHOTO("E-P-0008", MessageConst.ERR_NOT_AUTHORIZED_TO_EDIT_PHOTO) {
    @Override
    public GalleryException toException() {
      return new ForbiddenAccountException(this);
    }
  },

  /**
   * エラーコード：E-P-0009
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_PHOTO_NOT_FOUND}
   */
  PHOTO_NOT_FOUND("E-P-0009", MessageConst.ERR_PHOTO_NOT_FOUND) {
    @Override
    public GalleryException toException() {
      return new PhotoNotFoundException(this);
    }
  },

  /**
   * エラーコード：E-P-0010
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_REACHED_REGISTRATION_LIMIT}
   */
  REACHED_REGISTRATION_LIMIT("E-P-0010", MessageConst.ERR_REACHED_REGISTRATION_LIMIT) {
    @Override
    public GalleryException toException() {
      return new PhotoNotAdditableException(this);
    }
  },

  /**
   * エラーコード：E-P-0011
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_INVALID_PHOTO_FILE_EXTENSION}
   */
  INVALID_PHOTO_FILE_EXTENSION("E-P-0011", MessageConst.ERR_INVALID_PHOTO_FILE_EXTENSION) {
    @Override
    public GalleryException toException() {
      return new BadRequestException(this);
    }
  },

  /**
   * エラーコード：E-P-0012
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_IMAGE_FILE_REQUIRED}
   */
  IMAGE_FILE_REQUIRED("E-P-0012", MessageConst.ERR_IMAGE_FILE_REQUIRED) {
    @Override
    public GalleryException toException() {
      return new BadRequestException(this);
    }
  },

  /**
   * エラーコード：E-P-0013
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_UNSUPPORTED_IMAGE_CONTENT_TYPE}
   */
  UNSUPPORTED_IMAGE_CONTENT_TYPE("E-P-0013", MessageConst.ERR_UNSUPPORTED_IMAGE_CONTENT_TYPE) {
    @Override
    public GalleryException toException() {
      return new BadRequestException(this);
    }
  },

  /**
   * エラーコード：E-P-0014
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_INVALID_IMAGE_SIGNATURE}
   */
  INVALID_IMAGE_SIGNATURE("E-P-0014", MessageConst.ERR_INVALID_IMAGE_SIGNATURE) {
    @Override
    public GalleryException toException() {
      return new BadRequestException(this);
    }
  },

  /**
   * エラーコード：E-P-0015
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_IMAGE_FILE_SIZE_EXCEEDED}
   */
  IMAGE_FILE_SIZE_EXCEEDED("E-P-0015", MessageConst.ERR_IMAGE_FILE_SIZE_EXCEEDED) {
    @Override
    public GalleryException toException() {
      return new BadRequestException(this);
    }
  },

  /**
   * エラーコード：E-P-0016
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_FAVORITE_NOT_FOUND}
   */
  FAVORITE_NOT_FOUND("E-P-0016", MessageConst.ERR_FAVORITE_NOT_FOUND) {
    @Override
    public GalleryException toException() {
      return new FavoriteNotFoundException(this);
    }
  },

  /**
   * エラーコード：E-P-0017
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_LOCATION_NOT_FOUND}
   */
  LOCATION_NOT_FOUND("E-P-0017", MessageConst.ERR_LOCATION_NOT_FOUND) {
    @Override
    public GalleryException toException() {
      return new BadRequestException(this);
    }
  },

  /**
   * エラーコード：E-P-0018
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_FAIL_TO_REGIST_LOCATION}
   */
  FAIL_TO_REGIST_LOCATION("E-P-0018", MessageConst.ERR_FAIL_TO_REGIST_LOCATION) {
    @Override
    public GalleryException toException() {
      return new RegistFailureException(this);
    }
  },

  /**
   * エラーコード：E-P-0019
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_NOT_AUTHORIZED_TO_EDIT_PORTFOLIO}
   */
  NOT_AUTHORIZED_TO_EDIT_PORTFOLIO("E-P-0019", MessageConst.ERR_NOT_AUTHORIZED_TO_EDIT_PORTFOLIO) {
    @Override
    public GalleryException toException() {
      return new ForbiddenAccountException(this);
    }
  },

  /**
   * エラーコード：E-P-0020
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_PORTFOLIO_NOT_FOUND}
   */
  PORTFOLIO_NOT_FOUND("E-P-0020", MessageConst.ERR_PORTFOLIO_NOT_FOUND) {
    @Override
    public GalleryException toException() {
      return new PortfolioNotFoundException(this);
    }
  },

  /**
   * エラーコード：E-P-0021
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_INVALID_PORTFOLIO_SETTINGS}
   */
  INVALID_PORTFOLIO_SETTINGS("E-P-0021", MessageConst.ERR_INVALID_PORTFOLIO_SETTINGS) {
    @Override
    public GalleryException toException() {
      return new BadRequestException(this);
    }
  },

  /**
   * エラーコード：E-P-0022
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_PORTFOLIO_PHOTO_NOT_AVAILABLE}
   */
  PORTFOLIO_PHOTO_NOT_AVAILABLE("E-P-0022", MessageConst.ERR_PORTFOLIO_PHOTO_NOT_AVAILABLE) {
    @Override
    public GalleryException toException() {
      return new BadRequestException(this);
    }
  },

  /**
   * エラーコード：E-P-0023
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_PORTFOLIO_NOT_PUBLISHABLE}
   */
  PORTFOLIO_NOT_PUBLISHABLE("E-P-0023", MessageConst.ERR_PORTFOLIO_NOT_PUBLISHABLE) {
    @Override
    public GalleryException toException() {
      return new BadRequestException(this);
    }
  },

  /**
   * エラーコード：E-P-0024
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_FAIL_TO_REGIST_PORTFOLIO}
   */
  FAIL_TO_REGIST_PORTFOLIO("E-P-0024", MessageConst.ERR_FAIL_TO_REGIST_PORTFOLIO) {
    @Override
    public GalleryException toException() {
      return new RegistFailureException(this);
    }
  },

  /**
   * エラーコード：E-P-0025
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_FAIL_TO_UPDATE_PORTFOLIO}
   */
  FAIL_TO_UPDATE_PORTFOLIO("E-P-0025", MessageConst.ERR_FAIL_TO_UPDATE_PORTFOLIO) {
    @Override
    public GalleryException toException() {
      return new UpdateFailureException(this);
    }
  },

  /**
   * エラーコード：E-P-0026
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_REACHED_PORTFOLIO_LIMIT}
   */
  REACHED_PORTFOLIO_LIMIT("E-P-0026", MessageConst.ERR_REACHED_PORTFOLIO_LIMIT) {
    @Override
    public GalleryException toException() {
      return new BadRequestException(this);
    }
  },

  /**
   * エラーコード：E-P-0027
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_NOT_AUTHORIZED_TO_EDIT_FRAME_TEMPLATE}
   */
  NOT_AUTHORIZED_TO_EDIT_FRAME_TEMPLATE(
      "E-P-0027", MessageConst.ERR_NOT_AUTHORIZED_TO_EDIT_FRAME_TEMPLATE) {
    @Override
    public GalleryException toException() {
      return new ForbiddenAccountException(this);
    }
  },

  /**
   * エラーコード：E-P-0028
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_FRAME_TEMPLATE_NOT_FOUND}
   */
  FRAME_TEMPLATE_NOT_FOUND("E-P-0028", MessageConst.ERR_FRAME_TEMPLATE_NOT_FOUND) {
    @Override
    public GalleryException toException() {
      return new FrameTemplateNotFoundException(this);
    }
  },

  /**
   * エラーコード：E-P-0029
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_INVALID_FRAME_DEFINITION}
   */
  INVALID_FRAME_DEFINITION("E-P-0029", MessageConst.ERR_INVALID_FRAME_DEFINITION) {
    @Override
    public GalleryException toException() {
      return new BadRequestException(this);
    }
  },

  /**
   * エラーコード：E-P-0030
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_REACHED_FRAME_TEMPLATE_LIMIT}
   */
  REACHED_FRAME_TEMPLATE_LIMIT("E-P-0030", MessageConst.ERR_REACHED_FRAME_TEMPLATE_LIMIT) {
    @Override
    public GalleryException toException() {
      return new BadRequestException(this);
    }
  },

  /**
   * エラーコード：E-P-0031
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_FAIL_TO_REGIST_FRAME_TEMPLATE}
   */
  FAIL_TO_REGIST_FRAME_TEMPLATE("E-P-0031", MessageConst.ERR_FAIL_TO_REGIST_FRAME_TEMPLATE) {
    @Override
    public GalleryException toException() {
      return new RegistFailureException(this);
    }
  },

  /**
   * エラーコード：E-P-0032
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_FAIL_TO_UPDATE_FRAME_TEMPLATE}
   */
  FAIL_TO_UPDATE_FRAME_TEMPLATE("E-P-0032", MessageConst.ERR_FAIL_TO_UPDATE_FRAME_TEMPLATE) {
    @Override
    public GalleryException toException() {
      return new UpdateFailureException(this);
    }
  },

  /**
   * エラーコード：E-S-0001
   *
   * <p>エラーメッセージ：{@value MessageConst#ERR_SYSTEM_ERROR}
   */
  SYSTEM_ERROR("E-S-0001", MessageConst.ERR_SYSTEM_ERROR) {
    @Override
    public GalleryException toException() {
      return new SystemException(this);
    }
  };

  /** エラーコード */
  private final String errorCode;

  /** エラーメッセージ */
  private final String errorMessage;

  ErrorEnum(String errorCode, String errorMessage) {
    this.errorCode = errorCode;
    this.errorMessage = errorMessage;
  }

  /**
   * このエラーに対応する例外を生成する
   *
   * @return 生成された例外
   */
  public abstract GalleryException toException();
}
