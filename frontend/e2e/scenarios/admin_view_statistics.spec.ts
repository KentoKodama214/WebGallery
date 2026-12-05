import path from "path";
import { Client } from "pg";
import { test, expect } from "../fixtures/admin";
import { generateTestAccountId, registerAndLogin } from "../fixtures/auth";
import { DB_CONFIG } from "../fixtures/db";

const PHOTO_1 = path.join(__dirname, "../fixtures/images/e2e-photo-1.png");

/** 指定アカウントの写真詳細閲覧ログの件数を取得する（閲覧ログは画面に表示されないため、DBを直接参照する） */
async function countPhotoViewLogs(accountId: string): Promise<number> {
  const client = new Client(DB_CONFIG);
  await client.connect();
  try {
    const result = await client.query<{ count: string }>(
      `SELECT COUNT(*) AS count
         FROM photo.photo_view_log v
         JOIN common.account a ON a.account_no = v.photo_account_no
        WHERE a.account_id = $1`,
      [accountId]
    );
    return Number(result.rows[0].count);
  } finally {
    await client.end();
  }
}

test.describe("管理者用アクセス解析", () => {
  test("未ログインで写真詳細を閲覧すると、管理者のアクセス解析の写真ごと・アカウントごとの閲覧数に反映されること", async ({
    browser,
    adminPage,
  }, testInfo) => {
    // 閲覧件数を前提にするため、共有の workerPage ではなく使い捨てのアカウントを使う
    const ownerId = generateTestAccountId(testInfo.workerIndex);
    const title = `E2Eアクセス解析${ownerId}`;
    const ownerContext = await browser.newContext({ baseURL: testInfo.project.use.baseURL });
    const anonymousContext = await browser.newContext({ baseURL: testInfo.project.use.baseURL });
    try {
      await test.step("所有者がアカウント登録・ログインし、写真を1枚アップロードする", async () => {
        const page = await ownerContext.newPage();
        await registerAndLogin(page, ownerId, "E2E Statistics Owner");
        await page.goto(`/photo/${ownerId}/photo_setting`);
        await expect(page.getByTestId("image-input")).toBeAttached();
        await page.getByTestId("image-input").setInputFiles([PHOTO_1]);
        await expect(page.getByTestId("image-preview-item-0")).toBeVisible();
        await page.getByTestId("japanese-title-input").fill(title);
        await page.getByTestId("submit-button").click();
        await expect(page.getByTestId("success-modal")).toBeVisible({ timeout: 10000 });
      });

      await test.step("未ログインで写真詳細を開くと、閲覧ログが記録される", async () => {
        const anonymous = await anonymousContext.newPage();
        await anonymous.goto(`/photo/${ownerId}/photo_detail?photoNo=1`);
        await expect(anonymous.getByText(title).first()).toBeVisible({ timeout: 10000 });
        await expect.poll(() => countPhotoViewLogs(ownerId), { timeout: 10000 }).toBe(1);
      });

      await test.step("管理者のアクセス解析（初期表示は今日を含む直近30日）に、写真とアカウントの閲覧数が表示される", async () => {
        await adminPage.goto("/admin/view_statistics");

        const itemRanking = adminPage.getByTestId("item-ranking");
        const itemRow = itemRanking.getByRole("listitem").filter({ hasText: title });
        await expect(itemRow).toBeVisible({ timeout: 10000 });
        await expect(itemRow).toContainText(`@${ownerId}`);
        await expect(itemRow).toContainText("1");

        const accountRow = adminPage
          .getByTestId("account-ranking")
          .getByRole("listitem")
          .filter({ hasText: `@${ownerId}` });
        await expect(accountRow).toBeVisible();

        const breakdownRow = adminPage
          .getByTestId("account-item-breakdown")
          .getByRole("listitem")
          .filter({ hasText: `@${ownerId}` })
          .first();
        await expect(breakdownRow).toContainText(title);
      });

      await test.step("写真のテーマから写真詳細ページを、アカウント名から写真一覧ページを新しいタブで開ける", async () => {
        const itemRow = adminPage.getByTestId("item-ranking").getByRole("listitem").filter({ hasText: title });
        const [detailPage] = await Promise.all([
          adminPage.context().waitForEvent("page"),
          itemRow.getByRole("link", { name: `${title}（新しいタブで開く）` }).click(),
        ]);
        await expect(detailPage).toHaveURL(new RegExp(`/photo/${ownerId}/photo_detail\\?photoNo=1$`));
        await expect(detailPage.getByText(title).first()).toBeVisible({ timeout: 10000 });
        await detailPage.close();

        const accountRow = adminPage
          .getByTestId("account-ranking")
          .getByRole("listitem")
          .filter({ hasText: `@${ownerId}` });
        const [listPage] = await Promise.all([
          adminPage.context().waitForEvent("page"),
          accountRow.getByRole("link", { name: /（新しいタブで開く）$/ }).click(),
        ]);
        await expect(listPage).toHaveURL(new RegExp(`/photo/${ownerId}/photo_list$`));
        await listPage.close();
      });
    } finally {
      await ownerContext.close();
      await anonymousContext.close();
    }
  });
});
