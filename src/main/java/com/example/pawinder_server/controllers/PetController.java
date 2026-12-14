package com.example.pawinder_server.controllers;

import com.example.pawinder_server.entity_classes.Pet;
import com.example.pawinder_server.repository_interfaces.PetRepository;
import com.example.pawinder_server.service.PetSyncService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@RestController
@RequestMapping("/api/pets")
public class PetController {

    private static final int CAT_TYPE_ID = 1;
    private static final int DOG_TYPE_ID = 2;

    @Autowired
    private PetSyncService syncService;
    @Autowired
    private PetRepository petRepository;

    @PostMapping("/sync/cats")
    public String syncCats(@RequestParam(defaultValue = "20") int count) {
        syncService.syncCats(count);
        return "Синхронизировано";
    }

    @PostMapping("/sync/dogs")
    public String syncDogs(@RequestParam(defaultValue = "20") int count) {
        syncService.syncDogs(count);
        return "Синхронизировано";
    }

    /** Однократное заполнение новых полей у питомцев, которые уже были в БД до миграции. */
    @PostMapping("/generate-profiles")
    public String generateProfiles() {
        int count = syncService.generateProfilesForExistingPets();
        return "Анкеты заполнены: " + count;
    }

    // Единая постраничная выдача. Размер страницы по умолчанию — 30 питомцев.
    @GetMapping
    public List<Pet> getPage(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size,
            @RequestParam(required = false) String city) {
        if (page < 0 || size < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Некорректные параметры пагинации");
        }
        size = Math.min(size, 30);
        Pageable pageable = PageRequest.of(page, size, Sort.by("id"));
        if (city != null && !city.trim().isEmpty()) {
            return petRepository.findByShelter_City_NameIgnoreCase(city.trim(), pageable).getContent();
        }
        return petRepository.findAll(pageable).getContent();
    }

    /** Подробная карточка одного питомца. */
    @GetMapping("/{petId}")
    public Pet getPetById(@PathVariable Integer petId) {
        return petRepository.findById(petId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Питомец не найден"));
    }

    @GetMapping("/type/{typeId}")
    public List<Pet> getByType(@PathVariable Integer typeId) {
        return petRepository.findByType_Id(typeId);
    }
}