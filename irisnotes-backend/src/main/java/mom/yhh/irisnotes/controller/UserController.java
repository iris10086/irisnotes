package mom.yhh.irisnotes.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mom.yhh.irisnotes.common.Result;
import mom.yhh.irisnotes.common.UserContext;
import mom.yhh.irisnotes.dto.req.DeregisterReq;
import mom.yhh.irisnotes.dto.req.LoginReq;
import mom.yhh.irisnotes.dto.req.RegisterReq;
import mom.yhh.irisnotes.dto.req.SendCodeReq;
import mom.yhh.irisnotes.dto.req.UpdateProfileReq;
import mom.yhh.irisnotes.dto.resp.LoginResp;
import mom.yhh.irisnotes.dto.resp.UserInfoResp;
import mom.yhh.irisnotes.service.UserService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * 用户模块接口。详见 doc/user-module-design.md。
 * 鉴权由 AuthInterceptor 拦截 Authorization 头完成，
 * 登录后从 {@link UserContext} 取当前用户 ID。
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    /**
     * 0. 发送注册验证码。
     */
    @PostMapping("/register/code")
    public Result<Void> sendRegisterCode(@Valid @RequestBody SendCodeReq req) {
        userService.sendRegisterCode(req);
        return Result.success();
    }

    /**
     * 1. 用户注册。
     */
    @PostMapping("/register")
    public Result<Map<String, Long>> register(@Valid @RequestBody RegisterReq req) {
        Long userId = userService.register(req);
        Map<String, Long> data = new HashMap<>(1);
        data.put("userId", userId);
        return Result.success(data);
    }

    /**
     * 2. 用户登录。
     */
    @PostMapping("/login")
    public Result<LoginResp> login(@Valid @RequestBody LoginReq req, HttpServletRequest request) {
        LoginResp resp = userService.login(req, resolveClientIp(request));
        return Result.success(resp);
    }

    /**
     * 3. 修改信息（需登录）。userId 取自 JWT，不接受前端传入。
     */
    @PutMapping("/profile")
    public Result<Void> updateProfile(@Valid @RequestBody UpdateProfileReq req) {
        userService.updateProfile(UserContext.getUserId(), req);
        return Result.success();
    }

    /**
     * 4a. 发送注销验证码（需登录）。
     */
    @PostMapping("/deregister/code")
    public Result<Void> sendDeregisterCode() {
        userService.sendDeregisterCode(UserContext.getUserId());
        return Result.success();
    }

    /**
     * 4b. 注销账号（需登录 + 邮箱验证码双重确认）。
     */
    @PostMapping("/deregister")
    public Result<Void> deregister(@Valid @RequestBody DeregisterReq req) {
        userService.deregister(UserContext.getUserId(), req);
        return Result.success();
    }

    /**
     * 5. 查询用户信息（需登录）。
     */
    @GetMapping("/{userId}")
    public Result<UserInfoResp> getUserInfo(
            @PathVariable @NotNull(message = "用户ID不能为空")
            @Positive(message = "用户ID非法") Long userId) {
        return Result.success(userService.getUserInfo(userId));
    }

    /**
     * 解析客户端真实 IP，优先取反向代理透传的头部。
     */
    private String resolveClientIp(HttpServletRequest request) {
        String[] headers = {"X-Forwarded-For", "X-Real-IP", "Proxy-Client-IP", "WL-Proxy-Client-IP"};
        for (String header : headers) {
            String ip = request.getHeader(header);
            if (ip != null && !ip.isBlank() && !"unknown".equalsIgnoreCase(ip)) {
                int comma = ip.indexOf(',');
                return comma > 0 ? ip.substring(0, comma).trim() : ip.trim();
            }
        }
        return request.getRemoteAddr();
    }
}
