package mom.yhh.irisnotes.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 文件上传 / 静态资源配置，绑定 irisnotes.file.* （见 application-file.yml）。
 */
@Data
@Component
@ConfigurationProperties(prefix = "irisnotes.file")
public class FileProperties {

    /** 上传文件落地根目录。 */
    private String uploadDir;

    /** 对外访问 URL 前缀（映射为静态资源）。 */
    private String urlPrefix;

    /** 允许的扩展名（逗号分隔，小写）。 */
    private String allowedExt;

    /** 单文件大小上限（字节）。 */
    private long maxSize;
}
