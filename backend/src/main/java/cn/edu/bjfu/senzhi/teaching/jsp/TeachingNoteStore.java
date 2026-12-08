package cn.edu.bjfu.senzhi.teaching.jsp;

import jakarta.servlet.ServletContext;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Component;

/**
 * 把演示备注保存在 ServletContext（application 作用域），重启后清空。
 *
 * <p>与 request、session 相比，application 作用域对整个 Web 应用只有一份，
 * 因此这里用 CopyOnWriteArrayList 保存列表、AtomicLong 生成 ID，
 * 并在修改时对列表加锁，避免多个浏览器并发新增时出现重复 ID 或丢数据。</p>
 */
@Component
public class TeachingNoteStore {
    private static final String NOTES_ATTR = "teachingNotes";
    private static final String SEQUENCE_ATTR = "teachingNoteSequence";
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    /** 演示用上限，防止内存被无限写入。 */
    public static final int MAX_NOTES = 100;

    /** 返回 application 作用域中的全部备注。 */
    public List<TeachingNote> list(ServletContext context) {
        return notes(context);
    }

    /** 按 ID 查找备注，找不到返回 Optional.empty()。 */
    public Optional<TeachingNote> find(ServletContext context, long id) {
        return notes(context).stream().filter(note -> note.getId() == id).findFirst();
    }

    /** 新建备注；达到上限时返回 empty，由 Controller 决定如何提示。 */
    public Optional<TeachingNote> create(ServletContext context, String title, String content, String author) {
        CopyOnWriteArrayList<TeachingNote> notes = notes(context);
        synchronized (notes) {
            if (notes.size() >= MAX_NOTES) {
                return Optional.empty();
            }
            TeachingNote note = new TeachingNote(
                    nextId(context), title, content, author.isBlank() ? "匿名" : author, now());
            notes.add(note);
            return Optional.of(note);
        }
    }

    /** 更新备注：创建新 JavaBean 替换旧对象，保持对象不可变。 */
    public Optional<TeachingNote> update(ServletContext context, long id, String title, String content, String author) {
        CopyOnWriteArrayList<TeachingNote> notes = notes(context);
        synchronized (notes) {
            for (int index = 0; index < notes.size(); index++) {
                if (notes.get(index).getId() == id) {
                    TeachingNote updated = new TeachingNote(id, title, content, author.isBlank() ? "匿名" : author, now());
                    notes.set(index, updated);
                    return Optional.of(updated);
                }
            }
            return Optional.empty();
        }
    }

    /** 删除备注，返回是否真的删除了记录。 */
    public boolean delete(ServletContext context, long id) {
        CopyOnWriteArrayList<TeachingNote> notes = notes(context);
        synchronized (notes) {
            return notes.removeIf(note -> note.getId() == id);
        }
    }

    /** 生成自增 ID；第一次使用时才创建 AtomicLong，并放在 application 作用域。 */
    private long nextId(ServletContext context) {
        Object value = context.getAttribute(SEQUENCE_ATTR);
        if (value instanceof AtomicLong sequence) {
            return sequence.getAndIncrement();
        }
        synchronized (context) {
            Object existing = context.getAttribute(SEQUENCE_ATTR);
            AtomicLong sequence = existing instanceof AtomicLong current ? current : new AtomicLong(3);
            context.setAttribute(SEQUENCE_ATTR, sequence);
            return sequence.getAndIncrement();
        }
    }

    /**
     * 读取 application 作用域中的列表；不存在时同步初始化两条示例数据。
     * 双重检查 + synchronized 保证并发首次访问时只创建一份列表。
     */
    @SuppressWarnings("unchecked")
    private CopyOnWriteArrayList<TeachingNote> notes(ServletContext context) {
        Object value = context.getAttribute(NOTES_ATTR);
        if (value instanceof CopyOnWriteArrayList<?>) {
            return (CopyOnWriteArrayList<TeachingNote>) value;
        }
        synchronized (context) {
            Object existing = context.getAttribute(NOTES_ATTR);
            if (existing instanceof CopyOnWriteArrayList<?>) {
                return (CopyOnWriteArrayList<TeachingNote>) existing;
            }
            CopyOnWriteArrayList<TeachingNote> created = new CopyOnWriteArrayList<>();
            created.add(new TeachingNote(1, "JSP 动态列表示例",
                    "这个列表来自 application 作用域，新增、编辑、删除后所有会话都能看到。", "课程示例", now()));
            created.add(new TeachingNote(2, "三种作用域",
                    "request 放本次请求的数据，session 放当前会话的数据，application 放整个应用共享的数据。", "课程示例", now()));
            context.setAttribute(NOTES_ATTR, created);
            context.setAttribute(SEQUENCE_ATTR, new AtomicLong(3));
            return created;
        }
    }

    private String now() {
        return LocalDateTime.now().format(TIME);
    }
}
