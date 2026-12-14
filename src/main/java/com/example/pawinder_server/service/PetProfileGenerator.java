
package com.example.pawinder_server.service;

import com.example.pawinder_server.entity_classes.Pet;
import com.example.pawinder_server.entity_classes.Sex;
import com.example.pawinder_server.repository_interfaces.SexRepository;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Random;

@Component
public class PetProfileGenerator {

    private static final List<String> DOG_MALE_NAMES = List.of(
            "Бублик", "Ричи", "Тоша", "Лаки", "Грей", "Чарли",
            "Оскар", "Арчи", "Тедди", "Барни", "Макс", "Рекс",
            "Тим", "Бакс", "Марс", "Джек", "Филя", "Коди"
    );

    private static final List<String> DOG_FEMALE_NAMES = List.of(
            "Боня", "Марта", "Джесси", "Плюша", "Луна", "Молли",
            "Буся", "Ася", "Белла", "Джули", "Ника", "Соня",
            "Лола", "Рада", "Майя", "Дина", "Ева", "Тося"
    );

    private static final List<String> CAT_MALE_NAMES = List.of(
            "Мурчик", "Пиксель", "Кузя", "Персик", "Барсик",
            "Оливер", "Кекс", "Феликс", "Симба", "Том",
            "Лео", "Марс", "Бакс", "Тиша", "Пушок"
    );

    private static final List<String> CAT_FEMALE_NAMES = List.of(
            "Сима", "Луна", "Мила", "Тося", "Пуся",
            "Дымка", "Ася", "Ириска", "Муся", "Буся",
            "Алиса", "Мия", "Боня", "Лили", "Соня"
    );

    private static final List<String> DOG_HABITS = List.of(
            "Любит исследовать новые места",
            "С интересом играет с игрушками",
            "Радуется прогулкам и общению",
            "Любит отдыхать рядом с человеком",
            "Быстро заинтересовывается новыми занятиями",
            "Предпочитает привычный распорядок дня",
            "Любит активные игры на свежем воздухе",
            "С удовольствием изучает новые запахи"
    );

    private static final List<String> CAT_HABITS = List.of(
            "Любит наблюдать за происходящим с высоты",
            "Интересуется шуршащими игрушками",
            "Ценит уютные места для отдыха",
            "Любит исследовать новые предметы",
            "Может подолгу наблюдать за окном",
            "Предпочитает спокойные места для сна",
            "Любит играть с небольшими предметами",
            "Интересуется происходящим вокруг"
    );

    private final SexRepository sexRepository;

    public PetProfileGenerator(SexRepository sexRepository) {
        this.sexRepository = sexRepository;
    }

    /**
     * Заполняет только пустые поля.
     * Синтетические данные сохраняются между синхронизациями.
     */
    public void completeProfile(
            Pet pet,
            String typeName,
            String breed,
            String temperament
    ) {
        Random random = new Random(seed(pet.getApiPetId(), typeName));

        boolean dog = "Собака".equalsIgnoreCase(typeName);

        if (pet.getSex() == null) {
            String sexName = random.nextBoolean()
                    ? "Мальчик"
                    : "Девочка";

            Sex sex = sexRepository.findBySexName(sexName)
                    .orElseThrow(() -> new IllegalStateException(
                            "В таблице sex отсутствует значение: " + sexName
                    ));

            pet.setSex(sex);
        }

        boolean male = "Мальчик".equalsIgnoreCase(
                pet.getSex().getSexName()
        );

        if (pet.getName() == null || pet.getName().isBlank()) {
            List<String> names;

            if (dog) {
                names = male ? DOG_MALE_NAMES : DOG_FEMALE_NAMES;
            } else {
                names = male ? CAT_MALE_NAMES : CAT_FEMALE_NAMES;
            }

            pet.setName(names.get(random.nextInt(names.size())));
        }

        if (pet.getBreed() == null || pet.getBreed().isBlank()) {
            pet.setBreed(breed);
        }

        if (pet.getBirthday() == null) {
            // Возраст от 2 месяцев до 15 лет
            int maxAgeDays = 365 * 15;
            int minAgeDays = 60;

            int ageDays = minAgeDays
                    + random.nextInt(maxAgeDays - minAgeDays + 1);

            pet.setBirthday(LocalDate.now().minusDays(ageDays));
        }

        if (pet.getTemperament() == null
                || pet.getTemperament().isBlank()) {

            pet.setTemperament(hasText(temperament)
                    ? temperament.trim()
                    : "Не указан внешним источником");
        }

        if (pet.getActivityLevel() == null
                || pet.getActivityLevel().isBlank()) {

            pet.setActivityLevel(
                    resolveActivity(temperament, random)
            );
        }

        if (pet.getDescription() == null
                || pet.getDescription().isBlank()) {

            String temperamentText = hasText(temperament)
                    ? " По описанию породы, темперамент: "
                    + temperament.trim() + "."
                    : " Индивидуальные особенности характера "
                    + "условные и сгенерированы для демонстрационной анкеты.";

            pet.setDescription(
                    (dog
                            ? "Дружелюбный питомец, которому подойдут "
                            + "забота, внимание и регулярное общение."
                            : "Любознательный питомец, которому важны "
                            + "спокойная обстановка, забота и внимание.")
                            + temperamentText
            );
        }

        if (pet.getHabits() == null || pet.getHabits().isBlank()) {
            List<String> source = dog ? DOG_HABITS : CAT_HABITS;

            int first = random.nextInt(source.size());
            int second = (first + 1
                    + random.nextInt(source.size() - 1))
                    % source.size();

            pet.setHabits(
                    source.get(first) + "; " + source.get(second)
                            + ". Это примерные сгенерированные особенности, "
                            + "а не подтверждённые наблюдения за животным."
            );
        }
    }

    private static String resolveActivity(
            String temperament,
            Random random
    ) {
        String value = temperament == null
                ? ""
                : temperament.toLowerCase(Locale.ROOT);

        if (value.contains("active")
                || value.contains("energetic")
                || value.contains("игрив")
                || value.contains("энергич")
                || value.contains("актив")) {
            return "Высокая";
        }

        if (value.contains("calm")
                || value.contains("спокой")
                || value.contains("laid-back")) {
            return "Низкая";
        }

        return List.of(
                "Умеренная",
                "Высокая",
                "Низкая"
        ).get(random.nextInt(3));
    }

    private static long seed(String apiPetId, String typeName) {
        return (String.valueOf(typeName) + ":"
                + String.valueOf(apiPetId)).hashCode();
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
