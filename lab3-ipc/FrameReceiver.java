import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.LocalTime;

/**
 * Принимающая сторона. Слушает ТОЛЬКО loopback (127.0.0.1), принимает одно соединение,
 * читает кадры до штатного EOF или ошибки.
 *
 * Параметры: --port N (5050), --close-after N (закрыть сокет после N кадров),
 *            --linger-ms N (после EOF подождать N мс, прежде чем закрыть свой конец).
 * Коды выхода: 0 — штатный EOF между кадрами; 2 — ошибка протокола (обрыв кадра, недопустимая длина);
 *              3 — ошибка ввода-вывода; 5 — приёмник сам закрылся по --close-after.
 */
public final class FrameReceiver {

    public static void main(String[] args) throws Exception {
        int port = 5050;
        int closeAfter = -1;
        long lingerMs = 0;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--port" -> port = Integer.parseInt(args[++i]);
                case "--close-after" -> closeAfter = Integer.parseInt(args[++i]);
                case "--linger-ms" -> lingerMs = Long.parseLong(args[++i]);
                default -> throw new IllegalArgumentException("неизвестный параметр: " + args[i]);
            }
        }
        System.exit(run(port, closeAfter, lingerMs));
    }

    static int run(int port, int closeAfter, long lingerMs) throws InterruptedException {
        log("приёмник, PID=" + ProcessHandle.current().pid());
        try (Socket socket = accept(port)) {
            log("соединение: " + socket.getRemoteSocketAddress() + " -> " + socket.getLocalSocketAddress());
            InputStream in = socket.getInputStream();
            int frames = 0;
            while (true) {
                int[] reads = {0};
                byte[] body = Frames.read(in, reads);
                if (body == null) {
                    log("EOF между кадрами: штатное завершение, принято кадров: " + frames);
                    if (lingerMs > 0) {
                        log("свой конец ещё не закрыт, жду " + lingerMs + " мс");
                        Thread.sleep(lingerMs);
                    }
                    return 0;
                }
                frames++;
                log("кадр " + frames + ": " + body.length + " байт, read() вызван " + reads[0]
                        + " раз(а): " + new String(body, StandardCharsets.UTF_8));
                if (closeAfter > 0 && frames >= closeAfter) {
                    log("закрываю сокет после " + frames + " кадров (--close-after)");
                    return 5;
                }
            }
        } catch (Frames.TruncatedFrameException | Frames.FrameFormatException e) {
            log("ОШИБКА ПРОТОКОЛА: " + e.getMessage());
            return 2;
        } catch (IOException e) {
            log("ОШИБКА ВВОДА-ВЫВОДА: " + e);
            return 3;
        } finally {
            log("ресурсы закрыты");
        }
    }

    /** Слушающий сокет нужен только до accept: он закрывается сразу, обмен идёт по принятому соединению. */
    private static Socket accept(int port) throws IOException {
        try (ServerSocket server = new ServerSocket(port, 1, InetAddress.getLoopbackAddress())) {
            log("жду передатчика на 127.0.0.1:" + port);
            return server.accept();
        }
    }

    private static void log(String message) {
        System.out.println(LocalTime.now().withNano(0) + " [receiver] " + message);
    }
}
