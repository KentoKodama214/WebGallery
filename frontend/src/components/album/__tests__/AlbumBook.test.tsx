import { act, fireEvent, render, screen, within } from "@testing-library/react";
import "@testing-library/jest-dom";
import { AlbumBook } from "../AlbumBook";

const PAGE_SIZE = { width: 210, height: 297 };

// jsdom は PointerEvent を持たず、ポインタ操作の座標（clientX）を渡せないため、MouseEvent で代用する
class TestPointerEvent extends MouseEvent {
  pointerId: number;
  constructor(type: string, init: PointerEventInit = {}) {
    super(type, init);
    this.pointerId = init.pointerId ?? 1;
  }
}

/** 見開きの大きさ（px） */
const RECT = { left: 0, top: 0, width: 1000, height: 700, right: 1000, bottom: 700, x: 0, y: 0, toJSON: () => ({}) };

/**
 * ページ番号を表示するだけのページでアルバムを描画する
 *
 * @param pageCount ページ数
 * @returns 描画結果
 */
function renderBook(pageCount: number) {
  return render(
    <AlbumBook
      pageSize={PAGE_SIZE}
      pageCount={pageCount}
      label="テストのアルバム"
      renderPage={(index) => <span>ページ{index + 1}の中身</span>}
    />
  );
}

/** 表示中の（紙の下の）ページのページ番号 */
function visiblePages(): string[] {
  return screen
    .getAllByTestId("album-page")
    .filter((page) => !page.closest("[data-testid='album-leaf']"))
    .map((page) => page.getAttribute("data-page") ?? "");
}

/** 捲り終わるまで進める（テスト環境は Web Animations API がないため、動きなしで次の描画で切り替わる） */
async function finishTurn() {
  await act(async () => {
    jest.runOnlyPendingTimers();
  });
}

describe("AlbumBook", () => {
  const originalPointerEvent = window.PointerEvent;

  beforeAll(() => {
    window.PointerEvent = TestPointerEvent as unknown as typeof PointerEvent;
  });

  afterAll(() => {
    window.PointerEvent = originalPointerEvent;
  });

  beforeEach(() => {
    jest.useFakeTimers();
  });

  afterEach(() => {
    jest.useRealTimers();
  });

  it("最初の見開きは1ページ目を右側に表示し、前のページへは捲れないこと", () => {
    renderBook(5);

    expect(screen.getByRole("region", { name: "テストのアルバム" })).toBeInTheDocument();
    expect(visiblePages()).toEqual(["1"]);
    expect(screen.getByText("ページ1の中身")).toBeInTheDocument();
    expect(screen.getByTestId("album-page-indicator")).toHaveTextContent("1ページ目 / 全5ページ");
    expect(screen.getByRole("button", { name: "前のページ" })).toBeDisabled();
    expect(screen.getByRole("button", { name: "次のページ" })).toBeEnabled();
  });

  it("＞ボタンで次の見開きへ、＜ボタンで前の見開きへ捲り、捲っている間は表に捲る前・裏に捲った先のページを描画すること", async () => {
    renderBook(5);

    fireEvent.click(screen.getByRole("button", { name: "次のページ" }));
    const leaf = screen.getByTestId("album-leaf");
    expect(within(leaf).getAllByTestId("album-page").map((page) => page.getAttribute("data-page"))).toEqual([
      "1",
      "2",
    ]);
    // 紙の下には、捲った先の見開きの右ページを先に描画する
    expect(visiblePages()).toEqual(["3"]);

    await finishTurn();
    expect(screen.queryByTestId("album-leaf")).not.toBeInTheDocument();
    expect(visiblePages()).toEqual(["2", "3"]);
    expect(screen.getByTestId("album-page-indicator")).toHaveTextContent("2〜3ページ目 / 全5ページ");

    fireEvent.click(screen.getByRole("button", { name: "前のページ" }));
    await finishTurn();
    expect(visiblePages()).toEqual(["1"]);
  });

  it("←→キーで捲り、入力欄での操作・修飾キー付きの操作では捲らないこと", async () => {
    render(
      <>
        <input aria-label="入力欄" />
        <AlbumBook pageSize={PAGE_SIZE} pageCount={3} label="アルバム" renderPage={(i) => <span>{i}</span>} />
      </>
    );

    fireEvent.keyDown(screen.getByLabelText("入力欄"), { key: "ArrowRight" });
    fireEvent.keyDown(document, { key: "ArrowRight", ctrlKey: true });
    await finishTurn();
    expect(visiblePages()).toEqual(["1"]);

    fireEvent.keyDown(document, { key: "ArrowRight" });
    await finishTurn();
    expect(visiblePages()).toEqual(["2", "3"]);
    // 最後の見開きではそれ以上捲れない
    fireEvent.keyDown(document, { key: "ArrowRight" });
    expect(screen.queryByTestId("album-leaf")).not.toBeInTheDocument();
    expect(screen.getByRole("button", { name: "次のページ" })).toBeDisabled();

    fireEvent.keyDown(document, { key: "ArrowLeft" });
    await finishTurn();
    expect(visiblePages()).toEqual(["1"]);
  });

  it("ページの右半分を左へドラッグすると紙が傾き、離したときに捲った量が足りなければ元に戻し、十分なら捲り切ること", async () => {
    renderBook(4);
    const spread = screen.getByTestId("album-spread");
    jest.spyOn(spread, "getBoundingClientRect").mockReturnValue(RECT);

    // 横幅の1割だけ動かして離すと元に戻す
    fireEvent.pointerDown(spread, { pointerId: 1, clientX: 900, button: 0 });
    fireEvent.pointerMove(spread, { pointerId: 1, clientX: 800 });
    expect(screen.getByTestId("album-leaf").style.transform).toBe("rotateY(-18deg)");
    fireEvent.pointerUp(spread, { pointerId: 1, clientX: 800 });
    await finishTurn();
    expect(visiblePages()).toEqual(["1"]);

    // 横幅の半分動かして離すと捲り切る
    fireEvent.pointerDown(spread, { pointerId: 2, clientX: 900, button: 0 });
    fireEvent.pointerMove(spread, { pointerId: 2, clientX: 400 });
    expect(screen.getByTestId("album-leaf").style.transform).toBe("rotateY(-90deg)");
    fireEvent.pointerUp(spread, { pointerId: 2, clientX: 400 });
    await finishTurn();
    expect(visiblePages()).toEqual(["2", "3"]);
  });

  it("ページを動かさずに押して離すと、押した側へ捲ること", async () => {
    renderBook(4);
    const spread = screen.getByTestId("album-spread");
    jest.spyOn(spread, "getBoundingClientRect").mockReturnValue(RECT);

    fireEvent.pointerDown(spread, { pointerId: 1, clientX: 900, button: 0 });
    fireEvent.pointerUp(spread, { pointerId: 1, clientX: 901 });
    await finishTurn();
    expect(visiblePages()).toEqual(["2", "3"]);

    fireEvent.pointerDown(spread, { pointerId: 2, clientX: 100, button: 0 });
    fireEvent.pointerUp(spread, { pointerId: 2, clientX: 100 });
    await finishTurn();
    expect(visiblePages()).toEqual(["1"]);
  });

  it("ページがない場合は、その旨を表示すること", () => {
    renderBook(0);

    expect(screen.getByText("ページがありません")).toBeInTheDocument();
  });

  describe("表紙がある場合", () => {
    /**
     * 表紙付きのアルバムを描画する
     *
     * @param pageCount ページ数
     */
    function renderBookWithCover(pageCount: number) {
      return render(
        <AlbumBook
          pageSize={PAGE_SIZE}
          pageCount={pageCount}
          label="テストのアルバム"
          cover={<span>表紙の中身</span>}
          renderPage={(index) => <span>ページ{index + 1}の中身</span>}
        />
      );
    }

    it("最初の見開きは右に表紙だけを表示し、前へは捲れないこと", () => {
      renderBookWithCover(3);

      expect(within(screen.getByRole("group", { name: "表紙" })).getByText("表紙の中身")).toBeInTheDocument();
      expect(screen.queryAllByTestId("album-page")).toHaveLength(0);
      expect(screen.getByTestId("album-page-indicator")).toHaveTextContent("表紙 / 全3ページ");
      expect(screen.getByRole("button", { name: "前のページ" })).toBeDisabled();
    });

    it("表紙を捲ると、紙の表に表紙・裏に表紙の裏を描画し、捲った後は左に表紙の裏・右に1ページ目を表示すること", async () => {
      renderBookWithCover(3);

      fireEvent.click(screen.getByRole("button", { name: "次のページ" }));
      const leaf = screen.getByTestId("album-leaf");
      expect(within(leaf).getByRole("group", { name: "表紙" })).toBeInTheDocument();
      expect(within(leaf).getByTestId("album-cover-back")).toBeInTheDocument();
      // 紙の下には、捲った先の見開きの右ページ（1ページ目）を先に描画する
      expect(visiblePages()).toEqual(["1"]);

      await finishTurn();
      expect(screen.queryByRole("group", { name: "表紙" })).not.toBeInTheDocument();
      expect(screen.getByTestId("album-cover-back")).toBeInTheDocument();
      expect(visiblePages()).toEqual(["1"]);
      expect(screen.getByTestId("album-page-indicator")).toHaveTextContent("1ページ目 / 全3ページ");

      fireEvent.keyDown(document, { key: "ArrowRight" });
      await finishTurn();
      expect(visiblePages()).toEqual(["2", "3"]);
      expect(screen.getByRole("button", { name: "次のページ" })).toBeDisabled();

      // 前へ2回捲ると表紙に戻る
      fireEvent.keyDown(document, { key: "ArrowLeft" });
      await finishTurn();
      fireEvent.keyDown(document, { key: "ArrowLeft" });
      await finishTurn();
      expect(screen.getByRole("group", { name: "表紙" })).toBeInTheDocument();
    });

    it("裏表紙がある場合は、最後のページの後に捲ると、最後の見開きの左に裏表紙だけを表示すること", async () => {
      render(
        <AlbumBook
          pageSize={PAGE_SIZE}
          pageCount={2}
          label="テストのアルバム"
          cover={<span>表紙の中身</span>}
          backCover={<span>裏表紙の中身</span>}
          renderPage={(index) => <span>ページ{index + 1}の中身</span>}
        />
      );

      // 表紙 → 1ページ目 → 2ページ目（右は裏表紙の裏）→ 裏表紙
      for (let i = 0; i < 2; i++) {
        fireEvent.keyDown(document, { key: "ArrowRight" });
        await finishTurn();
      }
      expect(visiblePages()).toEqual(["2"]);
      expect(screen.getByTestId("album-cover-back")).toBeInTheDocument();
      expect(screen.getByTestId("album-page-indicator")).toHaveTextContent("2ページ目 / 全2ページ");

      fireEvent.click(screen.getByRole("button", { name: "次のページ" }));
      // 捲っている紙の表は裏表紙の裏、裏は裏表紙
      const leaf = screen.getByTestId("album-leaf");
      expect(within(leaf).getByTestId("album-cover-back")).toBeInTheDocument();
      expect(within(leaf).getByRole("group", { name: "裏表紙" })).toBeInTheDocument();
      await finishTurn();

      expect(within(screen.getByRole("group", { name: "裏表紙" })).getByText("裏表紙の中身")).toBeInTheDocument();
      expect(screen.queryAllByTestId("album-page")).toHaveLength(0);
      expect(screen.getByTestId("album-page-indicator")).toHaveTextContent("裏表紙 / 全2ページ");
      expect(screen.getByRole("button", { name: "次のページ" })).toBeDisabled();
    });

    it("ページがなくても表紙を表示し、捲れないこと", () => {
      renderBookWithCover(0);

      expect(screen.queryByText("ページがありません")).not.toBeInTheDocument();
      expect(screen.getByRole("group", { name: "表紙" })).toBeInTheDocument();
      expect(screen.getByRole("button", { name: "次のページ" })).toBeDisabled();
    });
  });
});
