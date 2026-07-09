package mom.yhh.irisnotes.dto.resp;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 博客摘要响应（列表页，不含正文）。
 * 见 doc/blog-module-design.md 2.6a。
 */
@Data
public class BlogSummaryResp {

    private Long id;
    private String title;
    private String summary;
    private String cover;
    private Long authorId;
    private Long viewCount;
    private Long likeCount;

    /** 是否公开：0 私有 / 1 公开 */
    private Integer isPublic;

    /** 状态：0 草稿 / 1 已发布 */
    private Integer status;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createTime;
}
