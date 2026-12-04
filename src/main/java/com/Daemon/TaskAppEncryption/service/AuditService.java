package com.Daemon.TaskAppEncryption.service;

import com.Daemon.TaskAppEncryption.entity.AuditLog;
import com.Daemon.TaskAppEncryption.entity.User;
import com.Daemon.TaskAppEncryption.enums.AuditAction;
import com.Daemon.TaskAppEncryption.repository.AuditLogRepository;
import com.Daemon.TaskAppEncryption.repository.UserRepository;
import com.Daemon.TaskAppEncryption.dto.ApiModels.AuditView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.slf4j.LoggerFactory;
import org.slf4j.Logger;
import java.util.*;
@Service @RequiredArgsConstructor
public class AuditService {
    private static final Logger LOG=LoggerFactory.getLogger(AuditService.class);
    private final AuditLogRepository logs;
    private final UserRepository users;
    @Transactional public void record(User user, AuditAction action, UUID target) {
        logs.save(AuditLog.builder().user(user).action(action).targetId(target).build());
        LOG.info("audit action={} actor={} target={}",action,user==null?null:user.getId(),target);
    }
    @Transactional public void authenticationFailure(String username) {
        record(users.findByUsername(username).orElse(null),AuditAction.LOGIN_FAILED,null);
    }
    @Transactional(readOnly=true) public List<AuditView> mine(UUID user) {
        return logs.findAllByUser_IdOrderByTimestampDesc(user).stream().map(AuditService::view).toList();
    }
    @Transactional(readOnly=true) public List<AuditView> all() {
        return logs.findAll(org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC,"timestamp")).stream().map(AuditService::view).toList();
    }
    private static AuditView view(AuditLog a) { return new AuditView(a.getId(),a.getUser()==null?null:a.getUser().getId(),a.getAction(),a.getTargetId(),a.getTimestamp()); }
}
