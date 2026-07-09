package mom.yhh.irisnotes.service;

/**
 * 正文内容存储抽象。一期本地文件实现，二期可换 MinIO/S3 仅换实现类。
 * 见 doc/blog-module-design.md 1.1。
 */
public interface ContentStorageService {

    /**
     * 创建空文件，返回相对路径。
     */
    String create(String path);

    /**
     * 读取全文。
     */
    String read(String path);

    /**
     * 全量覆盖写。
     */
    void write(String path, String content);

    /**
     * 删除文件（逻辑删除时可保留）。
     */
    void delete(String path);
}
