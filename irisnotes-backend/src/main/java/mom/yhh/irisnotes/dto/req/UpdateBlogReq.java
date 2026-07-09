package mom.yhh.irisnotes.dto.req;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 全量更新博客请求。正文全量覆盖写文件，元数据字段传了才更新。
 * 摘要由后端自动从正文截取生成，无需前端传入。
 * 见 doc/blog-module-design.md 2.2。
 */
@Data
public class UpdateBlogReq {

    @NotNull(message = "博客ID不能为空")
    @Positive(message = "博客ID非法")
    private Long id;

    @NotBlank(message = "正文不能为空")
    @Size(max = 1048576, message = "正文内容过大")
    private String content;

    @Size(max = 150, message = "标题长度不能超过150")
    private String title;

    @Size(max = 255, message = "封面URL长度不能超过255")
    private String cover;

    private Long categoryId;
}
