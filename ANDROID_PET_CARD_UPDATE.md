# Android: подробная карточка питомца

## Что добавлено

- Расширена модель `Pet` полями `breed`, `birthday`, `habits`, `temperament`, `activityLevel`, `sex`, `type`.
- В Retrofit добавлен `GET api/pets/{petId}`.
- Добавлен экран `PetDetailsActivity` с фотографией, именем, породой, типом, полом, датой рождения, вычисляемым возрастом, описанием, привычками, темпераментом и активностью.
- Лента показывает только фотографию и имя; нажатие на карточку не открывает анкету.
- В свайп-карточке отображаются город и название приюта; фильтр по городу применяется на сервере ко всему набору записей. Короткое нажатие открывает подробную анкету; свайпы и долгое нажатие для увеличения фото сохранены.
- В избранном рядом с животным отображаются город, название приюта и полный адрес; нажатие открывает подробную анкету, кнопка удаления сохранена.
- `ApiClient` и разрешение относительных URL используют `BuildConfig.SERVER_BASE_URL`, который уже настраивается Gradle-свойством `pawinder.serverBaseUrl`.

## Изменённые и новые файлы

Из корня Android-проекта:

- `app/src/main/java/com/example/pawinder_11/model/Pet.java` — расширенная модель.
- `app/src/main/java/com/example/pawinder_11/api/PawinderApi.java` — endpoint подробной карточки.
- `app/src/main/java/com/example/pawinder_11/api/ApiClient.java` — базовый URL из BuildConfig.
- `app/src/main/java/com/example/pawinder_11/ui/feed/FeedAdapter.java` — переход из ленты.
- `app/src/main/java/com/example/pawinder_11/ui/swipe/SwipeFragment.java` — переход из свайп-карточки, прежние жесты сохранены.
- `app/src/main/java/com/example/pawinder_11/ui/favorites/FavoritesFragment.java` — переход из избранного.
- `app/src/main/java/com/example/pawinder_11/ui/pet/PetDetailsActivity.java` — новый экран.
- `app/src/main/res/layout/activity_pet_details.xml` — разметка нового экрана.
- `app/src/main/res/drawable/bg_pet_chip.xml` — фон информационных плашек.
- `app/src/main/res/values/styles.xml` — стили подробной карточки.
- `app/src/main/AndroidManifest.xml` — регистрация Activity.

## Адрес backend

По умолчанию используется адрес из `app/build.gradle.kts`:
`https://pawinder-server.onrender.com/`

Для локального backend можно передать Gradle-свойство `pawinder.serverBaseUrl`.
Для Android Emulator обычно используют `http://10.0.2.2:8080/`; для физического телефона — IP компьютера в локальной сети, если сервер доступен по нему.

## Проверка

XML-файлы проверены на корректность структуры. Сборку Gradle в этой среде завершить не удалось: wrapper должен скачать Gradle 9.6.0, но сеть недоступна. После открытия проекта в Android Studio / IntelliJ IDEA выполните `:app:assembleDebug`.

## Изменения текущей задачи

- Лента и свайпы запрашивают страницы по 30 животных. Сервер ограничивает `size` значением 30 и использует единую сортированную выдачу, чтобы пагинация не смешивала независимые страницы кошек и собак.
- Для свайпов добавлен параметр `city` в `GET /api/pets?page=...&size=30&city=...`; фильтрация выполняется по городу связанного приюта в БД, а не только по уже загруженным карточкам.
- Существующая схема БД уже содержит `pet.id_shelter`, таблицу `shelter` и связь `shelter.city` с `city`. Backend теперь сериализует эту связь. Чтобы сведения появились в приложении, у питомца должен быть заполнен `id_shelter`, а у приюта — город и адрес. Автоматический источник синхронизации кошек/собак не предоставляет эти сведения, поэтому они не генерируются и не подменяются вымышленными значениями.
- Проверка XML прошла. Сборки Android и тесты backend в текущей среде не удалось запустить: Gradle/Maven wrapper требуют загрузки дистрибутивов из интернета, а сетевой доступ недоступен.
