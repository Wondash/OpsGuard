package com.opsguard.knowledge.repository;

import com.opsguard.knowledge.model.KnownIncident;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 历史故障案例(runbook) 表 Mapper。
 * <p>knowledge 模块的表数据持久化在 MySQL（opsguard 库），由该 Mapper 增删查。
 * 种子数据来自 data.sql，可重复执行（幂等）。
 */
@Mapper
public interface KnownIncidentMapper {

    /** 查询全部案例 */
    @Select("SELECT id, title, symptom, root_cause AS rootCause, resolution, closed_at AS closedAt FROM known_incident ORDER BY closed_at DESC")
    List<KnownIncident> findAll();

    /** 关键字模糊检索（标题/现象/根因），模拟相似案例检索 */
    @Select("SELECT id, title, symptom, root_cause AS rootCause, resolution, closed_at AS closedAt " +
            "FROM known_incident " +
            "WHERE title LIKE CONCAT('%', #{keyword}, '%') " +
            "   OR symptom LIKE CONCAT('%', #{keyword}, '%') " +
            "   OR root_cause LIKE CONCAT('%', #{keyword}, '%')")
    List<KnownIncident> search(@Param("keyword") String keyword);
}
