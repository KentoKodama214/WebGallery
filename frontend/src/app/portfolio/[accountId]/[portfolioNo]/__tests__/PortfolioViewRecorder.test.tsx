import { render } from "@testing-library/react";
import "@testing-library/jest-dom";
import { StrictMode } from "react";
import { PortfolioViewRecorder } from "../PortfolioViewRecorder";

const mockRecordPortfolioView = jest.fn();
jest.mock("@/lib/api/client", () => ({
  recordPortfolioView: (...args: unknown[]) => mockRecordPortfolioView(...args),
}));

describe("PortfolioViewRecorder", () => {
  beforeEach(() => {
    jest.clearAllMocks();
    mockRecordPortfolioView.mockResolvedValue(undefined);
  });

  it("表示時に、アカウントID・ポートフォリオ番号・document.referrer を渡して閲覧を1回記録し、何も描画しないこと", () => {
    jest.spyOn(document, "referrer", "get").mockReturnValue("https://example.com/");

    const { container } = render(<PortfolioViewRecorder accountId="owner123" portfolioNo={3} />);

    expect(mockRecordPortfolioView).toHaveBeenCalledTimes(1);
    expect(mockRecordPortfolioView).toHaveBeenCalledWith(
      "owner123",
      3,
      "https://example.com/",
      expect.any(AbortSignal)
    );
    expect(container).toBeEmptyDOMElement();
  });

  it("Strict Mode の effect の二重実行では、先のリクエストを中断すること（ログの重複を防ぐ）", () => {
    render(
      <StrictMode>
        <PortfolioViewRecorder accountId="owner123" portfolioNo={3} />
      </StrictMode>
    );

    expect(mockRecordPortfolioView).toHaveBeenCalledTimes(2);
    const firstSignal = mockRecordPortfolioView.mock.calls[0][3] as AbortSignal;
    const secondSignal = mockRecordPortfolioView.mock.calls[1][3] as AbortSignal;
    expect(firstSignal.aborted).toBe(true);
    expect(secondSignal.aborted).toBe(false);
  });

  it("記録に失敗しても例外を外へ出さないこと", async () => {
    mockRecordPortfolioView.mockRejectedValue(new Error("network"));

    expect(() => render(<PortfolioViewRecorder accountId="owner123" portfolioNo={3} />)).not.toThrow();
    // 失敗した Promise が未処理の reject として残らないことを、マイクロタスクを流して確認する
    await Promise.resolve();
  });

  it("アンマウント時にリクエストを中断すること", () => {
    const { unmount } = render(<PortfolioViewRecorder accountId="owner123" portfolioNo={3} />);
    const signal = mockRecordPortfolioView.mock.calls[0][3] as AbortSignal;

    unmount();

    expect(signal.aborted).toBe(true);
  });
});
