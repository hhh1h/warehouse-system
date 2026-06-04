-- =============================================
-- 迁移: 添加唯一约束
-- 适用于已有数据库
-- =============================================

-- 添加 username 唯一约束（如果不存在）
ALTER TABLE `user` DROP INDEX IF EXISTS `username`;
ALTER TABLE `user` ADD UNIQUE INDEX `uk_username` (`username`);

-- 添加 storage.name 唯一约束（如果不存在）
ALTER TABLE `storage` DROP INDEX IF EXISTS `name`;
ALTER TABLE `storage` ADD UNIQUE INDEX `uk_storage_name` (`name`);

-- 添加 goods.barcode 唯一约束（如果不存在，仅对非空条码生效）
ALTER TABLE `goods` DROP INDEX IF EXISTS `barcode`;
ALTER TABLE `goods` ADD UNIQUE INDEX `uk_goods_barcode` (`barcode`);
