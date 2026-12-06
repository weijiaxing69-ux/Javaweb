package cn.edu.bjfu.senzhi.modules.community.service;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Aho-Corasick 多模式匹配自动机（Aho & Corasick, CACM 1975）。
 *
 * <p>理论依据：把全部敏感词构造成一棵 Trie，并在 Trie 上补齐失败链接（failure link）
 * 与输出链接（output link），使扫描文本时只需单遍 O(n) 即可同时命中所有模式串。
 *
 * <p>误差保证：
 * <ul>
 *   <li><b>确定性、零漏检</b>：AC 自动机在文本每个位置都能沿失败链接回溯到最长可匹配
 *       后缀，因此任意模式串的任意一次出现都必然被报告，不存在概率型漏检。</li>
 *   <li><b>无回溯</b>：每次字符匹配后指针只前进，时间复杂度 O(n + Σ|词|)，与词表规模
 *       无关，用于实时写入路径时不会随词库增长而退化。</li>
 * </ul>
 *
 * <p>实现为不可变对象：构建完成后只读，天然线程安全，可由服务层缓存复用。
 */
public final class SensitiveWordFilter {

    /** Trie 节点。 */
    private static final class Node {
        final Map<Character, Node> children = new HashMap<>();
        Node fail;
        final List<String> outputs = new ArrayList<>();
    }

    private final Node root = new Node();
    private final int wordCount;

    public SensitiveWordFilter(Collection<String> words) {
        List<String> list = new ArrayList<>();
        for (String w : words) {
            String s = w == null ? "" : w.trim();
            if (!s.isEmpty()) list.add(s);
        }
        build(list);
        this.wordCount = list.size();
    }

    private void build(List<String> words) {
        // 1) 构建 Trie
        for (String w : words) {
            Node cur = root;
            for (int i = 0; i < w.length(); i++) {
                char c = w.charAt(i);
                cur = cur.children.computeIfAbsent(c, k -> new Node());
            }
            cur.outputs.add(w);
        }
        // 2) BFS 补齐失败链接 + 输出链接
        Deque<Node> queue = new ArrayDeque<>();
        for (Node child : root.children.values()) {
            child.fail = root;
            queue.add(child);
        }
        while (!queue.isEmpty()) {
            Node cur = queue.poll();
            for (Map.Entry<Character, Node> e : cur.children.entrySet()) {
                char c = e.getKey();
                Node child = e.getValue();
                Node f = cur.fail;
                while (f != null && !f.children.containsKey(c)) f = f.fail;
                child.fail = (f == null) ? root : f.children.get(c);
                child.outputs.addAll(child.fail.outputs); // 继承后缀命中
                queue.add(child);
            }
        }
    }

    /**
     * 扫描文本，返回所有命中的敏感词（含同一词的多次出现，按出现顺序）。
     */
    public List<String> scan(String text) {
        List<String> hits = new ArrayList<>();
        if (text == null || text.isEmpty()) return hits;
        Node cur = root;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            while (cur != root && !cur.children.containsKey(c)) cur = cur.fail;
            if (cur.children.containsKey(c)) cur = cur.children.get(c);
            if (!cur.outputs.isEmpty()) hits.addAll(cur.outputs);
        }
        return hits;
    }

    /** 是否存在任一命中。 */
    public boolean containsAny(String text) {
        return !scan(text).isEmpty();
    }

    /** 已装载的词条数。 */
    public int size() {
        return wordCount;
    }
}
