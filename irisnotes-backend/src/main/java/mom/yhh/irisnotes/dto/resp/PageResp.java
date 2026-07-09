package mom.yhh.irisnotes.dto.resp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 通用分页响应结构。
 * 见 doc/blog-module-design.md 2.6b。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class PageResp<T> {

    private long total;
    private int page;
    private int size;
    private List<T> list;
}
