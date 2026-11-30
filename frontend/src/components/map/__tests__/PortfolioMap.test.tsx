import { render, waitFor } from "@testing-library/react";
import "@testing-library/jest-dom";
import { JAPAN_INITIAL_BOUNDS, JAPAN_MAX_BOUNDS, PortfolioMap } from "../PortfolioMap";
import type { MapPin } from "@/lib/portfolio-api/types";

type Handler = () => void;

/** ピンごとのマーカーのモック（作成順） */
const mockMarkers: {
  addTo: jest.Mock;
  on: jest.Mock;
  setIcon: jest.Mock;
  getLatLng: jest.Mock;
  clickHandler?: Handler;
}[] = [];

const mockContains = jest.fn(() => true);

const mockMap = {
  fitBounds: jest.fn(),
  panTo: jest.fn(),
  remove: jest.fn(),
  getBounds: jest.fn(() => ({ contains: mockContains })),
};

const mockLeaflet = {
  map: jest.fn(() => mockMap),
  tileLayer: jest.fn(() => ({ addTo: jest.fn() })),
  marker: jest.fn((latLng: [number, number]) => {
    const marker = {
      addTo: jest.fn(),
      on: jest.fn((event: string, handler: Handler) => {
        if (event === "click") marker.clickHandler = handler;
      }),
      setIcon: jest.fn(),
      getLatLng: jest.fn(() => latLng),
      clickHandler: undefined as Handler | undefined,
    };
    marker.addTo.mockReturnValue(marker);
    mockMarkers.push(marker);
    return marker;
  }),
  divIcon: jest.fn((options: { html: string }) => options),
};

jest.mock("leaflet", () => mockLeaflet);

const PINS: MapPin[] = [
  { latitude: 35.0394, longitude: 135.7292, locationName: "金閣寺", photos: [] },
  { latitude: 34.6873, longitude: 135.5262, locationName: "大阪城", photos: [] },
];

describe("PortfolioMap", () => {
  beforeEach(() => {
    jest.clearAllMocks();
    mockMarkers.length = 0;
    mockContains.mockReturnValue(true);
  });

  it("日本周辺に範囲を制限した地図に、撮影地点ごとのピンを撮影場所の名前付きで立てること", async () => {
    const { getByTestId } = render(<PortfolioMap pins={PINS} selectedIndex={null} onSelect={jest.fn()} />);

    const container = getByTestId("portfolio-map");
    expect(container).toHaveAttribute("role", "group");
    expect(container).toHaveAccessibleName("撮影地の地図（ピンを選ぶと、その場所で撮影した写真を表示します）");
    await waitFor(() => expect(mockLeaflet.marker).toHaveBeenCalledTimes(2));
    expect(mockLeaflet.map).toHaveBeenCalledWith(
      container,
      expect.objectContaining({ maxBounds: JAPAN_MAX_BOUNDS, maxBoundsViscosity: 1.0 })
    );
    expect(mockMap.fitBounds).toHaveBeenCalledWith(JAPAN_INITIAL_BOUNDS);
    expect(mockLeaflet.marker).toHaveBeenNthCalledWith(
      1,
      [35.0394, 135.7292],
      expect.objectContaining({ title: "金閣寺", keyboard: true })
    );
    expect(mockLeaflet.marker).toHaveBeenNthCalledWith(
      2,
      [34.6873, 135.5262],
      expect.objectContaining({ title: "大阪城" })
    );
  });

  it("ピンをクリックすると、そのピンの添字を通知すること", async () => {
    const onSelect = jest.fn();
    render(<PortfolioMap pins={PINS} selectedIndex={null} onSelect={onSelect} />);
    await waitFor(() => expect(mockMarkers).toHaveLength(2));

    mockMarkers[1].clickHandler?.();

    expect(onSelect).toHaveBeenCalledWith(1);
  });

  it("選択中のピンの色を変え、表示範囲の外にある場合はそのピンへ移動すること", async () => {
    const { rerender } = render(<PortfolioMap pins={PINS} selectedIndex={null} onSelect={jest.fn()} />);
    await waitFor(() => expect(mockMarkers).toHaveLength(2));
    mockContains.mockReturnValue(false);

    rerender(<PortfolioMap pins={PINS} selectedIndex={1} onSelect={jest.fn()} />);

    await waitFor(() => expect(mockMap.panTo).toHaveBeenCalledWith([34.6873, 135.5262]));
    const selectedIcon = mockMarkers[1].setIcon.mock.calls.at(-1)?.[0] as { html: string };
    const otherIcon = mockMarkers[0].setIcon.mock.calls.at(-1)?.[0] as { html: string };
    expect(selectedIcon.html).toContain("#1d4ed8");
    expect(otherIcon.html).toContain("#e11d48");
  });

  it("アンマウント時に地図を破棄すること", async () => {
    const { unmount } = render(<PortfolioMap pins={PINS} selectedIndex={null} onSelect={jest.fn()} />);
    await waitFor(() => expect(mockMarkers).toHaveLength(2));

    unmount();

    expect(mockMap.remove).toHaveBeenCalled();
  });
});
