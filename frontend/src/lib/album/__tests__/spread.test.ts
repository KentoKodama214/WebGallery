import { describeSpread, getSpreadCount, getSpreadOfPage, getSpreadPages } from "../spread";

describe("album/spread", () => {
  it("見開きの数は、1ページ目を右側から始めるため「ページ数÷2の切り捨て+1」で、ページがない場合は0であること", () => {
    expect(getSpreadCount(0)).toBe(0);
    expect(getSpreadCount(1)).toBe(1);
    expect(getSpreadCount(2)).toBe(2);
    expect(getSpreadCount(3)).toBe(2);
    expect(getSpreadCount(100)).toBe(51);
  });

  it("見開きの左右のページは、最初の見開きは左が空き、ページ数が偶数の場合の最後の見開きは右が空くこと", () => {
    expect(getSpreadPages(0, 4)).toEqual({ left: null, right: 0 });
    expect(getSpreadPages(1, 4)).toEqual({ left: 1, right: 2 });
    expect(getSpreadPages(2, 4)).toEqual({ left: 3, right: null });
    expect(getSpreadPages(1, 3)).toEqual({ left: 1, right: 2 });
  });

  it("ページを含む見開きの位置を取得できること", () => {
    expect([0, 1, 2, 3, 4].map(getSpreadOfPage)).toEqual([0, 1, 1, 2, 2]);
  });

  it("見開きに表示しているページを、1始まりのページ番号で説明すること", () => {
    expect(describeSpread(0, 4)).toBe("1ページ目");
    expect(describeSpread(1, 4)).toBe("2〜3ページ目");
    expect(describeSpread(2, 4)).toBe("4ページ目");
    expect(describeSpread(0, 0)).toBe("");
  });
});
