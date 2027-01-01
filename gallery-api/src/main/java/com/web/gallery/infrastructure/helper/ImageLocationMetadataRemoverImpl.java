package com.web.gallery.infrastructure.helper;

import com.web.gallery.application.helper.ImageLocationMetadataRemover;
import com.web.gallery.domain.model.photo.ImageFile;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.zip.CRC32;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

/**
 * 画像ファイルの実バイナリから、撮影場所を特定できるメタデータを取り除く{@link ImageLocationMetadataRemover}の実装クラス
 *
 * <p>写真の位置情報の公開範囲（{@code photo_mst.is_location_public}）はAPIのレスポンスで制御しているが、
 * 画像そのものにEXIFのGPS情報が残っていると、署名付きURLから画像を取得して解析するだけで撮影地点がわかってしまう。 そのため保存前に次を取り除く。
 *
 * <ul>
 *   <li>EXIFのGPS IFD：エントリと値を0で上書きし、エントリ数を0にする（向き・撮影設定などGPS以外のEXIFは残す。
 *       向きを消すとスマートフォンで撮った写真が回転して表示されるため）。TIFF構造を解釈できない場合はEXIF全体を取り除く
 *   <li>XMP：GPS座標を持ちうるため丸ごと取り除く（表示には使わない）
 *   <li>JPEGのAPP13（Photoshop IRB・IPTC）：XMPや撮影地の情報を含みうるため丸ごと取り除く
 *   <li>JPEGの主画像の終わり（EOI）より後ろに連結されたデータ：Motion Photoの動画やMPF（マルチピクチャ）の副画像は、
 *       独自のEXIFや位置情報を持ちうるため取り除く（表示には主画像しか使わない）。副画像の位置を示すAPP2（MPF）もあわせて取り除く
 *   <li>PNGの{@code Raw profile type}テキスト：EXIF・XMPを16進テキストで埋め込む形式のため取り除く
 * </ul>
 *
 * <p>対象はJPEG・PNG・WebP。GIFはEXIFを持たないため変更しない。メーカー独自領域（MakerNote）に記録された位置情報は対象外。
 * 構造が壊れていて解釈できない箇所以降は、そのまま残す（投稿者自身の位置情報を守るための処理で、 壊れた画像は表示もできないため、アップロード自体は拒否しない）
 */
@Component
public class ImageLocationMetadataRemoverImpl implements ImageLocationMetadataRemover {

  /** EXIFのGPS IFDへのポインタのタグ番号 */
  private static final int TAG_GPS_INFO = 0x8825;

  /** JPEG APP1のEXIF識別子 */
  private static final byte[] EXIF_HEADER = "Exif\0\0".getBytes(StandardCharsets.ISO_8859_1);

  /** JPEG APP1のXMP識別子 */
  private static final byte[] XMP_HEADER =
      "http://ns.adobe.com/xap/1.0/\0".getBytes(StandardCharsets.ISO_8859_1);

  /** JPEG APP1の拡張XMP識別子 */
  private static final byte[] EXTENDED_XMP_HEADER =
      "http://ns.adobe.com/xmp/extension/\0".getBytes(StandardCharsets.ISO_8859_1);

  /** JPEG APP2のMPF（マルチピクチャフォーマット）識別子 */
  private static final byte[] MPF_HEADER = "MPF\0".getBytes(StandardCharsets.ISO_8859_1);

  /** PNGのシグネチャ */
  private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

  /** WebP（VP8X）のフラグのうちEXIFの有無を表すビット */
  private static final int VP8X_FLAG_EXIF = 0x08;

  /** WebP（VP8X）のフラグのうちXMPの有無を表すビット */
  private static final int VP8X_FLAG_XMP = 0x04;

  /**
   * 画像ファイルから撮影場所を特定できるメタデータを取り除く
   *
   * @param imageFile 画像ファイル
   * @return 位置情報を取り除いた画像ファイル（ファイル名・Content-Typeは元のまま）
   */
  @Override
  public ImageFile remove(ImageFile imageFile) {
    MultipartFile original = imageFile.value();
    try (InputStream inputStream = original.getInputStream()) {
      return new ImageFile(
          new SanitizedMultipartFile(original, remove(inputStream.readAllBytes())));
    } catch (IOException e) {
      throw new UncheckedIOException("画像ファイルの読み込みに失敗しました。", e);
    }
  }

  /**
   * 画像ファイルのバイト列から、撮影場所を特定できるメタデータを取り除いたバイト列を返す
   *
   * <p>形式はマジックバイトで判定する。JPEG・PNG・WebP以外（GIF等）はそのまま返す
   *
   * @param image 画像ファイルのバイト列
   * @return 位置情報を取り除いた画像ファイルのバイト列
   */
  byte[] remove(byte[] image) {
    if (isJpeg(image)) {
      return removeFromJpeg(image);
    }
    if (startsWith(image, 0, PNG_SIGNATURE)) {
      return removeFromPng(image);
    }
    if (isWebp(image)) {
      return removeFromWebp(image);
    }
    return image;
  }

  /**
   * JPEGのセグメントを走査し、EXIFのGPS情報・XMP・APP13・MPFと、主画像の終わり（EOI）より後ろのデータを取り除く
   *
   * <p>SOS（スキャンの開始）の後ろに続く圧縮データはそのまま残し、次のマーカーから走査を続ける （プログレッシブJPEGはスキャンが複数あり、
   * スキャンの間にもセグメントが入るため）。EOIの後ろには、Motion Photoの動画やMPFの副画像が連結されていることがあり、 それぞれ独自のEXIFや位置情報を持ちうるため出力しない
   *
   * @param image JPEGのバイト列
   * @return 位置情報を取り除いたJPEGのバイト列
   */
  private byte[] removeFromJpeg(byte[] image) {
    ByteArrayOutputStream out = new ByteArrayOutputStream(image.length);
    out.write(image, 0, 2);
    int pos = 2;
    while (pos < image.length) {
      if ((image[pos] & 0xFF) != 0xFF) {
        return copyRemainder(out, image, pos);
      }
      // マーカー前の埋め草（0xFFの連続）を読み飛ばす
      int markerPos = pos;
      while (markerPos + 1 < image.length && (image[markerPos + 1] & 0xFF) == 0xFF) {
        markerPos++;
      }
      if (markerPos + 1 >= image.length) {
        return copyRemainder(out, image, pos);
      }
      int marker = image[markerPos + 1] & 0xFF;
      // EOI（主画像の終わり）で打ち切り、後ろに連結されたデータ（Motion Photoの動画・MPFの副画像など）は出力しない
      if (marker == 0xD9) {
        out.write(image, markerPos, 2);
        return out.toByteArray();
      }
      // 長さを持たないマーカー（TEM・RST0〜7）
      if (marker == 0x01 || (marker >= 0xD0 && marker <= 0xD7)) {
        out.write(image, markerPos, 2);
        pos = markerPos + 2;
        continue;
      }
      if (markerPos + 4 > image.length) {
        return copyRemainder(out, image, pos);
      }
      int length = readUnsignedShort(image, markerPos + 2, false);
      int segmentEnd = markerPos + 2 + length;
      if (length < 2 || segmentEnd > image.length) {
        return copyRemainder(out, image, pos);
      }
      int payload = markerPos + 4;
      int payloadLength = length - 2;
      byte[] segment = Arrays.copyOfRange(image, markerPos, segmentEnd);
      boolean keep = true;
      if (marker == 0xE1) {
        if (startsWith(image, payload, EXIF_HEADER)) {
          // 失敗した場合（TIFF構造を解釈できない）はEXIF全体を取り除く
          keep =
              clearGpsInTiff(segment, 4 + EXIF_HEADER.length, payloadLength - EXIF_HEADER.length);
        } else if (startsWith(image, payload, XMP_HEADER)
            || startsWith(image, payload, EXTENDED_XMP_HEADER)) {
          keep = false;
        }
      } else if (marker == 0xE2 && startsWith(image, payload, MPF_HEADER)) {
        // 副画像はEOIの後ろに置かれ出力しないため、その位置を示すMPFも取り除く
        keep = false;
      } else if (marker == 0xED) {
        keep = false;
      }
      if (keep) {
        out.write(segment, 0, segment.length);
      }
      pos = segmentEnd;
      // SOSの後ろはマーカーを含まない圧縮データのため、次のマーカーの直前までそのまま出力する
      if (marker == 0xDA) {
        int scanEnd = findScanEnd(image, segmentEnd);
        out.write(image, segmentEnd, scanEnd - segmentEnd);
        pos = scanEnd;
      }
    }
    return out.toByteArray();
  }

  /**
   * SOSに続く圧縮データの終わり（次のマーカーの位置）を探す
   *
   * <p>圧縮データ中の0xFFは、0x00（バイトスタッフィング）またはRST0〜7（0xD0〜0xD7）が続く場合に限りデータの一部で、
   * それ以外（埋め草の0xFFを含む）が続く場合はマーカーの始まりとみなす
   *
   * @param image JPEGのバイト列
   * @param start 圧縮データの開始位置
   * @return 次のマーカーの位置。見つからない場合はバイト列の長さ
   */
  private static int findScanEnd(byte[] image, int start) {
    int pos = start;
    while (pos + 1 < image.length) {
      if ((image[pos] & 0xFF) == 0xFF) {
        int next = image[pos + 1] & 0xFF;
        if (next != 0x00 && (next < 0xD0 || next > 0xD7)) {
          return pos;
        }
        pos += 2;
        continue;
      }
      pos++;
    }
    return image.length;
  }

  /**
   * PNGのチャンクを走査し、eXIfのGPS情報・XMP・Raw profileテキストを取り除く
   *
   * @param image PNGのバイト列
   * @return 位置情報を取り除いたPNGのバイト列
   */
  private byte[] removeFromPng(byte[] image) {
    ByteArrayOutputStream out = new ByteArrayOutputStream(image.length);
    out.write(image, 0, PNG_SIGNATURE.length);
    int pos = PNG_SIGNATURE.length;
    while (pos < image.length) {
      if (pos + 12 > image.length) {
        return copyRemainder(out, image, pos);
      }
      long length = readUnsignedInt(image, pos, false);
      if (length > image.length - pos - 12) {
        return copyRemainder(out, image, pos);
      }
      int dataStart = pos + 8;
      int chunkEnd = dataStart + (int) length + 4;
      String type = new String(image, pos + 4, 4, StandardCharsets.ISO_8859_1);
      byte[] chunk = Arrays.copyOfRange(image, pos, chunkEnd);
      boolean keep = true;
      if ("eXIf".equals(type)) {
        keep = clearGpsInTiff(chunk, 8, (int) length);
        if (keep) {
          writeCrc(chunk);
        }
      } else if ("iTXt".equals(type) || "tEXt".equals(type) || "zTXt".equals(type)) {
        String keyword = readKeyword(image, dataStart, (int) length);
        keep = !"XML:com.adobe.xmp".equals(keyword) && !keyword.startsWith("Raw profile type");
      }
      if (keep) {
        out.write(chunk, 0, chunk.length);
      }
      pos = chunkEnd;
      if ("IEND".equals(type)) {
        break;
      }
    }
    return out.toByteArray();
  }

  /**
   * WebPのチャンクを走査し、EXIFのGPS情報・XMPを取り除く
   *
   * <p>チャンクを取り除いた場合は、RIFFのサイズとVP8Xのフラグを合わせて更新する
   *
   * @param image WebPのバイト列
   * @return 位置情報を取り除いたWebPのバイト列
   */
  private byte[] removeFromWebp(byte[] image) {
    ByteArrayOutputStream out = new ByteArrayOutputStream(image.length);
    out.write(image, 0, 12);
    int pos = 12;
    int vp8xFlagsPos = -1;
    int clearedFlags = 0;
    while (pos + 8 <= image.length) {
      String fourCc = new String(image, pos, 4, StandardCharsets.ISO_8859_1);
      long size = readUnsignedInt(image, pos + 4, true);
      long paddedSize = size + (size & 1);
      if (paddedSize > image.length - pos - 8) {
        break;
      }
      int chunkEnd = pos + 8 + (int) paddedSize;
      byte[] chunk = Arrays.copyOfRange(image, pos, chunkEnd);
      boolean keep = true;
      if ("EXIF".equals(fourCc)) {
        // 一部のエンコーダはJPEGと同じ識別子（Exif\0\0）を付けて格納する
        int tiffStart = startsWith(chunk, 8, EXIF_HEADER) ? 8 + EXIF_HEADER.length : 8;
        keep = clearGpsInTiff(chunk, tiffStart, (int) size - (tiffStart - 8));
        if (!keep) {
          clearedFlags |= VP8X_FLAG_EXIF;
        }
      } else if ("XMP ".equals(fourCc)) {
        keep = false;
        clearedFlags |= VP8X_FLAG_XMP;
      } else if ("VP8X".equals(fourCc) && size >= 1) {
        vp8xFlagsPos = out.size() + 8;
      }
      if (keep) {
        out.write(chunk, 0, chunk.length);
      }
      pos = chunkEnd;
    }
    // 解釈できなかった末尾はそのまま残す
    out.write(image, pos, image.length - pos);
    byte[] result = out.toByteArray();
    writeUnsignedIntLittleEndian(result, 4, result.length - 8L);
    if (vp8xFlagsPos >= 0) {
      result[vp8xFlagsPos] = (byte) (result[vp8xFlagsPos] & ~clearedFlags);
    }
    return result;
  }

  /**
   * TIFF構造（EXIF）のGPS IFDを、エントリと値を0で上書きしたうえでエントリ数0にする（バイト列を直接書き換える）
   *
   * <p>GPS IFDが無い場合は何もしない。オフセットが範囲外を指すなどTIFF構造を解釈できない場合はfalseを返す （呼び出し元はEXIF全体を取り除く）
   *
   * @param data TIFF構造を含むバイト列
   * @param tiffStart TIFFヘッダの開始位置
   * @param tiffLength TIFF構造の長さ
   * @return GPS情報を取り除けた（または元々無かった）場合true
   */
  private boolean clearGpsInTiff(byte[] data, int tiffStart, int tiffLength) {
    if (tiffStart < 0 || tiffLength < 8 || tiffStart + tiffLength > data.length) {
      return false;
    }
    boolean littleEndian;
    if (data[tiffStart] == 'I' && data[tiffStart + 1] == 'I') {
      littleEndian = true;
    } else if (data[tiffStart] == 'M' && data[tiffStart + 1] == 'M') {
      littleEndian = false;
    } else {
      return false;
    }
    if (readUnsignedShort(data, tiffStart + 2, littleEndian) != 42) {
      return false;
    }
    long ifd0 = readUnsignedInt(data, tiffStart + 4, littleEndian);
    long gpsIfd = findTagValue(data, tiffStart, tiffLength, ifd0, TAG_GPS_INFO, littleEndian);
    if (gpsIfd == -2) {
      return false;
    }
    if (gpsIfd == -1) {
      return true;
    }
    if (gpsIfd + 2 > tiffLength) {
      return false;
    }
    int gpsPos = tiffStart + (int) gpsIfd;
    int count = readUnsignedShort(data, gpsPos, littleEndian);
    if (gpsIfd + 2 + 12L * count > tiffLength) {
      return false;
    }
    for (int i = 0; i < count; i++) {
      int entry = gpsPos + 2 + 12 * i;
      int typeSize = typeSize(readUnsignedShort(data, entry + 2, littleEndian));
      long valueCount = readUnsignedInt(data, entry + 4, littleEndian);
      if (typeSize == 0) {
        return false;
      }
      long valueSize = typeSize * valueCount;
      if (valueSize > 4) {
        long valueOffset = readUnsignedInt(data, entry + 8, littleEndian);
        if (valueOffset + valueSize > tiffLength) {
          return false;
        }
        Arrays.fill(
            data,
            tiffStart + (int) valueOffset,
            tiffStart + (int) (valueOffset + valueSize),
            (byte) 0);
      }
    }
    Arrays.fill(data, gpsPos, gpsPos + 2 + 12 * count, (byte) 0);
    return true;
  }

  /**
   * IFDから指定したタグの値（LONG）を探す
   *
   * @param data TIFF構造を含むバイト列
   * @param tiffStart TIFFヘッダの開始位置
   * @param tiffLength TIFF構造の長さ
   * @param ifdOffset IFDのオフセット（TIFFヘッダの開始位置から）
   * @param tag タグ番号
   * @param littleEndian リトルエンディアンの場合true
   * @return タグの値。タグが無い場合は-1、IFDが範囲外の場合は-2
   */
  private static long findTagValue(
      byte[] data, int tiffStart, int tiffLength, long ifdOffset, int tag, boolean littleEndian) {
    if (ifdOffset < 8 || ifdOffset + 2 > tiffLength) {
      return -2;
    }
    int ifdPos = tiffStart + (int) ifdOffset;
    int count = readUnsignedShort(data, ifdPos, littleEndian);
    if (ifdOffset + 2 + 12L * count > tiffLength) {
      return -2;
    }
    for (int i = 0; i < count; i++) {
      int entry = ifdPos + 2 + 12 * i;
      if (readUnsignedShort(data, entry, littleEndian) == tag) {
        return readUnsignedInt(data, entry + 8, littleEndian);
      }
    }
    return -1;
  }

  /**
   * TIFFの型番号から1要素あたりのバイト数を返す
   *
   * @param type 型番号
   * @return バイト数。未知の型の場合は0
   */
  private static int typeSize(int type) {
    return switch (type) {
      case 1, 2, 6, 7 -> 1;
      case 3, 8 -> 2;
      case 4, 9, 11 -> 4;
      case 5, 10, 12 -> 8;
      default -> 0;
    };
  }

  /**
   * 解釈できなかった位置以降をそのまま出力に追加し、結果のバイト列を返す
   *
   * @param out 出力先
   * @param image 元のバイト列
   * @param pos 解釈できなかった位置
   * @return 結果のバイト列
   */
  private static byte[] copyRemainder(ByteArrayOutputStream out, byte[] image, int pos) {
    out.write(image, pos, image.length - pos);
    return out.toByteArray();
  }

  private static boolean isJpeg(byte[] image) {
    return image.length >= 4 && (image[0] & 0xFF) == 0xFF && (image[1] & 0xFF) == 0xD8;
  }

  private static boolean isWebp(byte[] image) {
    return image.length >= 12
        && startsWith(image, 0, "RIFF".getBytes(StandardCharsets.ISO_8859_1))
        && startsWith(image, 8, "WEBP".getBytes(StandardCharsets.ISO_8859_1));
  }

  private static boolean startsWith(byte[] data, int offset, byte[] prefix) {
    if (offset < 0 || offset + prefix.length > data.length) {
      return false;
    }
    for (int i = 0; i < prefix.length; i++) {
      if (data[offset + i] != prefix[i]) {
        return false;
      }
    }
    return true;
  }

  /**
   * PNGのテキストチャンクのキーワード（NUL終端）を読む
   *
   * @param data PNGのバイト列
   * @param start チャンクのデータの開始位置
   * @param length チャンクのデータの長さ
   * @return キーワード。NULが無い場合はデータ全体
   */
  private static String readKeyword(byte[] data, int start, int length) {
    int end = start;
    while (end < start + length && data[end] != 0) {
      end++;
    }
    return new String(data, start, end - start, StandardCharsets.ISO_8859_1);
  }

  /**
   * PNGチャンク（長さ・種類・データ・CRC）のCRCを、種類とデータから計算し直して書き込む
   *
   * @param chunk PNGチャンクのバイト列
   */
  private static void writeCrc(byte[] chunk) {
    CRC32 crc = new CRC32();
    crc.update(chunk, 4, chunk.length - 8);
    long value = crc.getValue();
    int pos = chunk.length - 4;
    chunk[pos] = (byte) (value >>> 24);
    chunk[pos + 1] = (byte) (value >>> 16);
    chunk[pos + 2] = (byte) (value >>> 8);
    chunk[pos + 3] = (byte) value;
  }

  private static int readUnsignedShort(byte[] data, int pos, boolean littleEndian) {
    int b0 = data[pos] & 0xFF;
    int b1 = data[pos + 1] & 0xFF;
    return littleEndian ? (b1 << 8) | b0 : (b0 << 8) | b1;
  }

  private static long readUnsignedInt(byte[] data, int pos, boolean littleEndian) {
    long b0 = data[pos] & 0xFF;
    long b1 = data[pos + 1] & 0xFF;
    long b2 = data[pos + 2] & 0xFF;
    long b3 = data[pos + 3] & 0xFF;
    return littleEndian
        ? (b3 << 24) | (b2 << 16) | (b1 << 8) | b0
        : (b0 << 24) | (b1 << 16) | (b2 << 8) | b3;
  }

  private static void writeUnsignedIntLittleEndian(byte[] data, int pos, long value) {
    data[pos] = (byte) value;
    data[pos + 1] = (byte) (value >>> 8);
    data[pos + 2] = (byte) (value >>> 16);
    data[pos + 3] = (byte) (value >>> 24);
  }

  /**
   * 位置情報を取り除いたバイト列を保持する{@link MultipartFile}
   *
   * <p>ファイル名・Content-Typeなどの属性は元のファイルのものを返し、内容だけを差し替える
   */
  private static final class SanitizedMultipartFile implements MultipartFile {
    private final MultipartFile original;
    private final byte[] content;

    private SanitizedMultipartFile(MultipartFile original, byte[] content) {
      this.original = original;
      this.content = content;
    }

    @Override
    public String getName() {
      return original.getName();
    }

    @Override
    public String getOriginalFilename() {
      return original.getOriginalFilename();
    }

    @Override
    public String getContentType() {
      return original.getContentType();
    }

    @Override
    public boolean isEmpty() {
      return content.length == 0;
    }

    @Override
    public long getSize() {
      return content.length;
    }

    @Override
    public byte[] getBytes() {
      return content.clone();
    }

    @Override
    public InputStream getInputStream() {
      return new ByteArrayInputStream(content);
    }

    @Override
    public void transferTo(File dest) throws IOException {
      Files.write(dest.toPath(), content);
    }
  }
}
