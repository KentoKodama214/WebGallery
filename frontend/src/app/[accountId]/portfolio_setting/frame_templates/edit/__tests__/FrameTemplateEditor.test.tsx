import { fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import "@testing-library/jest-dom";
import { FrameTemplateEditor } from "../FrameTemplateEditor";

const mockGetFrameTemplate = jest.fn();
const mockSaveFrameTemplate = jest.fn();
const mockDeleteFrameTemplate = jest.fn();

jest.mock("@/lib/api/client", () => ({
  getFrameTemplate: (...args: unknown[]) => mockGetFrameTemplate(...args),
  saveFrameTemplate: (...args: unknown[]) => mockSaveFrameTemplate(...args),
  deleteFrameTemplate: (...args: unknown[]) => mockDeleteFrameTemplate(...args),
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

// jsdom は PointerEvent を持たず、ポインタ操作の座標（clientX・clientY）を渡せないため、MouseEvent で代用する
class TestPointerEvent extends MouseEvent {
  pointerId: number;
  constructor(type: string, init: PointerEventInit = {}) {
    super(type, init);
    this.pointerId = init.pointerId ?? 1;
  }
}

/** 台紙・枠の大きさ（px）。保存済みの額縁テンプレートの台紙（横 300mm）では、1px が 0.3mm になる */
const RECT = { left: 0, top: 0, width: 1000, height: 700, right: 1000, bottom: 700, x: 0, y: 0 };

/** 保存済みの額縁テンプレート（四つ切・外枠 2.5mm のため台紙は 300×249mm。写真枠2・メッセージ枠1） */
const savedTemplate = {
  frameTemplateNo: 4,
  templateName: "横長 2枚組",
  frameDefinition: {
    size: { width: 305, height: 254 },
    background: { color: "#f5f0e6" },
    border: { color: "#3b2a1a", width: 2.5 },
    slots: [
      { x: 15, y: 25, width: 120, height: 150, rotation: 0, borderColor: "#ffffff", borderWidth: 3, shadow: true },
      { x: 165, y: 25, width: 120, height: 150, rotation: 0, borderColor: "#ffffff", borderWidth: 3, shadow: false },
    ],
    texts: [
      { x: 30, y: 200, width: 240, rotation: 0, fontFamily: "mincho", fontSize: 9, color: "#333333", align: "center", bold: false },
    ],
  },
  createdAt: "2026-01-01T00:00:00+09:00",
  updatedAt: "2026-01-01T00:00:00+09:00",
};

/** 保存済みの額縁テンプレートの台紙の左上からの実寸（mm）を、台紙（300×249mm）に対する % にする */
function matPercent(mm: number, axis: "x" | "y"): string {
  return `${(mm * 100) / (axis === "x" ? 300 : 249)}%`;
}

/** 数値の入力欄の値を取得する */
function numberValue(label: RegExp): number {
  return Number((screen.getByLabelText(label) as HTMLInputElement).value);
}

/** 選択欄で、表示名に対応する選択肢の値を取得する */
function selectValueOf(select: HTMLElement, label: string): string {
  return within(select).getByRole("option", { name: label }).getAttribute("value")!;
}

/** 保存したリクエストの額縁定義 */
function savedDefinition() {
  return mockSaveFrameTemplate.mock.calls.at(-1)![1].frameDefinition as {
    size: { width: number; height: number };
    shadow: boolean;
    slots: { x: number; y: number; width: number; height: number; rotation: number }[];
    texts: { fontFamily: string; bold: boolean; italic: boolean }[];
  };
}

describe("FrameTemplateEditor", () => {
  const originalPointerEvent = window.PointerEvent;

  beforeAll(() => {
    window.PointerEvent = TestPointerEvent as unknown as typeof PointerEvent;
  });

  afterAll(() => {
    window.PointerEvent = originalPointerEvent;
  });

  beforeEach(() => {
    jest.clearAllMocks();
    mockUseAuth.mockReturnValue({ user: { accountId: "user1", accountNo: 1 } });
    jest.spyOn(HTMLElement.prototype, "getBoundingClientRect").mockReturnValue({
      ...RECT,
      toJSON: () => RECT,
    } as DOMRect);
  });

  afterEach(() => {
    jest.restoreAllMocks();
  });

  describe("新規作成", () => {
    it("既定の額縁（写真枠3・メッセージ枠1）を表示し、写真枠には当てはめる順の番号を表示すること", () => {
      render(<FrameTemplateEditor accountId="user1" />);

      expect(screen.getByRole("heading", { name: "額縁テンプレート作成" })).toBeInTheDocument();
      expect(screen.getByTestId("frame-element-count")).toHaveTextContent("写真枠 3/30・メッセージ枠 1/10");
      expect(screen.getByRole("button", { name: "写真枠1" })).toBeInTheDocument();
      expect(screen.getByText("写真3")).toBeInTheDocument();
      expect(screen.getByRole("heading", { name: "額縁" })).toBeInTheDocument();
    });

    it("テンプレート名が未入力の場合はエラーを表示し、保存しないこと", async () => {
      render(<FrameTemplateEditor accountId="user1" />);

      fireEvent.click(screen.getByRole("button", { name: "登録する" }));

      expect(await screen.findByText("テンプレート名を入力してください")).toBeInTheDocument();
      expect(mockSaveFrameTemplate).not.toHaveBeenCalled();
    });

    it("写真枠をすべて削除した場合はエラーを表示し、保存しないこと", async () => {
      render(<FrameTemplateEditor accountId="user1" />);

      for (let i = 0; i < 3; i++) {
        fireEvent.keyDown(screen.getByRole("button", { name: "写真枠1" }), { key: "Delete" });
      }
      fireEvent.change(screen.getByLabelText(/テンプレート名/), { target: { value: "メッセージだけ" } });
      fireEvent.click(screen.getByRole("button", { name: "登録する" }));

      expect(await screen.findByText("写真枠を1つ以上配置してください")).toBeInTheDocument();
      expect(mockSaveFrameTemplate).not.toHaveBeenCalled();
    });

    it("写真枠・メッセージ枠を追加すると、追加した枠を選択してその設定を表示すること", () => {
      render(<FrameTemplateEditor accountId="user1" />);

      fireEvent.click(screen.getByRole("button", { name: "＋写真枠" }));
      expect(screen.getByRole("heading", { name: "写真枠4" })).toBeInTheDocument();
      expect(screen.getByRole("button", { name: "写真枠4" })).toHaveAttribute("aria-pressed", "true");

      fireEvent.click(screen.getByRole("button", { name: "＋メッセージ枠" }));
      expect(screen.getByRole("heading", { name: "メッセージ枠2" })).toBeInTheDocument();
      expect(screen.getByTestId("frame-element-count")).toHaveTextContent("写真枠 4/30・メッセージ枠 2/10");
    });

    it("登録すると額縁定義を送り、以降の保存が同じ額縁テンプレートに対して行われるよう編集用URLへ切り替えること", async () => {
      mockSaveFrameTemplate.mockResolvedValue({ message: "額縁テンプレートを登録しました。", frameTemplateNo: 7 });

      render(<FrameTemplateEditor accountId="user1" />);

      fireEvent.change(screen.getByLabelText(/テンプレート名/), { target: { value: "  ワイド 3枚組 " } });
      fireEvent.click(screen.getByRole("button", { name: "登録する" }));

      expect(await screen.findByText("額縁テンプレートを登録しました。")).toBeInTheDocument();
      const [accountId, data, frameTemplateNo] = mockSaveFrameTemplate.mock.calls[0];
      expect(accountId).toBe("user1");
      expect(frameTemplateNo).toBeUndefined();
      expect(data.templateName).toBe("ワイド 3枚組");
      expect(savedDefinition().slots).toHaveLength(3);
      expect(savedDefinition().texts).toHaveLength(1);
      expect(mockReplace).toHaveBeenCalledWith("/user1/portfolio_setting/frame_templates/edit?frameTemplateNo=7");

      // 登録後の保存は更新になる
      fireEvent.click(screen.getByRole("button", { name: "閉じる" }));
      fireEvent.click(screen.getByRole("button", { name: "保存する" }));
      await waitFor(() => expect(mockSaveFrameTemplate).toHaveBeenCalledTimes(2));
      expect(mockSaveFrameTemplate.mock.calls[1][2]).toBe(7);
    });

    it("保存に失敗した場合は、エラーを表示すること", async () => {
      mockSaveFrameTemplate.mockRejectedValue(new Error("額縁の設定内容に誤りがあります。"));

      render(<FrameTemplateEditor accountId="user1" />);

      fireEvent.change(screen.getByLabelText(/テンプレート名/), { target: { value: "額縁" } });
      fireEvent.click(screen.getByRole("button", { name: "登録する" }));

      expect(await screen.findByText("額縁の設定内容に誤りがあります。")).toBeInTheDocument();
      expect(mockReplace).not.toHaveBeenCalled();
    });
  });

  describe("キャンバスの操作", () => {
    it("写真枠をドラッグすると、ポインタの移動量を実寸（mm）に換算して移動すること", async () => {
      mockGetFrameTemplate.mockResolvedValue(savedTemplate);
      render(<FrameTemplateEditor accountId="user1" initialFrameTemplateNo={4} />);

      const box = await screen.findByRole("button", { name: "写真枠2" });
      fireEvent.pointerDown(box, { button: 0, pointerId: 1, clientX: 100, clientY: 100 });
      fireEvent.pointerMove(box, { pointerId: 1, clientX: 200, clientY: 170 });
      fireEvent.pointerUp(box, { pointerId: 1 });

      // 台紙は横 300mm が 1000px のため、横 100px・縦 70px の移動は 30mm・21mm
      expect(screen.getByRole("heading", { name: "写真枠2" })).toBeInTheDocument();
      expect(screen.getByLabelText(/^左/)).toHaveAccessibleName(/mm/);
      expect(numberValue(/^左/)).toBe(195);
      expect(numberValue(/^上/)).toBe(46);
      expect(box.style.left).toBe(matPercent(195, "x"));
      expect(box.style.top).toBe(matPercent(46, "y"));
    });

    it("ドラッグ中は他の枠の端に近づくと吸着して補助線を表示し、ドラッグを終えると補助線を消すこと", async () => {
      mockGetFrameTemplate.mockResolvedValue(savedTemplate);
      render(<FrameTemplateEditor accountId="user1" initialFrameTemplateNo={4} />);

      // 写真枠2（左 165mm）を 148.8mm（496px）左へ動かすと左端が 16.2mm になり、写真枠1の左端（15mm）に吸着する
      // （吸着する範囲は 6px＝1.8mm）
      const box = await screen.findByRole("button", { name: "写真枠2" });
      fireEvent.pointerDown(box, { button: 0, pointerId: 1, clientX: 600, clientY: 100 });
      fireEvent.pointerMove(box, { pointerId: 1, clientX: 104, clientY: 100 });
      expect(numberValue(/^左/)).toBe(15);
      expect(screen.getAllByTestId("frame-guide-vertical").map((guide) => guide.style.left)).toContain(matPercent(15, "x"));

      // Alt キーを押している間は吸着しない
      fireEvent.pointerMove(box, { pointerId: 1, clientX: 104, clientY: 100, altKey: true });
      expect(numberValue(/^左/)).toBe(16.2);

      fireEvent.pointerUp(box, { pointerId: 1 });
      expect(screen.queryByTestId("frame-guide-vertical")).not.toBeInTheDocument();
      expect(screen.queryByTestId("frame-guide-horizontal")).not.toBeInTheDocument();
    });

    it("右下のつまみをドラッグすると写真枠の大きさを、上のつまみをドラッグすると傾きを変えること", async () => {
      mockGetFrameTemplate.mockResolvedValue(savedTemplate);
      render(<FrameTemplateEditor accountId="user1" initialFrameTemplateNo={4} />);

      const box = await screen.findByRole("button", { name: "写真枠2" });
      fireEvent.focus(box);
      const resize = screen.getByTestId("frame-handle-resize");
      fireEvent.pointerDown(resize, { button: 0, pointerId: 2, clientX: 0, clientY: 0 });
      fireEvent.pointerMove(resize, { pointerId: 2, clientX: 50, clientY: -70 });
      fireEvent.pointerUp(resize, { pointerId: 2 });
      // 横 50px・縦 -70px は 15mm・-21mm
      expect(numberValue(/^横幅/)).toBe(135);
      expect(numberValue(/^縦幅/)).toBe(129);

      // 回転の軸は枠の中心（500, 350）。中心の右へポインタを動かすと、上のつまみが右を向く 90° になる
      const rotate = screen.getByTestId("frame-handle-rotate");
      fireEvent.pointerDown(rotate, { button: 0, pointerId: 3, clientX: 500, clientY: 0 });
      fireEvent.pointerMove(rotate, { pointerId: 3, clientX: 900, clientY: 350 });
      expect(numberValue(/^傾き/)).toBe(90);
      // 0° 付近は 0° に吸着する
      fireEvent.pointerMove(rotate, { pointerId: 3, clientX: 510, clientY: 0 });
      expect(numberValue(/^傾き/)).toBe(0);
      // Shift キーを押している間は 15° 刻みにする
      fireEvent.pointerMove(rotate, { pointerId: 3, clientX: 900, clientY: 100, shiftKey: true });
      expect(numberValue(/^傾き/) % 15).toBe(0);
      fireEvent.pointerUp(rotate, { pointerId: 3 });
    });

    it("メッセージ枠を写真枠より手前に重ね、選択しても重なり順を変えず、選択中の枠のつまみはすべての枠より手前に描画すること", async () => {
      mockGetFrameTemplate.mockResolvedValue(savedTemplate);
      render(<FrameTemplateEditor accountId="user1" initialFrameTemplateNo={4} />);

      const slot = await screen.findByRole("button", { name: "写真枠1" });
      const text = screen.getByRole("button", { name: "メッセージ枠1" });
      fireEvent.focus(slot);

      expect(Number(text.style.zIndex)).toBeGreaterThan(Number(slot.style.zIndex));
      // つまみは枠の中ではなく、すべての枠より手前の選択中の枠のレイヤーに描画する
      const selectionLayer = screen.getByTestId("frame-selection");
      expect(within(slot).queryByTestId("frame-handle-resize")).not.toBeInTheDocument();
      expect(within(selectionLayer).getByTestId("frame-handle-resize")).toBeInTheDocument();
      expect(Number(selectionLayer.style.zIndex)).toBeGreaterThan(Number(text.style.zIndex));
      expect(selectionLayer.style.left).toBe(slot.style.left);
      expect(selectionLayer.style.width).toBe(slot.style.width);
    });

    it("選択中の枠を動かさずにもう一度クリックすると、その位置で下に重なっている枠を選択すること", async () => {
      mockGetFrameTemplate.mockResolvedValue(savedTemplate);
      render(<FrameTemplateEditor accountId="user1" initialFrameTemplateNo={4} />);

      const slot = await screen.findByRole("button", { name: "写真枠1" });
      const text = screen.getByRole("button", { name: "メッセージ枠1" });
      // メッセージ枠が写真枠1に重なっている位置（手前のものから順に返る）
      const original = document.elementsFromPoint;
      document.elementsFromPoint = jest.fn(() => [text, slot]);
      try {
        // 1回目のクリックは手前のメッセージ枠を選択する
        fireEvent.pointerDown(text, { button: 0, pointerId: 1, clientX: 100, clientY: 100 });
        fireEvent.pointerUp(text, { pointerId: 1, clientX: 100, clientY: 100 });
        expect(screen.getByRole("heading", { name: "メッセージ枠1" })).toBeInTheDocument();

        // 2回目は下の写真枠1を選択し、さらにクリックすると一番手前のメッセージ枠に戻る
        fireEvent.pointerDown(text, { button: 0, pointerId: 2, clientX: 101, clientY: 100 });
        fireEvent.pointerUp(text, { pointerId: 2, clientX: 101, clientY: 100 });
        expect(screen.getByRole("heading", { name: "写真枠1" })).toBeInTheDocument();
        expect(slot).toHaveFocus();
        expect(numberValue(/^左/)).toBe(15);

        fireEvent.pointerDown(slot, { button: 0, pointerId: 4, clientX: 100, clientY: 100 });
        fireEvent.pointerUp(slot, { pointerId: 4, clientX: 100, clientY: 100 });
        expect(screen.getByRole("heading", { name: "メッセージ枠1" })).toBeInTheDocument();

        // ドラッグした場合は、下の枠を選択しない
        fireEvent.pointerDown(text, { button: 0, pointerId: 5, clientX: 100, clientY: 100 });
        fireEvent.pointerMove(text, { pointerId: 5, clientX: 110, clientY: 100 });
        fireEvent.pointerUp(text, { pointerId: 5, clientX: 110, clientY: 100 });
        expect(screen.getByRole("heading", { name: "メッセージ枠1" })).toBeInTheDocument();
      } finally {
        document.elementsFromPoint = original;
      }
    });

    it("選択中の枠は矢印キーで移動（Shift キーで大きく移動）でき、Delete キーで削除できること", async () => {
      mockGetFrameTemplate.mockResolvedValue(savedTemplate);
      render(<FrameTemplateEditor accountId="user1" initialFrameTemplateNo={4} />);

      const box = await screen.findByRole("button", { name: "メッセージ枠1" });
      fireEvent.focus(box);
      fireEvent.keyDown(box, { key: "ArrowRight" });
      fireEvent.keyDown(box, { key: "ArrowUp", shiftKey: true });
      // 1回で 1mm、Shift キーで 10mm 動かす
      expect(numberValue(/^左/)).toBe(31);
      expect(numberValue(/^上/)).toBe(190);

      fireEvent.keyDown(box, { key: "Delete" });
      expect(screen.queryByRole("button", { name: "メッセージ枠1" })).not.toBeInTheDocument();
      expect(screen.getByRole("heading", { name: "額縁" })).toBeInTheDocument();
    });
  });

  describe("設定パネル", () => {
    it("写真用紙の判は向きを保ったまま変更し、向きを切り替えると縦横を入れ替えること", async () => {
      mockGetFrameTemplate.mockResolvedValue(savedTemplate);
      render(<FrameTemplateEditor accountId="user1" initialFrameTemplateNo={4} />);

      const sizeSelect = await screen.findByLabelText("サイズ");
      expect(sizeSelect).toHaveDisplayValue("四つ切（305×254mm）");
      fireEvent.click(screen.getByLabelText("縦長"));
      expect(sizeSelect).toHaveDisplayValue("四つ切（305×254mm）");
      fireEvent.change(sizeSelect, { target: { value: selectValueOf(sizeSelect, "半切（432×356mm）") } });
      expect(numberValue(/^横（mm）/)).toBe(356);
      expect(numberValue(/^縦（mm）/)).toBe(432);
    });

    it("A判は選んだ向きのまま変更し、向きを切り替えると反対向きの選択肢になること", async () => {
      mockGetFrameTemplate.mockResolvedValue(savedTemplate);
      mockSaveFrameTemplate.mockResolvedValue({ message: "額縁テンプレートを更新しました。", frameTemplateNo: 4 });
      render(<FrameTemplateEditor accountId="user1" initialFrameTemplateNo={4} />);

      const sizeSelect = await screen.findByLabelText("サイズ");
      fireEvent.change(sizeSelect, { target: { value: selectValueOf(sizeSelect, "A3 縦（297×420mm）") } });
      expect(numberValue(/^横（mm）/)).toBe(297);
      expect(numberValue(/^縦（mm）/)).toBe(420);
      expect(screen.getByLabelText("縦長")).toBeChecked();
      fireEvent.click(screen.getByLabelText("横長"));
      expect(sizeSelect).toHaveDisplayValue("A3 横（420×297mm）");
      fireEvent.change(sizeSelect, { target: { value: selectValueOf(sizeSelect, "A2 縦（420×594mm）") } });
      expect(numberValue(/^横（mm）/)).toBe(420);
      expect(numberValue(/^縦（mm）/)).toBe(594);
      fireEvent.change(sizeSelect, { target: { value: selectValueOf(sizeSelect, "A4 縦（210×297mm）") } });
      expect(numberValue(/^横（mm）/)).toBe(210);
      expect(numberValue(/^縦（mm）/)).toBe(297);

      fireEvent.click(screen.getByRole("button", { name: "保存する" }));
      await waitFor(() => expect(mockSaveFrameTemplate).toHaveBeenCalled());
      expect(savedDefinition().size).toEqual({ width: 210, height: 297 });
      expect(mockSaveFrameTemplate.mock.calls[0][2]).toBe(4);
    });

    it("数値の入力欄は空欄・範囲外の途中の値も入力でき、確定時に範囲内へ収めること", async () => {
      mockGetFrameTemplate.mockResolvedValue(savedTemplate);
      mockSaveFrameTemplate.mockResolvedValue({ message: "額縁テンプレートを更新しました。", frameTemplateNo: 4 });
      render(<FrameTemplateEditor accountId="user1" initialFrameTemplateNo={4} />);

      // 横（mm）：消して打ち直す途中の値（空欄・最小値未満の「4」）も表示し、範囲内の「420」になった時点で反映する
      const widthInput = (await screen.findByLabelText(/^横（mm）/)) as HTMLInputElement;
      fireEvent.focus(widthInput);
      fireEvent.change(widthInput, { target: { value: "" } });
      expect(widthInput.value).toBe("");
      fireEvent.change(widthInput, { target: { value: "4" } });
      expect(widthInput.value).toBe("4");
      fireEvent.change(widthInput, { target: { value: "420" } });
      fireEvent.blur(widthInput);
      expect(numberValue(/^横（mm）/)).toBe(420);

      // 縦（mm）：範囲外の値は確定時（Enter キー）に範囲内へ収める
      const heightInput = screen.getByLabelText(/^縦（mm）/) as HTMLInputElement;
      fireEvent.change(heightInput, { target: { value: "10" } });
      fireEvent.keyDown(heightInput, { key: "Enter" });
      expect(numberValue(/^縦（mm）/)).toBe(50);

      // 外枠の太さ：空欄のまま確定すると元の値に戻す
      const borderInput = screen.getByLabelText(/^外枠の太さ/) as HTMLInputElement;
      fireEvent.change(borderInput, { target: { value: "" } });
      fireEvent.blur(borderInput);
      expect(numberValue(/^外枠の太さ/)).toBe(2.5);

      // 写真枠の傾き：マイナスの値も入力できる
      fireEvent.focus(screen.getByRole("button", { name: "写真枠1" }));
      const rotationInput = screen.getByLabelText(/^傾き/) as HTMLInputElement;
      fireEvent.change(rotationInput, { target: { value: "-12.5" } });
      fireEvent.blur(rotationInput);
      expect(numberValue(/^傾き/)).toBe(-12.5);

      fireEvent.click(screen.getByRole("button", { name: "保存する" }));
      await waitFor(() => expect(mockSaveFrameTemplate).toHaveBeenCalled());
      expect(savedDefinition().size).toEqual({ width: 420, height: 50 });
      expect(savedDefinition().slots[0].rotation).toBe(-12.5);
    });

    it("メッセージ枠のフォント・太字・斜体を変更でき、確認用の文面はキャンバスに表示するが保存しないこと", async () => {
      mockGetFrameTemplate.mockResolvedValue(savedTemplate);
      mockSaveFrameTemplate.mockResolvedValue({ message: "額縁テンプレートを更新しました。", frameTemplateNo: 4 });
      render(<FrameTemplateEditor accountId="user1" initialFrameTemplateNo={4} />);

      fireEvent.focus(await screen.findByRole("button", { name: "メッセージ枠1" }));
      fireEvent.change(screen.getByLabelText("フォント"), { target: { value: "script" } });
      fireEvent.click(screen.getByLabelText("太字"));
      fireEvent.click(screen.getByLabelText("斜体"));
      fireEvent.change(screen.getByLabelText("確認用の文面"), { target: { value: "Spring has come" } });
      expect(screen.getByTestId("frame-text")).toHaveTextContent("Spring has come");
      expect(screen.getByTestId("frame-text")).toHaveStyle({ fontWeight: "700", fontStyle: "italic" });

      fireEvent.click(screen.getByRole("button", { name: "保存する" }));
      await waitFor(() => expect(mockSaveFrameTemplate).toHaveBeenCalled());
      expect(savedDefinition().texts[0]).toMatchObject({ fontFamily: "script", bold: true, italic: true });
      expect(JSON.stringify(mockSaveFrameTemplate.mock.calls[0][1])).not.toContain("Spring has come");
    });

    it("額縁の影は既定で付け、チェックを外すとキャンバスの額縁から影を消し、影を付けない設定で保存すること", async () => {
      mockSaveFrameTemplate.mockResolvedValue({ message: "額縁テンプレートを登録しました。", frameTemplateNo: 7 });
      render(<FrameTemplateEditor accountId="user1" />);

      const checkbox = screen.getByRole("checkbox", { name: "額縁に影を付ける" });
      expect(checkbox).toBeChecked();
      expect(screen.getByTestId("frame-canvas").style.boxShadow).not.toBe("");

      fireEvent.click(checkbox);
      expect(checkbox).not.toBeChecked();
      expect(screen.getByTestId("frame-canvas").style.boxShadow).toBe("");

      fireEvent.change(screen.getByLabelText(/テンプレート名/), { target: { value: "影なし" } });
      fireEvent.click(screen.getByRole("button", { name: "登録する" }));
      await waitFor(() => expect(mockSaveFrameTemplate).toHaveBeenCalled());
      expect(savedDefinition().shadow).toBe(false);
    });

    it("選択中の写真枠を複製すると、少しずらした写真枠を末尾に追加すること", async () => {
      mockGetFrameTemplate.mockResolvedValue(savedTemplate);
      render(<FrameTemplateEditor accountId="user1" initialFrameTemplateNo={4} />);

      fireEvent.focus(await screen.findByRole("button", { name: "写真枠1" }));
      fireEvent.click(screen.getByRole("button", { name: "複製" }));

      expect(screen.getByRole("heading", { name: "写真枠3" })).toBeInTheDocument();
      // 10mm ずつずらす
      expect(numberValue(/^左/)).toBe(25);
      expect(numberValue(/^上/)).toBe(35);
    });

    it("写真枠のサイズを写真のプリントサイズから選ぶと、向きを保ったまま大きさを変え、台紙からはみ出す位置は台紙の内側へ詰めること", async () => {
      mockGetFrameTemplate.mockResolvedValue(savedTemplate);
      mockSaveFrameTemplate.mockResolvedValue({ message: "額縁テンプレートを更新しました。", frameTemplateNo: 4 });
      render(<FrameTemplateEditor accountId="user1" initialFrameTemplateNo={4} />);

      // 写真枠2（左 165mm・上 25mm・120×150mm の縦長）。台紙は 300×249mm
      fireEvent.focus(await screen.findByRole("button", { name: "写真枠2" }));
      const sizeSelect = screen.getByLabelText("サイズ");
      expect(sizeSelect).toHaveDisplayValue("カスタム");
      expect(screen.getByLabelText("縦長")).toBeChecked();

      // 2L判は縦長のまま 127×178mm にする
      fireEvent.change(sizeSelect, { target: { value: selectValueOf(sizeSelect, "2L判（178×127mm）") } });
      expect(numberValue(/^横幅/)).toBe(127);
      expect(numberValue(/^縦幅/)).toBe(178);
      expect(numberValue(/^左/)).toBe(165);
      expect(sizeSelect).toHaveDisplayValue("2L判（178×127mm）");

      // 横長に切り替えると 178×127mm になり、右端がはみ出さないよう左を 300-178=122mm に詰める
      fireEvent.click(screen.getByLabelText("横長"));
      expect(numberValue(/^横幅/)).toBe(178);
      expect(numberValue(/^縦幅/)).toBe(127);
      expect(numberValue(/^左/)).toBe(122);

      // 台紙（縦 249mm）に収まらないサイズは選べない
      expect(within(sizeSelect).getByRole("option", { name: "A4 縦（210×297mm）（台紙に収まりません）" })).toBeDisabled();
      expect(within(sizeSelect).getByRole("option", { name: "四つ切（305×254mm）（台紙に収まりません）" })).toBeDisabled();

      // A4 横は 297×210mm。縦長に切り替えると台紙に収まらないため、縦長は選べない
      fireEvent.change(sizeSelect, { target: { value: selectValueOf(sizeSelect, "A4 横（297×210mm）") } });
      expect(numberValue(/^横幅/)).toBe(297);
      expect(numberValue(/^縦幅/)).toBe(210);
      expect(numberValue(/^左/)).toBe(3);
      expect(screen.getByLabelText("縦長")).toBeDisabled();

      fireEvent.click(screen.getByRole("button", { name: "保存する" }));
      await waitFor(() => expect(mockSaveFrameTemplate).toHaveBeenCalled());
      expect(savedDefinition().slots[1]).toMatchObject({ x: 3, y: 25, width: 297, height: 210 });
    });

    it("額縁を小さくしたり外枠を太くしたりすると、台紙からはみ出した枠を台紙の内側に収め、外枠は台紙が残る太さまでにすること", async () => {
      mockGetFrameTemplate.mockResolvedValue(savedTemplate);
      mockSaveFrameTemplate.mockResolvedValue({ message: "額縁テンプレートを更新しました。", frameTemplateNo: 4 });
      render(<FrameTemplateEditor accountId="user1" initialFrameTemplateNo={4} />);

      // 縦を 100mm にすると台紙は 300×95mm になり、写真枠（縦 150mm）は縦 95mm に収まる
      const heightInput = (await screen.findByLabelText(/^縦（mm）/)) as HTMLInputElement;
      fireEvent.change(heightInput, { target: { value: "100" } });
      fireEvent.blur(heightInput);

      // 外枠は (100-10)/2=45mm まで。60mm を入力すると 45mm に収め、台紙は 215×10mm になる
      const borderInput = screen.getByLabelText(/^外枠の太さ/) as HTMLInputElement;
      fireEvent.change(borderInput, { target: { value: "60" } });
      fireEvent.blur(borderInput);
      expect(numberValue(/^外枠の太さ/)).toBe(45);

      fireEvent.focus(screen.getByRole("button", { name: "写真枠2" }));
      expect(numberValue(/^左/)).toBe(165);
      expect(numberValue(/^上/)).toBe(10);
      expect(numberValue(/^横幅/)).toBe(120);
      expect(numberValue(/^縦幅/)).toBe(10);

      fireEvent.click(screen.getByRole("button", { name: "保存する" }));
      await waitFor(() => expect(mockSaveFrameTemplate).toHaveBeenCalled());
      expect(savedDefinition().slots[1]).toMatchObject({ x: 165, y: 10, width: 120, height: 10 });
    });
  });

  describe("編集", () => {
    it("登録済みの額縁テンプレートを読み込んで表示すること", async () => {
      mockGetFrameTemplate.mockResolvedValue(savedTemplate);

      render(<FrameTemplateEditor accountId="user1" initialFrameTemplateNo={4} />);

      expect(await screen.findByDisplayValue("横長 2枚組")).toBeInTheDocument();
      expect(mockGetFrameTemplate).toHaveBeenCalledWith("user1", 4);
      expect(screen.getByRole("heading", { name: "額縁テンプレート編集" })).toBeInTheDocument();
      expect(screen.getByTestId("frame-element-count")).toHaveTextContent("写真枠 2/30・メッセージ枠 1/10");
    });

    it("読み込みに失敗した場合は、エラーと一覧へ戻るリンクを表示すること", async () => {
      mockGetFrameTemplate.mockRejectedValue(new Error("額縁テンプレートが存在しません。"));

      render(<FrameTemplateEditor accountId="user1" initialFrameTemplateNo={4} />);

      expect(await screen.findByText("額縁テンプレートが存在しません。")).toBeInTheDocument();
      expect(screen.getByRole("link", { name: "額縁テンプレート一覧へ戻る" })).toHaveAttribute(
        "href",
        "/user1/portfolio_setting/frame_templates"
      );
    });

    it("削除を確認すると額縁テンプレートを削除し、一覧へ戻ること", async () => {
      mockGetFrameTemplate.mockResolvedValue(savedTemplate);
      mockDeleteFrameTemplate.mockResolvedValue({ message: "額縁テンプレートを削除しました。" });

      render(<FrameTemplateEditor accountId="user1" initialFrameTemplateNo={4} />);

      fireEvent.click(await screen.findByRole("button", { name: "削除" }));
      fireEvent.click(screen.getByRole("button", { name: "削除する" }));

      await waitFor(() => expect(mockPush).toHaveBeenCalledWith("/user1/portfolio_setting/frame_templates"));
      expect(mockDeleteFrameTemplate).toHaveBeenCalledWith("user1", 4);
    });
  });

  it("他人のアカウントの画面を開いた場合は、読み込まずに権限がない旨を表示すること", () => {
    render(<FrameTemplateEditor accountId="other" initialFrameTemplateNo={4} />);

    expect(screen.getByText("この操作を行う権限がありません")).toBeInTheDocument();
    expect(mockGetFrameTemplate).not.toHaveBeenCalled();
  });
});
