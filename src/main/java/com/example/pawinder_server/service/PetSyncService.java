package com.example.pawinder_server.service;

import com.example.pawinder_server.entity_classes.Pet;
import com.example.pawinder_server.entity_classes.PetType;
import com.example.pawinder_server.repository_interfaces.PetRepository;
import com.example.pawinder_server.repository_interfaces.PetTypeRepository;
import com.example.pawinder_server.service.cardlogic.PetCardLogicContract;
import com.example.pawinder_server.service.cardlogic.PetCardLogicProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

@Service
public class PetSyncService {

    private static final Logger log = LoggerFactory.getLogger(PetSyncService.class);

    /** Каталог отчёта о последней синхронизации. Пусто (по умолчанию) — отчёт выключен. */
    @Value("${pawinder.report.dir:}")
    private String reportDir;

    @Value("${catapi.key}")
    private String catApiKey;

    @Value("${dogapi.key}")
    private String dogApiKey;

    private final RestTemplate restTemplate = new RestTemplate();

    private PetCardLogicContract cardLogic = PetCardLogicProvider.get();

    @Autowired
    private PetRepository petRepository;
    @Autowired
    private PetTypeRepository petTypeRepository;

    public void syncCats(int count) {
        syncGeneric("https://api.thecatapi.com/v1/images/search?limit=" + count + "&has_breeds=1",
                catApiKey, "Кошка", "cats");
    }

    public void syncDogs(int count) {
        syncGeneric("https://api.thedogapi.com/v1/images/search?limit=" + count + "&has_breeds=1",
                dogApiKey, "Собака", "dogs");
    }

    private void syncGeneric(String url, String apiKey, String typeName, String reportKey) {
        HttpHeaders headers = new HttpHeaders();
        headers.set("x-api-key", apiKey);
        HttpEntity<Void> entity = new HttpEntity<>(headers);

        ResponseEntity<CatDogApiItem[]> response = restTemplate.exchange(
                url, HttpMethod.GET, entity, CatDogApiItem[].class);

        PetType type = petTypeRepository.findByTypeName(typeName)
                .orElseThrow(() -> new RuntimeException("Тип '" + typeName + "' не найден в справочнике type"));

        CatDogApiItem[] items = response.getBody();
        int saved = 0;
        int skipped = 0;
        for (CatDogApiItem item : items) {
            if (petRepository.existsByApiPetIdAndType_Id(item.getId(), type.getId())) {
                skipped++;
                continue;
            }
            Pet pet = new Pet();
            pet.setApiPetId(item.getId());
            pet.setType(type);
            pet.setPhotoUrl(item.getUrl());
            pet.setName(cardLogic.resolveName(item.getBreeds(), typeName));
            pet.setDescription(cardLogic.resolveDescription(item.getBreeds()));
            petRepository.save(pet);
            saved++;
        }
        writeReport(reportKey, typeName, items.length, saved, skipped);
    }

    /**
     * Файл отчёта о синхронизации. Пишется только после нормального завершения цикла, поэтому
     * при ошибке посреди синхронизации отчёт об успехе не публикуется. Сбой записи отчёта не отменяет
     * уже выполненную синхронизацию (данные в БД — основной результат): он фиксируется в журнале.
     */
    private void writeReport(String reportKey, String typeName, int received, int saved, int skipped) {
        if (reportDir == null || reportDir.isBlank()) {
            return;
        }
        try {
            SyncReportWriter.write(Path.of(reportDir, "last-sync-" + reportKey + ".txt"), List.of(
                    "type=" + typeName,
                    "finishedAt=" + Instant.now(),
                    "received=" + received,
                    "saved=" + saved,
                    "skippedDuplicates=" + skipped));
        } catch (IOException | RuntimeException e) {
            log.warn("Отчёт о синхронизации ({}) не записан: {}", reportKey, e.toString());
        }
    }
}
