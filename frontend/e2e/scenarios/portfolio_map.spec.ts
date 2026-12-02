import fs from "fs";
import path from "path";
import { test, expect, type Page } from "@playwright/test";
import { expectNoAccessibilityViolations } from "../fixtures/a11y";
import { generateTestAccountId, registerAndLogin } from "../fixtures/auth";
import { fillStable } from "../fixtures/form";

const PHOTO_1 = path.join(__dirname, "../fixtures/images/e2e-photo-1.png");

/** 撮影場所の設定 */
interface LocationInput {
  /** 管理名・表示名 */
  name: string;
  latitude: string;
  longitude: string;
  /** 位置情報を公開するか */
  isPublic: boolean;
}

/** 撮影日時・キャプションの設定 */
interface PhotoDetailsInput {
  /** 撮影日時（datetime-local の値。例：2024-03-15T10:30） */
  photoAt: string;
  caption: string;
}

/** 地図のパネルで省略して表示されるキャプション（30文字を超える） */
const LONG_CAPTION = "金色に輝く舎利殿が池に映り込む、雪の朝にだけ見られる景色を撮影しました。";

/**
 * 写真を1枚アップロードする（撮影場所を指定した場合は、新規ロケーションとして登録する）
 *
 * 緯度・経度は地図のクリックではなく入力欄へ直接入力する（地図のクリック位置に依存させないため）。
 * 同じファイル名の写真は重複として登録できないため、同じ画像を呼び出しごとに別のファイル名で送る
 *
 * @param page ページ
 * @param accountId アカウントID
 * @param fileName 送るファイル名（アカウント内で重複しないもの）
 * @param title 写真のタイトル
 * @param location 撮影場所（未指定の場合は撮影場所なし）
 * @param details 撮影日時・キャプション（未指定の場合は入力しない）
 */
async function uploadPhoto(
  page: Page,
  accountId: string,
  fileName: string,
  title: string,
  location?: LocationInput,
  details?: PhotoDetailsInput
) {
  await page.goto(`/photo/${accountId}/photo_setting`);
  await expect(page.getByTestId("image-input")).toBeAttached();
  await page
    .getByTestId("image-input")
    .setInputFiles({ name: fileName, mimeType: "image/png", buffer: fs.readFileSync(PHOTO_1) });
  await expect(page.getByTestId("image-preview-item-0")).toBeVisible();
  await page.getByTestId("japanese-title-input").fill(title);
  if (location) {
    await page.getByTestId("location-mode-new").check();
    await page.getByTestId("new-location-management-name-input").fill(`${location.name}_管理`);
    await page.getByTestId("new-location-display-name-input").fill(location.name);
    await page.getByTestId("new-location-latitude-input").fill(location.latitude);
    await page.getByTestId("new-location-longitude-input").fill(location.longitude);
    await page.getByTestId("location-public-checkbox").setChecked(location.isPublic);
  }
  if (details) {
    await page.getByTestId("photo-at-input").fill(details.photoAt);
    await page.getByTestId("caption-input").fill(details.caption);
  }
  await page.getByTestId("submit-button").click();
  await expect(page.getByTestId("success-modal")).toBeVisible({ timeout: 10000 });
  await page.getByRole("button", { name: "閉じる" }).click();
  await expect(page).toHaveURL(new RegExp(`/photo/${accountId}/photo_list$`), { timeout: 10000 });
}

test.describe("地図型のポートフォリオ", () => {
  test.describe.configure({ timeout: 120_000 });

  test("編集画面で地図に表示されない写真に警告が表示され、公開すると公開ページの地図のピンから写真を見られること", async ({
    page,
    browser,
  }, testInfo) => {
    // 写真の撮影場所を前提にするため、共有の workerPage ではなく使い捨てのアカウントを使う
    const accountId = generateTestAccountId(testInfo.workerIndex);
    const theme = "E2E撮影地めぐり";
    let editUrl = "";

    await test.step("撮影場所を公開した写真・撮影場所を非公開にした写真・撮影場所のない写真をアップロードする", async () => {
      await registerAndLogin(page, accountId, "E2E Map User");
      await uploadPhoto(page, accountId, "e2e-map-1.png", "E2E公開の写真", {
        name: "E2E金閣寺",
        latitude: "35.0394",
        longitude: "135.7292",
        isPublic: true,
      }, { photoAt: "2024-03-15T10:30", caption: LONG_CAPTION });
      await uploadPhoto(page, accountId, "e2e-map-2.png", "E2E非公開の写真", {
        name: "E2E大阪城",
        latitude: "34.6873",
        longitude: "135.5262",
        isPublic: false,
      });
      await uploadPhoto(page, accountId, "e2e-map-3.png", "E2E撮影場所なしの写真");
    });

    await test.step("地図型を選んで写真を3枚選ぶと、地図に表示されない写真に理由が赤字で表示される", async () => {
      await page.goto(`/${accountId}/portfolio_setting/edit`);
      await fillStable(page.locator("#portfolio-theme"), theme);
      await page.getByRole("radio", { name: "地図" }).check();

      await page.getByRole("button", { name: "写真を選択" }).click();
      const dialog = page.getByTestId("photo-picker-dialog");
      const photoButtons = dialog.getByTestId("photo-picker-unselected").getByRole("button", {
        name: /^写真\d+.*を選択$/,
      });
      await expect(photoButtons).toHaveCount(3, { timeout: 10000 });
      for (let i = 0; i < 3; i++) await photoButtons.nth(0).click();
      await dialog.getByRole("button", { name: "完了" }).click();

      const items = page.getByTestId("portfolio-photo-item");
      await expect(items).toHaveCount(3);
      const privateItem = items.filter({ hasText: "E2E非公開の写真" });
      await expect(privateItem.getByText("位置情報を非公開にしているため、地図に表示されません")).toHaveClass(
        /text-red-700/
      );
      const noLocationItem = items.filter({ hasText: "E2E撮影場所なしの写真" });
      await expect(
        noLocationItem.getByText("緯度・経度が登録されていないため、地図に表示されません")
      ).toHaveClass(/text-red-700/);
      const publicItem = items.filter({ hasText: "E2E公開の写真" });
      await expect(publicItem.getByText(/地図に表示されません/)).toHaveCount(0);
      await expect(page.getByTestId("map-unmappable-count")).toHaveText("2枚の写真は地図に表示されません");
    });

    await test.step("下書きとして登録し、公開する", async () => {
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

    try {
      await test.step("未ログインで公開ページを開くと、位置情報を公開した写真の撮影地にだけピンが立つ", async () => {
        await visitor.goto(`/portfolio/${accountId}/${portfolioNo}`);
        await expect(visitor.getByRole("heading", { level: 1, name: theme })).toBeVisible({ timeout: 10000 });
        const map = visitor.getByTestId("portfolio-map");
        await expect(map).toHaveClass(/leaflet-container/, { timeout: 10000 });
        const markers = map.locator(".leaflet-marker-icon");
        await expect(markers).toHaveCount(1);
        await expect(markers.first()).toHaveAttribute("title", "E2E金閣寺");
        // 位置情報を非公開にした写真の撮影場所の名前は、公開ページのどこにも出さない
        await expect(visitor.getByText("E2E大阪城")).toHaveCount(0);
        // 地図の下に撮影地の一覧は出さない
        await expect(visitor.getByRole("navigation")).toHaveCount(0);
        await expect(visitor.getByText("地図のピンを選ぶと、その場所で撮影した写真を表示します")).toBeVisible();
        // 写真のパネルはピンを選ぶまで地図の右の外に隠れている
        const panel = visitor.getByTestId("map-photo-panel");
        await expect(panel).toHaveAttribute("data-state", "closed");
        await expect(panel).not.toBeInViewport();
      });

      await test.step("地図のピンを選ぶと、地図の右側からパネルが出てその撮影地の写真が表示される", async () => {
        const map = visitor.getByTestId("portfolio-map");
        await map.locator(".leaflet-marker-icon").first().click();
        const panel = visitor.getByRole("complementary", { name: "E2E金閣寺で撮影した写真" });
        await expect(panel).toHaveAttribute("data-state", "open");
        await expect(panel.getByRole("heading", { name: "E2E金閣寺" })).toBeVisible();
        // スライドが終わると、パネルは地図の右端に揃う
        await expect
          .poll(async () => {
            const mapBox = await map.boundingBox();
            const panelBox = await panel.boundingBox();
            return mapBox && panelBox ? Math.round(mapBox.x + mapBox.width - (panelBox.x + panelBox.width)) : null;
          })
          .toBe(0);
        const image = panel.getByRole("img", { name: "E2E公開の写真" });
        await expect(image).toBeVisible();
        await expect
          .poll(() => image.evaluate((img: HTMLImageElement) => img.complete && img.naturalWidth > 0), {
            timeout: 10000,
          })
          .toBe(true);
        await expect(panel.getByTestId("map-photo-list")).toHaveCSS("overflow-y", "auto");
        // 撮影日時と、30文字を超えるキャプションは先頭30文字と「続きを読む」を表示する
        await expect(panel.getByText("撮影日時：2024/03/15 10:30")).toBeVisible();
        const caption = panel.getByTestId("map-photo-caption");
        await expect(caption).toHaveText(`${Array.from(LONG_CAPTION).slice(0, 30).join("")}… 続きを読む`);
        if (testInfo.project.name === "chromium") {
          await expectNoAccessibilityViolations(visitor);
        }
      });

      await test.step("「続きを読む」を押すと、キャプションの全文が表示される", async () => {
        const panel = visitor.getByTestId("map-photo-panel");
        await panel.getByRole("button", { name: "続きを読む" }).click();
        await expect(panel.getByTestId("map-photo-caption")).toHaveText(LONG_CAPTION);
        await expect(panel.getByRole("button", { name: "続きを読む" })).toHaveCount(0);
      });

      await test.step("×ボタンを押すと、パネルが右へスライドして閉じる", async () => {
        const panel = visitor.getByTestId("map-photo-panel");
        await panel.getByRole("button", { name: "閉じる" }).click();
        await expect(panel).toHaveAttribute("data-state", "closed");
        await expect(panel).not.toBeInViewport();
      });
    } finally {
      await visitorContext.close();
    }

    await test.step("地図に表示できる唯一の写真の撮影場所を消すと、地図型のポートフォリオが下書きに戻った旨とリンクが表示される", async () => {
      await page.goto(`/photo/${accountId}/photo_list`);
      const detailLinks = page.locator('a[href*="/photo_detail?photoNo="]');
      await expect(detailLinks).toHaveCount(3, { timeout: 10000 });
      const hrefs = await detailLinks.evaluateAll((links) => links.map((link) => link.getAttribute("href")!));
      // 一覧の並び順に依存しないよう、詳細ページのタイトルで撮影場所を公開した写真を探す
      let found = false;
      for (const href of hrefs) {
        await page.goto(href);
        await expect(page.getByRole("button", { name: "編集" })).toBeVisible({ timeout: 10000 });
        if ((await page.getByText("E2E公開の写真").count()) > 0) {
          found = true;
          break;
        }
      }
      expect(found).toBe(true);

      await page.getByRole("button", { name: "編集" }).click();
      await expect(page).toHaveURL(/photo_setting\?accountNo=\d+&photoNo=\d+/, { timeout: 10000 });
      await expect(page.getByTestId("japanese-title-input")).toHaveValue("E2E公開の写真", { timeout: 10000 });
      await page.getByTestId("location-mode-none").check();
      await page.getByTestId("submit-button").click();

      const modal = page.getByTestId("success-modal");
      await expect(modal).toContainText(
        `地図に表示できる写真がなくなったため、地図型のポートフォリオ（${theme}）を下書きに戻しました。撮影場所を確認して公開してください。`,
        { timeout: 10000 }
      );
      await modal.getByRole("link", { name: theme }).click();
    });

    await test.step("編集画面で下書きに戻ったことを確認でき、地図に表示できる写真がないため公開できない", async () => {
      await expect(page).toHaveURL(new RegExp(`/portfolio_setting/edit\\?portfolioNo=${portfolioNo}$`), {
        timeout: 10000,
      });
      await expect(page.getByTestId("portfolio-status")).toHaveText("下書き", { timeout: 10000 });
      await expect(page.getByTestId("map-unmappable-count")).toContainText("3枚の写真は地図に表示されません");
    });
  });

  test("地図に表示できる写真がない場合、公開できないこと", async ({ page }, testInfo) => {
    const accountId = generateTestAccountId(testInfo.workerIndex);

    await registerAndLogin(page, accountId, "E2E Map Unpublishable User");
    await uploadPhoto(page, accountId, "e2e-map-1.png", "E2E撮影場所なしの写真");

    await page.goto(`/${accountId}/portfolio_setting/edit`);
    await fillStable(page.locator("#portfolio-theme"), "E2E公開できない地図");
    await page.getByRole("radio", { name: "地図" }).check();
    await page.getByRole("button", { name: "写真を選択" }).click();
    const dialog = page.getByTestId("photo-picker-dialog");
    const photoButton = dialog.getByTestId("photo-picker-unselected").getByRole("button", {
      name: /^写真\d+.*を選択$/,
    });
    await expect(photoButton).toHaveCount(1, { timeout: 10000 });
    await photoButton.click();
    await dialog.getByRole("button", { name: "完了" }).click();

    const resultDialog = page.getByTestId("portfolio-result-dialog");
    await page.getByRole("button", { name: "下書きとして登録" }).click();
    await expect(resultDialog).toContainText("ポートフォリオを登録しました。", { timeout: 10000 });
    await resultDialog.getByRole("button", { name: "閉じる" }).click();
    await page.getByRole("button", { name: "公開する" }).click();

    await expect(
      page.getByText(
        "地図に表示できる写真（緯度・経度が登録され、位置情報を公開している写真）がないため公開できません"
      )
    ).toBeVisible();
    await expect(page.getByTestId("portfolio-status")).toHaveText("下書き");
  });
});
