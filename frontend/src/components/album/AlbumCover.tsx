import { toFontFamilyCss } from "@/lib/frame/definition";

/** 表紙の地の色（布張りのアルバムを想定した濃い色） */
const COVER_COLOR = "#2f3a34";

/** 表紙の文字の色 */
const COVER_TEXT_COLOR = "#f1e9d6";

interface AlbumCoverProps {
  /** ポートフォリオのテーマ（表紙の題名） */
  theme: string;
  /** ポートフォリオの説明文（空の場合は載せない） */
  description: string;
}

/**
 * アルバムの表紙（写真なし。テーマと説明文を載せる）
 *
 * 表紙はアルバムのページと同じ大きさで描画されるため、文字の大きさは表紙の横幅に対する比率（cqw）で指定し、
 * 表示の大きさが変わっても表紙の中での見え方を保つ。長い説明文（最大2000文字）でも題名が押し出されないよう、
 * 説明文の欄だけを縮めて、はみ出す分を隠す。
 */
export function AlbumCover({ theme, description }: AlbumCoverProps) {
  return (
    <div
      className="absolute inset-0 flex flex-col items-center justify-center overflow-hidden"
      style={{ backgroundColor: COVER_COLOR, color: COVER_TEXT_COLOR, containerType: "inline-size" }}
      data-testid="album-cover"
    >
      {/* 表紙の内側の飾り枠 */}
      <div
        aria-hidden="true"
        className="absolute pointer-events-none"
        style={{ inset: "5cqw", border: `0.4cqw solid ${COVER_TEXT_COLOR}`, opacity: 0.55 }}
      />
      <div className="flex flex-col items-center text-center" style={{ width: "76%", maxHeight: "80%", gap: "5cqw" }}>
        <p
          className="font-bold leading-snug break-words w-full shrink-0"
          style={{ fontFamily: toFontFamilyCss("mincho"), fontSize: "7.5cqw" }}
        >
          {theme}
        </p>
        <div aria-hidden="true" className="shrink-0" style={{ width: "24cqw", borderTop: `0.3cqw solid ${COVER_TEXT_COLOR}` }} />
        {description && (
          <p
            className="whitespace-pre-wrap break-words overflow-hidden min-h-0 w-full leading-relaxed"
            style={{ fontFamily: toFontFamilyCss("mincho"), fontSize: "3.4cqw", opacity: 0.9 }}
          >
            {description}
          </p>
        )}
      </div>
    </div>
  );
}

/**
 * アルバムの裏表紙（写真・文字なし）
 *
 * 表紙と同じ地の色・飾り枠にし、表紙と揃った1冊のアルバムに見せる。
 */
export function AlbumBackCover() {
  return (
    <div
      className="absolute inset-0 overflow-hidden"
      style={{ backgroundColor: COVER_COLOR, containerType: "inline-size" }}
      data-testid="album-back-cover"
    >
      <div
        aria-hidden="true"
        className="absolute pointer-events-none"
        style={{ inset: "5cqw", border: `0.4cqw solid ${COVER_TEXT_COLOR}`, opacity: 0.55 }}
      />
    </div>
  );
}
