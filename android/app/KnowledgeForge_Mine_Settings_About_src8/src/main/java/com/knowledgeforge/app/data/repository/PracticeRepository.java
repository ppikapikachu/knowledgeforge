package com.knowledgeforge.app.data.repository;

import com.knowledgeforge.app.network.ApiCallExecutor;
import com.knowledgeforge.app.network.api.PracticeApiService;
import com.knowledgeforge.app.network.api.StatisticsApiService;
import com.knowledgeforge.app.network.callback.ApiCallback;
import com.knowledgeforge.app.network.model.ApiException;
import com.knowledgeforge.app.network.model.ApiResponse;
import com.knowledgeforge.app.network.model.AssemblePaperRequest;
import com.knowledgeforge.app.network.model.AssemblePaperResponse;
import com.knowledgeforge.app.network.model.DraftSaveRequest;
import com.knowledgeforge.app.network.model.DraftSaveResponse;
import com.knowledgeforge.app.network.model.KnowledgePointsResponse;
import com.knowledgeforge.app.network.model.MarkItemResponse;
import com.knowledgeforge.app.network.model.MarkRequest;
import com.knowledgeforge.app.network.model.PageResponse;
import com.knowledgeforge.app.network.model.PaperListItem;
import com.knowledgeforge.app.network.model.PracticeLandingData;
import com.knowledgeforge.app.network.model.ProgressRequest;
import com.knowledgeforge.app.network.model.ProgressUpdateResponse;
import com.knowledgeforge.app.network.model.QuestionBank;
import com.knowledgeforge.app.network.model.SessionAnswersResponse;
import com.knowledgeforge.app.network.model.SessionDetailResponse;
import com.knowledgeforge.app.network.model.SessionListItem;
import com.knowledgeforge.app.network.model.SessionResponse;
import com.knowledgeforge.app.network.model.SessionResultResponse;
import com.knowledgeforge.app.network.model.SubmitAnswerRequest;
import com.knowledgeforge.app.network.model.SubmitAnswerResponse;
import com.knowledgeforge.app.network.model.UserStatisticsResponse;
import com.knowledgeforge.app.util.PracticeAccuracyCalculator;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 用户端练习 Repository。
 *
 * <p>职责：把 ViewModel 需要的练习数据操作转换成对 PracticeApiService 的调用，
 * 并统一交给 ApiCallExecutor 处理响应封套、业务错误和 Token 自动刷新。</p>
 *
 * <p>本类不创建新的 Retrofit/OkHttp 实例，不保存 Activity/Fragment，也不直接操作 View。
 * 页面层只依赖本类，不直接拼接接口地址或处理 ApiResponse。</p>
 */
public class PracticeRepository {

    /** 练习入口页聚合数据全部完成后的回调。 */
    public interface LandingCallback {
        void onLoaded(PracticeLandingData data);
    }

    /** 已结束会话正确率聚合结果回调。accuracyQuestionCount 包含未作答题，不包含待批改题。 */
    public interface SessionAccuracyCallback {
        void onLoaded(int correctQuestionCount, int accuracyQuestionCount);
        void onError(ApiException error);
    }

    /** 聚合所有页时每页使用后端允许的最大 page_size，减少请求次数。 */
    private static final int ACCURACY_PAGE_SIZE = 100;

    /** 累计已结束会话的正确题数和正确率统计分母。 */
    private static class SessionAccuracyAccumulator {
        int correctQuestionCount;
        int accuracyQuestionCount;
    }

    private final PracticeApiService practiceApi;
    private final StatisticsApiService statisticsApi;

    /**
     * 创建练习数据仓库。
     *
     * @param practiceApi   项目已有的练习接口声明
     * @param statisticsApi 项目已有的用户统计接口声明
     */
    public PracticeRepository(PracticeApiService practiceApi,
                              StatisticsApiService statisticsApi) {
        this.practiceApi = practiceApi;
        this.statisticsApi = statisticsApi;
    }

    /** 并行加载练习入口需要的数据，单个接口失败不会丢弃其他成功结果。 */
    public void loadLanding(LandingCallback callback) {
        final PracticeLandingData data = new PracticeLandingData();
        // 题库、进行中会话、试卷、个人统计、按整卷口径聚合的正确率，共五组数据。
        final AtomicInteger pending = new AtomicInteger(5);
        final AtomicBoolean delivered = new AtomicBoolean(false);
        Runnable finishOne = () -> {
            if (pending.decrementAndGet() == 0 && delivered.compareAndSet(false, true)) {
                callback.onLoaded(data);
            }
        };

        ApiCallExecutor.enqueue(practiceApi.getQuestionBanks(1, 100, null),
                new ApiCallback<PageResponse<QuestionBank>>() {
                    @Override public void onSuccess(PageResponse<QuestionBank> result) {
                        data.setQuestionBanks(result == null ? null : result.getItems());
                        finishOne.run();
                    }
                    @Override public void onError(ApiException error) {
                        data.addError(error.getMessage());
                        finishOne.run();
                    }
                });

        ApiCallExecutor.enqueue(practiceApi.getSessions("in_progress", 1, 10),
                new ApiCallback<PageResponse<SessionListItem>>() {
                    @Override public void onSuccess(PageResponse<SessionListItem> result) {
                        data.setActiveSessions(result == null ? null : result.getItems());
                        finishOne.run();
                    }
                    @Override public void onError(ApiException error) {
                        data.addError(error.getMessage());
                        finishOne.run();
                    }
                });

        ApiCallExecutor.enqueue(practiceApi.getPapers(1, 20),
                new ApiCallback<PageResponse<PaperListItem>>() {
                    @Override public void onSuccess(PageResponse<PaperListItem> result) {
                        data.setPapers(result == null ? null : result.getItems());
                        finishOne.run();
                    }
                    @Override public void onError(ApiException error) {
                        data.addError(error.getMessage());
                        finishOne.run();
                    }
                });

        ApiCallExecutor.enqueue(statisticsApi.getMyStatistics(),
                new ApiCallback<UserStatisticsResponse>() {
                    @Override public void onSuccess(UserStatisticsResponse result) {
                        data.setStatistics(result);
                        finishOne.run();
                    }
                    @Override public void onError(ApiException error) {
                        data.addError(error.getMessage());
                        finishOne.run();
                    }
                });

        // 用户统计接口的 accuracy 只按已提交且已判分的记录计算，会漏掉整卷中的空题。
        // 这里改为汇总 completed + abandoned 会话，按“正确 / (正确 + 错误 + 未作答)”计算。
        getTerminalSessionAccuracy(new SessionAccuracyCallback() {
            @Override
            public void onLoaded(int correctQuestionCount, int accuracyQuestionCount) {
                data.setTerminalSessionAccuracy(correctQuestionCount, accuracyQuestionCount);
                finishOne.run();
            }

            @Override
            public void onError(ApiException error) {
                data.addError(error == null ? "练习正确率暂时无法加载" : error.getMessage());
                finishOne.run();
            }
        });
    }

    /**
     * 分页获取当前用户的练习会话记录。
     * status 为 null 时查全部；否则传 in_progress/completed/abandoned。
     */
    public void getSessions(String status, int page, int pageSize,
                            ApiCallback<PageResponse<SessionListItem>> callback) {
        ApiCallExecutor.enqueue(practiceApi.getSessions(status, page, pageSize), callback);
    }

    /** 分页获取本人试卷，用于把 session.paper_id 映射为页面显示的试卷标题。 */
    public void getPapers(int page, int pageSize,
                          ApiCallback<PageResponse<PaperListItem>> callback) {
        ApiCallExecutor.enqueue(practiceApi.getPapers(page, pageSize), callback);
    }

    /** 获取个人统计摘要，提供总练习次数与答题数；正确率另按整卷会话汇总。 */
    public void getMyStatistics(ApiCallback<UserStatisticsResponse> callback) {
        ApiCallExecutor.enqueue(statisticsApi.getMyStatistics(), callback);
    }

    /**
     * 汇总所有已结束练习（已完成 + 已放弃）的正确率。
     *
     * <p>当前用户统计接口 answer_summary.accuracy 的分母是已提交的判分次数，
     * 因此一道题答对、其余题目空白时仍可能返回 100%。本方法直接按会话题量计算：
     * 每个会话的未作答题计入错误，待人工批改题单独排除，最后使用总正确数 / 总统计题数，
     * 采用加权汇总，避免简单平均每份试卷百分比造成偏差。分母由正确 + 错误 + 未作答构成。</p>
     *
     * <p>进行中的会话暂不纳入统计，因为用户仍然可以继续作答；完成或主动放弃后才固定结果。</p>
     */
    public void getTerminalSessionAccuracy(SessionAccuracyCallback callback) {
        SessionAccuracyAccumulator accumulator = new SessionAccuracyAccumulator();
        loadSessionAccuracyPage("completed", 1, accumulator, new Runnable() {
            @Override
            public void run() {
                loadSessionAccuracyPage("abandoned", 1, accumulator, new Runnable() {
                    @Override
                    public void run() {
                        callback.onLoaded(accumulator.correctQuestionCount,
                                accumulator.accuracyQuestionCount);
                    }
                }, callback);
            }
        }, callback);
    }

    /** 分页读取某一种终态会话，并把每题统计累计到同一个累加器。 */
    private void loadSessionAccuracyPage(String status,
                                         int page,
                                         SessionAccuracyAccumulator accumulator,
                                         Runnable onStatusFinished,
                                         SessionAccuracyCallback callback) {
        ApiCallExecutor.enqueue(practiceApi.getSessions(status, page, ACCURACY_PAGE_SIZE),
                new ApiCallback<PageResponse<SessionListItem>>() {
                    @Override
                    public void onSuccess(PageResponse<SessionListItem> result) {
                        if (result == null) {
                            callback.onError(new ApiException(0, null, "练习记录数据为空，无法计算正确率", null));
                            return;
                        }

                        if (result.getItems() != null) {
                            for (SessionListItem session : result.getItems()) {
                                if (session == null) continue;

                                int total = Math.max(0, session.getTotalCount());
                                int correct = Math.max(0, session.getCorrectCount());
                                int incorrect = Math.max(0, session.getIncorrectCount());
                                int answered = PracticeAccuracyCalculator.getEffectiveAnsweredCount(
                                        session.getAnsweredCount(), correct, incorrect,
                                        session.getUngradedCount());

                                // 空题并入错误数；待批改题属于已作答，不参与正确率分母。
                                int wrongIncludingUnanswered = PracticeAccuracyCalculator
                                        .getIncorrectIncludingUnanswered(incorrect, total, answered);
                                int denominator = Math.min(total, correct) + wrongIncludingUnanswered;
                                if (denominator > 0) {
                                    accumulator.correctQuestionCount += Math.min(correct, denominator);
                                    accumulator.accuracyQuestionCount += denominator;
                                }
                            }
                        }

                        int totalRecords = result.getTotal();
                        boolean hasNext = result.getItems() != null
                                && !result.getItems().isEmpty()
                                && page * ACCURACY_PAGE_SIZE < totalRecords;
                        if (hasNext) {
                            loadSessionAccuracyPage(status, page + 1, accumulator,
                                    onStatusFinished, callback);
                        } else {
                            onStatusFinished.run();
                        }
                    }

                    @Override
                    public void onError(ApiException error) {
                        callback.onError(error);
                    }
                });
    }

    /** 获取开放练习题库，供组卷页面使用。 */
    public void getQuestionBanks(ApiCallback<PageResponse<QuestionBank>> callback) {
        ApiCallExecutor.enqueue(practiceApi.getQuestionBanks(1, 100, null), callback);
    }

    /** 获取指定题库中可供组卷筛选的知识点。 */
    public void getKnowledgePoints(int bankId, ApiCallback<KnowledgePointsResponse> callback) {
        ApiCallExecutor.enqueue(practiceApi.getQuestionBankKnowledgePoints(bankId), callback);
    }

    /** 创建试卷快照并由后端自动创建首次练习会话。 */
    public void assemblePaper(String idempotencyKey,
                              AssemblePaperRequest request,
                              ApiCallback<AssemblePaperResponse> callback) {
        ApiCallExecutor.enqueue(practiceApi.assemblePaper(idempotencyKey, request), callback);
    }

    /** 恢复一个正在进行的会话；用于练习入口的“继续练习”。 */
    public void resumeSession(int sessionId, ApiCallback<SessionResponse> callback) {
        ApiCallExecutor.enqueue(practiceApi.resumeSession(sessionId), callback);
    }

    /** 获取会话详情：题目快照、草稿、标记和答题状态都从这里读取。 */
    public void getSessionDetail(int sessionId, ApiCallback<SessionDetailResponse> callback) {
        ApiCallExecutor.enqueue(practiceApi.getSessionDetail(sessionId), callback);
    }

    /** 提交当前题答案，由后端按照试卷快照判分。 */
    public void submitAnswer(int sessionId, int paperItemId,
                             SubmitAnswerRequest request,
                             ApiCallback<SubmitAnswerResponse> callback) {
        ApiCallExecutor.enqueue(practiceApi.submitAnswer(sessionId, paperItemId, request), callback);
    }

    /** 保存当前题草稿；不会判分，也不会计入已答题数量。 */
    public void saveDraft(int sessionId, int paperItemId,
                          DraftSaveRequest request,
                          ApiCallback<DraftSaveResponse> callback) {
        ApiCallExecutor.enqueue(practiceApi.saveDraft(sessionId, paperItemId, request), callback);
    }

    /** 标记或取消标记当前题。 */
    public void markItem(int sessionId, int paperItemId,
                         MarkRequest request,
                         ApiCallback<MarkItemResponse> callback) {
        ApiCallExecutor.enqueue(practiceApi.markItem(sessionId, paperItemId, request), callback);
    }

    /** 更新当前题序，供下次恢复练习时定位。 */
    public void updateProgress(int sessionId, int currentOrder,
                               ApiCallback<ProgressUpdateResponse> callback) {
        ApiCallExecutor.enqueue(practiceApi.updateProgress(
                sessionId, new ProgressRequest(currentOrder)), callback);
    }

    /** 完成本次练习会话，后端会将会话转为 completed。 */
    public void completeSession(int sessionId, ApiCallback<SessionResponse> callback) {
        ApiCallExecutor.enqueue(practiceApi.completeSession(sessionId), callback);
    }

    /** 获取整卷结果和答案解析；通常在 completeSession 成功后调用。 */
    public void getSessionResult(int sessionId, ApiCallback<SessionResultResponse> callback) {
        ApiCallExecutor.enqueue(practiceApi.getSessionResult(sessionId), callback);
    }

    /** 获取会话中每次提交的答题记录，供后续记录页或详细回顾使用。 */
    public void getSessionAnswers(int sessionId, ApiCallback<SessionAnswersResponse> callback) {
        ApiCallExecutor.enqueue(practiceApi.getSessionAnswers(sessionId), callback);
    }

    /** 对已存在的试卷新建一轮练习会话。 */
    public void createPaperSession(int paperId, ApiCallback<SessionResponse> callback) {
        ApiCallExecutor.enqueue(practiceApi.createPaperSession(paperId), callback);
    }
}
