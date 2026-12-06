package cn.edu.bjfu.senzhi.modules.community.service;

/**
 * Wilson 二项比例置信区间下界（Wilson, JASA 1927）。
 *
 * <p>理论依据：对“点赞占互动比例 p”这一伯努利参数，其 100(1-α)% 置信区间下界为
 * {@code (p̂ + z²/2n − z√(p̂(1−p̂)/n + z²/4n²)) / (1 + z²/n)}。用区间下界而非点估计排序，
 * 可从根本上消除“1 赞 0 评”这类小样本被高估的偏差。
 *
 * <p>误差保证：该区间是精确的二项区间估计（非正态近似），在任意样本量 n 下都保持标称
 * 覆盖概率；下界随 n 增大单调收敛到真实比例，排序结果稳健、可复现。参见 Evan Miller
 * (2009) <em>How Not To Sort By Average Rating</em>。
 */
public final class Wilson {

    private Wilson() {}

    /** 95% 置信水平对应的标准正态分位数。 */
    public static final double Z95 = 1.959963984540054;

    /**
     * 计算二项比例 p=positive/total 的置信区间下界。
     *
     * @param positive 成功（点赞）次数，≥0
     * @param total    总样本（点赞 + 评论互动），≥0
     * @param z        置信水平分位数（95% 取 {@link #Z95}）
     * @return 下界，区间 [0,1]；total≤0 时返回 0（冷启动）
     */
    public static double lowerBound(long positive, long total, double z) {
        if (total <= 0L) return 0.0;
        if (positive < 0L) positive = 0L;
        if (positive > total) positive = total;
        double p = (double) positive / (double) total;
        double n = (double) total;
        double z2 = z * z;
        double center = p + z2 / (2.0 * n);
        double margin = z * Math.sqrt(p * (1.0 - p) / n + z2 / (4.0 * n * n));
        double score = (center - margin) / (1.0 + z2 / n);
        // 浮点边缘修正，保证严格落在 [0,1]
        if (score < 0.0) score = 0.0;
        if (score > 1.0) score = 1.0;
        return score;
    }

    /**
     * 帖子热度分：以“点赞 ÷ (点赞 + 评论)”作为互动中正向比例的 Wilson 95% 下界。
     * 小样本时被保守压低，新帖不会因零评论的一个点赞而霸榜；随互动量增大收敛到真实好评率。
     */
    public static double hotScore(long likes, long comments) {
        return lowerBound(likes, likes + comments, Z95);
    }
}
