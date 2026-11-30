import {
  DEFAULT_ALBUM_PAGE_SIZE,
  countAlbumSlots,
  createAlbumPage,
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
      pages: [
        { ...createAlbumPage(1, frame(1, 2)), messages: ["1", "2", "3"] },
        { ...createAlbumPage(2, frame(1, 1)), frameTemplateNo: null, messages: [] },
      ],
    });
    const pages = json.pages as Record<string, unknown>[];

    expect(json.pageSize).toEqual({ width: 210, height: 297 });
    expect(pages[0].frameTemplateNo).toBe(1);
    expect(pages[0].messages).toEqual(["1", "2"]);
    expect(pages[1]).not.toHaveProperty("frameTemplateNo");
    expect(pages[1].messages).toEqual([""]);
  });

  it("ページごとの写真の先頭の位置と、写真枠の数の合計を取得できること", () => {
    const pages = [createAlbumPage(1, frame(2)), createAlbumPage(1, frame(0)), createAlbumPage(1, frame(3))];

    expect(getPagePhotoOffsets(pages)).toEqual([0, 2, 2]);
    expect(countAlbumSlots(pages)).toBe(5);
    expect(createAlbumPage(1, frame(1, 2)).messages).toEqual(["", ""]);
  });
});
