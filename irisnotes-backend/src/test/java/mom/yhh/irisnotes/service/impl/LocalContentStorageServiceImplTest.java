package mom.yhh.irisnotes.service.impl;

import mom.yhh.irisnotes.common.BizException;
import mom.yhh.irisnotes.common.ErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LocalContentStorageServiceImplTest {

    @TempDir
    Path tempDir;

    private LocalContentStorageServiceImpl storage;

    @BeforeEach
    void setUp() {
        storage = new LocalContentStorageServiceImpl(tempDir.toString());
    }

    @Test
    void create_makesEmptyFileAndReturnsPath() {
        String path = "10001/hello-1730880000000.md";

        String returned = storage.create(path);

        assertEquals(path, returned);
        assertTrue(Files.exists(tempDir.resolve(path)));
        assertEquals("", storage.read(path));
    }

    @Test
    void write_thenRead_roundTrip() {
        String path = "10001/post.md";
        storage.create(path);

        storage.write(path, "# 正文 markdown\n内容");

        assertEquals("# 正文 markdown\n内容", storage.read(path));
    }

    @Test
    void write_createsParentDirsIfMissing() {
        String path = "20002/nested/deep/post.md";

        storage.write(path, "hello");

        assertEquals("hello", storage.read(path));
    }

    @Test
    void write_overwritesExistingContent() {
        String path = "10001/post.md";
        storage.write(path, "old");

        storage.write(path, "new");

        assertEquals("new", storage.read(path));
    }

    @Test
    void read_nonExistentReturnsEmpty() {
        assertEquals("", storage.read("10001/ghost.md"));
    }

    @Test
    void delete_removesFile() {
        String path = "10001/post.md";
        storage.create(path);
        assertTrue(Files.exists(tempDir.resolve(path)));

        storage.delete(path);

        assertFalse(Files.exists(tempDir.resolve(path)));
    }

    @Test
    void delete_nonExistentDoesNotThrow() {
        storage.delete("10001/ghost.md");
    }

    @Test
    void resolve_rejectsPathTraversal() {
        BizException ex = assertThrows(BizException.class,
                () -> storage.write("../../etc/evil.md", "x"));
        assertEquals(ErrorCode.BLOG_FILE_IO_FAILED, ex.getErrorCode());
    }

    @Test
    void resolve_rejectsBlankPath() {
        BizException ex = assertThrows(BizException.class, () -> storage.read("  "));
        assertEquals(ErrorCode.BLOG_FILE_IO_FAILED, ex.getErrorCode());
    }
}
