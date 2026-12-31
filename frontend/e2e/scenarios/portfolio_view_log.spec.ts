import path from "path";
import { Client } from "pg";
import { test, expect, type Page } from "@playwright/test";
import { generateTestAccountId, registerAndLogin } from "../fixtures/auth";
import { DB_CONFIG } from "../fixtures/db";
import { fillStable } from "../fixtures/form";

const PHOTO_1 = path.join(__dirname, "../fixtures/images/e2e-photo-1.png");
const PHOTO_2 = path.join(__dirname, "../fixtures/images/e2e-photo-2.png");

type ViewLogRow = { account_no: string; referer: string; ip_address: string };

/**
 * 指定アカウントの指定ポートフォリオの閲覧ログを、記録順に取得する
 *
 * 閲覧ログは画面に表示されないため、DBを直接参照して検証する。
 */
async function selectViewLogs(accountId: string, portfolioNo: string): Promise<ViewLogRow[]> {
  const client = new Client(DB_CONFIG);
  await client.connect();
  try {
    const result = await client.query<ViewLogRow>(
      `SELECT v.account_no, v.referer, v.ip_address
         FROM photo.portfolio_view_log v
         JOIN common.account a ON a.account_no = v.portfolio_account_no
        WHERE a.account_id = $1 AND v.portfolio_no = $2
        ORDER BY v.portfolio_view_log_no`,
      [accountId, Number(portfolioNo)]
    );
    return result.rows;
  } finally {
    await client.end();
  }
}

/** アカウントIDからアカウント番号を取得する */
async function selectAccountNo(accountId: string): Promise<string> {
  const client = new Client(DB_CONFIG);
  await client.connect();
  try {
    const result = await client.query<{ account_no: string }>(
      "SELECT account_no FROM common.account WHERE account_id = $1",
      [accountId]
    );
    return result.rows[0].account_no;
  } finally {
    await client.end();
  }
}

/** 公開ページを開き、本文の表示（＝閲覧記録のクライアントコンポーネントのマウント）まで待つ */
async function openPublicPage(page: Page, url: string, theme: string, referer?: string) {
  await page.goto(url, referer ? { referer } : undefined);
  await expect(page.getByRole("heading", { level: 1, name: theme })).toBeVisible({ timeout: 10000 });
}

test.describe("ポートフォリオの閲覧ログ", () => {
  test("公開ページの閲覧が、未ログイン・ログイン中の別アカウントの閲覧者ごとに記録され、所有者本人の閲覧は記録されないこと", async ({
    page,
    browser,
  }, testInfo) => {
    // ポートフォリオの閲覧件数を前提にするため、共有の workerPage ではなく使い捨てのアカウントを使う
    const ownerId = generateTestAccountId(testInfo.workerIndex);
    const viewerId = generateTestAccountId(testInfo.workerIndex);
    const theme = "E2E閲覧ログ";
    let portfolioNo = "";

    await test.step("所有者がアカウント登録・ログインし、写真を2枚アップロードする", async () => {
      await registerAndLogin(page, ownerId, "E2E View Log Owner");
      await page.goto(`/photo/${ownerId}/photo_setting`);
      await expect(page.getByTestId("image-input")).toBeAttached();
      await page.getByTestId("image-input").setInputFiles([PHOTO_1, PHOTO_2]);
      await expect(page.getByTestId("image-preview-item-1")).toBeVisible();
      await page.getByTestId("japanese-title-input").fill("E2E閲覧ログ写真");
      await page.getByTestId("submit-button").click();
      await expect(page.getByTestId("success-modal")).toBeVisible({ timeout: 10000 });
      await page.getByRole("button", { name: "閉じる" }).click();
      await expect(page).toHaveURL(new RegExp(`/photo/${ownerId}/photo_list$`), { timeout: 10000 });
    });

    await test.step("グリッド型（2枚均等の1行）のポートフォリオを作成して公開する", async () => {
      await page.goto(`/${ownerId}/portfolio_setting/edit`);
      await fillStable(page.locator("#portfolio-theme"), theme);
      await page.getByRole("radio", { name: "グリッド" }).check();

      await page.getByRole("button", { name: "写真を選択" }).click();
      const dialog = page.getByTestId("photo-picker-dialog");
      // 未選択の写真（上段）を押すと選択済み（下段）へ移るため、先頭を2回選ぶ
      const photoButtons = dialog.getByTestId("photo-picker-unselected").getByRole("button", {
        name: /^写真\d+.*を選択$/,
      });
      await expect(photoButtons).toHaveCount(2, { timeout: 10000 });
      await photoButtons.nth(0).click();
      await photoButtons.nth(0).click();
      await expect(dialog.getByTestId("photo-picker-selected").getByRole("button")).toHaveCount(2);
      await dialog.getByRole("button", { name: "完了" }).click();
      await page.getByRole("button", { name: "行を追加" }).click();

      const resultDialog = page.getByTestId("portfolio-result-dialog");
      await page.getByRole("button", { name: "下書きとして登録" }).click();
      await expect(resultDialog).toContainText("ポートフォリオを登録しました。", { timeout: 10000 });
      await resultDialog.getByRole("button", { name: "閉じる" }).click();
      await page.getByRole("button", { name: "公開する" }).click();
      await expect(resultDialog).toContainText("ポートフォリオを公開しました。", { timeout: 10000 });
      await resultDialog.getByRole("button", { name: "閉じる" }).click();
      portfolioNo = new URL(page.url()).searchParams.get("portfolioNo") ?? "";
      expect(portfolioNo).not.toBe("");
    });

    const publicUrl = `/portfolio/${ownerId}/${portfolioNo}`;

    await test.step("所有者本人が公開ページを開いても、閲覧ログは記録されない", async () => {
      await openPublicPage(page, publicUrl, theme);
      // 記録しないこと（＝何も起きないこと）の確認のため、リクエストの完了を待ってから件数を見る
      await page.waitForLoadState("networkidle");
      expect(await selectViewLogs(ownerId, portfolioNo)).toHaveLength(0);
    });

    const anonymousContext = await browser.newContext({ baseURL: testInfo.project.use.baseURL });
    const viewerContext = await browser.newContext({ baseURL: testInfo.project.use.baseURL });
    try {
      await test.step("未ログインで外部サイトから公開ページを開くと、閲覧者0・遷移元（オリジン）付きで記録される", async () => {
        const anonymous = await anonymousContext.newPage();
        await openPublicPage(anonymous, publicUrl, theme, "https://example.com/from-sns");

        await expect.poll(() => selectViewLogs(ownerId, portfolioNo), { timeout: 10000 }).toHaveLength(1);
        const [log] = await selectViewLogs(ownerId, portfolioNo);
        expect(log.account_no).toBe("0");
        // 遷移元はオリジンだけに正規化して記録する（パス・クエリ文字列は保存しない）
        expect(log.referer).toBe("https://example.com");
        expect(log.ip_address).not.toBe("");
      });

      await test.step("別のアカウントでログインして公開ページを開くと、閲覧者のアカウント番号付きで記録される", async () => {
        const viewer = await viewerContext.newPage();
        await registerAndLogin(viewer, viewerId, "E2E View Log Viewer");
        await openPublicPage(viewer, publicUrl, theme);

        await expect.poll(() => selectViewLogs(ownerId, portfolioNo), { timeout: 10000 }).toHaveLength(2);
        const logs = await selectViewLogs(ownerId, portfolioNo);
        expect(logs[1].account_no).toBe(await selectAccountNo(viewerId));
      });
    } finally {
      await anonymousContext.close();
      await viewerContext.close();
    }
  });
});
