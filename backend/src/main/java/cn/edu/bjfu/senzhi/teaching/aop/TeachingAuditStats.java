package cn.edu.bjfu.senzhi.teaching.aop;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * AOP 统计结果放在 application 作用域，供 JSP 页面展示。
 *
 * <p>total/failures 使用 AtomicLong 保证并发自增安全；
 * recent 使用 CopyOnWriteArrayList，读多写少，并在 remember 中加锁，
 * 保证“插入到头部、超过 5 条删除尾部”这组操作是原子的。</p>
 */
public class TeachingAuditStats {
    private static final int MAX_RECENT = 5;
    private final AtomicLong total = new AtomicLong();
    private final AtomicLong failures = new AtomicLong();
    private final CopyOnWriteArrayList<String> recent = new CopyOnWriteArrayList<>();

    /** 记录成功调用：总数 +1，并保留最近一条展示文本。 */
    public void success(String line) {
        total.incrementAndGet();
        remember(line);
    }

    /** 记录失败调用：总数和失败数都 +1。 */
    public void failure(String line) {
        total.incrementAndGet();
        failures.incrementAndGet();
        remember(line);
    }

    public long getTotal() {
        return total.get();
    }

    public long getFailures() {
        return failures.get();
    }

    public List<String> getRecent() {
        return List.copyOf(recent);
    }

    /** 只保留最近 5 条，最新的放在最前面。 */
    private synchronized void remember(String line) {
        recent.add(0, line);
        while (recent.size() > MAX_RECENT) {
            recent.remove(recent.size() - 1);
        }
    }
}
