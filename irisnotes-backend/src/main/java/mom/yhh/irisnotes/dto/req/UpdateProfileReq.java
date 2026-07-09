package mom.yhh.irisnotes.dto.req;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 修改用户信息请求，字段均可选，仅更新非空字段。
 * userId 来自 JWT，不接受前端传入。
 */
@Data
public class UpdateProfileReq {

    @Size(max = 50, message = "昵称长度不能超过50")
    private String nickname;

    @Size(max = 255, message = "头像URL长度不能超过255")
    private String avatar;

    @Size(min = 6, max = 32, message = "密码长度需在6-32之间")
    private String password;
}
