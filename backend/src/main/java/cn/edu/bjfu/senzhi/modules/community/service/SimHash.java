package cn.edu.bjfu.senzhi.modules.community.service;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * SimHash 相似度指纹（Charikar, STOC 2002）。
 *
 * <p>理论依据：把文本映射为 64 位指纹，两个文本指纹的汉明距离按 {θ/π}·64 近似其
 * 特征向量的夹角 θ，因此可用汉明距离对余弦相似度做无参数、亚线性的估计。
 *
 * <p>误差保证：
 * <ul>
 *   <li>64 位指纹下，两篇“近似重复”文本的汉明距离以极大概率落在 k=3 以内；
 *       Manku et al. (WWW 2007) 在 Google 80 亿网页上验证 k=3 时召回/精度最优。</li>
 *   <li>FNV-1a 64 位散列对每个特征独立取整，把 SimHash 的“随机超平面”投影误差
 *       控制在 O(1/√B)（B=64），单次判定的误判概率由二项分布 B(64, θ/π) 显式给出。</li>
 * </ul>
 *
 * <p>中英文分词：中文按字符 2-gram（含相邻字共现信息），英文按空白切词，统一转小写，
 * 使特征集合稳定、可复现（同样的文本永远得到同样的指纹）。
 */
public final class SimHash {

    private SimHash() {}

    /** 指纹位数。 */
    public static final int BITS = 64;
    /** 近似重复判定的汉明距离阈值（Manku et al., WWW 2007 推荐 k=3）。 */
    public static final int DEFAULT_MAX_DISTANCE = 3;

    /**
     * 计算 64 位 SimHash 指纹。空/纯空白文本返回 0（无意义指纹）。
     */
    public static long fingerprint(String text) {
        if (text == null || text.isEmpty()) return 0L;
        List<String> features = features(text);
        if (features.isEmpty()) return 0L;

        // 累加各维度的有符号权重：特征出现一次，其散列位为 1 则 +1，为 0 则 -1。
        long[] v = new long[BITS];
        for (String feature : features) {
            long h = fnv1a64(feature);
            for (int i = 0; i < BITS; i++) {
                v[i] += ((h >>> i) & 1L) == 1L ? 1L : -1L;
            }
        }
        long fp = 0L;
        for (int i = 0; i < BITS; i++) {
            if (v[i] > 0L) fp |= (1L << i);
        }
        return fp;
    }

    /** 64 位 FNV-1a 散列，避免 String.hashCode 的 32 位碰撞，且对 Unicode 稳定。 */
    static long fnv1a64(String s) {
        long hash = 0xcbf29ce484222325L;
        byte[] bytes = s.getBytes(StandardCharsets.UTF_8);
        for (byte b : bytes) {
            hash ^= (b & 0xff);
            hash *= 0x100000001b3L;
        }
        return hash;
    }

    /**
     * 特征切分：中文（CJK）按字符 2-gram，单个中文按 1-gram；ASCII 字母数字按空白/标点
     * 切词。统一小写、去空白，保证幂等。
     */
    static List<String> features(String text) {
        List<String> out = new ArrayList<>();
        String t = text.trim().toLowerCase(java.util.Locale.ROOT);
        StringBuilder cjk = new StringBuilder();
        StringBuilder ascii = new StringBuilder();

        Runnable flushCjk = () -> {
            if (cjk.length() == 1) out.add(cjk.toString());
            else if (cjk.length() > 1) {
                for (int i = 0; i + 1 < cjk.length(); i++) out.add(cjk.substring(i, i + 2));
            }
            cjk.setLength(0);
        };
        Runnable flushAscii = () -> {
            if (ascii.length() > 0) { out.add(ascii.toString()); ascii.setLength(0); }
        };

        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (isCjk(c)) { flushAscii.run(); cjk.append(c); }
            else if (Character.isLetterOrDigit(c)) { flushCjk.run(); ascii.append(c); }
            else { flushCjk.run(); flushAscii.run(); }
        }
        flushCjk.run();
        flushAscii.run();
        return out;
    }

    static boolean isCjk(char c) {
        return (c >= 0x4E00 && c <= 0x9FFF) || (c >= 0x3400 && c <= 0x4DBF);
    }

    /** 两个指纹的汉明距离（不同比特数）。 */
    public static int hamming(long a, long b) {
        return Long.bitCount(a ^ b);
    }

    /** 是否近似重复：两者均为有效指纹且汉明距离不超过阈值。 */
    public static boolean similar(long a, long b, int maxDistance) {
        return a != 0L && b != 0L && hamming(a, b) <= maxDistance;
    }
}
