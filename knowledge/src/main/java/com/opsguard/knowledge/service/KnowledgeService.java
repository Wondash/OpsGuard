package com.opsguard.knowledge.service;

import com.opsguard.knowledge.model.KnownIncident;
import com.opsguard.knowledge.model.Runbook;
import com.opsguard.knowledge.model.ServiceAsset;
import com.opsguard.knowledge.repository.KnowledgeRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 知识检索服务：为研判 Agent / 处置 Agent 提供上下文检索。
 * <p>demo 用内存仓库 + 关键字检索；生产由 pgvector 向量库（相似案例检索、支持 HyDE/重排）
 * 承载，统一暴露"给定告警上下文，返回相关手册与相似案例"。
 */
@Service
public class KnowledgeService {

    private static final Logger log = LoggerFactory.getLogger(KnowledgeService.class);
    private final KnowledgeRepository repository;

    public KnowledgeService(KnowledgeRepository repository) {
        this.repository = repository;
    }

    /**
     * 综合检索：根据告警关键字同时返回 相关处置手册 + 相似历史案例 + 服务台账。
     * 供演示"研判如何借力知识库"。
     */
    public String buildContext(String serviceName, String keyword) {
        log.info("[知识库] 检索: 服务[{}] 关键字[{}]", serviceName, keyword);

        StringBuilder sb = new StringBuilder("---- 知识上下文 ----\n");

        List<Runbook> runbooks = repository.searchRunbooks(keyword);
        if (!runbooks.isEmpty()) {
            sb.append("[处置手册]\n");
            runbooks.forEach(r -> sb.append(" - ").append(r.title()).append(": ").append(r.owner()).append('\n'));
        }

        List<KnownIncident> incidents = repository.searchIncidents(keyword);
        if (!incidents.isEmpty()) {
            sb.append("[相似历史案例]\n");
            incidents.forEach(i -> sb.append(" - ").append(i.title())
                    .append(" | 根因: ").append(i.rootCause())
                    .append(" | 处置: ").append(i.resolution()).append('\n'));
        }

        ServiceAsset asset = repository.findAsset(serviceName);
        if (asset != null) {
            sb.append("[服务台账] ").append(asset.serviceName())
                    .append("(").append(asset.serviceType()).append(") 负责人:").append(asset.owner())
                    .append(" 上游依赖:").append(asset.upstreamDeps()).append('\n');
        }

        sb.append("---- 知识上下文结束 ----");
        return sb.toString();
    }
}
