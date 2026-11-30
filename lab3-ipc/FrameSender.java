import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;

/**
 * Передающая сторона: подключается к приёмнику на loopback и передаёт кадры.
 *
 * Режимы (по умолчанию — три штатных кадра и закрытие):
 *   --fragment      второй кадр передаётся кусками по 5 байт с паузой (приёмнику нужно несколько read());
 *   --truncate      заголовок обещает 10 байт, передано 3, затем закрытие (обрыв внутри тела);
 *   --cut-header    передано 2 байта из 4 байт заголовка, затем закрытие (обрыв внутри заголовка);
 *   --oversize      заголовок объявляет 5000 байт (больше предела);
 *   --flood         кадры раз в 200 мс, пока запись не завершится ошибкой (приёмник закрыт);
 *   --hold-ms N     после кадров НЕ закрывать соединение N мс (EOF у приёмника не наступает).
 * Параметр --port N (5050).
 * Коды выхода: 0 — успех; 4 — ошибка записи; 5 — flood завершился без ошибки записи.
 */
public final class FrameSender {

    private static final String[] CARDS = {
            "cat;abc-1;Abyssinian",
            "dog;dog-7;Beagle",
            "cat;abc-2;Кот без породы"
    };

    public static void main(String[] args) throws Exception {
        int port = 5050;
        long holdMs = 0;
        String mode = "normal";
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--port" -> port = Integer.parseInt(args[++i]);
                case "--hold-ms" -> holdMs = Long.parseLong(args[++i]);
                case "--fragment", "--truncate", "--cut-header", "--oversize", "--flood" -> mode = args[i].substring(2);
                default -> throw new IllegalArgumentException("неизвестный параметр: " + args[i]);
            }
        }
        System.exit(run(port, mode, holdMs));
    }

    static int run(int port, String mode, long holdMs) throws InterruptedException {
        log("передатчик, PID=" + ProcessHandle.current().pid() + ", режим=" + mode);
        int sent = 0;
        try (Socket socket = new Socket()) {
            socket.setTcpNoDelay(true);                      // не склеивать маленькие записи
            socket.connect(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 3000);
            log("соединение: " + socket.getLocalSocketAddress() + " -> " + socket.getRemoteSocketAddress());
            OutputStream out = socket.getOutputStream();

            switch (mode) {
                case "truncate" -> {
                    out.write(Frames.header(10));
                    out.write("abc".getBytes(StandardCharsets.UTF_8));
                    out.flush();
                    log("отправлен заголовок «10 байт» и только 3 байта тела; закрываюсь");
                    return 0;
                }
                case "cut-header" -> {
                    out.write(new byte[] {0, 0});
                    out.flush();
                    log("отправлено 2 байта из 4 байт заголовка; закрываюсь");
                    return 0;
                }
                case "oversize" -> {
                    out.write(Frames.header(5000));
                    out.flush();
                    log("отправлен заголовок с длиной 5000 (предел " + Frames.MAX_BODY + ")");
                    Thread.sleep(500);                       // дать приёмнику отреагировать до закрытия
                    return 0;
                }
                case "flood" -> {
                    for (int i = 1; i <= 100; i++) {
                        sent = i;
                        Frames.write(out, ("cat;flood-" + i + ";x").getBytes(StandardCharsets.UTF_8));
                        log("кадр " + i + " записан без ошибки");
                        Thread.sleep(200);
                    }
                    log("100 кадров записаны без ошибки: приёмник не закрылся");
                    return 5;
                }
                default -> {
                    for (int i = 0; i < CARDS.length; i++) {
                        byte[] body = CARDS[i].getBytes(StandardCharsets.UTF_8);
                        sent = i + 1;
                        if (mode.equals("fragment") && i == 1) {
                            writeInPieces(out, body);
                        } else {
                            Frames.write(out, body);
                        }
                        log("кадр " + sent + ": тело " + body.length + " байт («" + CARDS[i] + "»)");
                    }
                    if (holdMs > 0) {
                        log("соединение НЕ закрыто, жду " + holdMs + " мс");
                        Thread.sleep(holdMs);
                    }
                    return 0;
                }
            }
        } catch (IOException e) {
            log("ОШИБКА ЗАПИСИ на кадре " + sent + ": " + e);
            return 4;
        } finally {
            log("ресурсы закрыты");
        }
    }

    /** Кадр целиком собирается в памяти и уходит кусками по 5 байт с паузой 60 мс. */
    private static void writeInPieces(OutputStream out, byte[] body) throws IOException, InterruptedException {
        byte[] frame = new byte[Frames.HEADER_SIZE + body.length];
        System.arraycopy(Frames.header(body.length), 0, frame, 0, Frames.HEADER_SIZE);
        System.arraycopy(body, 0, frame, Frames.HEADER_SIZE, body.length);
        for (int off = 0; off < frame.length; off += 5) {
            out.write(frame, off, Math.min(5, frame.length - off));
            out.flush();
            Thread.sleep(60);
        }
    }

    private static void log(String message) {
        System.out.println(LocalTime.now().withNano(0) + " [sender  ] " + message);
    }
}
