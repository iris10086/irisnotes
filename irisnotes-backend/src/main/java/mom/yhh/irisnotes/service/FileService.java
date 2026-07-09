package mom.yhh.irisnotes.service;

import org.springframework.web.multipart.MultipartFile;

/**
 * 文件上传服务：保存上传文件到本地静态资源目录，返回可公开访问的 URL。
 * 二期可替换为 MinIO/S3 实现。
 */
public interface FileService {

    /**
     * 上传文件。
     *
     * @param file 上传的文件
     * @return 可访问的相对 URL，如 /static/2026/07/09/xxx.png
     */
    String upload(MultipartFile file);
}
