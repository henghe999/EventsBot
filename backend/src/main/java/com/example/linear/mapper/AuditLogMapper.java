package com.example.linear.mapper;

import com.example.linear.entity.AuditLog;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class AuditLogMapper {

    private final BaseMapperSupport support;

    public Long insert(AuditLog auditLog) {
        String sql = """
            INSERT INTO audit_logs(operator_id, operator_role, action, target_type, target_id, detail, ip, created_at)
            VALUES(:operatorId, :operatorRole, :action, :targetType, :targetId, :detail, :ip, :createdAt)
            """;
        Map<String, Object> params = support.newParams();
        params.put("operatorId", auditLog.getOperatorId());
        params.put("operatorRole", auditLog.getOperatorRole());
        params.put("action", auditLog.getAction());
        params.put("targetType", auditLog.getTargetType());
        params.put("targetId", auditLog.getTargetId());
        params.put("detail", auditLog.getDetail());
        params.put("ip", auditLog.getIp());
        params.put("createdAt", support.timestamp(auditLog.getCreatedAt()));
        return support.insertAndReturnId(sql, params);
    }
}
