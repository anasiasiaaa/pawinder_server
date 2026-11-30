package com.example.pawinder_server.service;

import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Запись файла отчёта о синхронизации без «частичного результата».
 *
 * <p>Ресурсы и владение: временный файл и его поток создаёт и освобождает только этот метод.
 * Итоговый файл либо остаётся прежним, либо заменяется полным отчётом: данные пишутся во временный
 * файл в том же каталоге и перемещаются на место итогового только после успешной записи.
 * Временный файл удаляется на любом пути ошибки; ошибка удаления не затирает исходную ошибку,
 * а добавляется к ней как suppressed.
 */
public final class SyncReportWriter {

    private SyncReportWriter() {
    }

    /**
     * @param target итоговый файл; каталог должен существовать (метод его не создаёт)
     * @param lines  строки отчёта; итератор может выбросить исключение посреди записи
     * @throws IOException ошибка получения ресурса, записи или перемещения; итоговый файл при этом не изменён
     */
    public static void write(Path target, Iterable<String> lines) throws IOException {
        Path dir = target.toAbsolutePath().getParent();
        // Получение ресурса: ошибка (нет каталога, нет прав) — файл не создан, чистить нечего.
        Path tmp = Files.createTempFile(dir, target.getFileName().toString(), ".tmp");
        try {
            try (FileOutputStream out = new FileOutputStream(tmp.toFile());
                 Writer writer = new OutputStreamWriter(out, StandardCharsets.UTF_8)) {
                for (String line : lines) {
                    writer.write(line);
                    writer.write('\n');
                }
                writer.flush();
                out.getFD().sync();      // закрытие потока не гарантирует сохранность данных на носителе
            }                            // поток закрыт здесь, в том числе при исключении выше
            move(tmp, target);
        } catch (Throwable failure) {
            try {
                Files.deleteIfExists(tmp);
            } catch (IOException cleanup) {
                failure.addSuppressed(cleanup);   // исходная ошибка не теряется
            }
            throw failure;
        }
    }

    private static void move(Path tmp, Path target) throws IOException {
        try {
            Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
