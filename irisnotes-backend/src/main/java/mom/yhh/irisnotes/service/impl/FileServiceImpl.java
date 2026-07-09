package mom.yhh.irisnotes.service.impl;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mom.yhh.irisnotes.common.BizException;
import mom.yhh.irisnotes.common.ErrorCode;
import mom.yhh.irisnotes.config.FileProperties;
import mom.yhh.irisnotes.service.FileService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 文件上传本地实现：按日期分目录存储，UUID 命名，返回 urlPrefix 拼接的访问路径。
 * 静态资源由 WebMvcConfig 映射对外访问。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FileServiceImpl implements FileService {

    private static final DateTimeFormatter DATE_DIR = DateTimeFormatter.ofPattern("yyyy/MM/dd");

    private final FileProperties props;

    private Path root;
    private Set<String> allowedExt;

    @PostConstruct
    void init() {
        this.root = Paths.get(props.getUploadDir()).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new IllegalStateException("初始化上传目录失败: " + root, e);
        }
        this.allowedExt = Arrays.stream(props.getAllowedExt().split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(String::toLowerCase)
                .collect(Collectors.toSet());
    }

    @Override
    public String upload(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException(ErrorCode.FILE_EMPTY);
        }
        if (props.getMaxSize() > 0 && file.getSize() > props.getMaxSize()) {
            throw new BizException(ErrorCode.FILE_TOO_LARGE);
        }

        String original = StringUtils.cleanPath(
                file.getOriginalFilename() == null ? "" : file.getOriginalFilename());
        String ext = extension(original);
        if (ext.isEmpty() || !allowedExt.contains(ext)) {
            throw new BizException(ErrorCode.FILE_TYPE_NOT_ALLOWED);
        }

        String relDir = LocalDate.now().format(DATE_DIR);
        String filename = UUID.randomUUID().toString().replace("-", "") + "." + ext;

        Path targetDir = root.resolve(relDir).normalize();
        if (!targetDir.startsWith(root)) {
            throw new BizException(ErrorCode.FILE_UPLOAD_FAILED, "文件路径非法");
        }
        try {
            Files.createDirectories(targetDir);
            file.transferTo(targetDir.resolve(filename));
        } catch (IOException e) {
            log.error("upload file failed: {}", original, e);
            throw new BizException(ErrorCode.FILE_UPLOAD_FAILED);
        }

        return props.getUrlPrefix() + "/" + relDir + "/" + filename;
    }

    private String extension(String filename) {
        int dot = filename.lastIndexOf('.');
        if (dot < 0 || dot == filename.length() - 1) {
            return "";
        }
        return filename.substring(dot + 1).toLowerCase();
    }
}
