import { fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import "@testing-library/jest-dom";
import { PortfolioEditForm } from "../PortfolioEditForm";

const mockGetPortfolioDetail = jest.fn();
const mockGetPortfolioTemplateList = jest.fn();
const mockSavePortfolio = jest.fn();
const mockUpdatePortfolioStatus = jest.fn();
const mockDeletePortfolio = jest.fn();
const mockSearchPortfolioPhotos = jest.fn();
const mockGetFrameTemplateList = jest.fn();

jest.mock("@/lib/api/client", () => ({
  getPortfolioDetail: (...args: unknown[]) => mockGetPortfolioDetail(...args),
  getPortfolioTemplateList: (...args: unknown[]) => mockGetPortfolioTemplateList(...args),
  savePortfolio: (...args: unknown[]) => mockSavePortfolio(...args),
  updatePortfolioStatus: (...args: unknown[]) => mockUpdatePortfolioStatus(...args),
  deletePortfolio: (...args: unknown[]) => mockDeletePortfolio(...args),
  searchPortfolioPhotos: (...args: unknown[]) => mockSearchPortfolioPhotos(...args),
  getFrameTemplateList: (...args: unknown[]) => mockGetFrameTemplateList(...args),
}));

const mockUseAuth = jest.fn();

jest.mock("@/lib/auth/AuthProvider", () => ({
  useAuth: () => mockUseAuth(),
}));

const mockPush = jest.fn();
const mockReplace = jest.fn();

jest.mock("next/navigation", () => ({
  useRouter: () => ({ push: mockPush, replace: mockReplace }),
}));

/** グリッド型・公開中のポートフォリオ詳細 */
const gridDetail = {
  portfolioNo: 3,
  theme: "日本の自然",
  description: "説明文",
  templateKbn: "grid" as const,
  templateSettings: { rows: [{ pattern: "TWO_EQUAL" }] },
  statusKbn: "published" as const,
  createdAt: "2026-01-01T00:00:00+09:00",
  updatedAt: "2026-01-01T00:00:00+09:00",
  photoList: [
    {
      photoNo: 5,
      displayOrder: 1,
      photoSettings: {},
      photoJapaneseTitle: "金閣寺",
      imageFilePath: "",
      directionKbn: "horizontal",
    },
    {
      photoNo: 8,
      displayOrder: 2,
      photoSettings: {},
      photoJapaneseTitle: "茶畑",
      imageFilePath: "",
      directionKbn: "square",
    },
  ],
  tagList: [{ tagNo: 1, tagJapaneseName: "自然", tagEnglishName: "nature" }],
};

/** フィーチャー型・公開中のポートフォリオ詳細（茶畑はテーマが未入力） */
const featureDetail = {
  ...gridDetail,
  templateKbn: "feature" as const,
  templateSettings: {},
  photoList: [
    { ...gridDetail.photoList[0], photoSettings: { theme: "京都" } },
    { ...gridDetail.photoList[1], photoSettings: {} },
  ],
};

/** 額縁定義（写真枠の数・メッセージ枠の数を指定する） */
function frameDefinition(slotCount: number, textCount: number, color = "#f5f0e6") {
  return {
    size: { width: 366, height: 254 },
    background: { color },
    border: { color: "#3b2a1a", width: 2.5 },
    slots: Array.from({ length: slotCount }, (_, i) => ({
      x: 5 + i * 30,
      y: 10,
      width: 25,
      height: 60,
      rotation: 0,
      borderColor: "#ffffff",
      borderWidth: 1,
      shadow: true,
    })),
    texts: Array.from({ length: textCount }, (_, i) => ({
      x: 10,
      y: 75 + i * 10,
      width: 80,
      rotation: 0,
      fontFamily: "mincho",
      fontSize: 3,
      color: "#333333",
      align: "center",
      bold: false,
    })),
  };
}

/** 額縁テンプレート一覧の1件 */
function frameTemplate(frameTemplateNo: number, templateName: string, definition: Record<string, unknown>) {
  return {
    frameTemplateNo,
    templateName,
    frameDefinition: definition,
    createdAt: "2026-01-01T00:00:00+09:00",
    updatedAt: "2026-01-01T00:00:00+09:00",
  };
}

/** 額縁型・下書きのポートフォリオ詳細（額縁テンプレート1をコピー済み。写真枠2・メッセージ枠1） */
const frameDetail = {
  ...gridDetail,
  statusKbn: "draft" as const,
  templateKbn: "frame" as const,
  templateSettings: { frameTemplateNo: 1, frame: frameDefinition(2, 1), messages: ["春の訪れ"] },
};

/** アルバム型・下書きのポートフォリオ詳細（A5縦。写真枠1・メッセージ枠1のページと、写真枠1のページの2ページ） */
const albumDetail = {
  ...gridDetail,
  statusKbn: "draft" as const,
  templateKbn: "album" as const,
  templateSettings: {
    pageSize: { width: 148, height: 210 },
    pages: [
      { frameTemplateNo: 1, frame: frameDefinition(1, 1), messages: ["旅のはじまり"] },
      { frameTemplateNo: 2, frame: frameDefinition(1, 0), messages: [] },
    ],
  },
};

/**
 * 地図型・下書きのポートフォリオ詳細
 *
 * 金閣寺は撮影場所を登録・公開済み、茶畑は撮影場所が未登録、富士山は撮影場所を登録済みで位置情報が非公開
 */
const mapDetail = {
  ...gridDetail,
  statusKbn: "draft" as const,
  templateKbn: "map" as const,
  templateSettings: {},
  photoList: [
    { ...gridDetail.photoList[0], hasLocation: true, isLocationPublic: true },
    { ...gridDetail.photoList[1], hasLocation: false, isLocationPublic: true },
    {
      ...gridDetail.photoList[0],
      photoNo: 9,
      displayOrder: 3,
      photoJapaneseTitle: "富士山",
      hasLocation: true,
      isLocationPublic: false,
    },
  ],
};

/**
 * 要素が、文書内でこの順に並んでいるかを判定する
 *
 * @param elements 要素（期待する表示順）
 * @returns この順に並んでいる場合はtrue
 */
function isInDocumentOrder(...elements: Element[]): boolean {
  return elements.every(
    (element, i) =>
      i === 0 ||
      !!(elements[i - 1].compareDocumentPosition(element) & Node.DOCUMENT_POSITION_FOLLOWING)
  );
}

describe("PortfolioEditForm", () => {
  beforeEach(() => {
    jest.clearAllMocks();
    mockUseAuth.mockReturnValue({ user: { accountId: "user1", accountNo: 1 } });
    // テンプレート一覧の取得に失敗しても、画面側の既定値で表示を続けられること
    mockGetPortfolioTemplateList.mockRejectedValue(new Error("取得失敗"));
  });

  describe("新規作成", () => {
    it("テーマが未入力の場合はエラーを表示し、保存しないこと", async () => {
      render(<PortfolioEditForm accountId="user1" />);

      fireEvent.click(screen.getByRole("button", { name: "下書きとして登録" }));

      expect(await screen.findByText("テーマを入力してください")).toBeInTheDocument();
      expect(mockSavePortfolio).not.toHaveBeenCalled();
    });

    it("写真を選択していない場合は、下書きでもエラーを表示し、保存しないこと", async () => {
      render(<PortfolioEditForm accountId="user1" />);

      fireEvent.change(screen.getByLabelText(/テーマ/, { selector: "#portfolio-theme" }), {
        target: { value: "日本の自然" },
      });
      fireEvent.click(screen.getByRole("button", { name: "下書きとして登録" }));

      expect(await screen.findByText("写真を1枚以上選択してください")).toBeInTheDocument();
      expect(screen.queryByText("テーマを入力してください")).not.toBeInTheDocument();
      expect(mockSavePortfolio).not.toHaveBeenCalled();
    });

    it("作成数の上限に達している場合は、上限に達した旨を表示し、編集用URLへ切り替えないこと", async () => {
      mockSearchPortfolioPhotos.mockResolvedValue({
        isLast: true,
        photoList: [
          { photoNo: 11, photoJapaneseTitle: "富士山", imageFilePath: "", directionKbn: "horizontal" },
        ],
      });
      mockSavePortfolio.mockRejectedValue(
        new Error("作成できるポートフォリオの数が上限に達しています。")
      );

      render(<PortfolioEditForm accountId="user1" />);
      fireEvent.change(screen.getByLabelText(/テーマ/, { selector: "#portfolio-theme" }), {
        target: { value: "日本の自然" },
      });
      fireEvent.click(screen.getByRole("button", { name: "写真を選択" }));
      const dialog = await screen.findByTestId("photo-picker-dialog");
      fireEvent.click(await within(dialog).findByRole("button", { name: "写真11（富士山）を選択" }));
      fireEvent.click(within(dialog).getByRole("button", { name: "完了" }));

      fireEvent.click(screen.getByRole("button", { name: "下書きとして登録" }));

      expect(
        await screen.findByText("作成できるポートフォリオの数が上限に達しています。")
      ).toBeInTheDocument();
      expect(mockReplace).not.toHaveBeenCalled();
    });

    it("タグは上限（30件）まで追加でき、上限に達すると追加できないこと", () => {
      render(<PortfolioEditForm accountId="user1" />);

      const addTag = screen.getByRole("button", { name: "＋タグを追加" });
      for (let i = 0; i < 30; i++) {
        fireEvent.click(addTag);
      }

      expect(screen.getByLabelText("タグ30（日本語）")).toBeInTheDocument();
      expect(addTag).toBeDisabled();
    });

    it("写真が未選択の間は、「写真を選択」ボタンを写真の見出しの下に表示すること", () => {
      render(<PortfolioEditForm accountId="user1" />);

      expect(
        isInDocumentOrder(
          screen.getByRole("heading", { name: "写真（0枚）" }),
          screen.getByRole("button", { name: "写真を選択" }),
          screen.getByText("写真が選択されていません")
        )
      ).toBe(true);
    });

    it("「＋タグを追加」ボタンは、タグの入力欄より後（タグ欄の下）に表示すること", () => {
      render(<PortfolioEditForm accountId="user1" />);

      const addTag = screen.getByRole("button", { name: "＋タグを追加" });
      fireEvent.click(addTag);

      const tagInput = screen.getByLabelText("タグ1（日本語）");
      expect(
        tagInput.compareDocumentPosition(addTag) & Node.DOCUMENT_POSITION_FOLLOWING
      ).toBeTruthy();
    });

    it("写真選択ダイアログでキャンセルすると、ダイアログ内で選んだ写真を反映しないこと", async () => {
      mockSearchPortfolioPhotos.mockResolvedValue({
        isLast: true,
        photoList: [
          { photoNo: 11, photoJapaneseTitle: "富士山", imageFilePath: "", directionKbn: "vertical" },
        ],
      });

      render(<PortfolioEditForm accountId="user1" />);
      fireEvent.click(screen.getByRole("button", { name: "写真を選択" }));
      const dialog = await screen.findByTestId("photo-picker-dialog");
      fireEvent.click(await within(dialog).findByRole("button", { name: "写真11（富士山）を選択" }));
      expect(within(dialog).getByText("選択中 1 / 200枚")).toBeInTheDocument();
      fireEvent.click(within(dialog).getByRole("button", { name: "キャンセル" }));

      expect(screen.queryByTestId("photo-picker-dialog")).not.toBeInTheDocument();
      expect(screen.queryAllByTestId("portfolio-photo-item")).toHaveLength(0);
      expect(screen.getByText("写真が選択されていません")).toBeInTheDocument();
    });

    it("フィーチャー型のプレビューは、写真ごとにテーマ・サブテーマ・説明をダイアログで表示すること", async () => {
      mockSearchPortfolioPhotos.mockResolvedValue({
        isLast: true,
        photoList: [
          { photoNo: 11, photoJapaneseTitle: "富士山", imageFilePath: "", directionKbn: "vertical" },
          { photoNo: 12, photoJapaneseTitle: "茶畑", imageFilePath: "", directionKbn: "horizontal" },
        ],
      });

      render(<PortfolioEditForm accountId="user1" />);
      // 写真がない間はプレビューできない
      expect(screen.queryByRole("button", { name: "プレビューを表示" })).not.toBeInTheDocument();

      fireEvent.click(screen.getByRole("button", { name: "写真を選択" }));
      const picker = await screen.findByTestId("photo-picker-dialog");
      fireEvent.click(await within(picker).findByRole("button", { name: "写真11（富士山）を選択" }));
      fireEvent.click(within(picker).getByRole("button", { name: "写真12（茶畑）を選択" }));
      fireEvent.click(within(picker).getByRole("button", { name: "完了" }));
      fireEvent.change(screen.getByLabelText("富士山のテーマ"), { target: { value: "日本の山" } });
      fireEvent.change(screen.getByLabelText("富士山のサブテーマ"), { target: { value: "静岡" } });

      // フィーチャー型でも、プレビューは保存ボタンの左（直前）に置く
      const preview = screen.getByRole("button", { name: "プレビューを表示" });
      expect(preview.nextElementSibling).toBe(screen.getByRole("button", { name: "下書きとして登録" }));
      fireEvent.click(preview);

      const dialog = screen.getByRole("dialog", { name: "プレビュー" });
      const sections = within(dialog).getAllByTestId("feature-preview-section");
      expect(sections).toHaveLength(2);
      expect(within(sections[0]).getByRole("heading", { name: "日本の山" })).toBeInTheDocument();
      expect(within(sections[0]).getByText("静岡")).toBeInTheDocument();
      // テーマが未入力の写真は、公開できないことを示す
      expect(within(sections[1]).getByText(/テーマが未入力です/)).toBeInTheDocument();
    });

    it("一覧へ戻るリンクを、見出しより前（左上）に表示すること", () => {
      render(<PortfolioEditForm accountId="user1" />);

      const backLink = screen.getByRole("link", { name: /ポートフォリオ一覧へ戻る/ });
      expect(backLink).toHaveAttribute("href", "/user1/portfolio_setting");
      const heading = screen.getByRole("heading", { level: 1, name: "ポートフォリオ作成" });
      expect(
        backLink.compareDocumentPosition(heading) & Node.DOCUMENT_POSITION_FOLLOWING
      ).toBeTruthy();
    });

    it("選択した写真とフィーチャー型の項目だけを送って下書き登録し、編集用URLへ切り替えること", async () => {
      mockSearchPortfolioPhotos.mockResolvedValue({
        isLast: true,
        photoList: [
          { photoNo: 11, photoJapaneseTitle: "富士山", imageFilePath: "", directionKbn: "horizontal" },
          { photoNo: 12, photoJapaneseTitle: "", imageFilePath: "", directionKbn: "square" },
        ],
      });
      mockSavePortfolio.mockResolvedValue({
        isSuccess: true,
        message: "ポートフォリオを登録しました。",
        portfolioNo: 7,
      });

      render(<PortfolioEditForm accountId="user1" />);

      expect(mockGetPortfolioDetail).not.toHaveBeenCalled();
      fireEvent.change(screen.getByLabelText(/テーマ/, { selector: "#portfolio-theme" }), {
        target: { value: "日本の自然" },
      });

      // 写真を選択する（選択した順に表示順の末尾へ追加される）
      fireEvent.click(screen.getByRole("button", { name: "写真を選択" }));
      const dialog = await screen.findByTestId("photo-picker-dialog");
      fireEvent.click(await within(dialog).findByRole("button", { name: "写真12を選択" }));
      fireEvent.click(within(dialog).getByRole("button", { name: "写真11（富士山）を選択" }));
      expect(within(dialog).getByRole("button", { name: "写真12の選択を解除" })).toBeInTheDocument();
      fireEvent.click(within(dialog).getByRole("button", { name: "完了" }));
      expect(screen.getAllByTestId("portfolio-photo-item")).toHaveLength(2);

      fireEvent.change(screen.getByLabelText("富士山のテーマ"), {
        target: { value: "日本の山" },
      });

      fireEvent.click(screen.getByRole("button", { name: "下書きとして登録" }));

      await waitFor(() => {
        expect(mockSavePortfolio).toHaveBeenCalledWith(
          "user1",
          {
            theme: "日本の自然",
            description: "",
            templateKbn: "feature",
            templateSettings: {},
            photoList: [
              { photoNo: 12, photoSettings: {} },
              { photoNo: 11, photoSettings: { theme: "日本の山" } },
            ],
            tagList: [],
          },
          undefined
        );
      });
      expect(mockReplace).toHaveBeenCalledWith("/user1/portfolio_setting/edit?portfolioNo=7");
      // 登録結果はページ上ではなくダイアログで通知し、閉じると消える
      const resultDialog = await screen.findByRole("dialog", { name: "ポートフォリオの保存結果" });
      expect(within(resultDialog).getByText("ポートフォリオを登録しました。")).toBeInTheDocument();
      fireEvent.click(within(resultDialog).getByRole("button", { name: "閉じる" }));
      expect(screen.queryByRole("dialog", { name: "ポートフォリオの保存結果" })).not.toBeInTheDocument();
      expect(screen.queryByText("ポートフォリオを登録しました。")).not.toBeInTheDocument();
      // 保存済みになったため、公開状態を切り替えられる
      expect(screen.getByRole("button", { name: "公開する" })).toBeEnabled();
    });

    it("新規登録後に編集用URLへ切り替わっても登録した内容を読み込み直さず、直後に切り替えた公開状態を保つこと", async () => {
      mockSearchPortfolioPhotos.mockResolvedValue({
        isLast: true,
        photoList: [{ photoNo: 11, photoJapaneseTitle: "富士山", imageFilePath: "", directionKbn: "horizontal" }],
      });
      mockSavePortfolio.mockResolvedValue({
        isSuccess: true,
        message: "ポートフォリオを登録しました。",
        portfolioNo: 7,
      });
      mockUpdatePortfolioStatus.mockResolvedValue({
        isSuccess: true,
        message: "ポートフォリオを公開しました。",
        portfolioNo: 7,
      });
      // 読み込み直した場合は、登録直後（下書き）の内容が返る
      mockGetPortfolioDetail.mockResolvedValue({ ...gridDetail, portfolioNo: 7, statusKbn: "draft" });

      const { rerender } = render(<PortfolioEditForm accountId="user1" />);
      fireEvent.change(screen.getByLabelText(/テーマ/, { selector: "#portfolio-theme" }), {
        target: { value: "日本の山" },
      });
      fireEvent.click(screen.getByRole("button", { name: "写真を選択" }));
      const dialog = await screen.findByTestId("photo-picker-dialog");
      fireEvent.click(await within(dialog).findByRole("button", { name: "写真11（富士山）を選択" }));
      fireEvent.click(within(dialog).getByRole("button", { name: "完了" }));
      // フィーチャー型は、公開するために写真ごとのテーマが必要
      fireEvent.change(screen.getByLabelText("富士山のテーマ"), { target: { value: "日本の山" } });
      fireEvent.click(screen.getByRole("button", { name: "下書きとして登録" }));
      expect(await screen.findByText("ポートフォリオを登録しました。")).toBeInTheDocument();
      fireEvent.click(screen.getByRole("button", { name: "閉じる" }));

      // router.replace による編集用URLへの切り替え（ページから渡るポートフォリオ番号が変わる）
      rerender(<PortfolioEditForm accountId="user1" initialPortfolioNo={7} />);
      fireEvent.click(screen.getByRole("button", { name: "公開する" }));
      expect(
        within(await screen.findByRole("dialog", { name: "ポートフォリオの保存結果" })).getByText(
          "ポートフォリオを公開しました。"
        )
      ).toBeInTheDocument();

      expect(mockGetPortfolioDetail).not.toHaveBeenCalled();
      expect(mockUpdatePortfolioStatus).toHaveBeenCalledWith("user1", 7, "published");
      expect(screen.getByTestId("portfolio-status")).toHaveTextContent("公開中");
      expect(screen.getByLabelText(/テーマ/, { selector: "#portfolio-theme" })).toHaveValue("日本の山");
    });
  });

  describe("編集", () => {
    it("見出しの右にステータス、同じ行の右端に削除ボタンを表示し、入力欄をテーマ・説明文・タグ・テンプレート・行の組み合わせ・写真の順に並べること", async () => {
      mockGetPortfolioDetail.mockResolvedValue(gridDetail);

      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);
      await screen.findByDisplayValue("日本の自然");

      const heading = screen.getByRole("heading", { name: "ポートフォリオ編集" });
      const status = screen.getByTestId("portfolio-status");
      const deleteButton = screen.getByRole("button", { name: "削除" });
      expect(isInDocumentOrder(heading, status, deleteButton)).toBe(true);
      // 削除ボタンは見出しと同じ行（保存ボタンより前）にある
      expect(isInDocumentOrder(deleteButton, screen.getByLabelText(/テーマ/, { selector: "#portfolio-theme" }))).toBe(true);

      expect(
        isInDocumentOrder(
          screen.getByLabelText(/テーマ/, { selector: "#portfolio-theme" }),
          screen.getByLabelText("説明文"),
          screen.getByRole("heading", { name: "タグ" }),
          screen.getByRole("button", { name: "＋タグを追加" }),
          screen.getByRole("group", { name: "テンプレート" }),
          screen.getByRole("heading", { name: "行の組み合わせ" }),
          screen.getByRole("heading", { name: "写真（2枚）" })
        )
      ).toBe(true);
    });

    it("行の一覧の下に「＋行を追加」、写真の一覧の下に枚数の合計と「写真を選択」、保存ボタンの左に「プレビューを表示」を表示すること", async () => {
      mockGetPortfolioDetail.mockResolvedValue(gridDetail);

      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);
      await screen.findByDisplayValue("日本の自然");

      const [rowItem] = screen.getAllByTestId("grid-row-item");
      const addRow = screen.getByRole("button", { name: "＋行を追加" });
      const photoItems = screen.getAllByTestId("portfolio-photo-item");
      const photoCount = screen.getByTestId("grid-photo-count");
      const pick = screen.getByRole("button", { name: "写真を選択" });
      const preview = screen.getByRole("button", { name: "プレビューを表示" });
      const save = screen.getByRole("button", { name: "保存する" });
      expect(
        isInDocumentOrder(rowItem, addRow, photoItems[photoItems.length - 1], photoCount, pick, preview, save)
      ).toBe(true);
      expect(preview.nextElementSibling).toBe(save);
    });

    it("グリッド型で写真が未選択の間も、枚数の合計を「写真を選択」の上に表示すること", async () => {
      mockGetPortfolioDetail.mockResolvedValue({ ...gridDetail, photoList: [] });

      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);
      await screen.findByDisplayValue("日本の自然");

      expect(
        isInDocumentOrder(
          screen.getByRole("heading", { name: "写真（0枚）" }),
          screen.getByTestId("grid-photo-count"),
          screen.getByRole("button", { name: "写真を選択" })
        )
      ).toBe(true);
    });

    it("選択した写真の枠は横幅を揃えて向きに合わせた縦横比で表示し、向きのラベルは表示しないこと", async () => {
      mockGetPortfolioDetail.mockResolvedValue({
        ...gridDetail,
        photoList: [
          { ...gridDetail.photoList[0], directionKbn: "vertical" },
          { ...gridDetail.photoList[1], directionKbn: "horizontal" },
        ],
      });

      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);
      await screen.findByDisplayValue("日本の自然");

      const frames = screen
        .getAllByTestId("portfolio-photo-item")
        .map((item) => within(item).getByTestId("portfolio-photo-frame"));
      expect(frames.map((frame) => frame.style.getPropertyValue("aspect-ratio"))).toEqual([
        "3 / 4",
        "4 / 3",
      ]);
      // 横幅は向きによらず同じ（高さだけが縦横比で変わる）
      frames.forEach((frame) => expect(frame).toHaveClass("w-28"));
      expect(screen.queryByText("縦向き")).not.toBeInTheDocument();
      expect(screen.queryByText("横向き")).not.toBeInTheDocument();
    });

    it("下書きでは「保存する」「公開する」、公開中では「保存する」「下書きに戻す」の順に並べること", async () => {
      mockGetPortfolioDetail.mockResolvedValueOnce({ ...gridDetail, statusKbn: "draft" });
      const { unmount } = render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);
      await screen.findByDisplayValue("日本の自然");
      expect(
        isInDocumentOrder(
          screen.getByRole("button", { name: "保存する" }),
          screen.getByRole("button", { name: "公開する" })
        )
      ).toBe(true);
      unmount();

      mockGetPortfolioDetail.mockResolvedValueOnce(gridDetail);
      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);
      await screen.findByDisplayValue("日本の自然");
      expect(
        isInDocumentOrder(
          screen.getByRole("button", { name: "保存する" }),
          screen.getByRole("button", { name: "下書きに戻す" })
        )
      ).toBe(true);
    });
    it("登録済みの内容を読み込み、グリッド型の行の枚数と写真の枚数を表示すること", async () => {
      mockGetPortfolioDetail.mockResolvedValue(gridDetail);

      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);

      expect(await screen.findByDisplayValue("日本の自然")).toBeInTheDocument();
      expect(mockGetPortfolioDetail).toHaveBeenCalledWith("user1", 3);
      expect(screen.getByTestId("portfolio-status")).toHaveTextContent("公開中");
      // グリッド型は写真単位の設定を持たないため、写真ごとの入力欄を表示しない
      expect(screen.queryByLabelText("金閣寺のキャプション")).not.toBeInTheDocument();
      expect(screen.queryByLabelText("金閣寺のテーマ")).not.toBeInTheDocument();
      expect(screen.getAllByTestId("grid-row-item")).toHaveLength(1);
      expect(screen.getByTestId("grid-photo-count")).toHaveTextContent(
        "行の枚数の合計 2枚 / 写真 2枚"
      );
      expect(screen.getByLabelText("タグ1（日本語）")).toHaveValue("自然");
    });

    it("グリッド型のプレビューは画面内に表示せず、ボタンを押すとダイアログで表示すること", async () => {
      mockGetPortfolioDetail.mockResolvedValue(gridDetail);

      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);
      await screen.findByDisplayValue("日本の自然");
      expect(screen.queryByTestId("grid-preview")).not.toBeInTheDocument();

      fireEvent.click(screen.getByRole("button", { name: "プレビューを表示" }));
      const dialog = screen.getByRole("dialog", { name: "プレビュー" });
      expect(within(dialog).getByTestId("grid-preview")).toBeInTheDocument();
      expect(within(dialog).getAllByTestId("grid-preview-row")).toHaveLength(1);

      fireEvent.click(within(dialog).getByRole("button", { name: "閉じる" }));
      expect(screen.queryByRole("dialog", { name: "プレビュー" })).not.toBeInTheDocument();
    });

    it("行を追加すると枚数の不一致を表示し、写真の並べ替えとグリッド型の項目だけを送って更新すること", async () => {
      mockGetPortfolioDetail.mockResolvedValue(gridDetail);
      mockSavePortfolio.mockResolvedValue({
        isSuccess: true,
        message: "ポートフォリオを更新しました。",
        portfolioNo: 3,
      });

      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);
      await screen.findByDisplayValue("日本の自然");

      fireEvent.click(screen.getByRole("button", { name: "＋行を追加" }));
      expect(screen.getByTestId("grid-photo-count")).toHaveTextContent(
        "行の枚数の合計 4枚 / 写真 2枚（公開するには一致させてください）"
      );
      fireEvent.change(screen.getByLabelText("2行目の組み合わせ"), {
        target: { value: "THREE_EQUAL" },
      });
      fireEvent.click(screen.getByRole("button", { name: "茶畑を上へ移動" }));

      fireEvent.click(screen.getByRole("button", { name: "保存する" }));

      await waitFor(() => {
        expect(mockSavePortfolio).toHaveBeenCalledWith(
          "user1",
          {
            theme: "日本の自然",
            description: "説明文",
            templateKbn: "grid",
            templateSettings: { rows: [{ pattern: "TWO_EQUAL" }, { pattern: "THREE_EQUAL" }] },
            photoList: [
              { photoNo: 8, photoSettings: {} },
              { photoNo: 5, photoSettings: {} },
            ],
            tagList: [{ tagJapaneseName: "自然", tagEnglishName: "nature" }],
          },
          3
        );
      });
      expect(mockReplace).not.toHaveBeenCalled();
      expect(
        within(await screen.findByRole("dialog", { name: "ポートフォリオの保存結果" })).getByText(
          "ポートフォリオを更新しました。"
        )
      ).toBeInTheDocument();
    });

    it("管理者により非公開にされた写真は、その旨と外すよう案内を表示し、外すまで保存しないこと", async () => {
      mockGetPortfolioDetail.mockResolvedValue({
        ...gridDetail,
        photoList: [gridDetail.photoList[0], { ...gridDetail.photoList[1], isHiddenByAdmin: true }],
      });
      mockSavePortfolio.mockResolvedValue({
        isSuccess: true,
        message: "ポートフォリオを更新しました。",
        portfolioNo: 3,
      });

      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);
      await screen.findByDisplayValue("日本の自然");

      const notice = screen.getByTestId("portfolio-photo-hidden-notice-8");
      expect(notice).toHaveTextContent("管理者により非公開");
      expect(notice).toHaveTextContent("「×」で外してください");
      // 「管理者により非公開」の表示と案内文は横に並べず上下に表示する
      expect(notice).toHaveClass("flex-col");
      expect(notice.children[0]).toHaveTextContent(/^管理者により非公開$/);
      expect(notice.children[1]).toHaveTextContent("「×」で外してください");
      expect(screen.queryByTestId("portfolio-photo-hidden-notice-5")).not.toBeInTheDocument();

      // プレビューでも非公開の写真が分かること
      fireEvent.click(screen.getByRole("button", { name: "プレビューを表示" }));
      const dialog = screen.getByRole("dialog", { name: "プレビュー" });
      expect(within(dialog).getByTestId("grid-preview-hidden-badge-8")).toBeInTheDocument();
      fireEvent.click(within(dialog).getByRole("button", { name: "閉じる" }));

      fireEvent.click(screen.getByRole("button", { name: "保存する" }));
      expect(
        await screen.findByText(
          "管理者により非公開にされた写真が含まれています。外してから保存してください"
        )
      ).toBeInTheDocument();
      expect(mockSavePortfolio).not.toHaveBeenCalled();

      // 非公開の写真を外すと保存できること
      fireEvent.click(screen.getByRole("button", { name: "茶畑を外す" }));
      fireEvent.click(screen.getByRole("button", { name: "保存する" }));
      await waitFor(() => {
        expect(mockSavePortfolio).toHaveBeenCalledWith(
          "user1",
          expect.objectContaining({ photoList: [{ photoNo: 5, photoSettings: {} }] }),
          3
        );
      });
    });

    it("管理者により非公開にされた写真が含まれる下書きは、公開しないこと", async () => {
      mockGetPortfolioDetail.mockResolvedValue({
        ...gridDetail,
        statusKbn: "draft",
        photoList: [gridDetail.photoList[0], { ...gridDetail.photoList[1], isHiddenByAdmin: true }],
      });

      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);
      await screen.findByDisplayValue("日本の自然");

      fireEvent.click(screen.getByRole("button", { name: "公開する" }));
      expect(
        await screen.findByText(
          "管理者により非公開にされた写真が含まれています。外して保存してから公開してください"
        )
      ).toBeInTheDocument();
      expect(mockUpdatePortfolioStatus).not.toHaveBeenCalled();
      expect(screen.getByTestId("portfolio-status")).toHaveTextContent("下書き");
    });

    it("下書きに戻すと、その結果をダイアログで通知すること", async () => {
      mockGetPortfolioDetail.mockResolvedValue(gridDetail);
      mockUpdatePortfolioStatus.mockResolvedValue({
        isSuccess: true,
        message: "ポートフォリオを下書きに戻しました。",
        portfolioNo: 3,
      });

      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);
      await screen.findByDisplayValue("日本の自然");
      fireEvent.click(screen.getByRole("button", { name: "下書きに戻す" }));

      const dialog = await screen.findByRole("dialog", { name: "ポートフォリオの保存結果" });
      expect(within(dialog).getByText("ポートフォリオを下書きに戻しました。")).toBeInTheDocument();
      expect(mockUpdatePortfolioStatus).toHaveBeenCalledWith("user1", 3, "draft");
      expect(screen.getByTestId("portfolio-status")).toHaveTextContent("下書き");
    });

    it("下書きの間は公開ページへのリンクを表示しないこと", async () => {
      mockGetPortfolioDetail.mockResolvedValue({ ...gridDetail, statusKbn: "draft" });

      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);
      await screen.findByDisplayValue("日本の自然");

      expect(screen.queryByRole("link", { name: "公開ページを見る" })).not.toBeInTheDocument();
    });

    it("未保存の変更がある間は公開状態を切り替えられないこと", async () => {
      mockGetPortfolioDetail.mockResolvedValue(gridDetail);

      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);
      await screen.findByDisplayValue("日本の自然");
      expect(screen.getByRole("button", { name: "下書きに戻す" })).toBeEnabled();

      fireEvent.change(screen.getByDisplayValue("説明文"), { target: { value: "変更" } });

      expect(screen.getByRole("button", { name: "下書きに戻す" })).toBeDisabled();
      expect(
        screen.getByText("公開状態を切り替えるには、先に変更を保存してください")
      ).toHaveClass("text-red-700");
    });

    it("公開状態を切り替えると状態の表示を更新し、失敗した場合はエラーを表示すること", async () => {
      mockGetPortfolioDetail.mockResolvedValue({ ...gridDetail, statusKbn: "draft" });
      mockUpdatePortfolioStatus.mockRejectedValueOnce(
        new Error("公開に必要な設定が不足しています。テンプレートの設定内容を確認してください。")
      );
      mockUpdatePortfolioStatus.mockResolvedValueOnce({
        isSuccess: true,
        message: "ポートフォリオを公開しました。",
        portfolioNo: 3,
      });

      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);
      await screen.findByDisplayValue("日本の自然");

      fireEvent.click(screen.getByRole("button", { name: "公開する" }));
      expect(
        await screen.findByText(
          "公開に必要な設定が不足しています。テンプレートの設定内容を確認してください。"
        )
      ).toBeInTheDocument();
      expect(screen.getByTestId("portfolio-status")).toHaveTextContent("下書き");

      fireEvent.click(screen.getByRole("button", { name: "公開する" }));
      expect(
        within(await screen.findByRole("dialog", { name: "ポートフォリオの保存結果" })).getByText(
          "ポートフォリオを公開しました。"
        )
      ).toBeInTheDocument();
      expect(mockUpdatePortfolioStatus).toHaveBeenLastCalledWith("user1", 3, "published");
      expect(screen.getByTestId("portfolio-status")).toHaveTextContent("公開中");
      expect(screen.getByRole("button", { name: "下書きに戻す" })).toBeInTheDocument();
      // 公開中になったため、「保存する」「下書きに戻す」の下に公開ページへのリンクを表示する
      const publicLink = screen.getByRole("link", { name: "公開ページを見る" });
      expect(publicLink).toHaveAttribute("href", "/portfolio/user1/3");
      expect(
        isInDocumentOrder(
          screen.getByRole("button", { name: "保存する" }),
          screen.getByRole("button", { name: "下書きに戻す" }),
          publicLink
        )
      ).toBe(true);
    });

    it("フィーチャー型を公開中のまま保存するとき、テーマが未入力の写真の欄の下に赤字で警告し、保存しないこと", async () => {
      mockGetPortfolioDetail.mockResolvedValue(featureDetail);
      mockSavePortfolio.mockResolvedValue({
        isSuccess: true,
        message: "ポートフォリオを更新しました。",
        portfolioNo: 3,
      });

      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);
      await screen.findByDisplayValue("日本の自然");
      fireEvent.click(screen.getByRole("button", { name: "保存する" }));

      const themeInput = screen.getByLabelText("茶畑のテーマ");
      expect(themeInput).toHaveAttribute("aria-invalid", "true");
      expect(themeInput).toHaveAccessibleDescription("公開するにはテーマを入力してください");
      const warning = screen.getByText("公開するにはテーマを入力してください");
      expect(warning).toHaveClass("text-red-700");
      // 警告は、テーマの欄の直後（サブテーマの欄より前）に表示する
      expect(isInDocumentOrder(themeInput, warning, screen.getByLabelText("茶畑のサブテーマ"))).toBe(true);
      // テーマを入力済みの写真には警告を表示しない
      expect(screen.getByLabelText("金閣寺のテーマ")).toHaveAttribute("aria-invalid", "false");
      expect(screen.getAllByText("公開するにはテーマを入力してください")).toHaveLength(1);
      // 不足の案内は、プレビュー・保存ボタンの下に中央揃えで表示する
      const publishError = screen.getByText(
        "公開に必要な設定が不足しています。テンプレートの設定内容を確認してください。"
      );
      expect(publishError).toHaveAttribute("role", "alert");
      expect(publishError).toHaveClass("text-center", "text-red-700");
      expect(
        isInDocumentOrder(
          screen.getByRole("button", { name: "プレビューを表示" }),
          screen.getByRole("button", { name: "保存する" }),
          publishError
        )
      ).toBe(true);
      expect(mockSavePortfolio).not.toHaveBeenCalled();

      // テーマを入力すると警告が消え、保存できる
      fireEvent.change(themeInput, { target: { value: "静岡" } });
      expect(screen.queryByText("公開するにはテーマを入力してください")).not.toBeInTheDocument();
      fireEvent.click(screen.getByRole("button", { name: "保存する" }));
      await waitFor(() => {
        expect(mockSavePortfolio).toHaveBeenCalled();
      });
    });

    it("フィーチャー型の下書きを公開するとき、テーマが未入力の写真の欄の下に警告し、公開しないこと", async () => {
      mockGetPortfolioDetail.mockResolvedValue({ ...featureDetail, statusKbn: "draft" });

      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);
      await screen.findByDisplayValue("日本の自然");
      fireEvent.click(screen.getByRole("button", { name: "公開する" }));

      expect(screen.getByLabelText("茶畑のテーマ")).toHaveAccessibleDescription(
        "公開するにはテーマを入力してください"
      );
      expect(
        isInDocumentOrder(
          screen.getByRole("button", { name: "公開する" }),
          screen.getByText("公開に必要な設定が不足しています。テンプレートの設定内容を確認してください。")
        )
      ).toBe(true);
      expect(mockUpdatePortfolioStatus).not.toHaveBeenCalled();
      expect(screen.getByTestId("portfolio-status")).toHaveTextContent("下書き");
    });

    it("公開に必要な設定の不足を表示する間は、未保存の変更の案内をその文言に差し替えること", async () => {
      mockGetPortfolioDetail.mockResolvedValue(featureDetail);

      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);
      await screen.findByDisplayValue("日本の自然");
      fireEvent.change(screen.getByLabelText("説明文"), { target: { value: "変更" } });
      expect(
        screen.getByText("公開状態を切り替えるには、先に変更を保存してください")
      ).toBeInTheDocument();

      fireEvent.click(screen.getByRole("button", { name: "保存する" }));

      expect(
        screen.getByText("公開に必要な設定が不足しています。テンプレートの設定内容を確認してください。")
      ).toBeInTheDocument();
      expect(
        screen.queryByText("公開状態を切り替えるには、先に変更を保存してください")
      ).not.toBeInTheDocument();
      // ボタンの上（ページ上部側）には重ねて表示しない
      expect(
        screen.getAllByText("公開に必要な設定が不足しています。テンプレートの設定内容を確認してください。")
      ).toHaveLength(1);
    });

    it("フィーチャー型の下書きを保存するときは、テーマが未入力でも警告せずに保存すること", async () => {
      mockGetPortfolioDetail.mockResolvedValue({ ...featureDetail, statusKbn: "draft" });
      mockSavePortfolio.mockResolvedValue({
        isSuccess: true,
        message: "ポートフォリオを更新しました。",
        portfolioNo: 3,
      });

      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);
      await screen.findByDisplayValue("日本の自然");
      fireEvent.click(screen.getByRole("button", { name: "保存する" }));

      await waitFor(() => {
        expect(mockSavePortfolio).toHaveBeenCalled();
      });
      expect(screen.queryByText("公開するにはテーマを入力してください")).not.toBeInTheDocument();
    });

    it("削除を確認すると削除して一覧へ戻ること", async () => {
      mockGetPortfolioDetail.mockResolvedValue(gridDetail);
      mockDeletePortfolio.mockResolvedValue({ isSuccess: true });

      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);
      await screen.findByDisplayValue("日本の自然");

      fireEvent.click(screen.getByRole("button", { name: "削除" }));
      expect(screen.getByText("ポートフォリオを削除してもよろしいですか？")).toBeInTheDocument();
      expect(screen.getByText("削除したポートフォリオは復元できません。")).toBeInTheDocument();
      fireEvent.click(screen.getByRole("button", { name: "削除する" }));

      await waitFor(() => {
        expect(mockDeletePortfolio).toHaveBeenCalledWith("user1", 3);
        expect(mockPush).toHaveBeenCalledWith("/user1/portfolio_setting");
      });
    });

    it("読み込みに失敗した場合はエラーと一覧へのリンクを表示すること", async () => {
      mockGetPortfolioDetail.mockRejectedValue(new Error("ポートフォリオが存在しません。"));

      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={9} />);

      expect(await screen.findByText("ポートフォリオが存在しません。")).toBeInTheDocument();
      expect(screen.getByRole("link", { name: "ポートフォリオ一覧へ戻る" })).toHaveAttribute(
        "href",
        "/user1/portfolio_setting"
      );
    });
  });

  it("他人のアカウントIDの場合は権限がない旨を表示し、内容を取得しないこと", () => {
    render(<PortfolioEditForm accountId="otheruser1" initialPortfolioNo={3} />);

    expect(screen.getByText("この操作を行う権限がありません")).toBeInTheDocument();
    expect(mockGetPortfolioDetail).not.toHaveBeenCalled();
  });
  describe("額縁型", () => {
    beforeEach(() => {
      mockGetFrameTemplateList.mockResolvedValue({
        frameTemplateList: [
          frameTemplate(1, "横長 2枚組", frameDefinition(2, 1, "#000000")),
          frameTemplate(2, "3枚組・メッセージ2", frameDefinition(3, 2)),
        ],
      });
    });

    it("額縁型を選ぶと額縁テンプレートを取得し、選んだ額縁をコピーしてプレビュー・メッセージの入力欄を表示すること", async () => {
      mockGetPortfolioDetail.mockResolvedValue(gridDetail);
      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);

      fireEvent.click(await screen.findByRole("radio", { name: "額縁" }));
      const select = await screen.findByRole("combobox", { name: "額縁テンプレート" });
      expect(mockGetFrameTemplateList).toHaveBeenCalledWith("user1");
      expect(screen.queryByTestId("frame-preview")).not.toBeInTheDocument();

      fireEvent.change(select, { target: { value: "2" } });
      fireEvent.click(screen.getByRole("button", { name: "この額縁を使う" }));

      expect(screen.getByTestId("applied-frame")).toHaveTextContent("使用中の額縁：3枚組・メッセージ2");
      expect(within(screen.getByTestId("frame-preview")).getAllByTestId("frame-slot")).toHaveLength(3);
      expect(screen.getByLabelText("メッセージ1")).toBeInTheDocument();
      expect(screen.getByLabelText("メッセージ2")).toBeInTheDocument();
      // 写真2枚に対して写真枠が3つのため、公開するには一致させる必要がある
      expect(screen.getByTestId("frame-photo-count")).toHaveTextContent(
        "写真枠 3枠 / 写真 2枚（公開するには一致させてください）"
      );
    });

    it("保存すると、コピーした額縁定義・コピー元の額縁テンプレート番号・メッセージの文面を送り、写真単位の設定は送らないこと", async () => {
      mockGetPortfolioDetail.mockResolvedValue(gridDetail);
      mockSavePortfolio.mockResolvedValue({ message: "ポートフォリオを更新しました。", portfolioNo: 3 });
      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);

      fireEvent.click(await screen.findByRole("radio", { name: "額縁" }));
      await screen.findByRole("combobox", { name: "額縁テンプレート" });
      fireEvent.click(screen.getByRole("button", { name: "この額縁を使う" }));
      fireEvent.change(screen.getByLabelText("メッセージ1"), { target: { value: "京都の秋" } });
      expect(screen.getByTestId("frame-photo-count")).toHaveTextContent("写真枠 2枠 / 写真 2枚");
      expect(within(screen.getByTestId("frame-preview")).getByText("京都の秋")).toBeInTheDocument();
      fireEvent.click(screen.getByRole("button", { name: "保存する" }));

      await waitFor(() => expect(mockSavePortfolio).toHaveBeenCalled());
      const data = mockSavePortfolio.mock.calls[0][1];
      expect(data.templateKbn).toBe("frame");
      expect(data.templateSettings.frameTemplateNo).toBe(1);
      expect(data.templateSettings.messages).toEqual(["京都の秋"]);
      expect(data.templateSettings.frame.background).toEqual({ color: "#000000" });
      expect(data.templateSettings.frame.slots).toHaveLength(2);
      expect(data.photoList).toEqual([
        { photoNo: 5, photoSettings: {} },
        { photoNo: 8, photoSettings: {} },
      ]);
    });

    it("額縁を選んでいない場合はエラーを表示し、保存しないこと", async () => {
      mockGetPortfolioDetail.mockResolvedValue(gridDetail);
      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);

      fireEvent.click(await screen.findByRole("radio", { name: "額縁" }));
      await screen.findByRole("combobox", { name: "額縁テンプレート" });
      fireEvent.click(screen.getByRole("button", { name: "保存する" }));

      expect(
        await screen.findByText("額縁テンプレートを選んで「この額縁を使う」を押してください")
      ).toBeInTheDocument();
      expect(mockSavePortfolio).not.toHaveBeenCalled();
    });

    it("額縁テンプレートがない場合は、作成画面へのリンクを表示すること", async () => {
      mockGetFrameTemplateList.mockResolvedValue({ frameTemplateList: [] });
      mockGetPortfolioDetail.mockResolvedValue(gridDetail);
      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);

      fireEvent.click(await screen.findByRole("radio", { name: "額縁" }));

      expect(await screen.findByRole("link", { name: "額縁テンプレートを作成" })).toHaveAttribute(
        "href",
        "/user1/portfolio_setting/frame_templates/edit"
      );
    });

    it("額縁型のポートフォリオは、コピー済みの額縁と文面を読み込み、額縁テンプレートが変更されていてもコピーした額縁のまま保存すること", async () => {
      mockGetPortfolioDetail.mockResolvedValue(frameDetail);
      mockSavePortfolio.mockResolvedValue({ message: "ポートフォリオを更新しました。", portfolioNo: 3 });
      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);

      expect(await screen.findByLabelText("メッセージ1")).toHaveValue("春の訪れ");
      expect(await screen.findByTestId("applied-frame")).toHaveTextContent("使用中の額縁：横長 2枚組");
      expect(screen.getByRole("combobox", { name: "額縁テンプレート" })).toHaveValue("1");

      fireEvent.change(screen.getByLabelText(/テーマ/, { selector: "#portfolio-theme" }), {
        target: { value: "日本の自然（改）" },
      });
      fireEvent.click(screen.getByRole("button", { name: "保存する" }));

      await waitFor(() => expect(mockSavePortfolio).toHaveBeenCalled());
      // 額縁テンプレート1の現在の背景（#000000）ではなく、コピー済みの背景のまま
      expect(mockSavePortfolio.mock.calls[0][1].templateSettings.frame.background).toEqual({ color: "#f5f0e6" });
      expect(mockSavePortfolio.mock.calls[0][1].templateSettings.messages).toEqual(["春の訪れ"]);
    });

    it("コピー元の額縁テンプレートが削除されている場合は、コピーした額縁を使用中として表示し、選択欄は先頭を選んでおくこと", async () => {
      mockGetPortfolioDetail.mockResolvedValue({
        ...frameDetail,
        templateSettings: { ...frameDetail.templateSettings, frameTemplateNo: 9 },
      });
      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);

      expect(await screen.findByTestId("applied-frame")).toHaveTextContent("使用中の額縁：選択時にコピーした額縁");
      expect(await screen.findByRole("combobox", { name: "額縁テンプレート" })).toHaveValue("1");
    });

    it("額縁を選び直すと、入力済みの文面をメッセージ枠の順に引き継ぐこと", async () => {
      mockGetPortfolioDetail.mockResolvedValue(frameDetail);
      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);

      const select = await screen.findByRole("combobox", { name: "額縁テンプレート" });
      fireEvent.change(select, { target: { value: "2" } });
      fireEvent.click(screen.getByRole("button", { name: "この額縁を使う" }));

      expect(screen.getByLabelText("メッセージ1")).toHaveValue("春の訪れ");
      expect(screen.getByLabelText("メッセージ2")).toHaveValue("");
    });

    it("プレビューでは、写真を表示順に写真枠へ当てはめた額縁を表示すること", async () => {
      mockGetPortfolioDetail.mockResolvedValue(frameDetail);
      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);

      fireEvent.click(await screen.findByRole("button", { name: "プレビューを表示" }));

      const dialog = screen.getByRole("dialog", { name: "プレビュー" });
      expect(within(dialog).getAllByTestId("frame-slot")).toHaveLength(2);
      expect(within(dialog).getByText("春の訪れ")).toBeInTheDocument();
    });
  });

  describe("アルバム型", () => {
    beforeEach(() => {
      mockGetFrameTemplateList.mockResolvedValue({
        frameTemplateList: [
          frameTemplate(1, "1枚・メッセージ付き", frameDefinition(1, 1)),
          frameTemplate(2, "2枚組", frameDefinition(2, 0)),
          frameTemplate(3, "表紙用", frameDefinition(1, 3)),
        ],
      });
    });

    it("表紙に額縁テンプレートを適用すると、先頭の写真を表紙に当てはめ、1つ目・2つ目のメッセージ枠にテーマ・説明文を表示し、3つ目以降の文面を保存すること", async () => {
      mockGetPortfolioDetail.mockResolvedValue(gridDetail);
      mockSavePortfolio.mockResolvedValue({ message: "ポートフォリオを更新しました。", portfolioNo: 3 });
      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);

      fireEvent.click(await screen.findByRole("radio", { name: "アルバム" }));
      const coverEditor = await screen.findByTestId("album-cover-editor");
      expect(coverEditor).toHaveTextContent("既定の表紙を表示します");

      fireEvent.change(await within(coverEditor).findByRole("combobox", { name: "表紙に適用する額縁テンプレート" }), {
        target: { value: "3" },
      });
      fireEvent.click(within(coverEditor).getByRole("button", { name: "表紙に適用" }));
      expect(coverEditor).toHaveTextContent("額縁：表紙用");
      expect(within(coverEditor).getByTestId("album-cover-photos")).toHaveTextContent("写真1枚目を当てはめます");
      expect(coverEditor).toHaveTextContent("メッセージ1：テーマを表示します");
      expect(coverEditor).toHaveTextContent("メッセージ2：説明文を表示します");
      // 表紙の見本には、テーマ・説明文を表示する
      expect(within(coverEditor).getByText("日本の自然")).toBeInTheDocument();
      fireEvent.change(within(coverEditor).getByLabelText("表紙のメッセージ3"), { target: { value: "2025年" } });

      // ページは表紙の続きの写真から当てはめる
      fireEvent.click(screen.getByRole("button", { name: "＋ページを追加" }));
      expect(screen.getAllByTestId("album-page-photos")[0]).toHaveTextContent("写真2枚目を当てはめます");
      expect(screen.getByTestId("album-photo-count")).toHaveTextContent("表紙・全ページの写真枠 2枠 / 写真 2枚");

      fireEvent.click(screen.getByRole("button", { name: "保存する" }));
      await waitFor(() => expect(mockSavePortfolio).toHaveBeenCalled());
      const { cover } = mockSavePortfolio.mock.calls[0][1].templateSettings;
      expect(cover.frameTemplateNo).toBe(3);
      expect(cover.frame.slots).toHaveLength(1);
      expect(cover.messages).toEqual(["", "", "2025年"]);

      // 既定の表紙に戻すと、表紙の写真枠を数えない
      fireEvent.click(within(coverEditor).getByRole("button", { name: "既定の表紙に戻す" }));
      expect(coverEditor).toHaveTextContent("既定の表紙を表示します");
      expect(screen.getAllByTestId("album-page-photos")[0]).toHaveTextContent("写真1枚目を当てはめます");
      expect(screen.getByTestId("album-photo-count")).toHaveTextContent("全ページの写真枠 1枠 / 写真 2枚");
    });

    it("裏表紙に額縁テンプレートを適用すると、最後のページの続きの写真を裏表紙に当てはめ、入力した文面を保存すること", async () => {
      mockGetPortfolioDetail.mockResolvedValue(gridDetail);
      mockSavePortfolio.mockResolvedValue({ message: "ポートフォリオを更新しました。", portfolioNo: 3 });
      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);

      fireEvent.click(await screen.findByRole("radio", { name: "アルバム" }));
      fireEvent.click(await screen.findByRole("button", { name: "＋ページを追加" }));
      const backCoverEditor = screen.getByTestId("album-back-cover-editor");
      expect(backCoverEditor).toHaveTextContent("既定の裏表紙を表示します");

      // 1枚・メッセージ付きの額縁テンプレートを裏表紙に適用する
      fireEvent.click(within(backCoverEditor).getByRole("button", { name: "裏表紙に適用" }));
      expect(backCoverEditor).toHaveTextContent("額縁：1枚・メッセージ付き");
      expect(within(backCoverEditor).getByTestId("album-back-cover-photos")).toHaveTextContent("写真2枚目を当てはめます");
      expect(screen.getByTestId("album-photo-count")).toHaveTextContent("全ページ・裏表紙の写真枠 2枠 / 写真 2枚");
      fireEvent.change(within(backCoverEditor).getByLabelText("裏表紙のメッセージ1"), { target: { value: "おわり" } });

      fireEvent.click(screen.getByRole("button", { name: "保存する" }));
      await waitFor(() => expect(mockSavePortfolio).toHaveBeenCalled());
      const { backCover } = mockSavePortfolio.mock.calls[0][1].templateSettings;
      expect(backCover.frameTemplateNo).toBe(1);
      expect(backCover.frame.slots).toHaveLength(1);
      expect(backCover.messages).toEqual(["おわり"]);

      // 既定の裏表紙に戻すと、裏表紙の写真枠を数えない
      fireEvent.click(within(backCoverEditor).getByRole("button", { name: "既定の裏表紙に戻す" }));
      expect(backCoverEditor).toHaveTextContent("既定の裏表紙を表示します");
      expect(screen.getByTestId("album-photo-count")).toHaveTextContent("全ページの写真枠 1枠 / 写真 2枚");
    });

    it("アルバム型を選ぶと額縁テンプレートを取得し、選んだ額縁テンプレートでページを追加できること", async () => {
      mockGetPortfolioDetail.mockResolvedValue(gridDetail);
      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);

      fireEvent.click(await screen.findByRole("radio", { name: "アルバム" }));
      const select = await screen.findByRole("combobox", { name: "追加するページの額縁テンプレート" });
      expect(mockGetFrameTemplateList).toHaveBeenCalledWith("user1");
      expect(screen.getByText("ページがありません")).toBeInTheDocument();
      expect(screen.getByLabelText("ページのサイズ（片面）")).toHaveValue("0");

      fireEvent.click(screen.getByRole("button", { name: "＋ページを追加" }));
      fireEvent.change(select, { target: { value: "2" } });
      fireEvent.click(screen.getByRole("button", { name: "＋ページを追加" }));

      const items = screen.getAllByTestId("album-page-item");
      expect(items).toHaveLength(2);
      expect(items[0]).toHaveTextContent("1ページ目（見開きの右）");
      expect(items[0]).toHaveTextContent("額縁：1枚・メッセージ付き");
      expect(items[0]).toHaveTextContent("写真1枚目を当てはめます");
      expect(items[1]).toHaveTextContent("2ページ目（見開きの左）");
      expect(items[1]).toHaveTextContent("写真2〜3枚目を当てはめます");
      expect(screen.getByTestId("album-page-count")).toHaveTextContent("2 / 100ページ");
      // 写真2枚に対して全ページの写真枠が3つのため、公開するには一致させる必要がある
      expect(screen.getByTestId("album-photo-count")).toHaveTextContent(
        "全ページの写真枠 3枠 / 写真 2枚（公開するには一致させてください）"
      );
    });

    it("保存すると、ページのサイズと、ページごとのコピーした額縁定義・コピー元の額縁テンプレート番号・文面を送ること", async () => {
      mockGetPortfolioDetail.mockResolvedValue(gridDetail);
      mockSavePortfolio.mockResolvedValue({ message: "ポートフォリオを更新しました。", portfolioNo: 3 });
      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);

      fireEvent.click(await screen.findByRole("radio", { name: "アルバム" }));
      await screen.findByRole("combobox", { name: "追加するページの額縁テンプレート" });
      fireEvent.change(screen.getByLabelText("ページのサイズ（片面）"), { target: { value: "1" } });
      fireEvent.click(screen.getByRole("button", { name: "＋ページを追加" }));
      fireEvent.click(screen.getByRole("button", { name: "＋ページを追加" }));
      fireEvent.change(screen.getByLabelText("2ページ目のメッセージ1"), { target: { value: "旅の終わり" } });
      expect(screen.getByTestId("album-photo-count")).toHaveTextContent("全ページの写真枠 2枠 / 写真 2枚");
      fireEvent.click(screen.getByRole("button", { name: "保存する" }));

      await waitFor(() => expect(mockSavePortfolio).toHaveBeenCalled());
      const data = mockSavePortfolio.mock.calls[0][1];
      expect(data.templateKbn).toBe("album");
      expect(data.templateSettings.pageSize).toEqual({ width: 148, height: 210 });
      expect(data.templateSettings.pages).toHaveLength(2);
      expect(data.templateSettings.pages[0].frameTemplateNo).toBe(1);
      expect(data.templateSettings.pages[0].messages).toEqual([""]);
      expect(data.templateSettings.pages[1].messages).toEqual(["旅の終わり"]);
      expect(data.templateSettings.pages[1].frame.slots).toHaveLength(1);
      expect(data.photoList).toEqual([
        { photoNo: 5, photoSettings: {} },
        { photoNo: 8, photoSettings: {} },
      ]);
    });

    it("アルバム型のポートフォリオは、ページのサイズ・ページ・文面を読み込み、ページの並べ替え・削除ができること", async () => {
      mockGetPortfolioDetail.mockResolvedValue(albumDetail);
      mockSavePortfolio.mockResolvedValue({ message: "ポートフォリオを更新しました。", portfolioNo: 3 });
      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);

      expect(await screen.findByLabelText("1ページ目のメッセージ1")).toHaveValue("旅のはじまり");
      expect(screen.getByLabelText("ページのサイズ（片面）")).toHaveValue("1");
      expect(screen.getByTestId("album-photo-count")).toHaveTextContent("全ページの写真枠 2枠 / 写真 2枚");

      fireEvent.click(screen.getByRole("button", { name: "1ページ目を後ろへ移動" }));
      expect(screen.getByLabelText("2ページ目のメッセージ1")).toHaveValue("旅のはじまり");
      fireEvent.click(screen.getByRole("button", { name: "1ページ目を削除" }));
      expect(screen.getAllByTestId("album-page-item")).toHaveLength(1);
      fireEvent.click(screen.getByRole("button", { name: "保存する" }));

      await waitFor(() => expect(mockSavePortfolio).toHaveBeenCalled());
      const pages = mockSavePortfolio.mock.calls[0][1].templateSettings.pages;
      expect(pages).toHaveLength(1);
      expect(pages[0].frameTemplateNo).toBe(1);
      expect(pages[0].messages).toEqual(["旅のはじまり"]);
    });

    it("ページが上限（100ページ）に達した場合は、ページを追加できないこと", async () => {
      mockGetPortfolioDetail.mockResolvedValue({
        ...albumDetail,
        templateSettings: {
          ...albumDetail.templateSettings,
          pages: Array.from({ length: 100 }, () => ({ frameTemplateNo: 2, frame: frameDefinition(1, 0) })),
        },
      });
      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);

      expect(await screen.findByRole("button", { name: "＋ページを追加" })).toBeDisabled();
      expect(screen.getByTestId("album-page-count")).toHaveTextContent(
        "100 / 100ページ（上限に達したため追加できません）"
      );
    });

    it("プレビューでは、入力中のテーマ・説明文を載せた表紙の後に見開きのアルバムを表示し、＜＞ボタンでページを捲れること", async () => {
      mockGetPortfolioDetail.mockResolvedValue(albumDetail);
      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);

      fireEvent.change(await screen.findByLabelText(/テーマ/, { selector: "#portfolio-theme" }), {
        target: { value: "京都の旅" },
      });
      fireEvent.click(await screen.findByRole("button", { name: "プレビューを表示" }));

      const dialog = screen.getByRole("dialog", { name: "プレビュー" });
      const cover = within(dialog).getByRole("group", { name: "表紙" });
      expect(within(cover).getByText("京都の旅")).toBeInTheDocument();
      expect(within(cover).getByText("説明文")).toBeInTheDocument();
      expect(within(dialog).getByTestId("album-page-indicator")).toHaveTextContent("表紙 / 全2ページ");

      fireEvent.click(within(dialog).getByRole("button", { name: "次のページ" }));
      await waitFor(() =>
        expect(within(dialog).getByTestId("album-page-indicator")).toHaveTextContent("1ページ目 / 全2ページ")
      );
      expect(within(dialog).getByText("旅のはじまり")).toBeInTheDocument();
      fireEvent.click(within(dialog).getByRole("button", { name: "次のページ" }));
      await waitFor(() =>
        expect(within(dialog).getByTestId("album-page-indicator")).toHaveTextContent("2ページ目 / 全2ページ")
      );
    });
  });

  describe("地図型", () => {
    it("地図に表示されない写真に、緯度・経度の未登録・位置情報の非公開の理由を赤字で表示し、枚数を表示すること", async () => {
      mockGetPortfolioDetail.mockResolvedValue(mapDetail);

      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);
      await screen.findByDisplayValue("日本の自然");

      // 撮影場所を登録・公開済みの写真には警告を表示しない
      expect(screen.queryByTestId("portfolio-photo-map-warning-5")).not.toBeInTheDocument();
      const noLocation = screen.getByTestId("portfolio-photo-map-warning-8");
      expect(noLocation).toHaveTextContent("緯度・経度が登録されていないため、地図に表示されません");
      expect(noLocation).toHaveClass("text-red-700");
      const locationPrivate = screen.getByTestId("portfolio-photo-map-warning-9");
      expect(locationPrivate).toHaveTextContent("位置情報を非公開にしているため、地図に表示されません");
      expect(locationPrivate).toHaveClass("text-red-700");
      // 警告は、その写真の一覧の項目の中に表示する
      const items = screen.getAllByTestId("portfolio-photo-item");
      expect(within(items[1]).getByTestId("portfolio-photo-map-warning-8")).toBeInTheDocument();
      expect(within(items[2]).getByTestId("portfolio-photo-map-warning-9")).toBeInTheDocument();

      const count = screen.getByTestId("map-unmappable-count");
      expect(count).toHaveTextContent("2枚の写真は地図に表示されません");
      expect(count).toHaveClass("text-red-700");
      // 編集画面は撮影場所の緯度・経度を持たないため、プレビューは表示しない
      expect(screen.queryByRole("button", { name: "プレビューを表示" })).not.toBeInTheDocument();
    });

    it("地図型以外のテンプレートでは、地図に表示されない旨の警告を表示しないこと", async () => {
      mockGetPortfolioDetail.mockResolvedValue({ ...mapDetail, templateKbn: "grid" as const, templateSettings: { rows: [] } });

      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);
      await screen.findByDisplayValue("日本の自然");

      expect(screen.queryByTestId("portfolio-photo-map-warning-8")).not.toBeInTheDocument();
      expect(screen.queryByTestId("map-unmappable-count")).not.toBeInTheDocument();
    });

    it("地図に表示できる写真が1枚もない場合、公開時にエラーを表示し、公開しないこと", async () => {
      mockGetPortfolioDetail.mockResolvedValue({
        ...mapDetail,
        photoList: mapDetail.photoList.slice(1),
      });

      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);
      await screen.findByDisplayValue("日本の自然");
      expect(screen.getByTestId("map-unmappable-count")).toHaveTextContent(
        "2枚の写真は地図に表示されません（公開するには、地図に表示できる写真を1枚以上選択してください）"
      );
      fireEvent.click(screen.getByRole("button", { name: "公開する" }));

      expect(
        screen.getByText(
          "地図に表示できる写真（緯度・経度が登録され、位置情報を公開している写真）がないため公開できません"
        )
      ).toBeInTheDocument();
      expect(mockUpdatePortfolioStatus).not.toHaveBeenCalled();
      expect(screen.getByTestId("portfolio-status")).toHaveTextContent("下書き");
    });

    it("地図に表示できる写真が1枚以上ある場合、地図に表示されない写真があっても公開できること", async () => {
      mockGetPortfolioDetail.mockResolvedValue(mapDetail);
      mockUpdatePortfolioStatus.mockResolvedValue({ isSuccess: true, message: "ポートフォリオを公開しました。" });

      render(<PortfolioEditForm accountId="user1" initialPortfolioNo={3} />);
      await screen.findByDisplayValue("日本の自然");
      fireEvent.click(screen.getByRole("button", { name: "公開する" }));

      await waitFor(() => {
        expect(mockUpdatePortfolioStatus).toHaveBeenCalledWith("user1", 3, "published");
      });
    });
  });
});
