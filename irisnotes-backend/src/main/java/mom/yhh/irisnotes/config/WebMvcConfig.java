package mom.yhh.irisnotes.config;

import lombok.RequiredArgsConstructor;
import mom.yhh.irisnotes.interceptor.AuthInterceptor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Paths;

/**
 * Web MVC 配置：注册鉴权拦截器 + 静态资源映射。
 * 拦截 /api/** ，放行注册/登录等免鉴权接口。
 * 上传文件目录（irisnotes.file.upload-dir）映射为公开静态资源（url-prefix）。
 */
@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {

    private final AuthInterceptor authInterceptor;
    private final FileProperties fileProperties;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns(
                        "/api/user/register",
                        "/api/user/register/code",
                        "/api/user/login");
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // 将本地上传目录映射为公开可访问的静态资源路径。
        // 例：GET /static/2026/07/09/xxx.png -> {upload-dir}/2026/07/09/xxx.png
        String location = Paths.get(fileProperties.getUploadDir())
                .toAbsolutePath().normalize().toUri().toString();
        registry.addResourceHandler(fileProperties.getUrlPrefix() + "/**")
                .addResourceLocations(location);
    }
}
