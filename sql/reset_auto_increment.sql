-- 重置 goods 表的 AUTO_INCREMENT 到当前最大 ID + 1
USE warehouse;

SET @max_id = (SELECT COALESCE(MAX(id), 0) FROM `goods`);
SET @next_id = @max_id + 1;
SET @sql = CONCAT('ALTER TABLE `goods` AUTO_INCREMENT = ', @next_id);
PREPARE stmt FROM @sql;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;

-- 重置其他表的 AUTO_INCREMENT（如果需要）
ALTER TABLE `user` AUTO_INCREMENT = 1;
ALTER TABLE `storage` AUTO_INCREMENT = 1;
ALTER TABLE `record` AUTO_INCREMENT = 1;

-- 检查当前 AUTO_INCREMENT 值
SHOW TABLE STATUS WHERE Name = 'goods';
