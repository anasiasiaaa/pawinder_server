-- Демонстрационные города и приюты Pawinder.
-- Все названия и адреса ниже являются тестовыми, не реальными организациями.
-- Скрипт идемпотентен: повторный запуск не создаёт дубликаты и не меняет уже назначенные приюты.
SET NAMES utf8mb4;
START TRANSACTION;

INSERT INTO country (`country`)
SELECT 'Россия'
WHERE NOT EXISTS (SELECT 1 FROM country WHERE `country` = 'Россия');

INSERT INTO city (`city`, `id_country`)
SELECT seed.city_name, c.id_country
FROM (
  SELECT 'Москва' city_name UNION ALL SELECT 'Санкт-Петербург' UNION ALL
  SELECT 'Казань' UNION ALL SELECT 'Нижний Новгород' UNION ALL
  SELECT 'Екатеринбург' UNION ALL SELECT 'Новосибирск' UNION ALL
  SELECT 'Самара' UNION ALL SELECT 'Ростов-на-Дону' UNION ALL
  SELECT 'Краснодар' UNION ALL SELECT 'Воронеж'
) seed
JOIN country c ON c.`country` = 'Россия'
WHERE NOT EXISTS (SELECT 1 FROM city old WHERE old.`city` = seed.city_name AND old.id_country = c.id_country);

INSERT INTO shelter (`name_shelter`, `city`, `address`, `phone`)
SELECT seed.shelter_name, ci.id_city, seed.address, '+7-000-000-00-00'
FROM (
  SELECT 'Демо-приют Лапки Москвы' shelter_name, 'Москва' city_name, 'Тестовый адрес, ул. Примерная, 1' address UNION ALL
  SELECT 'Демо-приют Добрый хвост', 'Москва', 'Тестовый адрес, ул. Учебная, 12' UNION ALL
  SELECT 'Демо-приют Северный друг', 'Санкт-Петербург', 'Тестовый адрес, пр. Макетный, 5' UNION ALL
  SELECT 'Демо-приют Невские лапы', 'Санкт-Петербург', 'Тестовый адрес, ул. Тестовая, 8' UNION ALL
  SELECT 'Демо-приют Казанский кот', 'Казань', 'Тестовый адрес, ул. Демонстрационная, 3' UNION ALL
  SELECT 'Демо-приют Верный друг', 'Казань', 'Тестовый адрес, ул. Учебная, 14' UNION ALL
  SELECT 'Демо-приют Волга-дом', 'Нижний Новгород', 'Тестовый адрес, ул. Макетная, 2' UNION ALL
  SELECT 'Демо-приют Нижегородский хвост', 'Нижний Новгород', 'Тестовый адрес, пер. Примерный, 6' UNION ALL
  SELECT 'Демо-приют Уральские лапы', 'Екатеринбург', 'Тестовый адрес, ул. Тестовая, 10' UNION ALL
  SELECT 'Демо-приют Урал-друг', 'Екатеринбург', 'Тестовый адрес, ул. Учебная, 15' UNION ALL
  SELECT 'Демо-приют Сибирский хвост', 'Новосибирск', 'Тестовый адрес, ул. Макетная, 4' UNION ALL
  SELECT 'Демо-приют Снежный нос', 'Новосибирск', 'Тестовый адрес, ул. Примерная, 19' UNION ALL
  SELECT 'Демо-приют Самарские лапы', 'Самара', 'Тестовый адрес, ул. Демонстрационная, 7' UNION ALL
  SELECT 'Демо-приют Дом у Волги', 'Самара', 'Тестовый адрес, пер. Учебный, 9' UNION ALL
  SELECT 'Демо-приют Донской друг', 'Ростов-на-Дону', 'Тестовый адрес, ул. Тестовая, 11' UNION ALL
  SELECT 'Демо-приют Тёплый нос', 'Ростов-на-Дону', 'Тестовый адрес, ул. Макетная, 16' UNION ALL
  SELECT 'Демо-приют Кубанские лапы', 'Краснодар', 'Тестовый адрес, ул. Примерная, 13' UNION ALL
  SELECT 'Демо-приют Южный хвост', 'Краснодар', 'Тестовый адрес, ул. Учебная, 18' UNION ALL
  SELECT 'Демо-приют Воронежский друг', 'Воронеж', 'Тестовый адрес, пер. Демонстрационный, 20' UNION ALL
  SELECT 'Демо-приют Чернозёмный нос', 'Воронеж', 'Тестовый адрес, ул. Тестовая, 21'
) seed
JOIN city ci ON ci.`city` = seed.city_name
JOIN country co ON co.id_country = ci.id_country AND co.`country` = 'Россия'
WHERE NOT EXISTS (SELECT 1 FROM shelter old WHERE old.name_shelter = seed.shelter_name);

-- Однократно назначаем существующим животным приюты по стабильному ID.
-- Повторный запуск не трогает уже заполненные id_shelter.
UPDATE pet p
SET p.id_shelter = (
  SELECT chosen.id_shelter FROM (
    SELECT s.id_shelter,
           ROW_NUMBER() OVER (ORDER BY s.id_shelter) - 1 AS rn
    FROM shelter s
    WHERE s.name_shelter LIKE 'Демо-приют %'
  ) chosen
  WHERE chosen.rn = MOD(p.id_pet, (SELECT COUNT(*) FROM shelter WHERE name_shelter LIKE 'Демо-приют %'))
)
WHERE p.id_shelter IS NULL
  AND EXISTS (SELECT 1 FROM shelter WHERE name_shelter LIKE 'Демо-приют %');

COMMIT;
