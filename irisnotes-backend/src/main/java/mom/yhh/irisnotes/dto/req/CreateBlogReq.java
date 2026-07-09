package mom.yhh.irisnotes.dto.req;

import lombok.Data;

/**
 * 创建博客请求。无需参数，创建 DB 草稿条目 + 空正文文件。
 * 文件名使用随机名称；标题默认为空，可在后续全量更新时填写。
 * 见 doc/blog-module-design.md 2.1。
 */
@Data
public class CreateBlogReq {
}
