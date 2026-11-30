import { buildAlbumFaces, describeSpread, getSpreadCount, getSpreadFaces, type AlbumFace } from "../spread";

const page = (index: number): AlbumFace => ({ kind: "page", index });
const cover: AlbumFace = { kind: "cover" };
const backCover: AlbumFace = { kind: "backCover" };
const blank: AlbumFace = { kind: "blank" };

describe("album/spread", () => {
  describe("buildAlbumFaces", () => {
    it("表紙・裏表紙がない場合は、ページだけを並べること", () => {
      expect(buildAlbumFaces(3)).toEqual([page(0), page(1), page(2)]);
      expect(buildAlbumFaces(0)).toEqual([]);
    });

    it("表紙がある場合は、表紙の次に表紙の裏を置き、1ページ目が見開きの右に来ること", () => {
      const faces = buildAlbumFaces(2, { cover: true });
      expect(faces).toEqual([cover, blank, page(0), page(1)]);
      expect(getSpreadFaces(faces, 1)).toEqual({ left: blank, right: page(0) });
    });

    it("ページがない場合は表紙の裏を置かず、表紙の次の見開きの左を裏表紙にすること", () => {
      expect(buildAlbumFaces(0, { cover: true })).toEqual([cover]);
      expect(buildAlbumFaces(0, { cover: true, backCover: true })).toEqual([cover, backCover]);
    });

    it("裏表紙は見開きの左に来るよう、最後のページが左の場合は裏表紙の裏を挟み、右の場合はそのまま置くこと", () => {
      // 2ページ：2ページ目が左のため、右に裏表紙の裏を置いて、次の見開きの左を裏表紙にする
      expect(buildAlbumFaces(2, { cover: true, backCover: true })).toEqual([
        cover,
        blank,
        page(0),
        page(1),
        blank,
        backCover,
      ]);
      // 3ページ：3ページ目が右のため、次の見開きの左を裏表紙にする
      expect(buildAlbumFaces(3, { cover: true, backCover: true })).toEqual([
        cover,
        blank,
        page(0),
        page(1),
        page(2),
        backCover,
      ]);
    });
  });

  it("見開きの数は、先頭の面を最初の見開きの右に置くため「面の数÷2の切り捨て+1」で、面がない場合は0であること", () => {
    expect(getSpreadCount(0)).toBe(0);
    expect(getSpreadCount(1)).toBe(1);
    expect(getSpreadCount(2)).toBe(2);
    expect(getSpreadCount(3)).toBe(2);
    // 表紙・100ページ・裏表紙（表紙の裏・裏表紙の裏を含め104面）は、表紙・裏表紙の見開きを含め53見開き
    expect(getSpreadCount(buildAlbumFaces(100, { cover: true, backCover: true }).length)).toBe(53);
  });

  it("見開きの左右の面は、最初の見開きは左が空き、最後の見開きは面が足りない側が空くこと", () => {
    const faces = buildAlbumFaces(3, { cover: true, backCover: true });
    expect(getSpreadFaces(faces, 0)).toEqual({ left: null, right: cover });
    expect(getSpreadFaces(faces, 2)).toEqual({ left: page(1), right: page(2) });
    expect(getSpreadFaces(faces, 3)).toEqual({ left: backCover, right: null });
  });

  it("見開きに表示しているものを、ページは1始まりのページ番号で、ページがない場合は表紙・裏表紙と説明すること", () => {
    expect(describeSpread({ left: null, right: cover })).toBe("表紙");
    expect(describeSpread({ left: blank, right: page(0) })).toBe("1ページ目");
    expect(describeSpread({ left: page(1), right: page(2) })).toBe("2〜3ページ目");
    expect(describeSpread({ left: page(3), right: blank })).toBe("4ページ目");
    expect(describeSpread({ left: backCover, right: null })).toBe("裏表紙");
    expect(describeSpread({ left: null, right: null })).toBe("");
  });
});
