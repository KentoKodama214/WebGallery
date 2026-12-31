/**
 * APIクライアント（認証リフレッシュ・エラーメッセージ選別）の単体テスト
 */

import { REFERER_MAX_LENGTH } from "@/lib/validation";

type ClientModule = typeof import("../client");

/** 簡易レスポンスを生成する */
function makeResponse(
  body: unknown,
  init: { status?: number; text?: string } = {}
): Response {
  const status = init.status ?? 200;
  return {
    ok: status >= 200 && status < 300,
    status,
    json: async () => body,
    text: async () =>
      init.text ?? (typeof body === "string" ? body : JSON.stringify(body)),
    headers: new Headers(),
  } as Response;
}

/** 解決を外部から制御できるプロミス */
function deferred<T>() {
  let resolve!: (v: T) => void;
  let reject!: (e: unknown) => void;
  const promise = new Promise<T>((res, rej) => {
    resolve = res;
    reject = rej;
  });
  return { promise, resolve, reject };
}

describe("api/client", () => {
  let client: ClientModule;
  let fetchMock: jest.Mock;

  beforeEach(async () => {
    jest.resetModules();
    fetchMock = jest.fn();
    global.fetch = fetchMock as unknown as typeof fetch;
    client = await import("../client");
  });

  describe("loginWithPasskey / readErrorMessage", () => {
    it("成功時にアクセストークンを保持する", async () => {
      fetchMock.mockResolvedValueOnce(
        makeResponse({ accessToken: "token-1", expiresIn: 3600 })
      );

      const result = await client.loginWithPasskey("{}");

      expect(result.accessToken).toBe("token-1");
      expect(client.getAccessToken()).toBe("token-1");
    });

    it("5xxエラー時はバックエンドの内部メッセージではなく既定文言を投げる", async () => {
      fetchMock.mockResolvedValueOnce(
        makeResponse(
          { message: "NullPointerException at ..." },
          { status: 500 }
        )
      );

      await expect(client.loginWithPasskey("{}")).rejects.toThrow(
        "パスキーによる認証に失敗しました"
      );
    });

    it("4xxエラー時はバックエンドのerrorMessageを採用する", async () => {
      fetchMock.mockResolvedValueOnce(
        makeResponse(
          { errorMessage: "アカウントがロックされています。" },
          { status: 423 }
        )
      );

      await expect(client.loginWithPasskey("{}")).rejects.toThrow(
        "アカウントがロックされています。"
      );
    });
  });

  describe("refresh のシングルフライト", () => {
    it("並行呼び出しでもリフレッシュAPIは1回だけ叩かれる", async () => {
      const d = deferred<Response>();
      fetchMock.mockReturnValueOnce(d.promise);

      const p1 = client.refresh();
      const p2 = client.refresh();

      d.resolve(makeResponse({ accessToken: "token-refreshed" }));
      const [r1, r2] = await Promise.all([p1, p2]);

      expect(r1).toBe(true);
      expect(r2).toBe(true);
      expect(fetchMock).toHaveBeenCalledTimes(1);
      expect(fetchMock.mock.calls[0][0]).toContain("/api/v1/auth/refresh");
    });
  });

  describe("refresh の失敗時のセッション状態", () => {
    it("ネットワーク例外では未ログイン確定にせず、クールダウン経過後に再試行する", async () => {
      const nowSpy = jest.spyOn(Date, "now").mockReturnValue(1_000_000);

      // 1回目: refresh がネットワーク例外 → クールダウン開始
      fetchMock.mockRejectedValueOnce(new Error("network"));
      expect(await client.refresh()).toBe(false);

      // クールダウン中: fetchWithAuth は refresh を再試行しない（本リクエストのみ）
      fetchMock.mockResolvedValueOnce(makeResponse({ ok: true }));
      await client.fetchWithAuth("/api/v1/accounts/me");
      let refreshCalls = fetchMock.mock.calls.filter((c) =>
        String(c[0]).includes("/api/v1/auth/refresh")
      );
      expect(refreshCalls.length).toBe(1);

      // クールダウン（5秒）経過後: 再試行され、回復できる（anonymousに固定されていない）
      nowSpy.mockReturnValue(1_000_000 + 6_000);
      fetchMock.mockResolvedValueOnce(makeResponse({ accessToken: "recovered" }));
      fetchMock.mockResolvedValueOnce(makeResponse({ ok: true }));
      await client.fetchWithAuth("/api/v1/accounts/me");

      refreshCalls = fetchMock.mock.calls.filter((c) =>
        String(c[0]).includes("/api/v1/auth/refresh")
      );
      expect(refreshCalls.length).toBe(2);

      nowSpy.mockRestore();
    });

    it("204（cookieが無い＝未ログイン）が返った場合は未ログイン確定とし、以降のfetchWithAuthはrefreshしない", async () => {
      fetchMock.mockResolvedValueOnce(makeResponse(null, { status: 204 }));
      expect(await client.refresh()).toBe(false);
      expect(client.getAccessToken()).toBeNull();

      fetchMock.mockResolvedValueOnce(makeResponse({ data: [] }));
      await client.fetchWithAuth("/api/v1/accounts");

      const refreshCalls = fetchMock.mock.calls.filter((c) =>
        String(c[0]).includes("/api/v1/auth/refresh")
      );
      expect(refreshCalls.length).toBe(1);
    });

    it("401が返った場合は未ログイン確定とし、以降のfetchWithAuthはrefreshしない", async () => {
      fetchMock.mockResolvedValueOnce(
        makeResponse({ errorMessage: "unauthorized" }, { status: 401 })
      );
      expect(await client.refresh()).toBe(false);

      // 以降の fetchWithAuth は refresh を試みず本リクエストのみ
      fetchMock.mockResolvedValueOnce(makeResponse({ data: [] }));
      await client.fetchWithAuth("/api/v1/accounts");

      const refreshCalls = fetchMock.mock.calls.filter((c) =>
        String(c[0]).includes("/api/v1/auth/refresh")
      );
      expect(refreshCalls.length).toBe(1);
    });
  });

  describe("マウント時 refresh とログインの競合", () => {
    it("進行中の refresh が 401 で返っても、その間に成立したログインの状態を上書きしない", async () => {
      // マウント時の refresh を開始（応答は保留）
      const d = deferred<Response>();
      fetchMock.mockReturnValueOnce(d.promise);
      const refreshPromise = client.refresh();

      // refresh 応答が返る前にログイン成功
      fetchMock.mockResolvedValueOnce(
        makeResponse({ accessToken: "login-token", expiresIn: 3600 })
      );
      await client.loginWithPasskey("{}");
      expect(client.getAccessToken()).toBe("login-token");

      // 遅れて refresh が 401 で返る（古い世代なので状態を書き換えない）
      d.resolve(makeResponse({ errorMessage: "unauthorized" }, { status: 401 }));
      expect(await refreshPromise).toBe(false);

      // ログインのトークンが維持されている
      expect(client.getAccessToken()).toBe("login-token");

      // sessionAuthState が anonymous に落ちていない（＝ fetchWithAuth が
      // 先読み refresh を試みることはあっても、ログイン済みとして振る舞える）
      fetchMock.mockResolvedValueOnce(makeResponse({ ok: true }));
      const res = await client.fetchWithAuth("/api/v1/accounts/me");
      expect(res.ok).toBe(true);
      const lastCall = fetchMock.mock.calls[fetchMock.mock.calls.length - 1];
      expect((lastCall[1].headers as Headers).get("Authorization")).toBe(
        "Bearer login-token"
      );
    });
  });

  describe("fetchWithAuth", () => {
    it("401受信時にリフレッシュしてリトライする", async () => {
      // ログイン済みにしておく
      fetchMock.mockResolvedValueOnce(
        makeResponse({ accessToken: "old-token" })
      );
      await client.loginWithPasskey("{}");

      // 1回目の本リクエスト: 401
      fetchMock.mockResolvedValueOnce(makeResponse({}, { status: 401 }));
      // refresh: 成功
      fetchMock.mockResolvedValueOnce(
        makeResponse({ accessToken: "new-token" })
      );
      // リトライ: 成功
      fetchMock.mockResolvedValueOnce(makeResponse({ ok: true }));

      const res = await client.fetchWithAuth("/api/v1/accounts/me");
      expect(res.ok).toBe(true);

      const retryCall = fetchMock.mock.calls[fetchMock.mock.calls.length - 1];
      const headers = retryCall[1].headers as Headers;
      expect(headers.get("Authorization")).toBe("Bearer new-token");
    });

    it("リフレッシュ後の再リクエストも401なら認証状態をクリアする", async () => {
      fetchMock.mockResolvedValueOnce(makeResponse({ accessToken: "old-token" }));
      await client.loginWithPasskey("{}");

      // 本リクエスト: 401 → refresh 成功 → リトライも 401
      fetchMock.mockResolvedValueOnce(makeResponse({}, { status: 401 }));
      fetchMock.mockResolvedValueOnce(makeResponse({ accessToken: "new-token" }));
      fetchMock.mockResolvedValueOnce(makeResponse({}, { status: 401 }));

      const res = await client.fetchWithAuth("/api/v1/accounts/me");
      expect(res.status).toBe(401);
      // 認証状態がクリアされ、以降の fetchWithAuth は先読みリフレッシュしない
      expect(client.getAccessToken()).toBeNull();

      const callsBefore = fetchMock.mock.calls.length;
      fetchMock.mockResolvedValueOnce(makeResponse({ ok: true }));
      await client.fetchWithAuth("/api/v1/accounts/me");
      // 追加のリクエストは本リクエスト1回のみ（先読みリフレッシュが走らない）
      const newCalls = fetchMock.mock.calls.slice(callsBefore);
      expect(newCalls).toHaveLength(1);
      expect(String(newCalls[0][0])).toContain("/api/v1/accounts/me");
    });
  });

  describe("updateAccount / deleteAccount のエラー", () => {
    beforeEach(async () => {
      fetchMock.mockResolvedValueOnce(makeResponse({ accessToken: "token-1" }));
      await client.loginWithPasskey("{}");
    });

    it("updateAccount は HTTP エラー時に status 付きの ApiError を投げる", async () => {
      fetchMock.mockResolvedValueOnce(
        makeResponse({ errorMessage: "アカウントを編集する権限がありません。" }, { status: 403 })
      );

      const err = await client
        .updateAccount("me", {
          accountId: "me",
          accountName: "n",
          birthdate: null,
          sexKbn: "none",
          birthplacePrefectureKbnCode: "none",
          residentPrefectureKbnCode: "none",
          freeMemo: "",
        })
        .catch((e) => e);

      expect(err).toBeInstanceOf(client.ApiError);
      expect(err.status).toBe(403);
      expect(err.message).toBe("アカウントを編集する権限がありません。");
    });

    it("deleteAccount は HTTP エラー時に status 付きの ApiError を投げる", async () => {
      fetchMock.mockResolvedValueOnce(
        makeResponse({ errorMessage: "パスキーによる本人確認に失敗しました。" }, { status: 403 })
      );

      const err = await client.deleteAccount("me", '{"id":"cred"}').catch((e) => e);

      expect(err).toBeInstanceOf(client.ApiError);
      expect(err.status).toBe(403);
    });

    it("deleteAccount は POST /deletion で本人確認の認証レスポンスを JSON ボディで送る", async () => {
      fetchMock.mockResolvedValueOnce(makeResponse({}, { status: 200 }));

      await client.deleteAccount("me", '{"id":"cred"}');

      const [url, init] = fetchMock.mock.calls.at(-1)!;
      expect(String(url)).toContain("/api/v1/accounts/me/deletion");
      expect(init?.method).toBe("POST");
      expect(new Headers(init?.headers).get("Content-Type")).toBe("application/json");
      expect(JSON.parse(init?.body as string)).toEqual({ credential: '{"id":"cred"}' });
    });
  });

  describe("ポートフォリオAPI", () => {
    beforeEach(async () => {
      fetchMock.mockResolvedValueOnce(makeResponse({ accessToken: "token-1" }));
      await client.loginWithPasskey("{}");
    });

    it("getPortfolioList は一覧APIを1ページ目で呼び、portfolioList と isLast を返す", async () => {
      fetchMock.mockResolvedValueOnce(
        makeResponse({ portfolioList: [{ portfolioNo: 1, theme: "日本の自然" }], isLast: false })
      );

      const result = await client.getPortfolioList("me");

      const [url, init] = fetchMock.mock.calls.at(-1)!;
      expect(String(url)).toContain("/api/v1/accounts/me/portfolios");
      expect(new URL(String(url), "http://localhost").searchParams.get("pageNo")).toBe("1");
      expect(new Headers(init?.headers).get("Authorization")).toBe("Bearer token-1");
      expect(result).toEqual({ portfolioList: [{ portfolioNo: 1, theme: "日本の自然" }], isLast: false });
    });

    it("getPortfolioList はページ番号を pageNo のクエリパラメータで送る", async () => {
      fetchMock.mockResolvedValueOnce(makeResponse({ portfolioList: [], isLast: true }));

      await client.getPortfolioList("me", { keyword: "自然" }, 3);

      const params = new URL(String(fetchMock.mock.calls.at(-1)![0]), "http://localhost").searchParams;
      expect(params.get("pageNo")).toBe("3");
      expect(params.get("keyword")).toBe("自然");
    });

    it("getPortfolioList は検索語を keyword のクエリパラメータで送り、未入力の場合は送らない", async () => {
      fetchMock.mockResolvedValueOnce(makeResponse({ portfolioList: [] }));
      await client.getPortfolioList("me", { keyword: "自然" });
      expect(new URL(String(fetchMock.mock.calls.at(-1)![0]), "http://localhost").searchParams.get("keyword")).toBe("自然");

      fetchMock.mockResolvedValueOnce(makeResponse({ portfolioList: [] }));
      await client.getPortfolioList("me", { keyword: "" });
      expect(String(fetchMock.mock.calls.at(-1)![0])).not.toContain("keyword");
    });

    it("recordPortfolioView は閲覧記録APIへ referer を JSON で POST し、ログイン中はアクセストークンを付ける", async () => {
      fetchMock.mockResolvedValueOnce(makeResponse(null, { status: 204 }));

      await client.recordPortfolioView("owner1", 2, "https://example.com/");

      const [url, init] = fetchMock.mock.calls.at(-1)!;
      expect(String(url)).toMatch(/\/api\/v1\/accounts\/owner1\/portfolios\/2\/views$/);
      expect(init?.method).toBe("POST");
      expect(JSON.parse(init?.body as string)).toEqual({ referer: "https://example.com/" });
      expect(new Headers(init?.headers).get("Authorization")).toBe("Bearer token-1");
    });

    it("recordPortfolioView は上限を超える referer を切り詰め、空の referer は送らない", async () => {
      fetchMock.mockResolvedValueOnce(makeResponse(null, { status: 204 }));
      await client.recordPortfolioView("owner1", 2, `https://example.com/?q=${"a".repeat(4000)}`);
      expect(JSON.parse(fetchMock.mock.calls.at(-1)![1]?.body as string).referer).toHaveLength(
        REFERER_MAX_LENGTH
      );

      fetchMock.mockResolvedValueOnce(makeResponse(null, { status: 204 }));
      await client.recordPortfolioView("owner1", 2, "");
      expect(JSON.parse(fetchMock.mock.calls.at(-1)![1]?.body as string)).toEqual({});
    });

    it("recordPortfolioView は失敗時に ApiError を投げる", async () => {
      fetchMock.mockResolvedValueOnce(makeResponse({ message: "x" }, { status: 500 }));

      await expect(client.recordPortfolioView("owner1", 2)).rejects.toMatchObject({
        name: "ApiError",
        status: 500,
      });
    });

    it("savePortfolio はポートフォリオ番号の未指定時に POST、指定時に PUT で JSON を送る", async () => {
      const data = {
        theme: "日本の自然",
        description: "",
        templateKbn: "grid" as const,
        templateSettings: { rows: [{ pattern: "TWO_EQUAL" }] },
        photoList: [{ photoNo: 1, photoSettings: { caption: "金閣寺" } }],
        tagList: [],
      };
      fetchMock.mockResolvedValueOnce(makeResponse({ portfolioNo: 5 }));
      await client.savePortfolio("me", data);
      let [url, init] = fetchMock.mock.calls.at(-1)!;
      expect(String(url)).toMatch(/\/api\/v1\/accounts\/me\/portfolios$/);
      expect(init?.method).toBe("POST");
      expect(JSON.parse(init?.body as string)).toEqual(data);

      fetchMock.mockResolvedValueOnce(makeResponse({ portfolioNo: 5 }));
      await client.savePortfolio("me", data, 5);
      [url, init] = fetchMock.mock.calls.at(-1)!;
      expect(String(url)).toContain("/api/v1/accounts/me/portfolios/5");
      expect(init?.method).toBe("PUT");
    });

    it("updatePortfolioStatus は PUT /status で公開状態を送る", async () => {
      fetchMock.mockResolvedValueOnce(makeResponse({ portfolioNo: 5 }));

      await client.updatePortfolioStatus("me", 5, "published");

      const [url, init] = fetchMock.mock.calls.at(-1)!;
      expect(String(url)).toContain("/api/v1/accounts/me/portfolios/5/status");
      expect(init?.method).toBe("PUT");
      expect(JSON.parse(init?.body as string)).toEqual({ statusKbn: "published" });
    });

    it("movePortfolioDisplayOrder は PUT /{portfolioNo}/display-order で移動方向を送る", async () => {
      fetchMock.mockResolvedValueOnce(makeResponse({ isSuccess: true, portfolioNo: 5 }));

      await client.movePortfolioDisplayOrder("me", 5, "up");

      const [url, init] = fetchMock.mock.calls.at(-1)!;
      expect(String(url)).toContain("/api/v1/accounts/me/portfolios/5/display-order");
      expect(init?.method).toBe("PUT");
      expect(JSON.parse(init?.body as string)).toEqual({ direction: "up" });
    });

    it("movePortfolioDisplayOrder は HTTP エラー時にメッセージと status を持つ ApiError を投げる", async () => {
      fetchMock.mockResolvedValueOnce(
        makeResponse({ message: "ポートフォリオが存在しません。" }, { status: 404 })
      );

      const err = await client.movePortfolioDisplayOrder("me", 9, "down").catch((e: unknown) => e);

      expect(err).toBeInstanceOf(client.ApiError);
      expect((err as InstanceType<typeof client.ApiError>).status).toBe(404);
      expect((err as Error).message).toBe("ポートフォリオが存在しません。");
    });

    it("getFrameTemplateList・getFrameTemplate は本人の額縁テンプレートを GET で取得する", async () => {
      fetchMock.mockResolvedValueOnce(makeResponse({ frameTemplateList: [] }));
      await client.getFrameTemplateList("me");
      const [listUrl, listInit] = fetchMock.mock.calls.at(-1)!;
      expect(String(listUrl)).toMatch(/\/api\/v1\/accounts\/me\/frame-templates$/);
      expect(listInit?.method ?? "GET").toBe("GET");

      fetchMock.mockResolvedValueOnce(makeResponse({ frameTemplateNo: 2 }));
      const template = await client.getFrameTemplate("me", 2);
      const [detailUrl] = fetchMock.mock.calls.at(-1)!;
      expect(String(detailUrl)).toContain("/api/v1/accounts/me/frame-templates/2");
      expect(template.frameTemplateNo).toBe(2);
    });

    it("saveFrameTemplate は額縁テンプレート番号の未指定時に POST、指定時に PUT で JSON を送る", async () => {
      const data = { templateName: "四つ切 3枚組", frameDefinition: { size: { width: 305, height: 254 } } };
      fetchMock.mockResolvedValueOnce(makeResponse({ frameTemplateNo: 3 }));
      await client.saveFrameTemplate("me", data);
      let [url, init] = fetchMock.mock.calls.at(-1)!;
      expect(String(url)).toMatch(/\/api\/v1\/accounts\/me\/frame-templates$/);
      expect(init?.method).toBe("POST");
      expect(JSON.parse(init?.body as string)).toEqual(data);

      fetchMock.mockResolvedValueOnce(makeResponse({ frameTemplateNo: 3 }));
      await client.saveFrameTemplate("me", data, 3);
      [url, init] = fetchMock.mock.calls.at(-1)!;
      expect(String(url)).toContain("/api/v1/accounts/me/frame-templates/3");
      expect(init?.method).toBe("PUT");
    });

    it("deleteFrameTemplate は DELETE を送り、HTTP エラー時はメッセージと status を持つ ApiError を投げる", async () => {
      fetchMock.mockResolvedValueOnce(makeResponse({ frameTemplateNo: 3 }));
      await client.deleteFrameTemplate("me", 3);
      const [url, init] = fetchMock.mock.calls.at(-1)!;
      expect(String(url)).toContain("/api/v1/accounts/me/frame-templates/3");
      expect(init?.method).toBe("DELETE");

      fetchMock.mockResolvedValueOnce(
        makeResponse({ errorMessage: "額縁テンプレートが存在しません。" }, { status: 404 })
      );
      const err = await client.deleteFrameTemplate("me", 3).catch((e) => e);
      expect(err).toBeInstanceOf(client.ApiError);
      expect(err.status).toBe(404);
    });

    it("deletePortfolio は DELETE を送る", async () => {
      fetchMock.mockResolvedValueOnce(makeResponse({ portfolioNo: 5 }));

      await client.deletePortfolio("me", 5);

      const [url, init] = fetchMock.mock.calls.at(-1)!;
      expect(String(url)).toContain("/api/v1/accounts/me/portfolios/5");
      expect(init?.method).toBe("DELETE");
    });

    it("HTTP エラー時はバックエンドのメッセージと status を持つ ApiError を投げる", async () => {
      fetchMock.mockResolvedValueOnce(
        makeResponse(
          { message: "公開に必要な設定が不足しています。テンプレートの設定内容を確認してください。" },
          { status: 400 }
        )
      );

      const err = await client.updatePortfolioStatus("me", 5, "published").catch((e) => e);

      expect(err).toBeInstanceOf(client.ApiError);
      expect(err.status).toBe(400);
      expect(err.message).toBe(
        "公開に必要な設定が不足しています。テンプレートの設定内容を確認してください。"
      );
    });
  });

  describe("不正なトークン応答の扱い", () => {
    it("login 応答に文字列 accessToken が無ければ失敗として扱う", async () => {
      fetchMock.mockResolvedValueOnce(makeResponse({ expiresIn: 3600 }));
      await expect(client.loginWithPasskey("{}")).rejects.toThrow();
      expect(client.getAccessToken()).toBeNull();
    });

    it("refresh 応答に文字列 accessToken が無ければ false を返す", async () => {
      fetchMock.mockResolvedValueOnce(makeResponse({}));
      const ok = await client.refresh();
      expect(ok).toBe(false);
      expect(client.getAccessToken()).toBeNull();
    });

    it("login でネットワーク例外が発生した場合は接続エラーメッセージを投げる", async () => {
      fetchMock.mockRejectedValueOnce(new Error("network"));
      await expect(client.loginWithPasskey("{}")).rejects.toThrow(
        "サーバーに接続できませんでした。時間をおいて再度お試しください"
      );
    });

    it("refresh 応答の JSON パースに失敗した場合は false を返す", async () => {
      fetchMock.mockResolvedValueOnce({
        ok: true,
        status: 200,
        json: async () => {
          throw new Error("invalid json");
        },
        headers: new Headers(),
      } as unknown as Response);
      const ok = await client.refresh();
      expect(ok).toBe(false);
      expect(client.getAccessToken()).toBeNull();
    });

    it("refresh が 5xx の場合はクールダウンを設定し、直後の再試行はスキップされる", async () => {
      const nowSpy = jest.spyOn(Date, "now").mockReturnValue(2_000_000);
      fetchMock.mockResolvedValueOnce(makeResponse({}, { status: 500 }));
      expect(await client.refresh()).toBe(false);

      const ok = await client.refresh();
      expect(ok).toBe(false);
      expect(fetchMock).toHaveBeenCalledTimes(1);
      nowSpy.mockRestore();
    });
  });

  describe("setAccessToken / clearAuthState", () => {
    it("setAccessToken でトークンを直接設定・取得できる", () => {
      client.setAccessToken("manual-token");
      expect(client.getAccessToken()).toBe("manual-token");
    });

    it("clearAuthState でトークンが null になる", () => {
      client.setAccessToken("manual-token");
      client.clearAuthState();
      expect(client.getAccessToken()).toBeNull();
    });
  });

  describe("logout", () => {
    it("ログアウトAPIを呼び出し、成功時に認証状態をクリアする", async () => {
      fetchMock.mockResolvedValueOnce(makeResponse({ accessToken: "token-1" }));
      await client.loginWithPasskey("{}");

      fetchMock.mockResolvedValueOnce(makeResponse({}, { status: 200 }));
      await client.logout();

      expect(client.getAccessToken()).toBeNull();
      const lastCall = fetchMock.mock.calls.at(-1)!;
      expect(String(lastCall[0])).toContain("/api/v1/auth/logout");
      expect(lastCall[1]?.method).toBe("POST");
    });

    it("ログアウトAPIが例外を投げても認証状態はクリアされる", async () => {
      fetchMock.mockResolvedValueOnce(makeResponse({ accessToken: "token-1" }));
      await client.loginWithPasskey("{}");

      fetchMock.mockRejectedValueOnce(new Error("network"));
      await client.logout();

      expect(client.getAccessToken()).toBeNull();
    });
  });

  describe("readErrorMessage / readJson のフォールバック", () => {
    beforeEach(async () => {
      fetchMock.mockResolvedValueOnce(makeResponse({ accessToken: "token-1" }));
      await client.loginWithPasskey("{}");
    });

    it("エラー応答の本文が空の場合は既定メッセージを使う", async () => {
      fetchMock.mockResolvedValueOnce(makeResponse({}, { status: 400, text: "" }));
      await expect(client.getPrefectures()).rejects.toThrow(
        "都道府県一覧の取得に失敗しました"
      );
    });

    it("エラー応答の本文が非JSONの場合は既定メッセージを使う", async () => {
      fetchMock.mockResolvedValueOnce(
        makeResponse({}, { status: 400, text: "not-json" })
      );
      await expect(client.getPrefectures()).rejects.toThrow(
        "都道府県一覧の取得に失敗しました"
      );
    });

    it("エラー応答の text() が例外を投げた場合は既定メッセージを使う", async () => {
      fetchMock.mockResolvedValueOnce({
        ok: false,
        status: 400,
        text: async () => {
          throw new Error("boom");
        },
        json: async () => ({}),
        headers: new Headers(),
      } as unknown as Response);
      await expect(client.getPrefectures()).rejects.toThrow(
        "都道府県一覧の取得に失敗しました"
      );
    });

    it("成功応答のJSONパースに失敗した場合は解釈不能メッセージを投げる", async () => {
      fetchMock.mockResolvedValueOnce({
        ok: true,
        status: 200,
        json: async () => {
          throw new Error("invalid json");
        },
        headers: new Headers(),
      } as unknown as Response);
      await expect(client.getPrefectures()).rejects.toThrow(
        "サーバーからの応答を解釈できませんでした。時間をおいて再度お試しください"
      );
    });
  });

  describe("registerAccount（未ログインで呼び出す生fetch）", () => {
    const data: Parameters<ClientModule["registerAccount"]>[0] = {
      accountId: "newuser",
      accountName: "新規ユーザー",
      birthdate: null,
      sexKbn: "none",
      birthplacePrefectureKbnCode: "none",
      residentPrefectureKbnCode: "none",
      freeMemo: "",
      credential: '{"id":"cred"}',
      passkeyName: "MacBook",
    };

    it("成功時は登録結果（リカバリーコードを含む）を返し、パスキーの登録レスポンスを送る", async () => {
      fetchMock.mockResolvedValueOnce(
        makeResponse({
          httpStatus: 200,
          isSuccess: true,
          message: "",
          recoveryCodes: ["ABCD-EFGH-JKMN-PQRS"],
        })
      );
      const result = await client.registerAccount(data);
      expect(result.recoveryCodes).toEqual(["ABCD-EFGH-JKMN-PQRS"]);
      const [url, init] = fetchMock.mock.calls.at(-1)!;
      expect(String(url)).toContain("/api/v1/accounts");
      expect(init?.method).toBe("POST");
      expect(JSON.parse(init?.body as string)).toMatchObject({
        credential: '{"id":"cred"}',
        passkeyName: "MacBook",
      });
      expect(JSON.parse(init?.body as string)).not.toHaveProperty("password");
    });

    it("エラー時は status 付きの ApiError で既定メッセージを投げる", async () => {
      fetchMock.mockResolvedValueOnce(makeResponse({}, { status: 400 }));
      await expect(client.registerAccount(data)).rejects.toMatchObject({
        status: 400,
        message: "アカウントの登録に失敗しました",
      });
    });

    it("ネットワーク例外の場合は接続エラーのメッセージを投げる", async () => {
      fetchMock.mockRejectedValueOnce(new Error("network"));
      await expect(client.registerAccount(data)).rejects.toThrow(
        "サーバーに接続できませんでした"
      );
    });
  });

  describe("getSignupOptions（未ログインで呼び出す生fetch）", () => {
    it("アカウントID・アカウント名を送り、登録オプションを返す", async () => {
      fetchMock.mockResolvedValueOnce(makeResponse({ challenge: "c", user: { id: "u" } }));

      const actual = await client.getSignupOptions("newuser1", "新規ユーザー");

      expect(actual.challenge).toBe("c");
      const [url, init] = fetchMock.mock.calls.at(-1)!;
      expect(String(url)).toContain("/api/v1/accounts/signup-options");
      expect(init?.method).toBe("POST");
      expect(JSON.parse(init?.body as string)).toEqual({
        accountId: "newuser1",
        accountName: "新規ユーザー",
      });
      expect(new Headers(init?.headers).get("Authorization")).toBeNull();
    });

    it("アカウントIDが既に使われている場合は 409 の ApiError でバックエンドのメッセージを投げる", async () => {
      fetchMock.mockResolvedValueOnce(
        makeResponse({ errorMessage: "このアカウントIDは既に使われています。" }, { status: 409 })
      );

      await expect(client.getSignupOptions("newuser1", "n")).rejects.toMatchObject({
        status: 409,
        message: "このアカウントIDは既に使われています。",
      });
    });
  });

  describe("遷移元URL（referer）の切り詰め", () => {
    beforeEach(async () => {
      // 先にログインしてアクセストークンを持たせる（fetchWithAuth の先読みリフレッシュを挟まない）
      fetchMock.mockResolvedValueOnce(makeResponse({ accessToken: "token-1" }));
      await client.loginWithPasskey("{}");
    });

    /** 直近の fetch 呼び出しURLから referer クエリの値を取り出す */
    const capturedReferer = (): string | null => {
      const calls = fetchMock.mock.calls;
      const url = String(calls[calls.length - 1][0]);
      return new URL(url, "http://localhost").searchParams.get("referer");
    };

    it("上限以内の referer はそのまま送る", async () => {
      fetchMock.mockResolvedValueOnce(
        makeResponse({ isLast: true, photoList: [] })
      );
      const referer = `https://example.com/?q=${"a".repeat(100)}`;

      await client.getPhotoList("acc1", { referer });

      expect(capturedReferer()).toBe(referer);
    });

    it("写真一覧: 上限を超える referer は上限文字数まで切り詰めて送る（400にしない）", async () => {
      fetchMock.mockResolvedValueOnce(
        makeResponse({ isLast: true, photoList: [] })
      );
      // 流入元サイトが Referrer-Policy: unsafe-url で長いURLを晒すと document.referrer が
      // 上限を超える。そのまま送るとバックエンドの @Size で 400 になり一覧が表示できない
      const referer = `https://example.com/?q=${"a".repeat(4000)}`;

      await client.getPhotoList("acc1", { referer });

      expect(capturedReferer()).toHaveLength(REFERER_MAX_LENGTH);
      expect(capturedReferer()).toBe(referer.slice(0, REFERER_MAX_LENGTH));
    });

    it("写真詳細: 上限を超える referer は上限文字数まで切り詰めて送る", async () => {
      fetchMock.mockResolvedValueOnce(makeResponse({ photoNo: 1 }));
      const referer = `https://example.com/?q=${"a".repeat(4000)}`;

      await client.getPhotoDetail("acc1", 1, referer);

      expect(capturedReferer()).toHaveLength(REFERER_MAX_LENGTH);
    });

    it("切り詰めの境界でサロゲートペアを割らない", async () => {
      fetchMock.mockResolvedValueOnce(
        makeResponse({ isLast: true, photoList: [] })
      );
      // 上限の直前までを1コードユニット文字で埋め、境界に絵文字（2コードユニット）を置く
      const referer = `${"a".repeat(REFERER_MAX_LENGTH - 1)}😀${"b".repeat(10)}`;

      await client.getPhotoList("acc1", { referer });

      const sent = capturedReferer()!;
      expect(sent).toHaveLength(REFERER_MAX_LENGTH - 1);
      // 単独のサロゲートが残っていないこと
      expect(sent).toBe("a".repeat(REFERER_MAX_LENGTH - 1));
    });

    it("空文字の referer はクエリに載せない", async () => {
      fetchMock.mockResolvedValueOnce(
        makeResponse({ isLast: true, photoList: [] })
      );

      await client.getPhotoList("acc1", { referer: "" });

      expect(capturedReferer()).toBeNull();
    });
  });

  describe("認証付きAPI関数群", () => {
    beforeEach(async () => {
      fetchMock.mockResolvedValueOnce(makeResponse({ accessToken: "token-1" }));
      await client.loginWithPasskey("{}");
    });

    type Case = {
      name: string;
      call: () => Promise<unknown>;
      defaultMessage: string;
      urlIncludes: string;
      method: string;
    };

    const cases: Case[] = [
      {
        name: "getAccountList",
        call: () => client.getAccountList(1),
        defaultMessage: "アカウント一覧の取得に失敗しました",
        urlIncludes: "/api/v1/accounts?pageNo=1",
        method: "GET",
      },
      {
        name: "getAccount",
        call: () => client.getAccount("acc1"),
        defaultMessage: "アカウント情報の取得に失敗しました",
        urlIncludes: "/api/v1/accounts/acc1",
        method: "GET",
      },
      {
        name: "getPrefectures",
        call: () => client.getPrefectures(),
        defaultMessage: "都道府県一覧の取得に失敗しました",
        urlIncludes: "/api/v1/prefectures",
        method: "GET",
      },
      {
        name: "getPhotoList",
        call: () =>
          client.getPhotoList("acc1", {
            directionKbn: "landscape",
            isFavorite: "true",
            tagList: "1,2",
            sortBy: "newest",
            pageNo: 2,
            searchExecuted: true,
            referer: "https://example.com",
            logInitialView: true,
          }),
        defaultMessage: "写真一覧の取得に失敗しました",
        urlIncludes: "/api/v1/accounts/acc1/photos?",
        method: "GET",
      },
      {
        name: "getPhotoUpperLimit",
        call: () => client.getPhotoUpperLimit("acc1"),
        defaultMessage: "写真登録上限の取得に失敗しました",
        urlIncludes: "/api/v1/accounts/acc1/photos/upper-limit",
        method: "GET",
      },
      {
        name: "getPhotoDetail",
        call: () => client.getPhotoDetail("acc1", 1, "https://example.com"),
        defaultMessage: "写真詳細の取得に失敗しました",
        urlIncludes: "/api/v1/accounts/acc1/photos/1",
        method: "GET",
      },
      {
        name: "deletePhoto",
        call: () =>
          client.deletePhoto("acc1", { photoNo: 1, imageFilePath: "path" }),
        defaultMessage: "写真の削除に失敗しました",
        urlIncludes: "/api/v1/accounts/acc1/photos",
        method: "DELETE",
      },
      {
        name: "addFavorite",
        call: () => client.addFavorite(1, 2),
        defaultMessage: "お気に入りの登録に失敗しました",
        urlIncludes: "/api/v1/photos/favorites",
        method: "POST",
      },
      {
        name: "deleteFavorite",
        call: () => client.deleteFavorite(1, 2),
        defaultMessage: "お気に入りの解除に失敗しました",
        urlIncludes: "/api/v1/photos/favorites",
        method: "DELETE",
      },
      {
        name: "savePhoto",
        call: () => client.savePhoto("acc1", new FormData()),
        defaultMessage: "写真の保存に失敗しました",
        urlIncludes: "/api/v1/accounts/acc1/photos",
        method: "PUT",
      },
      {
        name: "registPhotos",
        call: () => client.registPhotos("acc1", new FormData()),
        defaultMessage: "写真の登録に失敗しました",
        urlIncludes: "/api/v1/accounts/acc1/photos",
        method: "POST",
      },
      {
        name: "getAdminAccountList",
        call: () => client.getAdminAccountList(1),
        defaultMessage: "アカウント一覧の取得に失敗しました",
        urlIncludes: "/api/v1/admin/accounts?pageNo=1",
        method: "GET",
      },
      {
        name: "unlockAccount",
        call: () => client.unlockAccount(1),
        defaultMessage: "アカウントのロック解除に失敗しました",
        urlIncludes: "/api/v1/admin/accounts/1/unlock",
        method: "PUT",
      },
      {
        name: "lockAccount",
        call: () => client.lockAccount(1),
        defaultMessage: "アカウントのロックに失敗しました",
        urlIncludes: "/api/v1/admin/accounts/1/lock",
        method: "PUT",
      },
      {
        name: "updateAccountAuthority",
        call: () => client.updateAccountAuthority(1, "admin"),
        defaultMessage: "権限の変更に失敗しました",
        urlIncludes: "/api/v1/admin/accounts/1/authority",
        method: "PUT",
      },
      {
        name: "registerInquiry",
        call: () => client.registerInquiry({ subject: "件名", body: "本文" }),
        defaultMessage: "お問い合わせの登録に失敗しました",
        urlIncludes: "/api/v1/inquiries",
        method: "POST",
      },
      {
        name: "getInquiryList",
        call: () => client.getInquiryList(1),
        defaultMessage: "お問い合わせ一覧の取得に失敗しました",
        urlIncludes: "/api/v1/inquiries?pageNo=1",
        method: "GET",
      },
      {
        name: "getInquiryDetail",
        call: () => client.getInquiryDetail(1),
        defaultMessage: "お問い合わせ詳細の取得に失敗しました",
        urlIncludes: "/api/v1/inquiries/1",
        method: "GET",
      },
      {
        name: "markInquiryAsRead",
        call: () => client.markInquiryAsRead(1),
        defaultMessage: "お問い合わせの既読化に失敗しました",
        urlIncludes: "/api/v1/inquiries/1/read",
        method: "POST",
      },
      {
        name: "withdrawInquiry",
        call: () => client.withdrawInquiry(1),
        defaultMessage: "お問い合わせの取り下げに失敗しました",
        urlIncludes: "/api/v1/inquiries/1/withdrawal",
        method: "POST",
      },
      {
        name: "getAdminInquiryList",
        call: () => client.getAdminInquiryList(1, "unreplied"),
        defaultMessage: "お問い合わせ一覧の取得に失敗しました",
        urlIncludes: "/api/v1/admin/inquiries?",
        method: "GET",
      },
      {
        name: "getAdminInquiryDetail",
        call: () => client.getAdminInquiryDetail(1),
        defaultMessage: "お問い合わせ詳細の取得に失敗しました",
        urlIncludes: "/api/v1/admin/inquiries/1",
        method: "GET",
      },
      {
        name: "replyToInquiry",
        call: () => client.replyToInquiry(1, "返信本文"),
        defaultMessage: "返信の登録に失敗しました",
        urlIncludes: "/api/v1/admin/inquiries/1/replies",
        method: "POST",
      },
    ];

    it.each(cases)(
      "$name: 成功時はJSONを返し、期待するURL・メソッドで呼び出す",
      async ({ call, urlIncludes, method }) => {
        fetchMock.mockResolvedValueOnce(makeResponse({ ok: true }));
        const result = await call();
        expect(result).toEqual({ ok: true });

        const lastCall = fetchMock.mock.calls.at(-1)!;
        expect(String(lastCall[0])).toContain(urlIncludes);
        expect(lastCall[1]?.method ?? "GET").toBe(method);
      }
    );

    it.each(cases)(
      "$name: エラー時は既定メッセージを投げる",
      async ({ call, defaultMessage }) => {
        fetchMock.mockResolvedValueOnce(makeResponse({}, { status: 500 }));
        await expect(call()).rejects.toThrow(defaultMessage);
      }
    );

    it("getAdminInquiryList はstatusKbn省略時にクエリへ含めない", async () => {
      fetchMock.mockResolvedValueOnce(makeResponse({ ok: true }));
      await client.getAdminInquiryList(1);
      const lastCall = fetchMock.mock.calls.at(-1)!;
      expect(String(lastCall[0])).not.toContain("statusKbn");
    });
  });

  describe("パスキーログイン", () => {
    it("認証オプションは未ログインのまま生 fetch で発行する", async () => {
      fetchMock.mockResolvedValueOnce(
        makeResponse({ challenge: "c", rpId: "localhost", allowCredentials: [] })
      );

      const actual = await client.getPasskeyAuthenticationOptions();

      expect(actual.challenge).toBe("c");
      expect(fetchMock.mock.calls[0][0]).toContain("/api/v1/auth/passkey/options");
      expect(fetchMock.mock.calls[0][1].method).toBe("POST");
      // 公開APIのためアクセストークンを付与しない
      expect(new Headers(fetchMock.mock.calls[0][1].headers).get("Authorization")).toBeNull();
    });

    it("成功時は認証レスポンスを送り、アクセストークンを保持する", async () => {
      fetchMock.mockResolvedValueOnce(
        makeResponse({ accessToken: "passkey-token", expiresIn: 900 })
      );

      const result = await client.loginWithPasskey('{"id":"cred"}');

      expect(result.accessToken).toBe("passkey-token");
      expect(client.getAccessToken()).toBe("passkey-token");
      expect(fetchMock.mock.calls[0][0]).toContain("/api/v1/auth/passkey/login");
      expect(JSON.parse(fetchMock.mock.calls[0][1].body)).toEqual({
        credential: '{"id":"cred"}',
      });
    });

    it("401 の場合はバックエンドのメッセージを投げ、トークンを保持しない", async () => {
      fetchMock.mockResolvedValueOnce(
        makeResponse({ message: "パスキーによる認証に失敗しました。" }, { status: 401 })
      );

      await expect(client.loginWithPasskey("{}")).rejects.toThrow(
        "パスキーによる認証に失敗しました。"
      );
      expect(client.getAccessToken()).toBeNull();
    });

    it("ネットワーク例外の場合は接続エラーのメッセージを投げる", async () => {
      fetchMock.mockRejectedValueOnce(new Error("network"));

      await expect(client.loginWithPasskey("{}")).rejects.toThrow(
        "サーバーに接続できませんでした"
      );
    });
  });

  describe("リカバリーコードによる復旧", () => {
    it("復旧オプションの発行はアカウントIDとリカバリーコードを送る（未ログインの生fetch）", async () => {
      fetchMock.mockResolvedValueOnce(makeResponse({ challenge: "c" }));

      const actual = await client.getRecoveryOptions("testuser1", "abcd-efgh-jkmn-pqrs");

      expect(actual.challenge).toBe("c");
      expect(fetchMock.mock.calls[0][0]).toContain("/api/v1/auth/recovery/options");
      expect(JSON.parse(fetchMock.mock.calls[0][1].body)).toEqual({
        accountId: "testuser1",
        recoveryCode: "abcd-efgh-jkmn-pqrs",
      });
      expect(new Headers(fetchMock.mock.calls[0][1].headers).get("Authorization")).toBeNull();
    });

    it("復旧オプションの発行で 401 の場合はバックエンドのメッセージを投げる", async () => {
      fetchMock.mockResolvedValueOnce(
        makeResponse(
          { message: "アカウントIDまたはリカバリーコードが正しくありません。" },
          { status: 401 }
        )
      );

      await expect(client.getRecoveryOptions("testuser1", "x")).rejects.toMatchObject({
        status: 401,
        message: "アカウントIDまたはリカバリーコードが正しくありません。",
      });
    });

    it("復旧ログインは登録レスポンスとパスキー名を送り、アクセストークンを保持する", async () => {
      fetchMock.mockResolvedValueOnce(
        makeResponse({ accessToken: "recovery-token", expiresIn: 900 })
      );

      await client.loginWithRecoveryCode('{"id":"cred"}', "新しいiPhone");

      expect(client.getAccessToken()).toBe("recovery-token");
      expect(fetchMock.mock.calls[0][0]).toContain("/api/v1/auth/recovery/login");
      expect(JSON.parse(fetchMock.mock.calls[0][1].body)).toEqual({
        credential: '{"id":"cred"}',
        passkeyName: "新しいiPhone",
      });
    });
  });

  describe("パスキー管理", () => {
    beforeEach(() => {
      client.setAccessToken("token-1");
    });

    it("一覧取得はアクセストークン付きで本人のパスキー一覧APIを呼ぶ", async () => {
      fetchMock.mockResolvedValueOnce(makeResponse({ passkeys: [], maxCount: 10 }));

      const actual = await client.getPasskeys("testuser1");

      expect(actual.maxCount).toBe(10);
      expect(fetchMock.mock.calls[0][0]).toContain("/api/v1/accounts/testuser1/passkeys");
      expect(new Headers(fetchMock.mock.calls[0][1].headers).get("Authorization")).toBe(
        "Bearer token-1"
      );
    });

    it("本人確認オプションの発行は、アクセストークン付きで本人確認オプションAPIを POST で呼ぶ", async () => {
      fetchMock.mockResolvedValueOnce(
        makeResponse({ challenge: "c", allowCredentials: [{ id: "a", type: "public-key" }] })
      );

      const actual = await client.getReauthenticationOptions("testuser1", "account_deletion");

      expect(actual.allowCredentials).toEqual([{ id: "a", type: "public-key" }]);
      expect(fetchMock.mock.calls[0][0]).toContain(
        "/api/v1/accounts/testuser1/reauthentication-options"
      );
      expect(fetchMock.mock.calls[0][1].method).toBe("POST");
      expect(new Headers(fetchMock.mock.calls[0][1].headers).get("Authorization")).toBe(
        "Bearer token-1"
      );
      // 対象操作をボディで送る（チャレンジはその操作の本人確認にしか使えない）
      expect(JSON.parse(fetchMock.mock.calls[0][1].body)).toEqual({
        operation: "account_deletion",
      });
    });

    it("登録オプションの発行は本人確認の認証レスポンスをボディで送る", async () => {
      fetchMock.mockResolvedValueOnce(makeResponse({ challenge: "c" }));

      await client.createPasskeyRegistrationOptions("testuser1", '{"id":"reauth"}');

      expect(fetchMock.mock.calls[0][0]).toContain(
        "/api/v1/accounts/testuser1/passkeys/registration-options"
      );
      expect(JSON.parse(fetchMock.mock.calls[0][1].body)).toEqual({
        credential: '{"id":"reauth"}',
      });
    });

    it("登録オプションの発行で 403 の場合は status 付きの ApiError を投げる", async () => {
      fetchMock.mockResolvedValueOnce(
        makeResponse({ errorMessage: "パスキーによる本人確認に失敗しました。" }, { status: 403 })
      );

      await expect(
        client.createPasskeyRegistrationOptions("testuser1", "{}")
      ).rejects.toMatchObject({ status: 403, message: "パスキーによる本人確認に失敗しました。" });
    });

    it("登録は登録レスポンスとパスキー名を送る", async () => {
      fetchMock.mockResolvedValueOnce(makeResponse({ passkeyNo: 1, passkeyName: "Mac" }));

      const actual = await client.registerPasskey("testuser1", '{"id":"cred"}', "Mac");

      expect(actual.passkeyNo).toBe(1);
      expect(fetchMock.mock.calls[0][1].method).toBe("POST");
      expect(JSON.parse(fetchMock.mock.calls[0][1].body)).toEqual({
        credential: '{"id":"cred"}',
        passkeyName: "Mac",
      });
    });

    it("名前変更は PUT でパスキー名を送る", async () => {
      fetchMock.mockResolvedValueOnce(makeResponse(null));

      await client.renamePasskey("testuser1", 5, "iPhone");

      expect(fetchMock.mock.calls[0][0]).toContain("/api/v1/accounts/testuser1/passkeys/5");
      expect(fetchMock.mock.calls[0][1].method).toBe("PUT");
      expect(JSON.parse(fetchMock.mock.calls[0][1].body)).toEqual({ passkeyName: "iPhone" });
    });

    it("削除は POST のサブリソースへ本人確認の認証レスポンスを送る", async () => {
      fetchMock.mockResolvedValueOnce(makeResponse(null));

      await client.deletePasskey("testuser1", 5, '{"id":"reauth"}');

      expect(fetchMock.mock.calls[0][0]).toContain(
        "/api/v1/accounts/testuser1/passkeys/5/deletion"
      );
      expect(fetchMock.mock.calls[0][1].method).toBe("POST");
      expect(JSON.parse(fetchMock.mock.calls[0][1].body)).toEqual({
        credential: '{"id":"reauth"}',
      });
    });

    it("削除で 404 の場合は status 付きの ApiError を投げる", async () => {
      fetchMock.mockResolvedValueOnce(
        makeResponse({ errorMessage: "パスキーが存在しません。" }, { status: 404 })
      );

      await expect(client.deletePasskey("testuser1", 99, "{}")).rejects.toMatchObject({
        status: 404,
      });
    });

    it("最後の1件の削除で 400 の場合はバックエンドのメッセージを投げる", async () => {
      fetchMock.mockResolvedValueOnce(
        makeResponse(
          { message: "最後のパスキーは削除できません。先に別のパスキーを登録してください。" },
          { status: 400 }
        )
      );

      await expect(client.deletePasskey("testuser1", 1, "{}")).rejects.toMatchObject({
        status: 400,
        message: "最後のパスキーは削除できません。先に別のパスキーを登録してください。",
      });
    });
  });

  describe("リカバリーコード管理", () => {
    beforeEach(() => {
      client.setAccessToken("token-1");
    });

    it("状態の取得はアクセストークン付きで未使用件数を取得する", async () => {
      fetchMock.mockResolvedValueOnce(makeResponse({ remainingCount: 7, issueCount: 10 }));

      const actual = await client.getRecoveryCodeStatus("testuser1");

      expect(actual).toEqual({ remainingCount: 7, issueCount: 10 });
      expect(fetchMock.mock.calls[0][0]).toContain("/api/v1/accounts/testuser1/recovery-codes");
      expect(new Headers(fetchMock.mock.calls[0][1].headers).get("Authorization")).toBe(
        "Bearer token-1"
      );
    });

    it("再発行は本人確認の認証レスポンスを POST で送り、発行したコードを返す", async () => {
      fetchMock.mockResolvedValueOnce(makeResponse({ recoveryCodes: ["ABCD-EFGH-JKMN-PQRS"] }));

      const actual = await client.regenerateRecoveryCodes("testuser1", '{"id":"reauth"}');

      expect(actual).toEqual(["ABCD-EFGH-JKMN-PQRS"]);
      expect(fetchMock.mock.calls[0][1].method).toBe("POST");
      expect(JSON.parse(fetchMock.mock.calls[0][1].body)).toEqual({
        credential: '{"id":"reauth"}',
      });
    });

    it("再発行で 403 の場合は status 付きの ApiError を投げる", async () => {
      fetchMock.mockResolvedValueOnce(
        makeResponse({ errorMessage: "パスキーによる本人確認に失敗しました。" }, { status: 403 })
      );

      await expect(client.regenerateRecoveryCodes("testuser1", "{}")).rejects.toMatchObject({
        status: 403,
      });
    });
  });
});
