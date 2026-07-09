package mom.yhh.irisnotes.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户实体，对应表 t_user。见 doc/database-design.md 1.1。
 */
@Data
public class User {

    /** 主键 */
    private Long id;

    /** 登录名 */
    private String username;

    /** 昵称 */
    private String nickname;

    /** BCrypt 哈希（自带盐，格式 $2a$...，定长60） */
    private String password;

    /** 头像 URL */
    private String avatar;

    /** 邮箱（注册必填，唯一） */
    private String email;

    /** 状态：0 禁用 / 1 正常 */
    private Integer status;

    /** 最后登录时间 */
    private LocalDateTime lastLoginTime;

    /** 最后登录 IP（兼容 IPv6） */
    private String lastLoginIp;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 逻辑删除：0 正常 / 1 已注销 */
    private Integer deleted;
}
