package mom.yhh.irisnotes.service;

import mom.yhh.irisnotes.dto.req.CreateBlogReq;
import mom.yhh.irisnotes.dto.req.UpdateBlogReq;
import mom.yhh.irisnotes.dto.req.VisibilityReq;
import mom.yhh.irisnotes.dto.resp.BlogDetailResp;
import mom.yhh.irisnotes.dto.resp.BlogSummaryResp;
import mom.yhh.irisnotes.dto.resp.PageResp;

import java.util.List;

/**
 * 博客服务。详细流程见 doc/blog-module-design.md。
 */
public interface BlogService {

    /**
     * 创建博客：生成 content_path、创建空正文文件、插入 t_blog（草稿+私有），返回新博客 ID。
     *
     * @param authorId 作者 ID（来自 JWT）
     * @param req      创建请求（标题）
     */
    Long create(Long authorId, CreateBlogReq req);

    /**
     * 全量更新正文：正文覆盖写文件，元数据动态更新（传了才更新）。
     *
     * @param userId 当前登录用户 ID（来自 JWT，用于归属校验）
     * @param req    更新请求
     */
    void fullUpdate(Long userId, UpdateBlogReq req);

    /**
     * 修改可见性（0 私有 / 1 公开）。
     *
     * @param userId 当前登录用户 ID（来自 JWT，用于归属校验）
     * @param id     博客 ID
     * @param req    可见性请求
     */
    void changeVisibility(Long userId, Long id, VisibilityReq req);

    /**
     * 提交草稿（发布）：status 0 -> 1，已发布则幂等返回。
     *
     * @param userId 当前登录用户 ID（来自 JWT，用于归属校验）
     * @param id     博客 ID
     */
    void publish(Long userId, Long id);

    /**
     * 逻辑删除博客（正文文件保留）。
     *
     * @param userId 当前登录用户 ID（来自 JWT，用于归属校验）
     * @param id     博客 ID
     */
    void delete(Long userId, Long id);

    /**
     * 查看博客详情（含正文）。访问控制：公开已发布任何人可看，私有/草稿仅作者本人可看。
     *
     * @param currentUserId 当前登录用户 ID（未登录为 null）
     * @param id            博客 ID
     */
    BlogDetailResp getDetail(Long currentUserId, Long id);

    /**
     * 首页最新 10 条公开已发布博客（摘要，不含正文）。
     */
    List<BlogSummaryResp> recent();

    /**
     * 作者作品列表（分页）。本人可见全部，他人仅见公开已发布。
     *
     * @param currentUserId 当前登录用户 ID（未登录为 null）
     * @param authorId      作者 ID
     * @param page          页码，从 1 开始
     * @param size          每页数量
     */
    PageResp<BlogSummaryResp> listByAuthor(Long currentUserId, Long authorId, int page, int size);
}
