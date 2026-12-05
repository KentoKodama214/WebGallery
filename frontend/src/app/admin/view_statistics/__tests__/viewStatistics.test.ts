import {
  buildAccountBreakdowns,
  defaultPeriod,
  formatViewCount,
  toAccountPageUrl,
  toCountryLabel,
  toItemPageUrl,
  toJstDateString,
} from "../viewStatistics";

const account = (accountNo: number, viewCount: number) => ({
  accountNo,
  accountId: `user000${accountNo}`,
  accountName: `ユーザー${accountNo}`,
  viewCount,
});

const item = (accountNo: number, itemNo: number, viewCount: number) => ({
  accountNo,
  accountId: `user000${accountNo}`,
  accountName: `ユーザー${accountNo}`,
  itemNo,
  itemTitle: `タイトル${accountNo}${itemNo}`,
  viewCount,
});

describe("viewStatistics", () => {
  describe("toJstDateString", () => {
    it("UTCでは前日でも、日本時間の日付を返すこと", () => {
      // 2026-11-30T15:00:00Z は日本時間で 2026-12-01 00:00
      expect(toJstDateString(new Date("2026-11-30T15:00:00Z"))).toBe("2026-12-01");
      expect(toJstDateString(new Date("2026-11-30T14:59:59Z"))).toBe("2026-11-30");
    });
  });

  describe("defaultPeriod", () => {
    it("今日（日本時間）を含む直近30日を返すこと", () => {
      expect(defaultPeriod(new Date("2026-12-05T03:00:00Z"))).toEqual({
        fromDate: "2026-11-06",
        toDate: "2026-12-05",
      });
    });
  });

  describe("toCountryLabel", () => {
    it("国コードを日本語の国名と国コードで表示すること", () => {
      expect(toCountryLabel("JP")).toBe("日本（JP）");
    });

    it("空文字（国を解決できなかった閲覧）は「不明」と表示すること", () => {
      expect(toCountryLabel("")).toBe("不明");
    });

    it("国名に変換できないコードは、国コードのまま表示すること", () => {
      expect(toCountryLabel("1")).toBe("1");
    });
  });

  describe("toItemPageUrl", () => {
    it("写真詳細の場合、写真詳細ページのURLを返すこと", () => {
      expect(toItemPageUrl("photos", "user0001", 3)).toBe("/photo/user0001/photo_detail?photoNo=3");
    });

    it("ポートフォリオの場合、ポートフォリオ公開ページ（詳細）のURLを返すこと", () => {
      expect(toItemPageUrl("portfolios", "user0001", 2)).toBe("/portfolio/user0001/2");
    });
  });

  describe("toAccountPageUrl", () => {
    it("写真詳細の場合、写真一覧ページのURLを返すこと", () => {
      expect(toAccountPageUrl("photos", "user0001")).toBe("/photo/user0001/photo_list");
    });

    it("ポートフォリオの場合、ポートフォリオ公開ページ（一覧）のURLを返すこと", () => {
      expect(toAccountPageUrl("portfolios", "user0001")).toBe("/portfolio/user0001");
    });
  });

  describe("buildAccountBreakdowns", () => {
    it("アカウントの閲覧数の順に内訳をまとめ、上位に入らなかった分を「その他」として求めること", () => {
      const actual = buildAccountBreakdowns(
        [account(2, 10), account(1, 3)],
        [item(2, 1, 6), item(2, 2, 3), item(1, 5, 3)]
      );

      expect(actual).toHaveLength(2);
      expect(actual[0].account.accountNo).toBe(2);
      expect(actual[0].items.map((i) => i.itemNo)).toEqual([1, 2]);
      expect(actual[0].otherViewCount).toBe(1);
      expect(actual[1].account.accountNo).toBe(1);
      expect(actual[1].items.map((i) => i.itemNo)).toEqual([5]);
      expect(actual[1].otherViewCount).toBe(0);
    });

    it("内訳の合計がアカウントの閲覧数を上回っても「その他」は負にならないこと", () => {
      const actual = buildAccountBreakdowns([account(1, 3)], [item(1, 1, 4)]);

      expect(actual[0].otherViewCount).toBe(0);
    });

    it("内訳のないアカウントは、全て「その他」になること", () => {
      const actual = buildAccountBreakdowns([account(1, 3)], []);

      expect(actual[0].items).toEqual([]);
      expect(actual[0].otherViewCount).toBe(3);
    });
  });

  describe("formatViewCount", () => {
    it("3桁区切りで表示すること", () => {
      expect(formatViewCount(1234567)).toBe("1,234,567");
    });
  });
});
