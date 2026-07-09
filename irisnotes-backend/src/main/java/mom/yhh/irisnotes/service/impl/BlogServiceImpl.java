package mom.yhh.irisnotes.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
import mom.yhh.irisnotes.service.BlogService;
import mom.yhh.irisnotes.service.ContentStorageService;
import mom.yhh.irisnotes.util.RedisKeys;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 博客服务实现。详细流程见 doc/blog-module-design.md。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class BlogServiceImpl implements BlogService {

    private static final int STATUS_DRAFT = 0;
    private static final int STATUS_PUBLISHED = 1;
    private static final int VISIBILITY_PRIVATE = 0;
    private static final int VISIBILITY_PUBLIC = 1;
    private static final int DELETED_NO = 0;
    private static final int RECENT_LIMIT = 10;
    private static final long DETAIL_CACHE_MINUTES = 30;

    private final BlogMapper blogMapper;
    private final ContentStorageService contentStorageService;
    private final RedisTemplate<String, Object> redisTemplate;

    @Override
    public Long create(Long authorId, CreateBlogReq req) {
        long ts = System.currentTimeMillis();
        String contentPath = authorId + "/draft-" + ts + ".md";
        contentStorageService.create(contentPath);

        LocalDateTime now = LocalDateTime.now();
        Blog blog = new Blog();
        blog.setTitle("");
        blog.setContentPath(contentPath);
        blog.setAuthorId(authorId);
        blog.setViewCount(0L);
        blog.setLikeCount(0L);
        blog.setCollectCount(0L);
        blog.setIsPublic(VISIBILITY_PRIVATE);
        blog.setStatus(STATUS_DRAFT);
        blog.setCreateTime(now);
        blog.setUpdateTime(now);
        blog.setDeleted(DELETED_NO);

        try {
            blogMapper.insert(blog);
        } catch (RuntimeException e) {
            log.error("insert blog failed, rollback content file: {}", contentPath, e);
            safeDeleteFile(contentPath);
            throw e;
        }
        return blog.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void fullUpdate(Long userId, UpdateBlogReq req) {
        Blog blog = loadOwnedBlog(req.getId(), userId);

        contentStorageService.write(blog.getContentPath(), req.getContent());

        Blog update = new Blog();
        update.setId(blog.getId());
        update.setAuthorId(userId);
        update.setTitle(req.getTitle());
        update.setSummary(extractSummary(req.getContent()));
        update.setCover(req.getCover());
        update.setCategoryId(req.getCategoryId());
        update.setUpdateTime(LocalDateTime.now());
        blogMapper.updateSelective(update);

        evictDetailCache(blog.getId());
    }

    @Override
    public void changeVisibility(Long userId, Long id, VisibilityReq req) {
        loadOwnedBlog(id, userId);
        blogMapper.updateVisibility(id, userId, req.getIsPublic(), LocalDateTime.now());
        evictDetailCache(id);
    }

    @Override
    public void publish(Long userId, Long id) {
        Blog blog = loadOwnedBlog(id, userId);
        if (Objects.equals(blog.getStatus(), STATUS_PUBLISHED)) {
            return;
        }
        blogMapper.updateStatus(id, userId, STATUS_PUBLISHED, LocalDateTime.now());
        evictDetailCache(id);
    }

    @Override
    public void delete(Long userId, Long id) {
        loadOwnedBlog(id, userId);
        blogMapper.logicDelete(id, userId, LocalDateTime.now());
        evictDetailCache(id);
    }

    @Override
    public BlogDetailResp getDetail(Long currentUserId, Long id) {
        Blog blog = blogMapper.selectById(id);
        if (blog == null) {
            throw new BizException(ErrorCode.BLOG_NOT_FOUND);
        }
        checkReadPermission(blog, currentUserId);

        blogMapper.incrementViewCount(id);

        String cacheKey = RedisKeys.blogDetail(id);
        Object cached = redisTemplate.opsForValue().get(cacheKey);
        BlogDetailResp resp;
        if (cached instanceof BlogDetailResp c) {
            resp = c;
        } else {
            String content = contentStorageService.read(blog.getContentPath());
            resp = toDetail(blog, content);
            redisTemplate.opsForValue().set(cacheKey, resp, DETAIL_CACHE_MINUTES, TimeUnit.MINUTES);
        }
        resp.setViewCount(blog.getViewCount() == null ? 1L : blog.getViewCount() + 1);
        return resp;
    }

    @Override
    public List<BlogSummaryResp> recent() {
        return blogMapper.selectRecent(RECENT_LIMIT).stream()
                .map(this::toSummary)
                .collect(Collectors.toList());
    }

    @Override
    public PageResp<BlogSummaryResp> listByAuthor(Long currentUserId, Long authorId, int page, int size) {
        boolean publicOnly = !Objects.equals(currentUserId, authorId);
        long total = blogMapper.countByAuthor(authorId, publicOnly);

        List<BlogSummaryResp> list;
        if (total == 0) {
            list = List.of();
        } else {
            int offset = (page - 1) * size;
            list = blogMapper.selectByAuthor(authorId, publicOnly, offset, size).stream()
                    .map(this::toSummary)
                    .collect(Collectors.toList());
        }
        return new PageResp<>(total, page, size, list);
    }

    /**
     * 归属校验三合一：存在 + 未删除 + 归属本人。
     * 不存在抛 2001，非本人抛 2003。
     */
    private Blog loadOwnedBlog(Long blogId, Long userId) {
        Blog blog = blogMapper.selectById(blogId);
        if (blog == null) {
            throw new BizException(ErrorCode.BLOG_NOT_FOUND);
        }
        if (!Objects.equals(blog.getAuthorId(), userId)) {
            throw new BizException(ErrorCode.BLOG_NO_PERMISSION);
        }
        return blog;
    }

    /**
     * 详情读取访问控制：公开且已发布任何人可看；私有/草稿仅作者本人可看。
     */
    private void checkReadPermission(Blog blog, Long currentUserId) {
        boolean publicPublished = Objects.equals(blog.getStatus(), STATUS_PUBLISHED)
                && Objects.equals(blog.getIsPublic(), VISIBILITY_PUBLIC);
        if (publicPublished) {
            return;
        }
        if (!Objects.equals(blog.getAuthorId(), currentUserId)) {
            throw new BizException(ErrorCode.BLOG_NO_PERMISSION);
        }
    }

    private void evictDetailCache(Long id) {
        redisTemplate.delete(RedisKeys.blogDetail(id));
    }

    private void safeDeleteFile(String contentPath) {
        try {
            contentStorageService.delete(contentPath);
        } catch (RuntimeException ex) {
            log.error("compensation delete content file failed: {}", contentPath, ex);
        }
    }

    private BlogDetailResp toDetail(Blog blog, String content) {
        BlogDetailResp resp = new BlogDetailResp();
        resp.setId(blog.getId());
        resp.setTitle(blog.getTitle());
        resp.setSummary(blog.getSummary());
        resp.setCover(blog.getCover());
        resp.setAuthorId(blog.getAuthorId());
        resp.setCategoryId(blog.getCategoryId());
        resp.setViewCount(blog.getViewCount());
        resp.setLikeCount(blog.getLikeCount());
        resp.setCollectCount(blog.getCollectCount());
        resp.setIsPublic(blog.getIsPublic());
        resp.setStatus(blog.getStatus());
        resp.setCreateTime(blog.getCreateTime());
        resp.setUpdateTime(blog.getUpdateTime());
        resp.setContent(content);
        return resp;
    }

    private BlogSummaryResp toSummary(Blog blog) {
        BlogSummaryResp resp = new BlogSummaryResp();
        resp.setId(blog.getId());
        resp.setTitle(blog.getTitle());
        resp.setSummary(blog.getSummary());
        resp.setCover(blog.getCover());
        resp.setAuthorId(blog.getAuthorId());
        resp.setViewCount(blog.getViewCount());
        resp.setLikeCount(blog.getLikeCount());
        resp.setIsPublic(blog.getIsPublic());
        resp.setStatus(blog.getStatus());
        resp.setCreateTime(blog.getCreateTime());
        return resp;
    }

    /**
     * 从 markdown 正文截取纯文本摘要（前 100 字符）。
     * 去除代码块/行内代码/链接/图片/标题标记/粗斜体/列表等格式符号，合并空白。
     */
    private String extractSummary(String content) {
        if (content == null || content.isBlank()) {
            return "";
        }
        String text = content
                .replaceAll("```[\\s\\S]*?```", " ")
                .replaceAll("`{1,2}[^`]*?`{1,2}", " ")
                .replaceAll("!\\[[^]]*]\\[[^]]*]", " ")
                .replaceAll("!\\[[^]]*]\\([^)]*\\)", " ")
                .replaceAll("\\[([^]]*)]\\([^)]*\\)", "$1")
                .replaceAll("\\[([^]]*)]\\[[^]]*]", "$1")
                .replaceAll("(?m)^#{1,6}\\s*", "")
                .replaceAll("(?m)^>\\s*", "")
                .replaceAll("[*_~]{2}([^*_~]+?)[*_~]{2}", "$1")
                .replaceAll("[*_~]{1}([^*_~]+?)[*_~]{1}", "$1")
                .replaceAll("(?m)^[-*+]\\s+", "")
                .replaceAll("(?m)^[-*_]{3,}\\s*$", " ")
                .replaceAll("\\n+", " ")
                .replaceAll("\\s{2,}", " ")
                .trim();
        return text.length() > 100 ? text.substring(0, 100) : text;
    }
}
