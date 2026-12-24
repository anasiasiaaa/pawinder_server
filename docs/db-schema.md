# Схема базы данных Pawinder

Источник — `pawinder_server/db/01-schema.sql` (MySQL 8, кодировка `utf8mb4`). Всего 12 таблиц. Облачная база (TiDB Cloud) совместима с этой схемой.

## 1. ER-диаграмма

```mermaid
erDiagram
  country ||--o{ city : "id_country"
  city    ||--o{ shelter : "city"
  city    ||--o{ user : "city"
  shelter ||--o{ pet : "id_shelter"
  type    ||--o{ pet : "id_type"
  sex     ||--o{ pet : "id_sex"
  size    ||--o{ pet : "id_size"
  avatar  ||--o{ user : "id_avatar"
  user    ||--o{ favorites : "id_user"
  pet     ||--o{ favorites : "id_pet"
  user    ||--o{ swipe : "id_user"
  pet     ||--o{ swipe : "id_pet"
  user    ||--o| user_preference : "id_user"
```

## 2. Словарь данных

| Таблица | Назначение | Ключевые поля и ограничения | Используется сервером |
|---|---|---|---|
| `user` | Пользователи | `nickname` и `email` уникальны; `pass_hash` (PBKDF2), `salt`; `city` → `city`; `birth_year` (date); `id_avatar` по умолчанию 1 | да |
| `avatar` | Справочник аватарок | `image_name` | да (в схеме **нет начальных данных**) |
| `country`, `city` | Страны и города | `city.id_country` ON DELETE CASCADE | да |
| `shelter` | Приюты | `name_shelter`, `city`, `address`, `phone`; всё, кроме названия, может быть `NULL` | да |
| `type` | Тип животного | 1 — Кошка, 2 — Собака (задаётся `02-reference-data.sql`; код жёстко рассчитан на эти `id`) | да |
| `sex` | Пол | «Мальчик», «Девочка» | да |
| `size` | Размер | справочник, не наполняется скриптами | нет |
| `pet` | Питомцы | уникальный ключ (`api_pet_id`, `id_type`); `id_shelter`, `id_sex`, `id_size` допускают `NULL`; `photo_url` допускает `NULL` | да |
| `favorites` | Избранное | уникальный ключ (`id_user`, `id_pet`) — защита от дублей; `added_at`; каскадное удаление | да |
| `swipe` | История свайпов (`is_like`) | уникальный ключ (`id_user`, `id_pet`) | **нет** (KI-06) |
| `user_preference` | Предпочтения (тип, пол, размер) | один ряд на пользователя | **нет** |

## 3. Правила целостности, полезные для тестов

- Повторное добавление питомца в избранное одного пользователя невозможно на уровне БД (`uk_user_pet_fav`).
- Удаление пользователя или питомца каскадно удаляет его избранное и свайпы.
- Удаление приюта, города или справочных значений обнуляет ссылки у питомцев/пользователей (`ON DELETE SET NULL`), карточка остаётся.
- Удаление аватара, который используется, запрещено (локальная MySQL; в облачной TiDB правило иное, см. комментарий в `01-schema.sql`).
- Длины полей: `nickname`, `email`, `name`, `surname` — 45 символов; `pet.name` — 45; `pet.breed` — 120; `photo_url` — 255.

## 4. Версионирование схемы

| Скрипт | Что делает |
|---|---|
| `01-schema.sql` | таблицы, только для пустой базы |
| `02-reference-data.sql` | типы, пол |
| `03-pet-card-migration.sql` | **однократная** миграция уже существующей базы (добавляет `breed`, `birthday`, `habits`, `temperament`, `activity_level`); на свежей базе не нужна, так как `01-schema.sql` уже содержит эти поля |
| `04-demo-cities-shelters-and-assignments.sql` | 10 городов, 20 демонстрационных приютов, распределение питомцев; идемпотентен |
