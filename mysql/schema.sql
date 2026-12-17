-- ============================================================================
-- BD Enterprises Indore — MySQL 8.0 / MariaDB 10.4+ Database Schema
-- Import this file once in phpMyAdmin -> Import / SQL tab or MySQL CLI.
-- Charset: utf8mb4 (full Hindi / Devanagari + Emoji support)
-- ============================================================================

CREATE TABLE IF NOT EXISTS `bd_parties` (
  `id` VARCHAR(128) NOT NULL,
  `created_by_uid` VARCHAR(128) NOT NULL DEFAULT '',
  `created_by_name` VARCHAR(255) NOT NULL DEFAULT '',
  `name` VARCHAR(255) NOT NULL DEFAULT '',
  `mobile` VARCHAR(64) NOT NULL DEFAULT '',
  `gst_or_address` TEXT NOT NULL,
  `city` VARCHAR(128) NOT NULL DEFAULT '',
  `transport_name` VARCHAR(255) NOT NULL DEFAULT '',
  `party_type` VARCHAR(64) NOT NULL DEFAULT 'CUSTOMER',
  `opening_balance` DOUBLE NOT NULL DEFAULT 0,
  `created_at_millis` BIGINT NOT NULL DEFAULT 0,
  `updated_at` VARCHAR(64) NOT NULL DEFAULT '',
  PRIMARY KEY (`id`),
  INDEX `idx_bd_parties_name` (`name`),
  INDEX `idx_bd_parties_mobile` (`mobile`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `bd_products` (
  `id` VARCHAR(128) NOT NULL,
  `created_by_uid` VARCHAR(128) NOT NULL DEFAULT '',
  `name` VARCHAR(255) NOT NULL DEFAULT '',
  `sku` VARCHAR(128) NOT NULL DEFAULT '',
  `unit` VARCHAR(64) NOT NULL DEFAULT 'Pcs',
  `category` VARCHAR(128) NOT NULL DEFAULT 'General',
  `sub_group` VARCHAR(128) NOT NULL DEFAULT '',
  `location` VARCHAR(128) NOT NULL DEFAULT '',
  `purchase_rate` DOUBLE NOT NULL DEFAULT 0,
  `selling_rate` DOUBLE NOT NULL DEFAULT 0,
  `gst_percent` DOUBLE NOT NULL DEFAULT 0,
  `stock_qty` DOUBLE NOT NULL DEFAULT 0,
  `min_alert_level` DOUBLE NOT NULL DEFAULT 5,
  `description` TEXT NOT NULL,
  `photo_base64` LONGTEXT NOT NULL,
  `created_at_millis` BIGINT NOT NULL DEFAULT 0,
  `updated_at` VARCHAR(64) NOT NULL DEFAULT '',
  PRIMARY KEY (`id`),
  INDEX `idx_bd_products_name` (`name`),
  INDEX `idx_bd_products_category` (`category`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `bd_price_list_items` (
  `id` VARCHAR(128) NOT NULL,
  `created_by_uid` VARCHAR(128) NOT NULL DEFAULT '',
  `name` VARCHAR(255) NOT NULL DEFAULT '',
  `name_key` VARCHAR(255) NOT NULL DEFAULT '',
  `category` VARCHAR(128) NOT NULL DEFAULT 'General',
  `sub_group` VARCHAR(128) NOT NULL DEFAULT '',
  `unit` VARCHAR(64) NOT NULL DEFAULT 'Pcs',
  `rate` DOUBLE NOT NULL DEFAULT 0,
  `gst_percent` DOUBLE NOT NULL DEFAULT 0,
  `mrp` DOUBLE NOT NULL DEFAULT 0,
  `min_order_qty` DOUBLE NOT NULL DEFAULT 1,
  `description` TEXT NOT NULL,
  `photo_base64` LONGTEXT NOT NULL,
  `created_at_millis` BIGINT NOT NULL DEFAULT 0,
  `updated_at` VARCHAR(64) NOT NULL DEFAULT '',
  PRIMARY KEY (`id`),
  INDEX `idx_bd_price_list_name_key` (`name_key`),
  INDEX `idx_bd_price_list_category` (`category`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `bd_item_group_photos` (
  `id` VARCHAR(191) NOT NULL,
  `group_name` VARCHAR(255) NOT NULL DEFAULT '',
  `photo_base64` LONGTEXT NOT NULL,
  `updated_by_uid` VARCHAR(128) NOT NULL DEFAULT '',
  `updated_at` VARCHAR(64) NOT NULL DEFAULT '',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `bd_stock_movements` (
  `id` VARCHAR(128) NOT NULL,
  `product_id` VARCHAR(128) NOT NULL DEFAULT '',
  `product_name` VARCHAR(255) NOT NULL DEFAULT '',
  `sku` VARCHAR(128) NOT NULL DEFAULT '',
  `unit` VARCHAR(64) NOT NULL DEFAULT 'Pcs',
  `change_qty` DOUBLE NOT NULL DEFAULT 0,
  `movement_type` VARCHAR(64) NOT NULL DEFAULT 'ADJUSTMENT',
  `reason` TEXT NOT NULL,
  `performed_by_uid` VARCHAR(128) NOT NULL DEFAULT '',
  `performed_by_name` VARCHAR(255) NOT NULL DEFAULT '',
  `created_at_millis` BIGINT NOT NULL DEFAULT 0,
  `updated_at` VARCHAR(64) NOT NULL DEFAULT '',
  PRIMARY KEY (`id`),
  INDEX `idx_bd_stock_created` (`created_at_millis`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `bd_orders` (
  `id` VARCHAR(128) NOT NULL,
  `created_by_uid` VARCHAR(128) NOT NULL DEFAULT '',
  `created_by_name` VARCHAR(255) NOT NULL DEFAULT '',
  `order_number` VARCHAR(128) NOT NULL DEFAULT '',
  `document_type` VARCHAR(64) NOT NULL DEFAULT 'ORDER',
  `party_id` VARCHAR(128) NOT NULL DEFAULT '',
  `party_name` VARCHAR(255) NOT NULL DEFAULT '',
  `party_mobile` VARCHAR(64) NOT NULL DEFAULT '',
  `party_gst_or_address` TEXT NOT NULL,
  `order_location` VARCHAR(255) NOT NULL DEFAULT '',
  `transport_name` VARCHAR(255) NOT NULL DEFAULT '',
  `order_date_millis` BIGINT NOT NULL DEFAULT 0,
  `status` VARCHAR(64) NOT NULL DEFAULT 'PENDING',
  `items` LONGTEXT NOT NULL,
  `subtotal` DOUBLE NOT NULL DEFAULT 0,
  `tax_percent` DOUBLE NOT NULL DEFAULT 0,
  `tax_amount` DOUBLE NOT NULL DEFAULT 0,
  `gst_inclusive` TINYINT(1) NOT NULL DEFAULT 0,
  `discount_amount` DOUBLE NOT NULL DEFAULT 0,
  `grand_total` DOUBLE NOT NULL DEFAULT 0,
  `advance_paid` DOUBLE NOT NULL DEFAULT 0,
  `notes` TEXT NOT NULL,
  `photo_base64` LONGTEXT NOT NULL,
  `photo_base64_list` LONGTEXT NOT NULL,
  `created_at_millis` BIGINT NOT NULL DEFAULT 0,
  `updated_at` VARCHAR(64) NOT NULL DEFAULT '',
  PRIMARY KEY (`id`),
  INDEX `idx_bd_orders_date` (`order_date_millis`),
  INDEX `idx_bd_orders_party` (`party_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `bd_payments` (
  `id` VARCHAR(128) NOT NULL,
  `created_by_uid` VARCHAR(128) NOT NULL DEFAULT '',
  `created_by_name` VARCHAR(255) NOT NULL DEFAULT '',
  `party_id` VARCHAR(128) NOT NULL DEFAULT '',
  `party_name` VARCHAR(255) NOT NULL DEFAULT '',
  `order_id` VARCHAR(128) NOT NULL DEFAULT '',
  `order_number` VARCHAR(128) NOT NULL DEFAULT '',
  `amount` DOUBLE NOT NULL DEFAULT 0,
  `payment_mode` VARCHAR(64) NOT NULL DEFAULT 'CASH',
  `payment_date_millis` BIGINT NOT NULL DEFAULT 0,
  `reference_note` TEXT NOT NULL,
  `created_at_millis` BIGINT NOT NULL DEFAULT 0,
  `updated_at` VARCHAR(64) NOT NULL DEFAULT '',
  PRIMARY KEY (`id`),
  INDEX `idx_bd_payments_date` (`payment_date_millis`),
  INDEX `idx_bd_payments_party` (`party_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `bd_staff` (
  `email` VARCHAR(191) NOT NULL,
  `name` VARCHAR(255) NOT NULL DEFAULT '',
  `role` VARCHAR(64) NOT NULL DEFAULT 'EMPLOYEE',
  `active` TINYINT(1) NOT NULL DEFAULT 1,
  `permissions` LONGTEXT NOT NULL,
  `added_by_email` VARCHAR(191) NOT NULL DEFAULT '',
  `created_at_millis` BIGINT NOT NULL DEFAULT 0,
  `updated_at` VARCHAR(64) NOT NULL DEFAULT '',
  PRIMARY KEY (`email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `bd_chat_messages` (
  `id` VARCHAR(128) NOT NULL,
  `sender_uid` VARCHAR(128) NOT NULL DEFAULT '',
  `sender_email` VARCHAR(191) NOT NULL DEFAULT '',
  `sender_name` VARCHAR(255) NOT NULL DEFAULT '',
  `sender_role` VARCHAR(64) NOT NULL DEFAULT 'EMPLOYEE',
  `text` TEXT NOT NULL,
  `photo_base64` LONGTEXT NOT NULL,
  `audio_base64` LONGTEXT NOT NULL,
  `audio_duration_sec` INT NOT NULL DEFAULT 0,
  `reply_to_id` VARCHAR(128) NOT NULL DEFAULT '',
  `reply_to_sender_name` VARCHAR(255) NOT NULL DEFAULT '',
  `reply_to_text` TEXT NOT NULL,
  `order_id` VARCHAR(128) NOT NULL DEFAULT '',
  `order_number` VARCHAR(128) NOT NULL DEFAULT '',
  `order_party_name` VARCHAR(255) NOT NULL DEFAULT '',
  `seen_by_uids` LONGTEXT NOT NULL,
  `seen_by_names` LONGTEXT NOT NULL,
  `created_at_millis` BIGINT NOT NULL DEFAULT 0,
  `updated_at` VARCHAR(64) NOT NULL DEFAULT '',
  PRIMARY KEY (`id`),
  INDEX `idx_bd_chat_created` (`created_at_millis`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
