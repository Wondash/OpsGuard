package com.opsguard.orchestrator.repository;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * 工单表(incident_record) Mapper。
 * <p>采用"宽表 + payload JSON"双写策略：宽表列（service_name/status 等）用于
 * SQL 查询与审计，payload 列存完整 {@code IncidentRecord} JSON 用于无损还原。
 */
@Mapper
public interface IncidentMapper {

    /** 新增一条工单（写宽表索引列 + payload） */
    void insert(@Param("m") Map<String, Object> wide,
                @Param("payload") String payload,
                @Param("serviceName") String serviceName,
                @Param("status") String status,
                @Param("eventTime") java.sql.Timestamp eventTime);

    /** 更新工单的 status 与 payload（闭环推进时调用） */
    void update(@Param("id") String id,
                @Param("payload") String payload,
                @Param("status") String status);

    /** 按 id 查询 payload 文本 */
    @Select("SELECT payload FROM incident_record WHERE id = #{id}")
    String selectPayloadById(@Param("id") String id);

    /** 查询全部工单的 payload（按时间倒序，最新在前） */
    @Select("SELECT payload FROM incident_record ORDER BY event_timestamp DESC, created_at DESC")
    List<String> selectAllPayloads();

    /** 统计某状态工单数（演示外部 SQL 查询可用宽表列） */
    @Select("SELECT COUNT(*) FROM incident_record WHERE service_name = #{serviceName}")
    long countByService(@Param("serviceName") String serviceName);
}
