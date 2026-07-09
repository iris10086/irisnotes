package mom.yhh.irisnotes.interceptor;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import mom.yhh.irisnotes.common.ErrorCode;
import mom.yhh.irisnotes.common.Result;
import mom.yhh.irisnotes.common.UserContext;
import mom.yhh.irisnotes.service.TokenService;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.servlet.HandlerInterceptor;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * 鉴权拦截器：校验 Authorization: Bearer &lt;jwt&gt;。
 * 验签通过且与 Redis SSO token 一致才放行，并将 userId 写入 UserContext。
 * 见 doc/user-module-design.md 1.2。
 *
 * <p>可选鉴权（optional-auth）：博客读接口（GET /api/blog/**）鉴权「视情况」，
 * 携带有效 token 时写入 userId 以便本人查看私有/草稿，未携带或无效则以匿名放行。
 */
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    private static final String AUTH_HEADER = "Authorization";
    private static final String BEARER_PREFIX = "Bearer ";

    /** 可选鉴权路径（GET 请求）：命中则不强制登录，有有效 token 才写入 userId。 */
    private static final List<String> OPTIONAL_AUTH_GET_PATTERNS = List.of("/api/blog/**");

    private final TokenService tokenService;
    private final ObjectMapper objectMapper;
    private final AntPathMatcher pathMatcher = new AntPathMatcher();

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        String header = request.getHeader(AUTH_HEADER);
        boolean hasToken = header != null && header.startsWith(BEARER_PREFIX);
        boolean optional = isOptionalAuth(request);

        if (!hasToken) {
            if (optional) {
                return true;
            }
            writeUnauthorized(response);
            return false;
        }

        String token = header.substring(BEARER_PREFIX.length()).trim();
        Long userId = tokenService.verify(token);
        if (userId == null) {
            if (optional) {
                return true;
            }
            writeUnauthorized(response);
            return false;
        }

        UserContext.setUserId(userId);
        return true;
    }

    /**
     * 判断当前请求是否为可选鉴权（GET + 命中 optional 模式）。
     */
    private boolean isOptionalAuth(HttpServletRequest request) {
        if (!HttpMethod.GET.matches(request.getMethod())) {
            return false;
        }
        String path = request.getRequestURI();
        return OPTIONAL_AUTH_GET_PATTERNS.stream().anyMatch(p -> pathMatcher.match(p, path));
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        UserContext.clear();
    }

    private void writeUnauthorized(HttpServletResponse response) throws Exception {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        Result<Void> result = Result.error(ErrorCode.UNAUTHORIZED);
        response.getWriter().write(objectMapper.writeValueAsString(result));
    }
}
