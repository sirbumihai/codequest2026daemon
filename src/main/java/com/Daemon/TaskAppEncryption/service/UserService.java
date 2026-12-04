package com.Daemon.TaskAppEncryption.service;

import com.Daemon.TaskAppEncryption.entity.User;
import com.Daemon.TaskAppEncryption.enums.AuditAction;
import com.Daemon.TaskAppEncryption.enums.Role;
import com.Daemon.TaskAppEncryption.repository.GroupMemberRepository;
import com.Daemon.TaskAppEncryption.repository.GroupRepository;
import com.Daemon.TaskAppEncryption.repository.UserRepository;
import com.Daemon.TaskAppEncryption.dto.ApiModels.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import java.util.*;
import static com.Daemon.TaskAppEncryption.service.ApiAccess.*;
@Service @RequiredArgsConstructor
public class UserService {
    private final UserRepository users;
    private final GroupRepository groups;
    private final GroupMemberRepository members;
    private final ApiAccess access;
    private final AuditService audit;
    public static PublicUser view(User u) { return new PublicUser(u.getId(),u.getUsername(),u.getRole(),u.getPublicKeyEnc(),u.getPublicKeySign(),u.isActive()); }
    @Transactional(readOnly=true) public List<PublicUser> list() { return users.findAll().stream().map(UserService::view).toList(); }
    @Transactional(readOnly=true) public PublicUser get(UUID id) { return view(access.user(id)); }

    /**
     * Rolul ADMIN NU se poate acorda prin API: există doar prin bootstrap direct în baza de date.
     * Un admin poate face USER <-> MANAGER, dar nu poate crea alți admini și nu poate modifica un alt admin.
     */
    @Transactional public PublicUser changeRole(String actor,UUID id,Role role) {
        User admin=access.actor(actor); require(admin.getRole()==Role.ADMIN,HttpStatus.FORBIDDEN,"Admin required");
        require(!admin.getId().equals(id),HttpStatus.BAD_REQUEST,"Cannot change own role");
        require(role!=Role.ADMIN,HttpStatus.FORBIDDEN,"ADMIN role can only be granted directly in the database");
        User target=access.user(id);
        require(target.isActive(),HttpStatus.CONFLICT,"User is deactivated");
        require(target.getRole()!=Role.ADMIN,HttpStatus.FORBIDDEN,"Cannot change another admin");
        require(role!=Role.USER || groups.findAllByManager_Id(id).isEmpty(),HttpStatus.CONFLICT,"User still manages groups; reassign them first");
        target.setRole(role); audit.record(admin,AuditAction.CHANGE_ROLE,id); return view(target);
    }

    /**
     * „Ștergere” = dezactivare (soft delete). Ștergerea fizică ar rupe cheile străine (task-uri create, delegări,
     * notificări, audit) și ar distruge urma de audit. Contul dezactivat nu mai trece de autentificare,
     * iese din toate grupurile și nu mai poate primi task-uri.
     */
    @Transactional public PublicUser deactivate(String actor,UUID id) {
        User admin=access.actor(actor); require(admin.getRole()==Role.ADMIN,HttpStatus.FORBIDDEN,"Admin required");
        require(!admin.getId().equals(id),HttpStatus.BAD_REQUEST,"Cannot deactivate yourself");
        User target=access.user(id);
        require(target.getRole()!=Role.ADMIN,HttpStatus.FORBIDDEN,"Cannot deactivate an admin");
        require(target.isActive(),HttpStatus.CONFLICT,"User already deactivated");
        require(groups.findAllByManager_Id(id).isEmpty(),HttpStatus.CONFLICT,"User manages groups; reassign or delete them first");
        members.deleteAll(members.findAllByUser_Id(id));
        target.setActive(false); audit.record(admin,AuditAction.DEACTIVATE_USER,id); return view(target);
    }
}
