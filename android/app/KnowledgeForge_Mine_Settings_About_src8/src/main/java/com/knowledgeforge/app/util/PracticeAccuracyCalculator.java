package com.knowledgeforge.app.util;

/**
 * 练习正确率统一计算工具。
 *
 * <p>计算口径：
 * 1. 判分正确的题目计入正确数；
 * 2. 判分错误的题目计入错误数；
 * 3. 未作答题目也计入错误数；
 * 4. 已提交但尚未人工批改的题目单独列为“待批改”，暂不放入正确率分母。
 *
 * 因此：正确率 = 正确题数 / (正确题数 + 错误题数 + 未作答题数)。
 * 这与“正确题数 / 已判分题数”的旧算法不同，旧算法会忽略空题，导致只答对 1 道题时显示 100%。
 */
public final class PracticeAccuracyCalculator {

    private PracticeAccuracyCalculator() {
        // 工具类不允许实例化。
    }

    /**
     * 取可信的已作答题数。
     * 某些后端统计响应可能出现 answered_count 与各判分状态数量短暂不一致，
     * 因此用“已作答数”和“正确 + 错误 + 待批改”中的较大值，防止把已答题重复算为空题。
     */
    public static int getEffectiveAnsweredCount(int answeredCount,
                                                int correctCount,
                                                int incorrectCount,
                                                int ungradedCount) {
        int statusCount = Math.max(0, correctCount)
                + Math.max(0, incorrectCount)
                + Math.max(0, ungradedCount);
        return Math.max(Math.max(0, answeredCount), statusCount);
    }

    /**
     * 计算未作答题数。
     *
     * @param totalCount    试卷题目总数
     * @param answeredCount 已提交作答题数（包含待人工批改题）
     * @return 未作答题数，最小为 0
     */
    public static int getUnansweredCount(int totalCount, int answeredCount) {
        return Math.max(0, Math.max(0, totalCount) - Math.max(0, answeredCount));
    }

    /** 使用判分分类数量修正 answered_count 后计算未作答数。 */
    public static int getUnansweredCount(int totalCount,
                                         int answeredCount,
                                         int correctCount,
                                         int incorrectCount,
                                         int ungradedCount) {
        int effectiveAnswered = getEffectiveAnsweredCount(
                answeredCount, correctCount, incorrectCount, ungradedCount);
        return getUnansweredCount(totalCount, effectiveAnswered);
    }

    /**
     * 计算需要显示的错误数：后端已判错数 + 未作答数。
     * 待人工批改题目不属于“未作答”，因此不会错误地加到此处。
     */
    public static int getIncorrectIncludingUnanswered(int incorrectCount,
                                                       int totalCount,
                                                       int answeredCount) {
        return Math.max(0, incorrectCount) + getUnansweredCount(totalCount, answeredCount);
    }

    /**
     * 计算正确率分母。
     * 分母 = 正确 + 错误 + 未作答；待人工批改的作答不参与本次正确率。
     */
    public static int getAccuracyDenominator(int correctCount,
                                             int incorrectCount,
                                             int totalCount,
                                             int answeredCount,
                                             int ungradedCount) {
        int effectiveAnswered = getEffectiveAnsweredCount(
                answeredCount, correctCount, incorrectCount, ungradedCount);
        int unanswered = getUnansweredCount(totalCount, effectiveAnswered);
        return Math.max(0, correctCount)
                + Math.max(0, incorrectCount)
                + unanswered;
    }

    /**
     * 计算正确率比例（0.0~1.0）。
     *
     * @return 正确率比例；没有可计算题目（例如整卷全是待批改简答题）时返回 null
     */
    public static Double getAccuracyRatio(int correctCount,
                                           int incorrectCount,
                                           int totalCount,
                                           int answeredCount,
                                           int ungradedCount) {
        int denominator = getAccuracyDenominator(
                correctCount, incorrectCount, totalCount, answeredCount, ungradedCount);
        if (denominator <= 0) {
            return null;
        }
        return Math.max(0, correctCount) / (double) denominator;
    }

    /** 将正确率比例四舍五入为整数百分数；没有可计算题目时返回 -1。 */
    public static int getAccuracyPercent(int correctCount,
                                         int incorrectCount,
                                         int totalCount,
                                         int answeredCount,
                                         int ungradedCount) {
        Double ratio = getAccuracyRatio(
                correctCount, incorrectCount, totalCount, answeredCount, ungradedCount);
        return ratio == null ? -1 : (int) Math.round(ratio * 100d);
    }

}
