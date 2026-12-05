import { fireEvent, render, screen, waitFor, within } from "@testing-library/react";
import "@testing-library/jest-dom";
import { AdminViewStatistics } from "../AdminViewStatistics";

// モック
const mockGetAdminViewStatistics = jest.fn();

jest.mock("@/lib/api/client", () => ({
  getAdminViewStatistics: (...args: unknown[]) => mockGetAdminViewStatistics(...args),
}));

const mockUseAuth = jest.fn();

jest.mock("@/lib/auth/AuthProvider", () => ({
  useAuth: () => mockUseAuth(),
}));

const photoStatistics = {
  itemRanking: [
    {
      accountNo: 1,
      accountId: "user0001",
      accountName: "ユーザー1",
      itemNo: 3,
      itemTitle: "夕焼け",
      viewCount: 12,
    },
    {
      accountNo: 2,
      accountId: "user0002",
      accountName: "ユーザー2",
      itemNo: 1,
      itemTitle: "",
      viewCount: 5,
    },
  ],
  accountRanking: [
    { accountNo: 1, accountId: "user0001", accountName: "ユーザー1", viewCount: 20 },
    { accountNo: 2, accountId: "user0002", accountName: "ユーザー2", viewCount: 5 },
  ],
  accountItemBreakdown: [
    {
      accountNo: 1,
      accountId: "user0001",
      accountName: "ユーザー1",
      itemNo: 3,
      itemTitle: "夕焼け",
      viewCount: 12,
    },
    {
      accountNo: 2,
      accountId: "user0002",
      accountName: "ユーザー2",
      itemNo: 1,
      itemTitle: "",
      viewCount: 5,
    },
  ],
  countryRanking: [
    { country: "JP", viewCount: 20 },
    { country: "", viewCount: 5 },
  ],
};

const emptyStatistics = {
  itemRanking: [],
  accountRanking: [],
  accountItemBreakdown: [],
  countryRanking: [],
};

describe("AdminViewStatistics", () => {
  beforeEach(() => {
    jest.clearAllMocks();
    jest.useFakeTimers({ doNotFake: ["setTimeout", "setInterval", "queueMicrotask", "nextTick"] });
    jest.setSystemTime(new Date("2026-12-05T03:00:00Z"));
    mockUseAuth.mockReturnValue({
      isAuthenticated: true,
      user: { accountId: "admin1", role: "ROLE_ADMIN" },
      isLoading: false,
    });
  });

  afterEach(() => {
    jest.useRealTimers();
  });

  it("管理者でない場合、集計を取得せず権限がない旨を表示すること", () => {
    mockUseAuth.mockReturnValue({
      isAuthenticated: true,
      user: { accountId: "user1", role: "ROLE_USER" },
      isLoading: false,
    });

    render(<AdminViewStatistics />);

    expect(screen.getByText("管理者権限がありません。")).toBeInTheDocument();
    expect(mockGetAdminViewStatistics).not.toHaveBeenCalled();
  });

  it("初期表示では直近30日の写真詳細の集計を取得し、4つのグラフを表示すること", async () => {
    mockGetAdminViewStatistics.mockResolvedValue(photoStatistics);

    render(<AdminViewStatistics />);

    await waitFor(() => {
      expect(screen.getByTestId("item-ranking")).toBeInTheDocument();
    });
    expect(mockGetAdminViewStatistics).toHaveBeenCalledWith("photos", "2026-11-06", "2026-12-05");
    expect(screen.getByRole("button", { name: "写真詳細" })).toHaveAttribute("aria-pressed", "true");

    const itemRanking = screen.getByTestId("item-ranking");
    expect(within(itemRanking).getByText("夕焼け")).toBeInTheDocument();
    expect(within(itemRanking).getByText("ユーザー1 @user0001")).toBeInTheDocument();
    expect(within(itemRanking).getByText("12")).toBeInTheDocument();
    // タイトルが空の写真は代替の文言で表示する
    expect(within(itemRanking).getByText("（タイトルなし）")).toBeInTheDocument();

    const accountRanking = screen.getByTestId("account-ranking");
    expect(within(accountRanking).getByText("ユーザー1")).toBeInTheDocument();
    expect(within(accountRanking).getByText("20")).toBeInTheDocument();

    // 内訳：アカウント1は写真「夕焼け」12件と、その他8件（20 - 12）
    const breakdown = screen.getByTestId("account-item-breakdown");
    const firstAccount = within(breakdown).getAllByRole("listitem")[0];
    expect(within(firstAccount).getByText("夕焼け")).toBeInTheDocument();
    expect(within(firstAccount).getByText("その他")).toBeInTheDocument();
    expect(within(firstAccount).getByText("8")).toBeInTheDocument();

    const countryRanking = screen.getByTestId("country-ranking");
    expect(within(countryRanking).getByText("日本（JP）")).toBeInTheDocument();
    expect(within(countryRanking).getByText("不明")).toBeInTheDocument();
  });

  it("ポートフォリオに切り替えた場合、ポートフォリオの集計を取得し見出しを切り替えること", async () => {
    mockGetAdminViewStatistics.mockResolvedValue(emptyStatistics);

    render(<AdminViewStatistics />);
    await waitFor(() => {
      expect(screen.getByText("写真ごとの閲覧数（上位100件）")).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole("button", { name: "ポートフォリオ" }));

    await waitFor(() => {
      expect(mockGetAdminViewStatistics).toHaveBeenLastCalledWith(
        "portfolios",
        "2026-11-06",
        "2026-12-05"
      );
    });
    expect(await screen.findByText("ポートフォリオごとの閲覧数（上位100件）")).toBeInTheDocument();
    expect(screen.getAllByText("期間内の閲覧はありません。")).toHaveLength(4);
  });

  it("写真詳細の場合、写真のテーマから写真詳細ページを、アカウント名から写真一覧ページを新しいタブで開くこと", async () => {
    mockGetAdminViewStatistics.mockResolvedValue(photoStatistics);

    render(<AdminViewStatistics />);
    const itemRanking = await screen.findByTestId("item-ranking");

    const itemLink = within(itemRanking).getByRole("link", { name: "夕焼け（新しいタブで開く）" });
    expect(itemLink).toHaveAttribute("href", "/photo/user0001/photo_detail?photoNo=3");
    expect(itemLink).toHaveAttribute("target", "_blank");
    expect(itemLink).toHaveAttribute("rel", "noopener");

    const accountLink = within(screen.getByTestId("account-ranking")).getByRole("link", {
      name: "ユーザー1（新しいタブで開く）",
    });
    expect(accountLink).toHaveAttribute("href", "/photo/user0001/photo_list");
    expect(accountLink).toHaveAttribute("target", "_blank");

    // 国名はリンクにしない
    expect(within(screen.getByTestId("country-ranking")).queryByRole("link")).not.toBeInTheDocument();
  });

  it("ポートフォリオの場合、テーマから公開ページ（詳細）を、アカウント名から公開ページ（一覧）を新しいタブで開くこと", async () => {
    mockGetAdminViewStatistics.mockResolvedValueOnce(emptyStatistics);
    mockGetAdminViewStatistics.mockResolvedValueOnce(photoStatistics);

    render(<AdminViewStatistics />);
    await waitFor(() => expect(mockGetAdminViewStatistics).toHaveBeenCalledTimes(1));
    fireEvent.click(screen.getByRole("button", { name: "ポートフォリオ" }));

    const itemRanking = await screen.findByTestId("item-ranking");
    const itemLink = within(itemRanking).getByRole("link", { name: "夕焼け（新しいタブで開く）" });
    expect(itemLink).toHaveAttribute("href", "/portfolio/user0001/3");
    expect(itemLink).toHaveAttribute("target", "_blank");

    const accountLink = within(screen.getByTestId("account-ranking")).getByRole("link", {
      name: "ユーザー1（新しいタブで開く）",
    });
    expect(accountLink).toHaveAttribute("href", "/portfolio/user0001");
    expect(accountLink).toHaveAttribute("target", "_blank");
  });

  it("集計対象を切り替えた直後は、再取得が終わるまで表示中の集計結果に合わせたリンク先のままにすること", async () => {
    mockGetAdminViewStatistics.mockResolvedValueOnce(photoStatistics);
    mockGetAdminViewStatistics.mockReturnValueOnce(new Promise(() => {}));

    render(<AdminViewStatistics />);
    const itemRanking = await screen.findByTestId("item-ranking");
    fireEvent.click(screen.getByRole("button", { name: "ポートフォリオ" }));
    await waitFor(() => expect(mockGetAdminViewStatistics).toHaveBeenCalledTimes(2));

    expect(
      within(itemRanking).getByRole("link", { name: "夕焼け（新しいタブで開く）" })
    ).toHaveAttribute("href", "/photo/user0001/photo_detail?photoNo=3");
  });

  it("期間を変更して「集計」を押した場合、その期間で取得し直すこと", async () => {
    mockGetAdminViewStatistics.mockResolvedValue(emptyStatistics);

    render(<AdminViewStatistics />);
    await waitFor(() => expect(mockGetAdminViewStatistics).toHaveBeenCalledTimes(1));

    fireEvent.change(screen.getByLabelText("開始日"), { target: { value: "2026-10-01" } });
    fireEvent.change(screen.getByLabelText("終了日"), { target: { value: "2026-10-31" } });
    // 入力しただけでは取得し直さない
    expect(mockGetAdminViewStatistics).toHaveBeenCalledTimes(1);

    fireEvent.click(screen.getByRole("button", { name: "集計" }));

    await waitFor(() => {
      expect(mockGetAdminViewStatistics).toHaveBeenLastCalledWith(
        "photos",
        "2026-10-01",
        "2026-10-31"
      );
    });
  });

  it("開始日が終了日より後の場合、エラーを表示して取得しないこと", async () => {
    mockGetAdminViewStatistics.mockResolvedValue(emptyStatistics);

    render(<AdminViewStatistics />);
    await waitFor(() => expect(mockGetAdminViewStatistics).toHaveBeenCalledTimes(1));

    fireEvent.change(screen.getByLabelText("開始日"), { target: { value: "2026-12-10" } });
    fireEvent.click(screen.getByRole("button", { name: "集計" }));

    expect(
      await screen.findByText("開始日は終了日以前の日付を入力してください")
    ).toBeInTheDocument();
    expect(mockGetAdminViewStatistics).toHaveBeenCalledTimes(1);
  });

  it("取得に失敗した場合、エラーメッセージを表示すること", async () => {
    mockGetAdminViewStatistics.mockRejectedValue(new Error("アクセス解析の取得に失敗しました"));

    render(<AdminViewStatistics />);

    expect(await screen.findByText("アクセス解析の取得に失敗しました")).toBeInTheDocument();
  });
});
