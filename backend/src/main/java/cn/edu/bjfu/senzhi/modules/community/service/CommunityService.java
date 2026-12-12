package cn.edu.bjfu.senzhi.modules.community.service;

import cn.edu.bjfu.senzhi.common.audit.OperationAuditService;
import cn.edu.bjfu.senzhi.common.notification.NotificationService;
import cn.edu.bjfu.senzhi.modules.community.mapper.CommunityMapper;
import cn.edu.bjfu.senzhi.modules.community.mapper.CommunitySql;
import cn.edu.bjfu.senzhi.modules.community.service.CommunityIdentity.Actor;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** 社区与专家服务。帖子版本、审核、点赞、举报、专家申请/问题/答复/复核的状态机与事务。 */
@Service
@ConditionalOnProperty(name="senzhi.community.enabled", havingValue="true")
public class CommunityService {

    public static final Map<String,String> RESOURCES = Map.ofEntries(
        Map.entry("posts","post"), Map.entry("revisions","post_revision"),
        Map.entry("comments","comment"), Map.entry("likes","post_like"),
        Map.entry("reports","report"), Map.entry("content-reviews","content_review"),
        Map.entry("expert-applications","expert_application"), Map.entry("experts","expert_profile"),
        Map.entry("expert-questions","expert_question"), Map.entry("expert-messages","expert_message"),
        Map.entry("verifications","verification"));

    /** 热度排序时一次性取回全部匹配行做内存精确排序的上限（远超课程规模，避免截断）。 */
    private static final int ALL_ROWS = Integer.MAX_VALUE;

    private final CommunityMapper db;
    private final ObjectMapper json;
    private final TransactionTemplate transactions;
    private final OperationAuditService auditService;
    private final NotificationService notifications;

    // —— 内容治理缓存：敏感词 AC 自动机及其等级映射，懒加载 + 可手动刷新 ——
    private volatile SensitiveWordFilter sensitiveFilter;
    private volatile Map<String,String> sensitiveLevel = Map.of();

    public CommunityService(CommunityMapper db, ObjectMapper json, TransactionTemplate transactions,
                            OperationAuditService auditService, NotificationService notifications) {
        this.db = db; this.json = json; this.transactions = transactions;
        this.auditService = auditService; this.notifications = notifications;
    }

    // ============ 基础工具 ============

    public String table(String resource) {
        String t = RESOURCES.get(resource);
        if (t == null) throw new CommunityException(404, "资源不存在");
        return t;
    }
    public static long id(Object value) {
        try { long n = Long.parseLong(String.valueOf(value)); if (n < 1) throw new NumberFormatException(); return n; }
        catch (Exception ex) { throw CommunityException.bad("业务编号必须为正整数"); }
    }
    static boolean soft(String table) { return CommunitySql.COLUMNS.get(table).contains("deleted_at"); }
    Map<String,Object> raw(String table, long id) {
        List<Map<String,Object>> rows = db.select(table, "id=#{args.id}" + (soft(table) ? " AND deleted_at IS NULL" : ""), Map.of("id", id), 1, 0);
        if (rows.isEmpty()) throw new CommunityException(404, "记录不存在或已删除");
        return rows.get(0);
    }
    String camel(String snake) {
        StringBuilder b = new StringBuilder(); boolean up = false;
        for (char c : snake.toCharArray()) { if (c == '_') up = true; else { b.append(up ? Character.toUpperCase(c) : c); up = false; } }
        return b.toString();
    }
    public String encode(Object v) { try { return v instanceof String s ? s : json.writeValueAsString(v); } catch (Exception ex) { throw CommunityException.bad("JSON格式错误"); } }
    Map<String,Object> output(Map<String,Object> row) {
        Map<String,Object> result = new LinkedHashMap<>();
        row.forEach((k, v) -> { Object value = v;
            if (value != null) {
                if (k.equals("id") || k.endsWith("_id")) value = value.toString();
                else if (value instanceof Timestamp t) value = t.toLocalDateTime().atOffset(ZoneOffset.ofHours(8)).toString();
                else if (value instanceof LocalDateTime t) value = t.atOffset(ZoneOffset.ofHours(8)).toString();
                else if (value instanceof java.sql.Date d) value = d.toLocalDate().toString();
            }
            result.put(camel(k), value); });
        return result;
    }
    int integer(String v, int min, int max) {
        try { int i = Integer.parseInt(v); if (i < min || i > max) throw new NumberFormatException(); return i; }
        catch (Exception ex) { throw CommunityException.bad("分页参数超出范围"); }
    }
    long number(Object v) { return v == null ? 0L : ((Number) v).longValue(); }
    // MySQL TINYINT(1) may be returned as Boolean or Number by the JDBC driver.
    static boolean activeFlag(Object value) {
        if (value instanceof Boolean flag) return flag;
        return value instanceof Number flag && flag.intValue() == 1;
    }
    /** 统一分页解析：page/size 校验 + 越界回退到最后一页 + offset。 */
    record Paging(int page, int size, int valid, int offset) {}
    Paging page(Map<String,String> query, long total) {
        int page = integer(query.getOrDefault("page", "1"), 1, 1000000);
        int size = integer(query.getOrDefault("pageSize", "20"), 1, 100);
        int valid = (int) Math.min(page, Math.max(1, (total + size - 1) / size));
        return new Paging(page, size, valid, (valid - 1) * size);
    }

    // ============ 审计与通知 ============

    void audit(Actor a, String table, long key, Map<String,Object> before, Map<String,Object> after, String action, String reason) {
        Map<String,Object> h = new HashMap<>();
        h.put("type", table.toUpperCase(Locale.ROOT)); h.put("id", key); h.put("actor", a.id()); h.put("role", a.role());
        h.put("before", before == null ? null : before.get("status")); h.put("after", after == null ? null : after.get("status"));
        h.put("reason", reason); h.put("oldJson", before == null ? null : encode(before)); h.put("newJson", after == null ? null : encode(after));
        db.history(h);
        auditService.success(a.id(), a.role(), action, table.toUpperCase(Locale.ROOT), key, Map.of("reason", reason));
    }

    // ============ 内容治理（论文支撑：AC 自动机 / SimHash / Wilson 下界） ============

    /** 懒加载敏感词 AC 自动机（双检锁）。词库首次使用时从 sensitive_word 表装载。 */
    private SensitiveWordFilter filter() {
        SensitiveWordFilter f = sensitiveFilter;
        if (f == null) {
            synchronized (this) {
                f = sensitiveFilter;
                if (f == null) {
                    Map<String,String> levels = new HashMap<>();
                    List<String> words = new ArrayList<>();
                    for (var w : db.sensitiveWords()) {
                        String word = String.valueOf(w.get("word"));
                        String level = String.valueOf(w.getOrDefault("level", "REVIEW"));
                        levels.put(word, level);
                        words.add(word);
                    }
                    sensitiveLevel = levels;
                    f = new SensitiveWordFilter(words);
                    sensitiveFilter = f;
                }
            }
        }
        return f;
    }

    /** 手动刷新敏感词库（仅管理员，重建 AC 自动机）。 */
    public synchronized void reloadSensitiveWords(Actor actor) {
        if (!actor.admin()) throw new CommunityException(403, "仅管理员可刷新敏感词库");
        sensitiveFilter = null;
        sensitiveLevel = Map.of();
    }

    /** 敏感词等级；未知词默认 REVIEW（只提示不拦截），避免误伤。 */
    private String levelOf(String word) {
        return sensitiveLevel.getOrDefault(word, "REVIEW");
    }

    /**
     * 对若干文本片段做敏感词扫描。任意 BLOCK 级命中直接抛 400 拒绝；
     * REVIEW 级命中收集去重后返回，供前端提示与审核参考。
     */
    private List<String> filterSensitive(String field, String... texts) {
        List<String> hits = new ArrayList<>();
        for (String t : texts) {
            if (t == null || t.isBlank()) continue;
            for (String word : filter().scan(t)) {
                if ("BLOCK".equals(levelOf(word))) throw CommunityException.bad(field + " 包含违规内容，请修改后重试");
                hits.add(word);
            }
        }
        return hits.stream().distinct().toList();
    }

    /** 计算给定文本的 SimHash 指纹，并检索与之近似重复的已公开帖子（汉明距离 ≤ k）。 */
    private List<Map<String,Object>> similarPosts(long selfId, String title, String body) {
        long hash = SimHash.fingerprint((title == null ? "" : title) + "\n" + (body == null ? "" : body));
        if (hash == 0L) return List.of();
        List<Map<String,Object>> result = new ArrayList<>();
        for (var cand : db.publishedSimhashes(selfId)) {
            long other = number(cand.get("simhash"));
            int distance = SimHash.hamming(hash, other);
            if (distance <= SimHash.DEFAULT_MAX_DISTANCE) {
                result.add(Map.of("id", Long.toString(id(cand.get("id"))),
                    "title", cand.get("title") == null ? "" : cand.get("title"),
                    "distance", distance));
            }
        }
        return result;
    }

    // ============ 帖子 ============

    @Transactional
    public Map<String,Object> createPost(Actor actor, Map<String,Object> body) {
        String category = str(body, "category", "");
        if (!Set.of("NOTE","SCIENCE","IDENTIFICATION").contains(category)) throw CommunityException.bad("帖子分类无效");
        // 先取标题/正文并做敏感词治理，避免非法内容先落库
        String title = str(body, "title", "", 200).trim();
        String text = str(body, "body", "", 10000);
        if (title.isBlank()) throw CommunityException.bad("缺少标题");
        List<String> sensitiveHits = filterSensitive("帖子", title, text);
        Map<String,Object> post = new LinkedHashMap<>();
        post.put("author_id", actor.id()); post.put("category", category);
        if (body.get("observationId") != null) { long oid = id(body.get("observationId")); var observation=db.observation(oid); if (observation == null||id(observation.get("recorder_id"))!=actor.id()) throw CommunityException.bad("只能关联本人的观察"); post.put("observation_id", oid); }
        post.put("status", "DRAFT");
        db.insert("post", post);
        long postId = id(post.get("id"));
        // 创建首个版本（草稿）
        Map<String,Object> rev = new LinkedHashMap<>();
        rev.put("post_id", postId); rev.put("revision_no", 1);
        rev.put("title", title); rev.put("body", text);
        db.insert("post_revision", rev);
        audit(actor, "post", postId, null, post, "CREATE_POST", "创建帖子草稿");
        var result = presentPost(actor, postId);
        if (!sensitiveHits.isEmpty()) result.put("sensitiveHits", sensitiveHits);
        return result;
    }

    @Transactional
    public Map<String,Object> updatePost(Actor actor, long postId, Map<String,Object> body) {
        var post = db.lockPost(postId);
        if (post == null) throw new CommunityException(404, "帖子不存在");
        if (id(post.get("author_id")) != actor.id()) throw new CommunityException(403, "仅作者可编辑");
        // 修改公开帖：新建待审版本，不覆盖公开版本
        String title = str(body, "title", "", 200).trim();
        String text = str(body, "body", "", 10000);
        if (title.isBlank()) throw CommunityException.bad("缺少标题");
        List<String> sensitiveHits = filterSensitive("帖子", title, text);
        Map<String,Object> rev = new LinkedHashMap<>();
        rev.put("post_id", postId);
        rev.put("revision_no", (int) db.revisionCount(postId) + 1);
        rev.put("title", title);
        rev.put("body", text);
        rev.put("status", "DRAFT");
        db.insert("post_revision", rev);
        audit(actor, "post", postId, post, post, "UPDATE_POST", "提交新版本，待重新审核");
        var result = presentPost(actor, postId);
        if (!sensitiveHits.isEmpty()) result.put("sensitiveHits", sensitiveHits);
        return result;
    }

    /** 提交审核：将最新草稿版本置为 PENDING，帖子进入 PENDING；同时落 SimHash 指纹并做近似重复检测。 */
    @Transactional
    public Map<String,Object> submitPost(Actor actor, long postId) {
        var post = db.lockPost(postId);
        if (post == null) throw new CommunityException(404, "帖子不存在");
        if (id(post.get("author_id")) != actor.id()) throw new CommunityException(403, "仅作者可提交");
        var revs = db.select("post_revision", "post_id=#{args.id}", Map.of("id", postId), 1, 0);
        if (revs.isEmpty()) throw CommunityException.bad("帖子没有内容版本");
        var latest = revs.get(0);
        long latestRevId = id(latest.get("id"));
        // 计算最新版本正文的 SimHash 指纹，供后续近似重复检测（Charikar 2002）
        long simhash = SimHash.fingerprint(String.valueOf(latest.get("title")) + "\n" + String.valueOf(latest.get("body")));
        db.update("post_revision", latestRevId, Map.of("status", "PENDING"));
        Map<String,Object> postPatch = new LinkedHashMap<>();
        postPatch.put("status", "PENDING");
        if (simhash != 0L) postPatch.put("simhash", simhash);
        db.update("post", postId, postPatch);
        Map<String,Object> after = new LinkedHashMap<>();
        after.put("status", "PENDING");
        audit(actor, "post", postId, post, after, "SUBMIT_POST", "提交审核");
        var result = presentPost(actor, postId);
        // 近似重复提示（非阻断，仅供作者/审核参考，避免误判造成真实“误差”）
        List<Map<String,Object>> similar = similarPosts(postId, String.valueOf(latest.get("title")), String.valueOf(latest.get("body")));
        if (!similar.isEmpty()) result.put("similarPosts", similar);
        return result;
    }

    public Map<String,Object> presentPost(Actor actor, long postId) {
        var post = db.post(postId);
        if (post == null) throw new CommunityException(404, "帖子不存在");
        // 游客/非作者仅见已公开；作者或管理员可见全部
        String status = String.valueOf(post.get("status"));
        if (!"PUBLISHED".equals(status) && id(post.get("author_id")) != actor.id() && !actor.admin())
            throw new CommunityException(403, "帖子尚未公开");
        var result = output(post);
        // 公开页显示当前公开版本；作者/管理员显示最新版本
        Long pubRevId = post.get("published_revision_id") == null ? null : id(post.get("published_revision_id"));
        Map<String,Object> shown;
        if (pubRevId != null && "PUBLISHED".equals(status)) shown = db.revision(pubRevId);
        else { var revs = db.select("post_revision", "post_id=#{args.id}", Map.of("id", postId), 1, 0); shown = revs.isEmpty() ? null : revs.get(0); }
        if (shown != null) { result.put("title", shown.get("title")); result.put("body", shown.get("body")); }
        result.put("likeCount", db.likeCount(postId));
        result.put("commentCount", db.commentCount(postId));
        // 当前用户是否已点赞（供前端初始化点赞按钮状态，避免重复点赞冲突）
        var likeRow = db.like(postId, actor.id());
        result.put("liked", likeRow != null && activeFlag(likeRow.get("is_active")));
        // 当前用户是否作者（供前端精确渲染编辑/删除/举报等归属按钮）
        result.put("mine", id(post.get("author_id")) == actor.id());
        return result;
    }

    public Map<String,Object> listPosts(Actor actor, Map<String,String> query) {
        boolean showAll = actor.admin();
        // 公开列表：游客/普通用户只看到 PUBLISHED；作者可另查自己的
        String where = showAll ? "deleted_at IS NULL" : "(deleted_at IS NULL AND (status='PUBLISHED' OR author_id=#{args.self}))";
        Map<String,Object> args = new HashMap<>(); args.put("self", actor.id());
        if (query.containsKey("category") && !query.get("category").isBlank()) { where += " AND category=#{args.category}"; args.put("category", query.get("category")); }
        if (query.containsKey("authorId") && !query.get("authorId").isBlank()) { where += " AND author_id=#{args.authorId}"; args.put("authorId", id(query.get("authorId"))); }
        if (query.containsKey("keyword") && !query.get("keyword").isBlank()) {
            where += " AND id IN (SELECT post_id FROM post_revision WHERE title LIKE #{args.keyword})";
            args.put("keyword", "%" + query.get("keyword") + "%");
        }
        // mine=true：只看自己发布的帖子（含草稿/待审/退回等非公开状态）
        if ("true".equalsIgnoreCase(query.getOrDefault("mine", ""))) where += " AND author_id=#{args.self}";
        long total = db.count("post", where, args);
        var p = page(query, total);
        boolean hot = "hot".equalsIgnoreCase(query.getOrDefault("sort", ""));
        var rows = hot
            ? db.selectPostSummaries(where, args, ALL_ROWS, 0)
            : db.selectPostSummaries(where, args, p.size(), p.offset());
        // 标题/点赞数/评论数已由聚合查询一条 SQL 返回（消除逐行 N+1）
        var items = rows.stream().map(r -> { var rr = output(r);
            long likes = number(r.get("like_count")); long comments = number(r.get("comment_count"));
            rr.put("likeCount", likes);
            rr.put("commentCount", comments);
            rr.put("hotScore", Wilson.hotScore(likes, comments)); // Wilson 95% 下界，小样本稳健热度分
            return rr; }).toList();
        // sort=hot：按 Wilson 下界降序（并列按发布时间倒序）后内存分页，保证全局精确排序
        if (hot) {
            items = items.stream()
                .sorted(Comparator.comparingDouble((Map<String,Object> r) -> ((Number) r.get("hotScore")).doubleValue()).reversed()
                    .thenComparing(r -> String.valueOf(r.getOrDefault("publishedAt", "")), Comparator.reverseOrder()))
                .toList();
            int from = Math.min(p.offset(), items.size());
            int to = Math.min(from + p.size(), items.size());
            items = items.subList(from, to);
        }
        return Map.of("items", items, "total", total, "page", p.valid(), "pageSize", p.size());
    }

    // ============ 评论 ============

    @Transactional
    public Map<String,Object> createComment(Actor actor, long postId, Map<String,Object> body) {
        var post = db.post(postId);
        if (post == null || !"PUBLISHED".equals(String.valueOf(post.get("status")))) throw new CommunityException(409, "帖子未公开，无法评论");
        String content = str(body, "content", "", 5000).trim();
        if (content.isBlank()) throw CommunityException.bad("评论内容不能为空");
        List<String> sensitiveHits = filterSensitive("评论", content);
        Map<String,Object> row = new LinkedHashMap<>();
        row.put("post_id", postId); row.put("author_id", actor.id()); row.put("content", content); row.put("status", "VISIBLE");
        db.insert("comment", row);
        long cid = id(row.get("id"));
        audit(actor, "comment", cid, null, row, "CREATE_COMMENT", "发表评论");
        var result = output(raw("comment", cid));
        if (!sensitiveHits.isEmpty()) result.put("sensitiveHits", sensitiveHits);
        return result;
    }

    public Map<String,Object> listComments(Actor actor, long postId, Map<String,String> query) {
        var post = db.post(postId);
        if (post == null) throw new CommunityException(404, "帖子不存在");
        checkRead(actor,"post",post);
        String where = "post_id=#{args.postId} AND deleted_at IS NULL AND status='VISIBLE'";
        Map<String,Object> args = new HashMap<>(); args.put("postId", postId);
        long total = db.count("comment", where, args);
        var p = page(query, total);
        var rows = db.select("comment", where, args, p.size(), p.offset());
        // 批量取评论人显示名，避免逐条查询；同时标注是否本人以便渲染删除按钮。
        List<Long> authorIds = rows.stream().map(r -> id(r.get("author_id"))).distinct().toList();
        Map<Long, String> authorNames = new HashMap<>();
        if (!authorIds.isEmpty()) {
            for (var user : db.usersByIds(authorIds)) {
                authorNames.put(id(user.get("id")), String.valueOf(user.get("display_name")));
            }
        }
        var items = rows.stream().map(r -> {
            var rr = output(r);
            rr.put("mine", id(r.get("author_id")) == actor.id());
            rr.put("authorName", authorNames.getOrDefault(id(r.get("author_id")), "用户" + r.get("author_id")));
            return rr;
        }).toList();
        return Map.of("items", items, "total", total, "page", p.valid(), "pageSize", p.size());
    }

    // ============ 点赞 ============

    @Transactional
    public Map<String,Object> like(Actor actor, long postId, boolean like) {
        var post = db.post(postId);
        if (post == null || !"PUBLISHED".equals(String.valueOf(post.get("status")))) throw new CommunityException(409, "帖子未公开");
        var existing = db.like(postId, actor.id());
        if (existing == null) {
            if (!like) throw CommunityException.conflict("尚未点赞");
            Map<String,Object> row = new LinkedHashMap<>();
            row.put("post_id", postId); row.put("user_id", actor.id()); row.put("is_active", 1);
            db.insert("post_like", row);
            audit(actor, "post_like", id(row.get("id")), null, row, "LIKE", "点赞");
        } else {
            long lid = id(existing.get("id"));
            boolean current = activeFlag(existing.get("is_active"));
            if (current == like) throw CommunityException.conflict(like ? "已点赞" : "未点赞");
            db.update("post_like", lid, Map.of("is_active", like ? 1 : 0));
            audit(actor, "post_like", lid, existing, Map.of("is_active", like ? 1 : 0), like ? "LIKE" : "UNLIKE", like ? "点赞" : "取消点赞");
        }
        return Map.of("postId", String.valueOf(postId), "liked", like, "likeCount", db.likeCount(postId));
    }

    // ============ 举报 ============

    @Transactional
    public Map<String,Object> createReport(Actor actor, Map<String,Object> body) {
        boolean hasPost = body.get("postId") != null;
        boolean hasComment = body.get("commentId") != null;
        if (hasPost == hasComment) throw CommunityException.bad("必须且只能指定 postId 或 commentId 其一");
        String reason = str(body, "reason", "", 1000).trim();
        if (reason.isBlank()) throw CommunityException.bad("举报原因不能为空");
        Map<String,Object> row = new LinkedHashMap<>();
        row.put("reporter_id", actor.id()); row.put("reason", reason); row.put("status", "PENDING");
        if (hasPost) row.put("post_id", id(body.get("postId")));
        else row.put("comment_id", id(body.get("commentId")));
        db.insert("report", row);
        long rid = id(row.get("id"));
        audit(actor, "report", rid, null, row, "CREATE_REPORT", "提交举报");
        return output(raw("report", rid));
    }

    @Transactional
    public Map<String,Object> resolveReport(Actor actor, long reportId, Map<String,Object> body) {
        if (!actor.admin()) throw new CommunityException(403, "仅管理员可处理举报");
        var report = raw("report", reportId);
        if (!"PENDING".equals(String.valueOf(report.get("status")))) throw CommunityException.conflict("举报已处理");
        String decision = str(body, "decision", "");
        if (!Set.of("RESOLVED","REJECTED").contains(decision)) throw CommunityException.bad("处理结果无效");
        String note = str(body, "note", "", 1000);
        Map<String,Object> after = new LinkedHashMap<>(report);
        after.put("status", decision); after.put("handled_by", actor.id()); after.put("handle_note", note);
        db.update("report", reportId, Map.of("status", decision, "handled_by", actor.id(), "handle_note", note));
        audit(actor, "report", reportId, report, after, "RESOLVE_REPORT", "处理举报：" + decision);
        return output(raw("report", reportId));
    }

    // ============ 内容审核 ============

    @Transactional
    public Map<String,Object> decide(Actor actor, Map<String,Object> body) {
        if (!actor.admin()) throw new CommunityException(403, "仅管理员可审核内容");
        String targetType = str(body, "targetType", "");
        if (!Set.of("POST_REVISION","ARTICLE","SPECIES","SAMPLE").contains(targetType)) throw CommunityException.bad("审核对象类型无效");
        long targetId = id(body.get("targetId"));
        String decision = str(body, "decision", "");
        if (!Set.of("APPROVE","RETURN","REJECT","OFFLINE").contains(decision)) throw CommunityException.bad("审核决定无效");
        // 通过可以不填意见；退回、驳回、下架必须说明原因。
        String reason = str(body, "reason", "", 1000).trim();
        boolean approve = "APPROVE".equals(decision);
        if (!approve && reason.isBlank()) throw CommunityException.bad("退回、驳回或下架时必须填写审核意见");
        if (approve && reason.isBlank()) reason = "审核通过";

        Map<String,Object> review = new LinkedHashMap<>();
        review.put("target_type", targetType); review.put("target_id", targetId);
        review.put("reviewer_id", actor.id()); review.put("decision", decision); review.put("reason", reason);

        // 帖子版本审核：切换公开版本
        if ("POST_REVISION".equals(targetType)) {
            var rev = db.lockRevision(targetId);
            if (rev == null) throw new CommunityException(404, "帖子版本不存在");
            long postId = id(rev.get("post_id"));
            var post = db.lockPost(postId);
            review.put("reviewed_snapshot", encode(Map.of("title", rev.get("title"), "body", rev.get("body"))));
            if ("APPROVE".equals(decision)) {
                db.update("post_revision", targetId, Map.of("status", "APPROVED"));
                db.update("post", postId, Map.of("status", "PUBLISHED", "published_revision_id", targetId, "published_at", LocalDateTime.now()));
                notifications.send(id(post.get("author_id")), "POST_APPROVED", "POST", postId, "你的帖子已通过审核并公开");
            } else {
                db.update("post_revision", targetId, Map.of("status", "RETURNED"));
                // OFFLINE=下架；RETURN/REJECT=退回修改
                String postStatus = "OFFLINE".equals(decision) ? "OFFLINE" : "RETURNED";
                db.update("post", postId, Map.of("status", postStatus));
                String type = "OFFLINE".equals(decision) ? "POST_OFFLINE" : "POST_RETURNED";
                String msg = "OFFLINE".equals(decision) ? ("你的帖子已下架：" + reason) : ("你的帖子被退回：" + reason);
                notifications.send(id(post.get("author_id")), type, "POST", postId, msg);
            }
        } else {
            review.put("reviewed_snapshot", encode(body.get("snapshot")));
        }
        db.insert("content_review", review);
        long rid = id(review.get("id"));
        audit(actor, "content_review", rid, null, review, "CONTENT_REVIEW", "审核" + targetType + "为" + decision);
        return output(raw("content_review", rid));
    }

    // ============ 专家申请 ============

    @Transactional
    public Map<String,Object> applyExpert(Actor actor, Map<String,Object> body) {
        String direction = str(body, "direction", "", 160).trim();
        if (direction.isBlank()) throw CommunityException.bad("请填写申请专业方向");
        if (db.expertProfile(actor.id()) != null) throw CommunityException.conflict("已是认证专家");
        // 存在待审申请则拒绝重复提交
        long pending = db.count("expert_application", "user_id=#{args.uid} AND status='PENDING' AND deleted_at IS NULL", Map.of("uid", actor.id()));
        if (pending > 0) throw CommunityException.conflict("已有待审核申请");
        Map<String,Object> row = new LinkedHashMap<>();
        row.put("user_id", actor.id());
        row.put("application_no", (int) db.applicationCount(actor.id()) + 1);
        row.put("direction", direction);
        row.put("biography", str(body, "biography", "", 5000));
        row.put("status", "PENDING");
        db.insert("expert_application", row);
        long aid = id(row.get("id"));
        // 证明附件：写入 file_relation（target_type=EXPERT_APPLICATION，usage_code=PROOF）
        Object fileIds = body.get("fileIds");
        if (fileIds instanceof List<?> list) {
            if (list.size() > 10) throw CommunityException.bad("证明附件最多10个");
            for (Object f : list) { long fid = id(f); db.linkFile(fid, aid, "PROOF"); }
        }
        audit(actor, "expert_application", aid, null, row, "APPLY_EXPERT", "提交专家申请");
        return output(raw("expert_application", aid));
    }

    @Transactional
    public Map<String,Object> approveExpert(Actor actor, long applicationId, Map<String,Object> body) {
        if (!actor.admin()) throw new CommunityException(403, "仅管理员可审核专家申请");
        var app = raw("expert_application", applicationId);
        if (!"PENDING".equals(String.valueOf(app.get("status")))) throw CommunityException.conflict("申请已处理");
        long userId = id(app.get("user_id"));
        String note = str(body, "note", "", 1000);
        // 同一事务：更新申请 + 创建/恢复 expert_profile + 授予 EXPERT 角色 + 递增 auth_version
        db.update("expert_application", applicationId, Map.of("status", "APPROVED", "reviewed_by", actor.id(), "reviewed_at", LocalDateTime.now(), "review_note", note));
        var profile = db.lockExpertProfile(userId);
        long profileId;
        if (profile == null) {
            Map<String,Object> p = new LinkedHashMap<>();
            p.put("user_id", userId); p.put("direction", app.get("direction")); p.put("biography", app.get("biography"));
            p.put("status", "ACTIVE"); p.put("last_approved_application_id", applicationId); p.put("approved_at", LocalDateTime.now());
            db.insert("expert_profile", p);
            profileId = id(p.get("id"));
        } else {
            profileId = id(profile.get("id"));
            db.update("expert_profile", profileId, Map.of("direction", app.get("direction"), "biography", app.get("biography"), "status", "ACTIVE", "last_approved_application_id", applicationId, "approved_at", LocalDateTime.now(), "deleted_at", null));
        }
        // 授予 EXPERT 角色（幂等）
        Long roleId = db.roleId("EXPERT");
        if (roleId == null) throw new CommunityException(409, "系统未初始化专家角色");
        if (db.userRole(userId, roleId) == null) db.grantRole(userId, roleId, actor.id());
        db.bumpAuthVersion(userId);
        audit(actor, "expert_application", applicationId, app, Map.of("status", "APPROVED"), "APPROVE_EXPERT", "通过专家申请并授予角色");
        notifications.send(userId, "EXPERT_APPROVED", "EXPERT_APPLICATION", applicationId, "你的专家申请已通过");
        return output(raw("expert_application", applicationId));
    }

    @Transactional
    public Map<String,Object> returnApplication(Actor actor, long applicationId, Map<String,Object> body) {
        if (!actor.admin()) throw new CommunityException(403, "仅管理员可审核");
        var app = raw("expert_application", applicationId);
        if (!"PENDING".equals(String.valueOf(app.get("status")))) throw CommunityException.conflict("申请已处理");
        String note = str(body, "note", "", 1000).trim();
        if (note.isBlank()) throw CommunityException.bad("请填写退回原因");
        db.update("expert_application", applicationId, Map.of("status", "RETURNED", "reviewed_by", actor.id(), "reviewed_at", LocalDateTime.now(), "review_note", note));
        audit(actor, "expert_application", applicationId, app, Map.of("status", "RETURNED"), "RETURN_EXPERT", "退回专家申请");
        notifications.send(id(app.get("user_id")), "EXPERT_RETURNED", "EXPERT_APPLICATION", applicationId, "你的专家申请被退回：" + note);
        return output(raw("expert_application", applicationId));
    }

    // ============ 专家问题 ============

    @Transactional
    public Map<String,Object> createQuestion(Actor actor, Map<String,Object> body) {
        String title = str(body, "title", "", 200).trim();
        if (title.isBlank()) throw CommunityException.bad("请填写问题标题");
        String background = str(body, "background", "", 5000);
        List<String> sensitiveHits = filterSensitive("问题", title, background);
        Map<String,Object> row = new LinkedHashMap<>();
        row.put("asker_id", actor.id()); row.put("title", title);
        row.put("background", background);
        row.put("status", "UNASSIGNED"); row.put("is_public", 0);
        // 来源（观察/识别/智能回答）三选一，最多一个
        if (body.get("sourceObservationId") != null) row.put("source_observation_id", id(body.get("sourceObservationId")));
        else if (body.get("sourceIdentifyId") != null) row.put("source_identify_id", id(body.get("sourceIdentifyId")));
        else if (body.get("sourceMessageId") != null) row.put("source_message_id", id(body.get("sourceMessageId")));
        db.insert("expert_question", row);
        long qid = id(row.get("id"));
        audit(actor, "expert_question", qid, null, row, "ASK_QUESTION", "提交专家问题");
        var result = output(raw("expert_question", qid));
        if (!sensitiveHits.isEmpty()) result.put("sensitiveHits", sensitiveHits);
        return result;
    }

    @Transactional
    public Map<String,Object> assignQuestion(Actor actor, long questionId, Map<String,Object> body) {
        if (!actor.admin()) throw new CommunityException(403, "仅管理员可分派");
        var q = db.lockQuestion(questionId);
        if (q == null) throw new CommunityException(404, "问题不存在");
        long expertProfileId = id(body.get("expertProfileId"));
        var profile = raw("expert_profile", expertProfileId);
        if (!"ACTIVE".equals(String.valueOf(profile.get("status")))) throw CommunityException.conflict("专家资格无效");
        db.update("expert_question", questionId, Map.of("assigned_expert_id", expertProfileId, "status", "PENDING_ACCEPT"));
        var after = new LinkedHashMap<>(q); after.put("assigned_expert_id", expertProfileId); after.put("status", "PENDING_ACCEPT");
        audit(actor, "expert_question", questionId, q, after, "ASSIGN_QUESTION", "分派问题给专家");
        notifications.send(id(profile.get("user_id")), "QUESTION_ASSIGNED", "EXPERT_QUESTION", questionId, "有新问题待你接收");
        return output(raw("expert_question", questionId));
    }

    @Transactional
    public Map<String,Object> acceptQuestion(Actor actor, long questionId) {
        var q = db.lockQuestion(questionId);
        if (q == null) throw new CommunityException(404, "问题不存在");
        if (q.get("assigned_expert_id") == null || !actor.expert() || id(q.get("assigned_expert_id")) != actor.expertProfileId())
            throw new CommunityException(403, "仅当前受派专家可接收");
        if (!"PENDING_ACCEPT".equals(String.valueOf(q.get("status")))) throw CommunityException.conflict("当前状态不可接收");
        db.update("expert_question", questionId, Map.of("status", "PROCESSING"));
        audit(actor, "expert_question", questionId, q, Map.of("status", "PROCESSING"), "ACCEPT_QUESTION", "专家接收问题");
        notifications.send(id(q.get("asker_id")), "QUESTION_ACCEPTED", "EXPERT_QUESTION", questionId, "专家已接收你的问题");
        return output(raw("expert_question", questionId));
    }

    @Transactional
    public Map<String,Object> rejectQuestion(Actor actor, long questionId) {
        var q = db.lockQuestion(questionId);
        if (q == null) throw new CommunityException(404, "问题不存在");
        if (q.get("assigned_expert_id") == null || !actor.expert() || id(q.get("assigned_expert_id")) != actor.expertProfileId())
            throw new CommunityException(403, "仅当前受派专家可拒收");
        if (!"PENDING_ACCEPT".equals(String.valueOf(q.get("status")))) throw CommunityException.conflict("当前状态不可拒收");
        Map<String,Object> changes=new LinkedHashMap<>(); changes.put("assigned_expert_id",null); changes.put("status","UNASSIGNED");
        db.update("expert_question", questionId, changes);
        audit(actor, "expert_question", questionId, q, Map.of("status", "UNASSIGNED"), "REJECT_QUESTION", "专家拒收，退回待分配");
        notifications.send(id(q.get("asker_id")), "QUESTION_REJECTED", "EXPERT_QUESTION", questionId, "专家暂时无法受理，你的问题已退回待重新分配");
        return output(raw("expert_question", questionId));
    }

    @Transactional
    public Map<String,Object> addMessage(Actor actor, long questionId, Map<String,Object> body) {
        var q = db.lockQuestion(questionId);
        if (q == null) throw new CommunityException(404, "问题不存在");
        String type = str(body, "messageType", "");
        if (!Set.of("REPLY","SUPPLEMENT","REQUEST_SUPPLEMENT").contains(type)) throw CommunityException.bad("消息类型无效");
        String content = str(body, "content", "", 5000).trim();
        if (content.isBlank()) throw CommunityException.bad("内容不能为空");
        List<String> sensitiveHits = filterSensitive("消息", content);
        boolean isExpert = actor.expert() && q.get("assigned_expert_id") != null && id(q.get("assigned_expert_id")) == actor.expertProfileId();
        boolean isAsker = id(q.get("asker_id")) == actor.id();
        String status = String.valueOf(q.get("status"));
        // 状态机校验
        if ("REPLY".equals(type) && !isExpert) throw new CommunityException(403, "仅受理专家可答复");
        if ("REQUEST_SUPPLEMENT".equals(type) && !isExpert) throw new CommunityException(403, "仅受理专家可要求补充");
        if ("SUPPLEMENT".equals(type) && !isAsker) throw new CommunityException(403, "仅提问人可补充材料");
        // “已答复”仍允许继续对话：专家可以补充，提问人可以追问，直到双方关闭。
        if (!Set.of("PROCESSING","WAITING_SUPPLEMENT","ANSWERED").contains(status)) throw CommunityException.conflict("当前状态不可发言");
        Map<String,Object> msg = new LinkedHashMap<>();
        msg.put("question_id", questionId); msg.put("author_id", actor.id()); msg.put("message_type", type); msg.put("content", content);
        db.insert("expert_message", msg);
        long mid = id(msg.get("id"));
        // 状态流转
        if ("REQUEST_SUPPLEMENT".equals(type)) { db.update("expert_question", questionId, Map.of("status", "WAITING_SUPPLEMENT")); }
        else if ("REPLY".equals(type)) { db.update("expert_question", questionId, Map.of("status", "ANSWERED")); }
        else if ("SUPPLEMENT".equals(type)) { db.update("expert_question", questionId, Map.of("status", "PROCESSING")); }
        audit(actor, "expert_message", mid, null, msg, "ADD_MESSAGE", "专家问题消息：" + type);
        // 通知对方：专家发言→通知提问人；提问人发言→通知受理专家
        if (isExpert) {
            notifications.send(id(q.get("asker_id")), "QUESTION_MESSAGE", "EXPERT_QUESTION", questionId, "你的问题有新的答复");
        } else if (q.get("assigned_expert_id") != null) {
            var expertProfile = raw("expert_profile", id(q.get("assigned_expert_id")));
            notifications.send(id(expertProfile.get("user_id")), "QUESTION_MESSAGE", "EXPERT_QUESTION", questionId, "你受理的问题有新的补充");
        }
        var result = output(raw("expert_message", mid));
        if (!sensitiveHits.isEmpty()) result.put("sensitiveHits", sensitiveHits);
        return result;
    }

    @Transactional
    public Map<String,Object> closeQuestion(Actor actor, long questionId, Map<String,Object> body) {
        var q = db.lockQuestion(questionId);
        if (q == null) throw new CommunityException(404, "问题不存在");
        boolean isAsker = id(q.get("asker_id")) == actor.id();
        boolean isExpert=actor.expert()&&q.get("assigned_expert_id")!=null&&id(q.get("assigned_expert_id"))==actor.expertProfileId();
        if (!isAsker && !isExpert && !actor.admin()) throw new CommunityException(403, "仅提问人、受理专家或管理员可关闭");
        if (!Set.of("ANSWERED","PROCESSING","WAITING_SUPPLEMENT").contains(String.valueOf(q.get("status"))))
            throw CommunityException.conflict("当前状态不可关闭");
        // 提问人和管理员可以在关闭时决定是否公开；专家关闭时不公开。
        boolean canChoosePublic = actor.admin() || isAsker;
        int isPublic = canChoosePublic && Boolean.TRUE.equals(body.get("isPublic")) ? 1 : 0;
        Map<String,Object> after = new LinkedHashMap<>(q); after.put("status", "CLOSED"); after.put("is_public", isPublic);
        // 记录关闭人：自己关闭的问题本人可以直接重开，他人关闭则只能申请。
        db.update("expert_question", questionId, Map.of("status", "CLOSED", "is_public", isPublic, "closed_by", actor.id()));
        audit(actor, "expert_question", questionId, q, after, "CLOSE_QUESTION", "关闭问题");
        // 通知对方：提问人关闭→通知受理专家；管理员关闭→通知提问人（及受理专家）
        if (isAsker) {
            if (q.get("assigned_expert_id") != null) {
                var profile = raw("expert_profile", id(q.get("assigned_expert_id")));
                notifications.send(id(profile.get("user_id")), "QUESTION_CLOSED", "EXPERT_QUESTION", questionId, "提问人已关闭问题");
            }
        } else {
            notifications.send(id(q.get("asker_id")), "QUESTION_CLOSED", "EXPERT_QUESTION", questionId, "你的问题已被管理员关闭");
            if (q.get("assigned_expert_id") != null) {
                var profile = raw("expert_profile", id(q.get("assigned_expert_id")));
                notifications.send(id(profile.get("user_id")), "QUESTION_CLOSED", "EXPERT_QUESTION", questionId, "问题已被管理员关闭");
            }
        }
        return output(raw("expert_question", questionId));
    }

    // ============ 专业复核 ============

    /** 专家问题详情：返回问题本身 + 对话消息列表。 */
    /** 重新打开后回到的状态：有过答复回到“已答复”，否则回到处理中/待分配。 */
    private String nextOpenStatus(Map<String,Object> question) {
        long replies = db.count("expert_message",
                "question_id=#{args.id} AND message_type='REPLY'", Map.of("id", id(question.get("id"))));
        if (replies > 0) return "ANSWERED";
        return question.get("assigned_expert_id") == null ? "UNASSIGNED" : "PROCESSING";
    }

    private void reopen(Actor actor, long questionId, Map<String,Object> question, String action) {
        String next = nextOpenStatus(question);
        Map<String,Object> after = new LinkedHashMap<>(question);
        after.put("status", next);
        after.put("reopen_requested", 0);
        after.put("reopen_note", null);
        db.update("expert_question", questionId, new LinkedHashMap<>(Map.of(
                "status", next, "reopen_requested", 0, "reopen_note", "")));
        audit(actor, "expert_question", questionId, question, after, action, "重新打开问题");
        // 通知参与者：问题已重新打开。
        if (question.get("assigned_expert_id") != null) {
            var profile = raw("expert_profile", id(question.get("assigned_expert_id")));
            notifications.send(id(profile.get("user_id")), "QUESTION_REOPENED", "EXPERT_QUESTION", questionId, "问题已重新打开");
        }
        notifications.send(id(question.get("asker_id")), "QUESTION_REOPENED", "EXPERT_QUESTION", questionId, "问题已重新打开");
    }

    /**
     * 重新打开已关闭的问题：
     * 自己关闭的（或管理员）直接打开；被专家/管理员关闭的，只能提交重开申请。
     */
    public Map<String,Object> reopenQuestion(Actor actor, long questionId, Map<String,Object> body) {
        var q = db.lockQuestion(questionId);
        if (q == null) throw new CommunityException(404, "问题不存在");
        if (!"CLOSED".equals(String.valueOf(q.get("status")))) throw CommunityException.conflict("只有已关闭的问题可以重新打开");
        boolean isAsker = id(q.get("asker_id")) == actor.id();
        boolean isExpert = actor.expert() && q.get("assigned_expert_id") != null
                && id(q.get("assigned_expert_id")) == actor.expertProfileId();
        if (!isAsker && !isExpert && !actor.admin()) throw new CommunityException(403, "无权操作该问题");
        boolean selfClosed = q.get("closed_by") != null && id(q.get("closed_by")) == actor.id();
        if (actor.admin() || selfClosed) {
            reopen(actor, questionId, q, "REOPEN_QUESTION");
            return output(raw("expert_question", questionId));
        }
        String note = str(body, "reason", "", 1000).trim();
        if (note.isBlank()) throw CommunityException.bad("请填写重新打开的申请原因");
        db.update("expert_question", questionId, new LinkedHashMap<>(Map.of(
                "reopen_requested", 1, "reopen_note", note)));
        audit(actor, "expert_question", questionId, q, Map.of("reopen_requested", 1), "REQUEST_REOPEN", note);
        // 通知关闭人和受理专家处理申请（同一个人只通知一次）。
        Set<Long> reviewers = new LinkedHashSet<>();
        if (q.get("closed_by") != null) reviewers.add(id(q.get("closed_by")));
        if (q.get("assigned_expert_id") != null) {
            var profile = raw("expert_profile", id(q.get("assigned_expert_id")));
            reviewers.add(id(profile.get("user_id")));
        }
        reviewers.remove(actor.id());
        for (long reviewer : reviewers) {
            notifications.send(reviewer, "QUESTION_REOPEN_REQUEST", "EXPERT_QUESTION", questionId, "有人申请重新打开问题：" + note);
        }
        return output(raw("expert_question", questionId));
    }

    /** 重开申请的审批人：管理员，或该问题当前的受理专家。 */
    private boolean canReviewReopen(Actor actor, Map<String,Object> question) {
        if (actor.admin()) return true;
        return actor.expert() && question.get("assigned_expert_id") != null
                && id(question.get("assigned_expert_id")) == actor.expertProfileId();
    }

    /** 同意重开申请（管理员或受理专家）。 */
    public Map<String,Object> approveReopen(Actor actor, long questionId) {
        var q = db.lockQuestion(questionId);
        if (q == null) throw new CommunityException(404, "问题不存在");
        if (!canReviewReopen(actor, q)) throw new CommunityException(403, "仅管理员或受理专家可审批重开申请");
        if (!"CLOSED".equals(String.valueOf(q.get("status"))) || !activeFlag(q.get("reopen_requested")))
            throw CommunityException.conflict("没有待处理的重开申请");
        reopen(actor, questionId, q, "APPROVE_REOPEN");
        return output(raw("expert_question", questionId));
    }

    /** 驳回重开申请（管理员或受理专家）。 */
    public Map<String,Object> rejectReopen(Actor actor, long questionId, Map<String,Object> body) {
        var q = db.lockQuestion(questionId);
        if (q == null) throw new CommunityException(404, "问题不存在");
        if (!canReviewReopen(actor, q)) throw new CommunityException(403, "仅管理员或受理专家可审批重开申请");
        if (!activeFlag(q.get("reopen_requested"))) throw CommunityException.conflict("没有待处理的重开申请");
        String note = str(body, "reason", "", 1000).trim();
        db.update("expert_question", questionId, new LinkedHashMap<>(Map.of("reopen_requested", 0, "reopen_note", "")));
        audit(actor, "expert_question", questionId, q, Map.of("reopen_requested", 0), "REJECT_REOPEN", note);
        notifications.send(id(q.get("asker_id")), "QUESTION_REOPEN_REJECTED", "EXPERT_QUESTION", questionId,
                "重新打开申请未通过" + (note.isBlank() ? "" : "：" + note));
        return output(raw("expert_question", questionId));
    }

    /**
     * 设置已关闭问题的公开状态：提问人自己决定，管理员也可以管理。
     * 不需要他人审批，避免公开流程多绕一道。
     */
    public Map<String,Object> decidePublic(Actor actor, long questionId, Map<String,Object> body) {
        var q = db.lockQuestion(questionId);
        if (q == null) throw new CommunityException(404, "问题不存在");
        boolean isAsker = id(q.get("asker_id")) == actor.id();
        if (!actor.admin() && !isAsker) throw new CommunityException(403, "仅提问人或管理员可设置公开状态");
        if (!"CLOSED".equals(String.valueOf(q.get("status")))) throw CommunityException.conflict("只有已关闭的问题可以设置公开");
        int isPublic = Boolean.TRUE.equals(body.get("isPublic")) ? 1 : 0;
        db.update("expert_question", questionId, new LinkedHashMap<>(Map.of(
                "is_public", isPublic, "public_requested", 0, "public_note", "")));
        audit(actor, "expert_question", questionId, q, Map.of("is_public", isPublic), "DECIDE_PUBLIC",
                isPublic == 1 ? "设为公开" : "取消公开");
        // 不是提问人本人操作时，通知提问人。
        if (!isAsker) {
            notifications.send(id(q.get("asker_id")), "QUESTION_PUBLIC", "EXPERT_QUESTION", questionId,
                    isPublic == 1 ? "你的问题已被管理员公开" : "你的问题已被管理员取消公开");
        }
        return output(raw("expert_question", questionId));
    }

    public Map<String,Object> getQuestionDetail(Actor actor, long questionId) {
        var q = raw("expert_question", questionId);
        checkRead(actor, "expert_question", q);
        var result = output(q);
        attachExpertNames(List.of(result));
        boolean involved=actor.admin()||id(q.get("asker_id"))==actor.id()||(actor.expert()&&q.get("assigned_expert_id")!=null&&id(q.get("assigned_expert_id"))==actor.expertProfileId());
        if(!involved) { result.remove("sourceObservationId");result.remove("sourceIdentifyId");result.remove("sourceMessageId"); }
        boolean isAsker = id(q.get("asker_id")) == actor.id();
        boolean isAssignedExpert = actor.expert() && q.get("assigned_expert_id") != null
                && id(q.get("assigned_expert_id")) == actor.expertProfileId();
        boolean closed = "CLOSED".equals(String.valueOf(q.get("status")));
        boolean selfClosed = q.get("closed_by") != null && id(q.get("closed_by")) == actor.id();
        boolean isPublic = activeFlag(q.get("is_public"));
        boolean reopenPending = activeFlag(q.get("reopen_requested"));
        result.put("canReply",isAssignedExpert);
        result.put("mine",isAsker);
        // 关闭 / 重开 / 公开的操作权限，前端只做展示，最终仍由服务端校验。
        result.put("canClose", !closed && Set.of("ANSWERED","PROCESSING","WAITING_SUPPLEMENT")
                .contains(String.valueOf(q.get("status"))) && (isAsker || isAssignedExpert || actor.admin()));
        result.put("canReopen", closed && (actor.admin() || selfClosed) && !reopenPending);
        result.put("canRequestReopen", closed && !actor.admin() && !selfClosed && (isAsker || isAssignedExpert) && !reopenPending);
        // 公开由提问人自己决定，管理员也可以管理；不需要申请审批。
        result.put("canSetPublic", closed && (isAsker || actor.admin()));
        result.put("canDecideReopen", closed && reopenPending && (actor.admin() || isAssignedExpert));
        result.put("selfClosed", selfClosed);
        result.put("involved", involved);
        // 无关人员只保留公开状态和受理专家，内部流转字段不下发。
        if (!involved) {
            for (String hidden : List.of("askerId", "closedBy", "reopenRequested",
                    "reopenNote", "publicRequested", "publicNote")) {
                result.remove(hidden);
            }
        }
        var msgs = db.select("expert_message", "question_id=#{args.id}", Map.of("id", questionId), 100, 0);
        // 消息作者显示名，让提问人与专家都能看清每条发言是谁说的。
        List<Long> authorIds = msgs.stream().map(m -> id(m.get("author_id"))).distinct().toList();
        Map<Long,String> authorNames = new HashMap<>();
        if (!authorIds.isEmpty()) {
            for (var user : db.usersByIds(authorIds)) {
                authorNames.put(id(user.get("id")), String.valueOf(user.get("display_name")));
            }
        }
        // 每条消息标注是否本人，供前端左右气泡对齐
        result.put("messages", msgs.stream()
                .filter(m -> involved || "REPLY".equals(m.get("message_type")))
                .map(m -> {
                    var mm = output(m);
                    mm.put("mine", id(m.get("author_id")) == actor.id());
                    mm.put("authorName", authorNames.getOrDefault(id(m.get("author_id")), "用户" + m.get("author_id")));
                    return mm;
                }).toList());
        return result;
    }

    @Transactional
    public Map<String,Object> createVerification(Actor actor, Map<String,Object> body) {
        if (!actor.expert()) throw new CommunityException(403, "仅认证专家可出具复核结论");
        String conclusion = str(body, "conclusion", "");
        if (!Set.of("CONFIRMED","NEED_MATERIAL","UNCERTAIN").contains(conclusion)) throw CommunityException.bad("结论无效");
        boolean hasObs = body.get("observationId") != null;
        boolean hasTask = body.get("identifyTaskId") != null;
        if (hasObs == hasTask) throw CommunityException.bad("观察与识别目标必须且只能指定一个");
        String opinion = str(body, "opinion", "", 5000).trim();
        if (opinion.isBlank()) throw CommunityException.bad("请填写判断依据与意见");
        Map<String,Object> row = new LinkedHashMap<>();
        row.put("expert_user_id", actor.id()); row.put("conclusion", conclusion); row.put("opinion", opinion);
        if (hasObs) { long oid = id(body.get("observationId")); if (db.observation(oid) == null) throw CommunityException.bad("观察不存在"); row.put("observation_id", oid); }
        else { long tid = id(body.get("identifyTaskId")); if (db.identifyTask(tid) == null) throw CommunityException.bad("识别任务不存在"); row.put("identify_task_id", tid); }
        if(body.get("questionId")==null) throw CommunityException.bad("复核必须关联分配给本人的专家问题");
        long questionId=id(body.get("questionId"));
        var question=db.lockQuestion(questionId);
        if(question==null||question.get("deleted_at")!=null||question.get("assigned_expert_id")==null
            ||id(question.get("assigned_expert_id"))!=actor.expertProfileId())
            throw new CommunityException(403,"只能复核分配给自己的问题");
        if(!Set.of("PROCESSING","WAITING_SUPPLEMENT").contains(String.valueOf(question.get("status"))))
            throw CommunityException.conflict("请先接收问题，再提交复核");
        Object source=question.get(hasObs?"source_observation_id":"source_identify_id");
        Object target=body.get(hasObs?"observationId":"identifyTaskId");
        if(source==null||id(source)!=id(target)) throw new CommunityException(403,"复核目标必须与问题关联的原始记录一致");
        row.put("question_id",questionId);
        if (body.get("concludedSpeciesId") != null) { long sid = id(body.get("concludedSpeciesId")); if (db.species(sid) == null) throw CommunityException.bad("物种不存在或未审核"); row.put("concluded_species_id", sid); }
        db.insert("verification", row);
        long vid = id(row.get("id"));
        audit(actor, "verification", vid, null, row, "VERIFY", "专家复核：" + conclusion);
        return output(raw("verification", vid));
    }

    // ============ 通用列表/详情 ============

    public Map<String,Object> list(Actor actor, String resource, Map<String,String> query) {
        String table = table(resource);
        String where = scope(actor, table) + (soft(table) ? " AND deleted_at IS NULL" : "");
        Map<String,Object> args = new HashMap<>(); args.put("self", actor.id());
        // 通用筛选
        for (String field : List.of("post_id","comment_id","user_id","asker_id","question_id","expert_user_id","assigned_expert_id","author_id","target_id")) {
            String key = camel(field);
            if (query.containsKey(key) && !query.get(key).isBlank() && CommunitySql.COLUMNS.get(table).contains(field)) {
                where += " AND `" + field + "`=#{args." + key + "}"; args.put(key, id(query.get(key)));
            }
        }
        if (query.containsKey("status") && !query.get("status").isBlank() && CommunitySql.COLUMNS.get(table).contains("status")) {
            where += " AND status=#{args.status}"; args.put("status", query.get("status"));
        }
        if (query.containsKey("targetType") && !query.get("targetType").isBlank() && CommunitySql.COLUMNS.get(table).contains("target_type")) {
            where += " AND target_type=#{args.targetType}"; args.put("targetType", query.get("targetType"));
        }
        long total = db.count(table, where, args);
        var p = page(query, total);
        var rows = db.select(table, where, args, p.size(), p.offset());
        List<Map<String,Object>> items = new ArrayList<>();
        for (var row : rows) items.add(output(row));
        // 专家问题：补充受理专家显示名；无关人员只看公开状态与受理专家，隐藏内部流转信息。
        if ("expert_question".equals(table)) {
            attachExpertNames(items);
            for (var item : items) {
                boolean asker = id(item.get("askerId")) == actor.id();
                boolean expert = actor.expert() && item.get("assignedExpertId") != null
                        && id(item.get("assignedExpertId")) == actor.expertProfileId();
                boolean involved = actor.admin() || asker || expert;
                item.put("involved", involved);
                if (!involved) {
                    for (String hidden : List.of("askerId", "closedBy", "reopenRequested",
                            "reopenNote", "publicRequested", "publicNote")) {
                        item.remove(hidden);
                    }
                }
            }
        }
        return Map.of("items", items, "total", total, "page", p.valid(), "pageSize", p.size());
    }

    /** 批量补充受理专家显示名；没有分派对象时直接返回。 */
    private void attachExpertNames(List<Map<String,Object>> items) {
        List<Long> ids = new ArrayList<>();
        for (var item : items) {
            Object value = item.get("assignedExpertId");
            if (value != null) ids.add(id(value));
        }
        if (ids.isEmpty()) return;
        Map<Long,String> names = new HashMap<>();
        Map<Long,String> directions = new HashMap<>();
        for (var expert : db.expertNames(ids.stream().distinct().toList())) {
            long expertId = id(expert.get("id"));
            names.put(expertId, String.valueOf(expert.get("display_name")));
            Object direction = expert.get("direction");
            if (direction != null && !String.valueOf(direction).isBlank()) {
                directions.put(expertId, String.valueOf(direction));
            }
        }
        for (var item : items) {
            Object value = item.get("assignedExpertId");
            if (value != null) {
                long expertId = id(value);
                item.put("expertName", names.get(expertId));
                item.put("expertDirection", directions.get(expertId));
            }
        }
    }

    public Map<String,Object> detail(Actor actor, String resource, long id) {
        String table = table(resource);
        var row = raw(table, id);
        checkRead(actor, table, row);
        var result = output(row);
        // 专家目录详情补充显示名（expert_profile 表无 display_name，需 join sys_user）
        if (table.equals("expert_profile")) {
            var u = db.user(id(row.get("user_id")));
            result.put("displayName", u == null ? "" : u.get("display_name"));
        }
        return result;
    }

    @Transactional
    public void delete(Actor actor, String resource, long key) {
        String table = table(resource);
        var before = raw(table, key);
        if (!canManage(actor, table, before)) throw new CommunityException(403, "无权删除");
        if (!soft(table)) throw CommunityException.conflict("该记录不支持删除");
        db.update(table, key, Map.of("deleted_at", LocalDateTime.now()));
        audit(actor, table, key, before, Map.of("deleted", true), "DELETE", "逻辑删除");
    }

    @Transactional
    public Map<String,Object> batchDelete(Actor actor, String resource, List<?> ids) {
        if (ids == null || ids.isEmpty() || ids.size() > 100) throw CommunityException.bad("请选择1至100条记录");
        int success = 0; List<Map<String,Object>> failures = new ArrayList<>();
        for (Object value : new LinkedHashSet<>(ids)) {
            try { long key = id(value); transactions.executeWithoutResult(s -> delete(actor, resource, key)); success++; }
            catch (Exception ex) { failures.add(Map.of("id", String.valueOf(value), "code", ex instanceof CommunityException f ? String.valueOf(f.status) : "CONFLICT", "message", ex.getMessage())); }
        }
        Map<String,Object> result = Map.of("successCount", success, "failures", failures);
        final int s = success;
        transactions.executeWithoutResult(x -> auditService.batch(actor.id(), actor.role(), table(resource).toUpperCase(Locale.ROOT), s, failures.size(), result));
        return result;
    }

    // —— 权限与范围 ——

    boolean canManage(Actor actor, String table, Map<String,Object> row) {
        if (actor.admin()) return true;
        return switch (table) {
            case "post", "post_revision", "comment" -> id(row.get("author_id")) == actor.id();
            case "report" -> id(row.get("reporter_id")) == actor.id();
            case "expert_application" -> id(row.get("user_id")) == actor.id();
            case "expert_question" -> id(row.get("asker_id")) == actor.id();
            case "expert_message" -> id(row.get("author_id")) == actor.id();
            case "verification" -> id(row.get("expert_user_id")) == actor.id();
            default -> false;
        };
    }

    void checkRead(Actor actor, String table, Map<String,Object> row) {
        // 帖子公开可见性
        if (table.equals("post")) {
            String status = String.valueOf(row.get("status"));
            if (!"PUBLISHED".equals(status) && id(row.get("author_id")) != actor.id() && !actor.admin())
                throw new CommunityException(403, "帖子尚未公开");
        }
        if (table.equals("expert_question")) {
            boolean published=activeFlag(row.get("is_public"))&&"CLOSED".equals(row.get("status"));
            boolean involved = id(row.get("asker_id")) == actor.id()
                || (actor.expert() && row.get("assigned_expert_id") != null && id(row.get("assigned_expert_id")) == actor.expertProfileId());
            if (!published && !involved && !actor.admin()) throw new CommunityException(403, "无权查看该问题");
        }
        // 举报、专家申请、复核：仅本人或管理员可见
        if(table.equals("expert_profile")&&!"ACTIVE".equals(row.get("status"))&&!actor.admin()) throw new CommunityException(404,"专家资料未公开");
        if (table.equals("report") && id(row.get("reporter_id")) != actor.id() && !actor.admin())
            throw new CommunityException(403, "无权查看该举报");
        if (table.equals("expert_application") && id(row.get("user_id")) != actor.id() && !actor.admin())
            throw new CommunityException(403, "无权查看该申请");
        if (table.equals("verification") && id(row.get("expert_user_id")) != actor.id() && !actor.admin())
            throw new CommunityException(403, "无权查看该复核");
        // 内容审核记录：仅审核人本人或管理员可见
        if (table.equals("content_review") && id(row.get("reviewer_id")) != actor.id() && !actor.admin())
            throw new CommunityException(403, "无权查看该审核记录");
    }

    String scope(Actor actor, String table) {
        if (actor.admin()) return "1=1";
        return switch (table) {
            case "post" -> "(status='PUBLISHED' OR author_id=#{args.self})";
            case "comment" -> "post_id IN (SELECT id FROM post WHERE status='PUBLISHED' OR author_id=#{args.self})";
            case "post_like" -> "user_id=#{args.self}";
            case "report" -> "reporter_id=#{args.self}";
            case "expert_application" -> "user_id=#{args.self}";
            case "verification" -> "expert_user_id=#{args.self}";
            case "expert_question" -> "((is_public=1 AND status='CLOSED') OR asker_id=#{args.self} OR (assigned_expert_id IS NOT NULL AND assigned_expert_id IN (SELECT id FROM expert_profile WHERE user_id=#{args.self} AND status='ACTIVE' AND deleted_at IS NULL AND EXISTS (SELECT 1 FROM sys_user_role ur JOIN sys_role r ON r.id=ur.role_id WHERE ur.user_id=#{args.self} AND r.role_code='EXPERT'))))";
            case "expert_message" -> "question_id IN (SELECT id FROM expert_question WHERE asker_id=#{args.self} OR assigned_expert_id IN (SELECT id FROM expert_profile WHERE user_id=#{args.self} AND status='ACTIVE' AND deleted_at IS NULL AND EXISTS (SELECT 1 FROM sys_user_role ur JOIN sys_role r ON r.id=ur.role_id WHERE ur.user_id=#{args.self} AND r.role_code='EXPERT')))";
            case "expert_profile" -> "status='ACTIVE'";
            case "content_review" -> "reviewer_id=#{args.self}";
            default -> "1=1";
        };
    }

    // ============ 通用辅助 ============

    String str(Map<String,Object> body, String key, String def) {
        Object v = body.get(key);
        return v == null ? def : String.valueOf(v);
    }
    /** 带长度上限的取值：超出即抛 400，避免落入数据库 VARCHAR 截断异常。 */
    String str(Map<String,Object> body, String key, String def, int max) {
        String s = str(body, key, def);
        if (s.length() > max) throw CommunityException.bad(key + " 长度不能超过 " + max + " 字符");
        return s;
    }

    public Map<String,Object> readiness() {
        db.count("post", "1=0", Map.of());
        return Map.of("database", "UP", "module", "community");
    }

    // 专家目录列表（公开）
    /** 待审核帖子版本：审核页据此直接选择对象，不需要手工填写版本编号。 */
    public Map<String,Object> pendingRevisions(Actor actor) {
        if (!actor.admin()) throw new CommunityException(403, "仅管理员可查看待审核内容");
        return Map.of("items", db.pendingPostRevisions());
    }

    public Map<String,Object> listExperts(Actor actor, Map<String,String> query) {
        String where = "deleted_at IS NULL AND status='ACTIVE'";
        Map<String,Object> args = new HashMap<>();
        if (query.containsKey("direction") && !query.get("direction").isBlank()) { where += " AND direction LIKE #{args.direction}"; args.put("direction", "%" + query.get("direction") + "%"); }
        long total = db.count("expert_profile", where, args);
        var p = page(query, total);
        var rows = db.select("expert_profile", where, args, p.size(), p.offset());
        // 批量取显示名，避免逐条查 sys_user 的 N+1
        var userIds = rows.stream().map(r -> id(r.get("user_id"))).distinct().toList();
        Map<Long,String> displayNames = new HashMap<>();
        // 没有专家时 ids 为空，MyBatis 的 foreach 会生成 "IN " 导致语法错误，这里直接跳过。
        if (!userIds.isEmpty()) {
            for (var u : db.usersByIds(userIds)) displayNames.put(id(u.get("id")), String.valueOf(u.get("display_name")));
        }
        return Map.of("items", rows.stream().map(r -> { var rr = output(r);
            rr.put("displayName", displayNames.getOrDefault(id(r.get("user_id")), ""));
            return rr; }).toList(), "total", total, "page", p.valid(), "pageSize", p.size());
    }
}
