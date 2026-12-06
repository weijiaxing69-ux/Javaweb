package cn.edu.bjfu.senzhi.teaching.aop;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/** AOP 统计结果放在 application 作用域，供 JSP 页面展示。 */
public class TeachingAuditStats {
    private static final int MAX_RECENT = 5;
    private final AtomicLong total = new AtomicLong();
    private final AtomicLong failures = new AtomicLong();
    private final CopyOnWriteArrayList<String> recent = new CopyOnWriteArrayList<>();

    public void success(String line) {
        total.incrementAndGet();
        remember(line);
    }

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

    private synchronized void remember(String line) {
        recent.add(0, line);
        while (recent.size() > MAX_RECENT) {
            recent.remove(recent.size() - 1);
        }
    }
}
