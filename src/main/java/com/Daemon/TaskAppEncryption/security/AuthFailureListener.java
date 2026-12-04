package com.Daemon.TaskAppEncryption.security;

import com.Daemon.TaskAppEncryption.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AbstractAuthenticationFailureEvent;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AuthFailureListener {
    private final AuditService audit;
    @EventListener
    public void failure(AbstractAuthenticationFailureEvent event) {
        audit.authenticationFailure(event.getAuthentication().getName());
    }
}
