# WebGallery

写真ギャラリーWebアプリケーションです。ユーザー登録・写真のアップロード・EXIF情報の管理・タグ付け・お気に入り機能に加え、自分の写真から作るポートフォリオの公開ページなどを備えています。

## 目次

- [WebGallery](#webgallery)
  - [目次](#目次)
  - [主な機能](#主な機能)
    - [ユーザー権限](#ユーザー権限)
  - [技術スタック](#技術スタック)
    - [バックエンド](#バックエンド)
    - [フロントエンド](#フロントエンド)
  - [前提条件](#前提条件)
  - [セットアップ](#セットアップ)
    - [0. miseの信頼](#0-miseの信頼)
    - [1. データベース・画像ストレージの起動](#1-データベース画像ストレージの起動)
    - [2. 環境変数の設定](#2-環境変数の設定)
    - [3. フロントエンドのセットアップ](#3-フロントエンドのセットアップ)
    - [4. アプリケーションの起動](#4-アプリケーションの起動)
  - [ローカル動作確認用のダミーデータ投入（任意）](#ローカル動作確認用のダミーデータ投入任意)
  - [ビルド・テスト](#ビルドテスト)
    - [E2Eテストの実行（要Docker）](#e2eテストの実行要docker)
  - [アーキテクチャ](#アーキテクチャ)
  - [データベース構成](#データベース構成)
  - [コード構造の可視化（JIG / Spring Modulith）](#コード構造の可視化jig--spring-modulith)
  - [画面設計](#画面設計)
  - [API](#api)
  - [プロジェクト構成](#プロジェクト構成)

## 主な機能

- **アカウント管理** - ユーザー登録・ログイン・プロフィール編集・アカウント削除
- **写真管理** - 写真のアップロード・編集・削除（EXIF情報の自動取得に対応）
- **タグ機能** - 写真への日本語・英語タグ付け
- **お気に入り** - 他ユーザーの写真をお気に入り登録
- **写真一覧** - フィルタリング（方向・タグ）やソート（撮影日・お気に入り数・季節）に対応
- **ポートフォリオ** - 自分の写真から、テーマ・説明文・タグ・テンプレート（フィーチャー型／グリッド型／額縁型／アルバム型／地図型）を設定したポートフォリオを作成し（作成数の上限は mini-user・normal-user ごとに環境変数 `MINI_USER_PORTFOLIO_UPPER_LIMIT` / `NORMAL_USER_PORTFOLIO_UPPER_LIMIT` で決まる。special-user・administratorは上限なし。1つのポートフォリオに写真200枚・タグ30件まで）、公開すると未ログインでも閲覧できる公開ページ（`/portfolio/{accountId}`）に表示される。下書き／公開の状態を持ち、公開中のポートフォリオで使っている写真を削除すると、その写真を外して下書きに戻す。公開中の地図型は、写真の撮影場所を消す・位置情報を非公開にしたことで地図に表示できる写真がなくなった場合も下書きに戻す
- **額縁テンプレート** - 写真展の組写真のように、決まったサイズの1枚の額縁に写真枠（大きさ・傾き・枠線・影）とメッセージ枠（位置・フォント・文字サイズ・色）を自由に配置したテンプレートをアカウントごとに作成できる（キャンバス上のドラッグ操作で配置。1アカウント50個まで）。ポートフォリオでテンプレート「額縁」を選ぶと額縁がコピーされ、写真を表示順に写真枠へ当てはめ、メッセージの文面をポートフォリオごとに入力する（テンプレートを後から変更・削除しても公開中の表示は変わらない）
- **権限管理** - 4段階のユーザー権限によるアップロード枚数制限
- **管理者機能** - アカウント一覧管理・アカウントロック/ロック解除・写真詳細／ポートフォリオ公開ページのアクセス解析（期間内の閲覧数を写真・ポートフォリオごと、アカウントごと、アカウント×写真・ポートフォリオごと、国ごとにグラフ表示）

### ユーザー権限

| 権限 | 説明 | アップロード上限 |
|------|------|------------------|
| MINI | ミニユーザー | 10枚 |
| NORMAL | 一般ユーザー | 1,000枚 |
| SPECIAL | 特別ユーザー | 無制限 |
| ADMINISTRATOR | 管理者 | 無制限 |

## 技術スタック

### バックエンド

| コンポーネント | 技術 |
|----------------|------|
| 言語 | Java 21 |
| ビルドツール | Gradle 8.14 |
| フレームワーク | Spring Boot 4.1.1 |
| セキュリティ | Spring Security 7.1.1（BCrypt + JWT） |
| ORM | MyBatis 4.0.1 |
| データベース | PostgreSQL（ドライバ 42.7.13） |
| コード生成 | Lombok 1.18.42 |
| オブジェクトマッピング | ModelMapper 3.2.6 |
| JWT | jjwt 0.13.0 |
| テスト | JUnit Jupiter 6.0.3 / Mockito 5.23.0 |
| パッケージング | WAR（Tomcatデプロイ） |

### フロントエンド

| コンポーネント | 技術 |
|----------------|------|
| 言語 | TypeScript |
| フレームワーク | Next.js 16 (App Router) |
| UIライブラリ | React 19 |
| スタイリング | Tailwind CSS 4 |
| パッケージマネージャー | pnpm（Corepack経由） |
| Node.jsバージョン管理 | mise |
| タスクランナー | just |

### ポートフォリオ表示API（portfolio-api）

公開ページ向けの読み取り専用の GraphQL API です。詳細は [`doc/architecture/portfolio-api.md`](doc/architecture/portfolio-api.md) を参照してください。

| コンポーネント | 技術 |
|----------------|------|
| 言語 | Go 1.27（mise でバージョンを固定） |
| GraphQL | gqlgen |
| DBドライバ | pgx v5（読み取り専用ロール `portfolio_reader` で接続） |
| 画像ストレージ | aws-sdk-go-v2（S3 の署名付きURL発行） |

## 前提条件

- Java 21
- Docker / Docker Compose
- [mise](https://mise.jdx.dev/)（Node.js・Goのバージョン管理。`.mise.toml`）
- [just](https://github.com/casey/just)（タスクランナー）

```bash
# mise / just のインストール（macOS）
brew install mise just
```

miseのインストール後、シェルにmiseを有効化する設定を追加してください。

```bash
# bashの場合
echo 'eval "$(mise activate bash)"' >> ~/.bashrc

# zshの場合
echo 'eval "$(mise activate zsh)"' >> ~/.zshrc
```

設定後、シェルを再起動するか `source ~/.bashrc`（または `source ~/.zshrc`）を実行してください。

## セットアップ

### 0. miseの信頼
クローン後、以下のようなメッセージが表示される。
```bash
mise ERROR error parsing config file: ~/MainDevelopment/WebGallery/.mise.toml
mise ERROR Config files in ~/MainDevelopment/WebGallery/.mise.toml are not trusted.
Trust them with `mise trust`. See https://mise.en.dev/cli/trust.html for more information.
mise ERROR Run with --verbose or MISE_VERBOSE=1 for more information
```
その解消のため、プロジェクトルートで以下のコマンドを実行してください。
```bash
mise trust
```


### 1. データベース・画像ストレージの起動

```bash
just db-up
```

開発用データベース（`web_gallery`、ポート5432）とテスト用データベース（`web_gallery_test`、ポート5433）、および画像ストレージの MinIO（S3 互換、API ポート9000／コンソール http://localhost:9001 、認証情報 `minioadmin` / `minioadmin`）が起動します。データベースの初期化は `db/` 配下のSQLスクリプトにより、MinIO のバケット（アプリ用の `web-gallery-local` と、`FileRepositoryImplIntegrationTest` が実接続する `test-bucket`）作成は `minio-setup` コンテナにより自動的に行われます。

初期化スクリプトはDBコンテナの作成時にだけ実行されるため、`db/` 配下のSQLを変更した後は、コンテナを作り直してスキーマを最新にしてください（未リリースのため、既存データを残したままスキーマを更新する移行SQLは用意していません）。DBのデータは消えるため、必要に応じて [ローカル動作確認用のダミーデータ](#ローカル動作確認用のダミーデータ投入任意) を投入し直してください。

```bash
just db-down
just db-up
```

### 2. 環境変数の設定

```bash
./gallery-api/set-env.sh
```

このスクリプトはシェルの設定ファイル（`~/.zshrc` / `~/.bashrc`）に `export` 文を追記します。設定後はシェルを再起動するか `source` してください。

#### バックエンドの環境変数

バックエンドは以下の環境変数を参照します。`local` プロファイルでは DB 接続情報などにデフォルト値がありますが、**`JWT_SECRET` はデフォルト値を持たず、未設定だと起動に失敗します**（既知のシークレットが混入すると JWT を偽造できるため）。`set-env.sh` は未入力時に安全なランダム値を生成して設定します。

| 変数名 | 用途 | `local` での挙動 |
| --- | --- | --- |
| `JWT_SECRET` | JWT アクセストークンの署名鍵（**256bit / 32バイト以上必須**） | **必須。未設定なら起動失敗** |
| `DB_URL` / `DB_USERNAME` / `DB_PASSWORD` | DB 接続情報 | `jdbc:postgresql://localhost:5432/web_gallery` / `postgres` / `postgres` |
| `APP_S3_ENDPOINT` | 画像ストレージ（S3 互換）のエンドポイント。AWS S3 を使う場合は空 | `http://localhost:9000`（docker-compose の MinIO） |
| `APP_S3_BUCKET` | 画像の保存先バケット名 | `web-gallery-local` |
| `APP_S3_ACCESS_KEY` / `APP_S3_SECRET_KEY` | ストレージの認証情報 | `minioadmin` / `minioadmin` |
| `AWS_REGION` | リージョン | `ap-northeast-1`（東京） |
| `APP_S3_PATH_STYLE_ACCESS` | パススタイルアクセス（MinIO は `true`） | `true` |
| `APP_S3_PUBLIC_BASE_URL` | 署名付き URL のホストをブラウザ到達可能なものへ差し替える場合に指定 | `http://localhost:9000` |
| `APP_S3_PRESIGN_EXPIRY_SECONDS` | 署名付き URL の有効期限（秒） | `900` |
| `MINI_USER_UPPER_LIMIT` / `NORMAL_USER_UPPER_LIMIT` | 権限別の写真登録上限 | `10` / `1000` |
| `MINI_USER_PORTFOLIO_UPPER_LIMIT` / `NORMAL_USER_PORTFOLIO_UPPER_LIMIT` | 権限別のポートフォリオ作成数上限（下書きを含む。special-user・administratorは上限なし） | `3` / `10` |
| `RATE_LIMIT_ENABLED` | 送信元ネットワーク（IPv4はアドレス、IPv6は/64）別レート制限の有効化（`test`・E2E は無効） | `true` |
| `RATE_LIMIT_AUTH_CAPACITY` / `RATE_LIMIT_AUTH_WINDOW_SECONDS` | パスキーログイン・リカバリーコードによる復旧（それぞれのオプション発行を含む）のしきい値（回数 / ウィンドウ秒） | `30` / `60` |
| `RATE_LIMIT_REGISTER_CAPACITY` / `RATE_LIMIT_REGISTER_WINDOW_SECONDS` | アカウント登録・新規登録オプション発行のしきい値 | `10` / `3600` |
| `RATE_LIMIT_GENERAL_CAPACITY` / `RATE_LIMIT_GENERAL_WINDOW_SECONDS` | その他 `/api/**` のしきい値 | `300` / `60` |
| `RATE_LIMIT_VIEW_LOG_CAPACITY` / `RATE_LIMIT_VIEW_LOG_WINDOW_SECONDS` | ポートフォリオ閲覧記録（`POST .../portfolios/{portfolioNo}/views`）のしきい値 | `60` / `60` |
| `APP_ACCESS_LOG_DEDUP_WINDOW_MINUTES` | 閲覧ログ・写真一覧の絞り込みログの重複排除の時間幅（分）。同じ対象・送信元ネットワーク（IPv4はアドレス、IPv6は/64）・閲覧者の記録はこの時間内なら1回だけ残す | `30` |
| `APP_ACCESS_LOG_FILTER_LOG_MAX_PER_WINDOW` | 写真一覧の絞り込みログで、同じギャラリー・送信元ネットワーク・閲覧者が上記の時間幅内に残せる記録の上限件数（絞り込み条件を変えての書き込み続けを防ぐ） | `20` |
| `APP_ACCESS_LOG_RETENTION_DAYS` | 閲覧ログ・写真一覧の絞り込みログの保持日数（過ぎた行は毎日 4:30 JST に削除） | `395` |
| `FRONTEND_ORIGIN` | CORS 許可オリジン、およびパスキーの登録・認証を許可する origin（1 値のみ。`prod` では `https://` 必須） | `http://localhost:3000` |
| `WEBAUTHN_RP_ID` | パスキーを紐づけるドメイン（`app.webauthn.rp-id`。スキーム・ポートなし。`FRONTEND_ORIGIN` のホストと一致するかその親ドメイン）。**本番では必須**（未設定・`localhost`・IP アドレスは起動時に失敗） | `local`：`localhost` / `development`・`prod`：**設定必須** |
| `TRUSTED_PROXIES` | `X-Forwarded-For` を信頼する直前送信元 IP の正規表現（`app.forwarded.trusted-proxies`）。**本番では必須。ALB のサブネット CIDR に狭める**（未設定・空文字・広すぎる値は `ProdConfigValidationRunner` が起動時に検出して失敗させる） | 非 `prod`：ループバック＋RFC1918 / `prod`：**空（設定必須）** |

> **IntelliJ IDEA で起動する場合**
> Dock やランチャーから起動した IntelliJ はシェルの `export` を引き継がないため、`JWT_SECRET` を渡す必要があります。共有の実行構成 `gallery-api/.run/WebGalleryApplication_local.run.xml`（実行構成名「WebGalleryApplication (local)」、プロファイル `local` ＋ ローカル用 `JWT_SECRET` を設定済み）を選択して実行してください。独自の実行構成を使う場合は「Environment variables」に `JWT_SECRET` を追加してください。

#### フロントエンドの環境変数

フロントエンド（`frontend/`）は以下の環境変数を参照する（`frontend/.env.local` 等に設定。未設定でも起動は可能）。

| 変数名 | 用途 | 未設定時の挙動 |
| --- | --- | --- |
| `BACKEND_URL` | APIプロキシ（`/api/*`）の転送先バックエンドオリジン | `http://localhost:8080` |
| `NEXT_PUBLIC_API_BASE_URL` | 別オリジンのバックエンドを直接叩く場合のベースURL | 同一オリジンの `/api` プロキシを使用 |
| `NEXT_PUBLIC_IMAGE_BASE_URL` | 写真の配信元オリジン（例: `https://cdn.example.com/`）。CSP の `img-src` と `sanitizeImageUrl` の許可オリジンに反映される | **外部ホストからの画像読み込みを一切許可しない**（`img-src 'self' data: blob:`）。本番/検証環境で S3・CloudFront から画像を配信する場合は必ず設定すること。**開発環境（`next dev`）では `http://localhost:9000`（MinIO）が自動許可されるため設定不要** |
| `APP_ORIGIN` | このアプリを公開しているオリジン（例: `https://gallery.example.com`）。`/api/*` プロキシの CSRF 検証（`Origin` / `Referer` の照合先）に使う。**前段にリバースプロキシを置く構成では必須**（Node が listen しているホストと公開ホストが一致しないため） | リクエストURL由来のホスト（Node が listen しているホスト）を自オリジンとみなす。前段プロキシ配下では公開オリジンと一致せず、状態変更メソッドがすべて `403` になる（起動後最初の状態変更リクエストで警告ログを1回出力） |
| `TRUSTED_PROXY_HOPS` | `/api/*` プロキシが実クライアント IP を求めるとき、`X-Forwarded-For` の右端から数えて何番目を採用するか（＝このアプリの前段にあり `X-Forwarded-For` を追記する信頼できるプロキシの段数。ALB のみなら `1`、CloudFront + ALB なら `2`）。チェーンがこの数に届かない場合は fail-closed で `X-Forwarded-For` を付与しない。**前段プロキシがある構成では必須** | `0`（前段プロキシを一切信頼せず、`X-Forwarded-For` をバックエンドへ付与しない）。既定を `1` にすると、前段プロキシが無い構成でクライアントが自分で付けた 1 件だけの `X-Forwarded-For` をそのまま実クライアント IP として採用してしまい、IP 単位レート制限の回避・ログイン履歴／GeoIP の偽装が成立するため、安全側に倒している |
| `PROXY_MAX_CONCURRENCY` | `/api/*` プロキシがバックエンドへ同時中継するリクエスト数の上限。超過分は `503`＋`Retry-After` で即時応答（ロードシェディング） | `100` |
| `PORTFOLIO_API_URL` | ポートフォリオの公開ページ（`/portfolio/*`）がサーバー側から呼ぶ portfolio-api の GraphQL エンドポイント（ブラウザには公開しない） | `http://localhost:8081/graphql` |

##### 構成上の注意

- **アップロード写真の配信経路**: 画像の実体は S3（ローカルは docker-compose の MinIO）に保存し、DB には
  サーバ生成の不透明オブジェクトキー（`{アカウント番号}/{写真番号}-{ランダム}.{拡張子}`）のみを保持する。写真一覧・詳細 API はバックエンドが
  有効期限付きの**署名付き URL（pre-signed GET URL）**を発行して返し、ブラウザがストレージから直接取得する。
  フロントの API プロキシ（`src/app/api/[...path]/route.ts`）が中継するのは `/api/*` のみ。
  - 開発環境: MinIO が `http://localhost:9000/...` の署名付き URL を発行する。`sanitizeImageUrl` と CSP `img-src`
    は開発時のみこのオリジンを許可する（本番ビルドでは無効）。
  - 本番/検証環境: `APP_S3_*`（バックエンド）で実 S3 を指し、フロントの `NEXT_PUBLIC_IMAGE_BASE_URL` に
    署名付き URL のオリジン（S3 または CloudFront）を設定する。
- **アップロードのボディサイズ / 同時接続**: `/api/*` プロキシはリクエストボディを最大 6MB までメモリにバッファしてから
  バックエンドへ転送する。同時にバックエンドへ中継するリクエスト数は `PROXY_MAX_CONCURRENCY`（既定 100）で頭打ちにし、
  超過分は `503` で突き放す。あわせて本番では前段のリバースプロキシ／ロードバランサで `client_max_body_size`
  （6MB 程度）と同時接続数・レート制限をかけること。
- **CSRF 対策のスコープ**: `/api/*` プロキシの Origin / `Sec-Fetch-Site` 検証は同一オリジンプロキシ経由でのみ機能する。
  `NEXT_PUBLIC_API_BASE_URL` で別オリジンのバックエンドを直接叩く構成にした場合、この検証はバイパスされるため、
  バックエンド側の CSRF 対策（SameSite Cookie 等）に完全に依存する。
  照合先の自オリジンは `APP_ORIGIN`（未設定時はリクエストURL由来のホスト）から決める。**クライアントが自由に送れる
  `Host` ヘッダーは使わない**（`Host` と `Origin` を揃えるだけで検証を通過できてしまうため）。
- **前段プロキシの前提**: `X-Forwarded-For` を採用するのは `TRUSTED_PROXY_HOPS` を明示設定した場合のみ。
  未設定（既定）ではバックエンドへ `X-Forwarded-For` を付与しないため、バックエンドは TCP 接続元
  （＝このプロキシ）の IP でレート制限・監査ログを記録する。前段に ALB / CloudFront を置く本番構成では
  `APP_ORIGIN` と併せて必ず設定すること。

### 3. フロントエンドのセットアップ

```bash
just front-setup
```

このコマンドで以下が実行されます:
1. miseによるNode.js（`.mise.toml`で定義されたバージョン）のインストール
2. Corepack経由でのpnpmの有効化
3. `frontend/` の依存パッケージインストール

### 4. アプリケーションの起動

```bash
# バックエンド
just gallery-api-run

# フロントエンド
just front-run

# ポートフォリオ表示API（公開ページ /portfolio/** を表示する場合のみ）
just portfolio-api-run
```

バックエンドは `http://localhost:8080`、フロントエンドは `http://localhost:3000`、ポートフォリオ表示APIは `http://localhost:8081/graphql` でアクセスできます。

> ポートフォリオ表示APIは読み取り専用ロール `portfolio_reader` でDBに接続します。このロールは `db/photo/portfolio_reader.sql` でDBの初期化時にだけ作成されるため、それより前に作成したDBボリュームでは手動で適用してください（[portfolio-api](doc/architecture/portfolio-api.md) 参照）。

## ローカル動作確認用のダミーデータ投入（任意）

画面での動作確認用に、アカウント・写真・タグ・お気に入り・ポートフォリオ・お問い合わせのダミーデータを一括投入できます。投入後は、手動でデータを追加しなくても各画面の主要なパターン（ページング、作成数の上限、ロック状態、公開/下書き、未読の返信等）を確認できます。

```bash
./scripts/seed-local-data.sh
```

実行には `just db-up` でDB・MinIOが起動していることに加え、`convert`（ImageMagick）・`openssl` コマンドが必要です（`brew install imagemagick` 等でインストールしてください）。

> **【注意】** 実行するとローカルDBのアカウント関連データ（`account`、`account_authority`、`location_mst`、`refresh_token`、`login_history`、`photo_mst`、`photo_tag_mst`、`photo_favorite`、`photo_view_log`、`photo_list_filter_log`、`portfolio_mst`、`portfolio_photo`、`portfolio_tag_mst`、`portfolio_view_log`、`inquiry_mst`、`inquiry_reply_mst`）および MinIOの `web-gallery-local` バケット内の画像を全件削除したうえで、以下を新規作成します（リカバリーコードも全件削除して作り直します）。
>
> ログインはパスキーのみです。各アカウントには既知のリカバリーコード `SEED-CODE-0000-0001`〜`SEED-CODE-0000-0010`（全アカウント共通、各1回だけ使用可）を投入するため、初回は復旧画面（`/recovery`）でアカウントIDとこのコードを入力し、手元の端末にパスキーを登録してログインしてください。ロック中・退会済みのアカウントは復旧できません。登録したパスキー（`passkey_credential`・`passkey_user_handle`）は削除前に退避し、同じアカウントIDで作り直したアカウントへ復元するため、スクリプトを再実行しても続けて使えます。

| アカウントID | 権限 | 内容 |
| --- | --- | --- |
| `localuser01` | normal-user | 写真25枚（2ページ目あり）＋論理削除済み1枚、ポートフォリオ6件、お問い合わせ22件（2ページ目あり） |
| `localuser02` | mini-user | データなし（空の一覧表示の確認用） |
| `localuser03` | administrator | お問い合わせへの返信者（返信が残るため退会不可） |
| `localuser04` | mini-user | 写真10枚・ポートフォリオ3件（いずれも作成数上限に到達）、お問い合わせ3件 |
| `localuser05` | special-user | 写真5枚（位置情報の公開/非公開）、ポートフォリオ22件（公開ページのページング確認用）、お問い合わせ2件 |
| `localuser06` | normal-user | ログイン失敗回数によりロック中 |
| `localuser07` | normal-user | ロック期間経過済み（ログインすると自動解除） |
| `localuser08` | normal-user | 管理者ロック中 |
| `localuser09` | normal-user | ログイン失敗1回（ロック前） |
| `localuser10` | normal-user | 退会済み（削除フラグ） |
| `localuser11`〜`25` | normal-user / mini-user | アカウント一覧のページング確認用 |

- 写真：縦・横・正方形、撮影日時を四季・複数年に分散、位置情報の公開/非公開、タグ0件〜20件（上限）、英語タイトル・キャプションの空欄、タイトル100文字（上限）、お気に入り数0〜5件（同数あり）
- ポートフォリオ（`localuser01`）：フィーチャー型/グリッド型 × 公開中/下書き、公開できない下書き（テーマ未入力、行の枚数と写真の枚数の不一致、写真0枚）、上限値（テーマ100文字・説明文2000文字・タグ30件）。公開中の2件（P1・P3）で写真7を共有しており、削除すると両方が下書きに戻る。地図型（P11・公開中）は北海道〜沖縄の撮影地にピンが立ち、位置情報が非公開の写真・撮影場所が未登録の写真（写真27）も含むため、編集画面で地図に表示されない旨の警告を確認できる
- ポートフォリオ（`localuser05`）：一覧のページング（20件ずつ）の確認用に公開中22件。表示順は番号順で、更新日時は番号が大きいほど新しい（更新日時ではなく表示順に並ぶことの確認用）
- お問い合わせ：未対応、回答済み（既読/未読）、管理者の返信3件、取り下げ（返信あり/なし）、上限値（件名100文字・本文2000文字）。返信は `localuser03` が投稿
- ダミー画像（ImageMagickで生成）は、アプリと同じ `{アカウント番号}/{写真番号}-{ランダム}.jpg` のオブジェクトキーでMinIOへアップロード

## ビルド・テスト

```bash
# ビルド
just gallery-api-build

# 単体テストの実行
just gallery-api-unitTest

# 統合テストの実行（要Docker）
just gallery-api-integrationTest

# 全テストの実行（要Docker）
just gallery-api-allTest

# カバレッジレポートの生成（要Docker）
#   単体のみ:   build/reports/jacoco/jacocoUnitReport/html/index.html
#   結合のみ:   build/reports/jacoco/jacocoIntegrationReport/html/index.html
#   単体＋結合: build/reports/jacoco/jacocoAggregateReport/html/index.html
./gallery-api/gradlew -p gallery-api unitTest integrationTest jacocoUnitReport jacocoIntegrationReport jacocoAggregateReport

# WARファイルの生成
./gallery-api/gradlew -p gallery-api war

# クリーンビルド
just gallery-api-clean-build
```

```bash
# portfolio-api（Go）の単体テスト・結合テスト（結合は要Docker）・静的解析・GraphQLコード生成・ローカル起動
just portfolio-api-test
just portfolio-api-integrationTest
just portfolio-api-lint
just portfolio-api-generate
just portfolio-api-run
```

```bash
# フロントエンドのビルド
just front-build

# フロントエンドのlint
just lint

# フロントエンドの単体テスト（Jest）
just front-test
```

### E2Eテストの実行（要Docker）

フロントエンドの画面操作を通したE2Eテスト（Playwright）を一括実行できます。DB（docker-compose）とバックエンドが未起動の場合は自動的に起動し、終了後に自動起動したバックエンドは停止します。
ポートフォリオの公開ページのテストのため、portfolio-api（Go、8081番ポート）も同様に未起動ならビルドして起動し、終了後に停止します（Go は mise で導入）。

```bash
just e2e
# もしくは
./scripts/e2e.sh
```

> **バックエンドを起動したままにしない**
> E2Eはテストごとにアカウントを登録するため、**レート制限を無効化した専用設定
> （`RATE_LIMIT_ENABLED=false`）で起動したバックエンドが必要**です。`just gallery-api-run` 等で
> 手動起動したインスタンス（既定は `RATE_LIMIT_ENABLED=true`）が8080に残っていると、
> アカウント登録の上限（`app.rate-limit.register`＝10件/3600秒）に達して11件目以降が
> `429` になり、**多数のテストがまとめて失敗**します。
> `just e2e` は起動済みのバックエンドを検出すると中断するので、停止してから実行し直してください。
>
> ```bash
> lsof -ti:8080 | xargs kill -9 && just e2e
> ```
>
> レート制限を無効化して起動済みであることが確実な場合のみ、`E2E_REUSE_BACKEND=1 just e2e` で
> そのインスタンスを再利用できます。

DB・バックエンドを自分で起動済みの場合は、フロントエンドのみで直接実行できます（この場合も
バックエンドは `RATE_LIMIT_ENABLED=false` で起動しておく必要があります。公開ページのテストには `just portfolio-api-run` で portfolio-api も起動しておいてください）。

```bash
cd frontend && pnpm test:e2e
```

> **並列数**
> 並列ワーカー数の既定は `2` です（backendのJVM・Docker・devサーバー・ブラウザが同居する環境で
> CPUが飽和し、待ち時間のアサーションが不定期に落ちるため、8コア機での実測値に合わせています）。
> コア数の多いマシン・CIランナーでは環境変数 `PW_WORKERS` で引き上げられます。
>
> ```bash
> PW_WORKERS=4 just e2e
> ```

## アーキテクチャ

アーキテクチャの詳細は [`doc/architecture/`](doc/architecture/) を参照してください。

## データベース構成

データベースドキュメント（ER図・テーブル定義・データディクショナリ）はSchemaSpyで自動生成します。

```bash
# DBが起動している状態で実行
just db-doc
```

生成後、`doc/database/common/index.html`（commonスキーマ）と`doc/database/photo/index.html`（photoスキーマ）をブラウザで開いてください。

## コード構造の可視化（JIG / Spring Modulith）

[JIG（Java Integration Graph）](https://github.com/dddjava/jig)によるコード構造のドキュメントを自動生成できます。パッケージ関連図・ユースケース図・ドメインモデルなどが出力されます。

```bash
just jig
```

生成後、`gallery-api/build/jig/index.html` をブラウザで開いてください。

また、Spring Modulithによるモジュール構成図（PlantUML）とモジュールキャンバス（AsciiDoc）を生成できます。

```bash
just modulith-doc
```

生成後、`doc/modulith/` 配下のファイルを参照してください。

## 画面設計

画面遷移図・画面一覧の詳細は [`doc/view/`](doc/view/) を参照してください。

## API

REST APIの詳細は `http://localhost:8080/scalar` を参照してください。

公開ページ向けのポートフォリオ表示API（GraphQL）のスキーマは `portfolio-api/graph/schema.graphqls` が正本です。詳細は [`doc/architecture/portfolio-api.md`](doc/architecture/portfolio-api.md) を参照してください。

## プロジェクト構成

```
WebGallery/
├── .mise.toml                     # Node.js・Goバージョン定義（mise）
├── justfile                       # タスクランナー定義（just）
├── .github
│   ├── ISSUE_TEMPLATE
│   │   ├── テストissue.md          # テスト用Issueのテンプレート
│   │   └── 開発issue.md            # 開発用Issueのテンプレート
│   └── workflows
│       ├── checkstyle.yml          # CheckstyleによるJavadocチェックのGithub Action
│       ├── dependency-scan.yml     # OSV-Scannerによる依存関係の脆弱性スキャン（PR時・毎日定期実行）のGithub Action
│       └── test.yml                # テスト実行・カバレッジレポート（JaCoCo・Go・Jest）のGithub Action
├── docker-compose.yml
├── docker/
│   ├── db/                        # DBイメージ用Dockerfile
│   └── schemaspy/                 # SchemaSpy設定ファイル
├── db/                             # DB初期化スクリプト
│   ├── init/                       # 初期化エントリポイント
│   ├── common/                     # commonスキーマSQL
│   └── photo/                      # photoスキーマSQL
├── doc/
│   ├── architecture/               # アーキテクチャ設計書
│   ├── database/                   # データベースドキュメント（SchemaSpy自動生成）
│   ├── modulith/                   # モジュールドキュメント（Spring Modulith自動生成）
│   └── view/                       # 画面設計書
├── scripts/
│   ├── e2e.sh                      # E2Eテスト一括実行スクリプト（DB・バックエンド・portfolio-api自動起動）
│   └── seed-local-data.sh          # ローカル動作確認用のダミーデータ投入スクリプト
├── portfolio-api/                  # 公開ページ向けのポートフォリオ表示API（Go・GraphQL。doc/architecture/portfolio-api.md）
├── frontend/                       # フロントエンド（Next.js）
│   ├── package.json
│   ├── pnpm-lock.yaml
│   ├── pnpm-workspace.yaml
│   ├── next.config.ts              # Next.js設定（APIプロキシ等）
│   ├── next-env.d.ts               # Next.js TypeScript型定義
│   ├── tsconfig.json
│   ├── eslint.config.mjs
│   ├── postcss.config.mjs
│   ├── jest.config.js              # Jestテスト設定
│   ├── playwright.config.ts        # E2Eテスト設定
│   ├── e2e/                        # Playwright E2Eテスト
│   │   ├── pages/                  # ページ単位のE2Eテスト
│   │   └── scenarios/              # ページ間シナリオのE2Eテスト
│   ├── public/
│   │   └── image/                  # 静的画像（アイコン等）
│   └── src/
│       ├── proxy.ts                     # ルーティング制御（Next.js proxy。`/` を `/login` へリダイレクト）
│       ├── __tests__/                   # proxy.ts のJestテスト
│       ├── app/
│       │   ├── favicon.ico              # ファビコン
│       │   ├── globals.css              # グローバルCSS
│       │   ├── layout.tsx               # ルートレイアウト
│       │   ├── error.tsx                # ページ単位のエラーバウンダリ
│       │   ├── global-error.tsx         # ルートレイアウトのエラーバウンダリ
│       │   ├── page.tsx                 # トップページ
│       │   ├── login/                   # ログインページ（__tests__/にJestテスト）
│       │   ├── register/               # アカウント登録ページ（__tests__/にJestテスト）
│       │   ├── account_list/           # アカウント一覧ページ（__tests__/にJestテスト）
│       │   ├── [accountId]/
│       │   │   ├── account_setting/    # アカウント設定ページ（__tests__/にJestテスト）
│       │   │   └── portfolio_setting/  # ポートフォリオ設定（一覧・作成・編集）・額縁テンプレート（frame_templates/）ページ（__tests__/にJestテスト）
│       │   ├── portfolio/[accountId]/  # ポートフォリオ公開ページ（一覧・[portfolioNo]/に詳細。未ログイン可）
│       │   ├── photo/[photoAccountId]/
│       │   │   ├── photo_list/         # 写真一覧ページ（PhotoSwipe統合、__tests__/にJestテスト）
│       │   │   ├── photo_detail/       # 写真詳細ページ（__tests__/にJestテスト）
│       │   │   └── photo_setting/      # 写真設定ページ（__tests__/にJestテスト）
│       │   ├── admin/
│       │   │   └── account_management/ # 管理者アカウント管理ページ（__tests__/にJestテスト）
│       │   └── api/[...path]/
│       │       ├── route.ts            # `/api/*` をバックエンドへ中継するプロキシ（CSRF検証・ボディ上限・multipart対応）
│       │       └── __tests__/          # Jestテスト
│       ├── components/
│       │   ├── layout/                  # 共通レイアウト
│       │   │   ├── Header.tsx
│       │   │   ├── Header.module.css
│       │   │   ├── Footer.tsx
│       │   │   └── fonts/               # セルフホストフォント（woff2）
│       │   ├── portfolio/               # ポートフォリオ公開ページのテンプレート（templates/。__tests__/にJestテスト）
│       │   └── ui/                      # 汎用UIコンポーネント
│       │       └── ModalDialog.tsx      # モーダルダイアログ（__tests__/にJestテスト）
│       └── lib/
│           ├── api/
│           │   └── client.ts            # APIクライアント（__tests__/にJestテスト）
│           ├── portfolio-api/           # portfolio-api（GraphQL）のサーバー専用クライアント・クエリ・型（__tests__/にJestテスト）
│           ├── auth/
│           │   ├── AuthProvider.tsx      # 認証プロバイダー
│           │   └── __tests__/            # Jestテスト
│           ├── a11y.ts                  # アクセシビリティユーティリティ
│           ├── consts.ts                # フロントエンド共有定数（バックエンドの値と同期）
│           ├── cookie.ts                # Cookie操作ユーティリティ（__tests__/にJestテスト）
│           ├── url.ts                   # URL操作ユーティリティ（__tests__/にJestテスト）
│           └── validation.ts            # 入力バリデーション（__tests__/にJestテスト）
├── gallery-api/                    # バックエンド（Spring Boot）
│   ├── build.gradle
│   ├── settings.gradle
│   ├── gradle.properties           # Gradleビルドキャッシュ等のビルド設定
│   ├── gradlew / gradlew.bat      # Gradleラッパー
│   ├── gradle/                     # Gradleラッパー JAR
│   ├── config/
│   │   └── checkstyle/
│   │       └── checkstyle.xml      # Checkstyle設定ファイル
│   ├── set-env.sh                  # 環境変数設定スクリプト
│   └── src/
│       ├── main/
│       │   ├── java/com/web/gallery/       # オニオンアーキテクチャ（domain→application→infrastructure/presentation）
│       │   │   ├── domain/                     # 【中心・外部依存なし】
│       │   │   │   ├── model/{機能}/               # 値オブジェクト（record）
│       │   │   │   ├── service/                    # ドメインサービス（Policyサフィックス）
│       │   │   │   ├── event/                      # ドメインイベント定義+Listener
│       │   │   │   ├── exception/                  # カスタム例外
│       │   │   │   ├── enumeration/                # ビジネス区分値Enum
│       │   │   │   └── constant/                   # 定数（Consts, MessageConst, ApiRoutes）
│       │   │   ├── application/                # 【ユースケース】
│       │   │   │   ├── model/{機能}/               # Modelオブジェクト（レイヤー間転送用）
│       │   │   │   ├── aggregate/                  # 集約ルート（複数テーブルにまたがる整合性・ライフサイクル管理）
│       │   │   │   ├── service/{機能}/ + service/impl/{機能}/
│       │   │   │   ├── repository/{機能}/          # リポジトリインターフェース（ポート）
│       │   │   │   ├── helper/                     # 技術的な処理のポート（JwtTokenProvider等）
│       │   │   │   └── config/                     # 設定値のポート（AccountConfig等）
│       │   │   ├── infrastructure/             # 【技術詳細・外側】
│       │   │   │   ├── persistence/{entity,dto,mapper,repository}/{機能}/、type_handler/
│       │   │   │   ├── scheduler/                  # 定期実行タスク（lock/にSchedulerLock関連を集約）
│       │   │   │   ├── security/                   # JwtTokenProviderImpl、SessionHelper、aspect/、annotation/
│       │   │   │   ├── web/                        # ClientIpResolver、Security/Cors/RateLimit系Config
│       │   │   │   ├── helper/                     # PhotoDirectionResolver等
│       │   │   │   └── config/                     # Configポートの実装（*ConfigImpl）、DataSource/S3/Scheduling等
│       │   │   └── presentation/
│       │   │       ├── controller/{機能}/          # コントローラ
│       │   │       ├── request/{機能}/             # リクエストDTO
│       │   │       ├── response/{機能}/            # レスポンスDTO
│       │   │       └── converter/{機能}/           # Request→ModelのConverter
│       │   └── resources/
│       │       ├── application.yml
│       │       ├── application-local.yml       # ローカル開発用プロファイル
│       │       ├── application-development.yml # 開発環境用プロファイル
│       │       ├── application-prod.yml        # 本番環境用プロファイル
│       │       ├── messages.properties
│       │       └── com/web/gallery/infrastructure/persistence/mapper/  # MyBatis XMLマッパー
│       └── test/
│           ├── java/com/web/gallery/   # テストクラス（main側と同じパッケージ構成）
│           └── resources/
│               ├── application-test.yml
│               ├── json/controller     # テスト用リクエストjson
│               └── sql/                # テスト用SQL
```

詳しくは[オニオンアーキテクチャ全体像](.claude/rules/architecture-overview.md)を参照。
