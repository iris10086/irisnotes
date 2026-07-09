package mom.yhh.irisnotes.service.impl;

import lombok.extern.slf4j.Slf4j;
import mom.yhh.irisnotes.common.BizException;
import mom.yhh.irisnotes.common.ErrorCode;
import mom.yhh.irisnotes.service.ContentStorageService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 正文内容本地文件存储实现。
 * 根目录由 irisnotes.storage.local-root 配置，content_path 存相对路径。
 * 见 doc/blog-module-design.md 1.1 / 1.5。
 */
@Slf4j
@Service
public class LocalContentStorageServiceImpl implements ContentStorageService {

    private final Path root;

    public LocalContentStorageServiceImpl(
            @Value("${irisnotes.storage.local-root}") String localRoot) {
        this.root = Paths.get(localRoot).toAbsolutePath().normalize();
    }

    @Override
    public String create(String path) {
        Path target = resolve(path);
        try {
            Files.createDirectories(target.getParent());
            if (Files.notExists(target)) {
                Files.createFile(target);
            }
            return path;
        } catch (IOException e) {
            log.error("create content file failed: {}", path, e);
            throw new BizException(ErrorCode.BLOG_FILE_CREATE_FAILED);
        }
    }

    @Override
    public String read(String path) {
        Path target = resolve(path);
        try {
            if (Files.notExists(target)) {
                return "";
            }
            return Files.readString(target, StandardCharsets.UTF_8);
        } catch (IOException e) {
            log.error("read content file failed: {}", path, e);
            throw new BizException(ErrorCode.BLOG_FILE_IO_FAILED);
        }
    }

    @Override
    public void write(String path, String content) {
        Path target = resolve(path);
        try {
            Files.createDirectories(target.getParent());
            Files.writeString(target, content, StandardCharsets.UTF_8);
        } catch (IOException e) {
            log.error("write content file failed: {}", path, e);
            throw new BizException(ErrorCode.BLOG_FILE_IO_FAILED);
        }
    }

    @Override
    public void delete(String path) {
        Path target = resolve(path);
        try {
            Files.deleteIfExists(target);
        } catch (IOException e) {
            log.error("delete content file failed: {}", path, e);
            throw new BizException(ErrorCode.BLOG_FILE_IO_FAILED);
        }
    }

    /**
     * 解析相对路径到绝对路径，并防目录穿越（拒绝 .. / 绝对路径逃逸根目录）。
     */
    private Path resolve(String path) {
        if (path == null || path.isBlank()) {
            throw new BizException(ErrorCode.BLOG_FILE_IO_FAILED, "文件路径非法");
        }
        Path target = root.resolve(path).normalize();
        if (!target.startsWith(root)) {
            throw new BizException(ErrorCode.BLOG_FILE_IO_FAILED, "文件路径非法");
        }
        return target;
    }
}
