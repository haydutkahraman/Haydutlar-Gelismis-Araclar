import com.github.luben.zstd.ZstdInputStream;
import com.github.luben.zstd.ZstdOutputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Arrays;

public final class ZstdRoundTripTest {
  private static byte[] compress(byte[] input) throws Exception {
    ByteArrayOutputStream output = new ByteArrayOutputStream();
    ZstdOutputStream stream = new ZstdOutputStream(output);
    try {
      stream.write(input);
    } finally {
      stream.close();
    }
    return output.toByteArray();
  }

  private static byte[] decompress(byte[] input) throws Exception {
    ZstdInputStream stream = new ZstdInputStream(new ByteArrayInputStream(input));
    ByteArrayOutputStream output = new ByteArrayOutputStream();
    try {
      byte[] buffer = new byte[8192];
      int count;
      while ((count = stream.read(buffer)) != -1) output.write(buffer, 0, count);
    } finally {
      stream.close();
    }
    return output.toByteArray();
  }

  private static void verify(byte[] input) throws Exception {
    byte[] compressed = compress(input);
    if (compressed.length < 4 || (compressed[0] & 255) != 0x28 ||
        (compressed[1] & 255) != 0xB5 || (compressed[2] & 255) != 0x2F ||
        (compressed[3] & 255) != 0xFD) {
      throw new AssertionError("Output is not a Zstandard frame");
    }
    byte[] restored = decompress(compressed);
    if (!Arrays.equals(input, restored)) throw new AssertionError("Zstandard round-trip mismatch");
  }

  public static void main(String[] args) throws Exception {
    verify(new byte[0]);
    verify("Haydutlar Chat Türkçe yedekleme – Zstandard/GZIP".getBytes("UTF-8"));
    byte[] large = new byte[2 * 1024 * 1024];
    for (int i = 0; i < large.length; i++) large[i] = (byte) ((i * 31 + i / 17) & 255);
    verify(large);
    System.out.println("ZSTD ROUND-TRIP PASSED: empty, UTF-8/Turkish and 2 MiB payloads.");
  }
}
