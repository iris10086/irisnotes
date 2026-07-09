package mom.yhh.irisnotes.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 博客实体，对应表 t_blog。见 doc/database-design.md 2.1。
 * 正文 markdown 不入库，存本地文件；content_path 存相对路径。
 */
@Data
public class Blog {

    /** 主键 */
    private Long id;

    /** 标题 */
    private String title;

    /** 摘要（列表页展示） */
    private String summary;

    /** markdown 文件路径（一期本地相对路径） */
    private String contentPath;

    /** 封面图 URL */
    private String cover;

    /** 作者 ID（关联 t_user.id） */
    private Long authorId;

    /** 分类 ID（关联 t_category.id，一篇一分类） */
    private Long categoryId;

    /** 浏览量 */
    private Long viewCount;

    /** 点赞量 */
    private Long likeCount;

    /** 收藏量 */
    private Long collectCount;

    /** 是否公开：0 私有 / 1 公开 */
    private Integer isPublic;

    /** 状态：0 草稿 / 1 已发布 */
    private Integer status;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 最后修改时间 */
    private LocalDateTime updateTime;

    /** 逻辑删除：0 正常 / 1 已删除 */
    private Integer deleted;
}
