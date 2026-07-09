package mom.yhh.irisnotes.dto.req;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 修改可见性请求。0 私有 / 1 公开。
 * 见 doc/blog-module-design.md 2.3a。
 */
@Data
public class VisibilityReq {

    @NotNull(message = "可见性不能为空")
    @Min(value = 0, message = "可见性非法")
    @Max(value = 1, message = "可见性非法")
    private Integer isPublic;
}
