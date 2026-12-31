# 画面遷移図

## 画面一覧

| # | 画面名 | ビュー名 | URLパス | アクセス制御 |
|---|--------|----------|---------|-------------|
| 1 | ログイン | `login` | `/login` | 公開 |
| 2 | アカウント登録 | `account_register` | `/register` | 公開 |
| 2-1 | リカバリーコードで復旧 | `recovery` | `/recovery` | 公開 |
| 3 | アカウント一覧 | `account_list` | `/account_list` | 公開 |
| 4 | アカウント設定 | `account_setting` | `/{accountId}/account_setting` | 認証必須（本人のみ） |
| 5 | 写真一覧 | `photo_list` | `/photo/{photoAccountId}/photo_list` | 公開 |
| 6 | 写真詳細 | `photo_detail` | `/photo/{photoAccountId}/photo_detail` | 公開 |
| 7 | 写真設定 | `photo_setting` | `/photo/{photoAccountId}/photo_setting` | 認証必須（本人のみ） |
| 8 | 管理者アカウント管理 | `admin_account_management` | `/admin/account_management` | 認証必須（管理者のみ） |
| 9 | お問い合わせ投稿 | `inquiry` | `/inquiry` | 認証必須 |
| 10 | お問い合わせ一覧 | `inquiry_list` | `/inquiry/list` | 認証必須 |
| 11 | お問い合わせ詳細 | `inquiry_detail` | `/inquiry/detail` | 認証必須（本人のみ） |
| 12 | 管理者お問い合わせ管理 | `admin_inquiry_management` | `/admin/inquiry_management` | 認証必須（管理者のみ） |
| 13 | 管理者お問い合わせ詳細 | `admin_inquiry_detail` | `/admin/inquiry_management/detail` | 認証必須（管理者のみ） |
| 14 | ポートフォリオ設定（一覧） | `portfolio_setting` | `/{accountId}/portfolio_setting` | 認証必須（本人のみ） |
| 15 | ポートフォリオ作成・編集 | `portfolio_edit` | `/{accountId}/portfolio_setting/edit`（編集時は `?portfolioNo=`） | 認証必須（本人のみ） |
| 16 | ポートフォリオ公開ページ（一覧） | `portfolio_public_list` | `/portfolio/{accountId}` | 公開（公開中のポートフォリオのみ） |
| 17 | ポートフォリオ公開ページ（詳細） | `portfolio_public_detail` | `/portfolio/{accountId}/{portfolioNo}` | 公開（公開中のポートフォリオのみ） |
| 18 | ページが見つかりません（404） | `not_found` | 未マッチのURL全般 | 公開 |
| 19 | 管理者写真管理 | `admin_photo_management` | `/admin/photo_management` | 認証必須（管理者のみ） |
| 20 | 額縁テンプレート（一覧） | `frame_templates` | `/{accountId}/portfolio_setting/frame_templates` | 認証必須（本人のみ） |
| 21 | 額縁テンプレート作成・編集 | `frame_template_edit` | `/{accountId}/portfolio_setting/frame_templates/edit`（編集時は `?frameTemplateNo=`） | 認証必須（本人のみ） |
| 22 | 管理者アクセス解析 | `admin_view_statistics` | `/admin/view_statistics` | 認証必須（管理者のみ） |

### 404 の扱い

URL の動的セグメント・クエリパラメータが不正な場合（アカウントID形式でない `accountId` /
`photoAccountId`、正の整数でない `photoNo` / `inquiryNo` / `inquiryId` / `portfolioNo`（指定した場合のみ）、写真編集用クエリの片方のみ指定等）は、
ページ内にメッセージを表示するのではなく `notFound()` を呼び**HTTP 404 を返す**（`<meta name="robots"
content="noindex">` も付与される）。表示内容はルートごとの `not-found.tsx` で、従来と同じ文言を出す。

| 対象ルート | `not-found.tsx` の文言 |
|---|---|
| `/photo/{photoAccountId}/photo_list` | ギャラリーが見つかりません |
| `/photo/{photoAccountId}/photo_detail` | 写真が見つかりません |
| `/photo/{photoAccountId}/photo_setting` | 写真が見つかりません |
| `/inquiry/detail` | お問い合わせが見つかりません |
| `/admin/inquiry_management/detail` | お問い合わせが見つかりません |
| `/portfolio/{accountId}`・`/portfolio/{accountId}/{portfolioNo}` | ポートフォリオが見つかりません |
| 上記以外（`/{accountId}/account_setting` 等）・未マッチのURL | ページが見つかりません（ルートの `app/not-found.tsx`） |

認証が必要なページで未ログインの場合は 404 ではなく `<AuthGuard>` が `/login` へ退避させる
（管理者用の4画面も同様）。パラメータ検証は `<AuthGuard>` より手前で行うため、
不正なURLは未ログインでも 404 になる。

ポートフォリオの公開ページでは、形式が正しくても下書き・削除済み・存在しないポートフォリオの詳細は 404 になる。
一覧は存在しないアカウントでも 404 にはせず、「公開中のポートフォリオはありません」を表示する
（portfolio-api がアカウントの存在有無を区別しないため。[portfolio-api](../architecture/portfolio-api.md) 参照）。
一覧のクエリパラメータ（検索語 `keyword`・表示するページ数 `page`）は不正でも 404 にはしない。`page` は正の整数でない場合は1、
上限（50）を超える場合は50として扱う。

---

## 全体遷移図

```mermaid
graph TD
    subgraph 認証フロー
        ROOT["/ （ルート）"] -->|リダイレクト| LOGIN["ログイン\n/login"]
        LOGIN -->|ログイン成功| PHOTO_LIST
        LOGIN -->|ログイン失敗| LOGIN
        LOGIN -->|アカウント作成リンク| REGISTER["アカウント登録\n/register"]
        REGISTER -->|登録成功（リカバリーコードの保管後）| LOGIN
        LOGIN -->|パスキーを失った場合のリンク| RECOVERY["リカバリーコードで復旧\n/recovery"]
        RECOVERY -->|復旧成功| ACCOUNT_SETTING_R["アカウント設定\n/{id}/account_setting"]
        REGISTER -->|← back| LOGIN
    end

    subgraph メイン画面
        ACCOUNT_LIST["アカウント一覧<br/>/account_list"]
        PHOTO_LIST["写真一覧<br/>/photo/{id}/photo_list"]
        PHOTO_DETAIL["写真詳細<br/>/photo/{id}/photo_detail"]
        PHOTO_SETTING["写真設定<br/>/photo/{id}/photo_setting"]
        ACCOUNT_SETTING["アカウント設定<br/>/{id}/account_setting"]
        INQUIRY["お問い合わせ投稿<br/>/inquiry"]
        INQUIRY_LIST["お問い合わせ一覧<br/>/inquiry/list"]
        INQUIRY_DETAIL["お問い合わせ詳細<br/>/inquiry/detail"]
        PORTFOLIO_SETTING["ポートフォリオ設定<br/>/{id}/portfolio_setting"]
        PORTFOLIO_EDIT["ポートフォリオ作成・編集<br/>/{id}/portfolio_setting/edit"]
        FRAME_TEMPLATES["額縁テンプレート（一覧）<br/>/{id}/portfolio_setting/frame_templates"]
        FRAME_TEMPLATE_EDIT["額縁テンプレート作成・編集<br/>/{id}/portfolio_setting/frame_templates/edit"]
        PORTFOLIO_PUBLIC_LIST["ポートフォリオ公開ページ（一覧）<br/>/portfolio/{id}"]
        PORTFOLIO_PUBLIC_DETAIL["ポートフォリオ公開ページ（詳細）<br/>/portfolio/{id}/{no}"]
    end

    subgraph 管理者画面
        ADMIN_ACCOUNT["管理者アカウント管理<br/>/admin/account_management"]
        ADMIN_INQUIRY["管理者お問い合わせ管理<br/>/admin/inquiry_management"]
        ADMIN_INQUIRY_DETAIL["管理者お問い合わせ詳細<br/>/admin/inquiry_management/detail"]
        ADMIN_PHOTO["管理者写真管理<br/>/admin/photo_management"]
        ADMIN_VIEW_STATISTICS["管理者アクセス解析<br/>/admin/view_statistics"]
    end

    ACCOUNT_LIST -->|ギャラリーボタン| PHOTO_LIST
    ACCOUNT_LIST -->|ポートフォリオを見る| PORTFOLIO_PUBLIC_LIST
    PHOTO_LIST -->|写真選択| PHOTO_DETAIL
    PHOTO_LIST -->|＋写真追加| PHOTO_SETTING
    PHOTO_DETAIL -->|← back| PHOTO_LIST
    PHOTO_DETAIL -->|編集アイコン| PHOTO_SETTING
    PHOTO_DETAIL -->|削除成功| PHOTO_LIST
    PHOTO_DETAIL -->|削除成功・公開中のポートフォリオが下書きに戻った<br/>（通知ダイアログのリンク）| PORTFOLIO_EDIT
    PORTFOLIO_SETTING -->|新規作成・テーマ選択| PORTFOLIO_EDIT
    PORTFOLIO_SETTING -->|額縁テンプレート| FRAME_TEMPLATES
    FRAME_TEMPLATES -->|新規作成・編集| FRAME_TEMPLATE_EDIT
    PORTFOLIO_EDIT -->|額縁テンプレートを管理・作成（額縁型・アルバム型）| FRAME_TEMPLATES
    PORTFOLIO_EDIT -->|一覧へ戻る（左上）・削除成功（復元不可の確認後）| PORTFOLIO_SETTING
    PORTFOLIO_SETTING -->|公開中の行の公開ページリンク（別タブ）| PORTFOLIO_PUBLIC_DETAIL
    PORTFOLIO_EDIT -->|公開ページを見る（公開中のみ・別タブ）| PORTFOLIO_PUBLIC_DETAIL
    PORTFOLIO_PUBLIC_LIST -->|ポートフォリオ選択| PORTFOLIO_PUBLIC_DETAIL
    PORTFOLIO_PUBLIC_DETAIL -->|← {id} のポートフォリオ一覧| PORTFOLIO_PUBLIC_LIST
    PHOTO_SETTING -->|登録/更新成功| PHOTO_LIST
    PHOTO_SETTING -->|更新成功・地図型のポートフォリオが下書きに戻った<br/>（成功モーダルのリンク）| PORTFOLIO_EDIT
    PHOTO_SETTING -->|← back| PHOTO_LIST
    ACCOUNT_SETTING -->|← back| PHOTO_LIST
    ACCOUNT_SETTING -->|PW変更| LOGIN
    ACCOUNT_SETTING -->|アカウント削除| LOGIN

    INQUIRY_LIST -->|新規お問い合わせ| INQUIRY
    INQUIRY -->|登録成功| INQUIRY_LIST
    INQUIRY_LIST -->|件名選択| INQUIRY_DETAIL
    INQUIRY_DETAIL -->|← back| INQUIRY_LIST
    ADMIN_INQUIRY -->|件名選択| ADMIN_INQUIRY_DETAIL
    ADMIN_INQUIRY_DETAIL -->|← back| ADMIN_INQUIRY
    ADMIN_VIEW_STATISTICS -->|写真ごとの閲覧数のテーマ（別タブ）| PHOTO_DETAIL
    ADMIN_VIEW_STATISTICS -->|写真詳細のアカウントごとの閲覧数のアカウント名（別タブ）| PHOTO_LIST
    ADMIN_VIEW_STATISTICS -->|ポートフォリオごとの閲覧数のテーマ（別タブ）| PORTFOLIO_PUBLIC_DETAIL
    ADMIN_VIEW_STATISTICS -->|ポートフォリオのアカウントごとの閲覧数のアカウント名（別タブ）| PORTFOLIO_PUBLIC_LIST

    REGISTER -->|登録失敗| REGISTER
    ACCOUNT_SETTING -->|更新失敗| ACCOUNT_SETTING
    PHOTO_DETAIL -->|削除失敗| PHOTO_DETAIL
    PHOTO_SETTING -->|登録/更新失敗| PHOTO_SETTING
```

---

## 共通メニュー遷移

全画面のハンバーガーメニューから以下の遷移が可能です。

```mermaid
graph LR
    MENU["ハンバーガーメニュー"]

    MENU -->|"Sign In<br/>（未認証時）"| LOGIN["ログイン<br/>/login"]
    MENU -->|"Photographers"| ACCOUNT_LIST["アカウント一覧<br/>/account_list"]
    MENU -->|"Inquiry<br/>（認証済み時）"| INQUIRY_LIST["お問い合わせ一覧<br/>/inquiry/list"]
    MENU -->|"My Gallery<br/>（認証済み時）"| PHOTO_LIST["写真一覧<br/>/photo/{id}/photo_list"]
    MENU -->|"Account Setting<br/>（認証済み時）"| ACCOUNT_SETTING["アカウント設定<br/>/{id}/account_setting"]
    MENU -->|"My Portfolio<br/>（認証済み時。My Galleryの直下）"| PORTFOLIO_SETTING["ポートフォリオ設定<br/>/{id}/portfolio_setting"]
    MENU -->|"Sign Out<br/>（認証済み時）"| LOGOUT["ログアウト → /login"]
```

---

## 認証フロー詳細

```mermaid
sequenceDiagram
    actor User as ユーザー
    participant Login as ログイン画面
    participant Register as アカウント登録画面
    participant Recovery as 復旧画面
    participant API as REST API
    participant PhotoList as 写真一覧画面

    Note over User, PhotoList: アカウント登録フロー
    User->>Login: /login にアクセス
    User->>Login: アカウント作成リンクをクリック
    Login->>Register: /register に遷移
    User->>Register: フォーム入力・送信
    Register->>API: POST /api/v1/accounts/signup-options
    API-->>Register: 新規登録オプション（チャレンジ・ユーザーハンドル）
    Register->>Register: 端末でパスキーを作成（生体認証・PIN）
    Register->>API: POST /api/v1/accounts（登録レスポンス＋プロフィール）
    API-->>Register: 登録成功（リカバリーコード10個）
    Register->>Register: リカバリーコードを表示（コピー・ダウンロード）
    User->>Register: 「保管しました」をクリック
    Register->>Login: /login に遷移

    Note over User, PhotoList: ログインフロー（パスキーのみ）
    User->>Login: 「パスキーでログイン」をクリック
    Login->>API: POST /api/v1/auth/passkey/options
    API-->>Login: 認証オプション（チャレンジ）
    Login->>Login: 端末のパスキーで署名（生体認証・PIN）
    Login->>API: POST /api/v1/auth/passkey/login
    API-->>Login: JWT発行（アクセストークン + リフレッシュトークン）
    Login->>PhotoList: /photo/{id}/photo_list にリダイレクト

    Note over User, PhotoList: リカバリーコードによる復旧フロー（パスキーをすべて失った場合）
    User->>Login: 「パスキーを失った場合」リンクをクリック
    Login->>Recovery: /recovery に遷移
    User->>Recovery: アカウントID・リカバリーコードを入力・送信
    Recovery->>API: POST /api/v1/auth/recovery/options
    API-->>Recovery: 新しいパスキーの登録オプション（コードは使用済みになる）
    Recovery->>Recovery: 端末に新しいパスキーを作成
    Recovery->>API: POST /api/v1/auth/recovery/login
    API-->>Recovery: パスキー登録・JWT発行
    Recovery->>Recovery: /{id}/account_setting に遷移
```

---

## 写真管理フロー詳細

```mermaid
sequenceDiagram
    actor User as ユーザー
    participant List as 写真一覧画面
    participant Detail as 写真詳細画面
    participant Setting as 写真設定画面
    participant API as REST API

    Note over User, API: 写真閲覧フロー
    User->>List: /photo/{id}/photo_list にアクセス
    List->>API: GET /api/v1/accounts/{id}/photos
    API-->>List: 写真データ返却
    User->>List: もっと見るボタン
    List->>API: GET（ページ追加読み込み）
    User->>List: 写真サムネイル選択
    List->>Detail: /photo/{id}/photo_detail に遷移

    Note over User, API: 写真登録フロー
    User->>List: ＋写真追加ボタン
    List->>Setting: /photo/{id}/photo_setting に遷移
    User->>Setting: 画像アップロード・メタデータ入力・送信
    Setting->>API: POST /api/v1/accounts/{id}/photos
    API-->>Setting: 登録成功
    Setting->>Setting: モーダル表示
    Setting->>List: /photo/{id}/photo_list に遷移

    Note over User, API: 写真編集フロー
    User->>Detail: 編集アイコンをクリック
    Detail->>Setting: /photo/{id}/photo_setting に遷移
    User->>Setting: メタデータ編集・送信
    Setting->>API: PUT /api/v1/accounts/{id}/photos
    API-->>Setting: 更新成功
    Setting->>List: /photo/{id}/photo_list に遷移

    Note over User, API: 写真削除フロー
    User->>Detail: 削除アイコンをクリック
    Detail->>API: DELETE /api/v1/accounts/{id}/photos
    API-->>Detail: 削除成功（写真を使用していたポートフォリオから除外し、公開中のものは下書きに戻す）
    alt 下書きに戻したポートフォリオがない
        Detail->>List: /photo/{id}/photo_list に遷移
    else 下書きに戻したポートフォリオがある
        Detail->>Detail: 「確認して公開してください」の通知ダイアログと、各ポートフォリオの編集画面へのリンクを表示
        User->>Detail: 「写真一覧へ」を押す、またはリンクで編集画面へ移動
        Detail->>List: /photo/{id}/photo_list に遷移
    end
```

---

## ポートフォリオ設定フロー詳細

```mermaid
sequenceDiagram
    actor User as ユーザー
    participant List as ポートフォリオ設定（一覧）
    participant Edit as ポートフォリオ作成・編集
    participant API as REST API

    User->>List: /{id}/portfolio_setting にアクセス
    List->>API: GET /api/v1/accounts/{id}/portfolios?pageNo=1
    API-->>List: 一覧（下書きを含む。表示順に20件）と、最後のページかどうか
    List->>API: GET /api/v1/accounts/{id}/portfolios/upper-limit
    API-->>List: 作成数が上限に達しているか（達している場合は「新規作成」を押せず、その旨を表示）
    User->>List: 検索語で絞り込み（検索）
    List->>API: GET /api/v1/accounts/{id}/portfolios?keyword=&pageNo=1
    API-->>List: テーマ・タグ名のいずれかに部分一致する一覧（OR条件。1ページ目から取得し直す）
    User->>List: 「＋もっと見る」（最後のページでない場合のみ表示）
    List->>API: GET /api/v1/accounts/{id}/portfolios?keyword=&pageNo={次のページ}
    API-->>List: 次の20件（一覧の末尾に追加）
    User->>List: 行の「↑」「↓」で並び替え（絞り込み中は不可。読み込み済みの最後の行は、続きがある間は下へ移動不可）
    List->>API: PUT /api/v1/accounts/{id}/portfolios/{no}/display-order
    API-->>List: 全件の並びで隣のポートフォリオと入れ替えて保存（失敗した場合は一覧を1ページ目から取得し直す）
    User->>List: 新規作成
    List->>Edit: /{id}/portfolio_setting/edit に遷移
    User->>Edit: 「写真を選択」で写真選択ダイアログを開く
    Edit->>API: GET /api/v1/accounts/{id}/portfolio-photos?keyword=&pageNo=
    API-->>Edit: 本人の写真（写真番号の降順。検索語がタイトル・撮影場所の名前・住所・タグ名のいずれかに部分一致。写真の枠は向きに合わせた縦横比で表示）
    User->>Edit: 上段の未選択の写真を押して下段の選択済みへ移し（選択済みを押すと解除）、「完了」（「キャンセル」では選択を反映しない）
    User->>Edit: テーマ・説明文・タグ（「＋タグを追加」）・テンプレート・写真の並べ替え・テンプレート固有の設定を入力（グリッド型は写真ごとの設定なし）
    User->>Edit: 「プレビューを表示」（保存ボタンの左）でレイアウトをダイアログで確認（フィーチャー型・グリッド型）
    User->>Edit: 下書きとして登録（写真が0枚の場合は、下書きでもエラーを表示して登録しない）
    Edit->>API: POST /api/v1/accounts/{id}/portfolios
    API-->>Edit: 登録成功（下書き。結果はダイアログで通知）。作成数が権限ごとの上限（下書きを含む。mini-user・normal-userの上限は環境変数で決まり、special-user・administratorは上限なし）に達している場合はエラーを表示
    Edit->>Edit: ?portfolioNo= 付きのURLへ切り替え（登録した内容は保持したまま、読み込み直さない）
    User->>Edit: 公開する（未保存の変更がある間は押せない。フィーチャー型でテーマが未入力の写真がある場合は、その欄の下に赤字で警告して送信しない）
    Edit->>API: PUT /api/v1/accounts/{id}/portfolios/{no}/status
    API-->>Edit: 公開成功（結果はダイアログで通知。公開に必要な設定が不足している場合はエラーを表示）
    Edit->>Edit: 「保存する」「下書きに戻す」の下に「公開ページを見る」リンクを表示
```

---

## ポートフォリオ公開ページフロー詳細

公開ページは Server Component で描画し、Next.js のサーバーから portfolio-api（GraphQL）を呼ぶ（ブラウザからは呼ばない）。
詳細ページの表示後、閲覧の記録だけはブラウザから REST API（Java）へ送る（ログイン中の閲覧者を特定するため。[portfolio-api](../architecture/portfolio-api.md) 参照）。

```mermaid
sequenceDiagram
    actor Visitor as 閲覧者（未ログイン可）
    participant List as 公開ページ（一覧）
    participant Detail as 公開ページ（詳細）
    participant GQL as portfolio-api（GraphQL）
    participant API as REST API

    Visitor->>List: /portfolio/{id} にアクセス
    List->>GQL: publishedPortfolios(accountId, limit: 20)
    GQL-->>List: 公開中のポートフォリオ一覧（所有者が設定した表示順に20件。なければ空）と、続きがあるかどうか
    Visitor->>List: 検索語（テーマ・タグ）で検索
    List->>List: /portfolio/{id}?keyword= に遷移（GET）
    List->>GQL: publishedPortfolios(accountId, keyword, limit: 20)
    GQL-->>List: テーマ・タグ名のいずれかに部分一致する一覧（OR条件）
    Visitor->>List: 「＋もっと見る」（続きがある場合のみ表示）
    List->>List: /portfolio/{id}?keyword=&page={次のページ} に遷移（スクロール位置は保つ）
    List->>GQL: publishedPortfolios(accountId, keyword, limit: page × 20)
    GQL-->>List: 先頭から page × 20 件（続きが下に追加されたように表示される）
    Visitor->>List: ポートフォリオを選択
    List->>Detail: /portfolio/{id}/{no} に遷移
    Detail->>GQL: publishedPortfolio(accountId, portfolioNo)
    alt 公開中
        GQL-->>Detail: テーマ・説明文・タグ・テンプレートごとのレイアウト（画像は署名付きURL）
        Detail->>Detail: テンプレート（フィーチャー型・グリッド型）で描画
        Detail->>API: POST /api/v1/accounts/{id}/portfolios/{no}/views（遷移元 document.referrer。ログイン中はアクセストークン付き）
        API-->>Detail: 204（公開中・所有者本人以外の閲覧なら閲覧ログを記録。失敗しても表示は変えない）
    else 下書き・削除済み・存在しない
        GQL-->>Detail: null
        Detail->>Detail: 404（ポートフォリオが見つかりません）
    end
```

---

## アカウント設定フロー詳細

```mermaid
sequenceDiagram
    actor User as ユーザー
    participant Setting as アカウント設定画面
    participant API as REST API
    participant Login as ログイン画面

    User->>Setting: /{id}/account_setting にアクセス
    User->>Setting: プロフィール情報を編集・送信

    alt 通常の更新
        Setting->>API: PUT /api/v1/accounts/{id}
        API-->>Setting: 更新成功
        Setting->>Setting: モーダル表示（5秒で自動クローズ）
    else 更新失敗（アカウントID重複）
        Setting->>API: PUT /api/v1/accounts/{id}
        API-->>Setting: エラー返却
        Setting->>Setting: エラーメッセージ表示
    end

    Note over User, Login: アカウント削除フロー
    User->>Setting: アカウント削除ボタンをクリック
    Setting->>Setting: 確認ダイアログ表示
    User->>Setting: 「はい」をクリック
    Setting->>API: POST /api/v1/accounts/{id}/reauthentication-options
    API-->>Setting: 本人確認オプション（本人のパスキーに限定）
    Setting->>Setting: 端末のパスキーで署名（生体認証・PIN）
    Setting->>API: POST /api/v1/accounts/{id}/deletion（本人確認の認証レスポンス）
    API-->>Setting: 削除成功
    Setting->>Setting: ログアウト
    Setting->>Setting: 削除完了モーダル表示
    Setting->>Login: 3秒後に /login に遷移
```

---

## お気に入りフロー

```mermaid
sequenceDiagram
    actor User as ユーザー
    participant Detail as 写真詳細画面
    participant API as REST API

    User->>Detail: お気に入りアイコンをクリック

    alt お気に入り追加
        Detail->>API: POST /api/v1/photos/favorites
        API-->>Detail: 成功
        Detail->>Detail: アイコン状態を切替
    else お気に入り解除
        Detail->>API: DELETE /api/v1/photos/favorites
        API-->>Detail: 成功
        Detail->>Detail: アイコン状態を切替
    end
```

---

## 管理者アカウント管理フロー

```mermaid
sequenceDiagram
    actor Admin as 管理者
    participant Management as 管理者アカウント管理画面
    participant API as REST API

    Admin->>Management: /admin/account_management にアクセス
    Management->>API: GET /api/v1/admin/accounts
    API-->>Management: アカウント一覧返却

    alt アカウントロック解除
        Admin->>Management: ロック解除ボタンをクリック
        Management->>Management: 確認ダイアログ表示
        Admin->>Management: OK
        Management->>API: PATCH /api/v1/admin/accounts/{accountNo}/unlock
        API-->>Management: 成功
        Management->>Management: 一覧を再取得・更新
    else アカウント強制ロック
        Admin->>Management: 強制ロックボタンをクリック
        Management->>Management: 確認ダイアログ表示
        Admin->>Management: OK
        Management->>API: PATCH /api/v1/admin/accounts/{accountNo}/lock
        API-->>Management: 成功
        Management->>Management: 一覧を再取得・更新
    else 権限変更
        Admin->>Management: 権限「編集」ボタンをクリック
        Management->>Management: 権限編集ダイアログ表示（自身の行は非表示）
        Admin->>Management: 権限を選択して「登録」
        Management->>API: PUT /api/v1/admin/accounts/{accountNo}/authority
        API-->>Management: 成功
        Management->>Management: 一覧を再取得・更新
    end
```

---

## お問い合わせフロー

```mermaid
sequenceDiagram
    actor User as ユーザー
    participant Form as お問い合わせ投稿画面
    participant List as お問い合わせ一覧画面
    participant Detail as お問い合わせ詳細画面
    participant API as REST API

    Note over User, API: 投稿フロー
    User->>Form: /inquiry にアクセス
    User->>Form: 件名・本文を入力・送信
    Form->>API: POST /api/v1/inquiries
    API-->>Form: 登録成功
    Form->>Form: モーダル表示
    Form->>List: /inquiry/list に遷移

    Note over User, API: 一覧・詳細閲覧フロー
    User->>List: /inquiry/list にアクセス
    List->>API: GET /api/v1/inquiries
    API-->>List: お問い合わせ一覧返却（未読の返信はバッジ表示）
    User->>List: 「もっと見る」ボタン
    List->>API: GET（ページ追加読み込み）
    User->>List: 件名を選択
    List->>Detail: /inquiry/detail?inquiryNo={no} に遷移
    Detail->>API: GET /api/v1/inquiries/{inquiryNo}
    API-->>Detail: 詳細・返信一覧を返却（副作用なし）
    Detail->>API: POST /api/v1/inquiries/{inquiryNo}/read（表示後に既読化）
    API-->>Detail: 既読化成功（失敗しても詳細表示は妨げない）
    User->>Detail: 「← back」リンク
    Detail->>List: /inquiry/list に遷移

    Note over User, API: 取り下げフロー
    User->>Detail: 「このお問い合わせを取り下げる」リンク
    Detail->>Detail: 確認ダイアログ表示
    User->>Detail: 「取り下げる」
    Detail->>API: POST /api/v1/inquiries/{inquiryNo}/withdrawal
    API-->>Detail: 取り下げ成功（ステータスが取り下げへ遷移。以降は管理者からの返信不可）
    Detail->>Detail: ステータス表示を更新
```

---

## 管理者お問い合わせ管理フロー

```mermaid
sequenceDiagram
    actor Admin as 管理者
    participant Management as 管理者お問い合わせ管理画面
    participant Detail as 管理者お問い合わせ詳細画面
    participant API as REST API

    Admin->>Management: /admin/inquiry_management にアクセス
    Management->>API: GET /api/v1/admin/inquiries
    API-->>Management: 全アカウントのお問い合わせ一覧返却
    Admin->>Management: ステータスで絞り込み
    Management->>API: GET /api/v1/admin/inquiries?statusKbn={kbn}
    API-->>Management: 絞り込み結果返却
    Admin->>Management: 件名を選択
    Management->>Detail: /admin/inquiry_management/detail?inquiryId={id} に遷移
    Detail->>API: GET /api/v1/admin/inquiries/{inquiryId}
    API-->>Detail: 詳細・返信一覧を返却

    Admin->>Detail: 返信内容を入力して送信
    Detail->>API: POST /api/v1/admin/inquiries/{inquiryId}/replies
    API-->>Detail: 登録成功（ステータスが回答済みへ自動遷移）
    Detail->>Detail: 詳細を再取得・返信履歴に反映

    Admin->>Detail: 「← back」リンク
    Detail->>Management: /admin/inquiry_management に遷移
```

---

## 管理者写真管理フロー

不適切な画像の通報は既存のお問い合わせで受け付け、管理者が写真管理画面から該当の写真を非公開にする。
非公開にした写真は所有者本人以外（未ログインを含む）には写真一覧・写真詳細・公開ポートフォリオで表示されず、
所有者本人には写真一覧で「管理者により非公開」のバッジ、写真詳細で通知を表示する。
公開ポートフォリオのグリッド型では、非公開の写真の枠だけを空けて行の構成を保つ。
ポートフォリオ編集画面では、非公開の写真に「管理者により非公開」のバッジと外すよう案内を表示し（プレビューにもバッジを表示）、
外すまで保存・公開できない。

```mermaid
sequenceDiagram
    actor Admin as 管理者
    participant Management as 管理者写真管理画面
    participant API as REST API

    Admin->>Management: /admin/photo_management にアクセス
    Management->>API: GET /api/v1/admin/photos
    API-->>Management: 全アカウントの写真一覧返却（非公開の写真を含む。登録日時の新しい順）
    Admin->>Management: アカウントID・公開状態で絞り込み
    Management->>API: GET /api/v1/admin/photos?accountId={id}&isHiddenByAdmin={bool}
    API-->>Management: 絞り込み結果返却

    alt 非公開にする
        Admin->>Management: 「非公開にする」ボタンをクリック
        Management->>Management: 確認ダイアログ表示（理由の入力必須）
        Admin->>Management: 理由を入力して「実行」
        Management->>API: PUT /api/v1/admin/photos/{accountNo}/{photoNo}/visibility（isHiddenByAdmin=true）
        API-->>Management: 成功（操作履歴を記録）
        Management->>Management: 該当の写真の状態のみ更新（リードレプリカの遅延を避けるため一覧は再取得しない）
    else 非公開を解除
        Admin->>Management: 「非公開を解除」ボタンをクリック
        Management->>Management: 確認ダイアログ表示（理由の入力必須）
        Admin->>Management: 理由を入力して「実行」
        Management->>API: PUT /api/v1/admin/photos/{accountNo}/{photoNo}/visibility（isHiddenByAdmin=false）
        API-->>Management: 成功（操作履歴を記録）
        Management->>Management: 該当の写真の状態のみ更新
    end
```

---

## 管理者アクセス解析フロー

写真詳細の閲覧ログ（`photo.photo_view_log`）とポートフォリオ公開ページの閲覧ログ（`photo.portfolio_view_log`）を、
閲覧日時（`created_at`。日本時間の開始日〜終了日、両端を含む）で絞り込み、閲覧数の多い順に横棒グラフで表示する。
集計は「写真・ポートフォリオごと（上位100件）」「所有者アカウントごと（上位100件）」
「アカウントごとの写真・ポートフォリオ別の内訳（上位100アカウント。各アカウントの上位5件を個別に、残りを「その他」として積み上げる）」
「閲覧者の国ごと（全件。国を解決できなかった閲覧は「不明」）」の4つ。
写真は論理削除のため削除済みの写真への閲覧も集計に含み、ポートフォリオは削除時にログも削除されるため存在するもののみが対象となる。
閲覧ログは同じ対象・送信元IP・閲覧者の記録を一定時間（既定30分）内なら1回だけ残し、保持期間（既定395日）を過ぎた行は削除するため、
閲覧数は「時間幅ごとの閲覧者数」に近い値で、集計できる期間も保持期間内に限られる（詳細は `doc/architecture/security.md`）。

```mermaid
sequenceDiagram
    actor Admin as 管理者
    participant Statistics as 管理者アクセス解析画面
    participant API as REST API

    Admin->>Statistics: /admin/view_statistics にアクセス
    Statistics->>API: GET /api/v1/admin/view-statistics/photos?fromDate={30日前}&toDate={今日}
    API-->>Statistics: 写真詳細の4つの集計を返却
    alt 集計対象を切り替え
        Admin->>Statistics: 「ポートフォリオ」を選択
        Statistics->>API: GET /api/v1/admin/view-statistics/portfolios?fromDate=&toDate=
        API-->>Statistics: ポートフォリオの4つの集計を返却
    else 期間を変更
        Admin->>Statistics: 開始日・終了日を入力して「集計」
        Statistics->>Statistics: 開始日が終了日より後ならエラー表示（APIは呼ばない）
        Statistics->>API: GET /api/v1/admin/view-statistics/{photos|portfolios}?fromDate=&toDate=
        API-->>Statistics: 集計結果を返却
    end
    opt 閲覧対象・アカウントを開く（別タブ）
        Admin->>Statistics: 写真・ポートフォリオごとの閲覧数のテーマを選択
        Statistics-->>Admin: 写真詳細／ポートフォリオ公開ページ（詳細）を別タブで開く
        Admin->>Statistics: アカウントごとの閲覧数のアカウント名を選択
        Statistics-->>Admin: 写真一覧／ポートフォリオ公開ページ（一覧）を別タブで開く
    end
```

管理者が別タブで写真詳細・ポートフォリオ公開ページを開くと、所有者本人ではないため通常の閲覧と同様に閲覧ログが記録される。
また、論理削除済みの写真や下書きに戻したポートフォリオは集計には残るが、リンク先は「見つかりません」の表示になる。

---

## 遷移詳細テーブル

### ルート (`/`)

| 条件 | 遷移先 |
|------|--------|
| 常時 | `/login` にリダイレクト |

### ログイン (`/login`)

| 操作 | 遷移先 | 方式 |
|------|--------|------|
| パスキーでのログイン成功 | `/photo/{accountId}/photo_list` | AJAX（POST /api/v1/auth/passkey/options → passkey/login） |
| ログイン失敗 | `/login`（エラー表示） | 画面内表示 |
| パスキーの選択をキャンセル | `/login`（エラー表示なし） | 画面内 |
| 「アカウント作成」リンク | `/register` | リンク |
| 「パスキーを失った場合」リンク | `/recovery` | リンク |

### アカウント登録 (`/register`)

| 操作 | 遷移先 | 方式 |
|------|--------|------|
| 登録成功 | `/login` | AJAX（signup-options → 端末でパスキー作成 → accounts） → リカバリーコード表示モーダル → 「保管しました」 |
| 登録失敗（重複） | `/register`（エラー表示） | 画面内表示 |
| 登録失敗（その他） | 同画面（エラー表示） | 画面内表示 |
| 「← back」リンク | `/login` | リンク |

### リカバリーコードで復旧 (`/recovery`)

| 操作 | 遷移先 | 方式 |
|------|--------|------|
| 復旧成功 | `/{accountId}/account_setting` | AJAX（recovery/options → 端末でパスキー作成 → recovery/login） |
| 復旧失敗（アカウントID・コード不正、ロック中） | `/recovery`（エラー表示） | 画面内表示 |
| 「← back」リンク | `/login` | リンク |

### アカウント一覧 (`/account_list`)

一覧にはアカウント名と「ギャラリーを見る」「ポートフォリオを見る」リンクのみを表示し、アカウントID（ログインID）は
画面に表示しない（他ユーザーのログインID列挙を避けるため）。

| 操作 | 遷移先 | 方式 |
|------|--------|------|
| 「ギャラリー」ボタン | `/photo/{accountId}/photo_list` | リンク |
| 「ポートフォリオを見る」リンク | `/portfolio/{accountId}` | リンク |
| メニュー「Sign In」 | `/login` | リンク（未認証時） |
| メニュー「My Gallery」 | `/photo/{accountId}/photo_list` | リンク（認証済み時） |
| メニュー「Sign Out」 | `/login` | ログアウト |

### アカウント設定 (`/{accountId}/account_setting`)

| 操作 | 遷移先 | 方式 |
|------|--------|------|
| 更新成功 | 同画面（モーダル表示） | AJAX |
| パスキーの登録・削除、リカバリーコードの再発行 | 同画面 | パスキーによる本人確認 → AJAX |
| 更新失敗（重複） | 同画面（エラー表示） | 画面内表示 |
| 更新失敗（その他） | 同画面（エラー表示） | 画面内表示 |
| アカウント削除 → 成功 | `/login` | AJAX → ログアウト → モーダル → 3秒後リダイレクト |
| アカウント削除 → 失敗 | 同画面（エラー表示） | 画面内表示 |
| 「← back」リンク | `/photo/{accountId}/photo_list` | リンク |
| メニュー「Sign Out」 | `/login` | ログアウト |

### 写真一覧 (`/photo/{photoAccountId}/photo_list`)

| 操作 | 遷移先 | 方式 |
|------|--------|------|
| 写真サムネイル選択 | `/photo/{photoAccountId}/photo_detail` | リンク |
| 「＋写真追加」ボタン | `/photo/{photoAccountId}/photo_setting` | リンク（本人のみ） |
| 「もっと見る」ボタン | 同画面（追加読み込み） | AJAX |
| 絞り込みフィルター | 同画面（再読み込み） | AJAX |
| メニュー「Photographers」 | `/account_list` | リンク |
| メニュー「My Gallery」 | `/photo/{accountId}/photo_list` | リンク |
| メニュー「Account Setting」 | `/{accountId}/account_setting` | リンク |
| メニュー「Sign Out」 | `/login` | ログアウト |

### 写真詳細 (`/photo/{photoAccountId}/photo_detail`)

| 操作 | 遷移先 | 方式 |
|------|--------|------|
| 編集アイコン | `/photo/{photoAccountId}/photo_setting` | リンク（本人のみ） |
| 削除アイコン → 成功 | `/photo/{photoAccountId}/photo_list` | AJAX → モーダル → リダイレクト |
| 削除アイコン → 成功（公開中のポートフォリオが下書きに戻った） | 同画面（通知ダイアログ）→「写真一覧へ」で `/photo/{photoAccountId}/photo_list`、リンクで `/{accountId}/portfolio_setting/edit?portfolioNo={no}` | AJAX → 通知ダイアログ |
| 削除アイコン → 失敗 | 同画面（エラー表示） | 画面内表示 |
| お気に入りアイコン | 同画面（状態切替） | AJAX（認証済み時のみ） |
| 「← back」リンク | `/photo/{photoAccountId}/photo_list` | リンク |
| メニュー「Photographers」 | `/account_list` | リンク |
| メニュー「My Gallery」 | `/photo/{accountId}/photo_list` | リンク |
| メニュー「Account Setting」 | `/{accountId}/account_setting` | リンク |
| メニュー「Sign Out」 | `/login` | ログアウト |

### 写真設定 (`/photo/{photoAccountId}/photo_setting`)

| 操作 | 遷移先 | 方式 |
|------|--------|------|
| 登録/更新成功 | `/photo/{photoAccountId}/photo_list` | AJAX → モーダル → フォーム送信 |
| 更新成功（撮影場所を消す・位置情報を非公開にしたことで、公開中の地図型のポートフォリオに地図に表示できる写真がなくなり、下書きに戻った） | 同画面（成功モーダルに、下書きに戻した旨と撮影場所を確認して公開し直すよう促すメッセージ）→ リンクで `/{accountId}/portfolio_setting/edit?portfolioNo={no}` | AJAX → モーダル |
| 登録/更新失敗 | 同画面（エラー表示） | 画面内表示 |
| 「← back」リンク | `/photo/{photoAccountId}/photo_list` | リンク |
| メニュー「Sign Out」 | `/login` | ログアウト |

### ポートフォリオ設定（一覧） (`/{accountId}/portfolio_setting`)

| 操作 | 遷移先 | 方式 |
|------|--------|------|
| 「新規作成」ボタン | `/{accountId}/portfolio_setting/edit` | リンク（作成数が権限ごとの上限に達している場合は押せず、その旨を表示） |
| 「額縁テンプレート」ボタン（「新規作成」の左） | `/{accountId}/portfolio_setting/frame_templates` | リンク |
| 検索語（テーマ・タグ）を入力して「検索」／「クリア」 | 同画面（一覧を絞り込み／解除） | AJAX（テーマ・タグ名のいずれかに部分一致。OR条件） |
| 「＋もっと見る」ボタン | 同画面（次の20件を追加読み込み） | AJAX（最後のページでない場合のみ表示） |
| 行の「並び順」列の「↑」「↓」ボタン | 同画面（隣のポートフォリオと入れ替えて保存） | AJAX（絞り込み中は不可。読み込み済みの最後の行は、続きがある間は下へ移動不可。公開ページの一覧も同じ順に並ぶ） |
| テーマ選択 | `/{accountId}/portfolio_setting/edit?portfolioNo={no}` | リンク |
| 公開中の行の「公開ページ」列の「表示」リンク | `/portfolio/{accountId}/{portfolioNo}` | リンク（公開中のみ・別タブ） |

### ポートフォリオ作成・編集 (`/{accountId}/portfolio_setting/edit`)

| 操作 | 遷移先 | 方式 |
|------|--------|------|
| 「写真を選択」ボタン（未選択の間は写真の見出しの下、選択後は写真の一覧の下。グリッド型は行の枚数の合計と写真の枚数をボタンの上に表示） | 同画面（写真選択ダイアログ。写真の枠は向きに合わせた縦横比） | AJAX（本人専用の写真検索APIで取得） |
| 写真選択ダイアログで検索語を入力して「検索」 | 同画面（未選択の写真を絞り込み） | AJAX（タイトル・撮影場所の名前・住所・タグ名のいずれかに部分一致） |
| 写真選択ダイアログの上段（未選択）の写真／下段（選択済み）の写真 | 同画面（選択済みの末尾へ追加／選択を解除して未選択へ戻す） | 画面内表示 |
| 写真選択ダイアログの「完了」／「キャンセル」 | 同画面（選択を反映／反映せずに閉じる） | 画面内表示 |
| 「＋タグを追加」ボタン（タグ欄の下・左寄せ） | 同画面（タグの入力欄を追加） | 画面内表示 |
| 「下書きとして登録」（新規）→ 成功 | `/{accountId}/portfolio_setting/edit?portfolioNo={no}`（完了ダイアログ） | AJAX → URL置き換え |
| 「下書きとして登録」・「保存する」（写真が0枚） | 同画面（「写真を1枚以上選択してください」を表示） | 画面内表示（送信しない） |
| 「下書きとして登録」（作成数が権限ごとの上限に達している） | 同画面（「作成できるポートフォリオの数が上限に達しています。」を表示） | 画面内表示（400） |
| 「＋行を追加」ボタン（グリッド型。行の組み合わせの下） | 同画面（行を追加） | 画面内表示 |
| 額縁型：額縁テンプレートを選んで「この額縁を使う」 | 同画面（額縁定義をポートフォリオへコピーし、写真を表示順に写真枠へ当てはめた見本・メッセージ枠ごとの文面の入力欄を表示。写真の上に「写真枠 N枠 / 写真 M枚」を表示） | 画面内表示（額縁テンプレート一覧APIで取得。テンプレートを後から変更・削除しても、コピーした額縁は変わらない） |
| 額縁型：額縁を選ばずに「下書きとして登録」・「保存する」 | 同画面（「額縁テンプレートを選んで「この額縁を使う」を押してください」を表示） | 画面内表示（送信しない） |
| 額縁型：「額縁テンプレートを管理」・「額縁テンプレートを作成」リンク（額縁テンプレートが0件の場合） | `/{accountId}/portfolio_setting/frame_templates`・`/{accountId}/portfolio_setting/frame_templates/edit` | リンク |
| アルバム型：ページのサイズ（片面）を選ぶ | 同画面（全ページ共通のページのサイズを変更。A4縦・A5縦・B5縦・A4横・A5横・正方形） | 画面内表示 |
| アルバム型：「表紙に適用する額縁テンプレート」を選んで「表紙に適用」（ページの一覧の上の「表紙」） | 同画面（額縁定義を表紙へコピーし、表示順の先頭の写真を当てはめた見本を表示。1つ目・2つ目のメッセージ枠はテーマ・説明文を表示し、3つ目以降は文面の入力欄を表示。ページの写真は表紙の続きから当てはめ、写真の上の表示は「表紙・全ページの写真枠 N枠 / 写真 M枚」になる） | 画面内表示 |
| アルバム型：「既定の表紙に戻す」 | 同画面（表紙の額縁を外し、テーマ・説明文を載せた写真なしの既定の表紙に戻す。ページの写真は1枚目から当てはめ直す） | 画面内表示 |
| アルバム型：「裏表紙に適用する額縁テンプレート」を選んで「裏表紙に適用」（ページの追加の下の「裏表紙」） | 同画面（額縁定義を裏表紙へコピーし、最後のページの続きの写真を当てはめた見本と、メッセージ枠ごとの文面の入力欄を表示。写真の上の表示は「全ページ・裏表紙の写真枠 N枠 / 写真 M枚」（表紙にも適用した場合は「表紙・全ページ・裏表紙」）になる） | 画面内表示 |
| アルバム型：「既定の裏表紙に戻す」 | 同画面（裏表紙の額縁を外し、写真なしの既定の裏表紙に戻す） | 画面内表示 |
| アルバム型：額縁テンプレートを選んで「＋ページを追加」（ページの一覧の下） | 同画面（額縁定義を新しいページへコピーして末尾に追加し、写真を表示順に先頭のページの写真枠から当てはめた見本・メッセージ枠ごとの文面の入力欄を表示。写真の上に「全ページの写真枠 N枠 / 写真 M枚」を表示） | 画面内表示（額縁テンプレート一覧APIで取得。100ページに達すると押せず、その旨を表示） |
| アルバム型：ページの「↑」「↓」「×」 | 同画面（ページの並べ替え・削除。当てはめる写真もページの順に付け替わる） | 画面内表示 |
| アルバム型：「額縁テンプレートを管理」・「額縁テンプレートを作成」リンク（額縁テンプレートが0件の場合） | `/{accountId}/portfolio_setting/frame_templates`・`/{accountId}/portfolio_setting/frame_templates/edit` | リンク |
| 地図型：写真を選択する | 同画面（緯度・経度が登録されていない写真に「緯度・経度が登録されていないため、地図に表示されません」、位置情報を非公開にしている写真に「位置情報を非公開にしているため、地図に表示されません」を赤字で表示し、「写真を選択」ボタンの上に地図に表示されない写真の枚数を赤字で表示する） | 画面内表示 |
| 地図型：地図に表示できる写真が1枚もない状態で「公開する」 | 同画面（「地図に表示できる写真（緯度・経度が登録され、位置情報を公開している写真）がないため公開できません」を表示） | 画面内表示（送信しない） |
| 「プレビューを表示」ボタン（地図型以外のテンプレートで「保存する」（新規は「下書きとして登録」）の左） | 同画面（プレビューのダイアログ。アルバム型は表紙（入力中のテーマ・説明文を載せる）から裏表紙まで表示する。地図型は編集画面で撮影場所の緯度・経度を取得しないため、プレビューを持たない） | 画面内表示 |
| 「保存する」（編集）→ 成功 | 同画面（完了ダイアログ） | AJAX |
| 「公開する」／「下書きに戻す」→ 成功 | 同画面（状態バッジ更新・完了ダイアログ） | AJAX（未保存の変更がある間は押せず、その旨を赤字で表示） |
| 登録・保存・公開状態の変更 → 失敗 | 同画面（エラー表示） | 画面内表示 |
| 「公開する」・公開中の「保存する」（フィーチャー型でテーマが未入力の写真がある） | 同画面（その写真のテーマの欄の下に赤字で「公開するにはテーマを入力してください」、ボタンの下に中央揃えで「公開に必要な設定が不足しています。…」を表示。未保存の変更の案内が出ている場合は、この文言に差し替える） | 画面内表示（送信しない） |
| 「削除」（見出しの右端）→ 確認ダイアログ（復元できない旨を表示）→「削除する」→ 成功 | `/{accountId}/portfolio_setting` | AJAX → 遷移（物理削除） |
| 「公開ページを見る」リンク（「保存する」「下書きに戻す」の下） | `/portfolio/{accountId}/{portfolioNo}` | リンク（公開中のみ・別タブ） |
| 「← ポートフォリオ一覧へ戻る」リンク（左上） | `/{accountId}/portfolio_setting` | リンク |

### 額縁テンプレート（一覧） (`/{accountId}/portfolio_setting/frame_templates`)

| 操作 | 遷移先 | 方式 |
|------|--------|------|
| 「新規作成」ボタン | `/{accountId}/portfolio_setting/frame_templates/edit` | リンク（作成数が上限の50個に達している場合は押せず、その旨を表示） |
| 「編集」ボタン | `/{accountId}/portfolio_setting/frame_templates/edit?frameTemplateNo={no}` | リンク |
| 「削除」ボタン → 確認ダイアログ（選択済みのポートフォリオはコピーした額縁で表示され続ける旨を表示）→「削除する」 | 同画面（一覧から取り除く） | AJAX（物理削除。失敗時はダイアログを開いたままエラーを表示） |
| 「← ポートフォリオ設定へ戻る」リンク（左上） | `/{accountId}/portfolio_setting` | リンク |

### 額縁テンプレート作成・編集 (`/{accountId}/portfolio_setting/frame_templates/edit`)

| 操作 | 遷移先 | 方式 |
|------|--------|------|
| 「＋写真枠」・「＋メッセージ枠」ボタン | 同画面（枠を追加して選択。写真枠30個・メッセージ枠10個まで） | 画面内表示 |
| キャンバスの枠をドラッグ／右下のつまみ／上のつまみ | 同画面（枠を移動／大きさを変更／回転。Shiftキーで15°刻み、0°付近は吸着。移動・大きさの変更中は、枠の端・中央が額縁の端・中央や他の枠の端・中央に近づくと吸着して補助線を表示。Altキーを押している間は吸着しない。枠が重なっている場合はメッセージ枠を写真枠より手前に表示し、選択中の枠のつまみは最前面に表示） | 画面内表示 |
| キャンバスの選択中の枠を動かさずにもう一度クリック | 同画面（その位置で下に重なっている枠を選択。一番下の枠の次は一番手前の枠に戻る） | 画面内表示 |
| 選択中の枠で矢印キー（Shiftキーで大きく移動）／Delete・Backspaceキー | 同画面（枠を移動／削除） | 画面内表示 |
| 右側のパネル（何も選択していない間は額縁全体：サイズ・向き・背景・外枠・額縁の影。写真枠：サイズ（写真のプリントサイズ。台紙に収まらないサイズは選べない）・向き・位置・大きさ・傾き・枠線・影。メッセージ枠：位置・幅・傾き・フォント・文字サイズ・色・揃え・太字・斜体・確認用の文面（保存しない）） | 同画面（キャンバスに反映） | 画面内表示 |
| 「登録する」（新規）→ 成功 | `/{accountId}/portfolio_setting/frame_templates/edit?frameTemplateNo={no}`（完了ダイアログ） | AJAX → URL置き換え |
| 「保存する」（編集）→ 成功 | 同画面（完了ダイアログ） | AJAX |
| 「登録する」・「保存する」（テンプレート名が未入力・写真枠が0個） | 同画面（エラー表示） | 画面内表示（送信しない） |
| 「削除」（見出しの右端）→ 確認ダイアログ →「削除する」→ 成功 | `/{accountId}/portfolio_setting/frame_templates` | AJAX → 遷移（物理削除） |
| 「← 額縁テンプレート一覧へ戻る」リンク（左上） | `/{accountId}/portfolio_setting/frame_templates` | リンク |

### ポートフォリオ公開ページ（一覧） (`/portfolio/{accountId}`)

| 操作 | 遷移先 | 方式 |
|------|--------|------|
| ポートフォリオ選択 | `/portfolio/{accountId}/{portfolioNo}` | リンク |
| 検索語（テーマ・タグ）を入力して「検索」 | `/portfolio/{accountId}?keyword={検索語}` | フォーム（GET。テーマ・タグ名のいずれかに部分一致。OR条件） |
| 「クリア」 | `/portfolio/{accountId}` | リンク（検索中のみ表示） |
| 「＋もっと見る」 | `/portfolio/{accountId}?keyword={検索語}&page={次のページ}` | リンク（続きがある場合のみ表示。先頭から page × 20 件を表示し、スクロール位置は保つ。page の上限は50） |
| 不正な `accountId` | 404（ポートフォリオが見つかりません） | `notFound()` |

### ポートフォリオ公開ページ（詳細） (`/portfolio/{accountId}/{portfolioNo}`)

| 操作 | 遷移先 | 方式 |
|------|--------|------|
| 「← {accountId} のポートフォリオ一覧」リンク | `/portfolio/{accountId}` | リンク |
| アルバム型：ページの端をドラッグ・←→キー・「＜」「＞」ボタン・ページの左右の半分を押す | 同画面（動きを付けて前後の見開きへページを捲る。最初の見開きは表紙だけを右に表示し（表紙に額縁を適用した場合は、写真とテーマ・説明文を配置した額縁。未適用の場合は、テーマ・説明文を載せた写真なしの既定の表紙）、表紙を捲ると左に表紙の裏、右に1ページ目が開く。最後のページの後に捲ると、最後の見開きの左に裏表紙だけを表示する（裏表紙に額縁を適用した場合は、写真と文面を配置した額縁。未適用の場合は、写真なしの既定の裏表紙）。表紙・ページ・裏表紙の額縁は、縦横比を保ってページの中央に置き、ページと同じ縦横比の場合は余白を作らずページ全面に表示する。アルバム型はテーマ・説明文・タグを見出しに表示せず（テーマは読み上げ用の見出しにだけ残す）、見開きを大きく表示する） | 画面内表示 |
| 地図型：地図のピンを押す（キーボードではピンにフォーカスしてEnter） | 同画面（日本周辺に範囲を制限した地図の右側から写真のパネルがスライドして出てきて、選んだ撮影地の名前と、その撮影地で撮影した写真をすべて縦に並べ、写真ごとにタイトル・撮影日時・キャプションを表示する。写真はパネルの中でスクロールして見る。キャプションが30文字を超える場合は先頭30文字と「続きを読む」を表示する。選んだピンは色を変え、パネルに隠れる位置のピンは見える位置へ地図を動かす。位置情報を公開している写真だけをピンにし、同じ緯度・経度の写真は1本のピンにまとめる） | 画面内表示 |
| 地図型：写真のパネルの×ボタンを押す（またはEscキー） | 同画面（写真のパネルが右へスライドして閉じる） | 画面内表示 |
| 地図型：写真のパネルでキャプションの「続きを読む」を押す | 同画面（そのキャプションの全文を表示し、「続きを読む」を消す） | 画面内表示 |
| 不正な `accountId`・`portfolioNo`、下書き・削除済み・存在しないポートフォリオ | 404（ポートフォリオが見つかりません） | `notFound()` |

### 管理者アカウント管理 (`/admin/account_management`)

| 操作 | 遷移先 | 方式 |
|------|--------|------|
| ロック解除 → 成功 | 同画面（一覧更新） | AJAX |
| 強制ロック → 成功 | 同画面（一覧更新） | AJAX |
| 権限「編集」→ 登録成功 | 同画面（一覧更新） | AJAX → モーダル |
| 操作失敗 | 同画面（エラー表示） | 画面内表示 |
| メニュー「My Gallery」 | `/photo/{accountId}/photo_list` | リンク |
| メニュー「Account Setting」 | `/{accountId}/account_setting` | リンク |
| メニュー「Sign Out」 | `/login` | ログアウト |

### お問い合わせ投稿 (`/inquiry`)

| 操作 | 遷移先 | 方式 |
|------|--------|------|
| 登録成功 | `/inquiry/list` | AJAX → モーダル → 遷移 |
| 登録失敗 | 同画面（エラー表示） | 画面内表示 |

### お問い合わせ一覧 (`/inquiry/list`)

| 操作 | 遷移先 | 方式 |
|------|--------|------|
| 「新規お問い合わせ」ボタン | `/inquiry` | リンク |
| 件名選択 | `/inquiry/detail?inquiryNo={no}` | リンク |
| 「もっと見る」ボタン | 同画面（追加読み込み） | AJAX |

### お問い合わせ詳細 (`/inquiry/detail`)

| 操作 | 遷移先 | 方式 |
|------|--------|------|
| 「← back」リンク | `/inquiry/list` | リンク |
| 「このお問い合わせを取り下げる」→ 確認 | 同画面（ステータス更新） | AJAX → 確認ダイアログ |
| 不正な `inquiryNo` クエリ（正の整数でない） | 404（お問い合わせが見つかりません） | `notFound()` |
| 存在しない・他人のお問い合わせ | 同画面（エラーメッセージ表示） | 画面内表示 |

### 管理者お問い合わせ管理 (`/admin/inquiry_management`)

| 操作 | 遷移先 | 方式 |
|------|--------|------|
| ステータス絞り込み | 同画面（一覧更新） | AJAX |
| 件名選択 | `/admin/inquiry_management/detail?inquiryId={id}` | リンク |

### 管理者お問い合わせ詳細 (`/admin/inquiry_management/detail`)

| 操作 | 遷移先 | 方式 |
|------|--------|------|
| 返信送信 → 成功 | 同画面（返信履歴・ステータス更新） | AJAX |
| 返信送信 → 失敗 | 同画面（エラー表示） | 画面内表示 |
| 「← back」リンク | `/admin/inquiry_management` | リンク |
| 不正な `inquiryId` クエリ（正の整数でない） | 404（お問い合わせが見つかりません） | `notFound()` |
| 存在しないお問い合わせ | 同画面（エラーメッセージ表示） | 画面内表示 |

取り下げ済み（`statusKbn: withdrawn`）のお問い合わせは、返信フォームの代わりに「返信できません」という案内文のみを表示する（管理者は内容の確認のみ可能）。

### 管理者写真管理 (`/admin/photo_management`)

| 操作 | 遷移先 | 方式 |
|------|--------|------|
| アカウントID検索・公開状態絞り込み | 同画面（一覧更新） | AJAX |
| 非公開にする／非公開を解除 → 成功 | 同画面（該当の写真の状態を更新） | AJAX |
| 非公開にする／非公開を解除 → 失敗 | 同画面（エラー表示） | 画面内表示 |
| サムネイル選択 | 画像（別タブ） | リンク |

### 管理者アクセス解析 (`/admin/view_statistics`)

| 操作 | 遷移先 | 方式 |
|------|--------|------|
| 集計対象（写真詳細・ポートフォリオ）の切り替え | 同画面（グラフ更新） | AJAX |
| 期間を入力して「集計」 → 成功 | 同画面（グラフ更新） | AJAX |
| 期間を入力して「集計」 → 開始日が終了日より後 | 同画面（エラー表示） | 画面内表示 |
| 写真詳細：写真ごとの閲覧数のテーマ選択 | `/photo/{photoAccountId}/photo_detail?photoNo=`（別タブ） | リンク |
| 写真詳細：アカウントごとの閲覧数のアカウント名選択 | `/photo/{photoAccountId}/photo_list`（別タブ） | リンク |
| ポートフォリオ：ポートフォリオごとの閲覧数のテーマ選択 | `/portfolio/{accountId}/{portfolioNo}`（別タブ） | リンク |
| ポートフォリオ：アカウントごとの閲覧数のアカウント名選択 | `/portfolio/{accountId}`（別タブ） | リンク |

---

## REST API（画面遷移に関連するもの）

画面からAJAXで呼び出されるAPIの一覧です。結果に応じて画面遷移が発生します。

| API | メソッド | 呼び出し元画面 | 成功時の遷移 |
|-----|---------|-------------|------------|
| `/api/v1/auth/login` | POST | ログイン | → 写真一覧 |
| `/api/v1/auth/refresh` | POST | 全画面（AuthProvider） | なし（トークン復旧。リフレッシュトークンの cookie が無い未ログイン時は 204 を返し、未ログインとして扱う） |
| `/api/v1/auth/logout` | POST | 共通メニュー | → ログイン |
| `/api/v1/accounts` | POST | アカウント登録 | → ログイン |
| `/api/v1/accounts/{accountId}` | PUT | アカウント設定 | → 同画面 or ログイン |
| `/api/v1/accounts/{accountId}` | DELETE | アカウント設定 | → ログイン |
| `/api/v1/accounts/{photoAccountId}/photos` | GET | 写真一覧 | なし（データ表示） |
| `/api/v1/accounts/{photoAccountId}/photos/{photoNo}` | GET | 写真詳細 | なし（データ表示） |
| `/api/v1/accounts/{photoAccountId}/photos` | POST | 写真設定（新規） | → 写真一覧 |
| `/api/v1/accounts/{photoAccountId}/photos` | PUT | 写真設定（編集） | → 写真一覧 |
| `/api/v1/accounts/{photoAccountId}/photos` | DELETE | 写真詳細 | → 写真一覧 |
| `/api/v1/accounts/{photoAccountId}/photos/upper-limit` | GET | 写真一覧 | なし（上限チェック） |
| `/api/v1/accounts/{accountId}/portfolios?keyword=&pageNo=` | GET | ポートフォリオ設定（一覧） | なし（データ表示。下書きを含む。表示順に20件ずつ。検索語でテーマ・タグを絞り込み、「＋もっと見る」で次のページを追加読み込み） |
| `/api/v1/accounts/{accountId}/portfolios/{portfolioNo}` | GET | ポートフォリオ作成・編集 | なし（データ表示） |
| `/api/v1/accounts/{accountId}/portfolios` | POST | ポートフォリオ作成・編集（新規） | → 同画面（`?portfolioNo=` 付き） |
| `/api/v1/accounts/{accountId}/portfolios/{portfolioNo}` | PUT | ポートフォリオ作成・編集 | なし（完了ダイアログ） |
| `/api/v1/accounts/{accountId}/portfolios/{portfolioNo}/status` | PUT | ポートフォリオ作成・編集 | なし（状態更新） |
| `/api/v1/accounts/{accountId}/portfolios/{portfolioNo}` | DELETE | ポートフォリオ作成・編集 | → ポートフォリオ設定（一覧） |
| `/api/v1/accounts/{accountId}/portfolios/{portfolioNo}/display-order` | PUT | ポートフォリオ設定（一覧） | なし（並び替え。隣のポートフォリオと入れ替える） |
| `/api/v1/accounts/{accountId}/portfolios/upper-limit` | GET | ポートフォリオ設定（一覧） | なし（「新規作成」の活性・非活性） |
| `/api/v1/accounts/{accountId}/portfolio-photos` | GET | ポートフォリオ作成・編集（写真選択ダイアログ） | なし（写真の検索・追加読み込み） |
| `/api/v1/portfolio-templates` | GET | ポートフォリオ作成・編集 | なし（テンプレートの選択肢） |
| `/api/v1/photos/favorites` | POST | 写真詳細 | なし（状態切替） |
| `/api/v1/photos/favorites` | DELETE | 写真詳細 | なし（状態切替） |
| `/api/v1/admin/accounts` | GET | 管理者アカウント管理 | なし（データ表示） |
| `/api/v1/admin/accounts/{accountNo}/unlock` | PATCH | 管理者アカウント管理 | なし（一覧更新） |
| `/api/v1/admin/accounts/{accountNo}/lock` | PATCH | 管理者アカウント管理 | なし（一覧更新） |
| `/api/v1/admin/accounts/{accountNo}/authority` | PUT | 管理者アカウント管理 | なし（一覧更新） |
| `/api/v1/inquiries` | POST | お問い合わせ投稿 | → お問い合わせ一覧 |
| `/api/v1/inquiries` | GET | お問い合わせ一覧 | なし（データ表示） |
| `/api/v1/inquiries/{inquiryNo}` | GET | お問い合わせ詳細 | なし（データ表示。副作用なし） |
| `/api/v1/inquiries/{inquiryNo}/read` | POST | お問い合わせ詳細 | なし（未読返信の既読化） |
| `/api/v1/inquiries/{inquiryNo}/withdrawal` | POST | お問い合わせ詳細 | なし（ステータス更新） |
| `/api/v1/admin/inquiries` | GET | 管理者お問い合わせ管理 | なし（データ表示） |
| `/api/v1/admin/inquiries/{inquiryId}` | GET | 管理者お問い合わせ詳細 | なし（データ表示） |
| `/api/v1/admin/inquiries/{inquiryId}/replies` | POST | 管理者お問い合わせ詳細 | なし（詳細再取得） |
| `/api/v1/admin/photos` | GET | 管理者写真管理 | なし（データ表示） |
| `/api/v1/admin/photos/{accountNo}/{photoNo}/visibility` | PUT | 管理者写真管理 | なし（該当の写真の状態を更新） |
| `/api/v1/admin/view-statistics/photos?fromDate=&toDate=` | GET | 管理者アクセス解析 | なし（データ表示） |
| `/api/v1/admin/view-statistics/portfolios?fromDate=&toDate=` | GET | 管理者アクセス解析 | なし（データ表示） |

ポートフォリオ公開ページ（`/portfolio/**`）は上記の REST API を使わず、Next.js のサーバー（Server Component）から
portfolio-api の GraphQL（`publishedPortfolios`・`publishedPortfolio`）を呼ぶ。詳細は [portfolio-api](../architecture/portfolio-api.md) を参照。
