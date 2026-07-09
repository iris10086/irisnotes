package mom.yhh.irisnotes.mapper;

import mom.yhh.irisnotes.entity.Blog;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 博客表 t_blog 数据访问。所有查询默认过滤 deleted = 0。
 * 写操作（更新/状态/删除）附带 author_id 条件做归属兜底。
 * 见 doc/blog-module-design.md。
 */
public interface BlogMapper {

    /**
     * 新增博客，回填自增主键到 blog.id。
     */
    int insert(Blog blog);

    /**
     * 按主键查询未删除博客（详情 / 归属校验 loadOwnedBlog）。
     */
    Blog selectById(@Param("id") Long id);

    /**
     * 动态更新元数据非空字段（title/summary/cover/category_id），同时更新 update_time。
     * 仅作用于未删除且归属本人的记录。
     */
    int updateSelective(Blog blog);

    /**
     * 修改可见性（is_public），同时更新 update_time。仅作用于未删除且归属本人的记录。
     */
    int updateVisibility(@Param("id") Long id,
                         @Param("authorId") Long authorId,
                         @Param("isPublic") Integer isPublic,
                         @Param("updateTime") LocalDateTime updateTime);

    /**
     * 更新发布状态（status），同时更新 update_time。仅作用于未删除且归属本人的记录。
     */
    int updateStatus(@Param("id") Long id,
                     @Param("authorId") Long authorId,
                     @Param("status") Integer status,
                     @Param("updateTime") LocalDateTime updateTime);

    /**
     * 逻辑删除：deleted = 1，同时更新 update_time。仅作用于未删除且归属本人的记录。
     */
    int logicDelete(@Param("id") Long id,
                    @Param("authorId") Long authorId,
                    @Param("updateTime") LocalDateTime updateTime);

    /**
     * 浏览量 +1（仅作用于未删除记录）。
     */
    int incrementViewCount(@Param("id") Long id);

    /**
     * 首页最新 N 条公开已发布博客，按 create_time 倒序。
     */
    List<Blog> selectRecent(@Param("limit") int limit);

    /**
     * 统计某作者博客数量。publicOnly=true 仅统计公开已发布，false 统计全部（本人视角）。
     */
    long countByAuthor(@Param("authorId") Long authorId,
                       @Param("publicOnly") boolean publicOnly);

    /**
     * 分页查询某作者博客，按 create_time 倒序。
     * publicOnly=true 仅公开已发布，false 全部（本人视角）。
     */
    List<Blog> selectByAuthor(@Param("authorId") Long authorId,
                              @Param("publicOnly") boolean publicOnly,
                              @Param("offset") int offset,
                              @Param("size") int size);
}
