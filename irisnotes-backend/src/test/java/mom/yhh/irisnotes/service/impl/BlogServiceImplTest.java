package mom.yhh.irisnotes.service.impl;

import mom.yhh.irisnotes.common.BizException;
import mom.yhh.irisnotes.common.ErrorCode;
import mom.yhh.irisnotes.dto.req.CreateBlogReq;
import mom.yhh.irisnotes.dto.req.UpdateBlogReq;
import mom.yhh.irisnotes.dto.req.VisibilityReq;
import mom.yhh.irisnotes.dto.resp.BlogDetailResp;
import mom.yhh.irisnotes.dto.resp.BlogSummaryResp;
import mom.yhh.irisnotes.dto.resp.PageResp;
import mom.yhh.irisnotes.entity.Blog;
import mom.yhh.irisnotes.mapper.BlogMapper;
import mom.yhh.irisnotes.service.ContentStorageService;
import mom.yhh.irisnotes.util.RedisKeys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class BlogServiceImplTest {

    private static final long AUTHOR_ID = 10001L;
    private static final long OTHER_USER = 20002L;
    private static final long BLOG_ID = 5001L;

    @Mock
    private BlogMapper blogMapper;
    @Mock
    private ContentStorageService contentStorageService;
    @Mock
    private RedisTemplate<String, Object> redisTemplate;
    @Mock
    private ValueOperations<String, Object> valueOps;

    private BlogServiceImpl blogService;

    @BeforeEach
    void setUp() {
        blogService = new BlogServiceImpl(blogMapper, contentStorageService, redisTemplate);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
    }

    private Blog buildBlog() {
        Blog blog = new Blog();
        blog.setId(BLOG_ID);
        blog.setTitle("我的第一篇博客");
        blog.setSummary("摘要");
        blog.setCover("cover-url");
        blog.setContentPath("10001/hello-1730880000000.md");
        blog.setAuthorId(AUTHOR_ID);
        blog.setCategoryId(12L);
        blog.setViewCount(100L);
        blog.setLikeCount(10L);
        blog.setCollectCount(5L);
        blog.setIsPublic(1);
        blog.setStatus(1);
        blog.setCreateTime(LocalDateTime.now());
        blog.setUpdateTime(LocalDateTime.now());
        blog.setDeleted(0);
        return blog;
    }

    // ---------- create ----------

    @Test
    void create_success_draftPrivate_fileFirst() {
        CreateBlogReq req = new CreateBlogReq();
        when(contentStorageService.create(anyString())).thenAnswer(inv -> inv.getArgument(0));
        when(blogMapper.insert(any(Blog.class))).thenAnswer(inv -> {
            inv.getArgument(0, Blog.class).setId(BLOG_ID);
            return 1;
        });

        Long id = blogService.create(AUTHOR_ID, req);

        assertEquals(BLOG_ID, id);
        ArgumentCaptor<Blog> captor = ArgumentCaptor.forClass(Blog.class);
        verify(contentStorageService).create(anyString());
        verify(blogMapper).insert(captor.capture());
        Blog saved = captor.getValue();
        assertEquals("", saved.getTitle());
        assertEquals(0, saved.getStatus());
        assertEquals(0, saved.getIsPublic());
        assertEquals(0L, saved.getViewCount());
        assertEquals(AUTHOR_ID, saved.getAuthorId());
        assertTrue(saved.getContentPath().startsWith(AUTHOR_ID + "/"));
        assertTrue(saved.getContentPath().endsWith(".md"));
    }

    @Test
    void create_dbFails_compensatesFileDeletion() {
        CreateBlogReq req = new CreateBlogReq();
        when(contentStorageService.create(anyString())).thenAnswer(inv -> inv.getArgument(0));
        when(blogMapper.insert(any(Blog.class))).thenThrow(new RuntimeException("db down"));

        org.junit.jupiter.api.Assertions.assertThrows(RuntimeException.class,
                () -> blogService.create(AUTHOR_ID, req));

        verify(contentStorageService).delete(anyString());
    }

    // ---------- fullUpdate ----------

    @Test
    void fullUpdate_success_writesFileAndUpdatesMeta() {
        UpdateBlogReq req = new UpdateBlogReq();
        req.setId(BLOG_ID);
        req.setContent("# 新正文\n这是测试内容");
        req.setTitle("新标题");
        when(blogMapper.selectById(BLOG_ID)).thenReturn(buildBlog());

        blogService.fullUpdate(AUTHOR_ID, req);

        verify(contentStorageService).write("10001/hello-1730880000000.md", "# 新正文\n这是测试内容");
        ArgumentCaptor<Blog> captor = ArgumentCaptor.forClass(Blog.class);
        verify(blogMapper).updateSelective(captor.capture());
        Blog update = captor.getValue();
        assertEquals("新标题", update.getTitle());
        assertEquals("新正文 这是测试内容", update.getSummary());
        assertEquals(AUTHOR_ID, update.getAuthorId());
        verify(redisTemplate).delete(RedisKeys.blogDetail(BLOG_ID));
    }

    @Test
    void fullUpdate_notFound() {
        UpdateBlogReq req = new UpdateBlogReq();
        req.setId(BLOG_ID);
        req.setContent("x");
        when(blogMapper.selectById(BLOG_ID)).thenReturn(null);

        BizException ex = assertThrows(() -> blogService.fullUpdate(AUTHOR_ID, req));
        assertEquals(ErrorCode.BLOG_NOT_FOUND, ex.getErrorCode());
        verify(contentStorageService, never()).write(anyString(), anyString());
    }

    @Test
    void fullUpdate_noPermission() {
        UpdateBlogReq req = new UpdateBlogReq();
        req.setId(BLOG_ID);
        req.setContent("x");
        when(blogMapper.selectById(BLOG_ID)).thenReturn(buildBlog());

        BizException ex = assertThrows(() -> blogService.fullUpdate(OTHER_USER, req));
        assertEquals(ErrorCode.BLOG_NO_PERMISSION, ex.getErrorCode());
        verify(contentStorageService, never()).write(anyString(), anyString());
    }

    // ---------- extractSummary ----------

    @Test
    void extractSummary_stripsMarkdown() {
        UpdateBlogReq req = new UpdateBlogReq();
        req.setId(BLOG_ID);
        req.setContent("# 标题\n\n这是**粗体**和*斜体*，`代码`，[链接](url)。\n\n- 列表项\n- 另一项\n\n```\n代码块\n```\n\n正文结尾。");
        when(blogMapper.selectById(BLOG_ID)).thenReturn(buildBlog());

        blogService.fullUpdate(AUTHOR_ID, req);

        ArgumentCaptor<Blog> captor = ArgumentCaptor.forClass(Blog.class);
        verify(blogMapper).updateSelective(captor.capture());
        String summary = captor.getValue().getSummary();
        assertTrue(summary.contains("这是粗体和斜体"));
        assertTrue(summary.contains("链接"));
        assertTrue(summary.contains("列表项"));
        assertFalse(summary.contains("**"));
        assertFalse(summary.contains("```"));
        assertFalse(summary.contains("#"));
    }

    @Test
    void extractSummary_truncatesTo100Chars() {
        UpdateBlogReq req = new UpdateBlogReq();
        req.setId(BLOG_ID);
        req.setContent("A".repeat(500));
        when(blogMapper.selectById(BLOG_ID)).thenReturn(buildBlog());

        blogService.fullUpdate(AUTHOR_ID, req);

        ArgumentCaptor<Blog> captor = ArgumentCaptor.forClass(Blog.class);
        verify(blogMapper).updateSelective(captor.capture());
        assertEquals(100, captor.getValue().getSummary().length());
    }

    // ---------- changeVisibility ----------

    @Test
    void changeVisibility_success() {
        VisibilityReq req = new VisibilityReq();
        req.setIsPublic(1);
        when(blogMapper.selectById(BLOG_ID)).thenReturn(buildBlog());

        blogService.changeVisibility(AUTHOR_ID, BLOG_ID, req);

        verify(blogMapper).updateVisibility(eq(BLOG_ID), eq(AUTHOR_ID), eq(1), any(LocalDateTime.class));
        verify(redisTemplate).delete(RedisKeys.blogDetail(BLOG_ID));
    }

    @Test
    void changeVisibility_noPermission() {
        VisibilityReq req = new VisibilityReq();
        req.setIsPublic(1);
        when(blogMapper.selectById(BLOG_ID)).thenReturn(buildBlog());

        BizException ex = assertThrows(() -> blogService.changeVisibility(OTHER_USER, BLOG_ID, req));
        assertEquals(ErrorCode.BLOG_NO_PERMISSION, ex.getErrorCode());
        verify(blogMapper, never()).updateVisibility(anyLong(), anyLong(), any(), any());
    }

    // ---------- publish ----------

    @Test
    void publish_success_draftToPublished() {
        Blog draft = buildBlog();
        draft.setStatus(0);
        when(blogMapper.selectById(BLOG_ID)).thenReturn(draft);

        blogService.publish(AUTHOR_ID, BLOG_ID);

        verify(blogMapper).updateStatus(eq(BLOG_ID), eq(AUTHOR_ID), eq(1), any(LocalDateTime.class));
        verify(redisTemplate).delete(RedisKeys.blogDetail(BLOG_ID));
    }

    @Test
    void publish_alreadyPublished_idempotentNoop() {
        Blog published = buildBlog();
        published.setStatus(1);
        when(blogMapper.selectById(BLOG_ID)).thenReturn(published);

        blogService.publish(AUTHOR_ID, BLOG_ID);

        verify(blogMapper, never()).updateStatus(anyLong(), anyLong(), any(), any());
    }

    @Test
    void publish_noPermission() {
        Blog draft = buildBlog();
        draft.setStatus(0);
        when(blogMapper.selectById(BLOG_ID)).thenReturn(draft);

        BizException ex = assertThrows(() -> blogService.publish(OTHER_USER, BLOG_ID));
        assertEquals(ErrorCode.BLOG_NO_PERMISSION, ex.getErrorCode());
        verify(blogMapper, never()).updateStatus(anyLong(), anyLong(), any(), any());
    }

    // ---------- delete ----------

    @Test
    void delete_success() {
        when(blogMapper.selectById(BLOG_ID)).thenReturn(buildBlog());

        blogService.delete(AUTHOR_ID, BLOG_ID);

        verify(blogMapper).logicDelete(eq(BLOG_ID), eq(AUTHOR_ID), any(LocalDateTime.class));
        verify(redisTemplate).delete(RedisKeys.blogDetail(BLOG_ID));
    }

    @Test
    void delete_notFound() {
        when(blogMapper.selectById(BLOG_ID)).thenReturn(null);

        BizException ex = assertThrows(() -> blogService.delete(AUTHOR_ID, BLOG_ID));
        assertEquals(ErrorCode.BLOG_NOT_FOUND, ex.getErrorCode());
        verify(blogMapper, never()).logicDelete(anyLong(), anyLong(), any());
    }

    // ---------- getDetail ----------

    @Test
    void getDetail_publicPublished_anonymousAllowed_cacheMiss() {
        when(blogMapper.selectById(BLOG_ID)).thenReturn(buildBlog());
        when(valueOps.get(RedisKeys.blogDetail(BLOG_ID))).thenReturn(null);
        when(contentStorageService.read("10001/hello-1730880000000.md")).thenReturn("# 正文");

        BlogDetailResp resp = blogService.getDetail(null, BLOG_ID);

        assertEquals(BLOG_ID, resp.getId());
        assertEquals("# 正文", resp.getContent());
        assertEquals(101L, resp.getViewCount());
        verify(blogMapper).incrementViewCount(BLOG_ID);
        verify(valueOps).set(eq(RedisKeys.blogDetail(BLOG_ID)), any(BlogDetailResp.class),
                eq(30L), eq(TimeUnit.MINUTES));
    }

    @Test
    void getDetail_cacheHit_skipsFileRead() {
        Blog blog = buildBlog();
        when(blogMapper.selectById(BLOG_ID)).thenReturn(blog);
        BlogDetailResp cached = new BlogDetailResp();
        cached.setId(BLOG_ID);
        cached.setContent("cached content");
        when(valueOps.get(RedisKeys.blogDetail(BLOG_ID))).thenReturn(cached);

        BlogDetailResp resp = blogService.getDetail(null, BLOG_ID);

        assertEquals("cached content", resp.getContent());
        verify(contentStorageService, never()).read(anyString());
        verify(blogMapper).incrementViewCount(BLOG_ID);
    }

    @Test
    void getDetail_notFound() {
        when(blogMapper.selectById(BLOG_ID)).thenReturn(null);

        BizException ex = assertThrows(() -> blogService.getDetail(AUTHOR_ID, BLOG_ID));
        assertEquals(ErrorCode.BLOG_NOT_FOUND, ex.getErrorCode());
    }

    @Test
    void getDetail_draft_anonymousDenied() {
        Blog draft = buildBlog();
        draft.setStatus(0);
        when(blogMapper.selectById(BLOG_ID)).thenReturn(draft);

        BizException ex = assertThrows(() -> blogService.getDetail(null, BLOG_ID));
        assertEquals(ErrorCode.BLOG_NO_PERMISSION, ex.getErrorCode());
        verify(blogMapper, never()).incrementViewCount(anyLong());
    }

    @Test
    void getDetail_private_otherUserDenied() {
        Blog priv = buildBlog();
        priv.setIsPublic(0);
        when(blogMapper.selectById(BLOG_ID)).thenReturn(priv);

        BizException ex = assertThrows(() -> blogService.getDetail(OTHER_USER, BLOG_ID));
        assertEquals(ErrorCode.BLOG_NO_PERMISSION, ex.getErrorCode());
    }

    @Test
    void getDetail_private_ownerAllowed() {
        Blog priv = buildBlog();
        priv.setIsPublic(0);
        priv.setStatus(0);
        when(blogMapper.selectById(BLOG_ID)).thenReturn(priv);
        when(valueOps.get(RedisKeys.blogDetail(BLOG_ID))).thenReturn(null);
        when(contentStorageService.read(anyString())).thenReturn("draft body");

        BlogDetailResp resp = blogService.getDetail(AUTHOR_ID, BLOG_ID);

        assertEquals("draft body", resp.getContent());
        verify(blogMapper).incrementViewCount(BLOG_ID);
    }

    // ---------- recent ----------

    @Test
    void recent_returnsSummaries() {
        when(blogMapper.selectRecent(10)).thenReturn(List.of(buildBlog()));

        List<BlogSummaryResp> list = blogService.recent();

        assertEquals(1, list.size());
        assertEquals(BLOG_ID, list.get(0).getId());
        assertEquals("摘要", list.get(0).getSummary());
        assertEquals(1, list.get(0).getStatus());
        assertEquals(1, list.get(0).getIsPublic());
    }

    // ---------- listByAuthor ----------

    @Test
    void listByAuthor_otherUser_publicOnly() {
        when(blogMapper.countByAuthor(AUTHOR_ID, true)).thenReturn(23L);
        when(blogMapper.selectByAuthor(AUTHOR_ID, true, 0, 10)).thenReturn(List.of(buildBlog()));

        PageResp<BlogSummaryResp> page = blogService.listByAuthor(OTHER_USER, AUTHOR_ID, 1, 10);

        assertEquals(23L, page.getTotal());
        assertEquals(1, page.getPage());
        assertEquals(10, page.getSize());
        assertEquals(1, page.getList().size());
        verify(blogMapper).selectByAuthor(AUTHOR_ID, true, 0, 10);
    }

    @Test
    void listByAuthor_owner_includesAll() {
        when(blogMapper.countByAuthor(AUTHOR_ID, false)).thenReturn(5L);
        when(blogMapper.selectByAuthor(AUTHOR_ID, false, 10, 10)).thenReturn(List.of(buildBlog()));

        PageResp<BlogSummaryResp> page = blogService.listByAuthor(AUTHOR_ID, AUTHOR_ID, 2, 10);

        assertEquals(5L, page.getTotal());
        verify(blogMapper).selectByAuthor(AUTHOR_ID, false, 10, 10);
    }

    @Test
    void listByAuthor_emptyTotal_skipsQuery() {
        when(blogMapper.countByAuthor(AUTHOR_ID, true)).thenReturn(0L);

        PageResp<BlogSummaryResp> page = blogService.listByAuthor(OTHER_USER, AUTHOR_ID, 1, 10);

        assertEquals(0L, page.getTotal());
        assertTrue(page.getList().isEmpty());
        verify(blogMapper, never()).selectByAuthor(anyLong(), org.mockito.ArgumentMatchers.anyBoolean(),
                org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyInt());
    }

    private static BizException assertThrows(org.junit.jupiter.api.function.Executable executable) {
        return org.junit.jupiter.api.Assertions.assertThrows(BizException.class, executable);
    }
}
