import { test, expect } from "@playwright/test";
import { test as adminTest, expect as adminExpect } from "../fixtures/admin";
import { expectNoAccessibilityViolations } from "../fixtures/a11y";

test.describe("管理者用アクセス解析ページ", () => {
  test("未ログイン状態では /login へ誘導されること", async ({ page }) => {
    await page.goto("/admin/view_statistics");

    // 他の管理者ページと同様に <AuthGuard> で退避させる
    await expect(page).toHaveURL(/\/login(\?|$)/, { timeout: 10000 });
  });
});

adminTest.describe("管理者用アクセス解析ページ（管理者ログイン済み）", () => {
  adminTest("見出し・集計対象・期間・4つのグラフの見出しが表示されること", async ({
    adminPage: page,
  }) => {
    await page.goto("/admin/view_statistics");

    await adminExpect(page).toHaveTitle(/アクセス解析/);
    await adminExpect(page.getByRole("heading", { name: "アクセス解析", level: 1 })).toBeVisible({
      timeout: 10000,
    });
    await adminExpect(page.getByText("管理者権限がありません")).toHaveCount(0);
    await adminExpect(page.getByRole("button", { name: "写真詳細" })).toHaveAttribute(
      "aria-pressed",
      "true"
    );
    await adminExpect(page.getByLabel("開始日")).toBeVisible();
    await adminExpect(page.getByLabel("終了日")).toBeVisible();
    await adminExpect(page.getByRole("heading", { name: "写真ごとの閲覧数（上位100件）" })).toBeVisible({
      timeout: 10000,
    });
    await adminExpect(page.getByRole("heading", { name: "アカウントごとの閲覧数（上位100件）" })).toBeVisible();
    await adminExpect(
      page.getByRole("heading", { name: "アカウントごとの写真別の閲覧数（上位100件）" })
    ).toBeVisible();
    await adminExpect(page.getByRole("heading", { name: "国ごとの閲覧数" })).toBeVisible();

    await page.getByRole("button", { name: "ポートフォリオ" }).click();
    await adminExpect(
      page.getByRole("heading", { name: "ポートフォリオごとの閲覧数（上位100件）" })
    ).toBeVisible({ timeout: 10000 });
  });

  adminTest("開始日が終了日より後の場合、エラーを表示すること", async ({ adminPage: page }) => {
    await page.goto("/admin/view_statistics");
    await adminExpect(page.getByRole("heading", { name: "国ごとの閲覧数" })).toBeVisible({
      timeout: 10000,
    });

    await page.getByLabel("開始日").fill("2026-12-31");
    await page.getByLabel("終了日").fill("2026-12-01");
    await page.getByRole("button", { name: "集計" }).click();

    await adminExpect(page.getByText("開始日は終了日以前の日付を入力してください")).toBeVisible();
  });

  adminTest("アクセシビリティ違反がないこと", async ({ adminPage: page }, testInfo) => {
    adminTest.skip(
      testInfo.project.name !== "chromium",
      "a11y検証はchromiumプロジェクトのみで実施する"
    );
    await page.goto("/admin/view_statistics");

    await adminExpect(page.getByRole("heading", { name: "国ごとの閲覧数" })).toBeVisible({
      timeout: 10000,
    });

    // color-contrast は共通フッター（© 表記）に既存の違反があり、解消にはアプリ共通の配色変更が必要なため、
    // 他の管理者ページと同様に本検証の対象外とする（本ページ固有の要素には違反がないことを確認済み）
    await expectNoAccessibilityViolations(page, { disableRules: ["color-contrast"] });
  });
});
