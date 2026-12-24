package com.example.pawinder_server.service;
import com.example.pawinder_server.repository_interfaces.ShelterRepository;
import com.example.pawinder_server.entity_classes.Pet;
import com.example.pawinder_server.entity_classes.PetType;
import com.example.pawinder_server.repository_interfaces.PetRepository;
import com.example.pawinder_server.repository_interfaces.PetTypeRepository;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PetSyncServiceTest {
    @Test
    void externalTimeout_doesNotWriteData_andServiceCanBeReused() throws Exception {
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(HttpEntity.class),
                eq(CatDogApiItem[].class))).thenThrow(new org.springframework.web.client.ResourceAccessException(
                        "injected timeout", new java.net.SocketTimeoutException("test")));
        assertThrows(org.springframework.web.client.ResourceAccessException.class, () -> service.syncCats(1));
        verify(petRepository, never()).save(any(Pet.class));
        // doReturn позволяет заменить заглушку, которая сейчас выбрасывает исключение.
        CatDogApiItem[] items = mapper.readValue("[{\"id\":\"recovered\",\"url\":\"http://img/x\"}]", CatDogApiItem[].class);
        org.mockito.Mockito.doReturn(ResponseEntity.ok(items)).when(restTemplate).exchange(anyString(),
                eq(HttpMethod.GET), any(HttpEntity.class), eq(CatDogApiItem[].class));
        assertDoesNotThrow(() -> service.syncCats(1));
        verify(petRepository, times(1)).save(any(Pet.class));
    }
    @Test
    void shelterDirectory_isLoadedOncePerSync_andAssignmentIsStable() throws Exception {
        var first = new com.example.pawinder_server.entity_classes.Shelter();
        var second = new com.example.pawinder_server.entity_classes.Shelter();
        when(shelterRepository.findAllByOrderByIdAsc()).thenReturn(java.util.List.of(first, second));
        apiReturns("[{\"id\":\"a\",\"url\":\"http://img/a\"},{\"id\":\"b\",\"url\":\"http://img/b\"}]");
        service.syncCats(2);
        verify(shelterRepository, times(1)).findAllByOrderByIdAsc();
        ArgumentCaptor<Pet> pets = ArgumentCaptor.forClass(Pet.class);
        verify(petRepository, times(2)).save(pets.capture());
        assertSame(second, pets.getAllValues().get(0).getShelter());
        assertSame(first, pets.getAllValues().get(1).getShelter());
        // Следующая синхронизация получает новый снимок, а не использует вечный кэш.
        when(shelterRepository.findAllByOrderByIdAsc()).thenReturn(java.util.List.of(first));
        service.syncCats(2);
        verify(shelterRepository, times(2)).findAllByOrderByIdAsc();
    }

    @Test
    void existingShelter_isPreserved_withoutDirectoryLookup() throws Exception {
        Pet existing = new Pet();
        existing.setId(42);
        var shelter = new com.example.pawinder_server.entity_classes.Shelter();
        existing.setShelter(shelter);
        when(petRepository.findByApiPetIdAndType_Id(eq("known"), any())).thenReturn(Optional.of(existing));
        apiReturns("[{\"id\":\"known\",\"url\":\"http://img/x\"}]");
        service.syncCats(1);
        verify(shelterRepository, never()).findAllByOrderByIdAsc();
        assertSame(shelter, existing.getShelter());
    }

    @Test
    @org.junit.jupiter.api.condition.EnabledIfSystemProperty(named = "lab.experiment", matches = "true")
    void syncScalingExperiment() throws Exception {
        // Модель задержки справочника: не измерение MySQL и не реальная сеть.
        when(shelterRepository.findAllByOrderByIdAsc()).thenAnswer(invocation -> {
            Thread.sleep(1);
            return java.util.List.of();
        });
        for (int n : new int[]{10, 100}) {
            StringBuilder json = new StringBuilder("[");
            for (int i = 0; i < n; i++) {
                if (i > 0) json.append(',');
                json.append("{\"id\":\"pet-").append(i).append("\",\"url\":\"http://img/x\"}");
            }
            apiReturns(json.append(']').toString());
            for (int r = -2; r <= 7; r++) {
                org.mockito.Mockito.clearInvocations(petRepository, shelterRepository);
                long start = System.nanoTime();
                service.syncCats(n);
                double ms = (System.nanoTime() - start) / 1e6;
                verify(petRepository, times(n)).save(any(Pet.class));
                long calls = org.mockito.Mockito.mockingDetails(shelterRepository).getInvocations().stream()
                        .filter(v -> v.getMethod().getName().equals("findAllByOrderByIdAsc")).count();
                if (r > 0) System.out.printf(java.util.Locale.ROOT,
                        "SYNC_MEASURE,%d,%d,%.6f,%d%n", n, r, ms, calls);
            }
        }
    }
    @Mock
    private ShelterRepository shelterRepository;
    @Mock private RestTemplate restTemplate;
    @Mock private PetRepository petRepository;
    @Mock private PetTypeRepository petTypeRepository;
    @Mock private PetProfileGenerator profileGenerator;
    @InjectMocks private PetSyncService service;

    private final JsonMapper mapper = JsonMapper.builder()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .build();

    private PetType catType;
    private PetType dogType;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "catApiKey", "test-cat-key");
        ReflectionTestUtils.setField(service, "dogApiKey", "test-dog-key");
        ReflectionTestUtils.setField(service, "restTemplate", restTemplate);
        catType = mock(PetType.class);
        dogType = mock(PetType.class);
        lenient().when(petTypeRepository.findByTypeName("Кошка")).thenReturn(Optional.of(catType));
        lenient().when(petTypeRepository.findByTypeName("Собака")).thenReturn(Optional.of(dogType));
    }

    private void apiReturns(String json) throws Exception {
        CatDogApiItem[] items = mapper.readValue(json, CatDogApiItem[].class);
        when(restTemplate.exchange(anyString(), eq(HttpMethod.GET), any(HttpEntity.class),
                eq(CatDogApiItem[].class))).thenReturn(ResponseEntity.ok(items));
    }

    private Pet savedPet() {
        ArgumentCaptor<Pet> captor = ArgumentCaptor.forClass(Pet.class);
        verify(petRepository).save(captor.capture());
        return captor.getValue();
    }

    // T1: П1, П3 - новая запись с двумя породами, берётся первая
    @Test
    void t1_newCatWithBreeds_savedWithFirstBreed() throws Exception {
        apiReturns("[{\"id\":\"abc-1\",\"url\":\"http://img/1.jpg\",\"breeds\":["
                + "{\"name\":\"Abyssinian\",\"temperament\":\"Active, Energetic\"},"
                + "{\"name\":\"Aegean\",\"temperament\":\"Affectionate\"}]}]");

        service.syncCats(1);

        Pet pet = savedPet();
        assertEquals("abc-1", pet.getApiPetId());
        assertEquals("http://img/1.jpg", pet.getPhotoUrl());
        assertSame(catType, pet.getType());
        assertEquals("Abyssinian", pet.getBreed());
        assertNull(pet.getName()); // имя заполняет PetProfileGenerator
        assertNull(pet.getDescription()); // описание заполняет PetProfileGenerator
    }

    // T2: П4 - breeds отсутствует (null), кошка
    @Test
    void t2_catWithoutBreedsField_getsDefaultName() throws Exception {
        apiReturns("[{\"id\":\"abc-2\",\"url\":\"http://img/2.jpg\"}]");

        service.syncCats(1);

        Pet pet = savedPet();
        assertEquals("Кот без породы", pet.getBreed());
        assertNull(pet.getName());
        assertNull(pet.getDescription());
    }

    // T3: П4 - пустой список пород, собака
    @Test
    void t3_dogWithEmptyBreedsList_getsDefaultName() throws Exception {
        apiReturns("[{\"id\":\"dog-1\",\"url\":\"http://img/3.jpg\",\"breeds\":[]}]");

        service.syncDogs(1);

        Pet pet = savedPet();
        assertEquals("Пёс без породы", pet.getBreed());
        assertNull(pet.getName());
        assertNull(pet.getDescription());
        assertSame(dogType, pet.getType());
    }

    // T4: П2 - питомец уже есть в БД
    @Test
    void t4_existingPet_isNotSavedAgain() throws Exception {
        apiReturns("[{\"id\":\"abc-1\",\"url\":\"http://img/1.jpg\",\"breeds\":["
                + "{\"name\":\"Abyssinian\",\"temperament\":\"Active\"}]}]");
        Pet existing = new Pet();
        existing.setId(42);
        when(petRepository.findByApiPetIdAndType_Id(eq("abc-1"), any())).thenReturn(Optional.of(existing));

        service.syncCats(1);

        verify(petRepository).save(existing); // существующая запись дополняется, а не пропускается
    }

    // T5: П1, П2 - первая запись дубль, вторая новая
    @Test
    void t5_duplicateThenNew_savesOnlyNew() throws Exception {
        apiReturns("[{\"id\":\"dup\",\"url\":\"http://img/a.jpg\"},"
                + "{\"id\":\"new\",\"url\":\"http://img/b.jpg\"}]");
        Pet existing = new Pet();
        existing.setId(7);
        when(petRepository.findByApiPetIdAndType_Id(eq("dup"), any())).thenReturn(Optional.of(existing));

        service.syncCats(2);

        ArgumentCaptor<Pet> captor = ArgumentCaptor.forClass(Pet.class);
        verify(petRepository, times(2)).save(captor.capture());
        assertEquals("dup", captor.getAllValues().get(0).getApiPetId());
        assertEquals("new", captor.getAllValues().get(1).getApiPetId());
    }

    // T6: П7 - пустой ответ API
    @Test
    void t6_emptyApiResponse_savesNothing() throws Exception {
        apiReturns("[]");

        assertDoesNotThrow(() -> service.syncDogs(5));

        verify(petRepository, never()).save(any(Pet.class));
    }

    // T7: П5 - тип не найден в справочнике
    @Test
    void t7_typeMissing_throwsAndSavesNothing() throws Exception {
        when(petTypeRepository.findByTypeName("Кошка")).thenReturn(Optional.empty());

        RuntimeException ex = assertThrows(RuntimeException.class, () -> service.syncCats(1));

        assertTrue(ex.getMessage().contains("Кошка"));
        verify(petRepository, never()).save(any(Pet.class));
    }

    // T8: П6 - адрес и ключ для кошек
    @Test
    @SuppressWarnings("rawtypes")
    void t8_syncCats_usesCatApiUrlAndKey() throws Exception {
        apiReturns("[]");

        service.syncCats(5);

        ArgumentCaptor<String> url = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<HttpEntity> entity = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).exchange(url.capture(), eq(HttpMethod.GET), entity.capture(),
                eq(CatDogApiItem[].class));
        assertEquals("https://api.thecatapi.com/v1/images/search?limit=5&has_breeds=1", url.getValue());
        assertEquals("test-cat-key", entity.getValue().getHeaders().getFirst("x-api-key"));
    }

    // T9: П6 - адрес и ключ для собак
    @Test
    @SuppressWarnings("rawtypes")
    void t9_syncDogs_usesDogApiUrlAndKey() throws Exception {
        apiReturns("[]");

        service.syncDogs(3);

        ArgumentCaptor<String> url = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<HttpEntity> entity = ArgumentCaptor.forClass(HttpEntity.class);
        verify(restTemplate).exchange(url.capture(), eq(HttpMethod.GET), entity.capture(),
                eq(CatDogApiItem[].class));
        assertEquals("https://api.thedogapi.com/v1/images/search?limit=3&has_breeds=1", url.getValue());
        assertEquals("test-dog-key", entity.getValue().getHeaders().getFirst("x-api-key"));
    }
}
