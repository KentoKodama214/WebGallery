"use client";

import { useState } from "react";
import type { MapLayout } from "@/lib/portfolio-api/types";
import { PortfolioMap } from "@/components/map/PortfolioMap";
import { PortfolioPhotoImage } from "../PortfolioPhotoImage";

/**
 * 地図型テンプレート
 *
 * 写真に登録された撮影場所をもとに日本地図上にピンを立て、ピン（または地図の下の撮影地の一覧）を選ぶと、
 * その場所で撮影した写真を地図の下に表示する。同じ撮影地点の写真は1本のピンにまとまっている。
 */
export function MapTemplate({ layout }: { layout: MapLayout }) {
  const [selectedIndex, setSelectedIndex] = useState<number | null>(null);

  if (layout.pins.length === 0) {
    return (
      <p className="text-gray-700" data-testid="map-template-empty">
        地図に表示できる写真がありません
      </p>
    );
  }

  const selected = selectedIndex === null ? null : (layout.pins[selectedIndex] ?? null);

  return (
    <div className="flex flex-col gap-6" data-testid="map-template">
      <PortfolioMap pins={layout.pins} selectedIndex={selectedIndex} onSelect={setSelectedIndex} />

      <section aria-live="polite" data-testid="map-selected-pin" className="flex flex-col gap-3">
        {selected ? (
          <>
            <h2 className="text-xl font-bold">{selected.locationName}</h2>
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              {selected.photos.map((photo) => (
                <figure key={photo.photoNo} className="m-0 flex flex-col gap-1">
                  <PortfolioPhotoImage photo={photo} className="w-full max-h-[70vh] object-contain rounded" />
                  <figcaption className="text-sm text-gray-700">
                    {photo.japaneseTitle || photo.englishTitle}
                  </figcaption>
                </figure>
              ))}
            </div>
          </>
        ) : (
          <p className="text-gray-700">地図のピンを選ぶと、その場所で撮影した写真を表示します</p>
        )}
      </section>

      <nav aria-label="撮影地の一覧">
        <ul className="flex flex-wrap gap-2">
          {layout.pins.map((pin, index) => (
            <li key={`${pin.latitude},${pin.longitude}`}>
              <button
                type="button"
                aria-pressed={index === selectedIndex}
                onClick={() => setSelectedIndex(index)}
                className={`text-sm px-3 py-1 border rounded-full ${
                  index === selectedIndex
                    ? "border-blue-700 bg-blue-700 text-white"
                    : "border-gray-400 text-gray-800 hover:bg-gray-100"
                }`}
              >
                {pin.locationName}（{pin.photos.length}枚）
              </button>
            </li>
          ))}
        </ul>
      </nav>
    </div>
  );
}
