/**
 * バックエンドAPIとの通信を管理するクライアントモジュール
 */

import type {
  PasskeyAuthenticationOptionsJSON,
  PasskeyRegistrationOptionsJSON,
} from "@/lib/auth/passkey";
import { REFERER_MAX_LENGTH } from "@/lib/validation";

const API_BASE_URL = process.env.NEXT_PUBLIC_API_BASE_URL || "";

/**
 * API 呼び出しが HTTP エラーを返したことを表すエラー
 *
 * 呼び出し側が HTTP ステータスに応じて分岐（例：403 の再認証失敗を数える）できるよう、
 * メッセージに加えて `status` を保持する。
 */
export class ApiError extends Error {
  readonly status: number;
  constructor(message: string, status: number) {
    super(message);
    this.name = "ApiError";
    this.status = status;
  }
}

/**
 * パスセグメントを URL エンコードする
 *
 * 経路上の `app/api/[...path]/route.ts` でもドットセグメント等は拒否されるが、
 * 多層防御としてクライアント側でもパスパラメータをエスケープする。
 */
const seg = (value: string | number): string => encodeURIComponent(String(value));

/**
 * 遷移元URL（`document.referrer`）をバックエンドの上限まで切り詰める
 *
 * `document.referrer` の内容は流入元サイトが自由に決められる（`Referrer-Policy: unsafe-url`
 * を指定すれば自サイトの完全なURLが入る）。長さを検証せずに送ると、バックエンドの
 * `@Size(max = REFERER_MAX_LENGTH)` に弾かれて写真一覧・写真詳細の取得自体が 400 で失敗し、
 * 「外部サイトが長いURLでリンクしているだけでギャラリーが開けない」状態になる。
 * 分析ログの用途では流入元が判別できれば十分なため、上限を超える分は切り捨てる。
 *
 * 文字数の数え方はバックエンドの `@Size`（Java の `String#length` ＝ UTF-16 コードユニット）
 * と揃える。切り詰めの境界でサロゲートペアが割れないよう、末尾に単独のハイサロゲートが
 * 残った場合は1コードユニット分落とす。
 *
 * @param value 遷移元URL（未取得の場合は空文字・undefined）
 * @returns 切り詰め後の遷移元URL。空の場合は undefined（クエリに載せない）
 */
function toRefererParam(value: string | undefined): string | undefined {
  if (!value) return undefined;
  if (value.length <= REFERER_MAX_LENGTH) return value;
  const truncated = value.slice(0, REFERER_MAX_LENGTH);
  const lastUnit = truncated.charCodeAt(truncated.length - 1);
  // 0xD800〜0xDBFF はサロゲートペアの前半。後半が切り落とされた状態を残さない
  return lastUnit >= 0xd800 && lastUnit <= 0xdbff
    ? truncated.slice(0, -1)
    : truncated;
}

/** メモリ上にアクセストークンを保持 */
let accessToken: string | null = null;

/**
 * 当該セッションの認証状態の推定値
 * - "anonymous" の場合、fetchWithAuthは先読みのリフレッシュを行わない
 */
let sessionAuthState: "unknown" | "authenticated" | "anonymous" = "unknown";

/**
 * 認証状態の世代番号
 *
 * login / logout のたびにインクリメントする。進行中のリフレッシュ処理は開始時点の
 * 世代を記憶し、応答適用前に世代が変わっていたら結果を破棄する。これにより
 * 「マウント時の先読みリフレッシュ応答が、その後に成立したログインのトークンや
 * セッション状態を上書きする」競合を防ぐ。
 */
let authEpoch = 0;

/**
 * 直近でリフレッシュが「一時的な失敗」（ネットワーク例外・5xx）で終わった時刻。
 * バックエンド断・オフライン時に画面遷移のたびリフレッシュ要求が飛ぶのを防ぐため、
 * この時刻から {@link REFRESH_RETRY_COOLDOWN_MS} の間は再試行をスキップする。
 * 明確な認証エラー（401/403）や成功・login/logout ではリセットされる。
 */
let lastRefreshTransientFailureAt = 0;

/** 一時的な失敗後にリフレッシュ再試行を抑止するクールダウン（ミリ秒） */
const REFRESH_RETRY_COOLDOWN_MS = 5_000;

/**
 * レスポンスボディからエラーメッセージを取り出す
 *
 * 5xx（サーバー内部エラー）は内部的な例外メッセージが含まれ得るため既定文言を返す。
 * 4xx（バリデーション・認証エラー等）はユーザー向けのメッセージとして採用する。
 *
 * @param response fetchのレスポンス
 * @param fallback 取り出せなかった場合の既定メッセージ
 * @returns エラーメッセージ
 */
async function readErrorMessage(
  response: Response,
  fallback: string
): Promise<string> {
  if (response.status >= 500) return fallback;
  try {
    const text = await response.text();
    if (!text) return fallback;
    try {
      const body = JSON.parse(text);
      return body.errorMessage || body.message || fallback;
    } catch {
      return fallback;
    }
  } catch {
    return fallback;
  }
}

/**
 * レスポンスボディを JSON として読み取る
 *
 * 2xx でも本文が空・非 JSON の場合に生の SyntaxError がそのまま UI に
 * 表示されるのを防ぎ、既定文言へフォールバックする。
 *
 * @param response fetch のレスポンス
 * @returns パース済み JSON
 */
async function readJson<T>(response: Response): Promise<T> {
  try {
    return (await response.json()) as T;
  } catch {
    throw new Error(
      "サーバーからの応答を解釈できませんでした。時間をおいて再度お試しください"
    );
  }
}

/**
 * アクセストークンを取得する
 */
export function getAccessToken(): string | null {
  return accessToken;
}

/**
 * アクセストークンを設定する
 */
export function setAccessToken(token: string | null): void {
  accessToken = token;
}

/**
 * 認証状態を未ログイン確定へ完全にリセットする
 *
 * `accessToken` だけでなく `sessionAuthState` と `authEpoch` もまとめて更新する。
 * `login()` が途中まで進んだ後にトークン解釈へ失敗した場合など、
 * 「トークンは null だがセッション状態は authenticated のまま」という不整合を防ぐ。
 * 進行中のリフレッシュ応答は世代不一致で破棄される。
 */
export function clearAuthState(): void {
  accessToken = null;
  sessionAuthState = "anonymous";
  lastRefreshTransientFailureAt = 0;
  authEpoch++;
}

/**
 * ログイン系 API（パスキー・リカバリーコードによる復旧）の応答を検証し、認証状態を確定させる
 *
 * @param response ログイン系 API のレスポンス
 * @param fallback 失敗時の既定メッセージ
 * @returns アクセストークンと有効期限
 */
async function applyLoginResponse(
  response: Response,
  fallback: string
): Promise<{ accessToken: string; expiresIn: number }> {
  if (!response.ok) {
    throw new ApiError(await readErrorMessage(response, fallback), response.status);
  }

  const data = await readJson<{ accessToken: string; expiresIn: number }>(
    response
  );
  // 応答に文字列のアクセストークンが含まれない場合はログイン失敗として扱う
  // （壊れた応答で「認証済みだがトークン無し」状態に陥るのを防ぐ）
  if (typeof data.accessToken !== "string" || data.accessToken === "") {
    throw new Error(
      "サーバーからの応答を解釈できませんでした。時間をおいて再度お試しください"
    );
  }
  // 先にトークンを確定させてから世代を進める。これ以降、開始済みのリフレッシュ
  // 応答は世代不一致で破棄され、このログイン結果を上書きできない。
  accessToken = data.accessToken;
  sessionAuthState = "authenticated";
  lastRefreshTransientFailureAt = 0;
  authEpoch++;
  return data;
}

/**
 * パスキー認証オプション（チャレンジ等）を発行する
 *
 * 未ログインで呼び出す公開 API のため、生 fetch を使う
 */
export async function getPasskeyAuthenticationOptions(): Promise<PasskeyAuthenticationOptionsJSON> {
  let response: Response;
  try {
    response = await fetch(`${API_BASE_URL}/api/v1/auth/passkey/options`, {
      method: "POST",
      headers: { Accept: "application/json" },
      credentials: "include",
    });
  } catch {
    throw new Error("サーバーに接続できませんでした。時間をおいて再度お試しください");
  }
  if (!response.ok) {
    throw new ApiError(
      await readErrorMessage(response, "パスキーによるログインを開始できませんでした"),
      response.status
    );
  }
  return readJson<PasskeyAuthenticationOptionsJSON>(response);
}

/**
 * パスキーログインAPIを呼び出す
 *
 * @param credential 認証レスポンス（`PublicKeyCredential#toJSON()` の形式の JSON 文字列）
 */
export async function loginWithPasskey(
  credential: string
): Promise<{ accessToken: string; expiresIn: number }> {
  // 認証の起点となる呼び出しのため、意図的に生 fetch を使う
  // （fetchWithAuth はトークン前提でリフレッシュを試みてしまう）
  let response: Response;
  try {
    response = await fetch(`${API_BASE_URL}/api/v1/auth/passkey/login`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      credentials: "include",
      body: JSON.stringify({ credential }),
    });
  } catch {
    throw new Error("サーバーに接続できませんでした。時間をおいて再度お試しください");
  }

  return applyLoginResponse(response, "パスキーによる認証に失敗しました");
}

/**
 * リカバリーコードで本人確認し、新しいパスキーを作成するためのオプション（チャレンジ等）を発行する
 *
 * パスキーをすべて失った利用者の復旧に使う。照合したリカバリーコードはこの時点で使用済みになる。
 * 未ログインで呼び出す公開 API のため、生 fetch を使う
 *
 * @param accountId アカウントID
 * @param recoveryCode リカバリーコード（ハイフン・空白の有無、大文字・小文字は問わない）
 */
export async function getRecoveryOptions(
  accountId: string,
  recoveryCode: string
): Promise<PasskeyRegistrationOptionsJSON> {
  let response: Response;
  try {
    response = await fetch(`${API_BASE_URL}/api/v1/auth/recovery/options`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      credentials: "include",
      body: JSON.stringify({ accountId, recoveryCode }),
    });
  } catch {
    throw new Error("サーバーに接続できませんでした。時間をおいて再度お試しください");
  }
  if (!response.ok) {
    throw new ApiError(
      await readErrorMessage(response, "リカバリーコードによる復旧を開始できませんでした"),
      response.status
    );
  }
  return readJson<PasskeyRegistrationOptionsJSON>(response);
}

/**
 * リカバリーコードによる復旧ログインAPIを呼び出す（新しいパスキーを登録してログインする）
 *
 * @param credential 新しいパスキーの登録レスポンス（`PublicKeyCredential#toJSON()` の形式の JSON 文字列）
 * @param passkeyName 新しいパスキーの名前
 */
export async function loginWithRecoveryCode(
  credential: string,
  passkeyName: string
): Promise<{ accessToken: string; expiresIn: number }> {
  // 認証の起点となる呼び出しのため、意図的に生 fetch を使う
  let response: Response;
  try {
    response = await fetch(`${API_BASE_URL}/api/v1/auth/recovery/login`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      credentials: "include",
      body: JSON.stringify({ credential, passkeyName }),
    });
  } catch {
    throw new Error("サーバーに接続できませんでした。時間をおいて再度お試しください");
  }

  return applyLoginResponse(response, "パスキーの登録に失敗しました");
}

/**
 * 進行中のリフレッシュ処理を共有するためのプロミス
 * （同時に複数のリクエストがリフレッシュを要求してもAPI呼び出しは1回にまとめる）
 */
let refreshInFlight: Promise<boolean> | null = null;

/**
 * リフレッシュトークンを使ってアクセストークンを更新する
 *
 * 同時呼び出しは進行中の1回にまとめる（シングルフライト）。
 * リフレッシュトークンをローテーションするバックエンドで、並行した複数の
 * リフレッシュにより後発のリクエストが無効化される競合を避ける。
 *
 * セッション状態を "anonymous"（未ログイン確定）へ落とすのは、リフレッシュAPIが
 * 204（リフレッシュトークンの cookie が無い＝未ログイン）または 401/403 を返した場合のみ。ネットワーク例外や 5xx などの一時的な失敗では
 * セッション状態を変更せず、次回のリクエストで再試行できるようにする。
 */
export function refresh(): Promise<boolean> {
  // 直近の一時的な失敗から日が浅い場合は、無駄な再試行でバックエンドを叩かない
  if (
    !refreshInFlight &&
    lastRefreshTransientFailureAt !== 0 &&
    Date.now() - lastRefreshTransientFailureAt < REFRESH_RETRY_COOLDOWN_MS
  ) {
    return Promise.resolve(false);
  }
  if (!refreshInFlight) {
    refreshInFlight = doRefresh().finally(() => {
      refreshInFlight = null;
    });
  }
  return refreshInFlight;
}

/**
 * リフレッシュAPIを実際に呼び出す（{@link refresh} からのみ利用する）
 */
async function doRefresh(): Promise<boolean> {
  // このリフレッシュ処理の開始時点の世代。応答適用前に login/logout が
  // 起きていたら（世代不一致）グローバルな状態は書き換えない。
  const epoch = authEpoch;
  const isStale = () => authEpoch !== epoch;

  let response: Response;
  try {
    response = await fetch(`${API_BASE_URL}/api/v1/auth/refresh`, {
      method: "POST",
      credentials: "include",
    });
  } catch {
    // ネットワーク例外は一時的な失敗として扱い、セッション状態は変更しない
    if (!isStale()) {
      accessToken = null;
      lastRefreshTransientFailureAt = Date.now();
    }
    return false;
  }

  // cookie が無い（未ログイン）場合、バックエンドはエラーではなく本文なしの 204 を返す
  // （未ログインで画面を開くたびにブラウザへ 401 が記録されないようにするため）
  if (response.status === 204) {
    if (isStale()) return false;
    accessToken = null;
    sessionAuthState = "anonymous";
    lastRefreshTransientFailureAt = 0;
    return false;
  }

  if (!response.ok) {
    if (isStale()) return false;
    accessToken = null;
    // 認証エラー（401/403）のみ未ログイン確定とする。5xx 等は一時的失敗として
    // クールダウンを設定し、次回以降の即時再試行を抑止する。
    if (response.status === 401 || response.status === 403) {
      sessionAuthState = "anonymous";
      lastRefreshTransientFailureAt = 0;
    } else {
      lastRefreshTransientFailureAt = Date.now();
    }
    return false;
  }

  try {
    const data = await response.json();
    if (isStale()) return false;
    // 文字列のアクセストークンが得られない応答は失敗扱いにする
    // （`sessionAuthState="authenticated"` かつトークン無しでリフレッシュが
    //   永久にスキップされる不整合を防ぐ）
    if (typeof data?.accessToken !== "string" || data.accessToken === "") {
      accessToken = null;
      return false;
    }
    accessToken = data.accessToken;
    sessionAuthState = "authenticated";
    lastRefreshTransientFailureAt = 0;
    return true;
  } catch {
    if (!isStale()) accessToken = null;
    return false;
  }
}

/**
 * ログアウトAPIを呼び出す
 */
export async function logout(): Promise<void> {
  try {
    await fetch(`${API_BASE_URL}/api/v1/auth/logout`, {
      method: "POST",
      credentials: "include",
    });
  } catch {
    // ログアウトAPIの失敗は無視し、クライアント側の状態だけクリアする
  }
  accessToken = null;
  sessionAuthState = "anonymous";
  lastRefreshTransientFailureAt = 0;
  // 進行中のリフレッシュ応答がログアウト後の状態を上書きしないよう世代を進める
  authEpoch++;
}

/**
 * 認証付きfetchを行う（401時に自動リフレッシュ+リトライ）
 */
export async function fetchWithAuth(
  url: string,
  options: RequestInit = {}
): Promise<Response> {
  const headers = new Headers(options.headers);
  headers.set("Accept", "application/json");
  // AuthProvider のマウント時に開始されたセッション復元リフレッシュが進行中なら、
  // その結果（accessToken / sessionAuthState）を先に反映させてから判断する。
  // これにより sessionAuthState が "unknown" のまま独自にもう一度 refresh を呼ぶ二重処理を避ける。
  if (refreshInFlight) {
    await refreshInFlight;
  }
  // 未ログインが確定している場合は無駄なリフレッシュ試行を行わない
  if (!accessToken && sessionAuthState !== "anonymous") {
    await refresh();
  }
  if (accessToken) {
    headers.set("Authorization", `Bearer ${accessToken}`);
  }

  let response = await fetch(`${API_BASE_URL}${url}`, {
    ...options,
    headers,
    credentials: "include",
  });

  if (response.status === 401) {
    const refreshed = await refresh();
    // await 後に別コンテキストの logout/clearAuthState でトークンが消えている
    // 可能性があるため、グローバルではなくこの時点の値を控えて使う（`Bearer null` 送出防止）
    const refreshedToken = accessToken;
    if (refreshed && refreshedToken) {
      headers.set("Authorization", `Bearer ${refreshedToken}`);
      response = await fetch(`${API_BASE_URL}${url}`, {
        ...options,
        headers,
        credentials: "include",
      });
      // リフレッシュ直後の再リクエストも 401 の場合、認証は実効的に失効している。
      // 認証状態を未ログイン確定へ倒し、以降のガード付きページで /login へ
      // 誘導できるようにする（汎用エラーのまま袋小路になるのを防ぐ）。
      if (response.status === 401) {
        clearAuthState();
      }
    }
  }

  return response;
}

/** アカウント一覧レスポンス（バックエンドはページング済みの結果を返す） */
export interface AccountListGetResponse {
  isLast: boolean;
  accountList: AccountListItem[];
}

/**
 * アカウント一覧を1ページ分取得する
 */
export async function getAccountList(pageNo: number = 1): Promise<AccountListGetResponse> {
  // 現状この一覧は公開 API だが、将来保護 API 化しても静かに壊れないよう
  // 認証付き fetch を通す（未ログイン時も追加のリフレッシュ試行が走るだけで害はない）
  const response = await fetchWithAuth(`/api/v1/accounts?pageNo=${pageNo}`);
  if (!response.ok) {
    throw new Error(await readErrorMessage(response, "アカウント一覧の取得に失敗しました"));
  }
  return readJson<AccountListGetResponse>(response);
}

/**
 * アカウント詳細情報を取得する
 */
export async function getAccount(accountId: string): Promise<AccountDetail> {
  const response = await fetchWithAuth(`/api/v1/accounts/${seg(accountId)}`);
  if (!response.ok) {
    throw new Error(await readErrorMessage(response, "アカウント情報の取得に失敗しました"));
  }
  return readJson<AccountDetail>(response);
}

/**
 * 本人確認の対象となる重要操作
 *
 * 本人確認用のチャレンジは発行時の対象操作に紐づき、別の操作には使えない
 */
export type ReauthenticationOperation =
  | "passkey_registration"
  | "passkey_deletion"
  | "account_deletion"
  | "recovery_code_regeneration";

/**
 * 重要操作（パスキーの登録・削除、退会、リカバリーコードの再発行）の前の本人確認に使う、
 * 認証オプション（チャレンジ等）を発行する
 *
 * 返ったチャレンジに本人のパスキーで署名した認証レスポンスを、各操作のリクエストに添える。
 * チャレンジは `operation` で指定した操作の本人確認にしか使えない
 */
export async function getReauthenticationOptions(
  accountId: string,
  operation: ReauthenticationOperation
): Promise<PasskeyAuthenticationOptionsJSON> {
  const response = await fetchWithAuth(
    `/api/v1/accounts/${seg(accountId)}/reauthentication-options`,
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ operation }),
    }
  );
  if (!response.ok) {
    throw new ApiError(
      await readErrorMessage(response, "本人確認を開始できませんでした"),
      response.status
    );
  }
  return readJson<PasskeyAuthenticationOptionsJSON>(response);
}

/**
 * アカウントを削除する
 *
 * 本人確認のためのパスキーの認証レスポンスはリクエストボディ（JSON）で送る。
 * DELETE のボディは一部の CDN・リバースプロキシ・WAF で破棄されうるため、
 * `POST /api/v1/accounts/{id}/deletion` を呼び出す。
 *
 * @param credential 本人確認用の認証レスポンス（{@link getReauthenticationOptions} のチャレンジへの署名）
 */
export async function deleteAccount(accountId: string, credential: string): Promise<void> {
  const response = await fetchWithAuth(
    `/api/v1/accounts/${seg(accountId)}/deletion`,
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ credential }),
    }
  );
  if (!response.ok) {
    throw new ApiError(
      await readErrorMessage(response, "アカウントの削除に失敗しました"),
      response.status
    );
  }
}

/**
 * アカウント情報を更新する
 */
export async function updateAccount(
  accountId: string,
  data: AccountUpdateData
): Promise<AccountUpdateResult> {
  const response = await fetchWithAuth(`/api/v1/accounts/${seg(accountId)}`, {
    method: "PUT",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(data),
  });
  if (!response.ok) {
    throw new ApiError(
      await readErrorMessage(response, "アカウント情報の更新に失敗しました"),
      response.status
    );
  }
  return readJson<AccountUpdateResult>(response);
}

/** 登録済みパスキー（公開鍵等の技術的な値は含まない） */
export interface PasskeyItem {
  passkeyNo: number;
  passkeyName: string;
  /** iCloud キーチェーン・Google パスワードマネージャー等で複数の端末に同期されるパスキーか */
  isSynced: boolean;
  createdAt: string | null;
  lastUsedAt: string | null;
}

/** パスキー一覧レスポンス */
export interface PasskeyListResponse {
  passkeys: PasskeyItem[];
  /** 登録できるパスキー数の上限 */
  maxCount: number;
}

/**
 * 本人のパスキー一覧を取得する
 */
export async function getPasskeys(accountId: string): Promise<PasskeyListResponse> {
  const response = await fetchWithAuth(`/api/v1/accounts/${seg(accountId)}/passkeys`);
  if (!response.ok) {
    throw new ApiError(
      await readErrorMessage(response, "パスキー一覧の取得に失敗しました"),
      response.status
    );
  }
  return readJson<PasskeyListResponse>(response);
}

/**
 * パスキー登録オプション（チャレンジ等）を発行する
 *
 * アクセストークンを盗んだ第三者が自分のパスキーを登録して居座るのを防ぐため、
 * 登録済みのパスキーによる本人確認が必要（認証レスポンスをリクエストボディで送る）
 *
 * @param credential 本人確認用の認証レスポンス
 */
export async function createPasskeyRegistrationOptions(
  accountId: string,
  credential: string
): Promise<PasskeyRegistrationOptionsJSON> {
  const response = await fetchWithAuth(
    `/api/v1/accounts/${seg(accountId)}/passkeys/registration-options`,
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ credential }),
    }
  );
  if (!response.ok) {
    throw new ApiError(
      await readErrorMessage(response, "パスキーの登録を開始できませんでした"),
      response.status
    );
  }
  return readJson<PasskeyRegistrationOptionsJSON>(response);
}

/**
 * パスキーを登録する
 *
 * @param credential 登録レスポンス（`PublicKeyCredential#toJSON()` の形式の JSON 文字列）
 * @param passkeyName パスキー名
 */
export async function registerPasskey(
  accountId: string,
  credential: string,
  passkeyName: string
): Promise<PasskeyItem> {
  const response = await fetchWithAuth(`/api/v1/accounts/${seg(accountId)}/passkeys`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ credential, passkeyName }),
  });
  if (!response.ok) {
    throw new ApiError(
      await readErrorMessage(response, "パスキーの登録に失敗しました"),
      response.status
    );
  }
  return readJson<PasskeyItem>(response);
}

/**
 * パスキー名を変更する
 */
export async function renamePasskey(
  accountId: string,
  passkeyNo: number,
  passkeyName: string
): Promise<void> {
  const response = await fetchWithAuth(
    `/api/v1/accounts/${seg(accountId)}/passkeys/${seg(passkeyNo)}`,
    {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ passkeyName }),
    }
  );
  if (!response.ok) {
    throw new ApiError(
      await readErrorMessage(response, "パスキー名の変更に失敗しました"),
      response.status
    );
  }
}

/**
 * パスキーを削除する
 *
 * ログイン手段を失わせる操作のため、パスキーによる本人確認が必要（最後の1件は削除できない）。
 * アカウント削除と同じ理由で DELETE ではなく POST のサブリソースを呼び出す
 *
 * @param credential 本人確認用の認証レスポンス
 */
export async function deletePasskey(
  accountId: string,
  passkeyNo: number,
  credential: string
): Promise<void> {
  const response = await fetchWithAuth(
    `/api/v1/accounts/${seg(accountId)}/passkeys/${seg(passkeyNo)}/deletion`,
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ credential }),
    }
  );
  if (!response.ok) {
    throw new ApiError(
      await readErrorMessage(response, "パスキーの削除に失敗しました"),
      response.status
    );
  }
}

/** リカバリーコードの状態 */
export interface RecoveryCodeStatus {
  /** 未使用のリカバリーコードの件数 */
  remainingCount: number;
  /** 1回に発行するリカバリーコードの個数 */
  issueCount: number;
}

/**
 * 未使用のリカバリーコードの件数を取得する（コード自体は再表示できない）
 */
export async function getRecoveryCodeStatus(accountId: string): Promise<RecoveryCodeStatus> {
  const response = await fetchWithAuth(`/api/v1/accounts/${seg(accountId)}/recovery-codes`);
  if (!response.ok) {
    throw new ApiError(
      await readErrorMessage(response, "リカバリーコードの状態の取得に失敗しました"),
      response.status
    );
  }
  return readJson<RecoveryCodeStatus>(response);
}

/**
 * リカバリーコードを再発行する（未使用のコードはすべて無効になる）
 *
 * 復旧手段を第三者に握られないよう、パスキーによる本人確認が必要
 *
 * @param credential 本人確認用の認証レスポンス
 * @returns 発行したリカバリーコード（この応答でのみ受け取れる）
 */
export async function regenerateRecoveryCodes(
  accountId: string,
  credential: string
): Promise<string[]> {
  const response = await fetchWithAuth(`/api/v1/accounts/${seg(accountId)}/recovery-codes`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ credential }),
  });
  if (!response.ok) {
    throw new ApiError(
      await readErrorMessage(response, "リカバリーコードの再発行に失敗しました"),
      response.status
    );
  }
  const data = await readJson<{ recoveryCodes: string[] }>(response);
  return data.recoveryCodes;
}

/**
 * 都道府県一覧を取得する
 */
export async function getPrefectures(): Promise<PrefectureGroup[]> {
  // 認証済み画面（アカウント設定）からも呼ばれる。将来の保護 API 化に備え認証付き fetch を通す
  const response = await fetchWithAuth(`/api/v1/prefectures`);
  if (!response.ok) {
    throw new Error(await readErrorMessage(response, "都道府県一覧の取得に失敗しました"));
  }
  return readJson<PrefectureGroup[]>(response);
}

/**
 * アカウント新規登録オプション（最初のパスキーを作成するためのチャレンジ等）を発行する
 *
 * 未ログインのユーザーが行う登録のため、意図的に生 fetch を使う（認証不要）。
 * アカウントIDが既に使われている場合は 409 の {@link ApiError} を投げる
 *
 * @param accountId 登録するアカウントID（パスキーマネージャーでの表示に使う）
 * @param accountName 登録するアカウント名（パスキーマネージャーでの表示に使う）
 */
export async function getSignupOptions(
  accountId: string,
  accountName: string
): Promise<PasskeyRegistrationOptionsJSON> {
  let response: Response;
  try {
    response = await fetch(`${API_BASE_URL}/api/v1/accounts/signup-options`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ accountId, accountName }),
    });
  } catch {
    throw new Error("サーバーに接続できませんでした。時間をおいて再度お試しください");
  }
  if (!response.ok) {
    throw new ApiError(
      await readErrorMessage(response, "アカウントの登録を開始できませんでした"),
      response.status
    );
  }
  return readJson<PasskeyRegistrationOptionsJSON>(response);
}

/**
 * アカウントを新規登録する（最初のパスキーも同時に登録する）
 *
 * 発行されたリカバリーコードはこの応答でのみ受け取れる
 */
export async function registerAccount(
  data: AccountRegistData
): Promise<AccountRegistResult> {
  // 未ログインのユーザーが行う登録のため、意図的に生 fetch を使う（認証不要）
  let response: Response;
  try {
    response = await fetch(`${API_BASE_URL}/api/v1/accounts`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(data),
    });
  } catch {
    throw new Error("サーバーに接続できませんでした。時間をおいて再度お試しください");
  }
  if (!response.ok) {
    throw new ApiError(
      await readErrorMessage(response, "アカウントの登録に失敗しました"),
      response.status
    );
  }
  return readJson<AccountRegistResult>(response);
}

/** アカウント一覧アイテム */
export interface AccountListItem {
  accountId: string;
  accountName: string;
}

/** アカウント登録リクエスト */
export interface AccountRegistData {
  accountId: string;
  accountName: string;
  birthdate: string | null;
  sexKbn: string;
  birthplacePrefectureKbnCode: string;
  residentPrefectureKbnCode: string;
  freeMemo: string;
  /** 最初のパスキーの登録レスポンス（`PublicKeyCredential#toJSON()` の形式の JSON 文字列） */
  credential: string;
  /** 最初のパスキーの名前 */
  passkeyName: string;
}

/** アカウント登録結果 */
export interface AccountRegistResult {
  httpStatus: number;
  isSuccess: boolean;
  message: string;
  /** 発行したリカバリーコード（4文字ごとにハイフンで区切った表示用の形。再表示はできない） */
  recoveryCodes: string[];
}

/** アカウント詳細情報 */
export interface AccountDetail {
  accountId: string;
  accountName: string;
  birthdate: string | null;
  sexKbn: string;
  birthplacePrefectureKbnCode: string;
  residentPrefectureKbnCode: string;
  freeMemo: string;
}

/** アカウント更新リクエスト */
export interface AccountUpdateData {
  accountId: string;
  accountName: string;
  birthdate: string | null;
  sexKbn: string;
  birthplacePrefectureKbnCode: string;
  residentPrefectureKbnCode: string;
  freeMemo: string;
}

/** アカウント更新結果 */
export interface AccountUpdateResult {
  httpStatus: number;
  isDuplicateAccountId: boolean;
  isAccountIdChanged: boolean;
  message: string;
}

/** 都道府県グループ */
export interface PrefectureGroup {
  groupName: string;
  prefectures: Prefecture[];
}

/** 都道府県 */
export interface Prefecture {
  kbnCode: string;
  kbnJapaneseName: string;
}

/** 写真タグアイテム */
export interface PhotoTagItem {
  accountNo: number;
  photoNo: number;
  tagNo: number;
  tagJapaneseName: string;
  tagEnglishName: string;
}

/** 写真詳細レスポンス */
export interface PhotoDetailResponse {
  accountNo: number;
  photoNo: number;
  isFavorite: boolean;
  photoAt: string | null;
  locationNo: number | null;
  address: string | null;
  latitude: number | null;
  longitude: number | null;
  displayName: string | null;
  /** 位置情報公開フラグ（非公開かつ閲覧者が本人でない場合、上記の位置情報系フィールドは null で返る） */
  isLocationPublic: boolean | null;
  imageFilePath: string;
  photoJapaneseTitle: string | null;
  photoEnglishTitle: string | null;
  caption: string | null;
  directionKbn: string | null;
  focalLength: number | null;
  fValue: number | null;
  shutterSpeed: number | null;
  iso: number | null;
  photoTagList: PhotoTagItem[];
  /** 管理者により非公開にされているか（非公開の写真は所有者本人にのみ返るため、true になるのは本人の閲覧時のみ） */
  isHiddenByAdmin?: boolean;
}

/** 写真の削除・更新に伴い公開から下書きに戻したポートフォリオ */
export interface RevertedPortfolioItem {
  portfolioNo: number;
  theme: string;
}

/** 写真編集結果レスポンス */
export interface PhotoEditResult {
  httpStatus: number;
  isSuccess: boolean;
  message: string;
  photoNo: number;
  imageFilePath: string;
  /**
   * 写真削除・写真更新時のみ設定。写真の削除、または写真の更新（撮影場所の削除・位置情報の非公開化により
   * 地図に表示できる写真がなくなった地図型）に伴い公開から下書きに戻したポートフォリオの一覧
   */
  revertedPortfolioList?: RevertedPortfolioItem[];
}

/** 写真新規一括登録結果レスポンス */
export interface PhotoBulkEditResult {
  httpStatus: number;
  isSuccess: boolean;
  message: string;
  registeredCount: number;
}

/** お気に入り操作結果レスポンス */
export interface PhotoFavoriteResult {
  httpStatus: number;
  isSuccess: boolean;
  message: string;
}

/** 写真一覧アイテム */
export interface PhotoListItem {
  accountNo: number;
  photoNo: number;
  isFavorite: boolean;
  imageFilePath: string;
  caption: string;
  directionKbn: string;
  /** 管理者により非公開にされているか（非公開の写真は所有者本人の一覧にのみ含まれる） */
  isHiddenByAdmin?: boolean;
}

/** 写真一覧レスポンス */
export interface PhotoListResponse {
  isLast: boolean;
  photoList: PhotoListItem[];
}

/** 写真登録上限チェックレスポンス */
export interface PhotoUpperLimitResponse {
  isReachedUpperLimit: boolean;
  /** 残り登録可能枚数（上限が存在しない権限区分の場合はnull） */
  remainingCount: number | null;
}

/** ロケーション */
export interface LocationItem {
  locationNo: number;
  /** 管理名（既存マスタからの選択UIで表示する名称） */
  managementName: string;
  /** 表示名（写真詳細での表示に使用） */
  displayName: string;
  address: string;
  latitude: number;
  longitude: number;
}

/** ロケーション一覧取得レスポンス */
export interface LocationListResponse {
  locations: LocationItem[];
}

/** 写真一覧取得パラメータ */
export interface PhotoListParams {
  directionKbn?: string;
  isFavorite?: string;
  tagList?: string;
  sortBy?: string;
  pageNo?: number;
  /**
   * 絞り込みパネルからの明示的な検索実行かどうか（バックエンドの分析ログ記録の判定に使用）。
   * ログイン直後の初期表示・写真詳細ページからの戻り・「もっと見る」では指定しない
   */
  searchExecuted?: boolean;
  /**
   * 遷移元URL（{@code document.referrer}）。バックエンドの分析ログ記録に使用する。
   * HTTPリクエストのRefererヘッダーは同一ページからのAPI呼び出しのため自ページURLになってしまい、
   * 外部サイトからの本来の流入元を表せないため、クライアントが明示的に送信する。
   * 長さは送信時に {@link REFERER_MAX_LENGTH} まで切り詰める（{@link toRefererParam}）
   */
  referer?: string;
  /**
   * 「別アカウントのギャラリーを見た」事実を記録する対象かどうか（バックエンドの分析ログ記録の判定に使用）。
   * 写真一覧ページを新たに開いた際、かつ同一ブラウザセッション内でそのギャラリーの記録が未実施の場合に
   * 指定する。写真詳細ページからの戻り等の再取得では指定しない。閲覧対象が自分自身のギャラリーの場合は
   * バックエンド側で除外される
   */
  logInitialView?: boolean;
}

/**
 * 写真一覧を取得する
 */
export async function getPhotoList(
  photoAccountId: string,
  params: PhotoListParams = {},
  signal?: AbortSignal
): Promise<PhotoListResponse> {
  const searchParams = new URLSearchParams();
  if (params.directionKbn) searchParams.set("directionKbn", params.directionKbn);
  if (params.isFavorite) searchParams.set("isFavorite", params.isFavorite);
  if (params.tagList) searchParams.set("tagList", params.tagList);
  if (params.sortBy) searchParams.set("sortBy", params.sortBy);
  if (params.pageNo !== undefined) searchParams.set("pageNo", String(params.pageNo));
  if (params.searchExecuted) searchParams.set("searchExecuted", "true");
  const referer = toRefererParam(params.referer);
  if (referer) searchParams.set("referer", referer);
  if (params.logInitialView) searchParams.set("logInitialView", "true");

  const query = searchParams.toString();
  const url = `/api/v1/accounts/${seg(photoAccountId)}/photos${query ? `?${query}` : ""}`;
  const response = await fetchWithAuth(url, { signal });
  if (!response.ok) {
    throw new Error(await readErrorMessage(response, "写真一覧の取得に失敗しました"));
  }
  return readJson<PhotoListResponse>(response);
}

/**
 * 写真登録上限チェック
 */
export async function getPhotoUpperLimit(
  photoAccountId: string
): Promise<PhotoUpperLimitResponse> {
  const url = `/api/v1/accounts/${seg(photoAccountId)}/photos/upper-limit`;
  const response = await fetchWithAuth(url);
  if (!response.ok) {
    throw new Error(await readErrorMessage(response, "写真登録上限の取得に失敗しました"));
  }
  return readJson<PhotoUpperLimitResponse>(response);
}

/**
 * 本人が登録済みのロケーション一覧を取得する
 */
export async function getLocationList(accountId: string): Promise<LocationListResponse> {
  const url = `/api/v1/accounts/${seg(accountId)}/locations`;
  const response = await fetchWithAuth(url);
  if (!response.ok) {
    throw new Error(await readErrorMessage(response, "ロケーション一覧の取得に失敗しました"));
  }
  return readJson<LocationListResponse>(response);
}

/**
 * 写真詳細を取得する
 *
 * @param referer 遷移元URL（{@code document.referrer}）。バックエンドの閲覧ログ記録に使用する
 */
export async function getPhotoDetail(
  photoAccountId: string,
  photoNo: number,
  referer?: string,
  signal?: AbortSignal
): Promise<PhotoDetailResponse> {
  // バックエンドは写真の所有者を photoAccountId（パス）で解決する。
  // お気に入り判定に使うアカウント番号はセッション（JWT）から取得されるため、
  // クライアントからアカウント番号を渡す必要はない
  const searchParams = new URLSearchParams();
  const refererParam = toRefererParam(referer);
  if (refererParam) searchParams.set("referer", refererParam);
  const query = searchParams.toString();
  const url = `/api/v1/accounts/${seg(photoAccountId)}/photos/${seg(photoNo)}${query ? `?${query}` : ""}`;
  const response = await fetchWithAuth(url, { signal });
  if (!response.ok) {
    throw new Error(await readErrorMessage(response, "写真詳細の取得に失敗しました"));
  }
  return readJson<PhotoDetailResponse>(response);
}

/**
 * 写真を削除する
 */
export async function deletePhoto(
  photoAccountId: string,
  data: { photoNo: number; imageFilePath: string }
): Promise<PhotoEditResult> {
  const response = await fetchWithAuth(
    `/api/v1/accounts/${seg(photoAccountId)}/photos`,
    {
      method: "DELETE",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(data),
    }
  );
  if (!response.ok) {
    throw new Error(await readErrorMessage(response, "写真の削除に失敗しました"));
  }
  return readJson<PhotoEditResult>(response);
}

/**
 * お気に入りを登録する
 */
export async function addFavorite(
  favoritePhotoAccountNo: number,
  favoritePhotoNo: number
): Promise<PhotoFavoriteResult> {
  const response = await fetchWithAuth("/api/v1/photos/favorites", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ favoritePhotoAccountNo, favoritePhotoNo }),
  });
  if (!response.ok) {
    throw new Error(await readErrorMessage(response, "お気に入りの登録に失敗しました"));
  }
  return readJson<PhotoFavoriteResult>(response);
}

/**
 * お気に入りを解除する
 */
export async function deleteFavorite(
  favoritePhotoAccountNo: number,
  favoritePhotoNo: number
): Promise<PhotoFavoriteResult> {
  const response = await fetchWithAuth("/api/v1/photos/favorites", {
    method: "DELETE",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ favoritePhotoAccountNo, favoritePhotoNo }),
  });
  if (!response.ok) {
    throw new Error(await readErrorMessage(response, "お気に入りの解除に失敗しました"));
  }
  return readJson<PhotoFavoriteResult>(response);
}

/**
 * 写真を更新する（画像ファイル自体の差し替え・追加はできない）
 */
export async function savePhoto(
  photoAccountId: string,
  formData: FormData
): Promise<PhotoEditResult> {
  const response = await fetchWithAuth(
    `/api/v1/accounts/${seg(photoAccountId)}/photos`,
    {
      method: "PUT",
      body: formData,
    }
  );
  if (!response.ok) {
    throw new Error(await readErrorMessage(response, "写真の保存に失敗しました"));
  }
  return readJson<PhotoEditResult>(response);
}

/**
 * 複数枚の写真を新規一括登録する（共通のタイトル〜タグを設定する）
 */
export async function registPhotos(
  photoAccountId: string,
  formData: FormData
): Promise<PhotoBulkEditResult> {
  const response = await fetchWithAuth(
    `/api/v1/accounts/${seg(photoAccountId)}/photos`,
    {
      method: "POST",
      body: formData,
    }
  );
  if (!response.ok) {
    throw new Error(await readErrorMessage(response, "写真の登録に失敗しました"));
  }
  return readJson<PhotoBulkEditResult>(response);
}

/** 管理者用アカウント一覧アイテム */
export interface AdminAccountListItem {
  accountNo: number;
  accountId: string;
  accountName: string;
  authorityKbn: string;
  isDeleted: boolean;
  lastLoginDatetime: string | null;
  loginFailureCount: number;
}

/** 管理者用アカウントロック操作結果 */
export interface AdminAccountLockResult {
  httpStatus: number;
  isSuccess: boolean;
  message: string;
}

/** 管理者用アカウント一覧レスポンス（バックエンドはページング済みの結果を返す） */
export interface AdminAccountListGetResponse {
  isLast: boolean;
  accountList: AdminAccountListItem[];
}

/**
 * 管理者用アカウント一覧を1ページ分取得する
 */
export async function getAdminAccountList(pageNo: number = 1): Promise<AdminAccountListGetResponse> {
  const response = await fetchWithAuth(`/api/v1/admin/accounts?pageNo=${pageNo}`);
  if (!response.ok) {
    throw new Error(await readErrorMessage(response, "アカウント一覧の取得に失敗しました"));
  }
  return readJson<AdminAccountListGetResponse>(response);
}

/**
 * 管理者用アカウントロック解除
 */
export async function unlockAccount(
  accountNo: number
): Promise<AdminAccountLockResult> {
  const response = await fetchWithAuth(
    `/api/v1/admin/accounts/${seg(accountNo)}/unlock`,
    { method: "PUT" }
  );
  if (!response.ok) {
    throw new Error(await readErrorMessage(response, "アカウントのロック解除に失敗しました"));
  }
  return readJson<AdminAccountLockResult>(response);
}

/**
 * 管理者用アカウント強制ロック
 */
export async function lockAccount(
  accountNo: number
): Promise<AdminAccountLockResult> {
  const response = await fetchWithAuth(
    `/api/v1/admin/accounts/${seg(accountNo)}/lock`,
    { method: "PUT" }
  );
  if (!response.ok) {
    throw new Error(await readErrorMessage(response, "アカウントのロックに失敗しました"));
  }
  return readJson<AdminAccountLockResult>(response);
}

/** 管理者用アカウント権限変更結果 */
export interface AdminAccountAuthorityUpdateResult {
  httpStatus: number;
  isSuccess: boolean;
  message: string;
}

/**
 * 管理者用アカウント権限変更
 */
export async function updateAccountAuthority(
  accountNo: number,
  authorityKbn: string
): Promise<AdminAccountAuthorityUpdateResult> {
  const response = await fetchWithAuth(
    `/api/v1/admin/accounts/${seg(accountNo)}/authority`,
    {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ authorityKbn }),
    }
  );
  if (!response.ok) {
    throw new Error(await readErrorMessage(response, "権限の変更に失敗しました"));
  }
  return readJson<AdminAccountAuthorityUpdateResult>(response);
}

/** 管理者用写真一覧アイテム */
export interface AdminPhotoListItem {
  accountNo: number;
  accountId: string;
  accountName: string;
  photoNo: number;
  photoJapaneseTitle: string;
  /** 署名付きURL */
  imageFilePath: string;
  isHiddenByAdmin: boolean;
  createdAt: string;
}

/** 管理者用写真一覧レスポンス */
export interface AdminPhotoListGetResponse {
  isLast: boolean;
  photoList: AdminPhotoListItem[];
}

/** 管理者用写真一覧の絞り込み条件 */
export interface AdminPhotoListParams {
  /** 写真所有者のアカウントID（未指定の場合は全アカウント） */
  accountId?: string;
  /** 管理者非公開フラグ（未指定の場合は公開・非公開の両方） */
  isHiddenByAdmin?: boolean;
  pageNo?: number;
}

/** 管理者による写真の公開状態変更結果 */
export interface AdminPhotoVisibilityUpdateResult {
  httpStatus: number;
  isSuccess: boolean;
  message: string;
}

/**
 * 管理者用写真一覧取得（管理者により非公開にされた写真を含む、全アカウントの写真を登録日時の新しい順に取得する）
 */
export async function getAdminPhotoList(
  params: AdminPhotoListParams = {}
): Promise<AdminPhotoListGetResponse> {
  const searchParams = new URLSearchParams();
  if (params.accountId) searchParams.set("accountId", params.accountId);
  if (params.isHiddenByAdmin !== undefined) {
    searchParams.set("isHiddenByAdmin", String(params.isHiddenByAdmin));
  }
  searchParams.set("pageNo", String(params.pageNo ?? 1));
  const response = await fetchWithAuth(`/api/v1/admin/photos?${searchParams.toString()}`);
  if (!response.ok) {
    throw new Error(await readErrorMessage(response, "写真一覧の取得に失敗しました"));
  }
  return readJson<AdminPhotoListGetResponse>(response);
}

/**
 * 管理者による写真の公開状態変更（非公開・非公開解除）
 */
export async function updateAdminPhotoVisibility(
  accountNo: number,
  photoNo: number,
  isHiddenByAdmin: boolean,
  reason: string
): Promise<AdminPhotoVisibilityUpdateResult> {
  const response = await fetchWithAuth(
    `/api/v1/admin/photos/${seg(accountNo)}/${seg(photoNo)}/visibility`,
    {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ isHiddenByAdmin, reason }),
    }
  );
  if (!response.ok) {
    throw new Error(
      await readErrorMessage(
        response,
        isHiddenByAdmin ? "写真の非公開に失敗しました" : "写真の非公開解除に失敗しました"
      )
    );
  }
  return readJson<AdminPhotoVisibilityUpdateResult>(response);
}

/** 管理者用アクセス解析の集計対象（写真詳細・ポートフォリオ公開ページ） */
export type ViewStatisticsTarget = "photos" | "portfolios";

/** 閲覧対象（写真・ポートフォリオ）ごとの閲覧数 */
export interface ItemViewCount {
  accountNo: number;
  accountId: string;
  accountName: string;
  /** 写真番号・ポートフォリオ番号 */
  itemNo: number;
  /** 写真タイトル日本語名・ポートフォリオのテーマ */
  itemTitle: string;
  viewCount: number;
}

/** 所有者アカウントごとの閲覧数 */
export interface AccountViewCount {
  accountNo: number;
  accountId: string;
  accountName: string;
  viewCount: number;
}

/** 閲覧者の国ごとの閲覧数 */
export interface CountryViewCount {
  /** ISO 3166-1 alpha-2コード（解決できなかった場合は空文字） */
  country: string;
  viewCount: number;
}

/** 管理者用アクセス解析レスポンス */
export interface ViewStatisticsGetResponse {
  /** 閲覧対象ごとの閲覧数（閲覧数の多い順。上位100件まで） */
  itemRanking: ItemViewCount[];
  /** 所有者アカウントごとの閲覧数（閲覧数の多い順。上位100件まで） */
  accountRanking: AccountViewCount[];
  /** accountRankingと同じ順のアカウントごとの、閲覧数の多い閲覧対象5件までの内訳 */
  accountItemBreakdown: ItemViewCount[];
  /** 閲覧者の国ごとの閲覧数（閲覧数の多い順。全件） */
  countryRanking: CountryViewCount[];
}

/**
 * 管理者用アクセス解析取得（期間内の写真詳細・ポートフォリオ公開ページの閲覧数の集計）
 *
 * @param target 集計対象
 * @param fromDate 集計期間の開始日（YYYY-MM-DD。日本時間。この日を含む）
 * @param toDate 集計期間の終了日（YYYY-MM-DD。日本時間。この日を含む）
 */
export async function getAdminViewStatistics(
  target: ViewStatisticsTarget,
  fromDate: string,
  toDate: string
): Promise<ViewStatisticsGetResponse> {
  const searchParams = new URLSearchParams({ fromDate, toDate });
  const response = await fetchWithAuth(
    `/api/v1/admin/view-statistics/${seg(target)}?${searchParams.toString()}`
  );
  if (!response.ok) {
    throw new Error(await readErrorMessage(response, "アクセス解析の取得に失敗しました"));
  }
  return readJson<ViewStatisticsGetResponse>(response);
}

/** お問い合わせステータス区分 */
export type InquiryStatusKbn = "unreplied" | "replied" | "withdrawn";

/** お問い合わせ登録結果 */
export interface InquiryRegistResult {
  httpStatus: number;
  isSuccess: boolean;
  message: string;
  inquiryNo: number;
}

/**
 * お問い合わせを新規登録する
 */
export async function registerInquiry(data: {
  subject: string;
  body: string;
}): Promise<InquiryRegistResult> {
  const response = await fetchWithAuth("/api/v1/inquiries", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(data),
  });
  if (!response.ok) {
    throw new Error(await readErrorMessage(response, "お問い合わせの登録に失敗しました"));
  }
  return readJson<InquiryRegistResult>(response);
}

/** 自分のお問い合わせ一覧アイテム */
export interface InquiryListItem {
  inquiryNo: number;
  subject: string;
  statusKbn: InquiryStatusKbn;
  isReadByUser: boolean;
  createdAt: string;
}

/** 自分のお問い合わせ一覧レスポンス（バックエンドはページング済みの結果を返す） */
export interface InquiryListGetResponse {
  isLast: boolean;
  inquiryList: InquiryListItem[];
}

/**
 * 自分のお問い合わせ一覧を1ページ分取得する
 */
export async function getInquiryList(pageNo: number = 1): Promise<InquiryListGetResponse> {
  const response = await fetchWithAuth(`/api/v1/inquiries?pageNo=${pageNo}`);
  if (!response.ok) {
    throw new Error(await readErrorMessage(response, "お問い合わせ一覧の取得に失敗しました"));
  }
  return readJson<InquiryListGetResponse>(response);
}

/** お問い合わせ返信アイテム */
export interface InquiryReplyItem {
  replyNo: number;
  body: string;
  createdAt: string;
}

/** 自分のお問い合わせ詳細 */
export interface InquiryDetail {
  inquiryNo: number;
  subject: string;
  body: string;
  statusKbn: InquiryStatusKbn;
  createdAt: string;
  replyList: InquiryReplyItem[];
}

/**
 * 自分のお問い合わせ詳細を取得する（副作用なし。既読化は markInquiryAsRead を別途呼ぶ）
 */
export async function getInquiryDetail(inquiryNo: number): Promise<InquiryDetail> {
  const response = await fetchWithAuth(`/api/v1/inquiries/${seg(inquiryNo)}`);
  if (!response.ok) {
    throw new Error(await readErrorMessage(response, "お問い合わせ詳細の取得に失敗しました"));
  }
  return readJson<InquiryDetail>(response);
}

/** お問い合わせ既読化結果 */
export interface InquiryReadResult {
  httpStatus: number;
  isSuccess: boolean;
  message: string;
}

/**
 * 自分のお問い合わせを既読にする（既に既読の場合はバックエンド側で何もしない）
 */
export async function markInquiryAsRead(inquiryNo: number): Promise<InquiryReadResult> {
  const response = await fetchWithAuth(`/api/v1/inquiries/${seg(inquiryNo)}/read`, {
    method: "POST",
  });
  if (!response.ok) {
    throw new Error(await readErrorMessage(response, "お問い合わせの既読化に失敗しました"));
  }
  return readJson<InquiryReadResult>(response);
}

/** お問い合わせ取り下げ結果 */
export interface InquiryWithdrawalResult {
  httpStatus: number;
  isSuccess: boolean;
  message: string;
}

/**
 * 自分のお問い合わせを取り下げる
 */
export async function withdrawInquiry(inquiryNo: number): Promise<InquiryWithdrawalResult> {
  const response = await fetchWithAuth(`/api/v1/inquiries/${seg(inquiryNo)}/withdrawal`, {
    method: "POST",
  });
  if (!response.ok) {
    throw new Error(await readErrorMessage(response, "お問い合わせの取り下げに失敗しました"));
  }
  return readJson<InquiryWithdrawalResult>(response);
}

/** 管理者用お問い合わせ一覧アイテム */
export interface AdminInquiryListItem {
  inquiryId: number;
  accountId: string;
  accountName: string;
  subject: string;
  statusKbn: InquiryStatusKbn;
  createdAt: string;
}

/** 管理者用お問い合わせ一覧レスポンス（バックエンドはページング済みの結果を返す） */
export interface AdminInquiryListGetResponse {
  isLast: boolean;
  inquiryList: AdminInquiryListItem[];
}

/**
 * 管理者用お問い合わせ一覧を1ページ分取得する
 *
 * @param statusKbn ステータス区分による絞り込み（省略時は全件）
 */
export async function getAdminInquiryList(
  pageNo: number = 1,
  statusKbn?: InquiryStatusKbn
): Promise<AdminInquiryListGetResponse> {
  const searchParams = new URLSearchParams();
  searchParams.set("pageNo", String(pageNo));
  if (statusKbn) searchParams.set("statusKbn", statusKbn);
  const response = await fetchWithAuth(`/api/v1/admin/inquiries?${searchParams.toString()}`);
  if (!response.ok) {
    throw new Error(await readErrorMessage(response, "お問い合わせ一覧の取得に失敗しました"));
  }
  return readJson<AdminInquiryListGetResponse>(response);
}

/** 管理者用お問い合わせ詳細 */
export interface AdminInquiryDetail {
  inquiryId: number;
  accountId: string;
  accountName: string;
  subject: string;
  body: string;
  statusKbn: InquiryStatusKbn;
  createdAt: string;
  replyList: InquiryReplyItem[];
}

/**
 * 管理者用お問い合わせ詳細を取得する
 */
export async function getAdminInquiryDetail(inquiryId: number): Promise<AdminInquiryDetail> {
  const response = await fetchWithAuth(`/api/v1/admin/inquiries/${seg(inquiryId)}`);
  if (!response.ok) {
    throw new Error(await readErrorMessage(response, "お問い合わせ詳細の取得に失敗しました"));
  }
  return readJson<AdminInquiryDetail>(response);
}

/** お問い合わせ返信登録結果 */
export interface InquiryReplyResult {
  httpStatus: number;
  isSuccess: boolean;
  message: string;
  replyNo: number;
}

/**
 * お問い合わせに返信する
 */
export async function replyToInquiry(
  inquiryId: number,
  body: string
): Promise<InquiryReplyResult> {
  const response = await fetchWithAuth(`/api/v1/admin/inquiries/${seg(inquiryId)}/replies`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ body }),
  });
  if (!response.ok) {
    throw new Error(await readErrorMessage(response, "返信の登録に失敗しました"));
  }
  return readJson<InquiryReplyResult>(response);
}

/** ポートフォリオのテンプレート区分 */
export type PortfolioTemplateKbn = "feature" | "grid" | "frame" | "album" | "map";

/** ポートフォリオの公開状態区分 */
export type PortfolioStatusKbn = "draft" | "published";

/** ポートフォリオ一覧アイテム */
export interface PortfolioListItem {
  portfolioNo: number;
  theme: string;
  templateKbn: PortfolioTemplateKbn;
  statusKbn: PortfolioStatusKbn;
  photoCount: number;
  createdAt: string;
  updatedAt: string;
}

/** ポートフォリオ詳細の写真 */
export interface PortfolioPhotoItem {
  photoNo: number;
  displayOrder: number;
  photoSettings: Record<string, unknown>;
  photoJapaneseTitle: string;
  imageFilePath: string;
  directionKbn: string;
  /** 管理者により非公開にされているか（trueの写真は公開ページに表示されず、外さないと保存できない） */
  isHiddenByAdmin?: boolean;
  /** 撮影場所（緯度・経度）が登録されているか（falseの写真は地図型の地図に表示されない） */
  hasLocation?: boolean;
  /** 位置情報を公開しているか（falseの写真は地図型の地図に表示されない） */
  isLocationPublic?: boolean;
}

/** ポートフォリオ詳細のタグ */
export interface PortfolioTagItem {
  tagNo: number;
  tagJapaneseName: string;
  tagEnglishName: string;
}

/** ポートフォリオ詳細 */
export interface PortfolioDetail {
  portfolioNo: number;
  theme: string;
  description: string;
  templateKbn: PortfolioTemplateKbn;
  templateSettings: Record<string, unknown>;
  statusKbn: PortfolioStatusKbn;
  createdAt: string;
  updatedAt: string;
  photoList: PortfolioPhotoItem[];
  tagList: PortfolioTagItem[];
}

/** ポートフォリオ登録・更新リクエスト（写真一覧の並び順が表示順になる） */
export interface PortfolioSaveData {
  theme: string;
  description: string;
  templateKbn: PortfolioTemplateKbn;
  templateSettings: Record<string, unknown>;
  photoList: { photoNo: number; photoSettings: Record<string, unknown> }[];
  tagList: { tagJapaneseName: string; tagEnglishName: string }[];
}

/** ポートフォリオ編集結果 */
export interface PortfolioEditResult {
  httpStatus: number;
  isSuccess: boolean;
  message: string;
  portfolioNo: number;
}

/** ポートフォリオのテンプレート一覧 */
export interface PortfolioTemplateList {
  templateList: { templateKbn: PortfolioTemplateKbn; displayName: string }[];
  gridRowPatternList: { pattern: string; displayName: string; photoCount: number }[];
}

/**
 * 本人のポートフォリオ一覧（下書きを含む）を、表示順に1ページ分（20件）取得する
 *
 * @param accountId アカウントID
 * @param filter 絞り込み条件
 * @param pageNo ページ番号（1始まり）
 */
export async function getPortfolioList(
  accountId: string,
  filter: PortfolioListFilter = {},
  pageNo = 1
): Promise<{ portfolioList: PortfolioListItem[]; isLast: boolean }> {
  const response = await fetchWithAuth(
    `/api/v1/accounts/${seg(accountId)}/portfolios${toQueryString({ ...filter, pageNo })}`
  );
  if (!response.ok) {
    throw new ApiError(
      await readErrorMessage(response, "ポートフォリオ一覧の取得に失敗しました"),
      response.status
    );
  }
  return readJson<{ portfolioList: PortfolioListItem[]; isLast: boolean }>(response);
}

/** ポートフォリオ一覧の絞り込み条件（未入力の条件は送らない） */
export interface PortfolioListFilter {
  /** 検索語（テーマ・タグ名（日本語・英語）のいずれかに部分一致） */
  keyword?: string;
}

/**
 * 絞り込み条件をクエリ文字列に変換する（前後の空白を除いて空になる条件は送らない）
 *
 * @param params 条件
 * @returns 先頭に `?` を付けたクエリ文字列。条件がない場合は空文字
 */
function toQueryString(params: object): string {
  const query = new URLSearchParams();
  Object.entries(params as Record<string, string | number | undefined>).forEach(([key, value]) => {
    if (value === undefined) return;
    const text = String(value).trim();
    if (text !== "") query.set(key, text);
  });
  const qs = query.toString();
  return qs ? `?${qs}` : "";
}

/**
 * 本人のポートフォリオの作成数（下書きを含む）が、権限ごとの上限に達しているかを取得する
 */
export async function getPortfolioUpperLimit(
  accountId: string
): Promise<{ isReachedUpperLimit: boolean }> {
  const response = await fetchWithAuth(
    `/api/v1/accounts/${seg(accountId)}/portfolios/upper-limit`
  );
  if (!response.ok) {
    throw new ApiError(
      await readErrorMessage(response, "ポートフォリオの作成上限の取得に失敗しました"),
      response.status
    );
  }
  return readJson<{ isReachedUpperLimit: boolean }>(response);
}

/** ポートフォリオに設定する写真の検索条件（いずれも部分一致。未入力の条件は送らない） */
export interface PortfolioPhotoSearchFilter {
  /** 検索語（写真のタイトル・撮影場所の名前・撮影場所の住所・タグ名のいずれかに部分一致） */
  keyword?: string;
}

/** ポートフォリオに設定する写真の検索結果の写真 */
export interface PortfolioPhotoCandidate {
  photoNo: number;
  photoJapaneseTitle: string;
  /** 画像の署名付きURL */
  imageFilePath: string;
  /** 向き区分（vertical / horizontal / square / none） */
  directionKbn: string;
  /** 撮影場所（緯度・経度）が登録されているか（falseの写真は地図型の地図に表示されない） */
  hasLocation?: boolean;
  /** 位置情報を公開しているか（falseの写真は地図型の地図に表示されない） */
  isLocationPublic?: boolean;
}

/**
 * ポートフォリオに設定する写真を、本人の写真からタイトル・撮影場所の名前・撮影場所の住所・タグ名のいずれかに検索語が部分一致するもので検索する（写真番号の降順）
 */
export async function searchPortfolioPhotos(
  accountId: string,
  filter: PortfolioPhotoSearchFilter,
  pageNo: number
): Promise<{ photoList: PortfolioPhotoCandidate[]; isLast: boolean }> {
  const response = await fetchWithAuth(
    `/api/v1/accounts/${seg(accountId)}/portfolio-photos${toQueryString({ ...filter, pageNo })}`
  );
  if (!response.ok) {
    throw new ApiError(
      await readErrorMessage(response, "写真の検索に失敗しました"),
      response.status
    );
  }
  return readJson<{ photoList: PortfolioPhotoCandidate[]; isLast: boolean }>(response);
}

/**
 * 本人のポートフォリオ詳細を取得する
 */
export async function getPortfolioDetail(
  accountId: string,
  portfolioNo: number
): Promise<PortfolioDetail> {
  const response = await fetchWithAuth(
    `/api/v1/accounts/${seg(accountId)}/portfolios/${seg(portfolioNo)}`
  );
  if (!response.ok) {
    throw new ApiError(
      await readErrorMessage(response, "ポートフォリオの取得に失敗しました"),
      response.status
    );
  }
  return readJson<PortfolioDetail>(response);
}

/**
 * ポートフォリオを登録（portfolioNo 未指定）または更新する
 */
export async function savePortfolio(
  accountId: string,
  data: PortfolioSaveData,
  portfolioNo?: number
): Promise<PortfolioEditResult> {
  const base = `/api/v1/accounts/${seg(accountId)}/portfolios`;
  const response = await fetchWithAuth(
    portfolioNo === undefined ? base : `${base}/${seg(portfolioNo)}`,
    {
      method: portfolioNo === undefined ? "POST" : "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(data),
    }
  );
  if (!response.ok) {
    throw new ApiError(
      await readErrorMessage(response, "ポートフォリオの保存に失敗しました"),
      response.status
    );
  }
  return readJson<PortfolioEditResult>(response);
}

/**
 * ポートフォリオの公開状態を変更する
 */
export async function updatePortfolioStatus(
  accountId: string,
  portfolioNo: number,
  statusKbn: PortfolioStatusKbn
): Promise<PortfolioEditResult> {
  const response = await fetchWithAuth(
    `/api/v1/accounts/${seg(accountId)}/portfolios/${seg(portfolioNo)}/status`,
    {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ statusKbn }),
    }
  );
  if (!response.ok) {
    throw new ApiError(
      await readErrorMessage(response, "公開状態の変更に失敗しました"),
      response.status
    );
  }
  return readJson<PortfolioEditResult>(response);
}

/**
 * ポートフォリオを、表示順で隣のポートフォリオと入れ替えて1つ上・下へ移動する
 *
 * 一覧はページングして表示するため、入れ替えはサーバーが全件の並びをもとに行う。
 * 先頭を上へ・末尾を下へ移動しようとした場合は何もしない。
 *
 * @param accountId アカウントID
 * @param portfolioNo 移動するポートフォリオ番号
 * @param direction 移動方向
 */
export async function movePortfolioDisplayOrder(
  accountId: string,
  portfolioNo: number,
  direction: "up" | "down"
): Promise<void> {
  const response = await fetchWithAuth(
    `/api/v1/accounts/${seg(accountId)}/portfolios/${seg(portfolioNo)}/display-order`,
    {
      method: "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ direction }),
    }
  );
  if (!response.ok) {
    throw new ApiError(
      await readErrorMessage(response, "並び順の更新に失敗しました"),
      response.status
    );
  }
}

/**
 * ポートフォリオを削除する
 */
export async function deletePortfolio(
  accountId: string,
  portfolioNo: number
): Promise<PortfolioEditResult> {
  const response = await fetchWithAuth(
    `/api/v1/accounts/${seg(accountId)}/portfolios/${seg(portfolioNo)}`,
    { method: "DELETE" }
  );
  if (!response.ok) {
    throw new ApiError(
      await readErrorMessage(response, "ポートフォリオの削除に失敗しました"),
      response.status
    );
  }
  return readJson<PortfolioEditResult>(response);
}

/**
 * 公開ページでのポートフォリオの閲覧を記録する（未ログインでも呼び出せる）
 *
 * ログイン中であればアクセストークンが付与され、バックエンドで閲覧者のアカウント番号も記録される。
 * 下書き・存在しないポートフォリオ、所有者本人の閲覧の場合もバックエンドは記録せずに 204 を返す。
 *
 * @param accountId ポートフォリオ所有者のアカウントID
 * @param portfolioNo ポートフォリオ番号
 * @param referer 遷移元URL（`document.referrer`。2048文字を超える分は切り詰める）
 * @param signal 中断用のシグナル
 * @throws ApiError 記録に失敗した場合
 */
export async function recordPortfolioView(
  accountId: string,
  portfolioNo: number,
  referer?: string,
  signal?: AbortSignal
): Promise<void> {
  const response = await fetchWithAuth(
    `/api/v1/accounts/${seg(accountId)}/portfolios/${seg(portfolioNo)}/views`,
    {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ referer: toRefererParam(referer) }),
      signal,
    }
  );
  if (!response.ok) {
    throw new ApiError(
      await readErrorMessage(response, "ポートフォリオの閲覧の記録に失敗しました"),
      response.status
    );
  }
}

/**
 * ポートフォリオのテンプレート一覧を取得する
 */
export async function getPortfolioTemplateList(): Promise<PortfolioTemplateList> {
  const response = await fetchWithAuth("/api/v1/portfolio-templates");
  if (!response.ok) {
    throw new Error(
      await readErrorMessage(response, "テンプレート一覧の取得に失敗しました")
    );
  }
  return readJson<PortfolioTemplateList>(response);
}

/** 額縁テンプレート */
export interface FrameTemplateItem {
  frameTemplateNo: number;
  templateName: string;
  /** 額縁定義（構造は `@/lib/frame/definition` の `FrameDefinition`。`parseFrameDefinition` で変換して使う） */
  frameDefinition: Record<string, unknown>;
  createdAt: string;
  updatedAt: string;
}

/** 額縁テンプレート登録・更新リクエスト */
export interface FrameTemplateSaveData {
  templateName: string;
  frameDefinition: Record<string, unknown>;
}

/** 額縁テンプレート編集結果 */
export interface FrameTemplateEditResult {
  httpStatus: number;
  isSuccess: boolean;
  message: string;
  frameTemplateNo: number;
}

/**
 * 本人の額縁テンプレート一覧を、額縁テンプレート番号の昇順に取得する
 *
 * @param accountId アカウントID
 */
export async function getFrameTemplateList(
  accountId: string
): Promise<{ frameTemplateList: FrameTemplateItem[] }> {
  const response = await fetchWithAuth(`/api/v1/accounts/${seg(accountId)}/frame-templates`);
  if (!response.ok) {
    throw new ApiError(
      await readErrorMessage(response, "額縁テンプレート一覧の取得に失敗しました"),
      response.status
    );
  }
  return readJson<{ frameTemplateList: FrameTemplateItem[] }>(response);
}

/**
 * 本人の額縁テンプレートを取得する
 *
 * @param accountId アカウントID
 * @param frameTemplateNo 額縁テンプレート番号
 */
export async function getFrameTemplate(
  accountId: string,
  frameTemplateNo: number
): Promise<FrameTemplateItem> {
  const response = await fetchWithAuth(
    `/api/v1/accounts/${seg(accountId)}/frame-templates/${seg(frameTemplateNo)}`
  );
  if (!response.ok) {
    throw new ApiError(
      await readErrorMessage(response, "額縁テンプレートの取得に失敗しました"),
      response.status
    );
  }
  return readJson<FrameTemplateItem>(response);
}

/**
 * 額縁テンプレートを登録（frameTemplateNo 未指定）または更新する
 *
 * @param accountId アカウントID
 * @param data 登録・更新する内容
 * @param frameTemplateNo 更新する額縁テンプレート番号（新規登録の場合は未指定）
 */
export async function saveFrameTemplate(
  accountId: string,
  data: FrameTemplateSaveData,
  frameTemplateNo?: number
): Promise<FrameTemplateEditResult> {
  const base = `/api/v1/accounts/${seg(accountId)}/frame-templates`;
  const response = await fetchWithAuth(
    frameTemplateNo === undefined ? base : `${base}/${seg(frameTemplateNo)}`,
    {
      method: frameTemplateNo === undefined ? "POST" : "PUT",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(data),
    }
  );
  if (!response.ok) {
    throw new ApiError(
      await readErrorMessage(response, "額縁テンプレートの保存に失敗しました"),
      response.status
    );
  }
  return readJson<FrameTemplateEditResult>(response);
}

/**
 * 額縁テンプレートを削除する
 *
 * 選択済みのポートフォリオは額縁定義をコピーして保持しているため、削除しても影響しない。
 *
 * @param accountId アカウントID
 * @param frameTemplateNo 額縁テンプレート番号
 */
export async function deleteFrameTemplate(
  accountId: string,
  frameTemplateNo: number
): Promise<FrameTemplateEditResult> {
  const response = await fetchWithAuth(
    `/api/v1/accounts/${seg(accountId)}/frame-templates/${seg(frameTemplateNo)}`,
    { method: "DELETE" }
  );
  if (!response.ok) {
    throw new ApiError(
      await readErrorMessage(response, "額縁テンプレートの削除に失敗しました"),
      response.status
    );
  }
  return readJson<FrameTemplateEditResult>(response);
}
