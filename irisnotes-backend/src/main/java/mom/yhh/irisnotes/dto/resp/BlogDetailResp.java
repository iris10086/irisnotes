package mom.yhh.irisnotes.dto.resp;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 博客详情响应（含元数据与正文）。
 * 见 doc/blog-module-design.md 2.5。
 */
@Data
public class BlogDetailResp {

    private Long id;
    private String title;
    private String summary;
    private String cover;
    private Long authorId;
    private Long categoryId;
    private Long viewCount;
    private Long likeCount;
    private Long collectCount;
    private Integer isPublic;
    private Integer status;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createTime;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime updateTime;

    private String content;
}
