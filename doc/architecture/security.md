# セキュリティ

## 認証方式

Spring SecurityによるJWT（JSON Web Token）認証を採用しています。ステートレスなセッション管理を行い、アクセストークンとリフレッシュトークンによる認証フローを実装しています。

## セキュリティ設定

| 項目 | 設定内容 |
|------|----------|
| 認証方式 | JWT Bearer Token（ステートレス） |
| ログイン手段 | パスキーのみ（パスワードは持たない）。WebAuthn（webauthn4j）。discoverable credential・ユーザー検証（生体認証/PIN）必須・attestationなし |
| 復旧手段 | リカバリーコード（80ビット乱数×10個、使い捨て、SHA-256ハッシュのみ保存） |
| 重要操作の本人確認 | パスキーによる再認証（本人確認用チャレンジへの署名） |
| アクセストークン有効期限 | 15分 |
| リフレッシュトークン有効期限 | 7日 |
| アカウントロック | 管理者による強制ロック（ログイン失敗回数によるロックの仕組みも残すが、パスキー・リカバリーコードの失敗は加算しない） |

## 認証フロー

1. パスキーでのログイン（下記）に成功すると、アクセストークン（レスポンスボディ）とリフレッシュトークン（HttpOnly cookie）を発行
2. APIリクエストには `Authorization: Bearer {accessToken}` ヘッダーを付与
3. アクセストークン期限切れ時は `POST /api/v1/auth/refresh` でトークンを再発行
   - フロントエンドは画面を開くたびにセッション復元のためリフレッシュを試みる。リフレッシュトークンの cookie が無い（未ログイン）場合は、
     エラーではなく本文なしの `204 No Content` を返す（未ログインで公開ページ等を開くだけでブラウザに 401 が記録されないようにするため）。
     cookie があってトークンが無効な場合は従来どおり 401 を返す
4. ログアウト時は `POST /api/v1/auth/logout` でリフレッシュトークンを無効化

リフレッシュトークンはリフレッシュのたびにローテーション（旧トークンを無効化し新トークンを発行）する。
無効化済みトークンが再送された場合、ローテーション直後の猶予時間（`app.jwt.refreshTokenReuseGraceSeconds`、
既定30秒。複数タブ・ネットワーク瞬断による正常系のリトライを想定）内であれば当該リクエストのみ拒否し、
猶予時間を超えていれば盗用の疑いとして該当アカウントの全リフレッシュトークンを失効させる。

## パスキー（WebAuthn）認証

ログインはパスキーのみで行い、パスワードは持たない（`common.account` にパスワードの列は無い）。パスキーは
フィッシングサイトでは動作せず（originに紐づく）、端末の生体認証・PINによるユーザー検証を必須とするため、
単体で多要素認証相当になる。サーバに秘密情報（パスワードハッシュ）が無いため、漏洩・使い回し・
オンラインの総当たりの対象もなくなる。
検証は webauthn4j（`WebAuthnVerifierImpl`）で行い、Spring Security 組み込みの `http.webAuthn()` は使わない
（HttpSession 前提・固定パス・可変のアカウントIDをキーにする等、ステートレスJWT構成と合わないため）。

チャレンジ（32バイト乱数）は `common.webauthn_challenge` に用途区分（`purpose_kbn`）付きで保存し、
`DELETE ... RETURNING` で1度だけ消費する。消費時は用途を必ず照合し、ある用途で発行したチャレンジを
別の用途に流用させない（例: ログイン用のチャレンジへの署名を本人確認に使わせない）。

| 用途区分 | 発行API | 紐づけ |
|---|---|---|
| `signup` | `POST /api/v1/accounts/signup-options`（公開） | 払い出したユーザーハンドル（アカウントは未作成） |
| `authentication` | `POST /api/v1/auth/passkey/options`（公開） | なし（アカウントを特定しない） |
| `reauthentication` | `POST /api/v1/accounts/{id}/reauthentication-options`（本人のみ） | アカウント |
| `registration` | `POST /api/v1/accounts/{id}/passkeys/registration-options`（本人のみ・再認証必須） | アカウント |
| `recovery` | `POST /api/v1/auth/recovery/options`（公開・リカバリーコード必須） | アカウント |

### 新規登録（`POST /api/v1/accounts/signup-options` → `POST /api/v1/accounts`）

1. アカウントID・アカウント名を送り、新規登録オプションを発行する。アカウントIDが既に使われている場合は409。
   ユーザーハンドル（WebAuthnの `user.id`。サーバ生成の乱数）を払い出し、チャレンジとともに保存する（アカウントはまだ作らない）
2. ブラウザが端末にパスキーを作成し、登録レスポンスとプロフィールを送る
3. サーバは登録レスポンスを検証し（DBを更新しない検証を先に行う）、通過したものだけ `signup` のチャレンジを消費する。
   アカウント・ユーザーハンドル・最初のパスキーを1トランザクションで登録し、リカバリーコードを10個発行して
   **この応答でのみ平文を返す**（DBにはハッシュのみ保存）。アカウントIDの重複（同時登録の競合を含む）は409
4. 画面はリカバリーコードを表示し、保管（コピー・ダウンロード）を促してからログイン画面へ進める

### ログイン（`POST /api/v1/auth/passkey/options` → `POST /api/v1/auth/passkey/login`）

1. 認証オプションを発行する。アカウントを特定しない（`allowCredentials` は空）ため、未ログインの誰でも呼び出せ、
   アカウントIDの存在も漏れない。チャレンジ（32バイト乱数）は `common.webauthn_challenge` に保存する
2. ブラウザが端末のパスキーで署名し、認証レスポンス（`PublicKeyCredential#toJSON()`）を送る
3. サーバはクレデンシャルIDでパスキーを引き当て（行ロック）、チャレンジを `DELETE ... RETURNING` で1度だけ消費し
   （未発行・使用済み・期限切れ・用途違いは拒否）、署名・origin・RP ID・ユーザー検証・署名カウンタを検証する
4. 成功するとトークン（アクセストークン＋リフレッシュトークンcookie）を発行し、
   既存のリフレッシュトークンを全失効させる（同時セッション制限）

- **ロック**：管理者ロック中・ログイン失敗回数の上限到達中のアカウントは、パスキーでもログインできない（423）。
  失敗回数ロックは、最終失敗から一定時間経過すれば自動解除する
- **失敗回数**：パスキーの検証失敗はログイン失敗回数に加算しない（署名の総当たりは成立せず、加算すると
  第三者が本人をロックさせる嫌がらせに使えるため）。失敗理由（未登録・期限切れ・署名不正・カウンタ巻き戻り等）は
  ログにのみ出し、クライアントへは一律「パスキーによる認証に失敗しました。」（401）を返す
- **ログイン履歴**：成功時は認証成功イベントを発行し、`login_history.login_method_kbn` に
  `passkey` として記録する（リカバリーコードによる復旧は `recovery_code`）
- **署名カウンタ**：保存値以下に巻き戻った場合はクローンされた認証器の疑いとして拒否する。
  同期パスキー（iCloudキーチェーン等）は常に0を返すため、保存値・提示値がともに0の場合は許容する
- **ユーザーハンドル**：WebAuthnの `user.id` には、アカウントIDのような変更されうる値・個人情報ではなく、
  `common.passkey_user_handle` に保持するサーバ生成の乱数を使う。認証器が返したユーザーハンドルが
  パスキーの所有者と一致しない場合は拒否する

### 登録・管理（`/api/v1/accounts/{id}/passkeys/**`、本人のみ）

| 操作 | API | 本人確認 |
|------|-----|----------|
| 一覧 | `GET /passkeys` | アクセストークンのみ |
| 登録オプション発行 | `POST /passkeys/registration-options` | パスキーによる再認証 |
| 登録 | `POST /passkeys` | 登録オプションで発行された、同じアカウント向けの未使用チャレンジが必要 |
| 名前変更 | `PUT /passkeys/{passkeyNo}` | アクセストークンのみ |
| 削除 | `POST /passkeys/{passkeyNo}/deletion` | パスキーによる再認証（最後の1件は削除できない） |

- 登録オプションの発行に再認証を求めるのは、アクセストークンを盗んだ攻撃者が自分のパスキーを登録して
  居座る（本人が気づいて他のパスキーを削除した後もログインし続ける）のを防ぐため
- パスキーがログインの唯一の手段のため、最後の1件は削除させない（400）。削除はアカウント単位で直列化し、
  並行した削除で0件にならないようにする
- 登録時は、検証（DBを更新しない）を通過したレスポンスについてのみチャレンジを消費する。登録数は1アカウント10件まで
  （`Consts.PASSKEY_MAX_COUNT`）。同一クレデンシャルの二重登録は409
- 他人のパスキーの名前変更・削除は、存在しない扱い（404）とする
- 退会時は、パスキー・ユーザーハンドル・リカバリーコードに加えて、外部キーを持たないチャレンジの残骸も削除する
  （`AccountAggregateRepositoryImpl#delete`）
- 期限切れのチャレンジは `WebAuthnChallengeCleanupScheduler` が毎時削除する

### 重要操作の前の本人確認（パスキーによる再認証）

パスキーの登録・削除、退会、リカバリーコードの再発行は、アクセストークンの有効性に加えて、その場での
パスキーによる署名（生体認証・PIN）を必須とする（トークン漏洩・共有端末・誤操作時の被害を限定するため）。

1. `POST /api/v1/accounts/{id}/reauthentication-options` で本人確認用のチャレンジを発行する
   （アカウントに紐づけ、`allowCredentials` を本人のパスキーに限定する）。リクエストボディの `operation` で対象操作
   （`passkey_registration`・`passkey_deletion`・`account_deletion`・`recovery_code_regeneration`）を指定し、
   チャレンジ（`webauthn_challenge.operation_kbn`）に保存する
2. ブラウザが本人のパスキーで署名し、その認証レスポンスを各操作のリクエストボディ（`credential`）に添える
3. サーバ（`AccountServiceImpl#verifyReauthentication`）は、署名したパスキーが当該アカウントのものであること、
   チャレンジが当該アカウント・**当該操作**向けの `reauthentication` 用で未使用・有効期限内であること、署名・origin・RP ID・
   ユーザー検証・署名カウンタを検証する。いずれかに失敗すると403（`E-C-0005`）

チャレンジの消費と署名カウンタの更新は、重要操作と同じトランザクションで行う。本人確認の後で業務エラーになり
ロールバックすると、チャレンジの消費も取り消され、同じ認証レスポンスを有効期限内に再び使えるようになる。そのため、
業務上の前提条件（退会不可・パスキーの登録数上限・最後のパスキー・存在しないパスキー）は**本人確認より前に**検証し、
本人確認の後には業務エラーで失敗させない。万一ロールバックされても、チャレンジは対象操作に紐づいているため、
別の重要操作（例：退会のための署名をリカバリーコードの再発行）には流用できない。

失敗回数は `ReauthenticationThrottle`（アカウント単位のインメモリカウンタ）で数え、上限
（`auth.reauth.max-failures`、既定5）に達したアカウントは一定時間（`auth.reauth.lockout-minutes`、既定15分）
本人確認を通さない（署名の総当たりは成立しないが、本人確認の試行を大量に行わせないための多層防御）。
加えて、ログイン失敗回数の上限到達または管理者ロック中のアカウントも本人確認を通さない。
ロックアウト中の試行も失敗として記録し、直近失敗時刻を更新する（スライディングウィンドウ）。
本人確認に成功するとカウンタはリセットされる。カウンタはプロセスローカルで再起動により消える。
エントリ数が上限（10万）に達した場合は、期限切れ→「ロックアウト中でないエントリを直近失敗が古い順」
に間引く（ロックアウト中のエントリは最後の手段としてのみ間引く。全消去はしない）。

アカウント削除は `DELETE /api/v1/accounts/{id}` ではなく `POST /api/v1/accounts/{id}/deletion` の
サブリソースとして提供する。DELETE のボディを破棄する中継経路（一部の CDN・リバースプロキシ・WAF）が
あっても本人確認の認証レスポンスを確実に透過させるため。

## リカバリーコードによる復旧

パスキーをすべて失った（端末の紛失・故障等）場合の唯一の復旧手段。メールアドレスを持たないため、
メールによる復旧は提供しない。

- **発行**：新規登録時に10個発行し、応答でのみ平文を返す（4文字ごとにハイフンで区切った表示用の形）。
  コードは読み間違えやすい文字を除いた32種類×16文字＝80ビットの乱数（`RecoveryCode#generate`）。
  DBには SHA-256 のハッシュ（`common.recovery_code.code_hash`）のみを保存する。80ビットの乱数のため、
  総当たり対策のストレッチング（BCrypt等）は不要とした
- **再発行**：アカウント設定から、パスキーによる再認証のうえ再発行できる（未使用のコードはすべて無効になる）。
  未使用件数（`GET /api/v1/accounts/{id}/recovery-codes`）のみ参照でき、コード自体は再表示できない
- **復旧の流れ**（`POST /api/v1/auth/recovery/options` → `POST /api/v1/auth/recovery/login`）
  1. アカウントID・リカバリーコードを送る。入力の揺れ（ハイフン・空白・小文字）は正規化して照合する。
     この時点では照合するだけでコードは使用済みにせず、一致したコードの番号（`webauthn_challenge.recovery_code_no`）を
     紐づけた当該アカウント向けの `recovery` 用チャレンジで、新しいパスキーの登録オプションを返す（ユーザーハンドルは新規登録時と同じもの）
  2. ブラウザが新しい端末にパスキーを作成し、登録レスポンスを送る
  3. サーバは登録レスポンスを検証し、チャレンジの消費と同じトランザクションで、チャレンジに紐づくコードを**使用済み（削除）**にする
     （削除できない＝使用済み・再発行で無効の場合は401。同じコードで発行した別のチャレンジでの二重の復旧もここで弾く）。
     そのうえでパスキーを追加登録し、トークンを発行する。ログイン履歴には
     `recovery_code` として記録する。復旧を妨げないよう、パスキーの登録数上限は適用しない
- **失敗時**：アカウントが存在しない・コードが一致しない・使用済みは区別せず、一律
  「アカウントIDまたはリカバリーコードが正しくありません。」（401）を返す。照合の失敗はログイン失敗回数に
  加算しない（80ビットの乱数でオンラインの総当たりは成立せず、加算すると公開されているアカウントIDを使って
  第三者が本人をロックさせる嫌がらせに使えるため）。管理者ロック中・失敗回数ロック中のアカウントは423で、
  コードは消費しない。同一アカウントへの試行は行ロックで直列化する
- 照合後にパスキーの作成のキャンセル・タイムアウト、通信断、登録APIの失敗（パスキー重複など）が起きても、コードは使用済みにならない
  （本人に責任のない失敗で、最後の手段であるコードを失わせないため）。同じコードでやり直せる

### 設定（`app.webauthn.*`）

| プロパティ | 環境変数 | 説明 |
|---|---|---|
| `rp-id` | `WEBAUTHN_RP_ID` | パスキーを紐づけるドメイン（スキーム・ポートなし）。ローカルは `localhost` |
| `allowed-origins` | `FRONTEND_ORIGIN` | 登録・認証を許可するorigin。ホストはRP IDと一致するかそのサブドメインである必要がある |
| `rp-name` | - | パスキーマネージャーに表示されるサービス名（`WebGallery`） |
| `challenge-timeout-seconds` | - | チャレンジの有効期間（既定300秒）。クライアントへ渡すタイムアウトにも使う |

RP ID とoriginの整合性は全プロファイルで `WebAuthnConfigImpl` が起動時に検証する。本番プロファイルでは
加えて `ProdConfigValidationRunner` が、RP IDの未設定・`localhost`・IPアドレス、`https://` 以外のoriginを
検出して起動を失敗させる。

## アクセス制御

| リソース | アクセス制御 |
|----------|--------------|
| 認証API（`/api/v1/auth/**`。パスキーの認証オプション発行・パスキーログイン・リカバリーコードによる復旧を含む） | 公開 |
| アカウント登録（`POST /api/v1/accounts`）・新規登録オプション発行（`POST /api/v1/accounts/signup-options`） | 公開 |
| アカウント一覧（`GET /api/v1/accounts`） | 公開（アカウント名のみ表示。詳細は下記） |
| 写真の閲覧（`GET /api/v1/accounts/{id}/photos`、`GET /api/v1/accounts/{id}/photos/{photoNo}`） | 公開（管理者により非公開にされた写真は所有者本人にのみ返す。詳細は下記） |
| 写真登録上限チェック（`GET /api/v1/accounts/{id}/photos/upper-limit`） | 認証必須（本人のみ） |
| ロケーション一覧（`GET /api/v1/accounts/{id}/locations`） | 認証必須（本人のみ） |
| 都道府県一覧（`GET /api/v1/prefectures`） | 公開 |
| 写真の登録・編集・削除 | 認証必須（本人のみ） |
| ポートフォリオ設定（`/api/v1/accounts/{id}/portfolios/**`。一覧・詳細（下書きを含む）・作成上限チェック・登録・更新・公開状態変更・削除。閲覧記録 `/views` を除く） | 認証必須（本人のみ） |
| ポートフォリオ閲覧記録（`POST /api/v1/accounts/{id}/portfolios/{portfolioNo}/views`） | 公開（未ログイン可。ログイン中は閲覧者のアカウント番号も記録する。公開中でない・所有者本人の閲覧は記録せずに204を返す） |
| ポートフォリオ用の写真検索（`GET /api/v1/accounts/{id}/portfolio-photos`。1つの検索語でタイトル・撮影場所の名前・撮影場所の住所・タグ名をOR検索） | 認証必須（本人のみ。非公開の撮影場所の名前・住所も検索対象とするため、公開の写真一覧APIとは分けている） |
| ポートフォリオテンプレート一覧（`GET /api/v1/portfolio-templates`） | 認証必須 |
| お気に入り登録・解除 | 認証必須 |
| アカウント詳細取得・更新 | 認証必須（本人のみ） |
| アカウント削除 | 認証必須（本人のみ）＋ パスキーによる再認証 |
| 本人確認オプション発行（`POST /api/v1/accounts/{id}/reauthentication-options`） | 認証必須（本人のみ） |
| パスキー一覧・名前変更（`GET /api/v1/accounts/{id}/passkeys`、`PUT .../passkeys/{passkeyNo}`） | 認証必須（本人のみ） |
| パスキー登録オプション発行・削除（`POST .../passkeys/registration-options`、`POST .../passkeys/{passkeyNo}/deletion`） | 認証必須（本人のみ）＋ パスキーによる再認証 |
| リカバリーコードの未使用件数取得（`GET /api/v1/accounts/{id}/recovery-codes`） | 認証必須（本人のみ） |
| リカバリーコードの再発行（`POST /api/v1/accounts/{id}/recovery-codes`） | 認証必須（本人のみ）＋ パスキーによる再認証 |
| パスキー登録（`POST /api/v1/accounts/{id}/passkeys`） | 認証必須（本人のみ）＋ 本人向けに発行された未使用のチャレンジ |
| Actuatorヘルスチェック（`GET /actuator/health`） | 公開 |
| Actuatorメトリクス（`GET /actuator/metrics/**`） | 認証必須（ADMINロール。コネクション数等の内部情報を含むため） |
| 管理者用写真一覧（`GET /api/v1/admin/photos`）・写真の公開状態変更（`PUT /api/v1/admin/photos/{accountNo}/{photoNo}/visibility`） | 認証必須（ADMINロール。`/api/v1/admin/**`の`hasRole("ADMIN")`と`@RequireAdminAuthority`の二重チェック） |
| 管理者用アカウント一覧・ロック解除・強制ロック・権限変更（`/api/v1/admin/accounts/**`） | 認証必須（ADMINロール。二重チェックは同上）。強制ロック・降格には管理者の不在を防ぐ制限あり（詳細は下記） |

### 管理者によるアカウントのロック・降格の制限

パスキーのみの認証のため、有効な管理者が0人になると、ロック解除や権限付与をDBの直接操作以外で行えなくなる。
そのため、強制ロック（`PUT /api/v1/admin/accounts/{accountNo}/lock`）と、管理者以外への権限変更（降格、
`PUT /api/v1/admin/accounts/{accountNo}/authority`）では、次の操作を400で拒否する（判定は`AdministratorRetentionPolicy`）。

- 操作者本人のロック・降格（`E-C-0013`）。管理画面でも、本人の行の「強制ロック」ボタンを無効にし、権限の「編集」ボタンを出さない
- ロック・降格によって**有効な管理者**（管理者権限を持ち、削除・管理者ロック・ログイン失敗回数によるロックのいずれにも該当しない）が
  0人になる操作（`E-C-0014`）

退会（`POST /api/v1/accounts/{accountId}/deletion`）も管理者を減らす操作のため、退会によって有効な管理者が0人になる場合
（最後の管理者の退会）は同じく`E-C-0014`（400）で拒否する。業務上の前提条件として、パスキーによる本人確認より前に判定する
（本人確認用のチャレンジを消費しない）。最後の管理者が退会するには、先に別のアカウントへ管理者権限を付与する。

有効な管理者の行（`account`・`account_authority`）を`SELECT ... FOR UPDATE`でロックしてから数えるため、複数の管理者が同時にお互いを
ロック・降格・退会しても、後続のトランザクションは先行のコミット結果を踏まえて判定され、管理者が0人になる操作はすり抜けない。

### 管理者による写真の非公開

不適切な画像がアップロードされた場合に、管理者が写真を非公開にできる（管理者画面 `/admin/photo_management`）。
ユーザーからの通報は既存のお問い合わせで受け付け、管理者が写真一覧から該当の写真を探して操作する。

- 非公開にした写真（`photo.photo_mst.is_hidden_by_admin = true`）は、写真一覧・写真詳細・公開ポートフォリオ（portfolio-api）で
  **所有者本人以外には返さない**（未ログインを含む）。所有者本人には「管理者により非公開」の表示付きで返す
- 公開ポートフォリオのグリッド型では、行の構成を保つため非公開の写真の枠だけを空き枠（GraphQL の `GridPhoto.photo` が null）にする。
  空き枠には写真番号・タイトル・画像URLを含めない。フィーチャー型では非公開の写真のセクションを表示しない
- 所有者本人は非公開の写真を編集・削除できるが、非公開を解除できるのは管理者のみ。ポートフォリオの写真候補には出さず、
  ポートフォリオ編集画面では非公開の写真に外すよう案内を表示する。非公開の写真を含むポートフォリオは保存時・公開時に画面で止め、
  保存時はバックエンドも「ポートフォリオに設定できない写真が含まれています」として拒否する
- 操作は理由（必須・500文字以内）とともに `photo.photo_moderation_log` に記録する。理由は管理者のみが参照し、所有者には表示しない
- 画像ファイル（S3オブジェクト）は削除しない（誤判定時に解除で元に戻せるようにするため）。そのため、**非公開にする前に発行済みの
  署名付きURLは有効期限が切れるまでアクセスできる**

### レート制限（`RateLimitFilter`）

送信元ネットワークごとに、エンドポイントのカテゴリ別リクエスト数を固定ウィンドウで数え、上限を
超えたリクエストを `429 Too Many Requests`（`Retry-After` 付き）で拒否する。認証・認可より前に
実行する。前段の WAF / ロードバランサのレート制限に加えたアプリ側の多層防御。

| カテゴリ | 対象 | 既定しきい値 | 環境変数 |
|---|---|---|---|
| `AUTH` | `POST /api/v1/auth/passkey/options`、`POST /api/v1/auth/passkey/login`、`POST /api/v1/auth/recovery/options`、`POST /api/v1/auth/recovery/login`（同じ枠を共有） | 30 回 / 60 秒 | `RATE_LIMIT_AUTH_*` |
| `REGISTER` | `POST /api/v1/accounts`、`POST /api/v1/accounts/signup-options`（同じ枠を共有） | 10 回 / 3600 秒 | `RATE_LIMIT_REGISTER_*` |
| `VIEW_LOG` | `POST /api/v1/accounts/{id}/portfolios/{portfolioNo}/views`（未ログインで閲覧ログを書き込めるため別枠） | 60 回 / 60 秒 | `RATE_LIMIT_VIEW_LOG_*` |
| `GENERAL` | 上記以外の `/api/**`（リフレッシュ・アップロード等） | 300 回 / 60 秒 | `RATE_LIMIT_GENERAL_*` |

- 送信元 IP は `HttpServletRequest#getRemoteAddr()`（Tomcat `RemoteIpValve` が `X-Forwarded-For` を
  解決した後の値）。フロントの `/api` プロキシが前段プロキシ付与の実クライアント IP を
  `X-Forwarded-For` に載せ直し、バックエンドは `TRUSTED_PROXIES` の範囲でのみそれを信頼する。
- 送信元ネットワークは、IPv4 ではアドレスそのもの、IPv6 では /64 のプレフィックス（`IpAddress#toNetwork`）。
  IPv6 では1契約・1台に /64 が割り当てられるのが一般的で、アドレス単位で数えると範囲内でアドレスを変えるだけで
  制限をすり抜けられるため、/64 を1つの送信元として数える。IPv4 射影アドレス（`::ffff:192.0.2.1`）は IPv4 として扱う
- カウンタは `RateLimiter`（プロセスローカルの `ConcurrentHashMap`、エントリ上限 20 万・定期間引き）。
  複数インスタンス構成では実効しきい値がインスタンス数倍になる。
- 送信元ネットワーク単位のため、共有 NAT（CGNAT・社内 NAT）配下や、同じ /64 を共有する IPv6 の環境では誤検知しうる。厳密な制御は前段の WAF に委ねる。
- `app.rate-limit.enabled=false`（`RATE_LIMIT_ENABLED`）で無効化できる（`test` プロファイル・E2E は無効）。

### 閲覧ログ・絞り込みログの記録範囲と保持期間

写真詳細の閲覧ログ（`photo.photo_view_log`）・ポートフォリオ公開ページの閲覧ログ（`photo.portfolio_view_log`）・
写真一覧の絞り込みログ（`photo.photo_list_filter_log`）は未ログインでも書き込まれ、IP アドレス・国・地域を含む。
統計の水増し・ログ表の肥大化・個人に関わる情報の無期限の保持を防ぐため、次のように扱う。

- **重複排除**：同じ対象（写真・ポートフォリオ。絞り込みログはギャラリーと絞り込み条件）・送信元ネットワーク・閲覧者の記録は、
  `app.access-log.dedup-window-minutes`（`APP_ACCESS_LOG_DEDUP_WINDOW_MINUTES`、既定30分）以内なら1回だけ残す。
  送信元ネットワークはレート制限と同じく IPv4 はアドレス、IPv6 は /64 のプレフィックスで、各ログ表の `ip_network` 列に保存して
  判定に使う（`ip_address` 列には元のアドレスを記録する）。判定と登録の間に同じ記録が割り込まないよう、
  対象・送信元ネットワーク・閲覧者をキーにしたアドバイザリロック（`pg_advisory_xact_lock`）で直列化してから、
  `INSERT ... WHERE NOT EXISTS` で登録する。そのため管理者用アクセス解析の閲覧数は「時間幅ごとの閲覧者（送信元ネットワーク）数」に近い値になる
- **絞り込みログの件数上限**：絞り込み条件（タグ等）は利用者が自由に変えられ、条件ごとの重複排除だけでは書き込み続けられるため、
  同じギャラリー・送信元ネットワーク・閲覧者の記録は、条件が異なっても重複排除の時間幅内に
  `app.access-log.filter-log-max-per-window`（`APP_ACCESS_LOG_FILTER_LOG_MAX_PER_WINDOW`、既定20件）までにする
- **遷移元**：`Referer` はオリジン（スキーム・ホスト・ポート）だけに正規化して保存する（`Referer#toOrigin`）。
  パス・クエリ文字列には検索語やトークンなど閲覧者に関わる情報が含まれうるため。http(s) 以外・解釈できない値は空文字にする
- **保持期間**：`app.access-log.retention-days`（`APP_ACCESS_LOG_RETENTION_DAYS`、既定395日＝約13か月）を過ぎた行は、
  定期実行タスク（`AccessLogCleanupScheduler`、毎日 4:30 JST）で削除する。`app.scheduler.access-log-cleanup-enabled=false` で
  インスタンス個別に無効化できる
- **レート制限**：ポートフォリオ閲覧記録は専用の枠（`VIEW_LOG`）で絞る（上表）

### アカウントID（ログインID）の露出抑制

アカウント一覧画面（`/account_list`）では**アカウント名のみを表示**し、アカウントID（ログインID）は
画面に表示しない。他ユーザーのログインIDを一覧で機械的に収集され、リカバリーコードの推測等の
標的型の攻撃に悪用されるのを避けるため（ログインにアカウントIDは使わない）。

> 現状、ギャラリーへのリンク URL（`/photo/{accountId}/photo_list`）には引き続きアカウントID が含まれる。
> URL からの完全な秘匿には、ルーティングを内部の不透明 ID へ移行する必要がある（別対応）。

### トークン失効とアカウントの整合

- アカウントID変更時は、当該アカウントの全リフレッシュトークンを失効させる
  （アカウントID変更後にアクセストークンの `sub` が解決不能になり続けるのを防ぐ）。
- 署名・有効期限は正当だが `sub`（アカウントID）が既に存在しないアクセストークン
  （本人によるアカウント削除、アカウントID変更後の旧トークン等）は、認証フィルタが
  認証情報を設定せずに処理を継続し、後段で 401 を返す（フィルタ内で例外を伝播させると
  500 になるため明示的に握る）。
- 認証フィルタは検証済みアクセストークンのアカウント情報を短時間（`app.auth.principal-cache-ttl-millis`、
  既定10秒）キャッシュして毎リクエストの DB 参照を間引く。アカウント削除・ロック・ロック解除
  （いずれも低頻度）の確定時はキャッシュを全消去する。アカウント更新（プロフィール項目のみの
  変更でも発行される）の確定時は、全消去せず当該アカウントの新旧アカウントIDのエントリだけを
  個別失効させ、あるユーザーの軽微な編集で認証ホットパスのキャッシュ全体が飛ぶのを防ぐ。
  ただし更新前のアカウントIDが取得できなかった場合は旧IDを個別失効できないため、安全側に倒して全消去する。

### アカウント削除（退会）時の関連データの扱い

`AccountAggregateRepositoryImpl#delete` が、`common.account(account_no)` を参照する全テーブルから
対象アカウントの行を外部キー依存順に削除する（いずれの外部キーも `ON DELETE RESTRICT` のため、
削除漏れはアカウント本体の物理削除を外部キー違反で失敗させる。参照元テーブルの網羅は
`AccountAggregateRepositoryImplIntegrationTest` が `pg_constraint` からの動的列挙で検証する）。
これに加えて以下の2点を扱う。

- **管理者として「他ユーザーの」お問い合わせへ投稿した返信が残っている場合は、削除そのものを拒否する**
  （`AccountServiceImpl#deleteAccount` → `ErrorEnum.CANNOT_DELETE_ACCOUNT_WITH_ADMIN_REPLY`、400）。
  `common.inquiry_reply_mst.admin_account_no` の参照を解消するために返信を巻き込んで削除すると、
  **無関係な第三者のお問い合わせスレッドから回答本文だけが消え**、お問い合わせのステータス（回答済み）と
  実データが食い違ってしまう。業務ルールとして削除を禁止し、運営側での対応に委ねる。
  ただし**自分が起票したお問い合わせへの自己返信は判定に含めない**（`InquiryReplyMstRepository#existsReplyToOthersInquiry`）。
  自スレッドの返信は退会時に `byInquiryAccountNo` の条件でスレッドごと削除されるため第三者への影響がなく、
  含めてしまうと動作確認やテスト投稿で自分のお問い合わせに返信しただけの管理者が退会できなくなる。
- **外部キーを持たない「閲覧者側」のログは匿名化する**。`photo_view_log.account_no` /
  `photo_list_filter_log.account_no` / `portfolio_view_log.account_no`（閲覧者。未ログインを `0` で表す
  センチネル値のため外部キーなし）は削除漏れが外部キー違反にならないため、放置すると退会後も IP アドレス・
  国・地域・検索キーワードが他人の写真・ポートフォリオのログとして残り続ける。所有者側の閲覧数・絞り込みの分析データは残したいため、行の削除ではなく
  アカウント番号を `0` へ、個人データを空文字へ更新する（各 Mapper の `anonymizeViewer`）。

#### 管理者返信を持つアカウントの退会（運用手順）

上記のブロックを解除する経路はアプリケーションに実装していない。`common.inquiry_reply_mst.admin_account_no`
は `common.account(account_no)` への外部キー（`ON DELETE RESTRICT`）であり、返信を残したままアカウントだけを
消すことはできないため、**返信を別の管理者へ引き継いでから退会 API を実行する**。個人データ削除の要求を
受けた場合は運営が以下を実施する。

1. 対象アカウントに残っている返信を確認する（0 件なら退会 API がそのまま通る）。

   ```sql
   SELECT r.id, r.inquiry_id, r.reply_no, i.account_no AS inquiry_account_no
     FROM common.inquiry_reply_mst r
     JOIN common.inquiry_mst i ON i.id = r.inquiry_id
    WHERE r.admin_account_no = <退会するアカウント番号>
      AND i.account_no <> <退会するアカウント番号>;
   ```

2. 引き継ぎ先の管理者アカウント番号を決める（`common.account_authority` で `admin` 権限を持つ現役のアカウント）。
3. 返信の `admin_account_no` を引き継ぎ先へ付け替える。返信本文・`created_by`・`created_at` は
   お問い合わせスレッドの履歴として残す（第三者から見た回答内容が変わらないようにするため）。

   ```sql
   UPDATE common.inquiry_reply_mst
      SET admin_account_no = <引き継ぎ先のアカウント番号>
    WHERE admin_account_no = <退会するアカウント番号>
      AND inquiry_id IN (SELECT id FROM common.inquiry_mst WHERE account_no <> <退会するアカウント番号>);
   ```

4. 退会 API（`DELETE /api/v1/accounts`）を本人に再実行してもらう。自スレッドへの自己返信は
   この時点でスレッドごと削除される。
5. 誰の返信を誰へ引き継いだかを運用記録として残す（アプリ側には監査ログを持たない）。

### バリデーションエラーのログ

リクエストのバリデーション失敗をログ出力する際、機微フィールドの入力値は `***` にマスクする
（`infrastructure/web/ValidationErrorLogger`）。リカバリーコード（`recoveryCode`）は資格情報のため、
パスキーの登録・認証レスポンス（`credential`）は最大数十KBになりうるため対象とする。
ログ集約基盤に平文の資格情報を残さないため。

### 信頼するプロキシと発信元IPの復元

`infrastructure/web/ForwardedForFilter` が `X-Forwarded-For` から発信元 IP を復元する。信頼する
「直前の送信元 IP」の範囲は `app.forwarded.trusted-proxies`（環境変数 `TRUSTED_PROXIES`、正規表現）で
制御し、範囲外から届いた `X-Forwarded-For` は無視して TCP 接続の実 IP を使う（クライアントによる
IP 詐称の防止）。復元後の値は `HttpServletRequestWrapper#getRemoteAddr` として後続のフィルタ・
コントローラへ渡り、`ClientIpResolver` / `RateLimitFilter` がそれを参照する。既定値はループバック＋
RFC1918 で、**本番では前段の ALB／リバースプロキシが存在するサブネットの CIDR だけに狭める**こと。
加えて、アプリコンテナはネットワーク的に ALB 経由でしか到達できない構成にする。

> **Tomcat の `RemoteIpValve` を使わない理由**
> 本アプリは WAR を外部 Tomcat へデプロイする構成（`ServletInitializer` / `build.gradle` の `war`
> プラグイン）のため、Spring Boot の `server.tomcat.remoteip.*` と `server.forward-headers-strategy`
> は**埋め込みサーバー（`ConfigurableTomcatWebServerFactory`）向けの設定であり本番では読まれない**。
> 設定した気になって保護が効かない状態（レート制限が前段 IP 単位に退化し、ログイン履歴・GeoIP も
> 前段 IP で記録される）を避けるため、コンテナ構成に依存しないアプリ側のフィルターで実装している。
> これにより WAR・`bootRun`・テストで同一の挙動になる。
> `X-Forwarded-Proto` は扱っていない（`request.isSecure()` / `getScheme()` に依存する処理が無く、
> リフレッシュトークン Cookie の `Secure` 属性は常に付与しているため）。

復元アルゴリズムは `RemoteIpValve` と同等で、`X-Forwarded-For` を**右端から左へ**辿り、信頼できる
プロキシに一致する要素を読み飛ばして最初に現れた要素を実クライアント IP とする（前段は追記する仕様
のため、右側が信頼境界に近い）。全要素が信頼できるプロキシだった場合は差し替えない。

`RemoteIpValve` と異なり、**各要素を IP アドレスとして検証・正規化してから扱う**。前段が
`X-Forwarded-For` を追記せず素通しする構成（`proxy_set_header X-Forwarded-For $http_x_forwarded_for`
など）では右端＝クライアントの指定値になり、検証しなければ任意の文字列がそのまま `getRemoteAddr()` に
なってしまう。復元した IP は `common.login_history.ip_address` / `photo.photo_view_log.ip_address`
（いずれも `varchar(45)`）へ保存されるため、不正な値や 46 文字以上の値は INSERT を失敗させ、GeoIP 解決
にも渡ってしまう。IP アドレスとして読めない要素が現れた時点で差し替えを諦め、TCP 接続の送信元 IP に倒す。
あわせて `1.2.3.4:5678` / `[2001:db8::1]:443` のようなポート付き表記（Azure Front Door 等の前段が付ける）
からポートを剥がし、剥がした結果で信頼プロキシ判定を行う。名前解決は行わない
（`InetAddress#getByName` は不正な値で DNS 参照へ抜けるため使わない）。

本番プロファイルでは既定値のまま起動できないよう、`application-prod.yml` が
`app.forwarded.trusted-proxies: ${TRUSTED_PROXIES:}`（空文字既定）を指定し、`ProdConfigValidationRunner`
が未設定・空文字・不正な正規表現・広すぎる正規表現のいずれも検出して起動を失敗させる。空文字を既定値に
しているのは、環境変数の設定漏れを Spring の `Could not resolve placeholder` ではなく
「前段プロキシの CIDR を明示設定する必要があります」という運用者向けのメッセージで伝えるため
（検証の実行経路も 1 本化される）。広すぎるかどうかの検証は文字列の照合ではなく、値を実際に
`Pattern` へコンパイルして代表的なグローバル IP（`8.8.8.8` / `203.0.113.1` / `2001:db8::1`）に
一致しないことを確かめる方式とする（`.*` と等価な表記は `(.*)` / `^.*$` / `[0-9.]*` など無数にあり、
禁止文字列のリストでは網羅できないため）。

ただしこの検証はあくまで catch-all に近い値を弾くためのもので、過不足の両方がある。`203.0.113.1` は
TEST-NET-3 のため前段プロキシを同レンジに置いた検証環境では正当な設定でも起動に失敗し、逆に
`10\.\d+\.\d+\.\d+` のようにプライベート範囲全域を許す値はどのプローブにも一致せず素通しする。
「前段プロキシの CIDR だけに狭める」を機械的に担保するには、設定を正規表現ではなく CIDR のリスト
（`IpAddressMatcher`）へ変え、プレフィックス長の下限を検証する形にする必要がある。

### バックエンドのレスポンスヘッダーと CORS

`SecurityConfig#applyApiResponseHeaders` が API・Actuator・デフォルトの3つの `SecurityFilterChain` に対して
以下を付与する（フロントのページレスポンスへの付与は `next.config.ts` / `src/proxy.ts` が担うが、
バックエンドを直接叩く経路に備えた多層防御）。

- `Strict-Transport-Security: max-age=63072000; includeSubDomains`（HTTPS リクエストのみ送出）
- `Referrer-Policy: no-referrer`
- `Content-Security-Policy: default-src 'none'; frame-ancestors 'none'`（API は JSON のみ返すため最小）
- `X-Frame-Options: DENY`、`X-Content-Type-Options: nosniff`（Spring Security 既定）

CORS（`corsConfigurationSource`）は標準構成（同一オリジンの `/api` プロキシ経由）では発動しないが、
`NEXT_PUBLIC_API_BASE_URL` で別オリジンのバックエンドを直接叩く構成に備え、許可オリジンを
`FRONTEND_ORIGIN` に限定し、許可メソッドを `GET/POST/PUT/DELETE`、許可ヘッダーを
`Authorization` / `Content-Type` のみに絞る。`app.cors.allowed-origins` の形式は
`CorsConfig#validateAllowedOrigins`（全プロファイル）で、`https://` 限定・ワイルドカード禁止は
`ProdConfigValidationRunner`（`prod` のみ）で起動時に検証する。

### エラーレスポンスからの内部情報の抑止

`application.yml` で `server.error.*` をすべて `never` / `false` に固定し、エラーレスポンスに
例外メッセージ・スタックトレース・バインドエラー詳細・例外クラス名・ホワイトラベルページを
一切含めない。`CommonControllerAdvice` は `@RestControllerAdvice(assignableTypes = {...})`
で列挙した Controller の例外のみを汎用レスポンスへ変換するため、認証フィルタやレートリミット等
**フィルタ内で発生した例外**が `/error` ディスパッチに落ちたときの多層防御として設定している。
併せて `spring.mvc.log-resolved-exception: false` で、処理済み例外のスタックトレース重複ログを抑止する。

### 本番プロファイルの起動時設定検証

`infrastructure/config/ProdConfigValidationRunner`（`@Profile("prod")`）が起動完了時に本番設定を検証し、
危険な構成を検出したら `IllegalStateException` を投げて**起動自体を失敗させる**（フェイルクローズ）。

- `app.cors.allowed-origins`（環境変数 `FRONTEND_ORIGIN`）が 1 件以上・すべて `https://` の
  絶対オリジン・ワイルドカード（`*`）やパス・クエリを含まないこと
- `app.s3.endpoint` / `app.s3.public-base-url` が設定されている場合、`https://` であること（平文通信の禁止）
- `app.forwarded.trusted-proxies`（環境変数 `TRUSTED_PROXIES`）が設定済みで、正規表現として妥当、かつ
  代表的なグローバル IP に一致しないこと。`application-prod.yml` では既定値を設けず `${TRUSTED_PROXIES}`
  としているため、未設定なら起動時のプレースホルダ解決の時点で失敗する（二重の防御）

`JWT_SECRET` の 256bit 長チェックは `infrastructure/security/JwtTokenProviderImpl` の `@PostConstruct` で全プロファイル共通に行う。
`prod` プロファイルでは OpenAPI ドキュメント（`/scalar`・`/v3/api-docs`）用の `SecurityFilterChain` を
登録しないため、デフォルトの `denyAll` チェーンにより拒否される。

### 撮影場所（位置情報）の公開制御

写真ごとに `photo_mst.is_location_public`（位置情報公開フラグ）を持つ。写真詳細 API
（`GET /api/v1/accounts/{id}/photos/{photoNo}`）は、このフラグが `false` の写真について、
**閲覧者が写真所有者本人でない限り**、撮影場所（`locationNo` / 住所 / 緯度経度 / ロケーション名）を
レスポンスから除外する（`PhotoServiceImpl#getPhotoDetail`）。公開ギャラリーの写真の撮影場所から
撮影者の生活圏が特定されるのを防ぐため。

- 新規アップロード時は安全側に倒し、フロントのトグルは既定 OFF（非公開）。写真登録・編集画面で
  ユーザーが公開/非公開を選択できる。
- DB カラムも `DEFAULT false`（非公開）とする。
- フラグの値（`isLocationPublic`）をレスポンスに含めるのは**所有者本人のみ**（編集画面での現在値表示に
  用いる）。非公開かつ他人の写真では `null` を返す。値を返すと「撮影場所が隠された写真」であること自体が
  分かってしまうため。

地図型のポートフォリオの公開ページ（portfolio-api）も、このフラグが `true` の写真の撮影場所だけを地図に表示する。
portfolio-api の読み取り専用ロール `portfolio_reader` には `common.location_mst`・`photo_mst.location_no`・
`photo_mst.is_location_public` の列を直接読ませず、所有者の権限で実行されるビュー `photo.portfolio_photo_location`
（位置情報を公開している、未削除・管理者非公開でない、公開中の地図型のポートフォリオに設定された写真の緯度・経度・
表示名だけを返す。住所・管理名は返さない）からのみ読ませる。そのため、portfolio-api に不具合があっても、
非公開の撮影場所・地図型以外や下書きのポートフォリオの写真の撮影場所は DB から取得できない。
ポートフォリオ編集画面で地図に表示されない写真を案内するための撮影場所の登録有無（`hasLocation`）・位置情報公開フラグ
（`isLocationPublic`）は、本人専用のポートフォリオ詳細 API・写真検索 API だけが返す。
公開後に写真の撮影場所を消す・位置情報を非公開にした場合も、その写真の撮影場所はビューから即座に除外されて地図に出なくなる。
その結果、地図に表示できる写真がなくなった公開中の地図型のポートフォリオは、写真の更新と同じトランザクションで下書きに戻す
（空の地図のまま公開され続けないようにするため）。

画像ファイル自体に埋め込まれた位置情報も、このフラグにかかわらず**アップロード時に取り除く**
（`ImageLocationMetadataRemover`。`PhotoServiceImpl` が S3 へ保存する前に呼ぶ）。スマートフォン等で撮影した画像には
EXIF の GPS 情報が埋め込まれていることが多く、残したままだと署名付き URL で取得した画像を解析するだけで撮影地点を
読み取れてしまうため。再エンコードはせず、メタデータ部分だけを書き換える。

| 形式 | 取り除くもの | 残すもの |
|------|--------------|----------|
| JPEG | EXIF の GPS IFD（エントリと値を0で上書きし、エントリ数を0にする）、XMP（APP1）、APP13（Photoshop IRB・IPTC）、MPF（APP2）、主画像の EOI より後ろのデータ（Motion Photo の動画・MPF の副画像など） | 向き（Orientation）・撮影設定などGPS以外のEXIF、JFIF、ICCプロファイル、主画像の画像データ（プログレッシブJPEGの各スキャンを含む） |
| PNG | `eXIf` の GPS IFD（CRCを計算し直す）、XMP（`iTXt` の `XML:com.adobe.xmp`）、`Raw profile type` テキスト | その他のチャンク |
| WebP | `EXIF` の GPS IFD、`XMP ` チャンク（RIFFのサイズとVP8XのXMPフラグを更新する） | その他のチャンク |
| GIF | なし（EXIFを持たない） | すべて |

- 向きを残すのは、EXIF を丸ごと消すとスマートフォンで撮った写真が回転して表示されるため。EXIF の TIFF 構造を解釈できない場合は、
  EXIF 全体を取り除く
- JPEG の EOI より後ろを捨てるのは、Motion Photo（Pixel・Samsung）が連結する MP4 動画や、MPF の副画像（深度マップ・ゲインマップ等）が
  それぞれ独自の EXIF・位置情報を持ちうるため。表示には主画像しか使わないので、動画・副画像は失われてよいものとして扱う
- 焦点距離・F値などの撮影設定は除去の前に抽出済み（`PhotoExifExtractor`）で、表示には影響しない
- 構造が壊れていて解釈できない箇所以降は、そのまま残す（投稿者自身の位置情報を守るための処理で、壊れた画像は表示もできないため、
  アップロード自体は拒否しない）
- **制限**：メーカー独自領域（MakerNote）に記録された位置情報は対象外。**この変更より前にアップロードされた画像**には
  位置情報が残っているため、既存のオブジェクトには別途、一括で除去を当てる必要がある（未実施）

撮影場所の入力補助（`LocationMapPicker`）は、住所の自動補完のため **ブラウザから OpenStreetMap
Nominatim（`https://nominatim.openstreetmap.org`）へクリック地点の緯度・経度を送信する**。
第三者への位置情報の送信になるため、写真登録・編集画面の地図の説明文でその旨を明示している
（`Referrer-Policy: strict-origin-when-cross-origin` によりページ URL 自体は送信されない）。
緯度・経度は入力欄の `step="0.0001"` と DB の `decimal(11,4)` に合わせて小数第4位へ丸めて反映する
（丸めないと保存時に DB 側で黙って丸められ、表示値と保存値が食い違う）。

### EXIF情報（撮影メタデータ）の未入力項目の補完

写真新規一括登録（`POST /api/v1/accounts/{id}/photos`）の焦点距離・F値・シャッタースピード・ISOは、
ユーザーが入力した値（フォーム入力値）を項目ごとに優先して採用し、未入力の項目についてのみ、
アップロードされた画像ファイルの実バイナリから`PhotoExifExtractor`（`infrastructure/helper/`）が抽出したEXIF値で
補完する（`PhotoExifDataMergePolicy#merge`）。フィルム写真のデジタル化やEXIF非対応形式（PNG等）の
ための手入力機能を優先しつつ、未入力時は画像自体の実データを反映させるため。

- 抽出はJPEGのEXIFのみに対応する（PNG等EXIFを保持しない形式では非対応。その場合は未入力項目が
  そのまま未設定になる）。
- 破損画像・想定外の解析エラーは例外を伝播させず、EXIF情報なし扱いとしてリクエスト処理を継続する
  （不正な画像でアップロード自体を失敗させないため）。
- 写真更新（`PUT /api/v1/accounts/{id}/photos`）では画像ファイル自体の差し替えができないため、
  この補完は新規登録時のみ行われる。
- 写真登録画面（新規登録時のみ）には、画像ファイルにこれらの情報があれば自動反映される旨の案内文を表示する。

## フロントエンド（API プロキシ）側の防御

フロントエンド（`frontend/`）は既定で同一オリジンの `/api/*` プロキシ（`src/app/api/[...path]/route.ts`）
経由でバックエンドと通信する。プロキシは以下を担う。

- 状態変更メソッド（POST/PUT/DELETE/PATCH）に対し、`Sec-Fetch-Site: cross-site` の拒否と
  `Origin`（無ければ `Referer`）の自サイト一致検証（CSRF 多層防御。バックエンドの SameSite Cookie と併用）。
  どちらのヘッダーも無い場合は検証不能として拒否する。
  照合先の「自サイト」は環境変数 `APP_ORIGIN`（未設定時はリクエスト URL 由来の host。
  Node が listen しているホストで、`X-Forwarded-Host` には追従しない）から決める。
  **クライアントが自由に送れる `Host` ヘッダーは使わない**。`Host` を照合先に含めると
  `Host: evil.example` と `Origin: https://evil.example` を揃えるだけで検証を通過できてしまい、
  検証として成立しない（ブラウザは `Host` を差し替えられないため典型的なクロスサイト CSRF は
  防げているが、前段が任意の `Host` を素通しする構成やリクエストスマグリングでは崩れる）。
  前段にリバースプロキシを置く構成では公開ホストと listen ホストが一致しないため `APP_ORIGIN` が必須で、
  未設定のままだとプロセスにつき 1 回だけ警告ログ（`[api-proxy] APP_ORIGIN が未設定のため…`）を出す
- パストラバーサル（`.` / `..` / 空セグメント）の拒否、リクエストボディの上限（6MB）、
  バックエンドへの中継タイムアウト（30 秒）、リダイレクト追従の無効化（`redirect: "manual"`）
- クライアント由来の転送系ヘッダー（`X-Forwarded-Host` / `X-Forwarded-Proto` / `X-Forwarded-Port` /
  `Forwarded` / `X-Real-IP`、および CDN 各社のクライアント IP ヘッダー `CF-Connecting-IP` /
  `True-Client-IP` / `X-Client-IP` / `X-Cluster-Client-IP` / `Fastly-Client-IP` /
  `X-Original-Forwarded-For`）の除去。現在バックエンドが読むのは `X-Forwarded-For` のみ
  （`ForwardedForFilter`）だが、将来 CDN 由来ヘッダーを参照した際に詐称値が届かないよう
  まとめて落とす。バックエンドのレート制限が使う `X-Forwarded-For` だけは、前段プロキシ
  （ALB / CloudFront）が付与した値＝実クライアント IP に載せ直してから中継する。
  **ALB / CloudFront はいずれも受信した `X-Forwarded-For` を上書きせず追記する**ため、左端は
  クライアントが自由に指定できる値になる（左端を信頼するとレート制限の回避・ログイン履歴や
  GeoIP の偽装が成立する）。そのため「信頼境界の直前」＝**右端から `TRUSTED_PROXY_HOPS` 個目**
  を採用する。環境変数 `TRUSTED_PROXY_HOPS` にその段数を設定する（ALB のみなら 1、
  CloudFront + ALB なら 2）。
  **未設定・不正値の既定は 0（前段プロキシを一切信頼しない）**で、`X-Forwarded-For` を
  バックエンドへ付与しない。既定を 1 にすると、前段プロキシが存在しない構成
  （`next start` を直接公開する等）で「クライアントが自分で付けた 1 件だけの `X-Forwarded-For`」が
  そのまま実クライアント IP として採用され、レート制限の回避・ログイン履歴／GeoIP の偽装が
  成立してしまう（このプロキシはバックエンドの `TRUSTED_PROXIES` に入っているため、
  フロントが詐称値を保証した形になる）ため、安全側を既定にしている。
  チェーンが `TRUSTED_PROXY_HOPS` に届かない場合（前段を経由していない＝ローカル実行、
  CloudFront をバイパスして ALB を直叩き、VPC 内からの直接到達等）は**左端へフォールバックせず
  `X-Forwarded-For` を付与しない**（fail-closed）。左端は攻撃者が選べる値なのでフォールバックは
  IP 詐称の入口になる。付与しなければバックエンドは TCP 接続元 IP を使うため安全側に倒れる。
  ただし fail-closed が発動している間は、バックエンドから見た送信元がすべて同一（このプロキシの
  IP）になり、**IP 単位のレート制限が全ユーザーの合算になる**（アカウント登録が 10 件 / 3600 秒で
  頭打ちになる等）。正常応答には現れず構成ミスに気づけないため、実クライアント IP を特定できな
  かった場合はプロセスにつき 1 回だけ警告ログ（`[api-proxy] X-Forwarded-For から実クライアント
  IPを特定できませんでした…`）を出す。本番でこのログが出ていたら、前段プロキシの段数と
  `TRUSTED_PROXY_HOPS` が一致しているかを確認する
- `Location` の正規化（バックエンド絶対 URL は相対化、外部 URL・プロトコル相対は削除）
- バックエンドへ同時に中継するリクエスト数の上限（`PROXY_MAX_CONCURRENCY`、既定 100）。
  超過分は待たせず `503`＋`Retry-After` で突き放す（ロードシェディング。最大 6MB を
  バッファしうるアップロードの同時多発で Node プロセスが枯渇するのを防ぐ。前段の
  WAF・ロードバランサのレート制限／同時接続数制限と併せた多層防御）

> **注意**: `NEXT_PUBLIC_API_BASE_URL` を設定して別オリジンのバックエンドを直接叩く構成にした場合、
> 上記プロキシの CSRF 検証はバイパスされる。その構成ではバックエンド側の CSRF 対策に完全に依存する。

しきい値等の定数（例: アカウントロックのログイン失敗回数 = 3）は `frontend/src/lib/consts.ts` で
バックエンドの `application.yml` と一致させて管理している。

### CSP（Content-Security-Policy）

`src/proxy.ts` がリクエストごとに nonce を生成し、`script-src 'self' 'nonce-...' 'strict-dynamic'`
（`'unsafe-inline'` 排除）を付与する。`style-src` は React の `style={{...}}` インライン属性を
多用するため `'unsafe-inline'` を維持しつつ、本番では `style-src-elem 'self' 'nonce-...'` を併記して
`<style>`／`<link>` 要素側だけは注入を防ぐ（`style-src-elem` 非対応ブラウザは `style-src` に
フォールバック）。

CSP を付与する対象は `src/proxy.ts` の `config.matcher` で決まる。除外語（`api` / `_next/static` 等）は
**必ずセグメント境界（`(?:/|$)`）か終端（`$`）を要求する**こと。単なる前方一致にすると、ルート直下の
動的セグメント（`app/[accountId]/account_setting`。accountId は半角英数字 8〜20 文字なので `api` で
始まる値を誰でも登録できる）が巻き込まれ、`/apiuser1/account_setting` のようなページに CSP と nonce が
一切付かなくなる（静的なセキュリティヘッダーは付くため気づきにくい）。この境界条件は
`src/__tests__/proxy.test.ts` で固定している。

nonce 方式は SSR 時にリクエストヘッダーから nonce を読むため、**全ページの動的レンダリングが必須**
（`app/layout.tsx` の `export const dynamic = "force-dynamic"`）。これは nonce 方式 CSP に内在する
制約であり、静的生成・ISR・CDN エッジキャッシュは使えない。トレードオフを見直す場合は
nonce を諦めてハッシュ方式（Next.js の experimental な `sri`）へ移行する必要がある。

写真詳細の撮影場所地図（Google Maps の iframe 埋め込み）表示のため、`frame-src` に
`https://maps.google.com/maps` / `https://www.google.com/maps/embed` を許可している。
`buildGoogleMapEmbedUrl`（`src/lib/url.ts`）が組み立てる `maps.google.com/maps?...&output=embed` は
301 で `www.google.com/maps/embed?...` へ転送され、CSP は iframe 内の遷移先にも適用されるため両方が必要。
サイト全体（`https://www.google.com`）ではなくパス単位に絞っている（CSP のパス照合は末尾に `/` が
無ければ完全一致。クエリ文字列は照合対象外）。埋め込み URL の組み立てを変える場合は `frame-src` も
併せて見直すこと。

### 画像ストレージと署名付きURL

写真の実体は S3（ローカル/E2E は docker-compose の MinIO）に保存し、DB の `photo_mst.image_file_path`
には**サーバ生成の不透明オブジェクトキー**（`{アカウント番号}/{写真番号}-{ランダム32桁}.{検証済み拡張子}`）のみを
保持する。プレフィックスには変更されうるアカウントIDではなく**不変のアカウント番号**を用いる
（アカウントID変更後に退会した場合、旧IDプレフィックス配下のオブジェクトが削除されずに残るのを防ぐ）。写真一覧・詳細 API は、Service 層（`PhotoServiceImpl`）が `FileRepository.getPresignedUrl` で
**有効期限付きの署名付き URL**（pre-signed GET URL、既定 15 分。`app.s3.presign-expiry-seconds`）を
発行してレスポンスに載せ、ブラウザがストレージから直接画像を取得する。アプリサーバーは画像バイト列を中継しない。

- 署名付き URL はオブジェクト単位・GET のみ・短命。発行時点のキーに対してのみ有効で、バケットは非公開のまま。
- **オブジェクトキーにクライアント送信のファイル名を一切含めない**（パストラバーサル・特殊文字混入・
  キー衝突・他ユーザーのキー推測を防ぐ）。表示・重複判定用の元ファイル名は `photo_mst.image_file_name`
  に別途保持する。画像は登録後に不変のため、写真の編集では `image_file_path` / `image_file_name` を更新しない。
- PUT 時に `Content-Type` は検証済み拡張子から確定した値を設定し（クライアント申告値は使わない）、
  `Content-Disposition: inline` を明示する。
- 署名付き URL のホストは**発行後に差し替えない**。SigV4 は `host` を署名対象に含むため、発行済み URL の
  ホストを書き換えると署名検証に失敗する。ブラウザから到達可能なホストで署名する必要がある構成
  （S3 エンドポイントがコンテナ内部ホスト名の場合等）では、`S3Presigner` のエンドポイント自体に
  `app.s3.public-base-url` を設定する（`infrastructure/config/S3ClientConfig#s3Presigner`）。
  アップロード等のサーバー間通信を担う `S3Client` は従来どおり内部向けの `app.s3.endpoint` を使う。
  **`app.s3.public-base-url` は「S3 互換 API 自身の公開ホスト」であることが前提**。CloudFront 等の CDN を
  前段に挟むホストを設定すると、CDN ホストで計算した署名をオリジンの S3 が検証できず 403 になる。
  CDN 経由で配信する場合は CDN 側の署名機構（署名付き Cookie / URL）へ移行する必要がある。
- 削除時は、クライアント送信の `imageFilePath` を信用せず、写真番号で DB から実キーを引いて削除対象を決める
  （パス汚染・他オブジェクトの巻き込み削除の防止）。
- フロントの `sanitizeImageUrl`（`src/lib/url.ts`）と CSP `img-src` は、本番では `https:` かつ
  `NEXT_PUBLIC_IMAGE_BASE_URL` のオリジンに一致する URL のみ許可する（フェイルクローズ）。
  **開発環境（`next dev`）に限り** `http://localhost:9000`（MinIO）を追加で許可し、本番ビルドでは無効。

## portfolio-api（公開ページ向けのポートフォリオ表示API）の防御

`portfolio-api/`（Go・GraphQL）は公開中のポートフォリオを返す読み取り専用の API で、Next.js のサーバーからだけ
呼び出す前提とし、ブラウザには公開しない（CORS は設定しない）。それでも不特定のクエリを受け付ける GraphQL の性質上、
以下で攻撃面を抑える。詳細は [portfolio-api](./portfolio-api.md) を参照。

- **公開範囲**：公開中のポートフォリオ・未削除の写真だけを返す（ポートフォリオは削除すると物理削除される）。下書き・存在しないポートフォリオ・
  存在しないアカウントは区別せず `null`（一覧は空）を返し、アカウントの存在有無を推測させない
- **DB 権限の最小化**：読み取り専用ロール `portfolio_reader`（`db/photo/portfolio_reader.sql`）で接続する。
  `common.account` は `account_no`・`account_id`、`photo.photo_mst` は表示に必要な列だけに SELECT を許可し、
  撮影場所（位置情報）等の列は読めない。書き込みの権限は持たない
- **クエリの複雑度・深さの上限**（既定 300・8）、本番でのイントロスペクションの無効化、リクエストボディの上限（64KB）
- **内部エラーの抑止**：リゾルバの内部エラー（DB・ストレージの障害等）はクライアントへ `internal server error` だけを返し、
  詳細はログにだけ残す
- **画像**：Java のバックエンドと同じバケット・同じ設定（`APP_S3_*`）で署名付き URL を発行する（上記「画像ストレージと署名付きURL」と同じ前提）

公開ページ（`/portfolio/{accountId}`・`/portfolio/{accountId}/{portfolioNo}`）はログイン不要で、
Server Component から `src/lib/portfolio-api/client.ts`（`server-only`）経由でだけ portfolio-api を呼ぶ。
接続先（`PORTFOLIO_API_URL`）は `NEXT_PUBLIC_` を付けない環境変数とし、ブラウザのバンドルには含めない。

- アカウントID・ポートフォリオ番号はページ側で形式を検証し、不正な値は portfolio-api を呼ばずに 404 とする
- 画像の URL は他の画面と同じく `sanitizeImageUrl` を通し、許可されない URL は表示しない
- レスポンスは Next.js でキャッシュしない（署名付きURLの期限切れを返さないため。詳細は [portfolio-api](./portfolio-api.md) の「キャッシュ」）
- **レート制限はかからない**：公開ページは `/api/*` プロキシを通らないため、バックエンドの `RateLimitFilter` の対象外で、
  portfolio-api 自身もレート制限を持たない（HTTP サーバーのタイムアウトと、クエリの複雑度・深さの上限のみ）。
  公開ページへのリクエストは毎回 portfolio-api・DB への問い合わせになるため、本番では前段の WAF / ロードバランサで
  `/portfolio/**` のレート制限をかけること
