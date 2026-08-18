package com.opsguard.knowledge.repository;

import com.opsguard.knowledge.model.Runbook;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 处置手册(runbook) 表 Mapper。
 * <p>处置 Agent 使用的手册数据持久化在 MySQL，由该 Mapper 查询。
 */
@Mapper
public interface RunbookMapper {

    /** 按 id 查单个手册 */
    @Select("SELECT id, title, applicable_type AS applicableType, steps, owner, updated_at AS updatedAt " +
            "FROM runbook WHERE id = #{id}")
    Runbook findById(@Param("id") String id);

    /** 关键字模糊检索（标题/适用场景） */
    @Select("SELECT id, title, applicable_type AS applicableType, steps, owner, updated_at AS updatedAt " +
            "FROM runbook " +
            "WHERE title LIKE CONCAT('%', #{keyword}, '%') " +
            "   OR applicable_type LIKE CONCAT('%', #{keyword}, '%')")
    List<Runbook> search(@Param("keyword") String keyword);
}
