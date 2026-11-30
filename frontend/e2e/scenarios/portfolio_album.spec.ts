import path from "path";
import { test, expect, type Page } from "@playwright/test";
import { expectNoAccessibilityViolations } from "../fixtures/a11y";
import { generateTestAccountId, registerAndLogin } from "../fixtures/auth";
import { fillStable } from "../fixtures/form";

const PHOTO_1 = path.join(__dirname, "../fixtures/images/e2e-photo-1.png");
const PHOTO_2 = path.join(__dirname, "../fixtures/images/e2e-photo-2.png");

/**
 * 見開きに表示しているページ番号（1始まり）を取得する
 *
 * @param page ページ
 * @returns 表示しているページ番号
 */
async function visiblePageNumbers(page: Page): Promise<string[]> {
  return page
    .getByTestId("album-spread")
    .getByTestId("album-page")
    .evaluateAll((elements) => elements.map((element) => element.getAttribute("data-page") ?? ""));
}

test.describe("アルバム型のポートフォリオ", () => {
  test("額縁テンプレートを選んでページを追加したアルバムを公開すると、公開ページでボタン・キー・ドラッグでページを捲れること", async ({
    page,
    browser,
  }, testInfo) => {
    // 写真の枚数・額縁テンプレートの有無を前提にするため、共有の workerPage ではなく使い捨てのアカウントを使う
    const accountId = generateTestAccountId(testInfo.workerIndex);
    const templateName = "E2E1枚組";
    const theme = "E2Eアルバム";
    const message = "E2E最後のページ";
    let editUrl = "";

    await test.step("アカウント登録・ログインし、写真を2枚アップロードする", async () => {
      await registerAndLogin(page, accountId, "E2E Album User");
      await page.goto(`/photo/${accountId}/photo_setting`);
      await expect(page.getByTestId("image-input")).toBeAttached();
      await page.getByTestId("image-input").setInputFiles([PHOTO_1, PHOTO_2]);
      await expect(page.getByTestId("image-preview-item-1")).toBeVisible();
      await page.getByTestId("japanese-title-input").fill("E2Eアルバム写真");
      await page.getByTestId("submit-button").click();
      await expect(page.getByTestId("success-modal")).toBeVisible({ timeout: 10000 });
      await page.getByRole("button", { name: "閉じる" }).click();
      await expect(page).toHaveURL(new RegExp(`/photo/${accountId}/photo_list$`), { timeout: 10000 });
    });

    await test.step("写真枠1つ・メッセージ枠1つの額縁テンプレートを登録する", async () => {
      await page.goto(`/${accountId}/portfolio_setting/frame_templates/edit`);
      await expect(page.getByRole("heading", { name: "額縁テンプレート作成" })).toBeVisible({
        timeout: 10000,
      });
      await fillStable(page.locator("#frame-template-name"), templateName);
      // 既定の写真枠3つのうち2つを削除し、1枚組にする
      for (const name of ["写真枠3", "写真枠2"]) {
        await page.getByRole("button", { name }).focus();
        await page.keyboard.press("Delete");
      }
      await expect(page.getByTestId("frame-element-count")).toContainText("写真枠 1/30");
      const resultDialog = page.getByTestId("frame-template-result-dialog");
      await page.getByRole("button", { name: "登録する" }).click();
      await expect(resultDialog).toContainText("額縁テンプレートを登録しました。", { timeout: 10000 });
      await resultDialog.getByRole("button", { name: "閉じる" }).click();
    });

    await test.step("アルバム型のポートフォリオに2ページ追加し、写真2枚とメッセージを当てはめて公開する", async () => {
      await page.goto(`/${accountId}/portfolio_setting/edit`);
      await fillStable(page.locator("#portfolio-theme"), theme);
      await page.getByRole("radio", { name: "アルバム" }).check();
      await expect(page.getByRole("combobox", { name: "追加するページの額縁テンプレート" })).toBeVisible({
        timeout: 10000,
      });
      // 2枚の写真に合わせ、写真枠のあるページを2ページ追加する
      await page.getByRole("button", { name: "＋ページを追加" }).click();
      await page.getByRole("button", { name: "＋ページを追加" }).click();
      await expect(page.getByTestId("album-page-item")).toHaveCount(2);
      await expect(page.getByTestId("album-page-count")).toContainText("2 / 100ページ");
      await expect(page.getByTestId("album-page-photos").nth(1)).toHaveText("写真2枚目を当てはめます");
      await page.getByRole("textbox", { name: "2ページ目のメッセージ1" }).fill(message);

      await page.getByRole("button", { name: "写真を選択" }).click();
      const dialog = page.getByTestId("photo-picker-dialog");
      // 未選択の写真（上段）を押すと選択済み（下段）へ移るため、先頭を2回選ぶ
      const photoButtons = dialog.getByTestId("photo-picker-unselected").getByRole("button", {
        name: /^写真\d+.*を選択$/,
      });
      await expect(photoButtons).toHaveCount(2, { timeout: 10000 });
      await photoButtons.nth(0).click();
      await photoButtons.nth(0).click();
      await dialog.getByRole("button", { name: "完了" }).click();
      await expect(page.getByTestId("album-photo-count")).toHaveText("全ページの写真枠 2枠 / 写真 2枚");

      const resultDialog = page.getByTestId("portfolio-result-dialog");
      await page.getByRole("button", { name: "下書きとして登録" }).click();
      await expect(resultDialog).toContainText("ポートフォリオを登録しました。", { timeout: 10000 });
      await resultDialog.getByRole("button", { name: "閉じる" }).click();
      await page.getByRole("button", { name: "公開する" }).click();
      await expect(resultDialog).toContainText("ポートフォリオを公開しました。", { timeout: 10000 });
      await resultDialog.getByRole("button", { name: "閉じる" }).click();
      editUrl = page.url();
    });

    const portfolioNo = new URL(editUrl).searchParams.get("portfolioNo");
    // 未ログインの閲覧者として、別のブラウザコンテキストで公開ページを開く
    const visitorContext = await browser.newContext({ baseURL: testInfo.project.use.baseURL });
    const visitor = await visitorContext.newPage();
    // 横長の見開きで見せる PC 向けの画面幅にする
    await visitor.setViewportSize({ width: 1280, height: 900 });

    try {
      const indicator = visitor.getByTestId("album-page-indicator");
      const spread = visitor.getByTestId("album-spread");

      await test.step("未ログインで公開ページを開くと、最初の見開きの右に1ページ目が表示される", async () => {
        await visitor.goto(`/portfolio/${accountId}/${portfolioNo}`);
        await expect(visitor.getByRole("heading", { level: 1, name: theme })).toBeVisible({ timeout: 10000 });
        await expect(indicator).toHaveText("1ページ目 / 全2ページ");
        expect(await visiblePageNumbers(visitor)).toEqual(["1"]);
        await expect(visitor.getByRole("button", { name: "前のページ" })).toBeDisabled();

        // 署名付きURLの画像が実際に読み込めていること（naturalWidth が 0 なら読み込みに失敗している）
        const image = spread.locator("img").first();
        await expect
          .poll(() => image.evaluate((img: HTMLImageElement) => img.complete && img.naturalWidth > 0), {
            timeout: 10000,
          })
          .toBe(true);
      });

      await test.step("＞ボタンで捲ると、捲っている紙が回転した後に2ページ目が左に表示される", async () => {
        await visitor.getByRole("button", { name: "次のページ" }).click();
        await expect(visitor.getByTestId("album-leaf")).toBeVisible();
        await expect(indicator).toHaveText("2ページ目 / 全2ページ", { timeout: 5000 });
        await expect(visitor.getByTestId("album-leaf")).toHaveCount(0);
        expect(await visiblePageNumbers(visitor)).toEqual(["2"]);
        await expect(spread.getByText(message)).toBeVisible();
        await expect(visitor.getByRole("button", { name: "次のページ" })).toBeDisabled();
      });

      await test.step("←キーで前の見開きへ戻る", async () => {
        await visitor.keyboard.press("ArrowLeft");
        await expect(indicator).toHaveText("1ページ目 / 全2ページ", { timeout: 5000 });
      });

      await test.step("右ページを少しだけ左へドラッグして離すと、捲らずに元に戻る", async () => {
        const box = await spread.boundingBox();
        if (!box) throw new Error("見開きが表示されていません");
        const y = box.y + box.height / 2;
        const startX = box.x + box.width * 0.9;
        await visitor.mouse.move(startX, y);
        await visitor.mouse.down();
        await visitor.mouse.move(startX - box.width * 0.1, y, { steps: 5 });
        // ドラッグ中は、捲っている紙がドラッグした量だけ傾いて表示される
        await expect(visitor.getByTestId("album-leaf")).toHaveCSS("transform", /matrix3d/);
        await visitor.mouse.up();
        await expect(visitor.getByTestId("album-leaf")).toHaveCount(0, { timeout: 5000 });
        await expect(indicator).toHaveText("1ページ目 / 全2ページ");
      });

      await test.step("右ページを左ページまでドラッグして離すと、捲り切って次の見開きを表示する", async () => {
        const box = await spread.boundingBox();
        if (!box) throw new Error("見開きが表示されていません");
        const y = box.y + box.height / 2;
        const startX = box.x + box.width * 0.9;
        await visitor.mouse.move(startX, y);
        await visitor.mouse.down();
        await visitor.mouse.move(box.x + box.width * 0.3, y, { steps: 10 });
        await visitor.mouse.up();
        await expect(indicator).toHaveText("2ページ目 / 全2ページ", { timeout: 5000 });
      });

      await test.step("公開ページにアクセシビリティ違反がない", async () => {
        if (testInfo.project.name === "chromium") {
          await expectNoAccessibilityViolations(visitor);
        }
      });
    } finally {
      await visitorContext.close();
    }
  });
});
