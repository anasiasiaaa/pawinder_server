-- Миграция существующей базы Pawinder для расширенных карточек питомцев.
-- ВНИМАНИЕ: выполнить ОДИН РАЗ на уже существующей базе pawinder.
-- Старые name/description в текущей версии синхронизации содержали породу/темперамент.

SET NAMES utf8mb4;

ALTER TABLE `pet`
  ADD COLUMN `breed` varchar(120) DEFAULT NULL AFTER `name`,
  ADD COLUMN `birthday` date DEFAULT NULL AFTER `breed`,
  ADD COLUMN `habits` text DEFAULT NULL AFTER `description`,
  ADD COLUMN `temperament` text DEFAULT NULL AFTER `habits`,
  ADD COLUMN `activity_level` varchar(30) DEFAULT NULL AFTER `temperament`;

UPDATE `pet`
SET `breed` = `name`
WHERE `breed` IS NULL AND `name` IS NOT NULL;

UPDATE `pet`
SET `temperament` = `description`
WHERE `temperament` IS NULL AND `description` IS NOT NULL;

-- Старые поля содержали не имя и описание питомца, а породу и темперамент.
-- При следующей синхронизации эти поля будут заполнены генератором анкет.
UPDATE `pet`
SET `name` = NULL,
    `description` = NULL;

INSERT INTO `sex` (`sex_name`) VALUES ('Мальчик'), ('Девочка')
ON DUPLICATE KEY UPDATE `sex_name` = VALUES(`sex_name`);
