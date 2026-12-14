-- Тестовые питомцы для проверки краевых случаев (QA). Только для ЛОКАЛЬНОЙ базы или по согласованию с разработчиком.
-- Запускать после 01-schema.sql, 02-reference-data.sql и (желательно) 04-demo-cities-shelters-and-assignments.sql.
-- Скрипт идемпотентен: повторный запуск не создаёт дубликаты. Все записи имеют api_pet_id вида 'TEST-...'.
-- Приют 'Демо-приют Лапки Москвы' создаётся скриптом 04; если его нет, у TEST-FULL-CAT приют будет NULL.
SET NAMES utf8mb4;
START TRANSACTION;

-- Приют без контактов (нет ни адреса, ни телефона, ни города)
INSERT INTO shelter (name_shelter, city, address, phone)
SELECT 'Тест-приют без контактов', NULL, NULL, NULL FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM shelter WHERE name_shelter = 'Тест-приют без контактов');

-- 1. Полная карточка
INSERT INTO pet (api_pet_id, id_type, id_shelter, id_sex, name, breed, birthday, description, habits, temperament, activity_level, photo_url)
SELECT 'TEST-FULL-CAT', 1,
       (SELECT MIN(id_shelter) FROM shelter WHERE name_shelter = 'Демо-приют Лапки Москвы'),
       (SELECT id_sex FROM sex WHERE sex_name = 'Девочка'),
       'Тест Полная', 'Тестовая порода', '2023-05-10',
       'Полностью заполненная тестовая карточка.', 'Любит окно и коробки.', 'Спокойная', 'Низкая',
       'https://cdn2.thecatapi.com/images/MTY3ODIyMQ.jpg'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM pet WHERE api_pet_id = 'TEST-FULL-CAT' AND id_type = 1);

-- 2. Без фото
INSERT INTO pet (api_pet_id, id_type, id_shelter, id_sex, name, breed, birthday, description, habits, temperament, activity_level, photo_url)
SELECT 'TEST-NOPHOTO', 2,
       (SELECT MIN(id_shelter) FROM shelter WHERE name_shelter = 'Демо-приют Лапки Москвы'),
       (SELECT id_sex FROM sex WHERE sex_name = 'Мальчик'),
       'Тест БезФото', 'Тестовая порода', '2022-01-15',
       'Карточка без фотографии: должна показываться заглушка.', 'Гуляет.', 'Игривый', 'Высокая',
       NULL
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM pet WHERE api_pet_id = 'TEST-NOPHOTO' AND id_type = 2);

-- 3. Приют без контактов
INSERT INTO pet (api_pet_id, id_type, id_shelter, id_sex, name, breed, birthday, description, habits, temperament, activity_level, photo_url)
SELECT 'TEST-NOCONTACTS', 1,
       (SELECT MIN(id_shelter) FROM shelter WHERE name_shelter = 'Тест-приют без контактов'),
       (SELECT id_sex FROM sex WHERE sex_name = 'Мальчик'),
       'Тест БезКонтактов', 'Тестовая порода', '2021-09-01',
       'Приют не указал ни адреса, ни телефона.', 'Спит.', 'Спокойный', 'Низкая',
       'https://cdn2.thecatapi.com/images/MTY3ODIyMQ.jpg'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM pet WHERE api_pet_id = 'TEST-NOCONTACTS' AND id_type = 1);

-- 4. Совсем без приюта
INSERT INTO pet (api_pet_id, id_type, id_shelter, id_sex, name, breed, birthday, description, habits, temperament, activity_level, photo_url)
SELECT 'TEST-NOSHELTER', 2, NULL,
       (SELECT id_sex FROM sex WHERE sex_name = 'Девочка'),
       'Тест БезПриюта', NULL, NULL,
       NULL, NULL, NULL, NULL,
       'https://cdn2.thecatapi.com/images/MTY3ODIyMQ.jpg'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM pet WHERE api_pet_id = 'TEST-NOSHELTER' AND id_type = 2);

-- 5. Длинные тексты (имя ровно 45 символов)
INSERT INTO pet (api_pet_id, id_type, id_shelter, id_sex, name, breed, birthday, description, habits, temperament, activity_level, photo_url)
SELECT 'TEST-LONGTEXT', 1,
       (SELECT MIN(id_shelter) FROM shelter WHERE name_shelter = 'Демо-приют Лапки Москвы'),
       (SELECT id_sex FROM sex WHERE sex_name = 'Девочка'),
       'Тест-ДлинноеИмяПитомцаРовноСорокПятьСимволов1', 'Очень длинное название тестовой породы для проверки переноса строк',
       '2020-02-29',
       REPEAT('Длинное описание для проверки переноса и прокрутки. ', 40),
       REPEAT('Длинные привычки. ', 20), 'Любознательная', 'Умеренная',
       'https://cdn2.thecatapi.com/images/MTY3ODIyMQ.jpg'
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM pet WHERE api_pet_id = 'TEST-LONGTEXT' AND id_type = 1);

COMMIT;

-- Проверка:
-- SELECT id_pet, api_pet_id, name, id_shelter, photo_url FROM pet WHERE api_pet_id LIKE 'TEST-%';
-- Удаление тестовых данных:
-- DELETE FROM pet WHERE api_pet_id LIKE 'TEST-%';
-- DELETE FROM shelter WHERE name_shelter = 'Тест-приют без контактов';
