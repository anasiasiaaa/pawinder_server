package com.example.pawinder_server.service;

import com.example.pawinder_server.entity_classes.Pet;
import com.example.pawinder_server.entity_classes.Sex;
import com.example.pawinder_server.repository_interfaces.SexRepository;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PetProfileGeneratorTest {

    @Test
    void generatesCompleteAndRepeatableDemoProfile() {
        SexRepository sexRepository = mock(SexRepository.class);
        Sex boy = new Sex();
        boy.setId(1);
        boy.setSexName("Мальчик");
        Sex girl = new Sex();
        girl.setId(2);
        girl.setSexName("Девочка");
        when(sexRepository.findBySexName("Мальчик")).thenReturn(Optional.of(boy));
        when(sexRepository.findBySexName("Девочка")).thenReturn(Optional.of(girl));

        PetProfileGenerator generator = new PetProfileGenerator(sexRepository);
        Pet first = new Pet();
        first.setApiPetId("same-image-id");
        Pet second = new Pet();
        second.setApiPetId("same-image-id");

        generator.completeProfile(first, "Собака", "Корги", "Active, Friendly");
        generator.completeProfile(second, "Собака", "Корги", "Active, Friendly");

        assertNotNull(first.getName());
        assertNotNull(first.getSex());
        assertNotNull(first.getBirthday());
        assertNotNull(first.getDescription());
        assertNotNull(first.getHabits());
        assertNotNull(first.getActivityLevel());
        assertEquals("Корги", first.getBreed());
        assertEquals(first.getName(), second.getName());
        assertEquals(first.getSex().getSexName(), second.getSex().getSexName());
        assertEquals(first.getBirthday(), second.getBirthday());
        assertEquals(first.getHabits(), second.getHabits());
    }
}
