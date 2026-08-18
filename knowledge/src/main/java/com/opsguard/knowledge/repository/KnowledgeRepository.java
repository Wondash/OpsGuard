package com.opsguard.knowledge.repository;

import com.opsguard.knowledge.model.KnownIncident;
import com.opsguard.knowledge.model.Runbook;
import com.opsguard.knowledge.model.ServiceAsset;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 知识库数据仓库（MyBatis 持久化）。
 * <p>把台账 / 处置手册 / 历史案例 的读写落到 MySQL（opsguard 库），
 * 通过 {@link RunbookMapper} / {@link KnownIncidentMapper} / {@link ServiceAssetMapper} 访问。
 * 种子数据由 knowledge 模块启动时的 data.sql 初始化（幂等）。
 * 生产可在此之上叠加 pgvector 向量检索（相似案例、HyDE/重排）。
 */
@Repository
public class KnowledgeRepository {

    private final RunbookMapper runbookMapper;
    private final KnownIncidentMapper incidentMapper;
    private final ServiceAssetMapper assetMapper;

    public KnowledgeRepository(RunbookMapper runbookMapper,
                               KnownIncidentMapper incidentMapper,
                               ServiceAssetMapper assetMapper) {
        this.runbookMapper = runbookMapper;
        this.incidentMapper = incidentMapper;
        this.assetMapper = assetMapper;
    }

    /** 按 id 查处置手册（从 DB） */
    public Runbook findRunbook(String id) {
        return runbookMapper.findById(id);
    }

    /** 关键字检索处置手册（从 DB） */
    public List<Runbook> searchRunbooks(String keyword) {
        return runbookMapper.search(keyword == null ? "" : keyword);
    }

    /** 全部历史案例（从 DB） */
    public List<KnownIncident> listIncidents() {
        return incidentMapper.findAll();
    }

    /** 关键字检索历史案例（从 DB） */
    public List<KnownIncident> searchIncidents(String keyword) {
        return incidentMapper.search(keyword == null ? "" : keyword);
    }

    /** 按服务名查台账（从 DB） */
    public ServiceAsset findAsset(String serviceName) {
        return assetMapper.findByName(serviceName);
    }

    /** 全部台账（从 DB） */
    public List<ServiceAsset> listAssets() {
        return assetMapper.findAll();
    }
}
