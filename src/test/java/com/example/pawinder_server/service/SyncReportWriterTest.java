package com.example.pawinder_server.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Проверки поведения при отказе файлового ресурса (ПЗ №3, Р5).
 * Ожидаемое состояние записано в комментарии к каждому случаю ДО запуска.
 */
class SyncReportWriterTest {
    @Test
    void repeatedFailures_releaseTemporaryFiles_andAllowReuse() throws IOException {
        Path target = dir.resolve("last-sync-cats.txt");
        Files.writeString(target, "previous\n", StandardCharsets.UTF_8);
        for (int i = 0; i < 100; i++) {
            assertThrows(IllegalStateException.class,
                    () -> SyncReportWriter.write(target, failingAfter(1)));
            assertEquals("previous\n", Files.readString(target, StandardCharsets.UTF_8));
            assertEquals(1, filesInDir(), "после каждого отказа остался только прежний отчёт");
        }
        SyncReportWriter.write(target, List.of("recovered"));
        assertEquals("recovered\n", Files.readString(target, StandardCharsets.UTF_8));
        assertEquals(1, filesInDir());
    }

    @TempDir
    Path dir;

    /** Итерируемые строки, которые выбрасывают исключение после failAfter успешных строк. */
    private static Iterable<String> failingAfter(int failAfter) {
        return () -> new Iterator<>() {
            private int n = 0;

            @Override
            public boolean hasNext() {
                return true;
            }

            @Override
            public String next() {
                if (n++ >= failAfter) {
                    throw new IllegalStateException("моделируемая ошибка обработки");
                }
                return "строка " + n;
            }
        };
    }

    private long filesInDir() throws IOException {
        try (Stream<Path> s = Files.list(dir)) {
            return s.count();
        }
    }

    // 1. Успешный путь: итоговый файл полный, временных файлов нет.
    @Test
    void success_writesCompleteFile_noTempLeft() throws IOException {
        Path target = dir.resolve("last-sync-cats.txt");

        SyncReportWriter.write(target, List.of("type=Кошка", "saved=3"));

        assertEquals("type=Кошка\nsaved=3\n", Files.readString(target, StandardCharsets.UTF_8));
        assertEquals(1, filesInDir(), "в каталоге только итоговый файл");
    }

    // 2. Ошибка получения ресурса: каталога нет — ошибка сообщена, ничего не создано.
    @Test
    void acquisitionFailure_missingDirectory_throwsAndCreatesNothing() {
        Path target = dir.resolve("no-such-dir").resolve("last-sync-cats.txt");

        assertThrows(NoSuchFileException.class, () -> SyncReportWriter.write(target, List.of("x")));

        assertFalse(Files.exists(dir.resolve("no-such-dir")), "каталог не создаётся молча");
        assertFalse(Files.exists(target));
    }

    // 3. Ошибка во время работы: сбой посреди записи — итогового файла нет, временный удалён,
    //    ранее существовавший отчёт не повреждён.
    @Test
    void workFailure_midWrite_keepsPreviousReport_noTempLeft() throws IOException {
        Path target = dir.resolve("last-sync-cats.txt");
        Files.writeString(target, "старый отчёт\n", StandardCharsets.UTF_8);

        assertThrows(IllegalStateException.class, () -> SyncReportWriter.write(target, failingAfter(1)));

        assertEquals("старый отчёт\n", Files.readString(target, StandardCharsets.UTF_8));
        assertEquals(1, filesInDir(), "временный файл удалён");
    }

    @Test
    void workFailure_midWrite_noPreviousReport_noFinalFile() throws IOException {
        Path target = dir.resolve("last-sync-dogs.txt");

        assertThrows(IllegalStateException.class, () -> SyncReportWriter.write(target, failingAfter(1)));

        assertFalse(Files.exists(target), "частичный результат не опубликован");
        assertEquals(0, filesInDir());
    }

    // 4. Ранний выход: сбой сразу после получения ресурса, до первой записанной строки.
    @Test
    void earlyExit_failureBeforeFirstLine_noFileLeft() throws IOException {
        Path target = dir.resolve("last-sync-cats.txt");

        assertThrows(IllegalStateException.class, () -> SyncReportWriter.write(target, failingAfter(0)));

        assertEquals(0, filesInDir());
    }

    // Дополнительно: сбой на последнем шаге (место итогового файла занято каталогом).
    @Test
    void commitFailure_targetIsDirectory_tempDeleted() throws IOException {
        Path target = dir.resolve("last-sync-cats.txt");
        Files.createDirectory(target);
        Files.writeString(target.resolve("keep.txt"), "x");

        assertThrows(IOException.class, () -> SyncReportWriter.write(target, List.of("a")));

        assertTrue(Files.isDirectory(target));
        assertEquals(1, filesInDir(), "остался только каталог, временного файла нет");
    }
}
