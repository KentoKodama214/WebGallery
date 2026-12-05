import { render, screen } from "@testing-library/react";
import "@testing-library/jest-dom";
import PublicPortfolioPage, { generateMetadata } from "../page";

jest.mock("@/components/layout/Header", () => ({
  Header: () => <div data-testid="header" />,
}));
jest.mock("@/components/layout/Footer", () => ({
  Footer: () => <div data-testid="footer" />,
}));

jest.mock("../PortfolioViewRecorder", () => ({
  PortfolioViewRecorder: ({ accountId, portfolioNo }: { accountId: string; portfolioNo: number }) => (
    <div data-testid="view-recorder" data-account-id={accountId} data-portfolio-no={portfolioNo} />
  ),
}));

const mockGetPublishedPortfolio = jest.fn();
jest.mock("@/lib/portfolio-api/client", () => ({
  getPublishedPortfolio: (...args: unknown[]) => mockGetPublishedPortfolio(...args),
}));

const props = (accountId: string, portfolioNo: string) => ({
  params: Promise.resolve({ accountId, portfolioNo }),
});

const portfolio = {
  portfolioNo: 3,
  theme: "日本の自然",
  description: "日本各地の風景",
  template: "FEATURE",
  tags: [{ japaneseName: "自然", englishName: "nature" }],
  updatedAt: "2026-10-01T00:00:00Z",
  layout: {
    __typename: "FeatureLayout",
    sections: [
      {
        photo: { photoNo: 1, url: "/photos/1.jpg", japaneseTitle: "金閣寺", englishTitle: "", direction: "HORIZONTAL" },
        theme: "京都",
        subTheme: "",
        description: "",
      },
    ],
  },
};

describe("PublicPortfolioPage", () => {
  beforeEach(() => {
    jest.clearAllMocks();
  });

  it("テーマ・説明文・タグと、テンプレートに応じたレイアウトを表示すること", async () => {
    mockGetPublishedPortfolio.mockResolvedValue(portfolio);

    render(await PublicPortfolioPage(props("owner123", "3")));

    expect(mockGetPublishedPortfolio).toHaveBeenCalledWith("owner123", 3);
    expect(screen.getByRole("heading", { level: 1, name: "日本の自然" })).toBeInTheDocument();
    expect(screen.getByText("日本各地の風景")).toBeInTheDocument();
    expect(screen.getByText("自然")).toBeInTheDocument();
    expect(screen.getByTestId("feature-template")).toBeInTheDocument();
    expect(screen.getByRole("link", { name: /owner123 のポートフォリオ一覧/ })).toHaveAttribute(
      "href",
      "/portfolio/owner123"
    );
  });

  it("閲覧を記録するコンポーネントに、パスのアカウントID・ポートフォリオ番号を渡すこと", async () => {
    mockGetPublishedPortfolio.mockResolvedValue(portfolio);

    render(await PublicPortfolioPage(props("owner123", "3")));

    const recorder = screen.getByTestId("view-recorder");
    expect(recorder).toHaveAttribute("data-account-id", "owner123");
    expect(recorder).toHaveAttribute("data-portfolio-no", "3");
  });

  it("アルバム型は、テーマを読み上げ用の見出しにだけ残し、説明文・タグを表示せずに、テーマ・説明文を表紙に載せること", async () => {
    mockGetPublishedPortfolio.mockResolvedValue({
      ...portfolio,
      template: "ALBUM",
      layout: { __typename: "AlbumLayout", pageWidth: 210, pageHeight: 297, cover: null, pages: [] },
    });

    render(await PublicPortfolioPage(props("owner123", "3")));

    expect(screen.getByRole("heading", { level: 1, name: "日本の自然" })).toHaveClass("sr-only");
    expect(screen.queryByRole("list", { name: "タグ" })).not.toBeInTheDocument();
    expect(screen.queryByText("自然")).not.toBeInTheDocument();
    // 説明文は表紙にだけ載せる
    const cover = screen.getByTestId("album-cover");
    expect(screen.getByText("日本各地の風景").closest("[data-testid='album-cover']")).toBe(cover);
    expect(cover).toHaveTextContent("日本の自然");
    expect(screen.getByRole("link", { name: /owner123 のポートフォリオ一覧/ })).toBeInTheDocument();
  });

  it("公開されていない・存在しない場合は404として扱う（notFoundを呼ぶ）", async () => {
    mockGetPublishedPortfolio.mockResolvedValue(null);

    await expect(PublicPortfolioPage(props("owner123", "9"))).rejects.toThrow();
  });

  it.each([
    ["アカウントIDの形式が不正", "a", "1"],
    ["ポートフォリオ番号が数値でない", "owner123", "abc"],
    ["ポートフォリオ番号がゼロ", "owner123", "0"],
    ["ポートフォリオ番号が指数表記", "owner123", "1e3"],
    ["ポートフォリオ番号が安全な整数の範囲外", "owner123", "99999999999999999999"],
  ])("%sの場合は、APIを呼ばずに404として扱う", async (_label, accountId, portfolioNo) => {
    await expect(PublicPortfolioPage(props(accountId, portfolioNo))).rejects.toThrow();
    expect(mockGetPublishedPortfolio).not.toHaveBeenCalled();
  });

  it("タイトルにテーマを、説明にポートフォリオの説明文を使うこと", async () => {
    mockGetPublishedPortfolio.mockResolvedValue(portfolio);

    await expect(generateMetadata(props("owner123", "3"))).resolves.toEqual({
      title: "日本の自然 - owner123 のポートフォリオ - WebGallery",
      description: "日本各地の風景",
    });
  });
});
