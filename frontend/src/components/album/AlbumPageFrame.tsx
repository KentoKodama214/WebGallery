import type { ReactNode } from "react";
import type { FrameSize } from "@/lib/frame/definition";

interface AlbumPageFrameProps {
  /** ページのサイズ（mm。アルバムで共通） */
  pageSize: FrameSize;
  /** ページに置く額縁のサイズ（mm） */
  frameSize: FrameSize;
  /** 額縁（横幅いっぱいに広がり、縦横比を自身で保つ要素。`FrameCanvas` を想定） */
  children: ReactNode;
}

/**
 * アルバムのページの中に、額縁を縦横比を保って収めて中央に置く
 *
 * ページの縦横比は親（`AlbumBook` のページ）が保つため、額縁とページの縦横比から額縁の横幅をページに対する % で決める
 * （額縁の方が横長であれば横幅に、縦長であれば縦幅に合わせる）。額縁とページの縦横比が同じ場合は、余白を作らずページ全面に表示する。
 */
export function AlbumPageFrame({ pageSize, frameSize, children }: AlbumPageFrameProps) {
  const pageAspect = pageSize.width / pageSize.height;
  const frameAspect = frameSize.width / frameSize.height;
  const widthRatio = frameAspect >= pageAspect ? 1 : frameAspect / pageAspect;
  return (
    <div className="absolute inset-0 flex items-center justify-center" data-testid="album-page-frame">
      <div style={{ width: `${widthRatio * 100}%` }}>{children}</div>
    </div>
  );
}
