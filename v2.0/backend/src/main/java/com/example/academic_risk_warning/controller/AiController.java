package com.example.academic_risk_warning.controller;

import com.example.academic_risk_warning.common.BizException;
import com.example.academic_risk_warning.common.Result;
import com.example.academic_risk_warning.config.AiProperties;
import com.example.academic_risk_warning.security.LoginUser;
import com.example.academic_risk_warning.security.RequireRole;
import com.example.academic_risk_warning.security.UserContext;
import com.example.academic_risk_warning.service.ai.AiRunService;
import com.example.academic_risk_warning.service.ai.DifyClient;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * AI 通道探活与用量（M1 底座）。
 *
 * <p>{@code GET /api/ai/health} 不需要登录：部署体检脚本直接打它，就能知道
 * "Dify 起没起、报告工作流配没配、AI 开没开"。</p>
 */
@RestController
@RequestMapping("/api/ai")
@RequiredArgsConstructor
public class AiController {

    private final AiProperties props;
    private final DifyClient difyClient;
    private final AiRunService runService;

    @GetMapping("/health")
    public Result<Map<String, Object>> health() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("enabled", props.isEnabled());
        m.put("baseUrl", props.getBaseUrl());
        m.put("model", props.getModel());
        m.put("reportWorkflowReady", props.reportReady());
        m.put("questionWorkflowReady", props.getQuestionAppKey() != null && !props.getQuestionAppKey().isBlank());
        // 直连通道（Dify 没配时的主力）：缺 key 时这里一眼能看出来
        m.put("directReady", props.directReady());
        m.put("directBaseUrl", props.directBaseUrl());
        m.put("directModel", props.directModel());
        m.put("dailyLimit", props.getDailyLimit());
        m.put("reachable", props.isEnabled() && difyClient.reachable());
        // 只报"缺哪个变量名"，不回显任何密钥值
        m.put("missingKeys", missingKeys());
        // 每个场景实际会走哪条通道（DIFY / DIRECT / TEMPLATE），排查"为什么是模板"最直接
        m.put("scenes", scenes());
        m.put("usage", runService.summary());
        return Result.ok(m);
    }

    /**
     * 六个 AI 场景的通道规划：Dify 只接了报告 / 解释卡 / 群体报告，
     * 批改建议、AI 出题、课程问答只有直连（没有 Dify 分支），所以这三项必须有直接的模型 Key。
     */
    private Map<String, Object> scenes() {
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("report", pick(props.reportReady()));
        s.put("alertExplain", pick(props.getAlertExplainAppKey() != null && !props.getAlertExplainAppKey().isBlank()));
        s.put("groupReport", pick(props.getGroupReportAppKey() != null && !props.getGroupReportAppKey().isBlank()));
        s.put("grading", props.directReady() ? "DIRECT" : "TEMPLATE");
        s.put("question", props.directReady() ? "DIRECT" : "TEMPLATE");
        s.put("qa", props.directReady() ? "DIRECT" : "TEMPLATE");
        return s;
    }

    private String pick(boolean difyReady) {
        if (difyReady) {
            return "DIFY";
        }
        return props.directReady() ? "DIRECT" : "TEMPLATE";
    }

    /** 当前缺哪些注入项（变量名清单，给部署体检与手册用） */
    private java.util.List<String> missingKeys() {
        java.util.List<String> miss = new java.util.ArrayList<>();
        if (!props.directReady()) {
            miss.add("AI_LLM_KEY（或 AI_DASHSCOPE_KEY）");
        }
        if (blank(props.getReportAppKey())) {
            miss.add("AI_REPORT_APP_KEY");
        }
        if (blank(props.getQuestionAppKey())) {
            miss.add("AI_QUESTION_APP_KEY");
        }
        if (blank(props.getChatAppKey())) {
            miss.add("AI_CHAT_APP_KEY");
        }
        if (blank(props.getAlertExplainAppKey())) {
            miss.add("AI_ALERT_APP_KEY");
        }
        if (blank(props.getGroupReportAppKey())) {
            miss.add("AI_GROUP_REPORT_APP_KEY");
        }
        return miss;
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    /** 生成期间轮询：当前用户在该场景下的最新 ai_run 与步骤。 */
    @GetMapping("/runs/latest")
    public Result<Map<String, Object>> latestRun(@RequestParam String scene) {
        LoginUser user = UserContext.require();
        if (!sceneAllowed(user.getRole(), scene)) {
            throw new BizException(403, "当前角色无权查看该场景的运行步骤");
        }
        Long operatorId = user.getRefId() != null ? user.getRefId() : user.getAccountId();
        return Result.ok(runService.latest(operatorId, scene));
    }

    /** 运行步骤按角色隔离；同一 refId 在不同角色间可能重复，不能只按 operator_id 放行。 */
    private static boolean sceneAllowed(String role, String scene) {
        if (role == null || scene == null) {
            return false;
        }
        return switch (scene) {
            case "GROUP_REPORT" -> "TEACHER".equals(role) || "COUNSELOR".equals(role);
            case "STUDENT_TERM" -> "COUNSELOR".equals(role);
            case "REPORT", "QA" -> "STUDENT".equals(role);
            case "GRADING", "QUESTION" -> "TEACHER".equals(role);
            default -> false;
        };
    }

    @GetMapping("/usage")
    @RequireRole("ADMIN")
    public Result<Map<String, Object>> usage() {
        return Result.ok(runService.summary());
    }

    /** 手动触发一次探活（前端"测试连接"按钮用） */
    @PostMapping("/ping")
    public Result<Map<String, Object>> ping(@RequestBody(required = false) Map<String, Object> body) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("reachable", difyClient.reachable());
        m.put("baseUrl", props.getBaseUrl());
        return Result.ok(m);
    }
}
