package com.opsguard.knowledge.web;

import com.opsguard.knowledge.model.Runbook;
import com.opsguard.knowledge.repository.KnowledgeRepository;
import com.opsguard.knowledge.service.KnowledgeService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 知识库 REST 接口（供 orchestrator / 前端 / 调试调用）。
 * <ul>
 *   <li>GET /api/knowledge/runbook/{id}        查单个处置手册</li>
 *   <li>GET /api/knowledge/search?service=&keyword=  综合检索构建知识上下文</li>
 *   <li>GET /api/knowledge/runbooks?keyword=   按关键字查手册列表</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/knowledge")
public class KnowledgeController {

    private final KnowledgeRepository repository;
    private final KnowledgeService service;

    public KnowledgeController(KnowledgeRepository repository, KnowledgeService service) {
        this.repository = repository;
        this.service = service;
    }

    /** 综合检索：返回知识上下文文本（含手册/相似案例/台账） */
    @GetMapping("/search")
    public Map<String, String> search(
            @RequestParam(defaultValue = "") String serviceName,
            @RequestParam(defaultValue = "") String keyword) {
        return Map.of("context", this.service.buildContext(serviceName, keyword));
    }

    /** 查单个处置手册 */
    @GetMapping("/runbook/{id}")
    public Runbook runbook(@PathVariable String id) {
        return repository.findRunbook(id);
    }

    /** 按关键字查手册列表 */
    @GetMapping("/runbooks")
    public List<Runbook> runbooks(@RequestParam(defaultValue = "") String keyword) {
        return repository.searchRunbooks(keyword);
    }
}
