package com.example.pawinder_server.service;

import com.example.pawinder_server.entity_classes.Pet;
import com.example.pawinder_server.entity_classes.PetType;
import com.example.pawinder_server.repository_interfaces.PetRepository;
import com.example.pawinder_server.repository_interfaces.PetTypeRepository;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** ПЗ №3 (Р5): файл отчёта о синхронизации на уровне PetSyncService. */
@ExtendWith(MockitoExtension.class)
class PetSyncServiceReportTest {

    private static final String TWO_ITEMS =
            "[{\"id\":\"dup\",\"url\":\"http://img/a.jpg\"},{\"id\":\"new\",\"url\":\"http://img/b.jpg\"}]";

    @Mock private RestTemplate restTemplate;
    @Mock private PetRepository petRepository;
    @Mock private PetTypeRepository petTypeRepository;
    @Mock private PetProfileGenerator profileGenerator;
    @InjectMocks private PetSyncService service;

    @TempDir Path dir;

    private final JsonMapper mapper = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    @BeforeEach
    void setUp() throws Exception {
        ReflectionTestUtils.setField(service, "catApiKey", "test-cat-key");
        ReflectionTestUtils.setField(service, "restTemplate", restTemplate);
        PetType catType = mock(PetType.class);
        lenient().when(petTypeRepository.findByTypeName("Кошка")).thenReturn(Optional.of(catType));

        CatDogApiItem[] items = mapper.readValue(TWO_ITEMS, CatDogApiItem[].class);
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(HttpEntity.class),
                eq(CatDogApiItem[].class))).thenReturn(ResponseEntity.ok(items));
        Pet existing = new Pet();
        existing.setId(10);
        when(petRepository.findByApiPetIdAndType_Id(eq("dup"), any())).thenReturn(Optional.of(existing));
    }

    private long filesIn(Path directory) throws IOException {
        try (Stream<Path> s = Files.list(directory)) {
            return s.count();
        }
    }

    // Ожидание: после успешной синхронизации в каталоге один файл с верными счётчиками, временных файлов нет.
    @Test
    void successfulSync_writesReportWithCounters() throws IOException {
        ReflectionTestUtils.setField(service, "reportDir", dir.toString());

        service.syncCats(2);

        String report = Files.readString(dir.resolve("last-sync-cats.txt"), StandardCharsets.UTF_8);
        assertTrue(report.contains("type=Кошка"));
        assertTrue(report.contains("received=2"));
        assertTrue(report.contains("saved=1"));
        assertTrue(report.contains("updatedExisting=1"));
        assertTrue(report.contains("skipped=0"));
        assertEquals(1, filesIn(dir));
    }

    // Ожидание: ошибка посреди синхронизации (сбой сохранения) — исключение не подавлено, отчёта об успехе нет.
    @Test
    void failureDuringSync_publishesNoReport() throws IOException {
        ReflectionTestUtils.setField(service, "reportDir", dir.toString());
        doThrow(new RuntimeException("БД недоступна")).when(petRepository).save(any(Pet.class));

        assertThrows(RuntimeException.class, () -> service.syncCats(2));

        assertEquals(0, filesIn(dir));
    }

    // Ожидание: каталога отчёта нет — синхронизация всё равно выполнена (данные сохранены), каталог не создан.
    @Test
    void missingReportDirectory_doesNotBreakSync() {
        Path missing = dir.resolve("no-such-dir");
        ReflectionTestUtils.setField(service, "reportDir", missing.toString());

        assertDoesNotThrow(() -> service.syncCats(2));

        verify(petRepository).save(any(Pet.class));
        assertFalse(Files.exists(missing));
    }
}
