package mom.yhh.irisnotes.dto.resp;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户信息响应（脱敏，不含 password）。
 */
@Data
public class UserInfoResp {

    private Long userId;
    private String username;
    private String nickname;
    private String avatar;

    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime createTime;
}
