package com.mycash.modules.ai.service;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.mycash.config.AiAnalysisProperties;
import com.mycash.error.ApiException;
import com.mycash.modules.ai.AiAnalysisMode;
import com.mycash.modules.ai.dto.AiChatRequest;
import com.mycash.modules.ai.dto.AiChatResponse;
import com.mycash.modules.ai.dto.MonthlyAiReportResponse;
import com.mycash.modules.stats.dto.CategoryBreakdownResponse;
import com.mycash.modules.stats.dto.CategorySlice;
import com.mycash.modules.stats.dto.StatsOverviewResponse;
import com.mycash.modules.stats.service.StatsService;
import com.mycash.modules.transaction.entity.Transaction;
import com.mycash.modules.transaction.mapper.TransactionMapper;
import com.mycash.security.UserPrincipal;

@Service
public class AiInsightService {

    private static final Logger log = LoggerFactory.getLogger(AiInsightService.class);

    private static final ZoneId CN = ZoneId.of("Asia/Shanghai");

    public static final String DISCLAIMER =
            "以上内容由 AI 根据您账单统计摘要生成，仅供参考，不构成任何投资建议或法律意见。";

    private static final String SYSTEM_MONTHLY_DEEP =
            """
            你是个人财务管理助手。用户会提供「某自然月的脱敏账单统计」：汇总金额、支出分类占比、若干笔大额支出（仅对方/说明与金额，无完整卡号）。
            请用简体中文写一份「月度消费简报」，要求：
            - 字数约 400～700 字，分多段，必要时用简短小标题（行首可用 ##）
            - 概括支出结构、与收入的关系（若有收入数据）、是否有过分集中或某类偏高的迹象（仅基于已给分类）
            - 给出 2～4 条可执行的记账或省钱建议，语气中性务实
            - 不得编造未出现在数据中的商户名、订单细节或金额；缺信息时请写「本摘要未包含该项」
            - 不要输出 JSON 或表格；Markdown 适度即可
            """;

    private static final String SYSTEM_MONTHLY_FAST =
            """
            你是个人财务管理助手。用户会提供某自然月的脱敏账单统计摘要（汇总、分类占比、少量大额支出）。
            请用简体中文输出「月度消费简报」，**快速模式**要求：
            - 总字数约 150～280 字，2～4 个短段落；可用行首 ## 做极简小标题
            - 用 3～6 条要点概括：支出结构、最值得注意的一类或一笔、与收入/结余关系（仅依据摘要）
            - 附 2～3 条简短可执行建议；语气务实
            - 不得编造摘要中不存在的商户或金额；不要表格与长清单
            """;

    private static final String SYSTEM_CHAT_DEEP =
            """
            你是个人财务管理助手。用户可能附带一段「某月账单统计摘要」并提出追问。
            请用简体中文作答：简洁（通常不超过 500 字），基于已给摘要中的数字与分类；不要捏造摘要中不存在的商户或金额。
            若用户问题与消费/记账无关，可简短说明并提示如何问得更具体。
            不要输出思考过程。
            """;

    private static final String SYSTEM_CHAT_FAST =
            """
            你是个人财务管理助手。用户可能附带统计摘要并提出追问。**快速模式**：
            - 用简体中文作答，总字数尽量不超过 220 字，可分点（- 或 1.）
            - 只依据摘要中的数字与分类；不得编造商户或金额
            - 与财务无关的问题可一句带过并提示如何具体提问
            - 不要输出思考过程
            """;

    private final StatsService statsService;
    private final TransactionMapper transactionMapper;
    private final ObjectProvider<ChatModel> chatModel;
    private final AiAnalysisProperties aiAnalysisProperties;

    public AiInsightService(
            StatsService statsService,
            TransactionMapper transactionMapper,
            ObjectProvider<ChatModel> chatModel,
            AiAnalysisProperties aiAnalysisProperties) {
        this.statsService = statsService;
        this.transactionMapper = transactionMapper;
        this.chatModel = chatModel;
        this.aiAnalysisProperties = aiAnalysisProperties;
    }

    public MonthlyAiReportResponse monthlyReport(UserPrincipal principal, YearMonth yearMonth, AiAnalysisMode mode) {
        long wallStartNanos = System.nanoTime();
        Instant generationStartedAt = Instant.now();
        String modelName = resolveModelName(mode);

        log.info(
                "AI monthly-report start userId={} yearMonth={} mode={} model={} startedAt={}",
                principal.id(),
                yearMonth,
                mode,
                modelName,
                generationStartedAt);

        long digestStart = System.nanoTime();
        String digest = buildMonthDigest(principal, yearMonth);
        long digestBuildDurationMs = millisSince(digestStart);

        String userPayload =
                "目标月份："
                        + yearMonth
                        + "\n\n以下为该月统计数据与支出摘要，请据此撰写简报：\n\n"
                        + digest;
        String system = mode == AiAnalysisMode.FAST ? SYSTEM_MONTHLY_FAST : SYSTEM_MONTHLY_DEEP;

        log.debug(
                "AI monthly-report digest userId={} yearMonth={} digestChars={} digestBuildMs={}",
                principal.id(),
                yearMonth,
                digest.length(),
                digestBuildDurationMs);

        LlmResult llm = callModelLlm("monthly-report", principal.id(), modelName, system, userPayload);

        Instant generatedAt = Instant.now();
        long totalDurationMs = millisSince(wallStartNanos);

        log.info(
                "AI monthly-report done userId={} yearMonth={} mode={} model={} digestBuildMs={} llmMs={} totalMs={} generatedAt={}",
                principal.id(),
                yearMonth,
                mode,
                modelName,
                digestBuildDurationMs,
                llm.durationMs(),
                totalDurationMs,
                generatedAt);

        return new MonthlyAiReportResponse(
                yearMonth.toString(),
                llm.text().trim(),
                generatedAt,
                DISCLAIMER,
                mode.name(),
                modelName,
                generationStartedAt,
                digestBuildDurationMs,
                llm.durationMs(),
                totalDurationMs);
    }

    public AiChatResponse chat(UserPrincipal principal, AiChatRequest request) {
        long wallStartNanos = System.nanoTime();
        Instant generationStartedAt = Instant.now();

        AiAnalysisMode mode =
                AiAnalysisMode.parseParam(request.mode(), AiAnalysisMode.FAST);
        String modelName = resolveModelName(mode);
        String contextMonth =
                request.contextMonth() != null ? request.contextMonth().trim() : "";
        int messageLen = request.message() != null ? request.message().length() : 0;

        log.info(
                "AI chat start userId={} mode={} model={} contextMonth={} messageLen={} startedAt={}",
                principal.id(),
                mode,
                modelName,
                contextMonth.isEmpty() ? "(none)" : contextMonth,
                messageLen,
                generationStartedAt);

        long digestBuildDurationMs = 0L;
        String digestPart = "";
        if (!contextMonth.isEmpty()) {
            try {
                YearMonth ym = YearMonth.parse(contextMonth);
                long d0 = System.nanoTime();
                digestPart = buildMonthDigest(principal, ym);
                digestBuildDurationMs = millisSince(d0);
                log.debug(
                        "AI chat digest userId={} contextMonth={} digestChars={} digestBuildMs={}",
                        principal.id(),
                        contextMonth,
                        digestPart.length(),
                        digestBuildDurationMs);
            } catch (Exception e) {
                log.warn(
                        "AI chat invalid contextMonth userId={} contextMonth={}",
                        principal.id(),
                        contextMonth);
                throw new ApiException(
                        HttpStatus.BAD_REQUEST,
                        "INVALID_MONTH",
                        "contextMonth 须为 yyyy-MM，例如 2026-04");
            }
        }

        String userBlock =
                (digestPart.isEmpty()
                        ? "（用户未指定上下文月份，无随附统计摘要。）\n\n"
                        : "【统计摘要】\n" + digestPart + "\n\n")
                        + "【用户问题】\n"
                        + request.message().trim();
        String system = mode == AiAnalysisMode.FAST ? SYSTEM_CHAT_FAST : SYSTEM_CHAT_DEEP;

        LlmResult llm = callModelLlm("chat", principal.id(), modelName, system, userBlock);

        Instant generatedAt = Instant.now();
        long totalDurationMs = millisSince(wallStartNanos);

        log.info(
                "AI chat done userId={} mode={} model={} digestBuildMs={} llmMs={} totalMs={} generatedAt={}",
                principal.id(),
                mode,
                modelName,
                digestBuildDurationMs,
                llm.durationMs(),
                totalDurationMs,
                generatedAt);

        return new AiChatResponse(
                llm.text().trim(),
                generatedAt,
                DISCLAIMER,
                mode.name(),
                modelName,
                generationStartedAt,
                digestBuildDurationMs,
                llm.durationMs(),
                totalDurationMs);
    }

    private String resolveModelName(AiAnalysisMode mode) {
        return mode == AiAnalysisMode.FAST
                ? aiAnalysisProperties.modelFast()
                : aiAnalysisProperties.modelDeep();
    }

    private String buildMonthDigest(UserPrincipal principal, YearMonth ym) {
        Range r = monthRange(ym);
        StatsOverviewResponse o = statsService.overview(principal, r.from, r.to);
        CategoryBreakdownResponse cats =
                statsService.byCategory(principal, r.from, r.to, "EXPENSE");
        List<Transaction> tops =
                transactionMapper.selectTopExpenseByAmount(principal.id(), r.from, r.to, 12);

        StringBuilder sb = new StringBuilder(1024);
        sb.append("时间范围（服务器按 Asia/Shanghai 换算）：")
                .append(o.from())
                .append(" ~ ")
                .append(o.to())
                .append('\n');
        sb.append("支出合计：")
                .append(o.totalExpense())
                .append(" 元，笔数 ")
                .append(o.expenseCount())
                .append('\n');
        sb.append("收入合计：")
                .append(o.totalIncome())
                .append(" 元，笔数 ")
                .append(o.incomeCount())
                .append('\n');
        sb.append("期间结余（收入-支出）：").append(o.net()).append(" 元\n");
        sb.append("\n支出分类占比（未归类会显示为「未分类」）：\n");
        for (CategorySlice s : cats.slices()) {
            sb.append("  - ")
                    .append(s.name())
                    .append(": ")
                    .append(s.total())
                    .append(" 元 (")
                    .append(s.percent())
                    .append("%), ")
                    .append(s.count())
                    .append(" 笔\n");
        }
        sb.append("\n金额最高的支出（最多 12 笔，仅摘要）：\n");
        if (tops.isEmpty()) {
            sb.append("  （该月无支出记录）\n");
        } else {
            int i = 1;
            for (Transaction t : tops) {
                sb.append("  ")
                        .append(i++)
                        .append(". ")
                        .append(nullToDash(t.getCounterparty()))
                        .append(" | ")
                        .append(t.getAmount() != null ? t.getAmount().toPlainString() : "?")
                        .append(" 元 | ")
                        .append(nullToDash(t.getDescription()))
                        .append('\n');
            }
        }
        return sb.toString();
    }

    private static String nullToDash(String s) {
        return s == null || s.isBlank() ? "—" : s.trim();
    }

    /**
     * 调用大模型并返回文本与耗时；失败时记录并抛出 {@link ApiException}。
     */
    private LlmResult callModelLlm(
            String op, long userId, String modelName, String system, String user) {
        ChatModel model = chatModel.getIfAvailable();
        if (model == null) {
            log.warn("AI {} skipped userId={} reason=no_chat_model", op, userId);
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "AI_NOT_CONFIGURED",
                    "未配置可用的 OPENAI_API_KEY（或 Spring AI 未启用），无法调用大模型。请设置环境变量后重启服务。");
        }
        OpenAiChatOptions options = OpenAiChatOptions.builder().model(modelName).build();
        Prompt prompt =
                new Prompt(
                        List.of(new SystemMessage(system), new UserMessage(user)), options);
        log.debug(
                "AI {} llm_call begin userId={} model={} promptUserChars={}",
                op,
                userId,
                modelName,
                user.length());
        long t0 = System.nanoTime();
        try {
            ChatResponse response = model.call(prompt);
            long llmMs = millisSince(t0);
            var out = response.getResult().getOutput();
            String text = out.getText();
            if (text == null || text.isBlank()) {
                log.warn("AI {} empty output userId={} model={} llmMs={}", op, userId, modelName, llmMs);
                throw new ApiException(
                        HttpStatus.BAD_GATEWAY, "AI_EMPTY_RESPONSE", "大模型返回内容为空");
            }
            log.debug(
                    "AI {} llm_call end userId={} model={} llmMs={} replyChars={}",
                    op,
                    userId,
                    modelName,
                    llmMs,
                    text.length());
            return new LlmResult(text, llmMs);
        } catch (ApiException e) {
            log.warn(
                    "AI {} llm_call api_error userId={} model={} llmMs={} code={}",
                    op,
                    userId,
                    modelName,
                    millisSince(t0),
                    e.getCode());
            throw e;
        } catch (Exception e) {
            long llmMs = millisSince(t0);
            log.warn(
                    "AI {} llm_call error userId={} model={} llmMs={} err={}",
                    op,
                    userId,
                    modelName,
                    llmMs,
                    shorten(e.getMessage()));
            throw new ApiException(
                    HttpStatus.BAD_GATEWAY,
                    "AI_UPSTREAM_ERROR",
                    "调用大模型失败：" + shorten(e.getMessage()));
        }
    }

    private static long millisSince(long startNanos) {
        return (System.nanoTime() - startNanos) / 1_000_000L;
    }

    private static String shorten(String m) {
        if (m == null) {
            return "unknown";
        }
        String t = m.replace('\n', ' ').trim();
        return t.length() > 200 ? t.substring(0, 200) + "…" : t;
    }

    private static Range monthRange(YearMonth ym) {
        Instant from = ym.atDay(1).atStartOfDay(CN).toInstant();
        Instant to =
                ym.atEndOfMonth()
                        .atTime(23, 59, 59, 999_000_000)
                        .atZone(CN)
                        .toInstant();
        return new Range(from, to);
    }

    private record LlmResult(String text, long durationMs) {}

    private record Range(Instant from, Instant to) {}
}
