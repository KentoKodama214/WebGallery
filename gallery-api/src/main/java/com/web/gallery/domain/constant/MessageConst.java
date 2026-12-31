package com.web.gallery.domain.constant;

/** メッセージを管理するクラス */
public final class MessageConst {
  // Info
  public static final String REGIST_FAVORITE = "お気に入りに追加しました。";
  public static final String CANCEL_FAVORITE = "お気に入りを解除しました。";
  public static final String REGIST_PHOTO = "写真登録が完了しました。";
  public static final String DELETE_PHOTO = "写真削除が完了しました。";
  public static final String REGIST_INQUIRY = "お問い合わせを受け付けました。";
  public static final String REPLY_INQUIRY = "返信を送信しました。";
  public static final String WITHDRAW_INQUIRY = "お問い合わせを取り下げました。";
  public static final String MARK_INQUIRY_AS_READ = "お問い合わせを既読にしました。";
  public static final String REGIST_PORTFOLIO = "ポートフォリオを登録しました。";
  public static final String UPDATE_PORTFOLIO = "ポートフォリオを更新しました。";
  public static final String DELETE_PORTFOLIO = "ポートフォリオを削除しました。";
  public static final String PUBLISH_PORTFOLIO = "ポートフォリオを公開しました。";
  public static final String UNPUBLISH_PORTFOLIO = "ポートフォリオを下書きに戻しました。";
  public static final String UPDATE_PORTFOLIO_DISPLAY_ORDER = "ポートフォリオの並び順を更新しました。";
  public static final String REGIST_FRAME_TEMPLATE = "額縁テンプレートを登録しました。";
  public static final String UPDATE_FRAME_TEMPLATE = "額縁テンプレートを更新しました。";
  public static final String DELETE_FRAME_TEMPLATE = "額縁テンプレートを削除しました。";

  /** 写真削除に伴いポートフォリオを下書きに戻した場合のメッセージ。{@code %s}には下書きに戻したポートフォリオのテーマを「、」区切りで埋め込む */
  public static final String DELETE_PHOTO_WITH_REVERTED_PORTFOLIO =
      "写真削除が完了しました。この写真を使用していたポートフォリオ（%s）を下書きに戻しました。内容を確認して公開してください。";

  /**
   * 写真の更新（撮影場所の削除・位置情報の非公開化）に伴い、地図に表示できる写真がなくなった地図型のポートフォリオを下書きに戻した場合のメッセージ。 {@code
   * %s}には下書きに戻したポートフォリオのテーマを「、」区切りで埋め込む
   */
  public static final String UPDATE_PHOTO_WITH_REVERTED_PORTFOLIO =
      "写真を保存しました。地図に表示できる写真がなくなったため、地図型のポートフォリオ（%s）を下書きに戻しました。撮影場所を確認して公開してください。";

  // Warning
  public static final String USER_NOT_FOUND = "ユーザーが見つかりません。";

  // Error
  public static final String ERR_INVALID_INPUT = "入力内容に誤りがあります。再度入力してください。";
  public static final String ERR_FAIL_TO_REGIST_ACCOUNT = "アカウント登録でエラーが発生しました。登録をやり直してください。";
  public static final String ERR_FAIL_TO_UPDATE_ACCOUNT = "アカウント更新でエラーが発生しました。更新をやり直してください。";
  public static final String ERR_NOT_AUTHORIZED_TO_EDIT_ACCOUNT = "アカウントを編集する権限がありません。";
  public static final String ERR_REAUTHENTICATION_FAILED = "パスキーによる本人確認に失敗しました。";
  public static final String ERR_CANNOT_DELETE_ACCOUNT_WITH_ADMIN_REPLY =
      "管理者として投稿したお問い合わせ返信が残っているため、アカウントを削除できません。運営へお問い合わせください。";
  public static final String ERR_FAIL_TO_REGIST_PHOTO = "写真登録でエラーが発生しました。登録をやり直してください。";
  public static final String ERR_FAIL_TO_UPDATE_PHOTO = "写真更新でエラーが発生しました。更新をやり直してください。";
  public static final String ERR_FAIL_TO_DELETE_PHOTO = "写真削除でエラーが発生しました。削除をやり直してください。";
  public static final String ERR_NOT_AUTHORIZED_TO_EDIT_PHOTO = "写真を登録・編集する権限がありません。";
  public static final String ERR_FAIL_TO_REGIST_PHOTO_TAG = "写真タグ登録でエラー発生しました。登録をやり直してください。";
  public static final String ERR_FAIL_TO_REGIST_FAVORITE = "お気に入り登録でエラー発生しました。登録をやり直してください。";
  public static final String ERR_FAIL_TO_CANCEL_FAVORITE = "お気に入り解除でエラー発生しました。解除をやり直してください。";
  public static final String ERR_FAVORITE_NOT_FOUND = "お気に入りに登録されていません。";
  public static final String ERR_DUPLICATE_PHOTO_FILE = "写真登録でエラーが発生しました。（既に同じファイル名でアップロード済みです）";
  public static final String ERR_PHOTO_NOT_FOUND = "写真が存在しません。";
  public static final String ERR_REACHED_REGISTRATION_LIMIT = "写真の登録枚数が上限に達しています。";
  public static final String ERR_INVALID_PHOTO_FILE_EXTENSION =
      "許可されていないファイル形式です。（アップロード可能な拡張子：jpg, jpeg, png, gif, webp）";
  public static final String ERR_NOT_AUTHORIZED_TO_ADMIN = "管理者権限がありません。";
  public static final String ERR_FAIL_TO_DELETE_ACCOUNT = "アカウント削除でエラーが発生しました。削除をやり直してください。";
  public static final String ERR_INVALID_REFRESH_TOKEN = "無効なリフレッシュトークンです。";
  public static final String ERR_REFRESH_TOKEN_EXPIRED = "リフレッシュトークンの有効期限が切れています。";
  public static final String ERR_BAD_CREDENTIALS = "認証に失敗しました。";
  public static final String ERR_ACCOUNT_LOCKED = "アカウントがロックされています。";
  public static final String ERR_PASSKEY_AUTHENTICATION_FAILED = "パスキーによる認証に失敗しました。";
  public static final String ERR_PASSKEY_NOT_FOUND = "パスキーが存在しません。";
  public static final String ERR_INVALID_PASSKEY_REGISTRATION = "パスキーの登録に失敗しました。もう一度お試しください。";
  public static final String ERR_DUPLICATE_PASSKEY = "このパスキーは既に登録されています。";
  public static final String ERR_REACHED_PASSKEY_LIMIT = "パスキーの登録数が上限に達しています。";
  public static final String ERR_CANNOT_DELETE_LAST_PASSKEY = "最後のパスキーは削除できません。先に別のパスキーを登録してください。";
  public static final String ERR_DUPLICATE_ACCOUNT_ID = "このアカウントIDは既に使われています。";
  public static final String ERR_CANNOT_LOCK_OR_DEMOTE_OWN_ACCOUNT = "自分自身のアカウントはロック・降格できません。";
  public static final String ERR_CANNOT_REMOVE_LAST_ADMINISTRATOR = "有効な管理者がいなくなるため、この操作はできません。";
  public static final String ERR_INVALID_RECOVERY_CODE = "アカウントIDまたはリカバリーコードが正しくありません。";
  public static final String ERR_IMAGE_FILE_REQUIRED = "新規登録時は画像ファイルの指定が必須です。";
  public static final String ERR_UNSUPPORTED_IMAGE_CONTENT_TYPE = "許可されていないファイル形式です。";
  public static final String ERR_INVALID_IMAGE_SIGNATURE = "画像ファイルの内容が不正です。";
  public static final String ERR_LOCATION_NOT_FOUND = "指定されたロケーションが存在しません。";
  public static final String ERR_FAIL_TO_REGIST_LOCATION = "ロケーション登録でエラーが発生しました。登録をやり直してください。";
  public static final String ERR_IMAGE_FILE_SIZE_EXCEEDED = "画像ファイルのサイズが上限を超えています。";
  public static final String ERR_SYSTEM_ERROR = "システムエラーが発生しました。しばらくしてから再度お試しください。";
  public static final String ERR_UNAUTHENTICATED = "認証が必要です。ログインしてください。";
  public static final String ERR_TOO_MANY_REQUESTS = "リクエストが多すぎます。しばらくしてから再度お試しください。";
  public static final String ERR_FAIL_TO_REGIST_INQUIRY = "お問い合わせ登録でエラーが発生しました。登録をやり直してください。";
  public static final String ERR_FAIL_TO_REPLY_INQUIRY = "返信送信でエラーが発生しました。送信をやり直してください。";
  public static final String ERR_INQUIRY_NOT_FOUND = "お問い合わせが存在しません。";
  public static final String ERR_NOT_AUTHORIZED_TO_VIEW_INQUIRY = "お問い合わせを閲覧する権限がありません。";
  public static final String ERR_FAIL_TO_WITHDRAW_INQUIRY = "お問い合わせ取り下げでエラーが発生しました。取り下げをやり直してください。";
  public static final String ERR_CANNOT_REPLY_TO_WITHDRAWN_INQUIRY = "取り下げられたお問い合わせには返信できません。";
  public static final String ERR_NOT_AUTHORIZED_TO_EDIT_PORTFOLIO = "ポートフォリオを登録・編集する権限がありません。";
  public static final String ERR_PORTFOLIO_NOT_FOUND = "ポートフォリオが存在しません。";
  public static final String ERR_INVALID_PORTFOLIO_SETTINGS = "テンプレートの設定内容に誤りがあります。";
  public static final String ERR_PORTFOLIO_PHOTO_NOT_AVAILABLE = "ポートフォリオに設定できない写真が含まれています。";
  public static final String ERR_PORTFOLIO_NOT_PUBLISHABLE =
      "公開に必要な設定が不足しています。テンプレートの設定内容を確認してください。";
  public static final String ERR_REACHED_PORTFOLIO_LIMIT = "作成できるポートフォリオの数が上限に達しています。";
  public static final String ERR_FAIL_TO_REGIST_PORTFOLIO = "ポートフォリオ登録でエラーが発生しました。登録をやり直してください。";
  public static final String ERR_FAIL_TO_UPDATE_PORTFOLIO = "ポートフォリオ更新でエラーが発生しました。更新をやり直してください。";
  public static final String ERR_NOT_AUTHORIZED_TO_EDIT_FRAME_TEMPLATE =
      "額縁テンプレートを登録・編集する権限がありません。";
  public static final String ERR_FRAME_TEMPLATE_NOT_FOUND = "額縁テンプレートが存在しません。";
  public static final String ERR_INVALID_FRAME_DEFINITION = "額縁の設定内容に誤りがあります。";
  public static final String ERR_REACHED_FRAME_TEMPLATE_LIMIT = "作成できる額縁テンプレートの数が上限に達しています。";
  public static final String ERR_FAIL_TO_REGIST_FRAME_TEMPLATE =
      "額縁テンプレート登録でエラーが発生しました。登録をやり直してください。";
  public static final String ERR_FAIL_TO_UPDATE_FRAME_TEMPLATE =
      "額縁テンプレート更新でエラーが発生しました。更新をやり直してください。";

  // Admin
  public static final String UNLOCK_ACCOUNT = "アカウントのロックを解除しました。";
  public static final String LOCK_ACCOUNT = "アカウントをロックしました。";
  public static final String UPDATE_ACCOUNT_AUTHORITY = "アカウントの権限を変更しました。";
  public static final String HIDE_PHOTO = "写真を非公開にしました。";
  public static final String UNHIDE_PHOTO = "写真の非公開を解除しました。";
}
