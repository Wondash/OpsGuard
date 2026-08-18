package com.opsguard.orchestrator.agent;

import com.opsguard.core.model.IncidentRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;

/**
 * 报告 Agent：为已处置的 {@link IncidentRecord} 生成复盘报告。
 * <p>demo 中用模板拼接关键字段生成一段可读文本；生产环境可交给 LLM
 * 结合 knowledge 检索的历史案例与处置手册生成结构化复盘（含影响面/根因/改进项）。
 */
@Component
public class ReportAgent {

    private static final Logger log = LoggerFactory.getLogger(ReportAgent.class);
    private static final DateTimeFormatter FMT = DateTimeFormatter.ISO_INSTANT;

    /**
     * 生成复盘报告文本。
     *
     * @param record 已完成处置的闭环记录
     * @return 复盘报告文本
     */
    public String generate(IncidentRecord record) {
        log.info("[报告Agent] 为工单[{}]生成复盘报告", record.id());

        String severityDesc = record.classification() == null ? "未知" : record.classification().severity().getDesc();
        String typeDesc = record.classification() == null ? "未知" : record.classification().type().getDesc();
        String advice = record.advice() == null ? "无" : record.advice().suggestionText();

        String report = String.format("""
                ========== 告警复盘报告 ==========
                工单号    : %s
                服务      : %s
                告警类型  : %s（%s）
                发生时间  : %s
                处置建议  : %s
                结论      : 该告警已完成研判与处置闭环，建议将本次处置经验回流知识库供后续检索。
                ==================================
                """,
                record.id(),
                record.event().serviceName(),
                typeDesc, severityDesc,
                FMT.format(record.event().timestamp()),
                advice);
        return report;
    }
}
