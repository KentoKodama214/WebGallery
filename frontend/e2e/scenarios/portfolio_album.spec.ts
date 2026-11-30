import fs from "fs";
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
  test("額縁テンプレートを選んでページを追加したアルバムを公開すると、公開ページで額縁を適用した表紙から額縁を適用した裏表紙まで、ボタン・キー・ドラッグでページを捲れること", async ({
    page,
    browser,
  }, testInfo) => {
    // 写真の枚数・額縁テンプレートの有無を前提にするため、共有の workerPage ではなく使い捨てのアカウントを使う
    const accountId = generateTestAccountId(testInfo.workerIndex);
    const templateName = "E2E1枚組";
    const theme = "E2Eアルバム";
    const description = "E2E表紙の説明文";
    const message = "E2E最後のページ";
    const backCoverMessage = "E2E裏表紙の文面";
    let editUrl = "";

    await test.step("アカウント登録・ログインし、写真を4枚アップロードする", async () => {
      await registerAndLogin(page, accountId, "E2E Album User");
      await page.goto(`/photo/${accountId}/photo_setting`);
      await expect(page.getByTestId("image-input")).toBeAttached();
      // 表紙・2ページ・裏表紙の4枚。3枚目・4枚目は1枚目・2枚目と同じ画像を別のファイル名で送る
      // （Playwright はファイルのパスと内容の指定を混在できないため、すべて内容で渡す）
      const file = (name: string, filePath: string) => ({
        name,
        mimeType: "image/png",
        buffer: fs.readFileSync(filePath),
      });
      await page
        .getByTestId("image-input")
        .setInputFiles([
          file("e2e-photo-1.png", PHOTO_1),
          file("e2e-photo-2.png", PHOTO_2),
          file("e2e-photo-3.png", PHOTO_1),
          file("e2e-photo-4.png", PHOTO_2),
        ]);
      await expect(page.getByTestId("image-preview-item-3")).toBeVisible();
      await page.getByTestId("japanese-title-input").fill("E2Eアルバム写真");
      await page.getByTestId("submit-button").click();
      await expect(page.getByTestId("success-modal")).toBeVisible({ timeout: 10000 });
      await page.getByRole("button", { name: "閉じる" }).click();
      await expect(page).toHaveURL(new RegExp(`/photo/${accountId}/photo_list$`), { timeout: 10000 });
    });

    await test.step("写真枠1つ・メッセージ枠2つの額縁テンプレートを登録する", async () => {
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
      // 表紙でテーマ・説明文を表示できるよう、メッセージ枠を2つにする
      await page.getByRole("button", { name: "＋メッセージ枠" }).click();
      await expect(page.getByTestId("frame-element-count")).toContainText("メッセージ枠 2/10");
      const resultDialog = page.getByTestId("frame-template-result-dialog");
      await page.getByRole("button", { name: "登録する" }).click();
      await expect(resultDialog).toContainText("額縁テンプレートを登録しました。", { timeout: 10000 });
      await resultDialog.getByRole("button", { name: "閉じる" }).click();
    });

    await test.step("アルバム型のポートフォリオの表紙・裏表紙に額縁を適用して2ページ追加し、写真4枚とメッセージを当てはめて公開する", async () => {
      await page.goto(`/${accountId}/portfolio_setting/edit`);
      await fillStable(page.locator("#portfolio-theme"), theme);
      await page.locator("#portfolio-description").fill(description);
      await page.getByRole("radio", { name: "アルバム" }).check();
      await expect(page.getByRole("combobox", { name: "追加するページの額縁テンプレート" })).toBeVisible({
        timeout: 10000,
      });
      // 表紙に額縁を適用する（1つ目・2つ目のメッセージ枠にはテーマ・説明文を表示する）
      await page.getByRole("button", { name: "表紙に適用", exact: true }).click();
      await expect(page.getByTestId("album-cover-photos")).toHaveText("写真1枚目を当てはめます");
      await expect(page.getByTestId("album-cover-editor")).toContainText("メッセージ2：説明文を表示します");
      // 表紙の続きの写真に合わせ、写真枠のあるページを2ページ追加する
      await page.getByRole("button", { name: "＋ページを追加" }).click();
      await page.getByRole("button", { name: "＋ページを追加" }).click();
      await expect(page.getByTestId("album-page-item")).toHaveCount(2);
      await expect(page.getByTestId("album-page-count")).toContainText("2 / 100ページ");
      await expect(page.getByTestId("album-page-photos").nth(1)).toHaveText("写真3枚目を当てはめます");
      await page.getByRole("textbox", { name: "2ページ目のメッセージ1" }).fill(message);
      // 裏表紙に額縁を適用する（写真は最後のページの続きから当てはめ、メッセージ枠には入力した文面を表示する）
      await page.getByRole("button", { name: "裏表紙に適用" }).click();
      await expect(page.getByTestId("album-back-cover-photos")).toHaveText("写真4枚目を当てはめます");
      await page.getByRole("textbox", { name: "裏表紙のメッセージ1" }).fill(backCoverMessage);

      await page.getByRole("button", { name: "写真を選択" }).click();
      const dialog = page.getByTestId("photo-picker-dialog");
      // 未選択の写真（上段）を押すと選択済み（下段）へ移るため、先頭を3回選ぶ
      const photoButtons = dialog.getByTestId("photo-picker-unselected").getByRole("button", {
        name: /^写真\d+.*を選択$/,
      });
      await expect(photoButtons).toHaveCount(4, { timeout: 10000 });
      for (let i = 0; i < 4; i++) await photoButtons.nth(0).click();
      await dialog.getByRole("button", { name: "完了" }).click();
      await expect(page.getByTestId("album-photo-count")).toHaveText(
        "表紙・全ページ・裏表紙の写真枠 4枠 / 写真 4枚"
      );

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

      await test.step("未ログインで公開ページを開くと、額縁に写真とテーマ・説明文を配置した表紙だけが表示され、見出しの説明文・タグは表示されない", async () => {
        await visitor.goto(`/portfolio/${accountId}/${portfolioNo}`);
        const cover = visitor.getByRole("group", { name: "表紙" });
        await expect(cover).toBeVisible({ timeout: 10000 });
        // 額縁を適用したため、既定の表紙ではなく額縁を表示する
        await expect(cover.getByTestId("album-cover")).toHaveCount(0);
        await expect(cover.getByText(theme)).toBeVisible();
        await expect(cover.getByText(description)).toBeVisible();
        const coverImage = cover.locator("img");
        await expect(coverImage).toHaveCount(1);
        await expect
          .poll(() => coverImage.evaluate((img: HTMLImageElement) => img.complete && img.naturalWidth > 0), {
            timeout: 10000,
          })
          .toBe(true);
        await expect(indicator).toHaveText("表紙 / 全2ページ");
        expect(await visiblePageNumbers(visitor)).toEqual([]);
        // ページ（A4縦）より横長の額縁は、余白を作らずページの横幅いっぱいに、上下の中央に配置する
        const coverBox = await cover.boundingBox();
        const frameBox = await cover.getByRole("img", { name: /^表紙/ }).boundingBox();
        if (!coverBox || !frameBox) throw new Error("表紙が表示されていません");
        expect(Math.abs(frameBox.width - coverBox.width)).toBeLessThan(1);
        expect(
          Math.abs(frameBox.y - coverBox.y - (coverBox.y + coverBox.height - (frameBox.y + frameBox.height)))
        ).toBeLessThan(1);
        await expect(visitor.getByRole("button", { name: "前のページ" })).toBeDisabled();
        // テーマは読み上げ用の見出しにだけ残し、説明文は表紙の外に表示しない
        await expect(visitor.getByRole("heading", { level: 1, name: theme })).toHaveClass(/sr-only/);
        await expect(visitor.getByText(description)).toHaveCount(1);
        await expect(visitor.getByRole("list", { name: "タグ" })).toHaveCount(0);
      });

      await test.step("＞ボタンで表紙を捲ると、捲っている紙が回転した後に、左に表紙の裏・右に1ページ目が表示される", async () => {
        await visitor.getByRole("button", { name: "次のページ" }).click();
        await expect(visitor.getByTestId("album-leaf")).toBeVisible();
        await expect(indicator).toHaveText("1ページ目 / 全2ページ", { timeout: 5000 });
        await expect(visitor.getByTestId("album-leaf")).toHaveCount(0);
        expect(await visiblePageNumbers(visitor)).toEqual(["1"]);
        await expect(spread.getByTestId("album-cover-back")).toBeVisible();

        // 署名付きURLの画像が実際に読み込めていること（naturalWidth が 0 なら読み込みに失敗している）
        const image = spread.locator("img").first();
        await expect
          .poll(() => image.evaluate((img: HTMLImageElement) => img.complete && img.naturalWidth > 0), {
            timeout: 10000,
          })
          .toBe(true);
      });

      await test.step("→キーで捲ると、2ページ目が左に表示される", async () => {
        await visitor.keyboard.press("ArrowRight");
        await expect(indicator).toHaveText("2ページ目 / 全2ページ", { timeout: 5000 });
        expect(await visiblePageNumbers(visitor)).toEqual(["2"]);
        await expect(spread.getByText(message)).toBeVisible();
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

      await test.step("最後のページの後に捲ると、額縁に写真と文面を配置した裏表紙が左に表示され、それ以上は捲れない", async () => {
        await visitor.keyboard.press("ArrowRight");
        await expect(indicator).toHaveText("裏表紙 / 全2ページ", { timeout: 5000 });
        const backCover = visitor.getByRole("group", { name: "裏表紙" });
        await expect(backCover).toBeVisible();
        // 額縁を適用したため、既定の裏表紙ではなく額縁を表示する
        await expect(backCover.getByTestId("album-back-cover")).toHaveCount(0);
        await expect(backCover.getByText(backCoverMessage)).toBeVisible();
        const backCoverImage = backCover.locator("img");
        await expect(backCoverImage).toHaveCount(1);
        await expect
          .poll(() => backCoverImage.evaluate((img: HTMLImageElement) => img.complete && img.naturalWidth > 0), {
            timeout: 10000,
          })
          .toBe(true);
        expect(await visiblePageNumbers(visitor)).toEqual([]);
        await expect(visitor.getByRole("button", { name: "次のページ" })).toBeDisabled();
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
