package mom.yhh.irisnotes.service;

import mom.yhh.irisnotes.dto.req.DeregisterReq;
import mom.yhh.irisnotes.dto.req.LoginReq;
import mom.yhh.irisnotes.dto.req.RegisterReq;
import mom.yhh.irisnotes.dto.req.SendCodeReq;
import mom.yhh.irisnotes.dto.req.UpdateProfileReq;
import mom.yhh.irisnotes.dto.resp.LoginResp;
import mom.yhh.irisnotes.dto.resp.UserInfoResp;

/**
 * 用户服务。详细流程见 doc/user-module-design.md。
 */
public interface UserService {

    /**
     * 发送注册验证码。
     */
    void sendRegisterCode(SendCodeReq req);

    /**
     * 用户注册，返回新用户 ID。
     */
    Long register(RegisterReq req);

    /**
     * 用户登录，返回 token 与基本信息。
     *
     * @param req      登录请求
     * @param loginIp  客户端 IP，用于记录 last_login_ip
     */
    LoginResp login(LoginReq req, String loginIp);

    /**
     * 修改当前登录用户信息。
     *
     * @param userId 当前登录用户 ID（来自 JWT）
     * @param req    可选变更字段
     */
    void updateProfile(Long userId, UpdateProfileReq req);

    /**
     * 发送注销验证码到当前登录用户绑定邮箱。
     *
     * @param userId 当前登录用户 ID（来自 JWT）
     */
    void sendDeregisterCode(Long userId);

    /**
     * 注销当前登录账号（逻辑删除 + 令牌失效）。
     *
     * @param userId 当前登录用户 ID（来自 JWT）
     * @param req    注销验证码
     */
    void deregister(Long userId, DeregisterReq req);

    /**
     * 查询用户信息（脱敏）。
     */
    UserInfoResp getUserInfo(Long userId);
}
