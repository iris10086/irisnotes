-- =============================================================
-- IrisNotes 后端建表脚本
-- MySQL 8.0 / InnoDB / utf8mb4
-- 详见 doc/database-design.md
-- =============================================================

CREATE DATABASE IF NOT EXISTS `irisnotes`
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_0900_ai_ci;

USE `irisnotes`;

-- -------------------------------------------------------------
-- 1. 用户表
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `t_user` (
  `id`              BIGINT UNSIGNED  NOT NULL AUTO_INCREMENT COMMENT '主键',
  `username`        VARCHAR(50)      NOT NULL                COMMENT '登录名',
  `nickname`        VARCHAR(50)      NOT NULL DEFAULT ''     COMMENT '昵称',
  `password`        VARCHAR(60)      NOT NULL                COMMENT 'BCrypt哈希(自带盐,格式$2a$...)',
  `avatar`          VARCHAR(255)     NULL     DEFAULT NULL   COMMENT '头像URL',
  `email`           VARCHAR(100)     NOT NULL                COMMENT '邮箱(注册必填,唯一)',
  `status`          TINYINT UNSIGNED NOT NULL DEFAULT 1      COMMENT '0禁用 1正常',
  `last_login_time` DATETIME         NULL     DEFAULT NULL   COMMENT '最后登录时间',
  `last_login_ip`   VARCHAR(45)      NULL     DEFAULT NULL   COMMENT '最后登录IP',
  `create_time`     DATETIME         NOT NULL                COMMENT '创建时间',
  `update_time`     DATETIME         NOT NULL                COMMENT '更新时间',
  `deleted`         TINYINT UNSIGNED NOT NULL DEFAULT 0      COMMENT '0正常 1已注销',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`, `deleted`),
  UNIQUE KEY `uk_email` (`email`, `deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

-- -------------------------------------------------------------
-- 2. 博客表
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `t_blog` (
  `id`            BIGINT UNSIGNED  NOT NULL AUTO_INCREMENT COMMENT '主键',
  `title`         VARCHAR(150)     NOT NULL                COMMENT '标题',
  `summary`       VARCHAR(500)     NULL     DEFAULT NULL   COMMENT '摘要',
  `content_path`  VARCHAR(255)     NOT NULL                COMMENT 'markdown文件路径(一期本地/二期S3)',
  `cover`         VARCHAR(255)     NULL     DEFAULT NULL   COMMENT '封面图URL',
  `author_id`     BIGINT UNSIGNED  NOT NULL                COMMENT '作者ID',
  `category_id`   BIGINT UNSIGNED  NULL     DEFAULT NULL   COMMENT '分类ID',
  `view_count`    BIGINT UNSIGNED  NOT NULL DEFAULT 0      COMMENT '浏览量',
  `like_count`    BIGINT UNSIGNED  NOT NULL DEFAULT 0      COMMENT '点赞量',
  `collect_count` BIGINT UNSIGNED  NOT NULL DEFAULT 0      COMMENT '收藏量',
  `is_public`     TINYINT UNSIGNED NOT NULL DEFAULT 1      COMMENT '0私有 1公开',
  `status`        TINYINT UNSIGNED NOT NULL DEFAULT 1      COMMENT '0草稿 1已发布',
  `create_time`   DATETIME         NOT NULL                COMMENT '创建时间',
  `update_time`   DATETIME         NOT NULL                COMMENT '最后修改时间',
  `deleted`       TINYINT UNSIGNED NOT NULL DEFAULT 0      COMMENT '0正常 1已删除',
  PRIMARY KEY (`id`),
  KEY `idx_author` (`author_id`, `deleted`),
  KEY `idx_category` (`category_id`),
  KEY `idx_create_time` (`create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='博客表';

-- -------------------------------------------------------------
-- 3. 分类表（多级树形，parent_id=0 为顶级）
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `t_category` (
  `id`          BIGINT UNSIGNED  NOT NULL AUTO_INCREMENT COMMENT '主键',
  `parent_id`   BIGINT UNSIGNED  NOT NULL DEFAULT 0      COMMENT '父分类ID,0为顶级',
  `name`        VARCHAR(50)      NOT NULL                COMMENT '分类名',
  `description` VARCHAR(200)     NULL     DEFAULT NULL   COMMENT '描述',
  `level`       TINYINT UNSIGNED NOT NULL DEFAULT 1      COMMENT '层级,1顶级',
  `sort`        INT              NOT NULL DEFAULT 0      COMMENT '排序权重',
  `create_time` DATETIME         NOT NULL                COMMENT '创建时间',
  `update_time` DATETIME         NOT NULL                COMMENT '更新时间',
  `deleted`     TINYINT UNSIGNED NOT NULL DEFAULT 0      COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_parent_name` (`parent_id`, `name`, `deleted`),
  KEY `idx_parent` (`parent_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='分类表';

-- -------------------------------------------------------------
-- 4. 标签表
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `t_tag` (
  `id`          BIGINT UNSIGNED  NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name`        VARCHAR(50)      NOT NULL                COMMENT '标签名',
  `create_time` DATETIME         NOT NULL                COMMENT '创建时间',
  `deleted`     TINYINT UNSIGNED NOT NULL DEFAULT 0      COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_name` (`name`, `deleted`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='标签表';

-- -------------------------------------------------------------
-- 5. 博客-标签关系表
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `t_blog_tag` (
  `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `blog_id`     BIGINT UNSIGNED NOT NULL                COMMENT '博客ID',
  `tag_id`      BIGINT UNSIGNED NOT NULL                COMMENT '标签ID',
  `create_time` DATETIME        NOT NULL                COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_blog_tag` (`blog_id`, `tag_id`),
  KEY `idx_tag` (`tag_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='博客标签关系表';

-- -------------------------------------------------------------
-- 6. 点赞关系表
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `t_blog_like` (
  `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `blog_id`     BIGINT UNSIGNED NOT NULL                COMMENT '博客ID',
  `user_id`     BIGINT UNSIGNED NOT NULL                COMMENT '点赞用户ID',
  `create_time` DATETIME        NOT NULL                COMMENT '点赞时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_blog_user` (`blog_id`, `user_id`),
  KEY `idx_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='博客点赞关系表';

-- -------------------------------------------------------------
-- 7. 收藏关系表
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `t_blog_collect` (
  `id`          BIGINT UNSIGNED NOT NULL AUTO_INCREMENT COMMENT '主键',
  `blog_id`     BIGINT UNSIGNED NOT NULL                COMMENT '博客ID',
  `user_id`     BIGINT UNSIGNED NOT NULL                COMMENT '收藏用户ID',
  `create_time` DATETIME        NOT NULL                COMMENT '收藏时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_blog_user` (`blog_id`, `user_id`),
  KEY `idx_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='博客收藏关系表';
