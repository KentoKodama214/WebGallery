import { fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import "@testing-library/jest-dom";
import { renderPortfolioLayout } from "../templates/registry";
import type { AlbumPageFrame, MapPhoto, PortfolioLayout, PublicPhoto } from "@/lib/portfolio-api/types";

// 地図型の地図（Leaflet）は jsdom で描画できないため、ピンをボタンとして並べる代替に置き換える
// （地図そのものの振る舞いは components/map/__tests__/PortfolioMap.test.tsx で検証する）
jest.mock("@/components/map/PortfolioMap", () => ({
  PortfolioMap: ({
    pins,
    onSelect,
  }: {
    pins: { locationName: string }[];
    onSelect: (index: number) => void;
  }) => (
    <div data-testid="portfolio-map">
      {pins.map((pin, index) => (
        <button key={index} type="button" data-testid={`map-pin-${index}`} onClick={() => onSelect(index)}>
          ピン：{pin.locationName}
        </button>
      ))}
    </div>
  ),
}));

/** テンプレートに渡すテーマ・説明文（表紙を持つアルバム型だけが使う） */
const SUMMARY = { theme: "旅の記録", description: "" };

function photo(photoNo: number, title = `写真${photoNo}`): PublicPhoto {
  return {
    photoNo,
    // アプリ内の絶対パスは sanitizeImageUrl で許可される
    url: `/photos/${photoNo}.jpg`,
    japaneseTitle: title,
    englishTitle: "",
    direction: "HORIZONTAL",
  };
}

describe("ポートフォリオのテンプレート", () => {
  it("フィーチャー型は写真ごとにテーマ・サブテーマ・説明のセクションを表示し、左右を交互に入れ替えること", () => {
    render(
      <>
        {renderPortfolioLayout({
          __typename: "FeatureLayout",
          sections: [
            { photo: photo(1, "金閣寺"), theme: "日本の自然", subTheme: "京都", description: "金色に輝く" },
            { photo: photo(2), theme: "光と影", subTheme: "", description: "" },
          ],
        }, SUMMARY)}
      </>
    );

    const sections = screen.getAllByTestId("feature-section");
    expect(sections).toHaveLength(2);
    expect(within(sections[0]).getByRole("heading", { name: "日本の自然" })).toBeInTheDocument();
    expect(within(sections[0]).getByText("京都")).toBeInTheDocument();
    expect(within(sections[0]).getByText("金色に輝く")).toBeInTheDocument();
    expect(within(sections[0]).getByRole("img", { name: "金閣寺" })).toHaveAttribute("src", "/photos/1.jpg");
    expect(sections[0].className).toContain("md:flex-row");
    expect(sections[1].className).toContain("md:flex-row-reverse");
    // 未設定のサブテーマ・説明の段落は表示しない（見出しだけになる）
    expect(sections[0].querySelectorAll("p")).toHaveLength(2);
    expect(sections[1].querySelectorAll("p")).toHaveLength(0);
  });

  it("グリッド型は行パターンごとに写真を並べ、横長1枚+縦長1枚は横幅を2:1・縦長を左右どちらにも置けること", () => {
    render(
      <>
        {renderPortfolioLayout({
          __typename: "GridLayout",
          rows: [
            { pattern: "THREE_EQUAL", photos: [1, 2, 3].map((no) => ({ photo: photo(no) })) },
            {
              pattern: "WIDE_NARROW",
              photos: [
                { photo: photo(4) },
                { photo: photo(5) },
              ],
            },
            {
              pattern: "NARROW_WIDE",
              photos: [
                { photo: photo(6) },
                { photo: photo(7) },
              ],
            },
          ],
        }, SUMMARY)}
      </>
    );

    const rows = screen.getAllByTestId("grid-row");
    expect(rows.map((row) => row.dataset.pattern)).toEqual([
      "THREE_EQUAL",
      "WIDE_NARROW",
      "NARROW_WIDE",
    ]);
    expect(within(rows[0]).getAllByRole("img")).toHaveLength(3);
    const wideNarrow = rows[1].querySelectorAll("figure");
    expect((wideNarrow[0] as HTMLElement).style.flex).toContain("2");
    expect((wideNarrow[1] as HTMLElement).style.flex).toContain("1");
    // グリッド型は写真単位の設定を持たないため、キャプションは表示しない
    expect(rows[1].querySelector("figcaption")).toBeNull();
    // 横長は3:2、縦長は3:4で表示する（縦長が右）
    const wideNarrowImages = within(rows[1]).getAllByRole("img");
    expect(wideNarrowImages[0].style.getPropertyValue("aspect-ratio")).toBe("3 / 2");
    expect(wideNarrowImages[1].style.getPropertyValue("aspect-ratio")).toBe("3 / 4");
    // 縦長が左
    const narrowWide = rows[2].querySelectorAll("figure");
    expect((narrowWide[0] as HTMLElement).style.flexGrow).toBe("1");
    expect((narrowWide[1] as HTMLElement).style.flexGrow).toBe("2");
    const narrowWideImages = within(rows[2]).getAllByRole("img");
    expect(narrowWideImages[0].style.getPropertyValue("aspect-ratio")).toBe("3 / 4");
    expect(narrowWideImages[1].style.getPropertyValue("aspect-ratio")).toBe("3 / 2");
  });

  it("グリッド型で管理者により非公開にされた写真の枠（photo が null）は、同じ大きさの空き枠にして行の構成を保つこと", () => {
    render(
      <>
        {renderPortfolioLayout({
          __typename: "GridLayout",
          rows: [
            { pattern: "WIDE_NARROW", photos: [{ photo: null }, { photo: photo(2) }] },
            { pattern: "TWO_EQUAL", photos: [{ photo: photo(3) }, { photo: photo(4) }] },
          ],
        }, SUMMARY)}
      </>
    );

    const rows = screen.getAllByTestId("grid-row");
    expect(rows).toHaveLength(2);
    // 空き枠は横長の枠の位置・大きさのまま残り、画像は表示しない
    const emptyCell = within(rows[0]).getByTestId("grid-empty-cell");
    expect(emptyCell).toBe(rows[0].firstElementChild);
    expect(emptyCell.style.flexGrow).toBe("2");
    expect(emptyCell.style.getPropertyValue("aspect-ratio")).toBe("3 / 2");
    expect(emptyCell).toHaveAttribute("aria-hidden", "true");
    const images = within(rows[0]).getAllByRole("img");
    expect(images).toHaveLength(1);
    expect(images[0].style.getPropertyValue("aspect-ratio")).toBe("3 / 4");
    // 後ろの行の写真は詰めずにそのまま並べる
    expect(within(rows[1]).getAllByRole("img")).toHaveLength(2);
  });

  it("画像URLが許可されたオリジンでない場合は、画像の代わりに写真のタイトルを表示すること", () => {
    render(
      <>
        {renderPortfolioLayout({
          __typename: "GridLayout",
          rows: [
            {
              pattern: "TWO_EQUAL",
              photos: [
                { photo: { ...photo(1, "外部画像"), url: "https://evil.example.com/x.jpg" } },
                { photo: photo(2) },
              ],
            },
          ],
        }, SUMMARY)}
      </>
    );

    expect(screen.queryByRole("img", { name: "外部画像" })).not.toBeInTheDocument();
    expect(screen.getByText("外部画像")).toBeInTheDocument();
  });

  it("額縁型は額縁の中に写真枠・メッセージ枠を配置し、フォント・揃えを小文字の選択肢に変換して描画すること", () => {
    const slot = { x: 5, y: 10, width: 40, height: 60, rotation: -3, borderColor: "#ffffff", borderWidth: 1, shadow: true };
    render(
      <>
        {renderPortfolioLayout({
          __typename: "FrameLayout",
          width: 366,
          height: 254,
          backgroundColor: "#f5f0e6",
          borderColor: "#3b2a1a",
          borderWidth: 2.5,
          shadow: false,
          slots: [
            { ...slot, photo: photo(1, "金閣寺") },
            { ...slot, x: 55, rotation: 0, photo: photo(2, "茶畑") },
          ],
          texts: [
            {
              x: 10,
              y: 80,
              width: 80,
              rotation: 0,
              fontFamily: "MINCHO",
              fontSize: 3,
              color: "#333333",
              align: "CENTER",
              bold: false,
              italic: true,
              text: "春の訪れ",
            },
          ],
        }, SUMMARY)}
      </>
    );

    const frame = screen.getByRole("img", { name: "組写真：金閣寺、茶畑" });
    expect(frame).toHaveStyle({ aspectRatio: "366 / 254" });
    // 額縁の影を付けない設定の場合は、額縁に影を付けない（写真枠の影は写真枠ごとの設定に従う）
    expect(frame.style.boxShadow).toBe("");
    const slots = screen.getAllByTestId("frame-slot");
    expect(slots).toHaveLength(2);
    expect(within(slots[0]).getByAltText("金閣寺")).toHaveAttribute("src", "/photos/1.jpg");
    expect(slots[0]).toHaveStyle({ transform: "rotate(-3deg)" });
    const text = screen.getByText("春の訪れ");
    expect(text).toHaveStyle({ textAlign: "center", fontStyle: "italic" });
    expect(text.style.fontFamily).toContain("Mincho");
  });

  it("額縁型で管理者により非公開にされた写真の枠（photo が null）は、写真を表示せず枠だけを空けること", () => {
    const slot = { x: 5, y: 10, width: 40, height: 60, rotation: 0, borderColor: "#ffffff", borderWidth: 0, shadow: false };
    render(
      <>
        {renderPortfolioLayout({
          __typename: "FrameLayout",
          width: 300,
          height: 300,
          backgroundColor: "#ffffff",
          borderColor: "#000000",
          borderWidth: 0,
          shadow: true,
          slots: [{ ...slot, photo: photo(1) }, { ...slot, photo: null }],
          texts: [],
        }, SUMMARY)}
      </>
    );

    const slots = screen.getAllByTestId("frame-slot");
    expect(slots).toHaveLength(2);
    expect(slots[1].querySelector("img")).toBeNull();
    expect(slots[1]).toBeEmptyDOMElement();
    const frame = screen.getByRole("img", { name: "組写真：写真1" });
    // 額縁の影を付ける設定の場合は、額縁に影を付ける
    expect(frame.style.boxShadow).not.toBe("");
  });

  it("アルバム型は表紙にテーマ・説明文を載せ、表紙を捲るとページを見開きで表示し、各ページの額縁をページの中に縦横比を保って収め、最後に裏表紙を表示すること", async () => {
    const slot = { x: 5, y: 10, width: 40, height: 60, rotation: 0, borderColor: "#ffffff", borderWidth: 0, shadow: false };
    const frame = (width: number, height: number, slots: AlbumPageFrame["slots"]): AlbumPageFrame => ({
      width,
      height,
      backgroundColor: "#ffffff",
      borderColor: "#000000",
      borderWidth: 0,
      shadow: true,
      slots,
      texts: [],
    });
    render(
      <>
        {renderPortfolioLayout({
          __typename: "AlbumLayout",
          pageWidth: 148,
          pageHeight: 210,
          cover: null,
          pages: [
            // ページより横長の額縁は、ページの横幅に合わせる
            { frame: frame(210, 148, [{ ...slot, photo: photo(1, "金閣寺") }]) },
            { frame: frame(148, 210, [{ ...slot, photo: null }]) },
            { frame: frame(148, 210, [{ ...slot, photo: photo(3, "茶畑") }]) },
          ],
          backCover: null,
        }, { theme: "京都の旅", description: "古都を巡った三日間" })}
      </>
    );

    expect(screen.getByRole("region", { name: "フォトアルバム" })).toBeInTheDocument();
    expect(screen.getByTestId("album-spread")).toHaveStyle({ aspectRatio: `${(148 * 2) / 210}` });
    // 最初の見開きは、テーマと説明文を載せた写真なしの表紙だけを表示する
    const cover = screen.getByRole("group", { name: "表紙" });
    expect(within(cover).getByText("京都の旅")).toBeInTheDocument();
    expect(within(cover).getByText("古都を巡った三日間")).toBeInTheDocument();
    expect(within(cover).queryByRole("img")).not.toBeInTheDocument();
    expect(screen.queryByTestId("album-page")).not.toBeInTheDocument();
    expect(screen.getByTestId("album-page-indicator")).toHaveTextContent("表紙 / 全3ページ");

    // 表紙を捲ると、左に表紙の裏、右に1ページ目を表示する
    fireEvent.click(screen.getByRole("button", { name: "次のページ" }));
    await waitFor(() =>
      expect(screen.getByTestId("album-page-indicator")).toHaveTextContent("1ページ目 / 全3ページ")
    );
    expect(screen.getByTestId("album-cover-back")).toBeInTheDocument();
    expect(screen.getByRole("img", { name: "1ページ目の写真：金閣寺" })).toBeInTheDocument();
    // ページより横長の額縁はページの横幅いっぱいに表示する（余白を作らない）
    expect(screen.getByTestId("album-page-frame").firstElementChild).toHaveStyle({ width: "100%" });

    fireEvent.click(screen.getByRole("button", { name: "次のページ" }));

    await waitFor(() =>
      expect(screen.getByTestId("album-page-indicator")).toHaveTextContent("2〜3ページ目 / 全3ページ")
    );
    // 管理者により非公開にされた写真の枠は空けたまま表示する
    expect(screen.getByRole("img", { name: "2ページ目" })).toBeInTheDocument();
    expect(screen.getByRole("img", { name: "3ページ目の写真：茶畑" })).toBeInTheDocument();
    expect(screen.queryByRole("img", { name: "1ページ目の写真：金閣寺" })).not.toBeInTheDocument();

    // 最後のページの後は、写真なしの裏表紙を左に表示する
    fireEvent.click(screen.getByRole("button", { name: "次のページ" }));
    await waitFor(() =>
      expect(screen.getByTestId("album-page-indicator")).toHaveTextContent("裏表紙 / 全3ページ")
    );
    const backCover = screen.getByRole("group", { name: "裏表紙" });
    expect(within(backCover).getByTestId("album-back-cover")).toBeInTheDocument();
    expect(within(backCover).queryByRole("img")).not.toBeInTheDocument();
    expect(backCover).not.toHaveTextContent("京都の旅");
    expect(screen.getByRole("button", { name: "次のページ" })).toBeDisabled();
  });

  it("アルバム型で表紙に額縁を適用した場合は、既定の表紙の代わりに、写真とテーマ・説明文を配置した額縁を表紙に表示すること", () => {
    const slot = { x: 5, y: 10, width: 40, height: 60, rotation: 0, borderColor: "#ffffff", borderWidth: 0, shadow: false };
    const text = (value: string): AlbumPageFrame["texts"][number] => ({
      x: 10, y: 80, width: 80, rotation: 0, fontFamily: "MINCHO", fontSize: 5, color: "#333333",
      align: "CENTER", bold: false, italic: false, text: value,
    });
    const frame = (slots: AlbumPageFrame["slots"], texts: AlbumPageFrame["texts"]): AlbumPageFrame => ({
      width: 148, height: 210, backgroundColor: "#ffffff", borderColor: "#000000", borderWidth: 0, shadow: true,
      slots, texts,
    });
    render(
      <>
        {renderPortfolioLayout({
          __typename: "AlbumLayout",
          pageWidth: 148,
          pageHeight: 210,
          cover: { frame: frame([{ ...slot, photo: photo(1, "表紙の写真") }], [text("京都の旅"), text("古都を巡った三日間")]) },
          pages: [{ frame: frame([{ ...slot, photo: photo(2) }], []) }],
          backCover: null,
        }, { theme: "京都の旅", description: "古都を巡った三日間" })}
      </>
    );

    const cover = screen.getByRole("group", { name: "表紙" });
    expect(within(cover).queryByTestId("album-cover")).not.toBeInTheDocument();
    expect(within(cover).getByRole("img", { name: "表紙の写真：表紙の写真" })).toBeInTheDocument();
    expect(within(cover).getByText("京都の旅")).toBeInTheDocument();
    expect(within(cover).getByText("古都を巡った三日間")).toBeInTheDocument();
    // ページと同じサイズの額縁は、余白を作らずページ全面に表示する
    expect(within(cover).getByTestId("album-page-frame").firstElementChild).toHaveStyle({ width: "100%" });
  });

  it("アルバム型で裏表紙に額縁を適用した場合は、既定の裏表紙の代わりに、写真と文面を配置した額縁を裏表紙に表示すること", async () => {
    const slot = { x: 5, y: 10, width: 40, height: 60, rotation: 0, borderColor: "#ffffff", borderWidth: 0, shadow: false };
    const text: AlbumPageFrame["texts"][number] = {
      x: 10, y: 80, width: 80, rotation: 0, fontFamily: "MINCHO", fontSize: 5, color: "#333333",
      align: "CENTER", bold: false, italic: false, text: "おわり",
    };
    // ページ（148×210mm）より縦長の額縁（100×210mm）は、ページの縦幅に合わせて中央に置く
    const frame = (width: number, slots: AlbumPageFrame["slots"], texts: AlbumPageFrame["texts"]): AlbumPageFrame => ({
      width, height: 210, backgroundColor: "#ffffff", borderColor: "#000000", borderWidth: 0, shadow: true,
      slots, texts,
    });
    render(
      <>
        {renderPortfolioLayout({
          __typename: "AlbumLayout",
          pageWidth: 148,
          pageHeight: 210,
          cover: null,
          pages: [{ frame: frame(148, [{ ...slot, photo: photo(1) }], []) }],
          backCover: { frame: frame(100, [{ ...slot, photo: photo(2, "裏表紙の写真") }], [text]) },
        }, { theme: "京都の旅", description: "古都を巡った三日間" })}
      </>
    );

    fireEvent.click(screen.getByRole("button", { name: "次のページ" }));
    await waitFor(() =>
      expect(screen.getByTestId("album-page-indicator")).toHaveTextContent("1ページ目 / 全1ページ")
    );
    fireEvent.click(screen.getByRole("button", { name: "次のページ" }));
    await waitFor(() =>
      expect(screen.getByTestId("album-page-indicator")).toHaveTextContent("裏表紙 / 全1ページ")
    );
    const backCover = screen.getByRole("group", { name: "裏表紙" });
    expect(within(backCover).queryByTestId("album-back-cover")).not.toBeInTheDocument();
    expect(within(backCover).getByRole("img", { name: "裏表紙の写真：裏表紙の写真" })).toBeInTheDocument();
    expect(within(backCover).getByText("おわり")).toBeInTheDocument();
    const pageFrame = within(backCover).getByTestId("album-page-frame");
    expect(pageFrame).toHaveClass("items-center", "justify-center");
    expect(pageFrame.firstElementChild).toHaveStyle({ width: `${(100 / 210 / (148 / 210)) * 100}%` });
  });

  it("未対応のレイアウトの型の場合は、画面を壊さずにメッセージを表示すること", () => {
    render(<>{renderPortfolioLayout({ __typename: "SlideLayout" } as unknown as PortfolioLayout, SUMMARY)}</>);

    expect(screen.getByText("このポートフォリオは表示できません")).toBeInTheDocument();
  });

  describe("地図型", () => {
    /** 地図型の写真（撮影日時・キャプション付き） */
    function mapPhoto(photoNo: number, title: string, caption = "", photoAt = "2024-05-01T10:30:00+09:00"): MapPhoto {
      return { ...photo(photoNo, title), photoAt, caption };
    }

    // 31文字（30文字を超える）のキャプション
    const longCaption = "金色に輝く舎利殿が池に映り込む、雪の朝にだけ見られる景色。翌朝";

    const layout: PortfolioLayout = {
      __typename: "MapLayout",
      pins: [
        {
          latitude: 35.0394,
          longitude: 135.7292,
          locationName: "金閣寺",
          photos: [mapPhoto(1, "金閣", "朝の金閣寺"), mapPhoto(3, "雪の金閣", longCaption, "2023-01-25T07:05:00+09:00")],
        },
        { latitude: 34.6873, longitude: 135.5262, locationName: "大阪城", photos: [mapPhoto(2, "天守閣")] },
      ],
    };

    it("地図を表示し、ピンを選ぶまでは写真のパネルを閉じたままにすること（撮影地の一覧は表示しない）", () => {
      render(<>{renderPortfolioLayout(layout, SUMMARY)}</>);

      expect(screen.getByTestId("portfolio-map")).toBeInTheDocument();
      expect(screen.getByText("地図のピンを選ぶと、その場所で撮影した写真を表示します")).toBeInTheDocument();
      expect(screen.queryByRole("navigation")).not.toBeInTheDocument();
      expect(screen.queryByText(/（\d+枚）/)).not.toBeInTheDocument();
      const panel = screen.getByTestId("map-photo-panel");
      expect(panel).toHaveAttribute("data-state", "closed");
      expect(panel).toHaveClass("translate-x-full");
      expect(panel).toHaveAttribute("inert");
      expect(screen.queryByRole("img")).not.toBeInTheDocument();
    });

    it("地図のピンを選ぶと、右側からパネルが出て、その撮影地点の写真をすべてスクロールできる一覧で表示すること", () => {
      render(<>{renderPortfolioLayout(layout, SUMMARY)}</>);

      fireEvent.click(screen.getByTestId("map-pin-0"));

      const panel = screen.getByRole("complementary", { name: "金閣寺で撮影した写真" });
      expect(panel).toHaveAttribute("data-state", "open");
      expect(panel).toHaveClass("absolute", "right-0", "sm:w-1/3", "translate-x-0", "transition-transform");
      expect(panel).not.toHaveAttribute("inert");
      expect(within(panel).getByRole("heading", { name: "金閣寺" })).toBeInTheDocument();
      expect(within(panel).getByText("2枚の写真")).toBeInTheDocument();
      const list = within(panel).getByTestId("map-photo-list");
      expect(list).toHaveClass("overflow-y-auto");
      expect(list).toHaveAttribute("tabindex", "0");
      expect(within(list).getByRole("img", { name: "金閣" })).toHaveAttribute("src", "/photos/1.jpg");
      expect(within(list).getByRole("img", { name: "雪の金閣" })).toHaveAttribute("src", "/photos/3.jpg");
      expect(within(panel).getByRole("button", { name: "閉じる" })).toHaveFocus();
    });

    it("パネルの写真ごとに、撮影日時（日本時間のまま）とキャプションを表示すること", () => {
      render(<>{renderPortfolioLayout(layout, SUMMARY)}</>);

      fireEvent.click(screen.getByTestId("map-pin-0"));

      const [first, second] = within(screen.getByTestId("map-photo-list")).getAllByRole("figure");
      expect(within(first).getByText("2024/05/01 10:30")).toHaveAttribute("datetime", "2024-05-01T10:30:00+09:00");
      expect(within(first).getByText("2024/05/01 10:30").closest("span")).toHaveTextContent("撮影日時：2024/05/01 10:30");
      expect(within(first).getByTestId("map-photo-caption")).toHaveTextContent("朝の金閣寺");
      expect(within(second).getByText("2023/01/25 07:05")).toBeInTheDocument();
    });

    it("キャプションが30文字以下の場合は全文を表示し、「続きを読む」を表示しないこと", () => {
      const caption = longCaption.slice(0, 30);
      render(
        <>
          {renderPortfolioLayout(
            { __typename: "MapLayout", pins: [{ ...layout.pins[0], photos: [mapPhoto(1, "金閣", caption)] }] },
            SUMMARY
          )}
        </>
      );

      fireEvent.click(screen.getByTestId("map-pin-0"));

      expect(screen.getByTestId("map-photo-caption")).toHaveTextContent(caption);
      expect(screen.getByTestId("map-photo-caption").textContent).toBe(caption);
      expect(screen.queryByRole("button", { name: "続きを読む" })).not.toBeInTheDocument();
    });

    it("キャプションが30文字を超える場合は先頭30文字と「続きを読む」を表示し、押すと全文を表示すること", () => {
      render(<>{renderPortfolioLayout(layout, SUMMARY)}</>);
      fireEvent.click(screen.getByTestId("map-pin-0"));
      const second = within(screen.getByTestId("map-photo-list")).getAllByRole("figure")[1];
      const caption = within(second).getByTestId("map-photo-caption");

      expect(caption).toHaveTextContent(`${longCaption.slice(0, 30)}… 続きを読む`);
      expect(caption).not.toHaveTextContent(longCaption);

      fireEvent.click(within(second).getByRole("button", { name: "続きを読む" }));

      expect(caption.textContent).toBe(longCaption);
      expect(within(second).queryByRole("button", { name: "続きを読む" })).not.toBeInTheDocument();
    });

    it("キャプションの文字数は絵文字を1文字として数えること", () => {
      // 絵文字（サロゲートペア）30文字は、UTF-16 では60文字だが省略しない
      const emojiCaption = "🌸".repeat(30);
      render(
        <>
          {renderPortfolioLayout(
            { __typename: "MapLayout", pins: [{ ...layout.pins[0], photos: [mapPhoto(1, "桜", emojiCaption)] }] },
            SUMMARY
          )}
        </>
      );

      fireEvent.click(screen.getByTestId("map-pin-0"));

      expect(screen.getByTestId("map-photo-caption").textContent).toBe(emojiCaption);
      expect(screen.queryByRole("button", { name: "続きを読む" })).not.toBeInTheDocument();
    });

    it("キャプションが未設定の写真は、キャプションを表示しないこと", () => {
      render(<>{renderPortfolioLayout(layout, SUMMARY)}</>);

      fireEvent.click(screen.getByTestId("map-pin-1"));

      const panel = screen.getByTestId("map-photo-panel");
      expect(within(panel).getByText("2024/05/01 10:30")).toBeInTheDocument();
      expect(within(panel).queryByTestId("map-photo-caption")).not.toBeInTheDocument();
    });

    it("別のピンを選ぶと、パネルの写真がそのピンの写真に入れ替わること", () => {
      render(<>{renderPortfolioLayout(layout, SUMMARY)}</>);

      fireEvent.click(screen.getByTestId("map-pin-0"));
      fireEvent.click(screen.getByTestId("map-pin-1"));

      const panel = screen.getByTestId("map-photo-panel");
      expect(within(panel).getByRole("heading", { name: "大阪城" })).toBeInTheDocument();
      expect(within(panel).getByRole("img", { name: "天守閣" })).toBeInTheDocument();
      expect(within(panel).queryByRole("img", { name: "金閣" })).not.toBeInTheDocument();
    });

    it("×ボタンを押すとパネルが右へスライドして閉じ、フォーカスが地図へ戻ること", () => {
      render(<>{renderPortfolioLayout(layout, SUMMARY)}</>);
      const map = screen.getByTestId("portfolio-map");
      map.tabIndex = 0;
      fireEvent.click(screen.getByTestId("map-pin-0"));

      fireEvent.click(screen.getByRole("button", { name: "閉じる" }));

      const panel = screen.getByTestId("map-photo-panel");
      expect(panel).toHaveAttribute("data-state", "closed");
      expect(panel).toHaveClass("translate-x-full");
      expect(panel).toHaveAttribute("inert");
      // 閉じるアニメーションの間も内容を残す
      expect(within(panel).getByRole("heading", { name: "金閣寺", hidden: true })).toBeInTheDocument();
      expect(map).toHaveFocus();
    });

    it("パネルの中でEscキーを押すとパネルを閉じること", () => {
      render(<>{renderPortfolioLayout(layout, SUMMARY)}</>);
      fireEvent.click(screen.getByTestId("map-pin-1"));

      fireEvent.keyDown(screen.getByRole("button", { name: "閉じる" }), { key: "Escape" });

      expect(screen.getByTestId("map-photo-panel")).toHaveAttribute("data-state", "closed");
    });

    it("地図に表示できる写真がない場合、その旨を表示し地図を表示しないこと", () => {
      render(<>{renderPortfolioLayout({ __typename: "MapLayout", pins: [] }, SUMMARY)}</>);

      expect(screen.getByText("地図に表示できる写真がありません")).toBeInTheDocument();
      expect(screen.queryByTestId("portfolio-map")).not.toBeInTheDocument();
    });
  });
});
