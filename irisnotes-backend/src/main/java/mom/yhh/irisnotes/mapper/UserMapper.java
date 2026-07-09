package mom.yhh.irisnotes.mapper;

import mom.yhh.irisnotes.entity.User;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;

/**
 * 用户表 t_user 数据访问。所有查询默认过滤 deleted = 0。
 * 见 doc/user-module-design.md。
 */
public interface UserMapper {

    /**
     * 按主键查询未删除用户。
     */
    User selectById(@Param("id") Long id);

    /**
     * 按用户名查询未删除用户（登录/存在性校验）。
     */
    User selectByUsername(@Param("username") String username);

    /**
     * 按邮箱查询未删除用户（登录/存在性校验）。
     */
    User selectByEmail(@Param("email") String email);

    /**
     * 统计用户名占用数（未删除）。
     */
    int countByUsername(@Param("username") String username);

    /**
     * 统计邮箱占用数（未删除）。
     */
    int countByEmail(@Param("email") String email);

    /**
     * 新增用户，回填自增主键到 user.id。
     */
    int insert(User user);

    /**
     * 动态更新非空字段（nickname/avatar/password），同时更新 update_time。
     * 仅作用于未删除记录。
     */
    int updateSelective(User user);

    /**
     * 更新最后登录时间与 IP。
     */
    int updateLastLogin(@Param("id") Long id,
                        @Param("lastLoginTime") LocalDateTime lastLoginTime,
                        @Param("lastLoginIp") String lastLoginIp);

    /**
     * 逻辑删除（注销）：deleted = 1，同时更新 update_time。仅作用于未删除记录。
     */
    int logicDelete(@Param("id") Long id, @Param("updateTime") LocalDateTime updateTime);
}
