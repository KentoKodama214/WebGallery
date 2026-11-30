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

/** 地図の大きさ（px） */
const MAP_SIZE = { x: 900, y: 600 };

/** ピンの地図上の位置（px） */
const mockContainerPoint = jest.fn(() => ({ x: 100, y: 100 }));

const mockMap = {
  fitBounds: jest.fn(),
  panBy: jest.fn(),
  remove: jest.fn(),
  getSize: jest.fn(() => MAP_SIZE),
  latLngToContainerPoint: jest.fn(() => mockContainerPoint()),
  attributionControl: { setPosition: jest.fn() },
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
    mockContainerPoint.mockReturnValue({ x: 100, y: 100 });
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
    // 右側に重ねる写真のパネルで隠れないよう、帰属表示は左下に置く
    expect(mockMap.attributionControl.setPosition).toHaveBeenCalledWith("bottomleft");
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

  it("選択中のピンの色を変えること", async () => {
    const { rerender } = render(<PortfolioMap pins={PINS} selectedIndex={null} onSelect={jest.fn()} />);
    await waitFor(() => expect(mockMarkers).toHaveLength(2));

    rerender(<PortfolioMap pins={PINS} selectedIndex={1} onSelect={jest.fn()} />);

    await waitFor(() => expect(mockMarkers[1].setIcon).toHaveBeenCalled());
    const selectedIcon = mockMarkers[1].setIcon.mock.calls.at(-1)?.[0] as { html: string };
    const otherIcon = mockMarkers[0].setIcon.mock.calls.at(-1)?.[0] as { html: string };
    expect(selectedIcon.html).toContain("#1d4ed8");
    expect(otherIcon.html).toContain("#e11d48");
  });

  it("選んだピンが右端に重ねたパネルの下に隠れる場合、隠れていない範囲の中央へピンが来るよう地図を動かすこと", async () => {
    const { rerender } = render(
      <PortfolioMap pins={PINS} selectedIndex={null} onSelect={jest.fn()} getRightInset={() => 300} />
    );
    await waitFor(() => expect(mockMarkers).toHaveLength(2));
    mockContainerPoint.mockReturnValue({ x: 800, y: 200 });

    rerender(<PortfolioMap pins={PINS} selectedIndex={1} onSelect={jest.fn()} getRightInset={() => 300} />);

    // 隠れていない範囲は幅600px。その中央（300, 300）へピンを移す
    await waitFor(() => expect(mockMap.panBy).toHaveBeenCalledWith([500, -100]));
    expect(mockMap.latLngToContainerPoint).toHaveBeenCalledWith([34.6873, 135.5262]);
  });

  it("選んだピンが隠れていない範囲にある場合、地図を動かさないこと", async () => {
    const { rerender } = render(
      <PortfolioMap pins={PINS} selectedIndex={null} onSelect={jest.fn()} getRightInset={() => 300} />
    );
    await waitFor(() => expect(mockMarkers).toHaveLength(2));
    mockContainerPoint.mockReturnValue({ x: 500, y: 200 });

    rerender(<PortfolioMap pins={PINS} selectedIndex={0} onSelect={jest.fn()} getRightInset={() => 300} />);

    await waitFor(() => expect(mockMarkers[0].setIcon).toHaveBeenCalled());
    expect(mockMap.panBy).not.toHaveBeenCalled();
  });

  it("パネルが地図の全幅を覆う場合（狭い画面）は、地図の全幅を基準に表示範囲の外のピンだけ移動すること", async () => {
    const { rerender } = render(
      <PortfolioMap pins={PINS} selectedIndex={null} onSelect={jest.fn()} getRightInset={() => 900} />
    );
    await waitFor(() => expect(mockMarkers).toHaveLength(2));
    mockContainerPoint.mockReturnValue({ x: 500, y: 200 });

    rerender(<PortfolioMap pins={PINS} selectedIndex={0} onSelect={jest.fn()} getRightInset={() => 900} />);

    await waitFor(() => expect(mockMarkers[0].setIcon).toHaveBeenCalled());
    expect(mockMap.panBy).not.toHaveBeenCalled();
  });

  it("アンマウント時に地図を破棄すること", async () => {
    const { unmount } = render(<PortfolioMap pins={PINS} selectedIndex={null} onSelect={jest.fn()} />);
    await waitFor(() => expect(mockMarkers).toHaveLength(2));

    unmount();

    expect(mockMap.remove).toHaveBeenCalled();
  });
});
