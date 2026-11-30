import {
  DEFAULT_ALBUM_PAGE_SIZE,
  countAlbumSlots,
  createAlbumPage,
  getCoverMessages,
  getPagePhotoOffsets,
  parseAlbumSettings,
  toAlbumSettingsJson,
} from "../settings";

/** 写真枠・メッセージ枠の数を指定した額縁定義（API の JSON） */
function frame(slotCount: number, textCount = 0) {
  return {
    size: { width: 148, height: 210 },
    slots: Array.from({ length: slotCount }, (_, i) => ({ x: i * 40, y: 0, width: 30, height: 30 })),
    texts: Array.from({ length: textCount }, () => ({ x: 0, y: 100, width: 100, fontFamily: "mincho", fontSize: 5 })),
  };
}

describe("album/settings", () => {
  it("ページのサイズ・ページの一覧を取り出し、コピー元の額縁テンプレート番号・文面をページごとに持つこと", () => {
    const settings = parseAlbumSettings({
      pageSize: { width: 148, height: 210 },
      pages: [
        { frameTemplateNo: 3, frame: frame(2, 1), messages: ["はじまり"] },
        { frame: frame(1), messages: [1] },
      ],
    });

    expect(settings.pageSize).toEqual({ width: 148, height: 210 });
    expect(settings.pages).toHaveLength(2);
    expect(settings.pages[0].frameTemplateNo).toBe(3);
    expect(settings.pages[0].definition.slots).toHaveLength(2);
    expect(settings.pages[0].messages).toEqual(["はじまり"]);
    // コピー元が不明・文字列でない文面は、null・空文字にする
    expect(settings.pages[1].frameTemplateNo).toBeNull();
    expect(settings.pages[1].messages).toEqual([""]);
  });

  it("ページのサイズが未設定・範囲外の場合は既定のサイズ（A4縦）にし、額縁定義のないページは取り除くこと", () => {
    expect(parseAlbumSettings({}).pageSize).toEqual(DEFAULT_ALBUM_PAGE_SIZE);
    expect(parseAlbumSettings({ pageSize: { width: 49, height: 210 } }).pageSize).toEqual(DEFAULT_ALBUM_PAGE_SIZE);
    expect(parseAlbumSettings({ pageSize: { width: "148", height: 210 } }).pageSize).toEqual(DEFAULT_ALBUM_PAGE_SIZE);
    expect(parseAlbumSettings({ pages: [null, 1, {}, { frame: frame(1) }] }).pages).toHaveLength(1);
    expect(parseAlbumSettings({ pages: "pages" }).pages).toEqual([]);
  });

  it("保存する設定では、文面をメッセージ枠の数に揃え、コピー元が不明なページは額縁テンプレート番号を送らないこと", () => {
    const json = toAlbumSettingsJson({
      pageSize: { width: 210, height: 297 },
      cover: null,
      pages: [
        { ...createAlbumPage(1, frame(1, 2)), messages: ["1", "2", "3"] },
        { ...createAlbumPage(2, frame(1, 1)), frameTemplateNo: null, messages: [] },
      ],
      backCover: null,
    });
    const pages = json.pages as Record<string, unknown>[];

    expect(json.pageSize).toEqual({ width: 210, height: 297 });
    // 表紙・裏表紙が未設定の場合は、表紙・裏表紙の項目を送らない
    expect(json).not.toHaveProperty("cover");
    expect(json).not.toHaveProperty("backCover");
    expect(pages[0].frameTemplateNo).toBe(1);
    expect(pages[0].messages).toEqual(["1", "2"]);
    expect(pages[1]).not.toHaveProperty("frameTemplateNo");
    expect(pages[1].messages).toEqual([""]);
  });

  it("ページごとの写真の先頭の位置と、写真枠の数の合計を取得できること", () => {
    const pages = [createAlbumPage(1, frame(2)), createAlbumPage(1, frame(0)), createAlbumPage(1, frame(3))];

    expect(getPagePhotoOffsets(pages)).toEqual([0, 2, 2]);
    expect(countAlbumSlots({ cover: null, pages, backCover: null })).toBe(5);
    expect(createAlbumPage(1, frame(1, 2)).messages).toEqual(["", ""]);
  });

  describe("表紙", () => {
    it("表紙の額縁・コピー元の額縁テンプレート番号・文面を取り出し、額縁定義のない表紙は未設定にすること", () => {
      const settings = parseAlbumSettings({
        cover: { frameTemplateNo: 5, frame: frame(1, 3), messages: ["", "", "2025年 夏"] },
        pages: [],
      });

      expect(settings.cover?.frameTemplateNo).toBe(5);
      expect(settings.cover?.definition.slots).toHaveLength(1);
      expect(settings.cover?.messages).toEqual(["", "", "2025年 夏"]);
      expect(parseAlbumSettings({}).cover).toBeNull();
      expect(parseAlbumSettings({ cover: {} }).cover).toBeNull();
      expect(parseAlbumSettings({ cover: "表紙" }).cover).toBeNull();
    });

    it("保存する設定では、表紙の1つ目・2つ目の文面（テーマ・説明文を表示する枠）を空で送ること", () => {
      const json = toAlbumSettingsJson({
        pageSize: { width: 210, height: 297 },
        cover: { ...createAlbumPage(5, frame(1, 3)), messages: ["入力1", "入力2", "2025年 夏"] },
        pages: [],
        backCover: null,
      });

      expect(json.cover).toEqual({
        frameTemplateNo: 5,
        frame: expect.any(Object),
        messages: ["", "", "2025年 夏"],
      });
    });

    it("表紙に表示する文面は、1つ目がテーマ、2つ目が説明文、3つ目以降が入力した文面であること", () => {
      const cover = { ...createAlbumPage(5, frame(1, 3)), messages: ["", "", "2025年 夏"] };
      expect(getCoverMessages(cover, "旅の記録", "三日間の旅")).toEqual(["旅の記録", "三日間の旅", "2025年 夏"]);
      // メッセージ枠が1つの場合は、テーマだけを表示する
      expect(getCoverMessages(createAlbumPage(5, frame(1, 1)), "旅の記録", "三日間の旅")).toEqual(["旅の記録"]);
    });

    it("写真は表紙の写真枠から当てはめ、ページは表紙の続きから当てはめ、写真枠の合計に表紙を含めること", () => {
      const cover = createAlbumPage(5, frame(2));
      const pages = [createAlbumPage(1, frame(1)), createAlbumPage(1, frame(3))];

      expect(getPagePhotoOffsets(pages, 2)).toEqual([2, 3]);
      expect(countAlbumSlots({ cover, pages, backCover: null })).toBe(6);
    });
  });

  describe("裏表紙", () => {
    it("裏表紙の額縁・コピー元の額縁テンプレート番号・文面を取り出し、額縁定義のない裏表紙は未設定にすること", () => {
      const settings = parseAlbumSettings({
        backCover: { frameTemplateNo: 6, frame: frame(2, 1), messages: ["おわり"] },
        pages: [],
      });

      expect(settings.backCover?.frameTemplateNo).toBe(6);
      expect(settings.backCover?.definition.slots).toHaveLength(2);
      expect(settings.backCover?.messages).toEqual(["おわり"]);
      expect(parseAlbumSettings({}).backCover).toBeNull();
      expect(parseAlbumSettings({ backCover: "裏表紙" }).backCover).toBeNull();
    });

    it("保存する設定では、裏表紙の文面をすべて入力したまま送ること", () => {
      const json = toAlbumSettingsJson({
        pageSize: { width: 210, height: 297 },
        cover: null,
        pages: [],
        backCover: { ...createAlbumPage(6, frame(1, 2)), messages: ["おわり", "2025年"] },
      });

      expect(json.backCover).toEqual({ frameTemplateNo: 6, frame: expect.any(Object), messages: ["おわり", "2025年"] });
    });

    it("写真枠の合計に裏表紙を含めること", () => {
      const pages = [createAlbumPage(1, frame(1))];
      expect(countAlbumSlots({ cover: createAlbumPage(5, frame(2)), pages, backCover: createAlbumPage(6, frame(3)) })).toBe(6);
    });
  });
});
