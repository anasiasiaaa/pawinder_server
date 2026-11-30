import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/**
 * Контракт обмена: кадр = 4 байта длины тела (порядок «старший байт первым») + тело в UTF-8.
 * Длина считается в БАЙТАХ, а не в символах (кириллица занимает 2 байта на символ).
 * Предельный размер тела — 1024 байта; кадр большего размера отвергается ДО выделения памяти.
 */
final class Frames {

    static final int HEADER_SIZE = 4;
    static final int MAX_BODY = 1024;

    /** Обрыв потока внутри кадра (в заголовке или в теле) — это ошибка, а не штатный EOF. */
    static final class TruncatedFrameException extends IOException {
        TruncatedFrameException(String message) { super(message); }
    }

    /** Длина в заголовке отрицательна или больше предела. */
    static final class FrameFormatException extends IOException {
        FrameFormatException(String message) { super(message); }
    }

    private Frames() { }

    static void write(OutputStream out, byte[] body) throws IOException {
        if (body.length > MAX_BODY) {
            throw new IllegalArgumentException("тело больше предела " + MAX_BODY + " байт");
        }
        out.write(header(body.length));
        out.write(body);
        out.flush();
    }

    static byte[] header(int length) {
        return new byte[] {
                (byte) (length >>> 24), (byte) (length >>> 16), (byte) (length >>> 8), (byte) length
        };
    }

    /**
     * Читает один кадр.
     *
     * @param reads если не null, reads[0] увеличивается на число вызовов read(), понадобившихся для кадра
     * @return тело кадра; null — штатный конец потока МЕЖДУ кадрами (0 байт заголовка и EOF)
     */
    static byte[] read(InputStream in, int[] reads) throws IOException {
        byte[] header = new byte[HEADER_SIZE];
        int got = fill(in, header, HEADER_SIZE, reads);
        if (got == 0) {
            return null;                                   // EOF между кадрами
        }
        if (got < HEADER_SIZE) {
            throw new TruncatedFrameException("обрыв внутри заголовка: получено " + got + " из " + HEADER_SIZE + " байт");
        }
        int length = ((header[0] & 0xFF) << 24) | ((header[1] & 0xFF) << 16)
                | ((header[2] & 0xFF) << 8) | (header[3] & 0xFF);
        if (length < 0 || length > MAX_BODY) {
            // память под тело не выделяется
            throw new FrameFormatException("недопустимая длина кадра: " + length + " (предел " + MAX_BODY + ")");
        }
        byte[] body = new byte[length];
        got = fill(in, body, length, reads);
        if (got < length) {
            throw new TruncatedFrameException("обрыв внутри тела: получено " + got + " из " + length + " байт");
        }
        return body;
    }

    /**
     * Накапливает ровно n байт, пока они не пришли или не наступил EOF.
     * Одно read() не обязано вернуть всё, поэтому чтение идёт в цикле.
     *
     * @return сколько байт накоплено (меньше n — значит, поток закончился раньше)
     */
    private static int fill(InputStream in, byte[] buf, int n, int[] reads) throws IOException {
        int total = 0;
        while (total < n) {
            int r = in.read(buf, total, n - total);
            if (r < 0) {
                break;                                      // EOF
            }
            total += r;
            if (reads != null) {
                reads[0]++;
            }
        }
        return total;
    }
}
