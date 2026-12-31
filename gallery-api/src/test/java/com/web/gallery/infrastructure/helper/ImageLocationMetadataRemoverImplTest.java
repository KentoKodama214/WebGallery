package com.web.gallery.infrastructure.helper;

import static org.junit.jupiter.api.Assertions.*;

import com.drew.imaging.ImageMetadataReader;
import com.drew.metadata.Metadata;
import com.drew.metadata.exif.ExifIFD0Directory;
import com.drew.metadata.exif.GpsDirectory;
import com.web.gallery.domain.model.photo.ImageFile;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("test")
class ImageLocationMetadataRemoverImplTest {
  private final ImageLocationMetadataRemoverImpl remover = new ImageLocationMetadataRemoverImpl();

  /** GPS緯度（35度41分22秒）の値。除去後のバイト列に残っていないことを確認するために使う */
  private static final int LATITUDE_DEGREES = 35;

  private static final int LATITUDE_MINUTES = 41;

  private static final int LATITUDE_SECONDS = 22;

  /**
   * 向き（Orientation=6）とGPS（緯度の南北・緯度）を持つ、リトルエンディアンのTIFF構造を生成する
   *
   * <p>構造：TIFFヘッダ(8) → IFD0（Orientation・GPSInfoの2エントリ）→ GPS IFD（GPSLatitudeRef・GPSLatitudeの2エントリ）→
   * GPSLatitudeの値（RATIONAL×3）
   *
   * @return TIFF構造のバイト列
   */
  private static byte[] buildTiffWithGps() {
    int ifd0Offset = 8;
    int ifd0Size = 2 + 12 * 2 + 4;
    int gpsIfdOffset = ifd0Offset + ifd0Size;
    int gpsIfdSize = 2 + 12 * 2 + 4;
    int latitudeOffset = gpsIfdOffset + gpsIfdSize;
    ByteBuffer buffer = ByteBuffer.allocate(latitudeOffset + 24).order(ByteOrder.LITTLE_ENDIAN);
    buffer.put((byte) 'I').put((byte) 'I').putShort((short) 42).putInt(ifd0Offset);
    // IFD0
    buffer.putShort((short) 2);
    buffer
        .putShort((short) 0x0112)
        .putShort((short) 3)
        .putInt(1)
        .putShort((short) 6)
        .putShort((short) 0);
    buffer.putShort((short) 0x8825).putShort((short) 4).putInt(1).putInt(gpsIfdOffset);
    buffer.putInt(0);
    // GPS IFD
    buffer.putShort((short) 2);
    buffer
        .putShort((short) 0x0001)
        .putShort((short) 2)
        .putInt(2)
        .put((byte) 'N')
        .put((byte) 0)
        .putShort((short) 0);
    buffer.putShort((short) 0x0002).putShort((short) 5).putInt(3).putInt(latitudeOffset);
    buffer.putInt(0);
    // GPSLatitude
    buffer.putInt(LATITUDE_DEGREES).putInt(1);
    buffer.putInt(LATITUDE_MINUTES).putInt(1);
    buffer.putInt(LATITUDE_SECONDS).putInt(1);
    return buffer.array();
  }

  /** JPEGのセグメント（マーカー＋長さ＋データ）を生成する */
  private static byte[] jpegSegment(int marker, byte[] payload) {
    return ByteBuffer.allocate(4 + payload.length)
        .put((byte) 0xFF)
        .put((byte) marker)
        .putShort((short) (payload.length + 2))
        .put(payload)
        .array();
  }

  private static byte[] concat(byte[]... parts) {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    for (byte[] part : parts) {
      out.writeBytes(part);
    }
    return out.toByteArray();
  }

  private static byte[] ascii(String value) {
    return value.getBytes(StandardCharsets.ISO_8859_1);
  }

  /** EXIF（向き・GPS）とXMPとAPP13を持ち、画像データ（SOS以降）を伴うJPEGを生成する */
  private static byte[] buildJpeg() {
    return concat(
        new byte[] {(byte) 0xFF, (byte) 0xD8},
        jpegSegment(0xE0, concat(ascii("JFIF\0"), new byte[] {1, 1, 0, 0, 1, 0, 1, 0, 0})),
        jpegSegment(0xE1, concat(ascii("Exif\0\0"), buildTiffWithGps())),
        jpegSegment(
            0xE1,
            concat(
                ascii("http://ns.adobe.com/xap/1.0/\0"),
                ascii("<x:xmpmeta><exif:GPSLatitude>35,41.37N</exif:GPSLatitude></x:xmpmeta>"))),
        jpegSegment(0xED, ascii("Photoshop 3.0\0city")),
        jpegSegment(0xDA, new byte[] {1, 1, 0, 0, 0x3F, 0}),
        new byte[] {0x12, 0x34, (byte) 0xFF, (byte) 0xD9});
  }

  /** PNGのチャンク（長さ＋種類＋データ＋CRC）を生成する */
  private static byte[] pngChunk(String type, byte[] data) {
    CRC32 crc = new CRC32();
    crc.update(ascii(type));
    crc.update(data);
    return ByteBuffer.allocate(12 + data.length)
        .putInt(data.length)
        .put(ascii(type))
        .put(data)
        .putInt((int) crc.getValue())
        .array();
  }

  /** WebPのチャンク（FourCC＋長さ＋データ＋パディング）を生成する */
  private static byte[] webpChunk(String fourCc, byte[] data) {
    ByteBuffer buffer =
        ByteBuffer.allocate(8 + data.length + (data.length & 1)).order(ByteOrder.LITTLE_ENDIAN);
    return buffer.put(ascii(fourCc)).putInt(data.length).put(data).array();
  }

  /** 緯度の値（RATIONAL×3）のバイト列が含まれているかどうかを返す */
  private static boolean containsLatitudeValue(byte[] data) {
    byte[] latitude =
        ByteBuffer.allocate(24)
            .order(ByteOrder.LITTLE_ENDIAN)
            .putInt(LATITUDE_DEGREES)
            .putInt(1)
            .putInt(LATITUDE_MINUTES)
            .putInt(1)
            .putInt(LATITUDE_SECONDS)
            .putInt(1)
            .array();
    outer:
    for (int i = 0; i + latitude.length <= data.length; i++) {
      for (int j = 0; j < latitude.length; j++) {
        if (data[i + j] != latitude[j]) {
          continue outer;
        }
      }
      return true;
    }
    return false;
  }

  private static boolean contains(byte[] data, String text) {
    return new String(data, StandardCharsets.ISO_8859_1).contains(text);
  }

  @Nested
  @Order(1)
  @TestMethodOrder(MethodOrderer.OrderAnnotation.class)
  class remove {
    @Test
    @Order(1)
    @DisplayName("正常系：EXIFのGPS情報・XMP・APP13を取り除き、向き・JFIF・画像データは残すこと")
    void remove_jpeg() throws Exception {
      byte[] original = buildJpeg();
      Metadata before = ImageMetadataReader.readMetadata(new ByteArrayInputStream(original));
      assertTrue(
          before
              .getFirstDirectoryOfType(GpsDirectory.class)
              .containsTag(GpsDirectory.TAG_LATITUDE));

      byte[] actual = remover.remove(original);

      Metadata after = ImageMetadataReader.readMetadata(new ByteArrayInputStream(actual));
      GpsDirectory gps = after.getFirstDirectoryOfType(GpsDirectory.class);
      assertTrue(gps == null || !gps.containsTag(GpsDirectory.TAG_LATITUDE));
      assertFalse(containsLatitudeValue(actual));
      assertEquals(
          6,
          after
              .getFirstDirectoryOfType(ExifIFD0Directory.class)
              .getInt(ExifIFD0Directory.TAG_ORIENTATION));
      assertFalse(contains(actual, "GPSLatitude"));
      assertFalse(contains(actual, "Photoshop 3.0"));
      assertTrue(contains(actual, "JFIF"));
      // 画像データ（SOS以降）はそのまま残る
      byte[] tail = {0x12, 0x34, (byte) 0xFF, (byte) 0xD9};
      for (int i = 0; i < tail.length; i++) {
        assertEquals(tail[i], actual[actual.length - tail.length + i]);
      }
    }

    @Test
    @Order(2)
    @DisplayName("正常系：EXIFのTIFF構造を解釈できない場合は、EXIF全体を取り除くこと")
    void remove_jpeg_brokenExif() {
      byte[] brokenTiff = buildTiffWithGps();
      // GPS IFDへのオフセットを範囲外にする
      ByteBuffer.wrap(brokenTiff).order(ByteOrder.LITTLE_ENDIAN).putInt(8 + 2 + 12 + 8, 0x7FFFFFFF);
      byte[] original =
          concat(
              new byte[] {(byte) 0xFF, (byte) 0xD8},
              jpegSegment(0xE1, concat(ascii("Exif\0\0"), brokenTiff)),
              new byte[] {(byte) 0xFF, (byte) 0xD9});

      byte[] actual = remover.remove(original);

      assertFalse(contains(actual, "Exif"));
      assertFalse(containsLatitudeValue(actual));
    }

    @Test
    @Order(3)
    @DisplayName("正常系：GPS情報を持たないJPEGは、内容を変えないこと")
    void remove_jpeg_withoutGps() {
      byte[] original =
          concat(
              new byte[] {(byte) 0xFF, (byte) 0xD8},
              jpegSegment(0xE0, ascii("JFIF\0")),
              new byte[] {(byte) 0xFF, (byte) 0xD9});

      assertArrayEquals(original, remover.remove(original));
    }

    @Test
    @Order(4)
    @DisplayName("正常系：セグメント構造が壊れている場合は、解釈できない箇所以降をそのまま残すこと（例外にしない）")
    void remove_jpeg_broken() {
      byte[] original = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00};

      assertArrayEquals(original, remover.remove(original));
    }

    @Test
    @Order(5)
    @DisplayName("正常系：主画像のEOIより後ろに連結されたデータ（副画像のEXIF・動画）とMPFを取り除くこと")
    void remove_jpeg_trailingData() {
      byte[] primary =
          concat(
              new byte[] {(byte) 0xFF, (byte) 0xD8},
              jpegSegment(0xE0, ascii("JFIF\0")),
              jpegSegment(0xE2, concat(ascii("MPF\0"), new byte[] {'I', 'I', '*', 0})),
              jpegSegment(0xDA, new byte[] {1, 1, 0, 0, 0x3F, 0}),
              new byte[] {0x12, 0x34, (byte) 0xFF, (byte) 0xD9});
      // MPFの副画像（GPS付きのEXIFを持つJPEG）と、Motion Photoの動画（位置情報のアトム）を連結する
      byte[] secondary =
          concat(
              new byte[] {(byte) 0xFF, (byte) 0xD8},
              jpegSegment(0xE1, concat(ascii("Exif\0\0"), buildTiffWithGps())),
              new byte[] {(byte) 0xFF, (byte) 0xD9});
      byte[] video = concat(ascii("ftypmp42"), ascii("©xyz+35.6812+139.7671/"));
      byte[] original = concat(primary, secondary, video);

      byte[] actual = remover.remove(original);

      assertFalse(containsLatitudeValue(actual));
      assertFalse(contains(actual, "+35.6812+139.7671/"));
      assertFalse(contains(actual, "MPF"));
      assertTrue(contains(actual, "JFIF"));
      // 主画像の画像データとEOIまでは残り、そこで終わる
      byte[] tail = {0x12, 0x34, (byte) 0xFF, (byte) 0xD9};
      for (int i = 0; i < tail.length; i++) {
        assertEquals(tail[i], actual[actual.length - tail.length + i]);
      }
    }

    @Test
    @Order(6)
    @DisplayName("正常系：プログレッシブJPEGのスキャンの間にあるEXIFのGPS情報を取り除き、各スキャンの圧縮データは残すこと")
    void remove_jpeg_multipleScans() throws Exception {
      // 1つ目のスキャンの圧縮データは、バイトスタッフィング（FF 00）とRST0（FF D0）を含む
      byte[] firstScan = {0x11, (byte) 0xFF, 0x00, 0x22, (byte) 0xFF, (byte) 0xD0, 0x33};
      byte[] secondScan = {0x44, (byte) 0xFF, 0x00, 0x55};
      byte[] original =
          concat(
              new byte[] {(byte) 0xFF, (byte) 0xD8},
              jpegSegment(0xDA, new byte[] {1, 1, 0, 0, 0x3F, 0}),
              firstScan,
              jpegSegment(0xE1, concat(ascii("Exif\0\0"), buildTiffWithGps())),
              jpegSegment(0xDA, new byte[] {1, 1, 0, 0, 0x3F, 0}),
              secondScan,
              new byte[] {(byte) 0xFF, (byte) 0xD9});

      byte[] actual = remover.remove(original);

      assertFalse(containsLatitudeValue(actual));
      Metadata after = ImageMetadataReader.readMetadata(new ByteArrayInputStream(actual));
      GpsDirectory gps = after.getFirstDirectoryOfType(GpsDirectory.class);
      assertTrue(gps == null || !gps.containsTag(GpsDirectory.TAG_LATITUDE));
      // GPS以外は書き換えないため、長さは変わらない（スキャンの圧縮データを取りこぼさない）
      assertEquals(original.length, actual.length);
      String actualText = new String(actual, StandardCharsets.ISO_8859_1);
      assertTrue(actualText.contains(new String(firstScan, StandardCharsets.ISO_8859_1)));
      assertTrue(actualText.contains(new String(secondScan, StandardCharsets.ISO_8859_1)));
    }

    @Test
    @Order(7)
    @DisplayName("正常系：eXIfのGPS情報を取り除いてCRCを計算し直し、XMP・Raw profileテキストを取り除くこと")
    void remove_png() throws Exception {
      byte[] ihdr =
          ByteBuffer.allocate(13).putInt(1).putInt(1).put(new byte[] {8, 2, 0, 0, 0}).array();
      byte[] original =
          concat(
              new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'},
              pngChunk("IHDR", ihdr),
              pngChunk("eXIf", buildTiffWithGps()),
              pngChunk(
                  "iTXt",
                  concat(ascii("XML:com.adobe.xmp\0\0\0\0\0"), ascii("<exif:GPSLatitude/>"))),
              pngChunk("tEXt", concat(ascii("Raw profile type exif\0"), ascii("4578696600"))),
              pngChunk("tEXt", concat(ascii("Comment\0"), ascii("hello"))),
              pngChunk("IEND", new byte[0]));

      byte[] actual = remover.remove(original);

      assertFalse(containsLatitudeValue(actual));
      assertFalse(contains(actual, "XML:com.adobe.xmp"));
      assertFalse(contains(actual, "Raw profile type"));
      assertTrue(contains(actual, "Comment"));
      // eXIfのCRCが正しく計算し直されていること（metadata-extractorで読める）
      Metadata after = ImageMetadataReader.readMetadata(new ByteArrayInputStream(actual));
      GpsDirectory gps = after.getFirstDirectoryOfType(GpsDirectory.class);
      assertTrue(gps == null || !gps.containsTag(GpsDirectory.TAG_LATITUDE));
      int exifPos = new String(actual, StandardCharsets.ISO_8859_1).indexOf("eXIf");
      int length = ByteBuffer.wrap(actual, exifPos - 4, 4).getInt();
      CRC32 crc = new CRC32();
      crc.update(actual, exifPos, 4 + length);
      assertEquals((int) crc.getValue(), ByteBuffer.wrap(actual, exifPos + 4 + length, 4).getInt());
    }

    @Test
    @Order(8)
    @DisplayName("正常系：EXIFのGPS情報を取り除き、XMPチャンクを取り除いてRIFFのサイズとVP8XのXMPフラグを更新すること")
    void remove_webp() {
      byte[] vp8x = {(byte) (0x08 | 0x04), 0, 0, 0, 0, 0, 0, 0, 0, 0};
      byte[] chunks =
          concat(
              webpChunk("VP8X", vp8x),
              webpChunk("VP8 ", new byte[] {1, 2, 3}),
              webpChunk("EXIF", buildTiffWithGps()),
              webpChunk("XMP ", ascii("<exif:GPSLatitude/>")));
      byte[] original =
          concat(
              ascii("RIFF"),
              ByteBuffer.allocate(4)
                  .order(ByteOrder.LITTLE_ENDIAN)
                  .putInt(4 + chunks.length)
                  .array(),
              ascii("WEBP"),
              chunks);

      byte[] actual = remover.remove(original);

      assertFalse(containsLatitudeValue(actual));
      assertFalse(contains(actual, "XMP "));
      assertTrue(contains(actual, "EXIF"));
      assertEquals(
          actual.length - 8, ByteBuffer.wrap(actual, 4, 4).order(ByteOrder.LITTLE_ENDIAN).getInt());
      // VP8Xのフラグ：XMPのビットだけを落とし、EXIFのビットは残す
      assertEquals(0x08, actual[20] & 0xFF);
    }

    @Test
    @Order(9)
    @DisplayName("正常系：GIFなど対象外の形式は、内容を変えないこと")
    void remove_gif() {
      byte[] original = ascii("GIF89a....");

      assertArrayEquals(original, remover.remove(original));
    }

    @Test
    @Order(10)
    @DisplayName("正常系：画像ファイルから除去した内容を、ファイル名・Content-Typeを保ったまま返すこと")
    void remove_imageFile() throws Exception {
      MockMultipartFile original =
          new MockMultipartFile("imageFile", "photo.jpg", "image/jpeg", buildJpeg());

      ImageFile actual = remover.remove(new ImageFile(original));

      assertEquals("photo.jpg", actual.value().getOriginalFilename());
      assertEquals("image/jpeg", actual.value().getContentType());
      assertEquals("imageFile", actual.value().getName());
      byte[] content = actual.value().getInputStream().readAllBytes();
      assertEquals(content.length, actual.value().getSize());
      assertArrayEquals(content, actual.value().getBytes());
      assertFalse(actual.value().isEmpty());
      assertFalse(containsLatitudeValue(content));
    }
  }
}
