package com.example.pawinder_server.service;

import com.example.pawinder_server.entity_classes.Pet;
import com.example.pawinder_server.entity_classes.PetType;
import com.example.pawinder_server.entity_classes.Shelter;
import com.example.pawinder_server.repository_interfaces.PetRepository;
import com.example.pawinder_server.repository_interfaces.PetTypeRepository;
import com.example.pawinder_server.repository_interfaces.ShelterRepository;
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
    @Autowired
    private ShelterRepository shelterRepository;
    @Autowired
    private PetProfileGenerator profileGenerator;

    public void syncCats(int count) {
        syncGeneric("https://api.thecatapi.com/v1/images/search?limit=" + count + "&has_breeds=1",
                catApiKey, "Кошка", "cats");
    }

    public void syncDogs(int count) {
        syncGeneric("https://api.thedogapi.com/v1/images/search?limit=" + count + "&has_breeds=1",
                dogApiKey, "Собака", "dogs");
    }

    /** Заполняет анкетные поля у всех уже сохранённых питомцев после миграции БД. */
    public int generateProfilesForExistingPets() {
        List<Pet> pets = petRepository.findAll();
        int updated = 0;
        for (Pet pet : pets) {
            if (pet.getShelter() == null) {
                assignDemoShelter(pet, pet.getApiPetId());
            }
            String typeName = pet.getType() == null ? "Собака" : pet.getType().getTypeName();
            String breed = pet.getBreed();
            if (breed == null || breed.isBlank()) {
                breed = cardLogic.resolveName(null, typeName);
                pet.setBreed(breed);
            }
            profileGenerator.completeProfile(pet, typeName, breed, pet.getTemperament());
            petRepository.save(pet);
            updated++;
        }
        return updated;
    }


    /** Назначает стабильный демонстрационный приют: одно животное не меняет приют
     * при повторной синхронизации. Если справочник ещё не заполнен — оставляет поле пустым. */
    private void assignDemoShelter(Pet pet, String stableKey) {
        List<Shelter> shelters = shelterRepository.findAllByOrderByIdAsc();
        assignDemoShelter(pet, stableKey, shelters);
    }

    private void assignDemoShelter(Pet pet, String stableKey, List<Shelter> shelters) {
        if (shelters.isEmpty()) {
            return;
        }
        int index = Math.floorMod(String.valueOf(stableKey).hashCode(), shelters.size());
        pet.setShelter(shelters.get(index));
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
        if (items == null) {
            items = new CatDogApiItem[0];
        }
        int saved = 0;
        int updated = 0;
        int skipped = 0;
        // Снимок справочника принадлежит одной синхронизации, между запросами не кэшируется.
        List<Shelter> syncShelters = null;
        for (CatDogApiItem item : items) {
            if (item == null || item.getId() == null || item.getId().isBlank()) {
                skipped++;
                continue;
            }

            Pet pet = petRepository.findByApiPetIdAndType_Id(item.getId(), type.getId())
                    .orElseGet(Pet::new);
            boolean isNew = pet.getId() == null;
            pet.setApiPetId(item.getId());
            pet.setType(type);
            if (pet.getShelter() == null) {
                if (syncShelters == null) {
                    syncShelters = shelterRepository.findAllByOrderByIdAsc();
                }
                assignDemoShelter(pet, item.getId(), syncShelters);
            }
            if (pet.getPhotoUrl() == null || pet.getPhotoUrl().isBlank()) {
                pet.setPhotoUrl(item.getUrl());
            }

            String breed = cardLogic.resolveName(item.getBreeds(), typeName);
            String temperament = cardLogic.resolveDescription(item.getBreeds());
            pet.setBreed(breed);
            profileGenerator.completeProfile(pet, typeName, breed, temperament);
            petRepository.save(pet);

            if (isNew) {
                saved++;
            } else {
                updated++;
            }
        }
        writeReport(reportKey, typeName, items.length, saved, updated, skipped);
        log.info("Синхронизация {}: получено={}, добавлено={}, дополнено существующих={}, пропущено={}",
                typeName, items.length, saved, updated, skipped);
    }

    /**
     * Файл отчёта о синхронизации. Пишется только после нормального завершения цикла, поэтому
     * при ошибке посреди синхронизации отчёт об успехе не публикуется. Сбой записи отчёта не отменяет
     * уже выполненную синхронизацию (данные в БД — основной результат): он фиксируется в журнале.
     */
    private void writeReport(String reportKey, String typeName, int received, int saved, int updated, int skipped) {
        if (reportDir == null || reportDir.isBlank()) {
            return;
        }
        try {
            SyncReportWriter.write(Path.of(reportDir, "last-sync-" + reportKey + ".txt"), List.of(
                    "type=" + typeName,
                    "finishedAt=" + Instant.now(),
                    "received=" + received,
                    "saved=" + saved,
                    "updatedExisting=" + updated,
                    "skipped=" + skipped));
        } catch (IOException | RuntimeException e) {
            log.warn("Отчёт о синхронизации ({}) не записан: {}", reportKey, e.toString());
        }
    }
}
