package mom.yhh.irisnotes.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import mom.yhh.irisnotes.common.Result;
import mom.yhh.irisnotes.common.UserContext;
import mom.yhh.irisnotes.dto.req.CreateBlogReq;
import mom.yhh.irisnotes.dto.req.UpdateBlogReq;
import mom.yhh.irisnotes.dto.req.VisibilityReq;
import mom.yhh.irisnotes.dto.resp.BlogDetailResp;
import mom.yhh.irisnotes.dto.resp.BlogSummaryResp;
import mom.yhh.irisnotes.dto.resp.PageResp;
import mom.yhh.irisnotes.service.BlogService;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 博客模块接口。详见 doc/blog-module-design.md。
 * 写操作（创建/更新/状态/删除）需登录，userId 取自 {@link UserContext}；
 * 读操作（详情/作者列表）鉴权视情况，未登录时 currentUserId 为 null，仅可见公开已发布内容。
 */
@Slf4j
@Validated
@RestController
@RequestMapping("/api/blog")
@RequiredArgsConstructor
public class BlogController {

    private final BlogService blogService;

    /**
     * 1. 创建博客（需登录）。仅需标题，创建 DB 条目 + 空正文文件。
     */
    @PostMapping
    public Result<Map<String, Long>> create(@Valid @RequestBody CreateBlogReq req) {
        Long id = blogService.create(UserContext.getUserId(), req);
        Map<String, Long> data = new HashMap<>(1);
        data.put("id", id);
        return Result.success(data);
    }

    /**
     * 2. 全量更新正文（需登录 + 归属）。正文覆盖写文件，元数据动态更新。
     */
    @PutMapping
    public Result<Void> fullUpdate(@Valid @RequestBody UpdateBlogReq req) {
        blogService.fullUpdate(UserContext.getUserId(), req);
        return Result.success();
    }

    /**
     * 3a. 修改可见性（需登录 + 归属）。
     */
    @PatchMapping("/{id}/visibility")
    public Result<Void> changeVisibility(
            @PathVariable @NotNull(message = "博客ID不能为空")
            @Positive(message = "博客ID非法") Long id,
            @Valid @RequestBody VisibilityReq req) {
        blogService.changeVisibility(UserContext.getUserId(), id, req);
        return Result.success();
    }

    /**
     * 3b. 提交草稿(发布)（需登录 + 归属）。status 0 -> 1。
     */
    @PatchMapping("/{id}/publish")
    public Result<Void> publish(
            @PathVariable @NotNull(message = "博客ID不能为空")
            @Positive(message = "博客ID非法") Long id) {
        blogService.publish(UserContext.getUserId(), id);
        return Result.success();
    }

    /**
     * 4. 删除博客（需登录 + 归属）。逻辑删除，正文文件保留。
     */
    @DeleteMapping("/{id}")
    public Result<Void> delete(
            @PathVariable @NotNull(message = "博客ID不能为空")
            @Positive(message = "博客ID非法") Long id) {
        blogService.delete(UserContext.getUserId(), id);
        return Result.success();
    }

    /**
     * 5. 查看博客详情（鉴权视情况）。公开已发布任何人可看，私有/草稿仅作者本人可看。
     */
    @GetMapping("/{id}")
    public Result<BlogDetailResp> getDetail(
            @PathVariable @NotNull(message = "博客ID不能为空")
            @Positive(message = "博客ID非法") Long id) {
        return Result.success(blogService.getDetail(UserContext.getUserId(), id));
    }

    /**
     * 6a. 首页最新10条公开已发布博客（摘要，不含正文）。
     */
    @GetMapping("/recent")
    public Result<List<BlogSummaryResp>> recent() {
        return Result.success(blogService.recent());
    }

    /**
     * 6b. 作者作品列表（分页，鉴权视情况）。本人可见全部，他人仅见公开已发布。
     */
    @GetMapping("/author/{authorId}")
    public Result<PageResp<BlogSummaryResp>> listByAuthor(
            @PathVariable @NotNull(message = "作者ID不能为空")
            @Positive(message = "作者ID非法") Long authorId,
            @RequestParam(defaultValue = "1") @Positive(message = "页码非法") int page,
            @RequestParam(defaultValue = "10") @Positive(message = "每页数量非法") int size) {
        return Result.success(blogService.listByAuthor(UserContext.getUserId(), authorId, page, size));
    }
}
