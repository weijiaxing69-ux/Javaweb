package cn.edu.bjfu.senzhi.common.api;

import java.util.List;

/**
 * 强类型分页结果。
 *
 * <p>列表接口统一返回 {items,total,page,pageSize}，
 * 前端不用再猜测 Map 里有哪些字段。</p>
 */
public record PageResult<T>(List<T> items, long total, int page, int pageSize) {
    public static <T> PageResult<T> of(List<T> items, long total, int page, int pageSize) {
        return new PageResult<>(items, total, page, pageSize);
    }
}
